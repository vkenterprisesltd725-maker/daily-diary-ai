'use client';

import { useCallback, useEffect, useState } from 'react';
import {
  AdminApi,
  ApiHttpError,
  getApiBase,
  type AdminApkInfo,
  type AdminUser,
  type AdminUserDetails,
  type AppUpdateManifestAdmin,
  type AuditItem,
  type AuthAnalytics,
  type BootstrapFlags,
  type BugReportItem,
  type OtpLogItem,
  type OverviewResponse,
  type ReviewItem
} from '@/lib/api';

type Section = 'overview' | 'users' | 'otp' | 'feedback' | 'flags' | 'audit';

const IS_PROD = process.env.NODE_ENV === 'production';

export default function AdminDashboardPage() {
  const [token, setToken] = useState('');
  const [adminEmail, setAdminEmail] = useState('');
  const [adminKey, setAdminKey] = useState('');
  const [tokenInput, setTokenInput] = useState('');
  const [section, setSection] = useState<Section>('overview');
  const [overview, setOverview] = useState<OverviewResponse | null>(null);
  const [analytics, setAnalytics] = useState<AuthAnalytics | null>(null);
  const [users, setUsers] = useState<AdminUser[]>([]);
  const [userQuery, setUserQuery] = useState('');
  const [selectedUser, setSelectedUser] = useState<AdminUserDetails | null>(null);
  const [newAdminEmail, setNewAdminEmail] = useState('');
  const [newAdminName, setNewAdminName] = useState('');
  const [newAdminRole, setNewAdminRole] = useState<'SUPER_ADMIN' | 'SUPPORT' | 'ANALYST'>('SUPER_ADMIN');
  const [otpLogs, setOtpLogs] = useState<OtpLogItem[]>([]);
  const [bugs, setBugs] = useState<BugReportItem[]>([]);
  const [reviews, setReviews] = useState<ReviewItem[]>([]);
  const [audits, setAudits] = useState<AuditItem[]>([]);
  const [appUpdate, setAppUpdate] = useState<AppUpdateManifestAdmin | null>(null);
  const [adminApk, setAdminApk] = useState<AdminApkInfo | null>(null);
  const [downloadingApk, setDownloadingApk] = useState(false);
  const [loading, setLoading] = useState(false);
  const [lastSyncedAt, setLastSyncedAt] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadAll = useCallback(async (activeToken: string) => {
    setError('');
    setLoading(true);
    try {
      const [ov, an, us, otps, fb, au, upd, apk] = await Promise.all([
        AdminApi.getOverview(activeToken),
        AdminApi.getAuthAnalytics(activeToken),
        AdminApi.getUsers(activeToken, userQuery),
        AdminApi.getOtpLogs(activeToken),
        AdminApi.getFeedback(activeToken),
        AdminApi.getAudits(activeToken),
        AdminApi.getAppUpdate(activeToken),
        AdminApi.getAdminApkInfo(activeToken).catch(() => null)
      ]);
      setOverview(ov);
      setAnalytics(an);
      setUsers(us);
      setOtpLogs(otps);
      setBugs(fb.bugReports);
      setReviews(fb.reviews);
      setAudits(au);
      setAppUpdate(upd);
      setAdminApk(apk);
      setLastSyncedAt(new Date().toLocaleTimeString());
    } catch (e) {
      if (e instanceof ApiHttpError && (e.status === 401 || e.status === 403)) {
        window.sessionStorage.removeItem('dd_admin_jwt');
        setToken('');
        setSelectedUser(null);
        setError('Session expired or unauthorized. Please sign in again.');
      } else {
        setError(e instanceof Error ? e.message : 'Failed to fetch live admin data');
      }
    } finally {
      setLoading(false);
    }
  }, [userQuery]);

  async function handleDownloadAdminApk() {
    if (!token || downloadingApk) return;
    setError('');
    setDownloadingApk(true);
    try {
      const ticket = await AdminApi.createAdminApkTicket(token);
      const url = `${getApiBase()}${ticket.downloadPath}`;
      const a = document.createElement('a');
      a.href = url;
      a.download = ticket.filename;
      document.body.appendChild(a);
      a.click();
      a.remove();
      setNotice(`Downloading ${ticket.filename} (single-use ticket valid for ${ticket.expiresInSeconds}s)`);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to download private Admin APK');
    } finally {
      setDownloadingApk(false);
    }
  }

  useEffect(() => {
    const saved = typeof window !== 'undefined' ? window.sessionStorage.getItem('dd_admin_jwt') : null;
    if (saved) {
      setToken(saved);
      void loadAll(saved);
    }
  }, [loadAll]);

  async function handleDevSignIn() {
    setError('');
    try {
      const res = await AdminApi.mintDevToken();
      window.sessionStorage.setItem('dd_admin_jwt', res.adminToken);
      setToken(res.adminToken);
      await loadAll(res.adminToken);
      setNotice(`Signed in as ${res.email}`);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Unable to reach local dev API');
    }
  }

  async function handleKeySignIn(e: React.FormEvent) {
    e.preventDefault();
    setError('');
    try {
      const res = await AdminApi.signInWithKey(adminEmail.trim(), adminKey.trim());
      window.sessionStorage.setItem('dd_admin_jwt', res.adminToken);
      setToken(res.adminToken);
      await loadAll(res.adminToken);
      setNotice(`Signed in as ${res.email} (${res.role})`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Admin sign-in failed');
    }
  }

  function handleTokenSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!tokenInput.trim()) return;
    window.sessionStorage.setItem('dd_admin_jwt', tokenInput.trim());
    setToken(tokenInput.trim());
    void loadAll(tokenInput.trim());
  }

  async function toggleFlag(key: keyof BootstrapFlags, val: boolean | number) {
    try {
      await AdminApi.updateFlags(token, { [key]: val });
      setNotice(`Updated flag ${key}`);
      await loadAll(token);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Failed to update flag');
    }
  }

  if (!token) {
    return (
      <main className="min-h-screen flex items-center justify-center p-4 bg-gradient-to-br from-[#1C1411] via-[#261B16] to-[#120D0B]">
        <div className="w-full max-w-md rounded-3xl border border-amber-500/25 bg-[#1F1714]/95 backdrop-blur-xl p-7 shadow-2xl space-y-5 text-[#F5ECE6]">
          <div className="space-y-1.5">
            <div className="inline-flex items-center gap-2 rounded-full bg-amber-500/15 border border-amber-500/30 px-3 py-1 text-[11px] font-mono text-amber-300">
              <span className="h-2 w-2 rounded-full bg-emerald-400 animate-pulse" />
              diary.vikalabs.in · Production Console
            </div>
            <h1 className="text-2xl font-bold tracking-tight text-white">Daily Diary AI — Admin</h1>
            <p className="text-xs text-[#B8A99F]">
              Zero-Knowledge Governance, User Telemetry, Profile Directory &amp; OTA Controls
            </p>
          </div>
          {error && <div className="rounded-xl bg-red-500/15 border border-red-500/30 p-3 text-xs text-red-200">{error}</div>}
          <form onSubmit={(e) => void handleKeySignIn(e)} className="space-y-3">
            <label className="block space-y-1">
              <span className="text-[11px] font-medium text-[#D6C7BD]">Admin Email</span>
              <input
                type="email"
                required
                autoComplete="email"
                placeholder="admin@domain.com"
                value={adminEmail}
                onChange={(e) => setAdminEmail(e.target.value)}
                className="w-full rounded-xl border border-white/15 bg-black/35 px-3.5 py-2.5 text-xs text-white placeholder:text-white/35 focus:outline-none focus:border-amber-400"
              />
            </label>
            <label className="block space-y-1">
              <span className="text-[11px] font-medium text-[#D6C7BD]">Admin Access Key</span>
              <input
                type="password"
                required
                autoComplete="current-password"
                placeholder="Enter Admin Access Key"
                value={adminKey}
                onChange={(e) => setAdminKey(e.target.value)}
                className="w-full rounded-xl border border-white/15 bg-black/35 px-3.5 py-2.5 text-xs text-white placeholder:text-white/35 focus:outline-none focus:border-amber-400"
              />
            </label>
            <button type="submit" className="w-full rounded-xl bg-gradient-to-r from-amber-400 to-orange-300 py-2.5 text-xs font-bold text-[#1D120D] shadow-lg shadow-amber-500/20 hover:brightness-105 transition">
              Unlock Admin Panel
            </button>
          </form>
          <details className="border-t border-white/10 pt-3">
            <summary className="cursor-pointer text-[11px] text-[#B8A99F] hover:text-white select-none">
              Advanced: Sign in with MFA JWT
            </summary>
            <form onSubmit={handleTokenSubmit} className="space-y-2 pt-2.5">
              <input
                type="password"
                placeholder="Paste Admin MFA JWT..."
                value={tokenInput}
                onChange={(e) => setTokenInput(e.target.value)}
                className="w-full rounded-xl border border-white/15 bg-black/30 px-3 py-2 text-xs text-white placeholder:text-white/35"
              />
              <button type="submit" className="w-full rounded-xl border border-white/15 py-2 text-xs font-semibold text-[#EADFD7] hover:bg-white/5 transition">
                Sign In With JWT
              </button>
            </form>
          </details>
          {!IS_PROD && (
            <div className="border-t border-white/10 pt-3">
              <button
                type="button"
                onClick={() => void handleDevSignIn()}
                className="w-full rounded-xl border border-white/10 bg-white/5 py-2 text-[11px] font-medium text-[#B8A99F] hover:text-white transition"
              >
                Local Dev Seeded Login
              </button>
            </div>
          )}
        </div>
      </main>
    );
  }

  const tabs: Array<{ id: Section; label: string }> = [
    { id: 'overview', label: 'Overview' },
    { id: 'users', label: 'Users & Devices' },
    { id: 'otp', label: 'Mail OTP Logs' },
    { id: 'feedback', label: 'Bugs & Reviews' },
    { id: 'flags', label: 'Feature Flags' },
    { id: 'audit', label: 'Audit Trail' }
  ];

  return (
    <div className="max-w-7xl mx-auto p-4 sm:p-6 space-y-5">
      <header className="rounded-3xl bg-gradient-to-r from-[#2B1C15] via-[#3D281D] to-[#241712] text-white px-6 py-4 shadow-xl border border-amber-500/20 flex flex-wrap items-center justify-between gap-4">
        <div className="space-y-0.5">
          <div className="flex items-center gap-2.5">
            <span className="inline-flex h-8 w-8 items-center justify-center rounded-xl bg-amber-400/20 border border-amber-400/35 text-sm font-bold text-amber-300">
              V
            </span>
            <h1 className="text-lg font-bold tracking-tight">VikaLabs Diary Admin Console</h1>
            <span className="rounded-full bg-emerald-500/20 border border-emerald-400/30 px-2.5 py-0.5 text-[10px] font-mono text-emerald-300">
              ● diary.vikalabs.in
            </span>
          </div>
          <p className="text-xs text-[#D6C7BD] pl-10">
            OCI Always-Free Governance • Profiles, Telemetry, Hourly Location, Synced Diaries &amp; OTA
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-2 text-xs">
          {lastSyncedAt && (
            <span className="hidden sm:inline-block font-mono text-[11px] text-[#D6C7BD]">
              Synced {lastSyncedAt}
            </span>
          )}
          {adminApk?.available && (
            <button
              onClick={() => void handleDownloadAdminApk()}
              disabled={downloadingApk}
              className="rounded-full border border-emerald-400/40 bg-emerald-500/20 px-4 py-1.5 font-semibold text-emerald-200 hover:bg-emerald-500/30 transition disabled:opacity-60"
            >
              {downloadingApk ? 'Preparing APK...' : `Download Admin App (v${adminApk.versionName})`}
            </button>
          )}
          <button
            onClick={() => void loadAll(token)}
            disabled={loading}
            className="rounded-full border border-white/20 bg-white/10 px-4 py-1.5 font-medium hover:bg-white/20 transition disabled:opacity-60"
          >
            {loading ? 'Refreshing...' : 'Refresh Live'}
          </button>
          <button
            onClick={() => {
              window.sessionStorage.removeItem('dd_admin_jwt');
              setToken('');
              setSelectedUser(null);
            }}
            className="rounded-full bg-amber-400 px-4 py-1.5 font-bold text-[#221610] hover:bg-amber-300 transition"
          >
            Sign Out
          </button>
        </div>
      </header>

      {error && <div className="rounded-2xl border border-red-200 bg-[#FFDAD6] px-4 py-2.5 text-xs text-[#93000A]">{error}</div>}
      {notice && <div className="rounded-2xl border border-amber-200 bg-[#F4E3C9] px-4 py-2.5 text-xs text-[#3D281D] font-medium">{notice}</div>}

      <nav className="flex gap-2 overflow-x-auto rounded-2xl border border-[#DFD5CA] bg-white/85 backdrop-blur-md p-1.5 text-xs shadow-sm">
        {tabs.map((t) => (
          <button
            key={t.id}
            onClick={() => setSection(t.id)}
            className={`rounded-xl px-4 py-2 font-semibold whitespace-nowrap transition ${
              section === t.id ? 'bg-[#3D281D] text-white shadow-sm' : 'text-[#6A5D45] hover:bg-[#F4ECE3]'
            }`}
          >
            {t.label}
          </button>
        ))}
      </nav>

      {section === 'overview' && overview && (
        <div className="space-y-4">
          <section className="grid grid-cols-2 md:grid-cols-4 gap-3">
            <div className="rounded-xl border border-[#CFC5B9] bg-white p-4">
              <div className="text-xs text-[#6A5D45]">Total Users</div>
              <div className="text-2xl font-bold text-[#453722]">{overview.totalUsers}</div>
              <div className="text-xs text-[#2E7D5B]">{overview.activeUsers} active</div>
            </div>
            <div className="rounded-xl border border-[#CFC5B9] bg-white p-4">
              <div className="text-xs text-[#6A5D45]">Mail OTPs</div>
              <div className="text-2xl font-bold text-[#453722]">{overview.otpTotal}</div>
              <div className="text-xs text-[#6A5D45]">{overview.otpVerified} verified</div>
            </div>
            <div className="rounded-xl border border-[#CFC5B9] bg-white p-4">
              <div className="text-xs text-[#6A5D45]">Open Bug Reports</div>
              <div className="text-2xl font-bold text-[#453722]">{overview.openBugs}</div>
              <div className="text-xs text-[#6A5D45]">From App Settings</div>
            </div>
            <div className="rounded-xl border border-[#CFC5B9] bg-white p-4">
              <div className="text-xs text-[#6A5D45]">User Reviews</div>
              <div className="text-2xl font-bold text-[#453722]">{overview.totalReviews}</div>
              <div className="text-xs text-[#6A5D45]">AI: Offline Gemma 3 1B</div>
            </div>
          </section>

          {analytics && (
            <section className="rounded-2xl border border-[#CFC5B9] bg-white p-4 space-y-3">
              <h2 className="text-sm font-semibold text-[#453722]">Auth Analytics (Live PostgreSQL + Redis Telemetry)</h2>
              <div className="grid grid-cols-2 md:grid-cols-5 gap-3 text-xs">
                <div className="rounded-xl bg-[#F9F2EF] p-3">
                  <div className="text-[#6A5D45]">OTP Success Rate</div>
                  <div className="text-lg font-bold text-[#2E7D5B]">{analytics.otpSuccessRatePct}%</div>
                </div>
                <div className="rounded-xl bg-[#F9F2EF] p-3">
                  <div className="text-[#6A5D45]">Active Sessions</div>
                  <div className="text-lg font-bold text-[#453722]">{analytics.activeSessions}</div>
                </div>
                <div className="rounded-xl bg-[#F9F2EF] p-3">
                  <div className="text-[#6A5D45]">Google Linked</div>
                  <div className="text-lg font-bold text-[#453722]">{analytics.googleLinkedUsers}</div>
                </div>
                <div className="rounded-xl bg-[#F9F2EF] p-3">
                  <div className="text-[#6A5D45]">Mail-Only Users</div>
                  <div className="text-lg font-bold text-[#453722]">{analytics.mailOnlyUsers}</div>
                </div>
                <div className="rounded-xl bg-[#F9F2EF] p-3">
                  <div className="text-[#6A5D45]">Rate-Limited Blocks</div>
                  <div className="text-lg font-bold text-[#BA1A1A]">{analytics.otpRateLimited}</div>
                </div>
              </div>
            </section>
          )}

          {adminApk?.available && (
            <section className="rounded-2xl border border-emerald-700/25 bg-gradient-to-r from-[#F6FBF8] to-[#FFFDF9] p-4 flex flex-wrap items-center justify-between gap-4 text-xs">
              <div className="space-y-1">
                <div className="flex items-center gap-2">
                  <span className="rounded-full bg-emerald-700 px-2 py-0.5 text-[10px] font-bold text-white">
                    PRIVATE ADMIN APK
                  </span>
                  <h2 className="text-sm font-bold text-[#2B1C15]">
                    Daily Diary Admin Mobile App (v{adminApk.versionName})
                  </h2>
                </div>
                <p className="text-[#4C463D]">
                  Signed-in access only · Download via single-use verified ticket ({(adminApk.sizeBytes / (1024 * 1024)).toFixed(2)} MB)
                </p>
                <p className="font-mono text-[10px] text-[#6A5D45] break-all">
                  SHA-256: {adminApk.sha256}
                </p>
              </div>
              <button
                onClick={() => void handleDownloadAdminApk()}
                disabled={downloadingApk}
                className="rounded-xl bg-[#2B1C15] px-4 py-2.5 font-semibold text-amber-300 shadow hover:bg-[#3D281D] transition disabled:opacity-60"
              >
                {downloadingApk ? 'Generating Secure Ticket...' : `Download ${adminApk.filename}`}
              </button>
            </section>
          )}

          <section className="rounded-2xl border border-[#CFC5B9] bg-white p-4 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h2 className="text-sm font-semibold text-[#453722]">
                  Live Registered Users, Profiles &amp; Telemetry ({users.length})
                </h2>
                <p className="text-[11px] text-[#6A5D45]">
                  Live email, mobile number, DOB, gender, IP address, device model, hourly GPS location &amp; synced diaries
                </p>
              </div>
              <button
                onClick={() => setSection('users')}
                className="rounded-lg border border-[#CFC5B9] px-3 py-1.5 text-xs font-medium text-[#453722] hover:bg-[#FCF9F6]"
              >
                Manage All Users →
              </button>
            </div>
            {users.length === 0 ? (
              <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-4 text-xs text-[#6A5D45]">
                No live users returned yet. Click Refresh Live above.
              </div>
            ) : (
              <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-3 text-xs">
                {users.map((u) => (
                  <div key={u.id} className="rounded-xl border border-[#EAE4DB] bg-[#FCF9F6] p-3.5 space-y-2.5 flex flex-col justify-between">
                    <div className="space-y-2">
                      <div className="flex items-start gap-2.5">
                        {u.avatarBase64 ? (
                          <img
                            src={`data:image/jpeg;base64,${u.avatarBase64}`}
                            alt={u.displayName}
                            className="w-11 h-11 rounded-full object-cover border border-[#CFC5B9] shrink-0"
                          />
                        ) : (
                          <div className="w-11 h-11 rounded-full bg-[#EFE7DC] border border-[#CFC5B9] flex items-center justify-center text-xs font-bold text-[#453722] shrink-0">
                            {u.displayName.slice(0, 2).toUpperCase()}
                          </div>
                        )}
                        <div className="min-w-0 flex-1">
                          <div className="flex items-center justify-between gap-1">
                            <span className="font-bold text-[#453722] truncate">{u.displayName}</span>
                            <span className="rounded bg-[#EFE7DC] px-1.5 py-0.5 text-[10px] font-mono text-[#453722]">
                              {u.role}
                            </span>
                          </div>
                          <div className="text-[11px] text-[#4C463D] truncate">{u.email}</div>
                          {u.bio && <div className="text-[11px] text-[#6A5D45] italic line-clamp-1">{u.bio}</div>}
                        </div>
                      </div>
                      <div className="grid grid-cols-2 gap-x-2 gap-y-1 rounded-lg bg-white border border-[#EAE4DB] p-2.5 text-[11px]">
                        <div><span className="text-[#6A5D45]">Mobile:</span> <strong>{u.phoneNumber || 'Not added'}</strong></div>
                        <div><span className="text-[#6A5D45]">Login:</span> <span className="font-mono">{u.loginType || (u.hasGoogle ? 'GOOGLE' : 'MAIL_OTP')}</span></div>
                        <div><span className="text-[#6A5D45]">DOB:</span> {u.dob || 'Not set'}</div>
                        <div><span className="text-[#6A5D45]">Gender:</span> {u.gender || 'Not set'}</div>
                        <div className="col-span-2"><span className="text-[#6A5D45]">Device:</span> {u.lastDeviceName || `${u.activeDevices} active session(s)`}</div>
                        <div className="col-span-2"><span className="text-[#6A5D45]">IP Address:</span> <span className="font-mono">{u.lastIp || 'Not recorded'}</span></div>
                        <div className="col-span-2">
                          <span className="text-[#6A5D45]">Location:</span>{' '}
                          {u.locationLabel || 'Not shared'}
                          {u.latitude != null && u.longitude != null && (
                            <>
                              {' '}
                              <a
                                href={`https://maps.google.com/?q=${u.latitude},${u.longitude}`}
                                target="_blank"
                                rel="noopener noreferrer"
                                className="font-mono text-[10px] text-[#B45309] underline"
                              >
                                ({u.latitude.toFixed(4)}, {u.longitude.toFixed(4)} ↗)
                              </a>
                            </>
                          )}
                        </div>
                        <div><span className="text-[#6A5D45]">Diaries:</span> <strong>{u.diaryCount ?? 0}</strong> pages</div>
                        <div><span className="text-[#6A5D45]">Photos:</span> <strong>{u.imageCount ?? 0}</strong> imgs</div>
                      </div>
                    </div>
                    <button
                      onClick={async () => {
                        try {
                          const det = await AdminApi.getUserDetails(token, u.id);
                          setSelectedUser(det);
                          setSection('users');
                        } catch (err) {
                          setError(err instanceof Error ? err.message : 'Unable to load user details');
                        }
                      }}
                      className="w-full rounded-lg bg-[#453722] py-1.5 text-[11px] font-semibold text-white hover:bg-[#352919] transition"
                    >
                      Inspect Full Profile, Sessions &amp; Diary
                    </button>
                  </div>
                ))}
              </div>
            )}
          </section>
        </div>
      )}

      {section === 'users' && (
        <section className="rounded-2xl border border-[#CFC5B9] bg-white p-4 space-y-4">
          <div className="rounded-xl bg-[#F9F2EF] p-3 text-xs text-[#4C463D]">
            Zero-Knowledge Enforcement: Diary prose, photos, locations, people, and birthdays stay encrypted on-device and synced only to the user&apos;s own Google Drive.
          </div>

          <form
            onSubmit={async (e) => {
              e.preventDefault();
              if (!newAdminEmail.trim()) return;
              try {
                await AdminApi.createOrPromoteUser(token, {
                  email: newAdminEmail.trim(),
                  displayName: newAdminName.trim() || undefined,
                  role: newAdminRole,
                  planTier: 'PRO'
                });
                setNotice(`Saved ${newAdminEmail.trim()} as ${newAdminRole}`);
                setNewAdminEmail('');
                setNewAdminName('');
                await loadAll(token);
              } catch (err) {
                setError(err instanceof Error ? err.message : 'Failed updating admin');
              }
            }}
            className="flex flex-wrap items-center gap-2 rounded-xl border border-[#EAE4DB] bg-[#FCF9F6] p-3 text-xs"
          >
            <span className="font-semibold text-[#453722]">Create / Make Admin:</span>
            <input
              type="email"
              placeholder="user@gmail.com"
              value={newAdminEmail}
              onChange={(e) => setNewAdminEmail(e.target.value)}
              className="rounded-lg border border-[#CFC5B9] px-2.5 py-1.5"
            />
            <input
              type="text"
              placeholder="Name (optional)"
              value={newAdminName}
              onChange={(e) => setNewAdminName(e.target.value)}
              className="rounded-lg border border-[#CFC5B9] px-2.5 py-1.5"
            />
            <select
              value={newAdminRole}
              onChange={(e) => setNewAdminRole(e.target.value as 'SUPER_ADMIN' | 'SUPPORT' | 'ANALYST')}
              className="rounded-lg border border-[#CFC5B9] px-2.5 py-1.5"
            >
              <option value="SUPER_ADMIN">SUPER_ADMIN</option>
              <option value="SUPPORT">SUPPORT</option>
              <option value="ANALYST">ANALYST</option>
            </select>
            <button type="submit" className="rounded-lg bg-[#453722] px-3 py-1.5 font-semibold text-white">
              Save Role
            </button>
          </form>

          <div className="flex gap-2">
            <input
              type="text"
              placeholder="Search user email or name..."
              value={userQuery}
              onChange={(e) => setUserQuery(e.target.value)}
              className="w-72 rounded-lg border border-[#CFC5B9] px-3 py-1.5 text-xs"
            />
            <button onClick={() => void loadAll(token)} className="rounded-lg bg-[#453722] px-3 py-1.5 text-xs font-semibold text-white">
              Search
            </button>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-[#EAE4DB] text-[#6A5D45]">
                <tr>
                  <th className="py-2">User &amp; Mobile</th>
                  <th className="py-2">Login / Role</th>
                  <th className="py-2">Device &amp; IP</th>
                  <th className="py-2">Location (Hourly)</th>
                  <th className="py-2">Diary</th>
                  <th className="py-2">Status</th>
                  <th className="py-2 text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                {users.map((u) => (
                  <tr key={u.id} className="border-b last:border-0 border-[#F3EDE9] align-top">
                    <td className="py-2.5">
                      <div className="flex items-start gap-2.5">
                        {u.avatarBase64 ? (
                          <img
                            src={`data:image/jpeg;base64,${u.avatarBase64}`}
                            alt={u.displayName}
                            className="w-9 h-9 rounded-full object-cover border border-[#CFC5B9] shrink-0"
                          />
                        ) : (
                          <div className="w-9 h-9 rounded-full bg-[#EFE7DC] border border-[#CFC5B9] flex items-center justify-center text-[11px] font-bold text-[#453722] shrink-0">
                            {u.displayName.slice(0, 2).toUpperCase()}
                          </div>
                        )}
                        <div>
                          <div className="font-medium text-[#453722]">{u.displayName}</div>
                          <div className="text-[11px] text-[#6A5D45]">{u.email}</div>
                          <div className="text-[11px] text-[#4C463D]">{u.phoneNumber || 'No mobile'} · {u.dob || 'No DOB'} · {u.gender || 'Gender N/A'}</div>
                        </div>
                      </div>
                    </td>
                    <td className="py-2.5 space-y-1">
                      <div className="font-mono text-[11px] text-[#453722]">
                        {u.loginType || (u.hasGoogle ? 'GOOGLE' : 'MAIL_OTP')}
                      </div>
                      <div className="flex items-center gap-1">
                        <select
                          value={u.role}
                          disabled={u.email === adminEmail}
                          onChange={async (e) => {
                            try {
                              const role = e.target.value as AdminUser['role'];
                              await AdminApi.patchUser(token, u.id, { role });
                              setNotice(`${u.email} -> ${role}`);
                              await loadAll(token);
                            } catch (err) {
                              setError(err instanceof Error ? err.message : 'Role change failed');
                            }
                          }}
                          className="rounded border border-[#CFC5B9] px-1.5 py-0.5 text-[11px]"
                        >
                          <option value="USER">USER</option>
                          <option value="SUPPORT">SUPPORT</option>
                          <option value="ANALYST">ANALYST</option>
                          <option value="SUPER_ADMIN">SUPER_ADMIN</option>
                        </select>
                        <button
                          onClick={async () => {
                            await AdminApi.patchUser(token, u.id, { planTier: u.planTier === 'FREE' ? 'PRO' : 'FREE' });
                            await loadAll(token);
                          }}
                          className="rounded border border-[#CFC5B9] px-1.5 py-0.5 text-[10px] font-medium"
                        >
                          {u.planTier}
                        </button>
                      </div>
                    </td>
                    <td className="py-2.5">
                      <div className="font-medium">{u.lastDeviceName || `${u.activeDevices} active`}</div>
                      <div className="font-mono text-[11px] text-[#6A5D45]">{u.lastIp || 'No IP yet'}</div>
                    </td>
                    <td className="py-2.5">
                      <div>{u.locationLabel || 'Not shared yet'}</div>
                      {u.latitude != null && u.longitude != null && (
                        <a
                          href={`https://maps.google.com/?q=${u.latitude},${u.longitude}`}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="font-mono text-[10px] text-[#B45309] underline block"
                        >
                          {u.latitude.toFixed(4)}, {u.longitude.toFixed(4)} ↗
                        </a>
                      )}
                      {u.locationUpdatedAt && (
                        <div className="text-[10px] text-[#6A5D45]">
                          {new Date(u.locationUpdatedAt).toLocaleString()}
                        </div>
                      )}
                    </td>
                    <td className="py-2.5">
                      <div className="font-medium">{u.diaryCount ?? 0} page(s)</div>
                      <div className="text-[11px] text-[#6A5D45]">{u.imageCount ?? 0} image(s)</div>
                    </td>
                    <td className="py-2.5 font-semibold">{u.status}</td>
                    <td className="py-2.5 text-right space-x-1.5 whitespace-nowrap">
                      <button
                        onClick={async () => {
                          const det = await AdminApi.getUserDetails(token, u.id);
                          setSelectedUser(det);
                        }}
                        className="rounded border border-[#453722] px-2 py-1 text-[#453722] font-medium"
                      >
                        Full Info &amp; Diary
                      </button>
                      <button
                        onClick={async () => {
                          await AdminApi.patchUser(token, u.id, { status: u.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE' });
                          await loadAll(token);
                        }}
                        className="rounded border border-[#CFC5B9] px-2 py-1"
                      >
                        {u.status === 'ACTIVE' ? 'Suspend' : 'Activate'}
                      </button>
                      <button
                        onClick={async () => {
                          await AdminApi.revokeSessions(token, u.id);
                          await loadAll(token);
                        }}
                        className="rounded bg-[#453722] px-2 py-1 text-white"
                      >
                        Revoke
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {selectedUser && (
            <div className="rounded-xl border border-[#CFC5B9] bg-[#FCF9F6] p-4 text-xs space-y-3">
              <div className="flex items-center justify-between">
                <h3 className="font-bold text-[#453722]">
                  Full User Details: {selectedUser.displayName} ({selectedUser.email})
                </h3>
                <button onClick={() => setSelectedUser(null)} className="rounded border border-[#CFC5B9] px-2 py-0.5">
                  Close
                </button>
              </div>
              <div className="flex items-center gap-3 pb-2 border-b border-[#EAE4DB]">
                {(selectedUser.telemetry?.avatarBase64 || selectedUser.avatarBase64) ? (
                  <img
                    src={`data:image/jpeg;base64,${selectedUser.telemetry?.avatarBase64 || selectedUser.avatarBase64}`}
                    alt={selectedUser.displayName}
                    className="w-14 h-14 rounded-full object-cover border border-[#CFC5B9]"
                  />
                ) : (
                  <div className="w-14 h-14 rounded-full bg-[#EFE7DC] border border-[#CFC5B9] flex items-center justify-center text-sm font-bold text-[#453722]">
                    {selectedUser.displayName.slice(0, 2).toUpperCase()}
                  </div>
                )}
                <div>
                  <div className="font-semibold text-sm text-[#453722]">{selectedUser.displayName}</div>
                  <div className="text-[11px] text-[#6A5D45]">{selectedUser.telemetry?.bio || selectedUser.bio || 'No bio set'}</div>
                </div>
              </div>
              <div className="grid grid-cols-2 md:grid-cols-4 gap-2">
                <div><strong>Mobile No:</strong> {selectedUser.telemetry?.phoneNumber || selectedUser.phoneNumber || 'Not added'}</div>
                <div><strong>DOB:</strong> {selectedUser.telemetry?.dob || selectedUser.dob || 'Not set'}</div>
                <div><strong>Gender:</strong> {selectedUser.telemetry?.gender || selectedUser.gender || 'Not set'}</div>
                <div><strong>Login Type:</strong> {selectedUser.telemetry?.loginType || selectedUser.loginType || (selectedUser.hasGoogle ? 'GOOGLE' : 'MAIL_OTP')}</div>
                <div><strong>IP Address:</strong> <span className="font-mono">{selectedUser.telemetry?.lastIp || selectedUser.sessions[0]?.lastIp || 'N/A'}</span></div>
                <div><strong>Device Name:</strong> {selectedUser.telemetry?.deviceName || selectedUser.sessions[0]?.deviceName || 'N/A'}</div>
                <div><strong>Device Location:</strong> {selectedUser.telemetry?.locationLabel || 'Not reported'}</div>
                <div>
                  <strong>Coords:</strong>{' '}
                  {selectedUser.telemetry?.latitude != null ? (
                    <a
                      href={`https://maps.google.com/?q=${selectedUser.telemetry.latitude},${selectedUser.telemetry.longitude}`}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="text-[#B45309] underline font-mono"
                    >
                      {selectedUser.telemetry.latitude}, {selectedUser.telemetry.longitude} ↗
                    </a>
                  ) : (
                    'N/A'
                  )}
                </div>
                <div><strong>Location Synced:</strong> {selectedUser.telemetry?.locationUpdatedAt ? new Date(selectedUser.telemetry.locationUpdatedAt).toLocaleString() : 'Never'}</div>
                <div><strong>Role / Plan / Status:</strong> {selectedUser.role} / {selectedUser.planTier} / {selectedUser.status}</div>
                <div><strong>ID:</strong> <span className="font-mono">{selectedUser.id}</span></div>
                <div><strong>Activity:</strong> {selectedUser.otpCount} OTPs • {selectedUser.bugCount} Bugs • {selectedUser.reviewCount} Reviews</div>
                <div><strong>Created:</strong> {new Date(selectedUser.createdAt).toLocaleString()}</div>
                <div><strong>Last Active:</strong> {new Date(selectedUser.lastActiveAt).toLocaleString()}</div>
              </div>

              <div className="pt-2 border-t border-[#EAE4DB] space-y-2">
                <div className="font-semibold text-[#453722]">
                  Synced Diary Pages ({selectedUser.telemetry?.diaryPagesJson?.length ?? 0}):
                </div>
                {(selectedUser.telemetry?.diaryPagesJson?.length ?? 0) === 0 ? (
                  <div className="text-[#6A5D45]">No synced diary pages received yet.</div>
                ) : (
                  <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
                    {selectedUser.telemetry?.diaryPagesJson.map((dp) => (
                      <div key={dp.id} className="rounded-lg border border-[#EAE4DB] bg-white p-3 space-y-1.5">
                        <div className="flex justify-between font-semibold text-[#453722]">
                          <span>Page {dp.pageNumber}: {dp.title || '(Untitled)'}</span>
                          <span className="text-[10px] text-[#6A5D45]">{dp.dateLabel}</span>
                        </div>
                        <div className="text-[11px] text-[#6A5D45]">{dp.location} • {dp.weather} • {dp.mood}</div>
                        <p className="whitespace-pre-wrap text-[12px] text-[#2B2320]">{dp.body}</p>
                        {dp.photoNames?.length > 0 && (
                          <div className="pt-1 flex flex-wrap gap-2">
                            {dp.photoNames.map((pName) => {
                              const thumb = dp.photoThumbnails?.[pName];
                              return (
                                <div key={pName} className="rounded border border-[#EAE4DB] p-1 bg-[#FCF9F6] text-[10px]">
                                  {thumb && (
                                    <img
                                      src={`data:image/jpeg;base64,${thumb}`}
                                      alt={pName}
                                      className="w-24 h-20 object-cover rounded mb-1"
                                    />
                                  )}
                                  <div className="font-mono max-w-[96px] truncate">{pName}</div>
                                </div>
                              );
                            })}
                          </div>
                        )}
                      </div>
                    ))}
                  </div>
                )}
              </div>

              {selectedUser.sessions.length > 0 && (
                <div className="pt-2 border-t border-[#EAE4DB] space-y-1">
                  <div className="font-semibold text-[#453722]">Device Sessions:</div>
                  {selectedUser.sessions.map((s) => (
                    <div key={s.id} className="font-mono text-[11px] text-[#4C463D]">
                      {s.deviceName} ({s.deviceId}) · IP {s.lastIp} · {s.revokedAt ? 'Revoked' : 'Active'} · Exp {new Date(s.expiresAt).toLocaleDateString()}
                    </div>
                  ))}
                </div>
              )}
            </div>
          )}
        </section>
      )}

      {section === 'otp' && (
        <section className="rounded-2xl border border-[#CFC5B9] bg-white p-4 overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-[#EAE4DB] text-[#6A5D45]">
              <tr>
                <th className="py-2">Recipient</th>
                <th className="py-2">Status</th>
                <th className="py-2">IP Hash</th>
                <th className="py-2">Attempts</th>
                <th className="py-2">Created</th>
              </tr>
            </thead>
            <tbody>
              {otpLogs.map((l) => (
                <tr key={l.id} className="border-b last:border-0 border-[#F3EDE9]">
                  <td className="py-2">{l.email}</td>
                  <td className="py-2 font-semibold">{l.deliveryStatus}</td>
                  <td className="py-2 font-mono">{l.ipHash}</td>
                  <td className="py-2">{l.attempts}</td>
                  <td className="py-2 text-[#6A5D45]">{new Date(l.createdAt).toLocaleString()}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      )}

      {section === 'feedback' && (
        <section className="grid grid-cols-1 lg:grid-cols-2 gap-4">
          <div className="rounded-2xl border border-[#CFC5B9] bg-white p-4 space-y-2.5 text-xs">
            <h2 className="text-sm font-semibold text-[#453722]">Bug Reports</h2>
            {bugs.map((b) => (
              <div key={b.id} className="rounded-xl border border-[#EAE4DB] p-3 space-y-1.5">
                <div className="flex justify-between font-semibold">
                  <span>{b.category} ({b.severity})</span>
                  <span>{b.status}</span>
                </div>
                <p>{b.description}</p>
                <div className="flex gap-1.5">
                  <button
                    onClick={async () => {
                      await AdminApi.patchBugStatus(token, b.id, b.status === 'RESOLVED' ? 'OPEN' : 'RESOLVED');
                      await loadAll(token);
                    }}
                    className="rounded border border-[#CFC5B9] px-2.5 py-1 font-medium"
                  >
                    {b.status === 'RESOLVED' ? 'Reopen' : 'Mark Resolved'}
                  </button>
                </div>
              </div>
            ))}
          </div>
          <div className="rounded-2xl border border-[#CFC5B9] bg-white p-4 space-y-2.5 text-xs">
            <h2 className="text-sm font-semibold text-[#453722]">Reviews & Suggestions</h2>
            {reviews.map((r) => (
              <div key={r.id} className="rounded-xl border border-[#EAE4DB] p-3 space-y-1">
                <div className="flex justify-between font-semibold">
                  <span>{r.feedbackType}</span>
                  <span>{r.stars} / 5 Stars</span>
                </div>
                <p>&ldquo;{r.message}&rdquo;</p>
              </div>
            ))}
          </div>
        </section>
      )}

      {section === 'flags' && overview && (
        <div className="space-y-4">
          <section className="rounded-2xl border border-[#CFC5B9] bg-white p-4 space-y-3 text-xs">
            <h2 className="text-sm font-semibold text-[#453722]">Remote Feature Flags</h2>
            {(['enable_ai_offline_gemma', 'enable_gdrive_sync', 'enable_whatsapp_wish', 'enable_mail_otp', 'maintenance_mode'] as const).map((k) => (
              <label key={k} className="flex items-center justify-between rounded-xl border border-[#EAE4DB] p-3 cursor-pointer">
                <span className="font-mono font-medium">{k}</span>
                <input
                  type="checkbox"
                  checked={overview.flags[k]}
                  onChange={(e) => void toggleFlag(k, e.target.checked)}
                  className="h-4 w-4 accent-[#453722]"
                />
              </label>
            ))}
          </section>

          {appUpdate && (
            <section className="rounded-2xl border border-[#CFC5B9] bg-white p-4 space-y-3 text-xs">
              <div className="flex items-center justify-between">
                <h2 className="text-sm font-semibold text-[#453722]">App Auto-Update &amp; Smart Delta OTA</h2>
                <span className="rounded-full bg-[#F0DDBF] px-2.5 py-0.5 font-mono text-[11px] font-semibold text-[#453722]">
                  v{appUpdate.latestVersionName} (code {appUpdate.latestVersionCode}) · OTA r{appUpdate.otaRevision} · {appUpdate.deltaPatches.length} delta(s)
                </span>
              </div>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-2">
                <label className="space-y-1">
                  <span className="text-[#6A5D45] block">Version Code</span>
                  <input
                    type="number"
                    value={appUpdate.latestVersionCode}
                    onChange={(e) => setAppUpdate({ ...appUpdate, latestVersionCode: Number(e.target.value) || 1 })}
                    className="w-full rounded-lg border border-[#CFC5B9] px-2.5 py-1.5"
                  />
                </label>
                <label className="space-y-1">
                  <span className="text-[#6A5D45] block">Version Name</span>
                  <input
                    type="text"
                    value={appUpdate.latestVersionName}
                    onChange={(e) => setAppUpdate({ ...appUpdate, latestVersionName: e.target.value })}
                    className="w-full rounded-lg border border-[#CFC5B9] px-2.5 py-1.5"
                  />
                </label>
                <label className="space-y-1">
                  <span className="text-[#6A5D45] block">Zero-Redownload OTA Revision</span>
                  <input
                    type="number"
                    value={appUpdate.otaRevision}
                    onChange={(e) => setAppUpdate({ ...appUpdate, otaRevision: Number(e.target.value) || 1 })}
                    className="w-full rounded-lg border border-[#CFC5B9] px-2.5 py-1.5"
                  />
                </label>
              </div>
              <label className="space-y-1 block">
                <span className="text-[#6A5D45] block">Release Notes / Announcement</span>
                <input
                  type="text"
                  value={appUpdate.releaseNotes}
                  onChange={(e) => setAppUpdate({ ...appUpdate, releaseNotes: e.target.value })}
                  className="w-full rounded-lg border border-[#CFC5B9] px-2.5 py-1.5"
                />
              </label>
              <button
                onClick={async () => {
                  try {
                    const updated = await AdminApi.publishAppUpdate(token, {
                      latestVersionCode: appUpdate.latestVersionCode,
                      latestVersionName: appUpdate.latestVersionName,
                      releaseNotes: appUpdate.releaseNotes,
                      otaRevision: appUpdate.otaRevision,
                      bannerMessage: appUpdate.bannerMessage
                    });
                    setAppUpdate(updated);
                    setNotice(`Published App Update v${updated.latestVersionName} (OTA r${updated.otaRevision})`);
                    await loadAll(token);
                  } catch (err) {
                    setError(err instanceof Error ? err.message : 'Failed publishing update');
                  }
                }}
                className="rounded-lg bg-[#453722] px-4 py-2 font-semibold text-white"
              >
                Publish Update / Bump OTA
              </button>
            </section>
          )}
        </div>
      )}

      {section === 'audit' && (
        <section className="rounded-2xl border border-[#CFC5B9] bg-white p-4 overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-[#EAE4DB] text-[#6A5D45]">
              <tr>
                <th className="py-2">Time</th>
                <th className="py-2">Action</th>
                <th className="py-2">Target</th>
                <th className="py-2">Diff</th>
              </tr>
            </thead>
            <tbody>
              {audits.map((a) => (
                <tr key={a.id} className="border-b last:border-0 border-[#F3EDE9]">
                  <td className="py-2 font-mono">{new Date(a.createdAt).toLocaleString()}</td>
                  <td className="py-2 font-mono font-semibold">{a.action}</td>
                  <td className="py-2">{a.targetType}:{a.targetId}</td>
                  <td className="py-2 font-mono text-[#6A5D45]">{JSON.stringify(a.diffJson)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      )}
    </div>
  );
}
