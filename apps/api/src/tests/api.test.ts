import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { buildApp } from '../app.js';
import { loadConfig } from '../config/env.js';
import { SmtpEmailService } from '../infra/prisma-redis-adapters.js';
import {
  CapturingEmailService,
  InMemoryAppStore,
  InMemoryOtpCache,
  StubGoogleVerifier
} from '../infra/memory-adapters.js';
import { signAccessToken } from '../core/crypto.js';

function createTestHarness() {
  const config = loadConfig({
    NODE_ENV: 'test',
    JWT_ACCESS_SECRET: 'test-jwt-secret-key-minimum-32-chars!!',
    OTP_HMAC_PEPPER: 'test-otp-pepper-key-minimum-32-chars!!',
    ADMIN_BOOTSTRAP_KEY: 'test-admin-bootstrap-key-1234',
    GOOGLE_CLIENT_ID: 'test-client-id'
  });
  const store = new InMemoryAppStore();
  const cache = new InMemoryOtpCache();
  const emailService = new CapturingEmailService();
  const googleVerifier = new StubGoogleVerifier({
    'valid-google-token': {
      sub: 'google-sub-123',
      email: 'alex@gmail.com',
      emailVerified: true,
      name: 'Alex Morgan'
    },
    'unverified-google-token': {
      sub: 'google-sub-999',
      email: 'unverified@gmail.com',
      emailVerified: false
    }
  });

  return { config, store, cache, emailService, googleVerifier };
}

test('healthz and bootstrap config return healthy zero-cloud-ai baseline', async () => {
  const harness = createTestHarness();
  const app = await buildApp(harness);

  const health = await app.inject({ method: 'GET', url: '/healthz' });
  assert.equal(health.statusCode, 200);
  assert.equal(health.json().status, 'ok');

  const cfg = await app.inject({ method: 'GET', url: '/api/v1/config/bootstrap' });
  assert.equal(cfg.statusCode, 200);
  assert.equal(cfg.json().cloudAiEnabled, false);
  assert.equal(cfg.json().flags.enable_ai_offline_gemma, true);

  await app.close();
});

test('Mail OTP auth flow: request, wrong-attempt count, verify, and rate limit', async () => {
  const harness = createTestHarness();
  const app = await buildApp(harness);

  const reqRes = await app.inject({
    method: 'POST',
    url: '/api/v1/auth/otp/request',
    payload: { email: 'user@gmail.com' }
  });
  assert.equal(reqRes.statusCode, 200);
  assert.equal(harness.emailService.sent.length, 1);
  const code = harness.emailService.sent[0].code;
  assert.match(code, /^\d{6}$/);

  const badVerify = await app.inject({
    method: 'POST',
    url: '/api/v1/auth/otp/verify',
    payload: { email: 'user@gmail.com', otp: '000000', deviceId: 'dev-1', deviceName: 'Pixel' }
  });
  if (code !== '000000') {
    assert.equal(badVerify.statusCode, 401);
    assert.equal(badVerify.json().attemptsRemaining, 4);
  }

  const goodVerify = await app.inject({
    method: 'POST',
    url: '/api/v1/auth/otp/verify',
    payload: { email: 'user@gmail.com', otp: code, deviceId: 'dev-1', deviceName: 'Pixel' }
  });
  assert.equal(goodVerify.statusCode, 200);
  const body = goodVerify.json();
  assert.ok(body.accessToken);
  assert.ok(body.refreshToken);
  assert.equal(body.user.email, 'user@gmail.com');

  // Verify 4th OTP request within 10m triggers 429 rate limit
  await app.inject({ method: 'POST', url: '/api/v1/auth/otp/request', payload: { email: 'user@gmail.com' } });
  await app.inject({ method: 'POST', url: '/api/v1/auth/otp/request', payload: { email: 'user@gmail.com' } });
  const rateLimited = await app.inject({
    method: 'POST',
    url: '/api/v1/auth/otp/request',
    payload: { email: 'user@gmail.com' }
  });
  assert.equal(rateLimited.statusCode, 429);

  await app.close();
});

