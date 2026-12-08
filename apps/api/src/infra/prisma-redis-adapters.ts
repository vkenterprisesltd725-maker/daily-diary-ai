import { PrismaClient, type Prisma } from '@prisma/client';
import { Redis } from 'ioredis';
import nodemailer from 'nodemailer';
import { OAuth2Client } from 'google-auth-library';
import type {
  AdminAuditRecord,
  AdminUserDetailsRecord,
  AppStore,
  AppUpdateManifestRecord,
  BootstrapFlags,
  BugReportRecord,
  BugStatus,
  EmailService,
  GoogleTokenVerifier,
  MigrationTokenEntry,
  OtpCache,
  OtpDeliveryStatus,
  OtpEntry,
  OtpLogRecord,
  SessionRecord,
  SyncedDiaryPage,
  UserRecord,
  UserReviewRecord,
  UserTelemetryRecord,
  VaultHeaderRecord
} from '../core/types.js';
import type { AppConfig } from '../config/env.js';

const DEFAULT_UPDATE_MANIFEST: AppUpdateManifestRecord = {
  latestVersionCode: 2,
  latestVersionName: '1.1.0',
  releaseNotes: 'Full Indian Festival Calendar, Events & Birthday Reminders, and Smart Delta Auto-Updates.',
  fullApkUrl: 'https://api.vikalabs.in/downloads/daily-diary-ai-v1.0.0.apk',
  fullApkSha256: '',
  fullApkSizeBytes: 0,
  otaRevision: 1,
  bannerMessage: '',
  extraFestivals: [],
  deltaPatches: [],
  updatedAt: new Date(0).toISOString()
};

const DEFAULT_FLAGS: BootstrapFlags = {
  enable_ai_offline_gemma: true,
  enable_gdrive_sync: true,
  enable_whatsapp_wish: true,
  enable_mail_otp: true,
  maintenance_mode: false,
  min_android_version_code: 1
};

export class PrismaAppStore implements AppStore {
  constructor(private readonly prisma: PrismaClient) {}

  async ping(): Promise<boolean> {
    await this.prisma.$queryRaw`SELECT 1`;
    return true;
  }

  async findUserById(id: string): Promise<UserRecord | null> {
    return this.prisma.user.findUnique({ where: { id } });
  }

  async findUserByEmail(email: string): Promise<UserRecord | null> {
    return this.prisma.user.findUnique({ where: { email: email.trim().toLowerCase() } });
  }

  async findUserByGoogleSub(googleSub: string): Promise<UserRecord | null> {
    return this.prisma.user.findUnique({ where: { googleSub } });
  }

  async upsertUserOnAuth(input: {
    email: string;
    googleSub?: string;
    displayName?: string;
    loginType?: string;
    phoneNumber?: string;
  }): Promise<UserRecord> {
    const email = input.email.trim().toLowerCase();
    const existing = await this.findUserByEmail(email);
    const derivedLogin = input.loginType ?? (input.googleSub ? 'GOOGLE' : 'MAIL_OTP');
    if (existing) {
      return this.prisma.user.update({
        where: { id: existing.id },
        data: {
          emailVerified: true,
          googleSub: existing.googleSub ?? input.googleSub ?? null,
          displayName: input.displayName ?? existing.displayName,
          phoneNumber: input.phoneNumber ?? existing.phoneNumber,
          loginType: input.loginType ?? (input.googleSub ? 'GOOGLE' : existing.loginType),
          lastActiveAt: new Date()
        }
      });
    }
    return this.prisma.user.create({
      data: {
        email,
        emailVerified: true,
        googleSub: input.googleSub ?? null,
        displayName: input.displayName ?? email.split('@')[0],
        phoneNumber: input.phoneNumber ?? null,
        loginType: derivedLogin
      }
    });
  }

