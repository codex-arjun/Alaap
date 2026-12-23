import React, { useCallback, useEffect, useState } from 'react';
import { adminApi } from '../api/client';
import type { ReportRow } from '../types';

export function ReportsPage() {
  const [reports, setReports] = useState<ReportRow[]>([]);
  const [statusFilter, setStatusFilter] = useState('');

  const load = useCallback(() => {
    adminApi.reports(statusFilter || undefined, 0, 50).then((r) => setReports(r.items));
  }, [statusFilter]);

  useEffect(() => {
    load();
  }, [load]);

  const handleAction = async (r: ReportRow, status: ReportRow['status']) => {
    const note = window.prompt(`Resolution note for report against @${r.reportedUsername}:`, '') ?? undefined;
    const updated = await adminApi.resolveReport(r.id, status, note);
    setReports((prev) => prev.map((x) => (x.id === updated.id ? updated : x)));
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-2xl font-bold text-white">Moderation Reports</h2>
          <p className="text-sm text-slate-400">Review user-submitted reports and record moderation outcomes.</p>
        </div>
        <select
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value)}
          className="rounded-xl border border-slate-700 bg-surface-900 px-3 py-2 text-sm text-white"
        >
          <option value="">All Statuses</option>
          <option value="OPEN">Open</option>
          <option value="REVIEWING">Reviewing</option>
          <option value="RESOLVED">Resolved</option>
          <option value="DISMISSED">Dismissed</option>
        </select>
      </div>

      <div className="space-y-3">
        {reports.length === 0 ? (
          <div className="rounded-2xl border border-slate-800 bg-surface-900 p-8 text-center text-sm text-slate-400">
            No reports match this filter.
          </div>
        ) : (
          reports.map((r) => (
            <div
              key={r.id}
              className="rounded-2xl border border-slate-800 bg-surface-900 p-5 flex flex-wrap items-start justify-between gap-4"
            >
              <div>
                <div className="flex items-center gap-2">
                  <span className="font-semibold text-white">@{r.reportedUsername}</span>
                  <span className="text-xs text-slate-400">reported by @{r.reporterUsername}</span>
                  <span className="rounded-full bg-slate-800 px-2.5 py-0.5 text-xs text-amber-300">{r.status}</span>
                </div>
                <p className="mt-1 text-sm font-medium text-rose-300">{r.reason}</p>
                {r.details && <p className="mt-1 text-sm text-slate-400">{r.details}</p>}
                <p className="mt-2 text-xs text-slate-500">{new Date(r.createdAt).toLocaleString()}</p>
              </div>
              <div className="flex gap-2">
                <button
                  onClick={() => handleAction(r, 'RESOLVED')}
                  className="rounded-lg bg-emerald-600/20 px-3 py-1.5 text-xs font-medium text-emerald-300 hover:bg-emerald-600/30"
                >
                  Resolve
                </button>
                <button
                  onClick={() => handleAction(r, 'DISMISSED')}
                  className="rounded-lg bg-slate-700 px-3 py-1.5 text-xs font-medium text-slate-300 hover:bg-slate-600"
                >
                  Dismiss
                </button>
              </div>
            </div>
          ))
        )}
      </div>
    </div>
  );
}
