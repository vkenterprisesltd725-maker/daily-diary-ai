'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { useParams } from 'next/navigation';
import { useAdmin } from '@/components/AdminShell';
import { AdminApi, type AdminUserDetails } from '@/lib/api';

export default function UserDetailPage() {
  const params = useParams<{ id: string }>();
  const { token, refreshTick, setNotice, handleApiError } = useAdmin();
  const [user, setUser] = useState<AdminUserDetails | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (!params?.id) return;
    let cancelled = false;
    setLoading(true);
    AdminApi.getUserDetails(token, params.id)
      .then((det) => {
        if (!cancelled) setUser(det);
      })
      .catch((e) => {
        if (!cancelled) handleApiError(e, 'Failed to load user details');
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [token, params?.id, refreshTick, handleApiError]);

  if (loading && !user) {
    return <div className="rounded-2xl border border-[#DFD5CA] bg-white p-6 text-xs text-[#6A5D45]">Loading full user profile...</div>;
  }

  if (!user) {
    return (
      <div className="rounded-2xl border border-[#DFD5CA] bg-white p-6 text-xs space-y-3">
        <div className="font-semibold text-[#93000A]">User record not found.</div>
        <Link href="/users" className="inline-block rounded-lg bg-[#3D281D] px-3 py-1.5 font-semibold text-white">
          ← Back to Users
        </Link>
      </div>
    );
  }

  const avatar = user.telemetry?.avatarBase64 || user.avatarBase64;
  const phone = user.telemetry?.phoneNumber || user.phoneNumber || 'Not added';
  const dob = user.telemetry?.dob || user.dob || 'Not set';
  const gender = user.telemetry?.gender || user.gender || 'Not set';
  const bio = user.telemetry?.bio || user.bio || 'No bio set';
  const loginType = user.telemetry?.loginType || user.loginType || (user.hasGoogle ? 'GOOGLE' : 'MAIL_OTP');
  const lastIp = user.telemetry?.lastIp || user.sessions[0]?.lastIp || 'N/A';
  const deviceName = user.telemetry?.deviceName || user.sessions[0]?.deviceName || 'N/A';

  return (
    <div className="space-y-4 text-xs">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <Link href="/users" className="rounded-lg border border-[#CFC5B9] bg-white px-3 py-1.5 font-semibold text-[#3D281D] hover:bg-[#F4ECE3]">
          ← Back to Users Directory
        </Link>
        <div className="flex gap-2">
          <button
            type="button"
            onClick={async () => {
              try {
                await AdminApi.patchUser(token, user.id, { status: user.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE' });
                const det = await AdminApi.getUserDetails(token, user.id);
                setUser(det);
                setNotice(`Updated status to ${det.status}`);
              } catch (e) {
                handleApiError(e, 'Status update failed');
              }
            }}
            className="rounded-lg border border-[#CFC5B9] bg-white px-3 py-1.5 font-semibold"
          >
            {user.status === 'ACTIVE' ? 'Suspend Account' : 'Activate Account'}
          </button>
          <button
            type="button"
            onClick={async () => {
              try {
                await AdminApi.revokeSessions(token, user.id);
                const det = await AdminApi.getUserDetails(token, user.id);
                setUser(det);
                setNotice(`Revoked all sessions for ${user.email}`);
              } catch (e) {
                handleApiError(e, 'Revoke failed');
              }
            }}
            className="rounded-lg bg-[#3D281D] px-3 py-1.5 font-semibold text-white"
          >
            Revoke All Sessions
          </button>
        </div>
      </div>

      <section className="rounded-2xl border border-[#DFD5CA] bg-white p-5 space-y-4 shadow-sm">
        <div className="flex flex-wrap items-center gap-4 pb-4 border-b border-[#EAE4DB]">
          {avatar ? (
            <img
              src={`data:image/jpeg;base64,${avatar}`}
              alt={user.displayName}
              className="w-16 h-16 rounded-full object-cover border border-[#CFC5B9]"
            />
          ) : (
            <div className="w-16 h-16 rounded-full bg-[#EFE7DC] border border-[#CFC5B9] flex items-center justify-center text-lg font-bold text-[#3D281D]">
              {user.displayName.slice(0, 2).toUpperCase()}
            </div>
          )}
          <div className="space-y-1">
            <div className="flex flex-wrap items-center gap-2">
              <h2 className="text-lg font-bold text-[#3D281D]">{user.displayName}</h2>
              <span className="rounded-full bg-[#EFE7DC] px-2.5 py-0.5 text-[10px] font-mono font-bold text-[#3D281D]">{user.role}</span>
              <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 text-[10px] font-bold text-emerald-800">{user.status}</span>
            </div>
            <div className="text-[#4C463D] font-medium">{user.email}</div>
            <div className="text-[#6A5D45] italic">{bio}</div>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
          <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-3">
            <div className="text-[#6A5D45]">Mobile Number</div>
            <div className="font-bold text-[#3D281D] mt-0.5">{phone}</div>
          </div>
          <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-3">
            <div className="text-[#6A5D45]">Date of Birth</div>
            <div className="font-bold text-[#3D281D] mt-0.5">{dob}</div>
          </div>
          <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-3">
            <div className="text-[#6A5D45]">Gender</div>
            <div className="font-bold text-[#3D281D] mt-0.5">{gender}</div>
          </div>
          <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-3">
            <div className="text-[#6A5D45]">Login Method</div>
            <div className="font-mono font-bold text-[#3D281D] mt-0.5">{loginType}</div>
          </div>
          <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-3">
            <div className="text-[#6A5D45]">Live IP Address</div>
            <div className="font-mono font-bold text-[#3D281D] mt-0.5">{lastIp}</div>
          </div>
          <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-3">
            <div className="text-[#6A5D45]">Device Model</div>
            <div className="font-bold text-[#3D281D] mt-0.5">{deviceName}</div>
          </div>
          <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-3">
            <div className="text-[#6A5D45]">Hourly GPS Location</div>
            <div className="font-bold text-[#3D281D] mt-0.5">{user.telemetry?.locationLabel || 'Not reported'}</div>
            {user.telemetry?.latitude != null && user.telemetry?.longitude != null && (
              <a
                href={`https://maps.google.com/?q=${user.telemetry.latitude},${user.telemetry.longitude}`}
                target="_blank"
                rel="noopener noreferrer"
                className="font-mono text-[10px] text-[#B45309] underline"
              >
                {user.telemetry.latitude}, {user.telemetry.longitude} ↗
              </a>
            )}
          </div>
          <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-3">
            <div className="text-[#6A5D45]">Location Synced</div>
            <div className="font-bold text-[#3D281D] mt-0.5">
              {user.telemetry?.locationUpdatedAt ? new Date(user.telemetry.locationUpdatedAt).toLocaleString() : 'Never'}
            </div>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-2 pt-1 text-[11px] text-[#6A5D45]">
          <div><strong>User ID:</strong> <span className="font-mono">{user.id}</span></div>
          <div><strong>Created:</strong> {new Date(user.createdAt).toLocaleString()}</div>
          <div><strong>Last Active:</strong> {new Date(user.lastActiveAt).toLocaleString()}</div>
        </div>
      </section>

      <section className="rounded-2xl border border-[#DFD5CA] bg-white p-5 space-y-3 shadow-sm">
        <h3 className="text-sm font-bold text-[#3D281D]">
          Synced Diary Pages ({user.telemetry?.diaryPagesJson?.length ?? 0})
        </h3>
        {(user.telemetry?.diaryPagesJson?.length ?? 0) === 0 ? (
          <div className="text-[#6A5D45]">No synced diary pages received yet.</div>
        ) : (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
            {user.telemetry?.diaryPagesJson.map((dp) => (
              <div key={dp.id} className="rounded-xl border border-[#EAE4DB] bg-[#FCF9F6] p-3.5 space-y-2">
                <div className="flex justify-between font-semibold text-[#3D281D]">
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
                        <div key={pName} className="rounded-lg border border-[#EAE4DB] p-1 bg-white text-[10px]">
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
      </section>

      <section className="rounded-2xl border border-[#DFD5CA] bg-white p-5 space-y-2 shadow-sm">
        <h3 className="text-sm font-bold text-[#3D281D]">Device Sessions ({user.sessions.length})</h3>
        {user.sessions.length === 0 ? (
          <div className="text-[#6A5D45]">No recorded device sessions.</div>
        ) : (
          <div className="space-y-1.5">
            {user.sessions.map((s) => (
              <div key={s.id} className="rounded-lg bg-[#FCF9F6] border border-[#EAE4DB] px-3 py-2 font-mono text-[11px] text-[#4C463D]">
                {s.deviceName} ({s.deviceId}) · IP {s.lastIp} · {s.revokedAt ? 'Revoked' : 'Active'} · Exp {new Date(s.expiresAt).toLocaleDateString()}
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
