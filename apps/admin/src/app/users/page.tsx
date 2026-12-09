'use client';

import { useCallback, useEffect, useState } from 'react';
import Link from 'next/link';
import { useAdmin } from '@/components/AdminShell';
import { AdminApi, type AdminUser } from '@/lib/api';

export default function UsersDirectoryPage() {
  const { token, adminProfile, refreshTick, setNotice, setError, handleApiError } = useAdmin();
  const [users, setUsers] = useState<AdminUser[]>([]);
  const [query, setQuery] = useState('');
  const [newEmail, setNewEmail] = useState('');
  const [newName, setNewName] = useState('');
  const [newRole, setNewRole] = useState<'SUPER_ADMIN' | 'SUPPORT' | 'ANALYST'>('SUPER_ADMIN');
  const [loading, setLoading] = useState(true);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    try {
      const list = await AdminApi.getUsers(token, query);
      setUsers(list);
    } catch (e) {
      handleApiError(e, 'Failed loading users');
    } finally {
      setLoading(false);
    }
  }, [token, query, handleApiError]);

  useEffect(() => {
    void loadUsers();
  }, [loadUsers, refreshTick]);

  return (
    <div className="space-y-4">
      <div className="rounded-2xl border border-[#EAE4DB] bg-white p-3.5 text-xs text-[#4C463D] shadow-sm">
        Zero-Knowledge Boundary: Encrypted diary vault keys remain local; admins view profile directory, session telemetry, hourly device GPS coordinates, and explicitly synced diary snapshots.
      </div>

      <section className="rounded-2xl border border-[#DFD5CA] bg-white p-4 space-y-4 shadow-sm">
        <form
          onSubmit={async (e) => {
            e.preventDefault();
            if (!newEmail.trim()) return;
            setError('');
            try {
              await AdminApi.createOrPromoteUser(token, {
                email: newEmail.trim(),
                displayName: newName.trim() || undefined,
                role: newRole,
                planTier: 'PRO'
              });
              setNotice(`Saved ${newEmail.trim()} as ${newRole}`);
              setNewEmail('');
              setNewName('');
              await loadUsers();
            } catch (err) {
              handleApiError(err, 'Failed updating admin role');
            }
          }}
          className="flex flex-wrap items-center gap-2 rounded-xl border border-[#EAE4DB] bg-[#FCF9F6] p-3 text-xs"
        >
          <span className="font-semibold text-[#3D281D]">Create / Promote Admin:</span>
          <input
            type="email"
            placeholder="user@gmail.com"
            value={newEmail}
            onChange={(e) => setNewEmail(e.target.value)}
            className="rounded-lg border border-[#CFC5B9] bg-white px-2.5 py-1.5"
          />
          <input
            type="text"
            placeholder="Name (optional)"
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            className="rounded-lg border border-[#CFC5B9] bg-white px-2.5 py-1.5"
          />
          <select
            value={newRole}
            onChange={(e) => setNewRole(e.target.value as 'SUPER_ADMIN' | 'SUPPORT' | 'ANALYST')}
            className="rounded-lg border border-[#CFC5B9] bg-white px-2.5 py-1.5"
          >
            <option value="SUPER_ADMIN">SUPER_ADMIN</option>
            <option value="SUPPORT">SUPPORT</option>
            <option value="ANALYST">ANALYST</option>
          </select>
          <button type="submit" className="rounded-lg bg-[#3D281D] px-3 py-1.5 font-semibold text-white">
            Save Role
          </button>
        </form>

        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex gap-2">
            <input
              type="text"
              placeholder="Search user email or name..."
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              className="w-64 sm:w-80 rounded-lg border border-[#CFC5B9] px-3 py-1.5 text-xs"
            />
            <button
              type="button"
              onClick={() => void loadUsers()}
              className="rounded-lg bg-[#3D281D] px-3 py-1.5 text-xs font-semibold text-white"
            >
              Search
            </button>
          </div>
          <span className="text-xs text-[#6A5D45]">
            {loading ? 'Refreshing...' : `${users.length} account(s)`}
          </span>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-[#EAE4DB] text-[#6A5D45]">
              <tr>
                <th className="py-2 pr-3">User Profile</th>
                <th className="py-2 pr-3">Login / Role</th>
                <th className="py-2 pr-3">Device &amp; Live IP</th>
                <th className="py-2 pr-3">Location (Hourly)</th>
                <th className="py-2 pr-3">Diary</th>
                <th className="py-2 pr-3">Status</th>
                <th className="py-2 text-right">Actions</th>
              </tr>
            </thead>
            <tbody>
              {users.map((u) => (
                <tr key={u.id} className="border-b last:border-0 border-[#F3EDE9] align-top">
                  <td className="py-3 pr-3">
                    <div className="flex items-start gap-2.5">
                      {u.avatarBase64 ? (
                        <img
                          src={`data:image/jpeg;base64,${u.avatarBase64}`}
                          alt={u.displayName}
                          className="w-9 h-9 rounded-full object-cover border border-[#CFC5B9] shrink-0"
                        />
                      ) : (
                        <div className="w-9 h-9 rounded-full bg-[#EFE7DC] border border-[#CFC5B9] flex items-center justify-center text-[11px] font-bold text-[#3D281D] shrink-0">
                          {u.displayName.slice(0, 2).toUpperCase()}
                        </div>
                      )}
                      <div>
                        <Link href={`/users/${u.id}`} className="font-semibold text-[#3D281D] hover:underline">
                          {u.displayName}
                        </Link>
                        <div className="text-[11px] text-[#6A5D45]">{u.email}</div>
                        <div className="text-[11px] text-[#4C463D]">
                          {u.phoneNumber || 'No mobile'} · {u.dob || 'No DOB'} · {u.gender || 'Gender N/A'}
                        </div>
                      </div>
                    </div>
                  </td>
                  <td className="py-3 pr-3 space-y-1">
                    <div className="font-mono text-[11px] text-[#3D281D]">
                      {u.loginType || (u.hasGoogle ? 'GOOGLE' : 'MAIL_OTP')}
                    </div>
                    <div className="flex items-center gap-1">
                      <select
                        value={u.role}
                        disabled={u.email.toLowerCase() === (adminProfile?.email || '').toLowerCase()}
                        onChange={async (e) => {
                          try {
                            const role = e.target.value as AdminUser['role'];
                            await AdminApi.patchUser(token, u.id, { role });
                            setNotice(`${u.email} -> ${role}`);
                            await loadUsers();
                          } catch (err) {
                            handleApiError(err, 'Role change failed');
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
                        type="button"
                        onClick={async () => {
                          try {
                            await AdminApi.patchUser(token, u.id, { planTier: u.planTier === 'FREE' ? 'PRO' : 'FREE' });
                            await loadUsers();
                          } catch (err) {
                            handleApiError(err, 'Plan update failed');
                          }
                        }}
                        className="rounded border border-[#CFC5B9] px-1.5 py-0.5 text-[10px] font-medium"
                      >
                        {u.planTier}
                      </button>
                    </div>
                  </td>
                  <td className="py-3 pr-3">
                    <div className="font-medium">{u.lastDeviceName || `${u.activeDevices} active`}</div>
                    <div className="font-mono text-[11px] text-[#6A5D45]">{u.lastIp || 'No IP yet'}</div>
                  </td>
                  <td className="py-3 pr-3">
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
                      <div className="text-[10px] text-[#6A5D45]">{new Date(u.locationUpdatedAt).toLocaleString()}</div>
                    )}
                  </td>
                  <td className="py-3 pr-3">
                    <div className="font-medium">{u.diaryCount ?? 0} page(s)</div>
                    <div className="text-[11px] text-[#6A5D45]">{u.imageCount ?? 0} image(s)</div>
                  </td>
                  <td className="py-3 pr-3 font-semibold">{u.status}</td>
                  <td className="py-3 text-right space-x-1.5 whitespace-nowrap">
                    <Link
                      href={`/users/${u.id}`}
                      className="inline-block rounded border border-[#3D281D] px-2 py-1 text-[#3D281D] font-medium hover:bg-[#F4ECE3]"
                    >
                      Profile &amp; Diary
                    </Link>
                    <button
                      type="button"
                      onClick={async () => {
                        try {
                          await AdminApi.patchUser(token, u.id, { status: u.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE' });
                          await loadUsers();
                        } catch (err) {
                          handleApiError(err, 'Status change failed');
                        }
                      }}
                      className="rounded border border-[#CFC5B9] px-2 py-1"
                    >
                      {u.status === 'ACTIVE' ? 'Suspend' : 'Activate'}
                    </button>
                    <button
                      type="button"
                      onClick={async () => {
                        try {
                          await AdminApi.revokeSessions(token, u.id);
                          setNotice(`Revoked all active sessions for ${u.email}`);
                          await loadUsers();
                        } catch (err) {
                          handleApiError(err, 'Revoke failed');
                        }
                      }}
                      className="rounded bg-[#3D281D] px-2 py-1 text-white"
                    >
                      Revoke
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
