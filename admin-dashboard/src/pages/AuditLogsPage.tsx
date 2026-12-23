import React, { useEffect, useState } from 'react';
import { adminApi } from '../api/client';
import type { AuditLogRow } from '../types';

export function AuditLogsPage() {
  const [logs, setLogs] = useState<AuditLogRow[]>([]);

  useEffect(() => {
    adminApi.auditLogs(0, 50).then((r) => setLogs(r.items));
  }, []);

  return (
    <div className="space-y-6">
      <div>
        <h2 className="text-2xl font-bold text-white">Administrator Audit Logs</h2>
        <p className="text-sm text-slate-400">Immutable record of every administrative action.</p>
      </div>

      <div className="overflow-x-auto rounded-2xl border border-slate-800 bg-surface-900">
        <table className="w-full text-left text-sm">
          <thead className="border-b border-slate-800 text-xs uppercase tracking-wider text-slate-400">
            <tr>
              <th className="px-5 py-3">Timestamp</th>
              <th className="px-5 py-3">Admin</th>
              <th className="px-5 py-3">Action</th>
              <th className="px-5 py-3">Target</th>
              <th className="px-5 py-3">Metadata</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-800/70">
            {logs.length === 0 ? (
              <tr>
                <td colSpan={5} className="px-5 py-8 text-center text-slate-400">
                  No audit events recorded yet.
                </td>
              </tr>
            ) : (
              logs.map((l) => (
                <tr key={l.id}>
                  <td className="px-5 py-3 text-xs text-slate-400">
                    {new Date(l.createdAt).toLocaleString()}
                  </td>
                  <td className="px-5 py-3 font-medium text-white">{l.adminUsername}</td>
                  <td className="px-5 py-3 font-mono text-xs text-brand-400">{l.action}</td>
                  <td className="px-5 py-3 text-xs text-slate-300">
                    {l.targetType} {l.targetId ? `(${l.targetId.slice(0, 8)}…)` : ''}
                  </td>
                  <td className="px-5 py-3 font-mono text-[11px] text-slate-400">
                    {JSON.stringify(l.metadata)}
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
