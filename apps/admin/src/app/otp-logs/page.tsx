'use client';

import { useEffect, useState } from 'react';
import { useAdmin } from '@/components/AdminShell';
import { AdminApi, type OtpLogItem } from '@/lib/api';

export default function OtpLogsPage() {
  const { token, refreshTick, handleApiError } = useAdmin();
  const [statusFilter, setStatusFilter] = useState('');
  const [logs, setLogs] = useState<OtpLogItem[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    AdminApi.getOtpLogs(token, statusFilter)
      .then((res) => {
        if (!cancelled) setLogs(res);
      })
      .catch((e) => {
        if (!cancelled) handleApiError(e, 'Failed loading OTP logs');
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [token, statusFilter, refreshTick, handleApiError]);

  return (
    <div className="space-y-4 text-xs">
      <div className="flex flex-wrap gap-2">
        {['', 'VERIFIED', 'SENT', 'RATE_LIMITED', 'FAILED', 'EXPIRED'].map((st) => (
          <button
            key={st || 'ALL'}
            type="button"
            onClick={() => setStatusFilter(st)}
            className={`rounded-full px-3.5 py-1.5 font-semibold transition ${
              statusFilter === st
                ? 'bg-[#3D281D] text-white'
                : 'border border-[#CFC5B9] bg-white text-[#3D281D] hover:bg-[#F4ECE3]'
            }`}
          >
            {st || 'All Statuses'}
          </button>
        ))}
      </div>

      <section className="rounded-2xl border border-[#DFD5CA] bg-white p-4 overflow-x-auto shadow-sm">
        {loading && logs.length === 0 ? (
          <div className="p-2 text-[#6A5D45]">Loading OTP logs...</div>
        ) : (
          <table className="w-full text-left text-xs">
            <thead className="border-b border-[#EAE4DB] text-[#6A5D45]">
              <tr>
                <th className="py-2 pr-3">Recipient</th>
                <th className="py-2 pr-3">Status</th>
                <th className="py-2 pr-3">IP Hash</th>
                <th className="py-2 pr-3">Attempts</th>
                <th className="py-2">Created</th>
              </tr>
            </thead>
            <tbody>
              {logs.map((l) => (
                <tr key={l.id} className="border-b last:border-0 border-[#F3EDE9]">
                  <td className="py-2.5 pr-3">{l.email}</td>
                  <td className="py-2.5 pr-3 font-mono font-semibold">{l.deliveryStatus}</td>
                  <td className="py-2.5 pr-3 font-mono">{l.ipHash}</td>
                  <td className="py-2.5 pr-3">{l.attempts}</td>
                  <td className="py-2.5 text-[#6A5D45]">{new Date(l.createdAt).toLocaleString()}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>
    </div>
  );
}
