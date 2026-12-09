import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import Fastify, { type FastifyInstance, type FastifyReply, type FastifyRequest } from 'fastify';
import cors from '@fastify/cors';
import helmet from '@fastify/helmet';
import jwt from 'jsonwebtoken';
import { z } from 'zod';
import type { AppConfig } from './config/env.js';
import type {
  AccessTokenPayload,
  AppStore,
  EmailService,
  GoogleTokenVerifier,
  OtpCache,
  OtpDeliveryStatus
} from './core/types.js';
import {
  generateNumericOtp,
  generateOpaqueToken,
  hmacOtp,
  maskAndHashIp,
  sha256Hex,
  signAccessToken,
  verifyAccessToken,
  verifyOtpHmac
} from './core/crypto.js';

export interface AppDependencies {
  config: AppConfig;
  store: AppStore;
  cache: OtpCache;
  emailService: EmailService;
  googleVerifier: GoogleTokenVerifier;
}

declare module 'fastify' {
  interface FastifyRequest {
    authUser?: AccessTokenPayload;
  }
}

const OTP_TTL_SECONDS = 300;
const REFRESH_TTL_DAYS = 30;
const MAX_OTP_ATTEMPTS = 5;

export async function buildApp(deps: AppDependencies): Promise<FastifyInstance> {
  const { config, store, cache, emailService, googleVerifier } = deps;
  const app = Fastify({ logger: config.NODE_ENV === 'production' });

  await app.register(helmet);
  const allowedOriginSet = new Set(
    config.ALLOWED_ORIGINS.split(',')
      .map((s) => s.trim())
      .filter(Boolean)
  );
  await app.register(cors, {
    credentials: true,
    origin: (origin, cb) => {
      if (!origin) return cb(null, true);
      if (config.NODE_ENV !== 'production' || allowedOriginSet.has(origin)) {
        return cb(null, true);
      }
      return cb(new Error('Origin not allowed'), false);
    }
  });

  app.addHook('onSend', async (req, reply, payload) => {
    if (req.url.startsWith('/api/v1/admin')) {
      reply.header('Cache-Control', 'no-store, no-cache, must-revalidate, private');
      reply.header('Pragma', 'no-cache');
      reply.header('X-Content-Type-Options', 'nosniff');
    }
    return payload;
  });

  app.setErrorHandler((err, req, reply) => {
    req.log.error({ err }, 'Unhandled API error');
    if (reply.sent) return;
    const status = (err as { statusCode?: number }).statusCode ?? 500;
    const clientMsg = status >= 500 ? 'Unable to complete request. Please try again.' : 'Invalid request.';
    return reply.code(status).send({ error: status >= 500 ? 'INTERNAL_ERROR' : 'REQUEST_ERROR', message: clientMsg });
  });

  async function requireAuth(req: FastifyRequest, reply: FastifyReply) {
    const authHeader = req.headers.authorization;
    if (!authHeader?.startsWith('Bearer ')) {
      return reply.code(401).send({ error: 'UNAUTHORIZED', message: 'Missing bearer token' });
    }
    try {
      const payload = verifyAccessToken(authHeader.slice(7), config.JWT_ACCESS_SECRET);
      const user = await store.findUserById(payload.sub);
      if (!user || user.status === 'SUSPENDED') {
        return reply.code(403).send({ error: 'ACCOUNT_SUSPENDED', message: 'Account inactive or suspended' });
      }
      req.authUser = payload;
    } catch {
      return reply.code(401).send({ error: 'INVALID_TOKEN', message: 'Invalid or expired access token' });
    }
  }

  async function requireAdmin(req: FastifyRequest, reply: FastifyReply) {
    await requireAuth(req, reply);
    if (reply.sent || !req.authUser) return;
    if (req.authUser.role === 'USER' || !req.authUser.mfa) {
      return reply.code(403).send({ error: 'FORBIDDEN', message: 'Access denied' });
    }
  }

  function extractClientIp(req: FastifyRequest): string {
    const cf = req.headers['cf-connecting-ip'];
    if (typeof cf === 'string' && cf.trim()) return cf.trim();
    const xff = req.headers['x-forwarded-for'];
    if (typeof xff === 'string' && xff.trim()) return xff.split(',')[0].trim();
    return req.ip;
  }

  async function issueSessionTokens(userId: string, deviceId: string, deviceName: string, ip: string, loginType?: string) {
    const user = await store.findUserById(userId);
    if (!user) throw new Error('User not found');
    const resolvedLogin = loginType ?? user.loginType ?? (user.googleSub ? 'GOOGLE' : 'MAIL_OTP');
    const refreshToken = generateOpaqueToken(32);
    const expiresAt = new Date(Date.now() + REFRESH_TTL_DAYS * 24 * 60 * 60 * 1000);
    const session = await store.createSession({
      userId: user.id,
      deviceId,
      deviceName,
      refreshTokenHash: sha256Hex(refreshToken),
      lastIp: ip,
      expiresAt
    });
    await store.upsertUserTelemetry(user.id, {
      lastIp: ip,
      deviceId,
      deviceName,
      loginType: resolvedLogin,
      phoneNumber: user.phoneNumber ?? undefined
    });
    const accessToken = signAccessToken(
      { sub: user.id, email: user.email, role: user.role, mfa: user.mfaVerified, sid: session.id },
      config.JWT_ACCESS_SECRET,
      900
    );
    return { accessToken, refreshToken, expiresInSeconds: 900, user };
  }

  // Public Legal Pages for Google OAuth Consent Screen Branding (vikalabs.in domain)
  app.get('/privacy', async (_req, reply) => {
    reply.type('text/html; charset=utf-8').send(
      `<!doctype html><html lang="en"><head><meta charset="utf-8"><title>Daily Diary AI — Privacy Policy | VikaLabs</title><style>body{font-family:system-ui,sans-serif;max-width:740px;margin:48px auto;padding:0 20px;line-height:1.6;color:#2b2320;background:#fbf7f4}h1{color:#4e2a1e}</style></head><body><h1>Daily Diary AI — Privacy Policy</h1><p><strong>Developer:</strong> VikaLabs (<a href="mailto:vkenterprisesltd725@gmail.com">vkenterprisesltd725@gmail.com</a>)</p><p>Daily Diary AI provides offline AI journaling, account authentication via Google Sign-In or Mail OTP, device session security telemetry, optional location tagging, and encrypted cloud sync. Users control Camera, Microphone, Storage, Location, and Notification permissions directly in Android settings.</p><p>Contact <a href="mailto:vkenterprisesltd725@gmail.com">vkenterprisesltd725@gmail.com</a> for account or data requests.</p></body></html>`
    );
  });

  app.get('/terms', async (_req, reply) => {
    reply.type('text/html; charset=utf-8').send(
      `<!doctype html><html lang="en"><head><meta charset="utf-8"><title>Daily Diary AI — Terms of Service | VikaLabs</title><style>body{font-family:system-ui,sans-serif;max-width:740px;margin:48px auto;padding:0 20px;line-height:1.6;color:#2b2320;background:#fbf7f4}h1{color:#4e2a1e}</style></head><body><h1>Daily Diary AI — Terms of Service</h1><p><strong>Developer:</strong> VikaLabs (<a href="mailto:vkenterprisesltd725@gmail.com">vkenterprisesltd725@gmail.com</a>)</p><p>By signing in to Daily Diary AI you agree to responsible personal use of the Android journal, calendar, and offline Gemma AI tools. App updates may be delivered via delta patches or in-app OTA packages.</p></body></html>`
    );
  });

  // Healthcheck
  app.get('/healthz', async (_req, reply) => {
    const [dbOk, redisOk] = await Promise.all([store.ping(), cache.ping()]);
    if (!dbOk || !redisOk) return reply.code(503).send({ status: 'degraded', dbOk, redisOk });
    return { status: 'ok', db: 'healthy', redis: 'healthy', timestamp: new Date().toISOString() };
  });

  // Bootstrap config (feature flags + maintenance gate)
  app.get('/api/v1/config/bootstrap', async () => {
    const flags = await store.getFlags();
    return {
      flags,
      aiMode: 'OFFLINE_BUNDLED_GEMMA_3_1B',
      cloudAiEnabled: false
    };
  });

  // Public App Auto-Update & Zero-Redownload Live OTA Manifest
  app.get('/api/v1/app/update-manifest', async (req) => {
    const query = req.query as { versionCode?: string; apkSha256?: string };
    const manifest = await store.getAppUpdateManifest();
    const clientSha = (query.apkSha256 ?? '').trim().toUpperCase();
    const deltaPatch = clientSha
      ? manifest.deltaPatches.find((d) => d.fromApkSha256.toUpperCase() === clientSha) ?? null
      : null;
    return {
      latestVersionCode: manifest.latestVersionCode,
      latestVersionName: manifest.latestVersionName,
      releaseNotes: manifest.releaseNotes,
      fullApkUrl: manifest.fullApkUrl,
      fullApkSha256: manifest.fullApkSha256,
      fullApkSizeBytes: manifest.fullApkSizeBytes,
      otaRevision: manifest.otaRevision,
      bannerMessage: manifest.bannerMessage,
      extraFestivals: manifest.extraFestivals,
      deltaPatch
    };
  });

  // === AUTH: MAIL OTP REQUEST ===
  app.post('/api/v1/auth/otp/request', async (req, reply) => {
    const body = z.object({ email: z.string().email() }).safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR', details: body.error.flatten() });

    const flags = await store.getFlags();
    if (!flags.enable_mail_otp) {
      return reply.code(503).send({ error: 'FEATURE_DISABLED', message: 'Mail OTP temporarily disabled' });
    }

    const email = body.data.email.trim().toLowerCase();
    const hasPrimarySmtp = Boolean(config.SMTP_HOST && (!config.SMTP_USER || config.SMTP_PASS));
    const hasBackupSmtp = Boolean(config.BACKUP_SMTP_HOST && (!config.BACKUP_SMTP_USER || config.BACKUP_SMTP_PASS));
    if (config.NODE_ENV === 'production' && !hasPrimarySmtp && !hasBackupSmtp) {
      req.log.error('OTP requested in production without valid SMTP credentials configured');
      return reply.code(503).send({
        error: 'EMAIL_SERVICE_UNAVAILABLE',
        message: 'Verification email service is temporarily unavailable. Please try again shortly.'
      });
    }

    const ipHash = maskAndHashIp(req.ip, config.OTP_HMAC_PEPPER);

    const emailHits = await cache.incrementRateLimit(`otp:email:${email}`, 600);
    const ipHits = await cache.incrementRateLimit(`otp:ip:${ipHash}`, 3600);

    if (emailHits > 3 || ipHits > 10) {
      await store.createOtpLog({
        email,
        ipHash,
        purpose: 'LOGIN',
        deliveryStatus: 'RATE_LIMITED',
        providerMsgId: null,
        attempts: 0
      });
      return reply.code(429).send({ error: 'RATE_LIMITED', message: 'Too many OTP requests. Try again later.' });
    }

    const code = generateNumericOtp(6);
    const log = await store.createOtpLog({
      email,
      ipHash,
      purpose: 'LOGIN',
      deliveryStatus: 'QUEUED',
      providerMsgId: null,
      attempts: 0
    });

    await cache.setOtp(
      email,
      {
        hmac: hmacOtp(email, code, config.OTP_HMAC_PEPPER),
        attempts: 0,
        logId: log.id,
        expiresAtMs: Date.now() + OTP_TTL_SECONDS * 1000
      },
      OTP_TTL_SECONDS
    );

    try {
      const { messageId } = await emailService.sendOtp(email, code);
      await store.updateOtpLog(log.id, { deliveryStatus: 'SENT', providerMsgId: messageId });
    } catch (err) {
      req.log.error({ err, email }, 'OTP SMTP email delivery failed');
      await store.updateOtpLog(log.id, { deliveryStatus: 'FAILED' });
      return reply.code(502).send({ error: 'EMAIL_DELIVERY_FAILED', message: 'Unable to deliver OTP email' });
    }

    return { sent: true, expiresInSeconds: OTP_TTL_SECONDS };
  });

  async function buildAuthSessionResponse(
    userId: string,
    isNewUser: boolean,
    deviceId: string,
    deviceName: string,
    ip: string,
    loginType: 'GOOGLE' | 'MAIL_OTP'
  ) {
    const [tokens, telemetry] = await Promise.all([
      issueSessionTokens(userId, deviceId, deviceName, ip, loginType),
      store.getUserTelemetry(userId)
    ]);
    const phoneNumber = tokens.user.phoneNumber || telemetry?.phoneNumber || '';
    const dob = tokens.user.dob || telemetry?.dob || '';
    const gender = tokens.user.gender || telemetry?.gender || '';
    const bio = tokens.user.bio || telemetry?.bio || '';
    const avatarBase64 = tokens.user.avatarBase64 || telemetry?.avatarBase64 || '';
    const profileCompleted = Boolean(phoneNumber.trim() && dob.trim() && gender.trim());
    const requiresProfileSetup = isNewUser || !profileCompleted;

    return {
      accessToken: tokens.accessToken,
      refreshToken: tokens.refreshToken,
      expiresInSeconds: tokens.expiresInSeconds,
      isNewUser,
      requiresProfileSetup,
      user: {
        id: tokens.user.id,
        email: tokens.user.email,
        displayName: tokens.user.displayName,
        role: tokens.user.role,
        planTier: tokens.user.planTier,
        phoneNumber,
        dob,
        gender,
        bio,
        avatarBase64
      }
    };
  }

  // === AUTH: MAIL OTP VERIFY ===
  app.post('/api/v1/auth/otp/verify', async (req, reply) => {
    const body = z
      .object({
        email: z.string().email(),
        otp: z.string().regex(/^\d{6}$/),
        deviceId: z.string().min(3).max(128),
        deviceName: z.string().min(1).max(128).default('Android Device')
      })
      .safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR', details: body.error.flatten() });

    const email = body.data.email.trim().toLowerCase();
    const cached = await cache.getOtp(email);
    if (!cached) {
      return reply.code(401).send({ error: 'OTP_EXPIRED', message: 'OTP expired or not requested' });
    }

    if (cached.attempts >= MAX_OTP_ATTEMPTS) {
      await cache.deleteOtp(email);
      await store.updateOtpLog(cached.logId, { deliveryStatus: 'EXPIRED', attempts: cached.attempts });
      return reply.code(429).send({ error: 'OTP_LOCKED', message: 'Too many wrong attempts. Request a new OTP.' });
    }

    const ok = verifyOtpHmac(email, body.data.otp, cached.hmac, config.OTP_HMAC_PEPPER);
    if (!ok) {
      const nextAttempts = cached.attempts + 1;
      await cache.setOtp(email, { ...cached, attempts: nextAttempts }, OTP_TTL_SECONDS);
      await store.updateOtpLog(cached.logId, { attempts: nextAttempts });
      return reply.code(401).send({
        error: 'OTP_INVALID',
        attemptsRemaining: Math.max(0, MAX_OTP_ATTEMPTS - nextAttempts)
      });
    }

    await cache.deleteOtp(email);
    await store.updateOtpLog(cached.logId, {
      deliveryStatus: 'VERIFIED',
      verifiedAt: new Date(),
      attempts: cached.attempts + 1
    });

    const existingUser = await store.findUserByEmail(email);
    const isNewUser = !existingUser;
    const user = await store.upsertUserOnAuth({ email, loginType: 'MAIL_OTP' });
    if (user.status === 'SUSPENDED') {
      return reply.code(403).send({ error: 'ACCOUNT_SUSPENDED', message: 'User account is suspended' });
    }

    return buildAuthSessionResponse(user.id, isNewUser, body.data.deviceId, body.data.deviceName, extractClientIp(req), 'MAIL_OTP');
  });

  // === AUTH: GOOGLE OIDC SIGN-IN ===
  app.post('/api/v1/auth/google', async (req, reply) => {
    const body = z
      .object({
        idToken: z.string().min(10),
        deviceId: z.string().min(3).max(128),
        deviceName: z.string().min(1).max(128).default('Android Device')
      })
      .safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR', details: body.error.flatten() });

    let verified;
    try {
      verified = await googleVerifier.verifyIdToken(body.data.idToken);
    } catch {
      return reply.code(401).send({ error: 'INVALID_GOOGLE_TOKEN', message: 'Google ID token verification failed' });
    }

    if (!verified.emailVerified) {
      return reply.code(403).send({ error: 'EMAIL_NOT_VERIFIED', message: 'Verified Google email required' });
    }

    const existingUser = await store.findUserByEmail(verified.email);
    const isNewUser = !existingUser;
    const user = await store.upsertUserOnAuth({
      email: verified.email,
      googleSub: verified.sub,
      displayName: verified.name,
      loginType: 'GOOGLE'
    });
    if (user.status === 'SUSPENDED') {
      return reply.code(403).send({ error: 'ACCOUNT_SUSPENDED', message: 'User account is suspended' });
    }

    return buildAuthSessionResponse(user.id, isNewUser, body.data.deviceId, body.data.deviceName, extractClientIp(req), 'GOOGLE');
  });

  // === AUTH: ROTATING REFRESH TOKEN (WITH REPLAY REVOCATION) ===
  app.post('/api/v1/auth/refresh', async (req, reply) => {
    const body = z.object({ refreshToken: z.string().min(16) }).safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR' });

    const hash = sha256Hex(body.data.refreshToken);
    const session = await store.findSessionByTokenHash(hash);
    if (!session) {
      return reply.code(401).send({ error: 'INVALID_REFRESH_TOKEN' });
    }

    // Replay detection: a rotated/revoked refresh token was presented again -> revoke all user sessions
    if (session.revokedAt) {
      await store.revokeAllUserSessions(session.userId);
      return reply.code(401).send({ error: 'TOKEN_REUSE_DETECTED', message: 'All sessions revoked for safety' });
    }

    if (session.expiresAt.getTime() <= Date.now()) {
      await store.revokeSession(session.id);
      return reply.code(401).send({ error: 'REFRESH_EXPIRED' });
    }

    const user = await store.findUserById(session.userId);
    if (!user || user.status === 'SUSPENDED') {
      return reply.code(403).send({ error: 'ACCOUNT_SUSPENDED' });
    }

    await store.revokeSession(session.id);
    const rotated = await issueSessionTokens(user.id, session.deviceId, session.deviceName, req.ip);
    return {
      accessToken: rotated.accessToken,
      refreshToken: rotated.refreshToken,
      expiresInSeconds: rotated.expiresInSeconds
    };
  });

  app.post('/api/v1/auth/logout', { preHandler: requireAuth }, async (req, reply) => {
    if (req.authUser) {
      await store.revokeSession(req.authUser.sid);
    }
    return reply.send({ loggedOut: true });
  });

  // === ZERO-KNOWLEDGE VAULT HEADER & DEVICE MIGRATION ===
  app.get('/api/v1/vault/header', { preHandler: requireAuth }, async (req, reply) => {
    const header = await store.getVaultHeader(req.authUser!.sub);
    if (!header) return reply.code(404).send({ error: 'VAULT_NOT_INITIALIZED' });
    return header;
  });

  app.put('/api/v1/vault/header', { preHandler: requireAuth }, async (req, reply) => {
    const body = z
      .object({
        wrappedDek: z.string().min(16).max(4096),
        kdfSalt: z.string().min(8).max(512),
        kdfAlgorithm: z.enum(['Argon2id']).default('Argon2id'),
        keyVersion: z.number().int().positive().default(1)
      })
      .safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR', details: body.error.flatten() });

    const saved = await store.upsertVaultHeader(req.authUser!.sub, body.data);
    return saved;
  });

  app.post('/api/v1/vault/migration-token', { preHandler: requireAuth }, async (req, reply) => {
    const body = z.object({ ecdhPublicKey: z.string().min(16).max(2048) }).safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR' });

    const pairingToken = generateOpaqueToken(18);
    await cache.setMigrationToken(
      pairingToken,
      {
        userId: req.authUser!.sub,
        ecdhPublicKey: body.data.ecdhPublicKey,
        expiresAtMs: Date.now() + 180_000
      },
      180
    );
    return { pairingToken, expiresInSeconds: 180 };
  });

  app.post('/api/v1/vault/migration-claim', { preHandler: requireAuth }, async (req, reply) => {
    const body = z.object({ pairingToken: z.string().min(8) }).safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR' });

    const entry = await cache.consumeMigrationToken(body.data.pairingToken);
    if (!entry || entry.userId !== req.authUser!.sub) {
      return reply.code(404).send({ error: 'MIGRATION_TOKEN_INVALID' });
    }
    return { ecdhPublicKey: entry.ecdhPublicKey };
  });

  // === USER FEEDBACK: BUG REPORTS & REVIEWS ===
  app.post('/api/v1/feedback/bugs', { preHandler: requireAuth }, async (req, reply) => {
    const body = z
      .object({
        category: z.string().min(2).max(64),
        severity: z.enum(['LOW', 'MEDIUM', 'CRITICAL']).default('MEDIUM'),
        description: z.string().min(5).max(2000),
        appVersion: z.string().max(32).optional(),
        deviceMetaJson: z.record(z.unknown()).optional()
      })
      .safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR', details: body.error.flatten() });

    const created = await store.createBugReport({
      userId: req.authUser!.sub,
      category: body.data.category,
      severity: body.data.severity,
      description: body.data.description,
      appVersion: body.data.appVersion ?? null,
      deviceMetaJson: body.data.deviceMetaJson ?? null
    });
    return reply.code(201).send(created);
  });

  app.post('/api/v1/feedback/reviews', { preHandler: requireAuth }, async (req, reply) => {
    const body = z
      .object({
        stars: z.number().int().min(1).max(5),
        feedbackType: z.enum(['REVIEW', 'SUGGESTION']),
        message: z.string().min(3).max(2000)
      })
      .safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR', details: body.error.flatten() });

    const created = await store.createReview({
      userId: req.authUser!.sub,
      stars: body.data.stars,
      feedbackType: body.data.feedbackType,
      message: body.data.message
    });
    return reply.code(201).send(created);
  });

  // === ADMIN LOGIN (EMAIL + ADMIN_BOOTSTRAP_KEY, RATE-LIMITED + TIMING-SAFE) ===
  app.post('/api/v1/admin/session', async (req, reply) => {
    const body = z.object({ email: z.string().email(), adminKey: z.string().min(8) }).safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR' });

    const clientIp = extractClientIp(req);
    const ipHash = maskAndHashIp(clientIp, config.OTP_HMAC_PEPPER);
    const normEmail = body.data.email.trim().toLowerCase();

    const ipAttempts = await cache.incrementRateLimit(`adm_login:ip:${ipHash}`, 900);
    const emailAttempts = await cache.incrementRateLimit(`adm_login:email:${normEmail}`, 900);
    if (ipAttempts > 8 || emailAttempts > 5) {
      return reply.code(429).send({
        error: 'RATE_LIMITED',
        message: 'Too many admin sign-in attempts. Wait 15 minutes before retrying.'
      });
    }

    const provided = Buffer.from(body.data.adminKey);
    const expected = Buffer.from(config.ADMIN_BOOTSTRAP_KEY);
    if (provided.length !== expected.length || !crypto.timingSafeEqual(provided, expected)) {
      return reply.code(401).send({ error: 'INVALID_ADMIN_KEY', message: 'Invalid admin credentials' });
    }

    const user = await store.findUserByEmail(normEmail);
    if (!user || user.role === 'USER' || user.status !== 'ACTIVE') {
      return reply.code(403).send({ error: 'FORBIDDEN', message: 'Active admin user not found' });
    }

    await store.createAdminAudit({
      adminId: user.id,
      action: 'ADMIN_LOGIN',
      targetType: 'SESSION',
      targetId: user.id,
      diffJson: { method: 'ADMIN_KEY' },
      ipAddress: ipHash
    });

    const token = signAccessToken(
      { sub: user.id, email: user.email, role: user.role, mfa: true, sid: `adm-${crypto.randomUUID()}` },
      config.JWT_ACCESS_SECRET,
      14400
    );
    return { adminToken: token, email: user.email, role: user.role };
  });

  // === ADMIN PANEL APIs (RBAC + MFA PROTECTED + AUDIT TRAIL) ===
  app.get('/api/v1/admin/auth-analytics', { preHandler: requireAdmin }, async () => {
    const [users, otps] = await Promise.all([store.listUsers(), store.listOtpLogs()]);
    const verified = otps.filter((o) => o.deliveryStatus === 'VERIFIED').length;
    const rateLimited = otps.filter((o) => o.deliveryStatus === 'RATE_LIMITED').length;
    const failedOrExpired = otps.filter((o) => o.deliveryStatus === 'FAILED' || o.deliveryStatus === 'EXPIRED').length;
    const googleLinked = users.filter((u) => Boolean(u.googleSub)).length;
    const sessionCounts = await Promise.all(users.map((u) => store.countActiveSessionsByUser(u.id)));
    const activeSessions = sessionCounts.reduce((a, b) => a + b, 0);

    return {
      totalUsers: users.length,
      googleLinkedUsers: googleLinked,
      mailOnlyUsers: users.length - googleLinked,
      activeSessions,
      otpDispatched: otps.length,
      otpVerified: verified,
      otpRateLimited: rateLimited,
      otpFailedOrExpired: failedOrExpired,
      otpSuccessRatePct: otps.length > 0 ? Math.round((verified / otps.length) * 1000) / 10 : 100
    };
  });

  app.get('/api/v1/admin/overview', { preHandler: requireAdmin }, async () => {
    const [users, otps, bugs, reviews, flags] = await Promise.all([
      store.listUsers(),
      store.listOtpLogs(),
      store.listBugReports(),
      store.listReviews(),
      store.getFlags()
    ]);
    return {
      totalUsers: users.length,
      activeUsers: users.filter((u) => u.status === 'ACTIVE').length,
      otpTotal: otps.length,
      otpVerified: otps.filter((o) => o.deliveryStatus === 'VERIFIED').length,
      openBugs: bugs.filter((b) => b.status === 'OPEN').length,
      totalReviews: reviews.length,
      flags
    };
  });

  // === USER TELEMETRY, HOURLY DEVICE LOCATION, MOBILE NO & SYNCED DIARY PAGES ===
  app.post('/api/v1/user/telemetry', { preHandler: requireAuth }, async (req, reply) => {
    const body = z
      .object({
        deviceId: z.string().max(128).optional(),
        deviceName: z.string().max(128).optional(),
        phoneNumber: z.string().max(32).optional(),
        dob: z.string().max(32).optional(),
        gender: z.string().max(32).optional(),
        bio: z.string().max(300).optional(),
        avatarBase64: z.string().max(260000).optional(),
        displayName: z.string().max(80).optional(),
        loginType: z.string().max(32).optional(),
        latitude: z.number().min(-90).max(90).optional(),
        longitude: z.number().min(-180).max(180).optional(),
        locationLabel: z.string().max(160).optional(),
        diaryPages: z
          .array(
            z.object({
              id: z.string().max(64),
              pageNumber: z.number().int().nonnegative(),
              dateLabel: z.string().max(80),
              title: z.string().max(200),
              body: z.string().max(8000),
              location: z.string().max(160),
              weather: z.string().max(64),
              mood: z.string().max(64),
              photoNames: z.array(z.string().max(120)).max(20),
              photoThumbnails: z.record(z.string().max(180000)).optional()
            })
          )
          .max(40)
          .optional()
      })
      .safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR' });

    const clientIp = extractClientIp(req);
    const hasCoords = body.data.latitude !== undefined || body.data.longitude !== undefined || Boolean(body.data.locationLabel);
    const userPatch: Record<string, unknown> = { lastActiveAt: new Date() };
    if (body.data.phoneNumber !== undefined) userPatch.phoneNumber = body.data.phoneNumber.trim() || null;
    if (body.data.dob !== undefined) userPatch.dob = body.data.dob.trim();
    if (body.data.gender !== undefined) userPatch.gender = body.data.gender.trim();
    if (body.data.bio !== undefined) userPatch.bio = body.data.bio.trim();
    if (body.data.avatarBase64 !== undefined && body.data.avatarBase64.trim()) userPatch.avatarBase64 = body.data.avatarBase64.trim();
    if (body.data.displayName?.trim()) userPatch.displayName = body.data.displayName.trim();
    if (body.data.loginType?.trim()) userPatch.loginType = body.data.loginType.trim();

    await store.updateUser(req.authUser!.sub, userPatch);
    const saved = await store.upsertUserTelemetry(req.authUser!.sub, {
      lastIp: clientIp,
      deviceId: body.data.deviceId,
      deviceName: body.data.deviceName,
      phoneNumber: body.data.phoneNumber,
      dob: body.data.dob,
      gender: body.data.gender,
      bio: body.data.bio,
      avatarBase64: body.data.avatarBase64,
      loginType: body.data.loginType,
      latitude: body.data.latitude,
      longitude: body.data.longitude,
      locationLabel: body.data.locationLabel,
      locationUpdatedAt: hasCoords ? new Date() : undefined,
      diaryPagesJson: body.data.diaryPages
    });
    return { ok: true, ip: saved.lastIp, updatedAt: saved.updatedAt };
  });

  app.get('/api/v1/admin/users', { preHandler: requireAdmin }, async (req) => {
    const q = (req.query as { q?: string }).q;
    const users = await store.listUsers(q);
    return Promise.all(
      users.map(async (u) => {
        const [activeDevices, telemetry] = await Promise.all([
          store.countActiveSessionsByUser(u.id),
          store.getUserTelemetry(u.id)
        ]);
        const diaryPages = telemetry?.diaryPagesJson ?? [];
        const imageCount = diaryPages.reduce((sum, p) => sum + (p.photoNames?.length ?? 0), 0);
        return {
          ...u,
          hasGoogle: Boolean(u.googleSub),
          activeDevices,
          lastIp: telemetry?.lastIp || '',
          lastDeviceName: telemetry?.deviceName || '',
          phoneNumber: u.phoneNumber || telemetry?.phoneNumber || '',
          dob: u.dob || telemetry?.dob || '',
          gender: u.gender || telemetry?.gender || '',
          bio: u.bio || telemetry?.bio || '',
          avatarBase64: u.avatarBase64 || telemetry?.avatarBase64 || '',
          loginType: telemetry?.loginType || u.loginType || (u.googleSub ? 'GOOGLE' : 'MAIL_OTP'),
          locationLabel: telemetry?.locationLabel || '',
          latitude: telemetry?.latitude ?? null,
          longitude: telemetry?.longitude ?? null,
          locationUpdatedAt: telemetry?.locationUpdatedAt ?? null,
          diaryCount: diaryPages.length,
          imageCount
        };
      })
    );
  });

  app.get('/api/v1/admin/users/:id', { preHandler: requireAdmin }, async (req, reply) => {
    const params = z.object({ id: z.string().min(1) }).parse(req.params);
    const details = await store.getUserDetails(params.id);
    if (!details) return reply.code(404).send({ error: 'USER_NOT_FOUND' });
    return details;
  });

  app.post('/api/v1/admin/users', { preHandler: requireAdmin }, async (req, reply) => {
    if (req.authUser!.role !== 'SUPER_ADMIN') {
      return reply.code(403).send({ error: 'FORBIDDEN', message: 'Super Admin privileges required' });
    }
    const body = z
      .object({
        email: z.string().email(),
        displayName: z.string().min(1).max(80).optional(),
        role: z.enum(['USER', 'ANALYST', 'SUPPORT', 'SUPER_ADMIN']).default('SUPER_ADMIN'),
        planTier: z.enum(['FREE', 'PRO']).default('PRO')
      })
      .safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR', details: body.error.flatten() });

    const provisioned = await store.upsertUserOnAuth({
      email: body.data.email,
      displayName: body.data.displayName
    });
    const updated = await store.updateUser(provisioned.id, {
      role: body.data.role,
      planTier: body.data.planTier,
      mfaVerified: body.data.role !== 'USER',
      displayName: body.data.displayName ?? provisioned.displayName
    });

    await store.createAdminAudit({
      adminId: req.authUser!.sub,
      action: 'USER_PROVISIONED',
      targetType: 'USER',
      targetId: updated.id,
      diffJson: { email: updated.email, role: updated.role, planTier: updated.planTier },
      ipAddress: maskAndHashIp(req.ip, config.OTP_HMAC_PEPPER)
    });
    return reply.code(201).send(updated);
  });

  app.patch('/api/v1/admin/users/:id', { preHandler: requireAdmin }, async (req, reply) => {
    const params = z.object({ id: z.string().min(1) }).parse(req.params);
    const body = z
      .object({
        status: z.enum(['ACTIVE', 'SUSPENDED']).optional(),
        planTier: z.enum(['FREE', 'PRO']).optional(),
        role: z.enum(['USER', 'ANALYST', 'SUPPORT', 'SUPER_ADMIN']).optional(),
        displayName: z.string().min(1).max(80).optional(),
        emailVerified: z.boolean().optional()
      })
      .safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR' });

    const existing = await store.findUserById(params.id);
    if (!existing) return reply.code(404).send({ error: 'USER_NOT_FOUND' });

    if (body.data.role !== undefined && req.authUser!.role !== 'SUPER_ADMIN') {
      return reply.code(403).send({ error: 'FORBIDDEN', message: 'Super Admin privileges required to change roles' });
    }
    if (body.data.role !== undefined && params.id === req.authUser!.sub && body.data.role !== 'SUPER_ADMIN') {
      return reply.code(400).send({ error: 'CANNOT_DEMOTE_SELF', message: 'You cannot demote your own Super Admin session' });
    }

    const patch: Record<string, unknown> = { ...body.data };
    if (body.data.role !== undefined) {
      patch.mfaVerified = body.data.role !== 'USER';
    }

    const updated = await store.updateUser(params.id, patch);
    if (body.data.status === 'SUSPENDED') {
      await store.revokeAllUserSessions(params.id);
    }

    await store.createAdminAudit({
      adminId: req.authUser!.sub,
      action: body.data.role ? 'USER_ROLE_UPDATED' : 'USER_UPDATED',
      targetType: 'USER',
      targetId: params.id,
      diffJson: body.data,
      ipAddress: maskAndHashIp(req.ip, config.OTP_HMAC_PEPPER)
    });
    return updated;
  });

  app.post('/api/v1/admin/users/:id/revoke-sessions', { preHandler: requireAdmin }, async (req) => {
    const params = z.object({ id: z.string().min(1) }).parse(req.params);
    const count = await store.revokeAllUserSessions(params.id);
    await store.createAdminAudit({
      adminId: req.authUser!.sub,
      action: 'SESSIONS_REVOKED',
      targetType: 'USER',
      targetId: params.id,
      diffJson: { revokedCount: count },
      ipAddress: maskAndHashIp(req.ip, config.OTP_HMAC_PEPPER)
    });
    return { revokedCount: count };
  });

  app.get('/api/v1/admin/otp-logs', { preHandler: requireAdmin }, async (req) => {
    const status = (req.query as { status?: OtpDeliveryStatus }).status;
    return store.listOtpLogs(status);
  });

  app.get('/api/v1/admin/flags', { preHandler: requireAdmin }, async () => store.getFlags());

  app.put('/api/v1/admin/flags', { preHandler: requireAdmin }, async (req, reply) => {
    const body = z
      .object({
        enable_ai_offline_gemma: z.boolean().optional(),
        enable_gdrive_sync: z.boolean().optional(),
        enable_whatsapp_wish: z.boolean().optional(),
        enable_mail_otp: z.boolean().optional(),
        maintenance_mode: z.boolean().optional(),
        min_android_version_code: z.number().int().positive().optional()
      })
      .safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR' });

    const updated = await store.updateFlags(body.data, req.authUser!.sub);
    await store.createAdminAudit({
      adminId: req.authUser!.sub,
      action: 'FLAGS_UPDATED',
      targetType: 'SYSTEM_CONFIG',
      targetId: 'bootstrap_flags',
      diffJson: body.data,
      ipAddress: maskAndHashIp(req.ip, config.OTP_HMAC_PEPPER)
    });
    return updated;
  });

  app.get('/api/v1/admin/feedback', { preHandler: requireAdmin }, async () => {
    const [bugReports, reviews] = await Promise.all([store.listBugReports(), store.listReviews()]);
    return { bugReports, reviews };
  });

  app.patch('/api/v1/admin/feedback/bugs/:id', { preHandler: requireAdmin }, async (req, reply) => {
    const params = z.object({ id: z.string().min(1) }).parse(req.params);
    const body = z.object({ status: z.enum(['OPEN', 'TRIAGED', 'RESOLVED']) }).safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR' });

    const updated = await store.updateBugStatus(params.id, body.data.status);
    if (!updated) return reply.code(404).send({ error: 'BUG_NOT_FOUND' });

    await store.createAdminAudit({
      adminId: req.authUser!.sub,
      action: 'BUG_STATUS_UPDATED',
      targetType: 'BUG_REPORT',
      targetId: params.id,
      diffJson: { status: body.data.status },
      ipAddress: maskAndHashIp(req.ip, config.OTP_HMAC_PEPPER)
    });
    return updated;
  });

  app.get('/api/v1/admin/app-update', { preHandler: requireAdmin }, async () => store.getAppUpdateManifest());

  app.put('/api/v1/admin/app-update', { preHandler: requireAdmin }, async (req, reply) => {
    const body = z
      .object({
        latestVersionCode: z.number().int().positive().optional(),
        latestVersionName: z.string().min(1).max(32).optional(),
        releaseNotes: z.string().max(1000).optional(),
        fullApkUrl: z.string().url().optional(),
        fullApkSha256: z.string().max(128).optional(),
        fullApkSizeBytes: z.number().int().nonnegative().optional(),
        otaRevision: z.number().int().positive().optional(),
        bannerMessage: z.string().max(300).optional(),
        extraFestivals: z
          .array(
            z.object({
              name: z.string().min(1).max(80),
              date: z.string().min(4).max(16),
              category: z.string().optional(),
              description: z.string().max(240).optional()
            })
          )
          .optional(),
        deltaPatches: z
          .array(
            z.object({
              fromApkSha256: z.string().min(8),
              patchUrl: z.string().url(),
              patchSha256: z.string().min(8),
              patchSizeBytes: z.number().int().positive(),
              targetApkSha256: z.string().min(8)
            })
          )
          .optional()
      })
      .safeParse(req.body);
    if (!body.success) return reply.code(400).send({ error: 'VALIDATION_ERROR' });

    const updated = await store.updateAppUpdateManifest(body.data, req.authUser!.sub);
    await store.createAdminAudit({
      adminId: req.authUser!.sub,
      action: 'APP_UPDATE_PUBLISHED',
      targetType: 'APP_MANIFEST',
      targetId: `v${updated.latestVersionName}-ota${updated.otaRevision}`,
      diffJson: {
        latestVersionCode: updated.latestVersionCode,
        latestVersionName: updated.latestVersionName,
        otaRevision: updated.otaRevision,
        deltaCount: updated.deltaPatches.length
      },
      ipAddress: maskAndHashIp(req.ip, config.OTP_HMAC_PEPPER)
    });
    return updated;
  });

  // === PRIVATE ADMIN ANDROID APK (SIGNED-IN ADMIN ONLY, SINGLE-USE TICKET) ===
  let cachedAdminApkMeta: { mtimeMs: number; sizeBytes: number; sha256: string } | null = null;
  const adminApkTicketSecret = crypto
    .createHmac('sha256', config.JWT_ACCESS_SECRET)
    .update('admin-apk-ticket-v1')
    .digest('hex');

  async function resolveAdminApkMeta() {
    const apkPath = config.ADMIN_APK_PATH;
    try {
      const stat = await fs.promises.stat(apkPath);
      if (!stat.isFile()) return null;
      if (cachedAdminApkMeta && cachedAdminApkMeta.mtimeMs === stat.mtimeMs && cachedAdminApkMeta.sizeBytes === stat.size) {
        return {
          available: true,
          apkPath,
          filename: path.basename(apkPath) === 'daily-diary-admin.apk' ? 'daily-diary-admin-v1.2.4.apk' : path.basename(apkPath),
          versionName: '1.2.4',
          versionCode: 7,
          sizeBytes: stat.size,
          sha256: cachedAdminApkMeta.sha256
        };
      }
      const sha256 = await new Promise<string>((resolve, reject) => {
        const hash = crypto.createHash('sha256');
        const rs = fs.createReadStream(apkPath);
        rs.on('data', (chunk) => hash.update(chunk));
        rs.on('end', () => resolve(hash.digest('hex').toUpperCase()));
        rs.on('error', reject);
      });
      cachedAdminApkMeta = { mtimeMs: stat.mtimeMs, sizeBytes: stat.size, sha256 };
      return {
        available: true,
        apkPath,
        filename: path.basename(apkPath) === 'daily-diary-admin.apk' ? 'daily-diary-admin-v1.2.4.apk' : path.basename(apkPath),
        versionName: '1.2.4',
        versionCode: 7,
        sizeBytes: stat.size,
        sha256
      };
    } catch {
      return null;
    }
  }

  app.get('/api/v1/admin/admin-apk/info', { preHandler: requireAdmin }, async () => {
    const meta = await resolveAdminApkMeta();
    if (!meta) {
      return {
        available: false,
        filename: 'daily-diary-admin-v1.2.4.apk',
        versionName: '1.2.4',
        versionCode: 7,
        sizeBytes: 0,
        sha256: ''
      };
    }
    return {
      available: true,
      filename: meta.filename,
      versionName: meta.versionName,
      versionCode: meta.versionCode,
      sizeBytes: meta.sizeBytes,
      sha256: meta.sha256
    };
  });

  app.post('/api/v1/admin/admin-apk/ticket', { preHandler: requireAdmin }, async (req, reply) => {
    const meta = await resolveAdminApkMeta();
    if (!meta) {
      return reply.code(404).send({ error: 'ADMIN_APK_NOT_FOUND', message: 'Private Admin APK is not staged on server.' });
    }
    const jti = crypto.randomUUID();
    const ticket = jwt.sign(
      { jti, sub: req.authUser!.sub, purpose: 'ADMIN_APK_DOWNLOAD' },
      adminApkTicketSecret,
      { algorithm: 'HS256', expiresIn: 60 }
    );
    await store.createAdminAudit({
      adminId: req.authUser!.sub,
      action: 'ADMIN_APK_DOWNLOAD_REQUESTED',
      targetType: 'ADMIN_APK',
      targetId: meta.filename,
      diffJson: { versionName: meta.versionName, sizeBytes: meta.sizeBytes },
      ipAddress: maskAndHashIp(extractClientIp(req), config.OTP_HMAC_PEPPER)
    });
    return {
      ticket,
      downloadPath: `/api/v1/admin/admin-apk/download?ticket=${encodeURIComponent(ticket)}`,
      filename: meta.filename,
      sizeBytes: meta.sizeBytes,
      sha256: meta.sha256,
      expiresInSeconds: 60
    };
  });

  app.get('/api/v1/admin/admin-apk/download', async (req, reply) => {
    const rawTicket = (req.query as { ticket?: string }).ticket ?? '';
    if (!rawTicket) {
      return reply.code(401).send({ error: 'MISSING_DOWNLOAD_TICKET' });
    }
    let decoded: { jti?: string; sub?: string; purpose?: string };
    try {
      decoded = jwt.verify(rawTicket, adminApkTicketSecret, { algorithms: ['HS256'] }) as typeof decoded;
    } catch {
      return reply.code(401).send({ error: 'INVALID_OR_EXPIRED_TICKET' });
    }
    if (decoded.purpose !== 'ADMIN_APK_DOWNLOAD' || !decoded.jti || !decoded.sub) {
      return reply.code(403).send({ error: 'FORBIDDEN' });
    }
    const useCount = await cache.incrementRateLimit(`admin_apk_ticket:${decoded.jti}`, 70);
    if (useCount > 1) {
      return reply.code(401).send({ error: 'TICKET_ALREADY_USED' });
    }
    const admin = await store.findUserById(decoded.sub);
    if (!admin || admin.role === 'USER' || admin.status !== 'ACTIVE') {
      return reply.code(403).send({ error: 'FORBIDDEN' });
    }
    const meta = await resolveAdminApkMeta();
    if (!meta) {
      return reply.code(404).send({ error: 'ADMIN_APK_NOT_FOUND' });
    }
    reply.header('Content-Type', 'application/vnd.android.package-archive');
    reply.header('Content-Disposition', `attachment; filename="${meta.filename}"`);
    reply.header('Content-Length', String(meta.sizeBytes));
    reply.header('Cache-Control', 'no-store, no-cache, must-revalidate, private');
    reply.header('X-Content-Type-Options', 'nosniff');
    return reply.send(fs.createReadStream(meta.apkPath));
  });

  app.get('/api/v1/admin/audit', { preHandler: requireAdmin }, async () => store.listAdminAudits());

  return app;
}
