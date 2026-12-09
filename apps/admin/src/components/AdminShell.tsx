'use client';

import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import Link from 'next/link';
import { usePathname } from 'next/navigation';
import {
  AdminApi,
  ApiHttpError,
  decodeAdminProfileFromJwt,
  getApiBase,
  type AdminApkInfo,
  type AdminSessionProfile
} from '@/lib/api';

const IS_PROD = process.env.NODE_ENV === 'production';

interface AdminContextValue {
  token: string;
  adminProfile: AdminSessionProfile | null;
  adminApk: AdminApkInfo | null;
  downloadingApk: boolean;
  refreshTick: number;
  notice: string;
  error: string;
  setNotice: (msg: string) => void;
  setError: (msg: string) => void;
  triggerRefresh: () => void;
  handleApiError: (e: unknown, fallback?: string) => void;
  downloadAdminApk: () => Promise<void>;
  signOut: () => void;
}

const AdminContext = createContext<AdminContextValue | null>(null);

export function useAdmin() {
  const ctx = useContext(AdminContext);
  if (!ctx) throw new Error('useAdmin must be used inside AdminShell');
  return ctx;
}

const NAV_ITEMS = [
  { href: '/', label: 'Overview', badge: 'Home' },
  { href: '/users', label: 'Users & Profiles', badge: 'Live' },
  { href: '/otp-logs', label: 'Mail OTP Logs', badge: 'Auth' },
  { href: '/feedback', label: 'Bugs & Reviews', badge: 'Triage' },
  { href: '/setup', label: 'Setup & Releases', badge: 'OTA' },
  { href: '/audit', label: 'Audit Trail', badge: 'Log' },
  { href: '/profile', label: 'Admin Profile', badge: 'You' }
];

function pageHeadingForPath(pathname: string): string {
  if (pathname === '/') return 'Overview Dashboard';
  if (pathname === '/users') return 'Users, Profiles & Telemetry';
  if (pathname.startsWith('/users/')) return 'User Profile & Diary Inspector';
  if (pathname === '/otp-logs') return 'Mail OTP Delivery Logs';
  if (pathname === '/feedback') return 'Bug Reports & Reviews';
  if (pathname === '/setup') return 'Setup, Flags & OTA Releases';
  if (pathname === '/audit') return 'Admin Security Audit Trail';
  if (pathname === '/profile') return 'Admin Profile & Session';
  return 'VikaLabs Admin Console';
}