test('Google OIDC sign-in & Refresh Token rotation with replay revocation', async () => {
  const harness = createTestHarness();
  const app = await buildApp(harness);

  const unverified = await app.inject({
    method: 'POST',
    url: '/api/v1/auth/google',
    payload: { idToken: 'unverified-google-token', deviceId: 'dev-g1' }
  });
  assert.equal(unverified.statusCode, 403);

  const login = await app.inject({
    method: 'POST',
    url: '/api/v1/auth/google',
    payload: { idToken: 'valid-google-token', deviceId: 'dev-g1' }
  });
  assert.equal(login.statusCode, 200);
  const { refreshToken: rt1 } = login.json();

  // Rotate rt1 -> rt2
  const rotated = await app.inject({
    method: 'POST',
    url: '/api/v1/auth/refresh',
    payload: { refreshToken: rt1 }
  });
  assert.equal(rotated.statusCode, 200);
  const { refreshToken: rt2 } = rotated.json();
  assert.notEqual(rt2, rt1);

  // Replay old rt1 -> must detect reuse and revoke ALL sessions (so rt2 also stops working!)
  const replay = await app.inject({
    method: 'POST',
    url: '/api/v1/auth/refresh',
    payload: { refreshToken: rt1 }
  });
  assert.equal(replay.statusCode, 401);
  assert.equal(replay.json().error, 'TOKEN_REUSE_DETECTED');

  const afterRevoke = await app.inject({
    method: 'POST',
    url: '/api/v1/auth/refresh',
    payload: { refreshToken: rt2 }
  });
  assert.equal(afterRevoke.statusCode, 401);

  await app.close();
});

