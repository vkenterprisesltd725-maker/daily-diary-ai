export function getApiBase(): string {
  const configured = process.env.NEXT_PUBLIC_API_URL?.trim();
  if (configured && configured.startsWith('https://')) {
    return configured.replace(/\/+$/, '');
  }
  if (typeof window !== 'undefined') {
    const host = window.location.hostname;
    if (host !== 'localhost' && host !== '127.0.0.1') {
      return window.location.origin;
    }
  }
  return configured || 'http://127.0.0.1:4000';
}

export class ApiHttpError extends Error {
  status: number;
  constructor(message: string, status: number) {
    super(message);
    this.status = status;
  }
}

export interface OverviewResponse {
  totalUsers: number;
  activeUsers: number;
  otpTotal: number;
  otpVerified: number;
  openBugs: number;
  totalReviews: number;
  flags: BootstrapFlags;
}

export interface BootstrapFlags {
  enable_ai_offline_gemma: boolean;
  enable_gdrive_sync: boolean;
  enable_whatsapp_wish: boolean;
  enable_mail_otp: boolean;
  maintenance_mode: boolean;
  min_android_version_code: number;
}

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

export interface UserTelemetryInfo {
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
  locationUpdatedAt: string | null;
  diaryPagesJson: SyncedDiaryPage[];
  updatedAt: string;
}

export interface AdminUser {
  id: string;
  email: string;
  displayName: string;
  role: 'USER' | 'ANALYST' | 'SUPPORT' | 'SUPER_ADMIN';
  planTier: 'FREE' | 'PRO';
  status: 'ACTIVE' | 'SUSPENDED';
  emailVerified: boolean;
  mfaVerified: boolean;
  hasGoogle: boolean;
  activeDevices: number;
  phoneNumber?: string;
  dob?: string;
  gender?: string;
  bio?: string;
  avatarBase64?: string;
  loginType?: string;
  lastIp?: string;
  lastDeviceName?: string;
  locationLabel?: string;
  latitude?: number | null;
  longitude?: number | null;
  locationUpdatedAt?: string | null;
  diaryCount?: number;
  imageCount?: number;
  createdAt: string;
  lastActiveAt: string;
}

export interface UserSessionDetail {
  id: string;
  deviceId: string;
  deviceName: string;
  lastIp: string;
  revokedAt: string | null;
  expiresAt: string;
  createdAt: string;
}

export interface AdminUserDetails extends AdminUser {
  sessions: UserSessionDetail[];
  bugCount: number;
  reviewCount: number;
  otpCount: number;
  vaultKeyVersion: number | null;
  vaultKdfAlgorithm: string | null;
  telemetry: UserTelemetryInfo | null;
}

export interface OtpLogItem {
  id: string;
  email: string;
  deliveryStatus: string;
  ipHash: string;
  attempts: number;
  createdAt: string;
}

export interface BugReportItem {
  id: string;
  userId: string;
  category: string;
  severity: string;
  description: string;
  status: 'OPEN' | 'TRIAGED' | 'RESOLVED';
  createdAt: string;
}

export interface ReviewItem {
  id: string;
  userId: string;
  stars: number;
  feedbackType: string;
  message: string;
  createdAt: string;
}

export interface AuditItem {
  id: string;
  adminId: string;
  action: string;
  targetType: string;
  targetId: string;
  diffJson: Record<string, unknown>;
  createdAt: string;
}

export interface AppUpdateManifestAdmin {
  latestVersionCode: number;
  latestVersionName: string;
  releaseNotes: string;
  fullApkUrl: string;
  fullApkSha256: string;
  fullApkSizeBytes: number;
  otaRevision: number;
  bannerMessage: string;
  extraFestivals: Array<{ name: string; date: string; category?: string; description?: string }>;
  deltaPatches: Array<{
    fromApkSha256: string;
    patchUrl: string;
    patchSha256: string;
    patchSizeBytes: number;
    targetApkSha256: string;
  }>;
  updatedAt: string;
}

export interface AdminApkInfo {
  available: boolean;
  filename: string;
  versionName: string;
  versionCode: number;
  sizeBytes: number;
  sha256: string;
}

export interface AdminApkTicket {
  ticket: string;
  downloadPath: string;
  filename: string;
  sizeBytes: number;
  sha256: string;
  expiresInSeconds: number;
}

async function req<T>(path: string, token: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`${getApiBase()}${path}`, {
    ...init,
    cache: 'no-store',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(init?.headers || {})
    }
  });
  if (!res.ok) {
    const err = await res.json().catch(() => ({ message: res.statusText }));
    throw new ApiHttpError(err.message || err.error || `HTTP ${res.status}`, res.status);
  }
  return res.json() as Promise<T>;
}

