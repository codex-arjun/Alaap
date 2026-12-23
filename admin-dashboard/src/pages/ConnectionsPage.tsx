import React, { useEffect, useState } from 'react';
import { adminApi } from '../api/client';
import { ConnectionGraph } from '../components/ConnectionGraph';
import type { ConnectionEdge } from '../types';

type Tab = 'ACTIVE' | 'PENDING' | 'BLOCKED';

export function ConnectionsPage() {
  const [tab, setTab] = useState<Tab>('ACTIVE');
  const [edges, setEdges] = useState<ConnectionEdge[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    setLoading(true);
    const fn =
      tab === 'ACTIVE'
        ? adminApi.connections
        : tab === 'PENDING'
          ? adminApi.pendingConnections
          : adminApi.blockedConnections;
    fn(0, 50)
      .then((res) => setEdges(res.items))
      .finally(() => setLoading(false));
  }, [tab]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-2xl font-bold text-white">Connection Relationships</h2>
          <p className="text-sm text-slate-400">
            Graphical and tabular overview of accepted connections, pending requests, and blocks.
          </p>
        </div>
        <div className="flex rounded-xl border border-slate-800 bg-surface-900 p-1">
          {(['ACTIVE', 'PENDING', 'BLOCKED'] as Tab[]).map((t) => (
            <button
              key={t}
              onClick={() => setTab(t)}
              className={`rounded-lg px-4 py-1.5 text-xs font-semibold transition ${
                tab === t ? 'bg-brand-600 text-white' : 'text-slate-400 hover:text-white'
              }`}
            >
              {t === 'ACTIVE' ? 'Accepted' : t === 'PENDING' ? 'Pending' : 'Blocked'}
            </button>
          ))}
        </div>
      </div>

      <ConnectionGraph edges={edges} mode={tab} />

      <div className="overflow-x-auto rounded-2xl border border-slate-800 bg-surface-900">
        <table className="w-full text-left text-sm">
          <thead className="border-b border-slate-800 text-xs uppercase tracking-wider text-slate-400">
            <tr>
              <th className="px-5 py-3">User A / Initiator</th>
              <th className="px-5 py-3">User B / Target</th>
              <th className="px-5 py-3">Relationship</th>
              <th className="px-5 py-3">Timestamp</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-800/70">
            {loading ? (
              <tr>
                <td colSpan={4} className="px-5 py-8 text-center text-slate-400">
                  Loading...
                </td>
              </tr>
            ) : edges.length === 0 ? (
              <tr>
                <td colSpan={4} className="px-5 py-8 text-center text-slate-400">
                  No records found.
                </td>
              </tr>
            ) : (
              edges.map((e) => (
                <tr key={e.id}>
                  <td className="px-5 py-3 font-medium text-white">@{e.userAUsername}</td>
                  <td className="px-5 py-3 font-medium text-white">@{e.userBUsername}</td>
                  <td className="px-5 py-3 text-xs text-slate-300">{e.status}</td>
                  <td className="px-5 py-3 text-xs text-slate-400">
                    {new Date(e.createdAt).toLocaleString()}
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