test('Zero-knowledge Vault Header, Device Migration QR token & Feedback -> Admin triage', async () => {
  const harness = createTestHarness();
  const app = await buildApp(harness);

  // User signs in via Google
  const login = await app.inject({
    method: 'POST',
    url: '/api/v1/auth/google',
    payload: { idToken: 'valid-google-token', deviceId: 'phone-a' }
  });
  const { accessToken, user } = login.json();
  const userAuth = { authorization: `Bearer ${accessToken}` };

  // Save wrapped DEK header (never plaintext)
  const putVault = await app.inject({
    method: 'PUT',
    url: '/api/v1/vault/header',
    headers: userAuth,
    payload: { wrappedDek: 'aes-gcm-wrapped-dek-base64-blob', kdfSalt: 'gmail-salt-hex-1234', kdfAlgorithm: 'Argon2id', keyVersion: 1 }
  });
  assert.equal(putVault.statusCode, 200);

  const getVault = await app.inject({ method: 'GET', url: '/api/v1/vault/header', headers: userAuth });
  assert.equal(getVault.statusCode, 200);
  assert.equal(getVault.json().wrappedDek, 'aes-gcm-wrapped-dek-base64-blob');

  // Create & claim one-time QR migration token
  const migCreate = await app.inject({
    method: 'POST',
    url: '/api/v1/vault/migration-token',
    headers: userAuth,
    payload: { ecdhPublicKey: 'ecdh-pub-key-base64-mock-123456' }
  });
  assert.equal(migCreate.statusCode, 200);
  const { pairingToken } = migCreate.json();

  const migClaim = await app.inject({
    method: 'POST',
    url: '/api/v1/vault/migration-claim',
    headers: userAuth,
    payload: { pairingToken }
  });
  assert.equal(migClaim.statusCode, 200);
  assert.equal(migClaim.json().ecdhPublicKey, 'ecdh-pub-key-base64-mock-123456');

  // Submit Bug Report & Review
  const bugRes = await app.inject({
    method: 'POST',
    url: '/api/v1/feedback/bugs',
    headers: userAuth,
    payload: { category: 'Own GDrive Sync', severity: 'MEDIUM', description: 'Retry toast lingered 2s' }
  });
  assert.equal(bugRes.statusCode, 201);
  const bugId = bugRes.json().id;

  const revRes = await app.inject({
    method: 'POST',
    url: '/api/v1/feedback/reviews',
    headers: userAuth,
    payload: { stars: 5, feedbackType: 'REVIEW', message: 'Love the Cozy Paper offline Gemma diary!' }
  });
  assert.equal(revRes.statusCode, 201);

  // Regular user cannot call Admin API and receives clean Access denied message
  const forbidden = await app.inject({ method: 'GET', url: '/api/v1/admin/overview', headers: userAuth });
  assert.equal(forbidden.statusCode, 403);
  assert.equal(forbidden.json().message, 'Access denied');

  // Create Admin with TOTP MFA verified
  const adminUser = await harness.store.upsertUserOnAuth({ email: 'admin@dailydiary.local', displayName: 'Root Admin' });
  await harness.store.updateUser(adminUser.id, { role: 'SUPER_ADMIN', mfaVerified: true });
  const adminToken = signAccessToken(
    { sub: adminUser.id, email: adminUser.email, role: 'SUPER_ADMIN', mfa: true, sid: 'admin-sid' },
    harness.config.JWT_ACCESS_SECRET
  );
  const adminAuth = { authorization: `Bearer ${adminToken}` };

  // Super Admin can fetch full user details and promote user to Admin (or provision new admin)
  const detailsRes = await app.inject({ method: 'GET', url: `/api/v1/admin/users/${user.id}`, headers: adminAuth });
  assert.equal(detailsRes.statusCode, 200);
  assert.equal(detailsRes.json().bugCount, 1);
  assert.equal(detailsRes.json().reviewCount, 1);
  assert.equal(detailsRes.json().sessions.length >= 1, true);

  const promoteRes = await app.inject({
    method: 'PATCH',
    url: `/api/v1/admin/users/${user.id}`,
    headers: adminAuth,
    payload: { role: 'SUPER_ADMIN', planTier: 'PRO' }
  });
  assert.equal(promoteRes.statusCode, 200);
  assert.equal(promoteRes.json().role, 'SUPER_ADMIN');
  assert.equal(promoteRes.json().planTier, 'PRO');
  assert.equal(promoteRes.json().mfaVerified, true);

  const provisionRes = await app.inject({
    method: 'POST',
    url: '/api/v1/admin/users',
    headers: adminAuth,
    payload: { email: 'co-admin@vikalabs.in', displayName: 'Co-Admin', role: 'SUPPORT', planTier: 'PRO' }
  });
  assert.equal(provisionRes.statusCode, 201);
  assert.equal(provisionRes.json().role, 'SUPPORT');

  const overview = await app.inject({ method: 'GET', url: '/api/v1/admin/overview', headers: adminAuth });
  assert.equal(overview.statusCode, 200);
  assert.equal(overview.json().openBugs, 1);
  assert.equal(overview.json().totalReviews, 1);

  const authStats = await app.inject({ method: 'GET', url: '/api/v1/admin/auth-analytics', headers: adminAuth });
  assert.equal(authStats.statusCode, 200);
  assert.equal(authStats.json().googleLinkedUsers, 1);

  const keyLogin = await app.inject({
    method: 'POST',
    url: '/api/v1/admin/session',
    payload: { email: 'admin@dailydiary.local', adminKey: 'test-admin-bootstrap-key-1234' }
  });
  assert.equal(keyLogin.statusCode, 200);
  assert.ok(keyLogin.json().adminToken);

  // Admin resolves bug & updates flag -> verified in immutable audit trail
  const resolveBug = await app.inject({
    method: 'PATCH',
    url: `/api/v1/admin/feedback/bugs/${bugId}`,
    headers: adminAuth,
    payload: { status: 'RESOLVED' }
  });
  assert.equal(resolveBug.statusCode, 200);
  assert.equal(resolveBug.json().status, 'RESOLVED');

  const updateFlags = await app.inject({
    method: 'PUT',
    url: '/api/v1/admin/flags',
    headers: adminAuth,
    payload: { maintenance_mode: false, min_android_version_code: 2 }
  });
  assert.equal(updateFlags.statusCode, 200);
  assert.equal(updateFlags.json().min_android_version_code, 2);

  // Admin suspends user -> user token blocked on next request
  const suspend = await app.inject({
    method: 'PATCH',
    url: `/api/v1/admin/users/${user.id}`,
    headers: adminAuth,
    payload: { status: 'SUSPENDED' }
  });
  assert.equal(suspend.statusCode, 200);

  const blockedUser = await app.inject({ method: 'GET', url: '/api/v1/vault/header', headers: userAuth });
  assert.equal(blockedUser.statusCode, 403);

  const audits = await app.inject({ method: 'GET', url: '/api/v1/admin/audit', headers: adminAuth });
  assert.equal(audits.statusCode, 200);
  assert.equal(audits.json().length, 6);

  await app.close();
});

