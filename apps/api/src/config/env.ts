import { z } from 'zod';

const envSchema = z.object({
  NODE_ENV: z.enum(['development', 'test', 'production']).default('development'),
  PORT: z.coerce.number().int().positive().default(4000),
  HOST: z.string().default('0.0.0.0'),
  DATABASE_URL: z.string().optional(),
  REDIS_URL: z.string().optional(),
  JWT_ACCESS_SECRET: z.string().min(16).default('dev-only-jwt-secret-change-in-oci-prod'),
  OTP_HMAC_PEPPER: z.string().min(16).default('dev-only-otp-pepper-change-in-oci-prod'),
  ADMIN_BOOTSTRAP_KEY: z.string().min(12).default('dev-admin-key-change-me'),
  ADMIN_APK_PATH: z.string().default('/opt/daily-diary-ai/private-releases/daily-diary-admin.apk'),
  ALLOWED_ORIGINS: z
    .string()
    .default('https://diary.vikalabs.in,https://vikalabs.in,https://www.vikalabs.in,https://api.vikalabs.in'),
  GOOGLE_CLIENT_ID: z.string().default('dev-google-client-id'),
  SMTP_HOST: z.string().optional(),
  SMTP_PORT: z.coerce.number().int().positive().default(587),
  SMTP_USER: z.string().optional(),
  SMTP_PASS: z.string().optional(),
  SMTP_FROM: z.string().default('Daily Diary AI <no-reply@vikalabs.in>'),
  BACKUP_SMTP_HOST: z.string().optional(),
  BACKUP_SMTP_PORT: z.coerce.number().int().positive().default(465),
  BACKUP_SMTP_USER: z.string().optional(),
  BACKUP_SMTP_PASS: z.string().optional(),
  BACKUP_SMTP_FROM: z.string().optional()
});

export type AppConfig = z.infer<typeof envSchema>;

export function loadConfig(raw: Record<string, string | undefined> = process.env): AppConfig {
  return envSchema.parse(raw);
}
