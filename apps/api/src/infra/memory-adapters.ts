import crypto from 'node:crypto';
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

export class InMemoryAppStore implements AppStore {
  users = new Map<string, UserRecord>();
  telemetryMap = new Map<string, UserTelemetryRecord>();
  sessions = new Map<string, SessionRecord>();
  vaults = new Map<string, VaultHeaderRecord>();
  otpLogs: OtpLogRecord[] = [];
  bugs = new Map<string, BugReportRecord>();
  reviews: UserReviewRecord[] = [];
  audits: AdminAuditRecord[] = [];
  flags: BootstrapFlags = {
    enable_ai_offline_gemma: true,
    enable_gdrive_sync: true,
    enable_whatsapp_wish: true,
    enable_mail_otp: true,
    maintenance_mode: false,
    min_android_version_code: 1
  };
  appUpdateManifest: AppUpdateManifestRecord = {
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

  async ping(): Promise<boolean> { return true; }

  async findUserById(id: string): Promise<UserRecord | null> {
    return this.users.get(id) ?? null;
  }

  async findUserByEmail(email: string): Promise<UserRecord | null> {
    const norm = email.trim().toLowerCase();
    for (const u of this.users.values()) {
      if (u.email === norm) return u;
    }
    return null;
  }

  async findUserByGoogleSub(sub: string): Promise<UserRecord | null> {
    for (const u of this.users.values()) {
      if (u.googleSub === sub) return u;
    }
    return null;
  }

  async upsertUserOnAuth(input: {
    email: string;
    googleSub?: string;
    displayName?: string;
    loginType?: string;
    phoneNumber?: string;
  }): Promise<UserRecord> {
    const norm = input.email.trim().toLowerCase();
    const existing = await this.findUserByEmail(norm);
    const now = new Date();
    const derivedLogin = input.loginType ?? (input.googleSub ? 'GOOGLE' : 'MAIL_OTP');
    if (existing) {
      const updated: UserRecord = {
        ...existing,
        emailVerified: true,
        googleSub: existing.googleSub ?? input.googleSub ?? null,
        displayName: input.displayName ?? existing.displayName,
        phoneNumber: input.phoneNumber ?? existing.phoneNumber,
        loginType: input.loginType ?? (input.googleSub ? 'GOOGLE' : existing.loginType),
        lastActiveAt: now
      };
      this.users.set(updated.id, updated);
      return updated;
    }
    const created: UserRecord = {
      id: crypto.randomUUID(),
      email: norm,
      emailVerified: true,
      googleSub: input.googleSub ?? null,
      displayName: input.displayName ?? norm.split('@')[0],
      phoneNumber: input.phoneNumber ?? null,
      dob: '',
      gender: '',
      bio: '',
      avatarBase64: '',
      loginType: derivedLogin,
      role: 'USER',
      planTier: 'FREE',
      status: 'ACTIVE',
      mfaVerified: false,
      createdAt: now,
      lastActiveAt: now
    };
    this.users.set(created.id, created);
    return created;
  }

  async updateUser(
    id: string,
    patch: Partial<
      Pick<
        UserRecord,
        'status' | 'planTier' | 'displayName' | 'phoneNumber' | 'loginType' | 'role' | 'emailVerified' | 'mfaVerified' | 'lastActiveAt'
      >
    >
  ): Promise<UserRecord> {
    const cur = this.users.get(id);
    if (!cur) throw new Error('User not found');
    const next = { ...cur, ...patch };
    this.users.set(id, next);
    return next;
  }

  async listUsers(query?: string): Promise<UserRecord[]> {
    const q = (query ?? '').trim().toLowerCase();
    return [...this.users.values()]
      .filter((u) => !q || u.email.includes(q) || u.displayName.toLowerCase().includes(q))
      .sort((a, b) => b.createdAt.getTime() - a.createdAt.getTime());
  }

  async getUserTelemetry(userId: string): Promise<UserTelemetryRecord | null> {
    return this.telemetryMap.get(userId) ?? null;
  }

  async upsertUserTelemetry(
    userId: string,
    patch: Partial<Omit<UserTelemetryRecord, 'userId' | 'updatedAt'>>
  ): Promise<UserTelemetryRecord> {
    const cur = this.telemetryMap.get(userId);
    const next: UserTelemetryRecord = {
      userId,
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
      diaryPagesJson: (patch.diaryPagesJson ?? cur?.diaryPagesJson ?? []) as SyncedDiaryPage[],
      updatedAt: new Date()
    };
    this.telemetryMap.set(userId, next);
    return next;
  }

  async getUserDetails(userId: string): Promise<AdminUserDetailsRecord | null> {
    const user = this.users.get(userId);
    if (!user) return null;
    const now = Date.now();
    const sessions = [...this.sessions.values()]
      .filter((s) => s.userId === userId)
      .sort((a, b) => b.createdAt.getTime() - a.createdAt.getTime());
    const activeDevices = sessions.filter((s) => !s.revokedAt && s.expiresAt.getTime() > now).length;
    const bugCount = [...this.bugs.values()].filter((b) => b.userId === userId).length;
    const reviewCount = this.reviews.filter((r) => r.userId === userId).length;
    const otpCount = this.otpLogs.filter((o) => o.email === user.email).length;
    const vault = this.vaults.get(userId);
    const telemetry = await this.getUserTelemetry(userId);
    return {
      ...user,
      activeDevices,
      hasGoogle: Boolean(user.googleSub),
      sessions,
      bugCount,
      reviewCount,
      otpCount,
      vaultKeyVersion: vault?.keyVersion ?? null,
      vaultKdfAlgorithm: vault?.kdfAlgorithm ?? null,
      telemetry
    };
  }

  async countActiveSessionsByUser(userId: string): Promise<number> {
    const now = Date.now();
    let count = 0;
    for (const s of this.sessions.values()) {
      if (s.userId === userId && !s.revokedAt && s.expiresAt.getTime() > now) count++;
    }
    return count;
  }

  async createSession(input: Omit<SessionRecord, 'id' | 'createdAt' | 'revokedAt'>): Promise<SessionRecord> {
    const rec: SessionRecord = { ...input, id: crypto.randomUUID(), revokedAt: null, createdAt: new Date() };
    this.sessions.set(rec.id, rec);
    return rec;
  }

  async findSessionByTokenHash(hash: string): Promise<SessionRecord | null> {
    for (const s of this.sessions.values()) {
      if (s.refreshTokenHash === hash) return s;
    }
    return null;
  }

  async revokeSession(id: string): Promise<void> {
    const s = this.sessions.get(id);
    if (s && !s.revokedAt) {
      this.sessions.set(id, { ...s, revokedAt: new Date() });
    }
  }

  async revokeAllUserSessions(userId: string): Promise<number> {
    let n = 0;
    const now = new Date();
    for (const [id, s] of this.sessions.entries()) {
      if (s.userId === userId && !s.revokedAt) {
        this.sessions.set(id, { ...s, revokedAt: now });
        n++;
      }
    }
    return n;
  }

  async getVaultHeader(userId: string): Promise<VaultHeaderRecord | null> {
    return this.vaults.get(userId) ?? null;
  }

  async upsertVaultHeader(userId: string, data: Omit<VaultHeaderRecord, 'userId' | 'updatedAt'>): Promise<VaultHeaderRecord> {
    const rec: VaultHeaderRecord = { userId, ...data, updatedAt: new Date() };
    this.vaults.set(userId, rec);
    return rec;
  }

  async createOtpLog(input: Omit<OtpLogRecord, 'id' | 'createdAt' | 'verifiedAt'>): Promise<OtpLogRecord> {
    const rec: OtpLogRecord = { ...input, id: crypto.randomUUID(), verifiedAt: null, createdAt: new Date() };
    this.otpLogs.unshift(rec);
    return rec;
  }

  async updateOtpLog(
    id: string,
    patch: Partial<Pick<OtpLogRecord, 'deliveryStatus' | 'providerMsgId' | 'attempts' | 'verifiedAt'>>
  ): Promise<void> {
    const idx = this.otpLogs.findIndex((l) => l.id === id);
    if (idx >= 0) this.otpLogs[idx] = { ...this.otpLogs[idx], ...patch };
  }

  async listOtpLogs(status?: OtpDeliveryStatus): Promise<OtpLogRecord[]> {
    return status ? this.otpLogs.filter((l) => l.deliveryStatus === status) : [...this.otpLogs];
  }

  async createBugReport(input: Omit<BugReportRecord, 'id' | 'createdAt' | 'status'>): Promise<BugReportRecord> {
    const rec: BugReportRecord = { ...input, id: crypto.randomUUID(), status: 'OPEN', createdAt: new Date() };
    this.bugs.set(rec.id, rec);
    return rec;
  }

  async listBugReports(): Promise<BugReportRecord[]> {
    return [...this.bugs.values()].sort((a, b) => b.createdAt.getTime() - a.createdAt.getTime());
  }

  async updateBugStatus(id: string, status: BugStatus): Promise<BugReportRecord | null> {
    const b = this.bugs.get(id);
    if (!b) return null;
    const next = { ...b, status };
    this.bugs.set(id, next);
    return next;
  }

  async createReview(input: Omit<UserReviewRecord, 'id' | 'createdAt'>): Promise<UserReviewRecord> {
    const rec: UserReviewRecord = { ...input, id: crypto.randomUUID(), createdAt: new Date() };
    this.reviews.unshift(rec);
    return rec;
  }

  async listReviews(): Promise<UserReviewRecord[]> {
    return [...this.reviews];
  }

  async getFlags(): Promise<BootstrapFlags> {
    return { ...this.flags };
  }

  async updateFlags(patch: Partial<BootstrapFlags>): Promise<BootstrapFlags> {
    this.flags = { ...this.flags, ...patch };
    return { ...this.flags };
  }

  async getAppUpdateManifest(): Promise<AppUpdateManifestRecord> {
    return { ...this.appUpdateManifest };
  }

  async updateAppUpdateManifest(patch: Partial<Omit<AppUpdateManifestRecord, 'updatedAt'>>): Promise<AppUpdateManifestRecord> {
    this.appUpdateManifest = {
      ...this.appUpdateManifest,
      ...patch,
      updatedAt: new Date().toISOString()
    };
    return { ...this.appUpdateManifest };
  }

  async createAdminAudit(input: Omit<AdminAuditRecord, 'id' | 'createdAt'>): Promise<AdminAuditRecord> {
    const rec: AdminAuditRecord = { ...input, id: crypto.randomUUID(), createdAt: new Date() };
    this.audits.unshift(rec);
    return rec;
  }

  async listAdminAudits(): Promise<AdminAuditRecord[]> {
    return [...this.audits];
  }
}

export class InMemoryOtpCache implements OtpCache {
  private rateLimits = new Map<string, { count: number; expiresAt: number }>();
  private otps = new Map<string, OtpEntry>();
  private migrationTokens = new Map<string, MigrationTokenEntry>();