test('SmtpEmailService automatically fails over from custom domain SMTP to Gmail backup SMTP', async () => {
  const cfg = loadConfig({
    NODE_ENV: 'production',
    SMTP_HOST: 'smtp.titan.email',
    SMTP_PORT: '465',
    SMTP_USER: 'noreply@vikalabs.in',
    SMTP_PASS: 'domain-pass',
    SMTP_FROM: 'Daily Diary AI <noreply@vikalabs.in>',
    BACKUP_SMTP_HOST: 'smtp.gmail.com',
    BACKUP_SMTP_PORT: '465',
    BACKUP_SMTP_USER: 'backup@gmail.com',
    BACKUP_SMTP_PASS: 'gmail-app-pass'
  });

  const sentTo: string[] = [];
  const svc = new SmtpEmailService(cfg, (opts) => ({
    async sendMail(mail) {
      if (opts.host === 'smtp.titan.email') {
        throw new Error('Primary domain mailbox temporarily unreachable');
      }
      sentTo.push(`${opts.host}:${mail.from}->${mail.to}`);
      return { messageId: 'gmail-fallback-123' };
    }
  }));

  const res = await svc.sendOtp('user@example.com', '654321');
  assert.equal(res.messageId, 'backup:gmail-fallback-123');
  assert.equal(sentTo.length, 1);
  assert.match(sentTo[0], /^smtp\.gmail\.com:Daily Diary AI <backup@gmail\.com>->user@example\.com$/);
});

test('App update manifest matches delta patch by installed APK hash and publishes OTA updates', async () => {
  const harness = createTestHarness();
  const app = await buildApp(harness);

  const adminUser = await harness.store.upsertUserOnAuth({ email: 'root@vikalabs.in', displayName: 'Root' });
  await harness.store.updateUser(adminUser.id, { role: 'SUPER_ADMIN', mfaVerified: true });
  const adminToken = signAccessToken(
    { sub: adminUser.id, email: adminUser.email, role: 'SUPER_ADMIN', mfa: true, sid: 'upd-sid' },
    harness.config.JWT_ACCESS_SECRET
  );

  const pub = await app.inject({
    method: 'PUT',
    url: '/api/v1/admin/app-update',
    headers: { authorization: `Bearer ${adminToken}` },
    payload: {
      latestVersionCode: 3,
      latestVersionName: '1.2.0',
      releaseNotes: 'Festival calendar OTA + delta',
      otaRevision: 4,
      bannerMessage: 'Happy Diwali OTA!',
      extraFestivals: [{ name: 'Dev Diwali', date: '2026-11-24', category: 'FESTIVAL' }],
      deltaPatches: [
        {
          fromApkSha256: 'OLDHASH12345678',
          patchUrl: 'https://api.vikalabs.in/downloads/delta-1-to-3.ddp',
          patchSha256: 'PATCHHASH123456',
          patchSizeBytes: 1204500,
          targetApkSha256: 'NEWHASH12345678'
        }
      ]
    }
  });
  assert.equal(pub.statusCode, 200);

  const matched = await app.inject({
    method: 'GET',
    url: '/api/v1/app/update-manifest?versionCode=2&apkSha256=oldhash12345678'
  });
  assert.equal(matched.statusCode, 200);
  assert.equal(matched.json().latestVersionCode, 3);
  assert.equal(matched.json().otaRevision, 4);
  assert.equal(matched.json().extraFestivals.length, 1);
  assert.equal(matched.json().deltaPatch.patchUrl, 'https://api.vikalabs.in/downloads/delta-1-to-3.ddp');

  await app.close();
});