  async updateUser(
    id: string,
    patch: Partial<
      Pick<
        UserRecord,
        'status' | 'planTier' | 'displayName' | 'phoneNumber' | 'dob' | 'gender' | 'bio' | 'avatarBase64' | 'loginType' | 'role' | 'emailVerified' | 'mfaVerified' | 'lastActiveAt'
      >
    >
  ): Promise<UserRecord> {
    return this.prisma.user.update({ where: { id }, data: patch });
  }

  async listUsers(query?: string): Promise<UserRecord[]> {
    const q = query?.trim();
    return this.prisma.user.findMany({
      where: q ? { OR: [{ email: { contains: q, mode: 'insensitive' } }, { displayName: { contains: q, mode: 'insensitive' } }] } : undefined,
      orderBy: { createdAt: 'desc' },
      take: 100
    });
  }

  async getUserTelemetry(userId: string): Promise<UserTelemetryRecord | null> {
    const row = await this.prisma.userTelemetry.findUnique({ where: { userId } });
    if (!row) return null;
    return {
      ...row,
      diaryPagesJson: Array.isArray(row.diaryPagesJson) ? (row.diaryPagesJson as unknown as SyncedDiaryPage[]) : []
    };
  }

  async upsertUserTelemetry(
    userId: string,
    patch: Partial<Omit<UserTelemetryRecord, 'userId' | 'updatedAt'>>
  ): Promise<UserTelemetryRecord> {
    const cur = await this.getUserTelemetry(userId);
    const nextData = {
      lastIp: patch.lastIp ?? cur?.lastIp ?? '',
      deviceName: patch.deviceName ?? cur?.deviceName ?? '',
      deviceId: patch.deviceId ?? cur?.deviceId ?? '',
      loginType: patch.loginType ?? cur?.loginType ?? 'MAIL_OTP',
      phoneNumber: patch.phoneNumber ?? cur?.phoneNumber ?? '',
      dob: patch.dob ?? cur?.dob ?? '',
      gender: patch.gender ?? cur?.gender ?? '',
      bio: patch.bio ?? cur?.bio ?? '',
      avatarBase64: patch.avatarBase64 ?? cur?.avatarBase64 ?? '',
      latitude: patch.latitude !== undefined ? patch.latitude : (cur?.latitude ?? null),
      longitude: patch.longitude !== undefined ? patch.longitude : (cur?.longitude ?? null),
      locationLabel: patch.locationLabel ?? cur?.locationLabel ?? '',
      locationUpdatedAt: patch.locationUpdatedAt !== undefined ? patch.locationUpdatedAt : (cur?.locationUpdatedAt ?? null),
      diaryPagesJson: (patch.diaryPagesJson ?? cur?.diaryPagesJson ?? []) as unknown as Prisma.InputJsonValue
    };
    const row = await this.prisma.userTelemetry.upsert({
      where: { userId },
      create: { userId, ...nextData },
      update: nextData
    });
    return {
      ...row,
      diaryPagesJson: Array.isArray(row.diaryPagesJson) ? (row.diaryPagesJson as unknown as SyncedDiaryPage[]) : []
    };
  }

  async getUserDetails(userId: string): Promise<AdminUserDetailsRecord | null> {
    const user = await this.prisma.user.findUnique({ where: { id: userId } });
    if (!user) return null;
    const now = new Date();
    const [sessions, vaultHeader, telemetry, bugCount, reviewCount, otpCount] = await Promise.all([
      this.prisma.userSession.findMany({
        where: { userId },
        orderBy: { createdAt: 'desc' },
        take: 25
      }),
      this.prisma.vaultHeader.findUnique({ where: { userId } }),
      this.getUserTelemetry(userId),
      this.prisma.bugReport.count({ where: { userId } }),
      this.prisma.userReview.count({ where: { userId } }),
      this.prisma.otpLog.count({ where: { email: user.email } })
    ]);
    const activeDevices = sessions.filter((s) => !s.revokedAt && s.expiresAt > now).length;
    return {
      ...user,
      activeDevices,
      hasGoogle: Boolean(user.googleSub),
      sessions,
      bugCount,
      reviewCount,
      otpCount,
      vaultKeyVersion: vaultHeader?.keyVersion ?? null,
      vaultKdfAlgorithm: vaultHeader?.kdfAlgorithm ?? null,
      telemetry
    };
  }

