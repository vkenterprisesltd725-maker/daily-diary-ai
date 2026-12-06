import { loadConfig } from './config/env.js';
import { buildApp } from './app.js';
import { signAccessToken } from './core/crypto.js';
import {
  CapturingEmailService,
  InMemoryAppStore,
  InMemoryOtpCache,
  StubGoogleVerifier
} from './infra/memory-adapters.js';

/**
 * Local Zero-Docker Development Server:
 * Seeds sample users, OTP logs, bug reports, reviews, and prints a ready-to-use Admin JWT
 * so the Next.js Admin Panel and Android client can test locally before deploying to OCI.
 */
async function main() {
  const config = loadConfig({ ...process.env, NODE_ENV: 'development' });
  const store = new InMemoryAppStore();
  const cache = new InMemoryOtpCache();
  const emailService = new CapturingEmailService();

  const origSend = emailService.sendOtp.bind(emailService);
  emailService.sendOtp = async (email: string, code: string) => {
    const res = await origSend(email, code);
    console.log(`[DEV MAIL OTP] To: ${email} | Code: ${code}`);
    return res;
  };

  const admin = await store.upsertUserOnAuth({ email: 'admin@dailydiary.local', displayName: 'Root Admin' });
  await store.updateUser(admin.id, { role: 'SUPER_ADMIN', mfaVerified: true, planTier: 'PRO' });

  const u1 = await store.upsertUserOnAuth({ email: 'alex.morgan@gmail.com', displayName: 'Alex Morgan' });
  const u2 = await store.upsertUserOnAuth({ email: 'priya.nair@gmail.com', displayName: 'Priya Nair' });

  await store.createOtpLog({
    email: u1.email,
    ipHash: '103.21.xx.14',
    purpose: 'LOGIN',
    deliveryStatus: 'VERIFIED',
    providerMsgId: 'dev-seed-1',
    attempts: 1
  });
  await store.createOtpLog({
    email: u2.email,
    ipHash: '49.36.xx.88',
    purpose: 'LOGIN',
    deliveryStatus: 'SENT',
    providerMsgId: 'dev-seed-2',
    attempts: 0
  });

  await store.createBugReport({
    userId: u1.id,
    category: 'AI Bot / Recap',
    severity: 'MEDIUM',
    description: 'Recap image strip needs smooth snap fling on 4GB phone.',
    appVersion: '1.0.0',
    deviceMetaJson: { ramGb: 4, abi: 'arm64-v8a' }
  });

  await store.createReview({
    userId: u2.id,
    stars: 5,
    feedbackType: 'REVIEW',
    message: 'Cozy Paper Liquid Glass UI and offline Gemma privacy feel great!'
  });

  const devAdminToken = signAccessToken(
    { sub: admin.id, email: admin.email, role: 'SUPER_ADMIN', mfa: true, sid: 'dev-admin-sid' },
    config.JWT_ACCESS_SECRET,
    86400
  );

  const app = await buildApp({
    config,
    store,
    cache,
    emailService,
    googleVerifier: new StubGoogleVerifier({
      'dev-google-token': { sub: 'google-dev-1', email: 'alex.morgan@gmail.com', emailVerified: true, name: 'Alex Morgan' }
    })
  });

  // Dev helper endpoint to mint an Admin JWT locally (disabled in production)
  app.post('/api/v1/dev/admin-token', async () => ({
    adminToken: devAdminToken,
    email: admin.email
  }));

  await app.listen({ port: config.PORT, host: config.HOST });
  console.log(`Daily Diary AI Dev API listening on http://127.0.0.1:${config.PORT}`);
  console.log(`Dev Admin Token: ${devAdminToken}`);
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