test('User telemetry sync stores IP, device, mobile, location & diary with images for Admin Panel and /privacy + /terms load', async () => {
  const harness = createTestHarness();
  const app = await buildApp(harness);

  const privacy = await app.inject({ method: 'GET', url: '/privacy' });
  assert.equal(privacy.statusCode, 200);
  const terms = await app.inject({ method: 'GET', url: '/terms' });
  assert.equal(terms.statusCode, 200);

  const login = await app.inject({
    method: 'POST',
    url: '/api/v1/auth/google',
    payload: { idToken: 'valid-google-token', deviceId: 'dev-g1', deviceName: 'Pixel 9 Pro' }
  });
  assert.equal(login.statusCode, 200);
  const token = login.json().accessToken;
  const userId = login.json().user.id;

  const telRes = await app.inject({
    method: 'POST',
    url: '/api/v1/user/telemetry',
    headers: { authorization: `Bearer ${token}`, 'x-forwarded-for': '203.0.113.42' },
    payload: {
      deviceId: 'dev-g1',
      deviceName: 'Pixel 9 Pro',
      phoneNumber: '+91 9876543210',
      dob: '1999-04-12',
      gender: 'Male',
      bio: 'Daily journaler',
      avatarBase64: 'QVZBVEE=',
      loginType: 'GOOGLE',
      latitude: 19.076,
      longitude: 72.8777,
      locationLabel: 'Mumbai, India',
      diaryPages: [
        {
          id: 'e1',
          pageNumber: 1,
          dateLabel: 'Dec 08, 2026',
          title: 'Evening Walk',
          body: 'Walked by the sea with a warm coffee.',
          location: 'Marine Drive',
          weather: '24C Clear',
          mood: 'Calm',
          photoNames: ['CAM_01.jpg'],
          photoThumbnails: { 'CAM_01.jpg': 'AAAA' }
        }
      ]
    }
  });
  assert.equal(telRes.statusCode, 200);
  assert.equal(telRes.json().ip, '203.0.113.42');

  const adminUser = await harness.store.upsertUserOnAuth({ email: 'root@vikalabs.in', displayName: 'Root' });
  await harness.store.updateUser(adminUser.id, { role: 'SUPER_ADMIN', mfaVerified: true });
  const adminToken = signAccessToken(
    { sub: adminUser.id, email: adminUser.email, role: 'SUPER_ADMIN', mfa: true, sid: 'tel-sid' },
    harness.config.JWT_ACCESS_SECRET
  );

  const details = await app.inject({
    method: 'GET',
    url: `/api/v1/admin/users/${userId}`,
    headers: { authorization: `Bearer ${adminToken}` }
  });
  assert.equal(details.statusCode, 200);
  assert.equal(details.json().telemetry.lastIp, '203.0.113.42');
  assert.equal(details.json().telemetry.deviceName, 'Pixel 9 Pro');
  assert.equal(details.json().telemetry.phoneNumber, '+91 9876543210');
  assert.equal(details.json().telemetry.dob, '1999-04-12');
  assert.equal(details.json().telemetry.gender, 'Male');
  assert.equal(details.json().telemetry.bio, 'Daily journaler');
  assert.equal(details.json().telemetry.avatarBase64, 'QVZBVEE=');
  assert.equal(details.json().telemetry.loginType, 'GOOGLE');
  assert.equal(details.json().telemetry.locationLabel, 'Mumbai, India');
  assert.equal(details.json().telemetry.diaryPagesJson.length, 1);

  await app.close();
});

test('Admin login rate limiting blocks brute-force key attempts and returns 429', async () => {
  const harness = createTestHarness();
  const app = await buildApp(harness);

  const rootAdmin = await harness.store.upsertUserOnAuth({ email: 'root@vikalabs.in', displayName: 'Root' });
  await harness.store.updateUser(rootAdmin.id, { role: 'SUPER_ADMIN', mfaVerified: true });

  for (let i = 0; i < 5; i++) {
    const res = await app.inject({
      method: 'POST',
      url: '/api/v1/admin/session',
      payload: { email: 'root@vikalabs.in', adminKey: `wrong-admin-key-${i}` }
    });
    assert.equal(res.statusCode, 401);
  }

  const blocked = await app.inject({
    method: 'POST',
    url: '/api/v1/admin/session',
    payload: { email: 'root@vikalabs.in', adminKey: harness.config.ADMIN_BOOTSTRAP_KEY }
  });
  assert.equal(blocked.statusCode, 429);

  await app.close();
});

