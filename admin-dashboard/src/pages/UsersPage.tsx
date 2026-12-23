import React, { useCallback, useEffect, useState } from 'react';
import { Search, ShieldBan, ShieldCheck } from 'lucide-react';
import { adminApi } from '../api/client';
import type { AdminUserRow } from '../types';

export function UsersPage() {
  const [query, setQuery] = useState('');
  const [users, setUsers] = useState<AdminUserRow[]>([]);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState<string | null>(null);

  const load = useCallback(async (q: string) => {
    setLoading(true);
    try {
      const page = await adminApi.users(q, 0, 50);
      setUsers(page.items);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load('');
  }, [load]);

  const toggleStatus = async (user: AdminUserRow) => {
    const next = user.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE';
    const reason = window.prompt(
      `${next === 'SUSPENDED' ? 'Suspend' : 'Reactivate'} @${user.username}. Enter reason for audit log:`,
      next === 'SUSPENDED' ? 'Policy violation' : 'Issue resolved',
    );
    if (reason === null) return;
    setBusyId(user.id);
    try {
      const updated = await adminApi.updateUserStatus(user.id, next, reason);
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-2xl font-bold text-white">User Management</h2>
          <p className="text-sm text-slate-400">
            Search by username or internal UUID. Age, gender, passwords, and encryption keys are excluded.
          </p>
        </div>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            load(query);
          }}
          className="flex items-center gap-2"
        >
          <div className="relative">
            <Search className="absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Username or UUID..."
              className="w-64 rounded-xl border border-slate-700 bg-surface-900 py-2 pl-9 pr-3 text-sm text-white outline-none focus:border-brand-500"
            />
          </div>
          <button
            type="submit"
            className="rounded-xl bg-brand-600 px-4 py-2 text-sm font-medium text-white hover:bg-brand-500"
          >
            Search
          </button>
        </form>
      </div>

      <div className="overflow-x-auto rounded-2xl border border-slate-800 bg-surface-900">
        <table className="w-full text-left text-sm">
          <thead className="border-b border-slate-800 text-xs uppercase tracking-wider text-slate-400">
            <tr>
              <th className="px-5 py-3.5">User</th>
              <th className="px-5 py-3.5">UUID</th>
              <th className="px-5 py-3.5">Status</th>
              <th className="px-5 py-3.5">Connections</th>
              <th className="px-5 py-3.5">Registered</th>
              <th className="px-5 py-3.5">Last Active</th>
              <th className="px-5 py-3.5 text-right">Action</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-800/70">
            {loading ? (
              <tr>
                <td colSpan={7} className="px-5 py-8 text-center text-slate-400">
                  Loading users...
                </td>
              </tr>
            ) : users.length === 0 ? (
              <tr>
                <td colSpan={7} className="px-5 py-8 text-center text-slate-400">
                  No users found.
                </td>
              </tr>
            ) : (
              users.map((u) => (
                <tr key={u.id} className="hover:bg-slate-800/40">
                  <td className="px-5 py-3.5">
                    <div className="flex items-center gap-2.5">
                      <span
                        className={`h-2 w-2 rounded-full ${u.online ? 'bg-emerald-400' : 'bg-slate-600'}`}
                      />
                      <div>
                        <p className="font-medium text-white">{u.fullName}</p>
                        <p className="text-xs text-slate-400">@{u.username}</p>
                      </div>
                    </div>
                  </td>
                  <td className="px-5 py-3.5 font-mono text-xs text-slate-400">{u.id.slice(0, 12)}…</td>
                  <td className="px-5 py-3.5">
                    <span
                      className={`rounded-full px-2.5 py-0.5 text-xs font-medium ${
                        u.status === 'ACTIVE'
                          ? 'bg-emerald-500/15 text-emerald-300'
                          : u.status === 'SUSPENDED'
                            ? 'bg-rose-500/15 text-rose-300'
                            : 'bg-slate-700 text-slate-300'
                      }`}
                    >
                      {u.status}
                    </span>
                  </td>
                  <td className="px-5 py-3.5 text-slate-200">{u.connectionCount}</td>
                  <td className="px-5 py-3.5 text-xs text-slate-400">
                    {new Date(u.createdAt).toLocaleDateString()}
                  </td>
                  <td className="px-5 py-3.5 text-xs text-slate-400">
                    {u.lastActiveAt ? new Date(u.lastActiveAt).toLocaleString() : '—'}
                  </td>
                  <td className="px-5 py-3.5 text-right">
                    {u.status !== 'DELETED' && (
                      <button
                        disabled={busyId === u.id}
                        onClick={() => toggleStatus(u)}
                        className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-xs font-medium transition ${
                          u.status === 'ACTIVE'
                            ? 'bg-rose-500/15 text-rose-300 hover:bg-rose-500/25'
                            : 'bg-emerald-500/15 text-emerald-300 hover:bg-emerald-500/25'
                        }`}
                      >
                        {u.status === 'ACTIVE' ? (
                          <>
                            <ShieldBan className="h-3.5 w-3.5" /> Suspend
                          </>
                        ) : (
                          <>
                            <ShieldCheck className="h-3.5 w-3.5" /> Reactivate
                          </>
                        )}
                      </button>
                    )}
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