export default function AdminShell({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const [token, setToken] = useState('');
  const [ready, setReady] = useState(false);
  const [adminEmail, setAdminEmail] = useState('');
  const [adminKey, setAdminKey] = useState('');
  const [tokenInput, setTokenInput] = useState('');
  const [signingIn, setSigningIn] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const [desktopSidebarOpen, setDesktopSidebarOpen] = useState(true);
  const [adminApk, setAdminApk] = useState<AdminApkInfo | null>(null);
  const [downloadingApk, setDownloadingApk] = useState(false);
  const [refreshTick, setRefreshTick] = useState(0);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');

  useEffect(() => {
    const saved = typeof window !== 'undefined' ? window.sessionStorage.getItem('dd_admin_jwt') : null;
    if (saved) setToken(saved);
    setReady(true);
  }, []);

  useEffect(() => {
    setMenuOpen(false);
  }, [pathname]);

  const adminProfile = useMemo(() => (token ? decodeAdminProfileFromJwt(token) : null), [token]);

  const signOut = useCallback(() => {
    if (typeof window !== 'undefined') window.sessionStorage.removeItem('dd_admin_jwt');
    setToken('');
    setNotice('');
    setError('');
  }, []);

  const handleApiError = useCallback(
    (e: unknown, fallback = 'Request failed') => {
      if (e instanceof ApiHttpError && (e.status === 401 || e.status === 403)) {
        signOut();
        setError('Session expired or unauthorized. Please sign in again.');
      } else {
        setError(e instanceof Error ? e.message : fallback);
      }
    },
    [signOut]
  );

  useEffect(() => {
    if (!token) {
      setAdminApk(null);
      return;
    }
    let cancelled = false;
    AdminApi.getAdminApkInfo(token)
      .then((info) => {
        if (!cancelled) setAdminApk(info);
      })
      .catch(() => {
        if (!cancelled) setAdminApk(null);
      });
    return () => {
      cancelled = true;
    };
  }, [token, refreshTick]);

  const downloadAdminApk = useCallback(async () => {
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
      setNotice(`Downloading ${ticket.filename} (single-use ticket valid ${ticket.expiresInSeconds}s)`);
    } catch (e) {
      handleApiError(e, 'Failed to download Admin APK');
    } finally {
      setDownloadingApk(false);
    }
  }, [token, downloadingApk, handleApiError]);

  async function handleKeySignIn(e: React.FormEvent) {
    e.preventDefault();
    setError('');
    setSigningIn(true);
    try {
      const res = await AdminApi.signInWithKey(adminEmail.trim(), adminKey.trim());
      window.sessionStorage.setItem('dd_admin_jwt', res.adminToken);
      setToken(res.adminToken);
      setAdminKey('');
      setNotice(`Signed in as ${res.email} (${res.role})`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Admin sign-in failed');
    } finally {
      setSigningIn(false);
    }
  }

  function handleTokenSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!tokenInput.trim()) return;
    window.sessionStorage.setItem('dd_admin_jwt', tokenInput.trim());
    setToken(tokenInput.trim());
    setTokenInput('');
  }

  async function handleDevSignIn() {
    setError('');
    try {
      const res = await AdminApi.mintDevToken();
      window.sessionStorage.setItem('dd_admin_jwt', res.adminToken);
      setToken(res.adminToken);
      setNotice(`Signed in as ${res.email}`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to reach local dev API');
    }
  }

  if (!ready) {
    return (
      <main className="min-h-screen flex items-center justify-center bg-[#FBF7F4] text-xs text-[#6A5D45]">
        Initializing VikaLabs Admin Console...
      </main>
    );
  }

  if (!token) {
    return (
      <main className="min-h-screen flex items-center justify-center p-4 bg-gradient-to-br from-[#1C1411] via-[#261B16] to-[#120D0B]">
        <div className="w-full max-w-md rounded-3xl border border-amber-500/25 bg-[#1F1714]/95 backdrop-blur-xl p-7 shadow-2xl space-y-5 text-[#F5ECE6]">
          <div className="space-y-1.5">
            <div className="inline-flex items-center gap-2 rounded-full bg-amber-500/15 border border-amber-500/30 px-3 py-1 text-[11px] font-mono text-amber-300">
              <span className="h-2 w-2 rounded-full bg-emerald-400 animate-pulse" />
              diary.vikalabs.in · Secure Admin Portal
            </div>
            <h1 className="text-2xl font-bold tracking-tight text-white">Daily Diary AI — Admin</h1>
            <p className="text-xs text-[#B8A99F]">
              Executive Governance, Live User Profiles, Telemetry &amp; OTA Controls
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
            <button
              type="submit"
              disabled={signingIn}
              className="w-full rounded-xl bg-gradient-to-r from-amber-400 to-orange-300 py-2.5 text-xs font-bold text-[#1D120D] shadow-lg shadow-amber-500/20 hover:brightness-105 transition disabled:opacity-60"
            >
              {signingIn ? 'Verifying Credentials...' : 'Unlock Admin Panel'}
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

  const ctxValue: AdminContextValue = {
    token,
    adminProfile,
    adminApk,
    downloadingApk,
    refreshTick,
    notice,
    error,
    setNotice,
    setError,
    triggerRefresh: () => setRefreshTick((n) => n + 1),
    handleApiError,
    downloadAdminApk,
    signOut
  };

  const isNavActive = (href: string) => (href === '/' ? pathname === '/' : pathname === href || pathname.startsWith(`${href}/`));

  return (
    <AdminContext.Provider value={ctxValue}>
      <div className="min-h-screen flex bg-[#F7F1EC] text-[#2B2320]">
        {/* Mobile backdrop */}
        {menuOpen && (
          <div
            className="fixed inset-0 z-30 bg-black/45 lg:hidden"
            onClick={() => setMenuOpen(false)}
          />
        )}

        {/* Sidebar Navigation Drawer */}
        <aside
          className={`fixed lg:sticky top-0 left-0 z-40 h-screen w-64 shrink-0 bg-gradient-to-b from-[#251812] via-[#2F1F17] to-[#1D130E] text-[#F5ECE6] border-r border-amber-500/15 flex flex-col justify-between transition-transform duration-200 ${
            menuOpen ? 'translate-x-0' : '-translate-x-full'
          } ${desktopSidebarOpen ? 'lg:translate-x-0' : 'lg:hidden'}`}
        >
          <div className="p-4 space-y-5 overflow-y-auto">
            <div className="flex items-center justify-between gap-2 pb-3 border-b border-white/10">
              <Link href="/" className="flex items-center gap-2.5">
                <span className="inline-flex h-9 w-9 items-center justify-center rounded-xl bg-amber-400/20 border border-amber-400/35 text-sm font-bold text-amber-300">
                  V
                </span>
                <div>
                  <div className="text-sm font-bold tracking-tight text-white">VikaLabs Admin</div>
                  <div className="text-[10px] font-mono text-emerald-300">● diary.vikalabs.in</div>
                </div>
              </Link>
              <button
                type="button"
                aria-label="Close Menu"
                onClick={() => setMenuOpen(false)}
                className="lg:hidden rounded-lg px-2 py-1 text-xs text-[#D6C7BD] hover:bg-white/10"
              >
                ✕
              </button>
            </div>

            <nav className="space-y-1 text-xs">
              {NAV_ITEMS.map((item) => {
                const active = isNavActive(item.href);
                return (
                  <Link
                    key={item.href}
                    href={item.href}
                    className={`flex items-center justify-between rounded-xl px-3.5 py-2.5 font-medium transition ${
                      active
                        ? 'bg-gradient-to-r from-amber-400 to-orange-300 text-[#1F140F] font-bold shadow'
                        : 'text-[#DFD2C8] hover:bg-white/10 hover:text-white'
                    }`}
                  >
                    <span>{item.label}</span>
                    <span
                      className={`rounded-md px-1.5 py-0.5 text-[10px] font-mono ${
                        active ? 'bg-black/15 text-[#1F140F]' : 'bg-white/10 text-[#C8B9AE]'
                      }`}
                    >
                      {item.badge}
                    </span>
                  </Link>
                );
              })}
            </nav>

            {adminApk?.available && (
              <div className="rounded-2xl border border-emerald-400/25 bg-emerald-500/10 p-3 space-y-2 text-[11px]">
                <div className="font-semibold text-emerald-200">Admin Android App</div>
                <div className="text-[#C8B9AE]">
                  v{adminApk.versionName} · {(adminApk.sizeBytes / (1024 * 1024)).toFixed(1)} MB
                </div>
                <button
                  type="button"
                  onClick={() => void downloadAdminApk()}
                  disabled={downloadingApk}
                  className="w-full rounded-lg bg-emerald-400 py-1.5 text-[11px] font-bold text-[#0F2419] hover:bg-emerald-300 transition disabled:opacity-60"
                >
                  {downloadingApk ? 'Preparing APK...' : 'Download APK'}
                </button>
              </div>
            )}
          </div>

          <div className="p-4 border-t border-white/10 space-y-2 text-xs">
            <Link
              href="/profile"
              className="flex items-center gap-2.5 rounded-xl bg-white/5 p-2.5 hover:bg-white/10 transition"
            >
              <div className="h-8 w-8 rounded-full bg-amber-400 text-[#221610] flex items-center justify-center font-bold text-xs shrink-0">
                {(adminProfile?.email || 'AD').slice(0, 2).toUpperCase()}
              </div>
              <div className="min-w-0">
                <div className="font-semibold text-white truncate">{adminProfile?.email || 'Admin'}</div>
                <div className="text-[10px] font-mono text-amber-300">{adminProfile?.role || 'SUPER_ADMIN'}</div>
              </div>
            </Link>
            <button
              type="button"
              onClick={signOut}
              className="w-full rounded-xl border border-white/15 py-1.5 text-[11px] font-semibold text-[#EADFD7] hover:bg-white/10 transition"
            >
              Sign Out
            </button>
          </div>
        </aside>

        {/* Main Content Column */}
        <div className="flex-1 min-w-0 flex flex-col">
          <header className="sticky top-0 z-20 bg-[#FBF7F4]/90 backdrop-blur-md border-b border-[#E5DBD1] px-4 sm:px-6 py-3 flex items-center justify-between gap-3">
            <div className="flex items-center gap-3 min-w-0">
              <button
                type="button"
                aria-label="Toggle Menu"
                onClick={() => {
                  if (typeof window !== 'undefined' && window.innerWidth >= 1024) {
                    setDesktopSidebarOpen((v) => !v);
                  } else {
                    setMenuOpen((v) => !v);
                  }
                }}
                className="inline-flex items-center gap-1.5 rounded-xl border border-[#CFC5B9] bg-white px-3 py-1.5 text-xs font-semibold text-[#3D281D] shadow-sm hover:bg-[#F4ECE3] transition"
              >
                <span className="text-sm leading-none">☰</span>
                <span>Menu</span>
              </button>
              <div className="min-w-0">
                <h1 className="text-sm sm:text-base font-bold text-[#2B1C15] truncate">
                  {pageHeadingForPath(pathname)}
                </h1>
              </div>
            </div>

            <div className="flex items-center gap-2 text-xs shrink-0">
              <button
                type="button"
                onClick={() => setRefreshTick((n) => n + 1)}
                className="rounded-full border border-[#CFC5B9] bg-white px-3 py-1.5 font-medium text-[#3D281D] hover:bg-[#F4ECE3] transition"
              >
                Refresh Live
              </button>
              <Link
                href="/setup"
                className="hidden sm:inline-flex rounded-full border border-[#CFC5B9] bg-white px-3 py-1.5 font-medium text-[#3D281D] hover:bg-[#F4ECE3] transition"
              >
                Setup
              </Link>
              <Link
                href="/profile"
                className="inline-flex items-center gap-2 rounded-full bg-[#3D281D] px-3 py-1.5 font-semibold text-amber-200 hover:bg-[#2B1C15] transition"
              >
                <span className="h-4 w-4 rounded-full bg-amber-400 text-[#221610] inline-flex items-center justify-center text-[9px] font-bold">
                  {(adminProfile?.email || 'A').slice(0, 1).toUpperCase()}
                </span>
                <span className="hidden md:inline max-w-[140px] truncate">{adminProfile?.email || 'Profile'}</span>
                <span className="md:hidden">Profile</span>
              </Link>
            </div>
          </header>

          <main className="flex-1 max-w-7xl w-full mx-auto p-4 sm:p-6 space-y-5">
            {error && (
              <div className="rounded-2xl border border-red-200 bg-[#FFDAD6] px-4 py-2.5 text-xs text-[#93000A] flex items-center justify-between gap-2">
                <span>{error}</span>
                <button type="button" onClick={() => setError('')} className="font-bold">✕</button>
              </div>
            )}
            {notice && (
              <div className="rounded-2xl border border-amber-200 bg-[#F4E3C9] px-4 py-2.5 text-xs text-[#3D281D] font-medium flex items-center justify-between gap-2">
                <span>{notice}</span>
                <button type="button" onClick={() => setNotice('')} className="font-bold">✕</button>
              </div>
            )}
            {children}
          </main>
        </div>
      </div>
    </AdminContext.Provider>
  );
}