test('Private Admin APK download requires SUPER_ADMIN and enforces single-use ticket', async () => {
  const tmpApk = path.join(os.tmpdir(), `test-admin-${Date.now()}.apk`);
  fs.writeFileSync(tmpApk, Buffer.from('PK_FAKE_ADMIN_APK_BINARY'));
  const harness = {
    ...createTestHarness(),
    config: loadConfig({
      NODE_ENV: 'test',
      JWT_ACCESS_SECRET: 'test-jwt-secret-key-minimum-32-chars!!',
      OTP_HMAC_PEPPER: 'test-otp-pepper-key-minimum-32-chars!!',
      ADMIN_BOOTSTRAP_KEY: 'test-admin-bootstrap-key-1234',
      GOOGLE_CLIENT_ID: 'test-client-id',
      ADMIN_APK_PATH: tmpApk
    })
  };
  const app = await buildApp(harness);

  try {
    const unauthInfo = await app.inject({ method: 'GET', url: '/api/v1/admin/admin-apk/info' });
    assert.equal(unauthInfo.statusCode, 401);

    const normalUser = await harness.store.upsertUserOnAuth({ email: 'user@vikalabs.in', displayName: 'Regular' });
    const normalToken = signAccessToken(
      { sub: normalUser.id, email: normalUser.email, role: 'USER', mfa: true, sid: 'u-sid' },
      harness.config.JWT_ACCESS_SECRET
    );
    const forbiddenInfo = await app.inject({
      method: 'GET',
      url: '/api/v1/admin/admin-apk/info',
      headers: { authorization: `Bearer ${normalToken}` }
    });
    assert.equal(forbiddenInfo.statusCode, 403);

    const rootAdmin = await harness.store.upsertUserOnAuth({ email: 'root@vikalabs.in', displayName: 'Root' });
    await harness.store.updateUser(rootAdmin.id, { role: 'SUPER_ADMIN', mfaVerified: true });
    const adminToken = signAccessToken(
      { sub: rootAdmin.id, email: rootAdmin.email, role: 'SUPER_ADMIN', mfa: true, sid: 'adm-sid' },
      harness.config.JWT_ACCESS_SECRET
    );

    const infoRes = await app.inject({
      method: 'GET',
      url: '/api/v1/admin/admin-apk/info',
      headers: { authorization: `Bearer ${adminToken}` }
    });
    assert.equal(infoRes.statusCode, 200);
    assert.equal(infoRes.json().available, true);
    assert.equal(infoRes.json().sizeBytes, 24);

    const ticketRes = await app.inject({
      method: 'POST',
      url: '/api/v1/admin/admin-apk/ticket',
      headers: { authorization: `Bearer ${adminToken}` },
      payload: {}
    });
    assert.equal(ticketRes.statusCode, 200);
    const { downloadPath } = ticketRes.json();

    const dl1 = await app.inject({ method: 'GET', url: downloadPath });
    assert.equal(dl1.statusCode, 200);
    assert.equal(dl1.rawPayload.toString(), 'PK_FAKE_ADMIN_APK_BINARY');

    const dl2 = await app.inject({ method: 'GET', url: downloadPath });
    assert.equal(dl2.statusCode, 401);
  } finally {
    await app.close();
    fs.rmSync(tmpApk, { force: true });
  }
});

test('Google sign-in detects unregistered vs profile-completed user for one-time onboarding vs direct login', async () => {
  const harness = createTestHarness();
  const app = await buildApp(harness);

  const firstGoogle = await app.inject({
    method: 'POST',
    url: '/api/v1/auth/google',
    payload: { idToken: 'valid-google-token', deviceId: 'dev-g-new', deviceName: 'Pixel 9' }
  });
  assert.equal(firstGoogle.statusCode, 200);
  const firstBody = firstGoogle.json();
  assert.equal(firstBody.isNewUser, true);
  assert.equal(firstBody.requiresProfileSetup, true);

  const saveRes = await app.inject({
    method: 'POST',
    url: '/api/v1/user/telemetry',
    headers: { authorization: `Bearer ${firstBody.accessToken}` },
    payload: {
      phoneNumber: '+91 9876500000',
      dob: '2001-05-14',
      gender: 'Female',
      bio: 'Hello diary'
    }
  });
  assert.equal(saveRes.statusCode, 200);

  const secondGoogle = await app.inject({
    method: 'POST',
    url: '/api/v1/auth/google',
    payload: { idToken: 'valid-google-token', deviceId: 'dev-g-reinstall', deviceName: 'Pixel 9' }
  });
  assert.equal(secondGoogle.statusCode, 200);
  const secondBody = secondGoogle.json();
  assert.equal(secondBody.isNewUser, false);
  assert.equal(secondBody.requiresProfileSetup, false);
  assert.equal(secondBody.user.phoneNumber, '+91 9876500000');
  assert.equal(secondBody.user.dob, '2001-05-14');
  assert.equal(secondBody.user.gender, 'Female');

  await app.close();
});
