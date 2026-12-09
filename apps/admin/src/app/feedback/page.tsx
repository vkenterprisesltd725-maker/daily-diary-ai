'use client';

import { useCallback, useEffect, useState } from 'react';
import { useAdmin } from '@/components/AdminShell';
import { AdminApi, type BugReportItem, type ReviewItem } from '@/lib/api';

export default function FeedbackPage() {
  const { token, refreshTick, setNotice, handleApiError } = useAdmin();
  const [bugs, setBugs] = useState<BugReportItem[]>([]);
  const [reviews, setReviews] = useState<ReviewItem[]>([]);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const fb = await AdminApi.getFeedback(token);
      setBugs(fb.bugReports);
      setReviews(fb.reviews);
    } catch (e) {
      handleApiError(e, 'Failed loading feedback');
    } finally {
      setLoading(false);
    }
  }, [token, handleApiError]);

  useEffect(() => {
    void load();
  }, [load, refreshTick]);

  return (
    <div className="grid grid-cols-1 lg:grid-cols-2 gap-4 text-xs">
      <section className="rounded-2xl border border-[#DFD5CA] bg-white p-4 space-y-2.5 shadow-sm">
        <h2 className="text-sm font-bold text-[#3D281D]">Bug Reports ({bugs.length})</h2>
        {loading && bugs.length === 0 ? (
          <div className="text-[#6A5D45]">Loading bug reports...</div>
        ) : bugs.length === 0 ? (
          <div className="text-[#6A5D45]">No bug reports submitted yet.</div>
        ) : (
          bugs.map((b) => (
            <div key={b.id} className="rounded-xl border border-[#EAE4DB] bg-[#FCF9F6] p-3 space-y-1.5">
              <div className="flex justify-between font-semibold text-[#3D281D]">
                <span>{b.category} ({b.severity})</span>
                <span className="font-mono">{b.status}</span>
              </div>
              <p className="text-[#2B2320]">{b.description}</p>
              <button
                type="button"
                onClick={async () => {
                  try {
                    const nextStatus = b.status === 'RESOLVED' ? 'OPEN' : 'RESOLVED';
                    await AdminApi.patchBugStatus(token, b.id, nextStatus);
                    setNotice(`Bug report marked ${nextStatus}`);
                    await load();
                  } catch (e) {
                    handleApiError(e, 'Failed updating bug status');
                  }
                }}
                className="rounded-lg border border-[#CFC5B9] bg-white px-2.5 py-1 font-medium hover:bg-[#F4ECE3]"
              >
                {b.status === 'RESOLVED' ? 'Reopen' : 'Mark Resolved'}
              </button>
            </div>
          ))
        )}
      </section>

      <section className="rounded-2xl border border-[#DFD5CA] bg-white p-4 space-y-2.5 shadow-sm">
        <h2 className="text-sm font-bold text-[#3D281D]">Reviews &amp; Suggestions ({reviews.length})</h2>
        {loading && reviews.length === 0 ? (
          <div className="text-[#6A5D45]">Loading reviews...</div>
        ) : reviews.length === 0 ? (
          <div className="text-[#6A5D45]">No reviews submitted yet.</div>
        ) : (
          reviews.map((r) => (
            <div key={r.id} className="rounded-xl border border-[#EAE4DB] bg-[#FCF9F6] p-3 space-y-1">
              <div className="flex justify-between font-semibold text-[#3D281D]">
                <span>{r.feedbackType}</span>
                <span>{r.stars} / 5 Stars</span>
              </div>
              <p className="text-[#2B2320]">&ldquo;{r.message}&rdquo;</p>
            </div>
          ))
        )}
      </section>
    </div>
  );
}