  async ping(): Promise<boolean> { return true; }

  async incrementRateLimit(key: string, windowSeconds: number): Promise<number> {
    const now = Date.now();
    const cur = this.rateLimits.get(key);
    if (!cur || cur.expiresAt <= now) {
      this.rateLimits.set(key, { count: 1, expiresAt: now + windowSeconds * 1000 });
      return 1;
    }
    cur.count += 1;
    return cur.count;
  }

  async setOtp(email: string, entry: OtpEntry, ttlSeconds: number): Promise<void> {
    this.otps.set(email.toLowerCase(), { ...entry, expiresAtMs: Date.now() + ttlSeconds * 1000 });
  }

  async getOtp(email: string): Promise<OtpEntry | null> {
    const key = email.toLowerCase();
    const item = this.otps.get(key);
    if (!item) return null;
    if (item.expiresAtMs <= Date.now()) {
      this.otps.delete(key);
      return null;
    }
    return item;
  }

  async deleteOtp(email: string): Promise<void> {
    this.otps.delete(email.toLowerCase());
  }

  async setMigrationToken(token: string, entry: MigrationTokenEntry, ttlSeconds: number): Promise<void> {
    this.migrationTokens.set(token, { ...entry, expiresAtMs: Date.now() + ttlSeconds * 1000 });
  }

  async consumeMigrationToken(token: string): Promise<MigrationTokenEntry | null> {
    const item = this.migrationTokens.get(token);
    if (!item) return null;
    this.migrationTokens.delete(token);
    return item.expiresAtMs > Date.now() ? item : null;
  }
}

export class CapturingEmailService implements EmailService {
  sent: Array<{ email: string; code: string; messageId: string }> = [];

  async sendOtp(email: string, code: string): Promise<{ messageId: string }> {
    const messageId = `dev-${crypto.randomUUID()}`;
    this.sent.push({ email, code, messageId });
    return { messageId };
  }
}

export class StubGoogleVerifier implements GoogleTokenVerifier {
  constructor(private readonly tokens: Record<string, { sub: string; email: string; emailVerified: boolean; name?: string }> = {}) {}

  async verifyIdToken(idToken: string) {
    const found = this.tokens[idToken];
    if (!found) throw new Error('Invalid Google ID token');
    return found;
  }
}
