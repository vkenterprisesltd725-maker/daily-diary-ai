'use client';

import { useEffect, useState } from 'react';
import Link from 'next/link';
import { useAdmin } from '@/components/AdminShell';
import { AdminApi, type AuditItem } from '@/lib/api';

export default function AdminProfilePage() {
  const {
    token,
    adminProfile,
    adminApk,
    downloadingApk,
    refreshTick,
    downloadAdminApk,
    signOut,
    handleApiError
  } = useAdmin();
  const [myAudits, setMyAudits] = useState<AuditItem[]>([]);

  useEffect(() => {
    let cancelled = false;
    AdminApi.getAudits(token)
      .then((list) => {
        if (!cancelled) {
          setMyAudits(list.filter((a) => !adminProfile?.sub || a.adminId === adminProfile.sub).slice(0, 10));
        }
      })
      .catch((e) => {
        if (!cancelled) handleApiError(e, 'Failed loading admin activity');
      });
    return () => {
      cancelled = true;
    };
  }, [token, adminProfile?.sub, refreshTick, handleApiError]);

  const expiresText = adminProfile?.exp ? new Date(adminProfile.exp * 1000).toLocaleString() : 'Active Session';

  return (
    <div className="space-y-5 text-xs">
      <section className="rounded-2xl border border-[#DFD5CA] bg-white p-5 space-y-4 shadow-sm">
        <div className="flex flex-wrap items-center justify-between gap-4 pb-4 border-b border-[#EAE4DB]">
          <div className="flex items-center gap-3.5">
            <div className="w-14 h-14 rounded-2xl bg-gradient-to-br from-[#3D281D] to-[#6B4631] text-amber-300 flex items-center justify-center text-lg font-bold shadow">
              {(adminProfile?.email || 'AD').slice(0, 2).toUpperCase()}
            </div>
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <h2 className="text-base font-bold text-[#2B1C15]">{adminProfile?.email || 'Authenticated Admin'}</h2>
                <span className="rounded-full bg-amber-100 border border-amber-300 px-2.5 py-0.5 text-[10px] font-mono font-bold text-[#5C3A1B]">
                  {adminProfile?.role || 'SUPER_ADMIN'}
                </span>
              </div>
              <div className="text-[#6A5D45]">
                Console Domain: <span className="font-mono text-[#3D281D]">diary.vikalabs.in</span> · MFA Verified:{' '}
                <strong>{adminProfile?.mfa ? 'Yes' : 'No'}</strong>
              </div>
            </div>
          </div>

          <button
            type="button"
            onClick={signOut}
            className="rounded-xl bg-[#93000A] px-4 py-2 font-semibold text-white hover:bg-[#7A0008] transition"
          >
            Sign Out of Admin Console
          </button>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
          <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-3">
            <div className="text-[#6A5D45]">Admin Account ID</div>
            <div className="font-mono font-semibold text-[#3D281D] mt-0.5 break-all">{adminProfile?.sub || '—'}</div>
          </div>
          <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-3">
            <div className="text-[#6A5D45]">Session Expires</div>
            <div className="font-semibold text-[#3D281D] mt-0.5">{expiresText}</div>
          </div>
          <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-3">
            <div className="text-[#6A5D45]">Privileges</div>
            <div className="font-semibold text-[#2E7D5B] mt-0.5">
              Users · Telemetry · Flags · OTA · Audit · Private APK
            </div>
          </div>
        </div>
      </section>

      {adminApk?.available && (
        <section className="rounded-2xl border border-emerald-700/25 bg-gradient-to-r from-[#F6FBF8] to-[#FFFDF9] p-5 flex flex-wrap items-center justify-between gap-4 shadow-sm">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <span className="rounded-full bg-emerald-700 px-2 py-0.5 text-[10px] font-bold text-white">ADMIN MOBILE APP</span>
              <h3 className="text-sm font-bold text-[#2B1C15]">{adminApk.filename}</h3>
            </div>
            <p className="text-[#4C463D]">
              Install on your personal Android device ({(adminApk.sizeBytes / (1024 * 1024)).toFixed(2)} MB · single-use authenticated download).
            </p>
            <p className="font-mono text-[10px] text-[#6A5D45] break-all">SHA-256: {adminApk.sha256}</p>
          </div>
          <button
            type="button"
            onClick={() => void downloadAdminApk()}
            disabled={downloadingApk}
            className="rounded-xl bg-[#2B1C15] px-4 py-2.5 font-semibold text-amber-300 shadow hover:bg-[#3D281D] transition disabled:opacity-60"
          >
            {downloadingApk ? 'Generating Single-Use Link...' : 'Download Admin Android App'}
          </button>
        </section>
      )}

      <section className="rounded-2xl border border-[#DFD5CA] bg-white p-5 space-y-3 shadow-sm">
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-bold text-[#3D281D]">Recent Actions by Your Account</h3>
          <Link href="/audit" className="text-[#B45309] font-semibold hover:underline">
            Full Audit Trail →
          </Link>
        </div>
        {myAudits.length === 0 ? (
          <div className="text-[#6A5D45]">No recent audit logs recorded yet.</div>
        ) : (
          <div className="space-y-1.5">
            {myAudits.map((a) => (
              <div key={a.id} className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] px-3 py-2 flex flex-wrap justify-between gap-2">
                <div>
                  <span className="font-mono font-bold text-[#3D281D]">{a.action}</span>{' '}
                  <span className="text-[#6A5D45]">on {a.targetType}:{a.targetId}</span>
                </div>
                <span className="font-mono text-[11px] text-[#6A5D45]">{new Date(a.createdAt).toLocaleString()}</span>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