  async countActiveSessionsByUser(userId: string): Promise<number> {
    return this.prisma.userSession.count({
      where: { userId, revokedAt: null, expiresAt: { gt: new Date() } }
    });
  }

  async createSession(input: Omit<SessionRecord, 'id' | 'createdAt' | 'revokedAt'>): Promise<SessionRecord> {
    return this.prisma.userSession.create({ data: input });
  }

  async findSessionByTokenHash(refreshTokenHash: string): Promise<SessionRecord | null> {
    return this.prisma.userSession.findUnique({ where: { refreshTokenHash } });
  }

  async revokeSession(id: string): Promise<void> {
    await this.prisma.userSession.updateMany({ where: { id, revokedAt: null }, data: { revokedAt: new Date() } });
  }

  async revokeAllUserSessions(userId: string): Promise<number> {
    const res = await this.prisma.userSession.updateMany({
      where: { userId, revokedAt: null },
      data: { revokedAt: new Date() }
    });
    return res.count;
  }

  async getVaultHeader(userId: string): Promise<VaultHeaderRecord | null> {
    return this.prisma.vaultHeader.findUnique({ where: { userId } });
  }

  async upsertVaultHeader(userId: string, data: Omit<VaultHeaderRecord, 'userId' | 'updatedAt'>): Promise<VaultHeaderRecord> {
    return this.prisma.vaultHeader.upsert({
      where: { userId },
      create: { userId, ...data },
      update: data
    });
  }

  async createOtpLog(input: Omit<OtpLogRecord, 'id' | 'createdAt' | 'verifiedAt'>): Promise<OtpLogRecord> {
    return this.prisma.otpLog.create({ data: input });
  }

  async updateOtpLog(
    id: string,
    patch: Partial<Pick<OtpLogRecord, 'deliveryStatus' | 'providerMsgId' | 'attempts' | 'verifiedAt'>>
  ): Promise<void> {
    await this.prisma.otpLog.update({ where: { id }, data: patch });
  }

  async listOtpLogs(status?: OtpDeliveryStatus): Promise<OtpLogRecord[]> {
    return this.prisma.otpLog.findMany({
      where: status ? { deliveryStatus: status } : undefined,
      orderBy: { createdAt: 'desc' },
      take: 100
    });
  }

  async createBugReport(input: Omit<BugReportRecord, 'id' | 'createdAt' | 'status'>): Promise<BugReportRecord> {
    const row = await this.prisma.bugReport.create({
      data: {
        ...input,
        deviceMetaJson: (input.deviceMetaJson ?? undefined) as Prisma.InputJsonValue | undefined
      }
    });
    return { ...row, deviceMetaJson: row.deviceMetaJson as Record<string, unknown> | null };
  }

  async listBugReports(): Promise<BugReportRecord[]> {
    const rows = await this.prisma.bugReport.findMany({ orderBy: { createdAt: 'desc' }, take: 100 });
    return rows.map((r) => ({ ...r, deviceMetaJson: r.deviceMetaJson as Record<string, unknown> | null }));
  }

  async updateBugStatus(id: string, status: BugStatus): Promise<BugReportRecord | null> {
    const row = await this.prisma.bugReport.update({ where: { id }, data: { status } }).catch(() => null);
    return row ? { ...row, deviceMetaJson: row.deviceMetaJson as Record<string, unknown> | null } : null;
  }

  async createReview(input: Omit<UserReviewRecord, 'id' | 'createdAt'>): Promise<UserReviewRecord> {
    return this.prisma.userReview.create({ data: input });
  }