export interface AuthAnalytics {
  totalUsers: number;
  googleLinkedUsers: number;
  mailOnlyUsers: number;
  activeSessions: number;
  otpDispatched: number;
  otpVerified: number;
  otpRateLimited: number;
  otpFailedOrExpired: number;
  otpSuccessRatePct: number;
}

export interface AdminSessionProfile {
  sub: string;
  email: string;
  role: string;
  mfa: boolean;
  iat?: number;
  exp?: number;
}

export function decodeAdminProfileFromJwt(token: string): AdminSessionProfile | null {
  try {
    const part = token.split('.')[1];
    if (!part) return null;
    const norm = part.replace(/-/g, '+').replace(/_/g, '/');
    const json = JSON.parse(atob(norm)) as Partial<AdminSessionProfile>;
    if (!json.email || !json.role || !json.sub) return null;
    return {
      sub: json.sub,
      email: json.email,
      role: json.role,
      mfa: Boolean(json.mfa),
      iat: json.iat,
      exp: json.exp
    };
  } catch {
    return null;
  }
}

export const AdminApi = {
  signInWithKey: (email: string, adminKey: string) =>
    req<{ adminToken: string; email: string; role: string }>('/api/v1/admin/session', '', {
      method: 'POST',
      body: JSON.stringify({ email, adminKey })
    }),
  mintDevToken: () => req<{ adminToken: string; email: string }>('/api/v1/dev/admin-token', '', { method: 'POST', body: '{}' }),
  getAuthAnalytics: (token: string) => req<AuthAnalytics>('/api/v1/admin/auth-analytics', token),
  getOverview: (token: string) => req<OverviewResponse>('/api/v1/admin/overview', token),
  getUsers: (token: string, q = '') => req<AdminUser[]>(`/api/v1/admin/users?q=${encodeURIComponent(q)}`, token),
  getUserDetails: (token: string, id: string) => req<AdminUserDetails>(`/api/v1/admin/users/${id}`, token),
  createOrPromoteUser: (
    token: string,
    body: { email: string; displayName?: string; role: 'USER' | 'ANALYST' | 'SUPPORT' | 'SUPER_ADMIN'; planTier: 'FREE' | 'PRO' }
  ) => req<AdminUser>('/api/v1/admin/users', token, { method: 'POST', body: JSON.stringify(body) }),
  patchUser: (
    token: string,
    id: string,
    body: Partial<Pick<AdminUser, 'status' | 'planTier' | 'role' | 'displayName' | 'emailVerified'>>
  ) => req<AdminUser>(`/api/v1/admin/users/${id}`, token, { method: 'PATCH', body: JSON.stringify(body) }),
  revokeSessions: (token: string, id: string) =>
    req<{ revokedCount: number }>(`/api/v1/admin/users/${id}/revoke-sessions`, token, { method: 'POST', body: '{}' }),
  getOtpLogs: (token: string, status = '') =>
    req<OtpLogItem[]>(`/api/v1/admin/otp-logs${status ? `?status=${encodeURIComponent(status)}` : ''}`, token),
  getFeedback: (token: string) =>
    req<{ bugReports: BugReportItem[]; reviews: ReviewItem[] }>('/api/v1/admin/feedback', token),
  patchBugStatus: (token: string, id: string, status: 'OPEN' | 'TRIAGED' | 'RESOLVED') =>
    req<BugReportItem>(`/api/v1/admin/feedback/bugs/${id}`, token, { method: 'PATCH', body: JSON.stringify({ status }) }),
  updateFlags: (token: string, patch: Partial<BootstrapFlags>) =>
    req<BootstrapFlags>('/api/v1/admin/flags', token, { method: 'PUT', body: JSON.stringify(patch) }),
  getAppUpdate: (token: string) => req<AppUpdateManifestAdmin>('/api/v1/admin/app-update', token),
  publishAppUpdate: (token: string, patch: Partial<Omit<AppUpdateManifestAdmin, 'updatedAt'>>) =>
    req<AppUpdateManifestAdmin>('/api/v1/admin/app-update', token, { method: 'PUT', body: JSON.stringify(patch) }),
  getAdminApkInfo: (token: string) => req<AdminApkInfo>('/api/v1/admin/admin-apk/info', token),
  createAdminApkTicket: (token: string) =>
    req<AdminApkTicket>('/api/v1/admin/admin-apk/ticket', token, { method: 'POST', body: '{}' }),
  getAudits: (token: string) => req<AuditItem[]>('/api/v1/admin/audit', token)
};
