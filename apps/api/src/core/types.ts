export type UserRole = 'USER' | 'ANALYST' | 'SUPPORT' | 'SUPER_ADMIN';
export type PlanTier = 'FREE' | 'PRO';
export type AccountStatus = 'ACTIVE' | 'SUSPENDED';
export type OtpDeliveryStatus = 'QUEUED' | 'SENT' | 'VERIFIED' | 'EXPIRED' | 'RATE_LIMITED' | 'FAILED';
export type BugSeverity = 'LOW' | 'MEDIUM' | 'CRITICAL';
export type BugStatus = 'OPEN' | 'TRIAGED' | 'RESOLVED';
export type FeedbackType = 'REVIEW' | 'SUGGESTION';

export interface SyncedDiaryPage {
  id: string;
  pageNumber: number;
  dateLabel: string;
  title: string;
  body: string;
  location: string;
  weather: string;
  mood: string;
  photoNames: string[];
  photoThumbnails?: Record<string, string>;
}

export interface UserTelemetryRecord {
  userId: string;
  lastIp: string;
  deviceName: string;
  deviceId: string;
  loginType: string;
  phoneNumber: string;
  dob: string;
  gender: string;
  bio: string;
  avatarBase64: string;
  latitude: number | null;
  longitude: number | null;
  locationLabel: string;
  locationUpdatedAt: Date | null;
  diaryPagesJson: SyncedDiaryPage[];
  updatedAt: Date;
}

export interface UserRecord {
  id: string;
  email: string;
  emailVerified: boolean;
  googleSub: string | null;
  displayName: string;
  phoneNumber: string | null;
  dob: string;
  gender: string;
  bio: string;
  avatarBase64: string;
  loginType: string;
  role: UserRole;
  planTier: PlanTier;
  status: AccountStatus;
  mfaVerified: boolean;
  createdAt: Date;
  lastActiveAt: Date;
}

export interface AdminUserDetailsRecord extends UserRecord {
  activeDevices: number;
  hasGoogle: boolean;
  sessions: SessionRecord[];
  bugCount: number;
  reviewCount: number;
  otpCount: number;
  vaultKeyVersion: number | null;
  vaultKdfAlgorithm: string | null;
  telemetry: UserTelemetryRecord | null;
}

export interface SessionRecord {
  id: string;
  userId: string;
  deviceId: string;
  deviceName: string;
  refreshTokenHash: string;
  lastIp: string;
  expiresAt: Date;
  revokedAt: Date | null;
  createdAt: Date;
}

export interface VaultHeaderRecord {
  userId: string;
  wrappedDek: string;
  kdfSalt: string;
  kdfAlgorithm: string;
  keyVersion: number;
  updatedAt: Date;
}

export interface OtpLogRecord {
  id: string;
  email: string;
  ipHash: string;
  purpose: string;
  deliveryStatus: OtpDeliveryStatus;
  providerMsgId: string | null;
  attempts: number;
  verifiedAt: Date | null;
  createdAt: Date;
}

export interface BugReportRecord {
  id: string;
  userId: string;
  category: string;
  severity: BugSeverity;
  description: string;
  appVersion: string | null;
  deviceMetaJson: Record<string, unknown> | null;
  status: BugStatus;
  createdAt: Date;
}

export interface UserReviewRecord {
  id: string;
  userId: string;
  stars: number;
  feedbackType: FeedbackType;
  message: string;
  createdAt: Date;
}

export interface AdminAuditRecord {
  id: string;
  adminId: string;
  action: string;
  targetType: string;
  targetId: string;
  diffJson: Record<string, unknown>;
  ipAddress: string;
  createdAt: Date;
}

export interface BootstrapFlags {
  enable_ai_offline_gemma: boolean;
  enable_gdrive_sync: boolean;
  enable_whatsapp_wish: boolean;
  enable_mail_otp: boolean;
  maintenance_mode: boolean;
  min_android_version_code: number;
}

export interface AppDeltaPatchEntry {
  fromApkSha256: string;
  patchUrl: string;
  patchSha256: string;
  patchSizeBytes: number;
  targetApkSha256: string;
}

export interface AppUpdateManifestRecord {
  latestVersionCode: number;
  latestVersionName: string;
  releaseNotes: string;
  fullApkUrl: string;
  fullApkSha256: string;
  fullApkSizeBytes: number;
  otaRevision: number;
  bannerMessage: string;
  extraFestivals: Array<{ name: string; date: string; category?: string; description?: string }>;
  deltaPatches: AppDeltaPatchEntry[];
  updatedAt: string;
}