  async listReviews(): Promise<UserReviewRecord[]> {
    return this.prisma.userReview.findMany({ orderBy: { createdAt: 'desc' }, take: 100 });
  }

  async getFlags(): Promise<BootstrapFlags> {
    const row = await this.prisma.systemConfig.findUnique({ where: { key: 'bootstrap_flags' } });
    return row ? { ...DEFAULT_FLAGS, ...(row.valueJson as Partial<BootstrapFlags>) } : DEFAULT_FLAGS;
  }

  async updateFlags(patch: Partial<BootstrapFlags>, updatedBy: string): Promise<BootstrapFlags> {
    const next = { ...(await this.getFlags()), ...patch };
    await this.prisma.systemConfig.upsert({
      where: { key: 'bootstrap_flags' },
      create: { key: 'bootstrap_flags', valueJson: next as unknown as Prisma.InputJsonValue, updatedBy },
      update: { valueJson: next as unknown as Prisma.InputJsonValue, updatedBy }
    });
    return next;
  }

  async getAppUpdateManifest(): Promise<AppUpdateManifestRecord> {
    const row = await this.prisma.systemConfig.findUnique({ where: { key: 'app_update_manifest' } });
    return row ? { ...DEFAULT_UPDATE_MANIFEST, ...(row.valueJson as Partial<AppUpdateManifestRecord>) } : { ...DEFAULT_UPDATE_MANIFEST };
  }

  async updateAppUpdateManifest(
    patch: Partial<Omit<AppUpdateManifestRecord, 'updatedAt'>>,
    updatedBy: string
  ): Promise<AppUpdateManifestRecord> {
    const cur = await this.getAppUpdateManifest();
    const next: AppUpdateManifestRecord = {
      ...cur,
      ...patch,
      updatedAt: new Date().toISOString()
    };
    await this.prisma.systemConfig.upsert({
      where: { key: 'app_update_manifest' },
      create: { key: 'app_update_manifest', valueJson: next as unknown as Prisma.InputJsonValue, updatedBy },
      update: { valueJson: next as unknown as Prisma.InputJsonValue, updatedBy }
    });
    return next;
  }

  async createAdminAudit(input: Omit<AdminAuditRecord, 'id' | 'createdAt'>): Promise<AdminAuditRecord> {
    const row = await this.prisma.adminAuditLog.create({
      data: { ...input, diffJson: input.diffJson as Prisma.InputJsonValue }
    });
    return { ...row, diffJson: row.diffJson as Record<string, unknown> };
  }

  async listAdminAudits(): Promise<AdminAuditRecord[]> {
    const rows = await this.prisma.adminAuditLog.findMany({ orderBy: { createdAt: 'desc' }, take: 100 });
    return rows.map((r) => ({ ...r, diffJson: r.diffJson as Record<string, unknown> }));
  }
}

export class RedisOtpCache implements OtpCache {
  constructor(private readonly redis: Redis) {}

  async ping(): Promise<boolean> {
    return (await this.redis.ping()) === 'PONG';
  }

  async incrementRateLimit(key: string, windowSeconds: number): Promise<number> {
    const count = await this.redis.incr(`rl:${key}`);
    if (count === 1) await this.redis.expire(`rl:${key}`, windowSeconds);
    return count;
  }

  async setOtp(email: string, entry: OtpEntry, ttlSeconds: number): Promise<void> {
    await this.redis.set(`otp:${email.toLowerCase()}`, JSON.stringify(entry), 'EX', ttlSeconds);
  }

  async getOtp(email: string): Promise<OtpEntry | null> {
    const raw = await this.redis.get(`otp:${email.toLowerCase()}`);
    return raw ? (JSON.parse(raw) as OtpEntry) : null;
  }

  async deleteOtp(email: string): Promise<void> {
    await this.redis.del(`otp:${email.toLowerCase()}`);
  }

