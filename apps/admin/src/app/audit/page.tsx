'use client';

import { useEffect, useState } from 'react';
import { useAdmin } from '@/components/AdminShell';
import { AdminApi, type AuditItem } from '@/lib/api';

export default function AuditTrailPage() {
  const { token, refreshTick, handleApiError } = useAdmin();
  const [audits, setAudits] = useState<AuditItem[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    AdminApi.getAudits(token)
      .then((res) => {
        if (!cancelled) setAudits(res);
      })
      .catch((e) => {
        if (!cancelled) handleApiError(e, 'Failed loading audit trail');
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [token, refreshTick, handleApiError]);

  return (
    <section className="rounded-2xl border border-[#DFD5CA] bg-white p-4 overflow-x-auto shadow-sm text-xs">
      {loading && audits.length === 0 ? (
        <div className="p-2 text-[#6A5D45]">Loading audit trail...</div>
      ) : (
        <table className="w-full text-left">
          <thead className="border-b border-[#EAE4DB] text-[#6A5D45]">
            <tr>
              <th className="py-2 pr-3">Time</th>
              <th className="py-2 pr-3">Action</th>
              <th className="py-2 pr-3">Target</th>
              <th className="py-2">Diff</th>
            </tr>
          </thead>
          <tbody>
            {audits.map((a) => (
              <tr key={a.id} className="border-b last:border-0 border-[#F3EDE9]">
                <td className="py-2.5 pr-3 font-mono">{new Date(a.createdAt).toLocaleString()}</td>
                <td className="py-2.5 pr-3 font-mono font-semibold text-[#3D281D]">{a.action}</td>
                <td className="py-2.5 pr-3">{a.targetType}:{a.targetId}</td>
                <td className="py-2.5 font-mono text-[#6A5D45]">{JSON.stringify(a.diffJson)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </section>
  );
}
