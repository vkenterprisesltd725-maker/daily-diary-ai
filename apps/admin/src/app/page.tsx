'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { useAdmin } from '@/components/AdminShell';
import { AdminApi, type AdminUser, type AuthAnalytics, type OverviewResponse } from '@/lib/api';

export default function AdminOverviewPage() {
  const { token, refreshTick, adminApk, downloadingApk, downloadAdminApk, handleApiError } = useAdmin();
  const [overview, setOverview] = useState<OverviewResponse | null>(null);
  const [analytics, setAnalytics] = useState<AuthAnalytics | null>(null);
  const [users, setUsers] = useState<AdminUser[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    Promise.all([
      AdminApi.getOverview(token),
      AdminApi.getAuthAnalytics(token),
      AdminApi.getUsers(token)
    ])
      .then(([ov, an, us]) => {
        if (cancelled) return;
        setOverview(ov);
        setAnalytics(an);
        setUsers(us);
      })
      .catch((e) => {
        if (!cancelled) handleApiError(e, 'Failed loading overview telemetry');
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [token, refreshTick, handleApiError]);

  if (loading && !overview) {
    return <div className="rounded-2xl border border-[#DFD5CA] bg-white p-6 text-xs text-[#6A5D45]">Loading live production telemetry...</div>;
  }

  return (
    <div className="space-y-5">
      {overview && (
        <section className="grid grid-cols-2 lg:grid-cols-4 gap-3">
          <div className="rounded-2xl border border-[#DFD5CA] bg-white p-4 shadow-sm">
            <div className="text-xs text-[#6A5D45]">Total Users</div>
            <div className="text-2xl font-bold text-[#3D281D]">{overview.totalUsers}</div>
            <div className="text-xs text-[#2E7D5B]">{overview.activeUsers} active</div>
          </div>
          <div className="rounded-2xl border border-[#DFD5CA] bg-white p-4 shadow-sm">
            <div className="text-xs text-[#6A5D45]">Mail OTPs</div>
            <div className="text-2xl font-bold text-[#3D281D]">{overview.otpTotal}</div>
            <div className="text-xs text-[#6A5D45]">{overview.otpVerified} verified</div>
          </div>
          <div className="rounded-2xl border border-[#DFD5CA] bg-white p-4 shadow-sm">
            <div className="text-xs text-[#6A5D45]">Open Bug Reports</div>
            <div className="text-2xl font-bold text-[#3D281D]">{overview.openBugs}</div>
            <Link href="/feedback" className="text-[11px] font-medium text-[#B45309] hover:underline">
              Triage feedback →
            </Link>
          </div>
          <div className="rounded-2xl border border-[#DFD5CA] bg-white p-4 shadow-sm">
            <div className="text-xs text-[#6A5D45]">User Reviews</div>
            <div className="text-2xl font-bold text-[#3D281D]">{overview.totalReviews}</div>
            <div className="text-xs text-[#6A5D45]">AI: Offline Gemma 3 1B</div>
          </div>
        </section>
      )}

      {analytics && (
        <section className="rounded-2xl border border-[#DFD5CA] bg-white p-4 space-y-3 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-sm font-semibold text-[#3D281D]">Live PostgreSQL + Redis Auth Telemetry</h2>
            <div className="flex gap-2 text-xs">
              <Link href="/otp-logs" className="rounded-lg border border-[#CFC5B9] px-3 py-1 font-medium text-[#3D281D] hover:bg-[#FCF9F6]">
                OTP Logs →
              </Link>
              <Link href="/setup" className="rounded-lg border border-[#CFC5B9] px-3 py-1 font-medium text-[#3D281D] hover:bg-[#FCF9F6]">
                Setup &amp; OTA →
              </Link>
            </div>
          </div>
          <div className="grid grid-cols-2 md:grid-cols-5 gap-3 text-xs">
            <div className="rounded-xl bg-[#F9F2EF] p-3">
              <div className="text-[#6A5D45]">OTP Success Rate</div>
              <div className="text-lg font-bold text-[#2E7D5B]">{analytics.otpSuccessRatePct}%</div>
            </div>
            <div className="rounded-xl bg-[#F9F2EF] p-3">
              <div className="text-[#6A5D45]">Active Sessions</div>
              <div className="text-lg font-bold text-[#3D281D]">{analytics.activeSessions}</div>
            </div>
            <div className="rounded-xl bg-[#F9F2EF] p-3">
              <div className="text-[#6A5D45]">Google Linked</div>
              <div className="text-lg font-bold text-[#3D281D]">{analytics.googleLinkedUsers}</div>
            </div>
            <div className="rounded-xl bg-[#F9F2EF] p-3">
              <div className="text-[#6A5D45]">Mail-Only Users</div>
              <div className="text-lg font-bold text-[#3D281D]">{analytics.mailOnlyUsers}</div>
            </div>
            <div className="rounded-xl bg-[#F9F2EF] p-3">
              <div className="text-[#6A5D45]">Rate-Limited Blocks</div>
              <div className="text-lg font-bold text-[#BA1A1A]">{analytics.otpRateLimited}</div>
            </div>
          </div>
        </section>
      )}

      {adminApk?.available && (
        <section className="rounded-2xl border border-emerald-700/25 bg-gradient-to-r from-[#F6FBF8] to-[#FFFDF9] p-4 flex flex-wrap items-center justify-between gap-4 text-xs shadow-sm">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <span className="rounded-full bg-emerald-700 px-2 py-0.5 text-[10px] font-bold text-white">PRIVATE ADMIN APK</span>
              <h2 className="text-sm font-bold text-[#2B1C15]">Daily Diary Admin Android App (v{adminApk.versionName})</h2>
            </div>
            <p className="text-[#4C463D]">
              Authenticated single-use ticket download ({(adminApk.sizeBytes / (1024 * 1024)).toFixed(2)} MB)
            </p>
            <p className="font-mono text-[10px] text-[#6A5D45] break-all">SHA-256: {adminApk.sha256}</p>
          </div>
          <div className="flex items-center gap-2">
            <Link href="/setup" className="rounded-xl border border-[#CFC5B9] bg-white px-3.5 py-2 font-semibold text-[#3D281D] hover:bg-[#F4ECE3]">
              Release Setup
            </Link>
            <button
              type="button"
              onClick={() => void downloadAdminApk()}
              disabled={downloadingApk}
              className="rounded-xl bg-[#2B1C15] px-4 py-2 font-semibold text-amber-300 shadow hover:bg-[#3D281D] transition disabled:opacity-60"
            >
              {downloadingApk ? 'Generating Ticket...' : `Download ${adminApk.filename}`}
            </button>
          </div>
        </section>
      )}

      <section className="rounded-2xl border border-[#DFD5CA] bg-white p-4 space-y-3 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="text-sm font-semibold text-[#3D281D]">
              Live Registered Users &amp; Profile Telemetry ({users.length})
            </h2>
            <p className="text-[11px] text-[#6A5D45]">
              Mail, mobile phone, DOB, gender, IP address, device model, hourly GPS location &amp; synced diary pages
            </p>
          </div>
          <Link href="/users" className="rounded-xl bg-[#3D281D] px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-[#2B1C15]">
            Open Users Directory →
          </Link>
        </div>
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
                    <div className="w-11 h-11 rounded-full bg-[#EFE7DC] border border-[#CFC5B9] flex items-center justify-center text-xs font-bold text-[#3D281D] shrink-0">
                      {u.displayName.slice(0, 2).toUpperCase()}
                    </div>
                  )}
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center justify-between gap-1">
                      <span className="font-bold text-[#3D281D] truncate">{u.displayName}</span>
                      <span className="rounded bg-[#EFE7DC] px-1.5 py-0.5 text-[10px] font-mono text-[#3D281D]">{u.role}</span>
                    </div>
                    <div className="text-[11px] text-[#4C463D] truncate">{u.email}</div>
                    {u.bio && <div className="text-[11px] text-[#6A5D45] italic truncate">{u.bio}</div>}
                  </div>
                </div>
                <div className="grid grid-cols-2 gap-x-2 gap-y-1 rounded-lg bg-white border border-[#EAE4DB] p-2.5 text-[11px]">
                  <div><span className="text-[#6A5D45]">Mobile:</span> <strong>{u.phoneNumber || 'Not added'}</strong></div>
                  <div><span className="text-[#6A5D45]">Login:</span> <span className="font-mono">{u.loginType || (u.hasGoogle ? 'GOOGLE' : 'MAIL_OTP')}</span></div>
                  <div><span className="text-[#6A5D45]">DOB:</span> {u.dob || 'Not set'}</div>
                  <div><span className="text-[#6A5D45]">Gender:</span> {u.gender || 'Not set'}</div>
                  <div className="col-span-2"><span className="text-[#6A5D45]">Device:</span> {u.lastDeviceName || `${u.activeDevices} active`}</div>
                  <div className="col-span-2"><span className="text-[#6A5D45]">IP Address:</span> <span className="font-mono">{u.lastIp || 'Not recorded'}</span></div>
                  <div className="col-span-2">
                    <span className="text-[#6A5D45]">Location:</span> {u.locationLabel || 'Not shared'}{' '}
                    {u.latitude != null && u.longitude != null && (
                      <a
                        href={`https://maps.google.com/?q=${u.latitude},${u.longitude}`}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="font-mono text-[10px] text-[#B45309] underline"
                      >
                        ({u.latitude.toFixed(4)}, {u.longitude.toFixed(4)} ↗)
                      </a>
                    )}
                  </div>
                  <div><span className="text-[#6A5D45]">Diaries:</span> <strong>{u.diaryCount ?? 0}</strong> pages</div>
                  <div><span className="text-[#6A5D45]">Photos:</span> <strong>{u.imageCount ?? 0}</strong> imgs</div>
                </div>
              </div>
              <Link
                href={`/users/${u.id}`}
                className="block w-full text-center rounded-lg bg-[#3D281D] py-1.5 text-[11px] font-semibold text-white hover:bg-[#2B1C15] transition"
              >
                Open Full Profile &amp; Diary →
              </Link>
            </div>
          ))}
        </div>
      </section>
    </div>
  );
}