  async setMigrationToken(token: string, entry: MigrationTokenEntry, ttlSeconds: number): Promise<void> {
    await this.redis.set(`mig:${token}`, JSON.stringify(entry), 'EX', ttlSeconds);
  }

  async consumeMigrationToken(token: string): Promise<MigrationTokenEntry | null> {
    const key = `mig:${token}`;
    const raw = await this.redis.get(key);
    if (!raw) return null;
    await this.redis.del(key);
    return JSON.parse(raw) as MigrationTokenEntry;
  }
}

export interface MailTransportLike {
  sendMail(mailOptions: {
    from: string;
    to: string;
    subject: string;
    text: string;
  }): Promise<{ messageId: string }>;
}

export class SmtpEmailService implements EmailService {
  private primaryTransporter?: MailTransportLike;
  private backupTransporter?: MailTransportLike;

  constructor(
    private readonly config: AppConfig,
    transportFactory: (opts: {
      host: string;
      port: number;
      secure: boolean;
      auth?: { user: string; pass?: string };
      connectionTimeout: number;
      greetingTimeout: number;
    }) => MailTransportLike = (opts) => nodemailer.createTransport(opts)
  ) {
    if (config.SMTP_HOST) {
      this.primaryTransporter = transportFactory({
        host: config.SMTP_HOST,
        port: config.SMTP_PORT,
        secure: config.SMTP_PORT === 465,
        auth: config.SMTP_USER ? { user: config.SMTP_USER, pass: config.SMTP_PASS } : undefined,
        connectionTimeout: 10_000,
        greetingTimeout: 10_000
      });
    }
    if (config.BACKUP_SMTP_HOST) {
      this.backupTransporter = transportFactory({
        host: config.BACKUP_SMTP_HOST,
        port: config.BACKUP_SMTP_PORT,
        secure: config.BACKUP_SMTP_PORT === 465,
        auth: config.BACKUP_SMTP_USER
          ? { user: config.BACKUP_SMTP_USER, pass: config.BACKUP_SMTP_PASS }
          : undefined,
        connectionTimeout: 10_000,
        greetingTimeout: 10_000
      });
    }
  }

  async sendOtp(email: string, code: string): Promise<{ messageId: string }> {
    const subject = `${code} is your Daily Diary AI login code`;
    const text = `Your one-time Daily Diary AI login code is ${code}. It expires in 5 minutes. Never share this code.`;

    let primaryError: unknown;
    if (this.primaryTransporter) {
      try {
        const info = await this.primaryTransporter.sendMail({
          from: this.config.SMTP_FROM,
          to: email,
          subject,
          text
        });
        return { messageId: info.messageId };
      } catch (err) {
        primaryError = err;
        console.warn('[OTP] Primary custom domain SMTP failed; attempting backup SMTP:', (err as Error)?.message ?? err);
      }
    }

    if (this.backupTransporter) {
      const backupFrom = this.config.BACKUP_SMTP_FROM || (this.config.BACKUP_SMTP_USER ? `Daily Diary AI <${this.config.BACKUP_SMTP_USER}>` : this.config.SMTP_FROM);
      const info = await this.backupTransporter.sendMail({
        from: backupFrom,
        to: email,
        subject,
        text
      });
      return { messageId: `backup:${info.messageId}` };
    }

    throw primaryError ?? new Error('No SMTP provider configured');
  }
}

export class GoogleOidcVerifier implements GoogleTokenVerifier {
  private client: OAuth2Client;
  constructor(private readonly clientId: string) {
    this.client = new OAuth2Client(clientId);
  }

  async verifyIdToken(idToken: string) {
    const ticket = await this.client.verifyIdToken({ idToken, audience: this.clientId });
    const payload = ticket.getPayload();
    if (!payload || !payload.email || !payload.sub) {
      throw new Error('Malformed Google OIDC payload');
    }
    return {
      sub: payload.sub,
      email: payload.email,
      emailVerified: Boolean(payload.email_verified),
      name: payload.name
    };
  }
}
