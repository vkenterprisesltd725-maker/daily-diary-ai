import { PrismaClient } from '@prisma/client';
import { Redis } from 'ioredis';
import { loadConfig } from './config/env.js';
import { buildApp } from './app.js';
import {
  GoogleOidcVerifier,
  PrismaAppStore,
  RedisOtpCache,
  SmtpEmailService
} from './infra/prisma-redis-adapters.js';

async function main() {
  const config = loadConfig();
  if (!config.DATABASE_URL || !config.REDIS_URL) {
    throw new Error('DATABASE_URL and REDIS_URL must be configured in production environment');
  }

  const prisma = new PrismaClient();
  const redis = new Redis(config.REDIS_URL);

  const app = await buildApp({
    config,
    store: new PrismaAppStore(prisma),
    cache: new RedisOtpCache(redis),
    emailService: new SmtpEmailService(config),
    googleVerifier: new GoogleOidcVerifier(config.GOOGLE_CLIENT_ID)
  });

  const shutdown = async () => {
    await app.close();
    await prisma.$disconnect();
    redis.disconnect();
    process.exit(0);
  };

  process.on('SIGINT', shutdown);
  process.on('SIGTERM', shutdown);

  await app.listen({ port: config.PORT, host: config.HOST });
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