export interface OtpEntry {
  hmac: string;
  attempts: number;
  logId: string;
  expiresAtMs: number;
}

export interface MigrationTokenEntry {
  userId: string;
  ecdhPublicKey: string;
  expiresAtMs: number;
}

export interface AppStore {
  ping(): Promise<boolean>;
  findUserById(id: string): Promise<UserRecord | null>;
  findUserByEmail(email: string): Promise<UserRecord | null>;
  findUserByGoogleSub(sub: string): Promise<UserRecord | null>;
  upsertUserOnAuth(input: {
    email: string;
    googleSub?: string;
    displayName?: string;
    loginType?: string;
    phoneNumber?: string;
  }): Promise<UserRecord>;
  updateUser(
    id: string,
    patch: Partial<
      Pick<
        UserRecord,
        'status' | 'planTier' | 'displayName' | 'phoneNumber' | 'loginType' | 'role' | 'emailVerified' | 'mfaVerified' | 'lastActiveAt'
      >
    >
  ): Promise<UserRecord>;
  listUsers(query?: string): Promise<UserRecord[]>;
  getUserDetails(userId: string): Promise<AdminUserDetailsRecord | null>;
  getUserTelemetry(userId: string): Promise<UserTelemetryRecord | null>;
  upsertUserTelemetry(
    userId: string,
    patch: Partial<Omit<UserTelemetryRecord, 'userId' | 'updatedAt'>>
  ): Promise<UserTelemetryRecord>;
  countActiveSessionsByUser(userId: string): Promise<number>;

  createSession(input: Omit<SessionRecord, 'id' | 'createdAt' | 'revokedAt'>): Promise<SessionRecord>;
  findSessionByTokenHash(hash: string): Promise<SessionRecord | null>;
  revokeSession(id: string): Promise<void>;
  revokeAllUserSessions(userId: string): Promise<number>;

  getVaultHeader(userId: string): Promise<VaultHeaderRecord | null>;
  upsertVaultHeader(userId: string, data: Omit<VaultHeaderRecord, 'userId' | 'updatedAt'>): Promise<VaultHeaderRecord>;

  createOtpLog(input: Omit<OtpLogRecord, 'id' | 'createdAt' | 'verifiedAt'>): Promise<OtpLogRecord>;
  updateOtpLog(id: string, patch: Partial<Pick<OtpLogRecord, 'deliveryStatus' | 'providerMsgId' | 'attempts' | 'verifiedAt'>>): Promise<void>;
  listOtpLogs(status?: OtpDeliveryStatus): Promise<OtpLogRecord[]>;

  createBugReport(input: Omit<BugReportRecord, 'id' | 'createdAt' | 'status'>): Promise<BugReportRecord>;
  listBugReports(): Promise<BugReportRecord[]>;
  updateBugStatus(id: string, status: BugStatus): Promise<BugReportRecord | null>;

  createReview(input: Omit<UserReviewRecord, 'id' | 'createdAt'>): Promise<UserReviewRecord>;
  listReviews(): Promise<UserReviewRecord[]>;

  getFlags(): Promise<BootstrapFlags>;
  updateFlags(patch: Partial<BootstrapFlags>, updatedBy: string): Promise<BootstrapFlags>;

  getAppUpdateManifest(): Promise<AppUpdateManifestRecord>;
  updateAppUpdateManifest(
    patch: Partial<Omit<AppUpdateManifestRecord, 'updatedAt'>>,
    updatedBy: string
  ): Promise<AppUpdateManifestRecord>;

  createAdminAudit(input: Omit<AdminAuditRecord, 'id' | 'createdAt'>): Promise<AdminAuditRecord>;
  listAdminAudits(): Promise<AdminAuditRecord[]>;
}

export interface OtpCache {
  ping(): Promise<boolean>;
  incrementRateLimit(key: string, windowSeconds: number): Promise<number>;
  setOtp(email: string, entry: OtpEntry, ttlSeconds: number): Promise<void>;
  getOtp(email: string): Promise<OtpEntry | null>;
  deleteOtp(email: string): Promise<void>;
  setMigrationToken(token: string, entry: MigrationTokenEntry, ttlSeconds: number): Promise<void>;
  consumeMigrationToken(token: string): Promise<MigrationTokenEntry | null>;
}

export interface EmailService {
  sendOtp(email: string, code: string): Promise<{ messageId: string }>;
}

export interface GoogleTokenVerifier {
  verifyIdToken(idToken: string): Promise<{ sub: string; email: string; emailVerified: boolean; name?: string }>;
}

export interface AccessTokenPayload {
  sub: string;
  email: string;
  role: UserRole;
  mfa: boolean;
  sid: string;
}
