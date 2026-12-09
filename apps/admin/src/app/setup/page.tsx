'use client';

import { useEffect, useState } from 'react';
import { useAdmin } from '@/components/AdminShell';
import { AdminApi, type AppUpdateManifestAdmin, type BootstrapFlags } from '@/lib/api';

export default function SetupAndReleasesPage() {
  const {
    token,
    refreshTick,
    adminApk,
    downloadingApk,
    downloadAdminApk,
    setNotice,
    handleApiError
  } = useAdmin();
  const [flags, setFlags] = useState<BootstrapFlags | null>(null);
  const [appUpdate, setAppUpdate] = useState<AppUpdateManifestAdmin | null>(null);
  const [savingUpdate, setSavingUpdate] = useState(false);

  useEffect(() => {
    let cancelled = false;
    Promise.all([AdminApi.getOverview(token), AdminApi.getAppUpdate(token)])
      .then(([ov, upd]) => {
        if (cancelled) return;
        setFlags(ov.flags);
        setAppUpdate(upd);
      })
      .catch((e) => {
        if (!cancelled) handleApiError(e, 'Failed loading setup configuration');
      });
    return () => {
      cancelled = true;
    };
  }, [token, refreshTick, handleApiError]);

  async function toggleFlag(key: keyof BootstrapFlags, val: boolean) {
    try {
      const updated = await AdminApi.updateFlags(token, { [key]: val });
      setFlags(updated);
      setNotice(`Updated flag ${key} = ${String(val)}`);
    } catch (e) {
      handleApiError(e, 'Failed updating flag');
    }
  }

  return (
    <div className="space-y-5 text-xs">
      {adminApk?.available && (
        <section className="rounded-2xl border border-emerald-700/25 bg-gradient-to-r from-[#F6FBF8] to-[#FFFDF9] p-5 flex flex-wrap items-center justify-between gap-4 shadow-sm">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <span className="rounded-full bg-emerald-700 px-2 py-0.5 text-[10px] font-bold text-white">PRIVATE ADMIN APK</span>
              <h2 className="text-sm font-bold text-[#2B1C15]">
                Download Daily Diary Admin Android App (v{adminApk.versionName})
              </h2>
            </div>
            <p className="text-[#4C463D]">
              Protected behind Admin authentication using a 60-second single-use ticket ({(adminApk.sizeBytes / (1024 * 1024)).toFixed(2)} MB). Public `/downloads/` returns 404.
            </p>
            <p className="font-mono text-[10px] text-[#6A5D45] break-all">SHA-256: {adminApk.sha256}</p>
          </div>
          <button
            type="button"
            onClick={() => void downloadAdminApk()}
            disabled={downloadingApk}
            className="rounded-xl bg-[#2B1C15] px-4 py-2.5 font-semibold text-amber-300 shadow hover:bg-[#3D281D] transition disabled:opacity-60"
          >
            {downloadingApk ? 'Generating Single-Use Ticket...' : `Download ${adminApk.filename}`}
          </button>
        </section>
      )}

      {flags && (
        <section className="rounded-2xl border border-[#DFD5CA] bg-white p-5 space-y-3 shadow-sm">
          <h2 className="text-sm font-bold text-[#3D281D]">Remote Feature Flags (Live App Bootstrap)</h2>
          <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5">
            {(['enable_ai_offline_gemma', 'enable_gdrive_sync', 'enable_whatsapp_wish', 'enable_mail_otp', 'maintenance_mode'] as const).map((k) => (
              <label
                key={k}
                className="flex items-center justify-between rounded-xl border border-[#EAE4DB] bg-[#FCF9F6] p-3 cursor-pointer hover:bg-[#F4ECE3] transition"
              >
                <span className="font-mono font-medium text-[#3D281D]">{k}</span>
                <input
                  type="checkbox"
                  checked={flags[k]}
                  onChange={(e) => void toggleFlag(k, e.target.checked)}
                  className="h-4 w-4 accent-[#3D281D]"
                />
              </label>
            ))}
          </div>
        </section>
      )}

      {appUpdate && (
        <section className="rounded-2xl border border-[#DFD5CA] bg-white p-5 space-y-4 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-sm font-bold text-[#3D281D]">App Auto-Update &amp; Smart Delta OTA Setup</h2>
            <span className="rounded-full bg-[#F0DDBF] px-3 py-1 font-mono text-[11px] font-semibold text-[#3D281D]">
              Live v{appUpdate.latestVersionName} (code {appUpdate.latestVersionCode}) · OTA r{appUpdate.otaRevision} · {appUpdate.deltaPatches.length} delta(s)
            </span>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
            <label className="space-y-1">
              <span className="text-[#6A5D45] block">Version Code</span>
              <input
                type="number"
                value={appUpdate.latestVersionCode}
                onChange={(e) => setAppUpdate({ ...appUpdate, latestVersionCode: Number(e.target.value) || 1 })}
                className="w-full rounded-lg border border-[#CFC5B9] px-3 py-2"
              />
            </label>
            <label className="space-y-1">
              <span className="text-[#6A5D45] block">Version Name</span>
              <input
                type="text"
                value={appUpdate.latestVersionName}
                onChange={(e) => setAppUpdate({ ...appUpdate, latestVersionName: e.target.value })}
                className="w-full rounded-lg border border-[#CFC5B9] px-3 py-2"
              />
            </label>
            <label className="space-y-1">
              <span className="text-[#6A5D45] block">OTA Revision</span>
              <input
                type="number"
                value={appUpdate.otaRevision}
                onChange={(e) => setAppUpdate({ ...appUpdate, otaRevision: Number(e.target.value) || 1 })}
                className="w-full rounded-lg border border-[#CFC5B9] px-3 py-2"
              />
            </label>
          </div>

          <label className="space-y-1 block">
            <span className="text-[#6A5D45] block">Banner Message</span>
            <input
              type="text"
              value={appUpdate.bannerMessage}
              onChange={(e) => setAppUpdate({ ...appUpdate, bannerMessage: e.target.value })}
              className="w-full rounded-lg border border-[#CFC5B9] px-3 py-2"
            />
          </label>

          <label className="space-y-1 block">
            <span className="text-[#6A5D45] block">Release Notes / Announcement</span>
            <input
              type="text"
              value={appUpdate.releaseNotes}
              onChange={(e) => setAppUpdate({ ...appUpdate, releaseNotes: e.target.value })}
              className="w-full rounded-lg border border-[#CFC5B9] px-3 py-2"
            />
          </label>

          <button
            type="button"
            disabled={savingUpdate}
            onClick={async () => {
              setSavingUpdate(true);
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
              } catch (err) {
                handleApiError(err, 'Failed publishing update');
              } finally {
                setSavingUpdate(false);
              }
            }}
            className="rounded-xl bg-[#3D281D] px-4 py-2 font-semibold text-white hover:bg-[#2B1C15] disabled:opacity-60"
          >
            {savingUpdate ? 'Publishing...' : 'Publish Update / Bump OTA'}
          </button>

          {appUpdate.deltaPatches.length > 0 && (
            <div className="pt-3 border-t border-[#EAE4DB] space-y-1.5">
              <div className="font-semibold text-[#3D281D]">Active Smart Delta Patches</div>
              {appUpdate.deltaPatches.map((dp) => (
                <div key={dp.patchSha256} className="rounded-lg bg-[#FCF9F6] border border-[#EAE4DB] p-2.5 font-mono text-[11px] text-[#4C463D] break-all">
                  {(dp.patchSizeBytes / (1024 * 1024)).toFixed(2)} MB · from {dp.fromApkSha256.slice(0, 12)}... → target {dp.targetApkSha256.slice(0, 12)}...
                </div>
              ))}
            </div>
          )}
        </section>
      )}

      <section className="rounded-2xl border border-[#DFD5CA] bg-white p-5 space-y-2 shadow-sm">
        <h2 className="text-sm font-bold text-[#3D281D]">Production Security Configuration</h2>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-2.5 text-[11px] text-[#4C463D]">
          <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-3">
            <strong>Transport &amp; Headers:</strong> HTTPS via Caddy with HSTS, `X-Frame-Options: DENY`, `nosniff`, and `no-store` admin API caching.
          </div>
          <div className="rounded-xl bg-[#FCF9F6] border border-[#EAE4DB] p-3">
            <strong>Access Control:</strong> Rate-limited Admin login (`429`), strict origin CORS in production, and one-time 60s Admin APK tickets.
          </div>
        </div>
      </section>
    </div>
  );
}
