import React, { useEffect, useState } from 'react';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { adminApi } from '../api/client';
import type { AnalyticsData } from '../types';

export function AnalyticsPage() {
  const [days, setDays] = useState(14);
  const [data, setData] = useState<AnalyticsData | null>(null);

  useEffect(() => {
    adminApi.analytics(days).then(setData);
  }, [days]);

  if (!data) return <div className="text-sm text-slate-400">Loading analytics...</div>;

  const callData = [
    { name: 'Voice Calls', count: data.voiceCalls },
    { name: 'Video Calls', count: data.videoCalls },
    { name: 'Accepted Conn.', count: data.acceptedConnections },
    { name: 'Pending Req.', count: data.pendingRequests },
    { name: 'Blocked', count: data.blockedRelationships },
  ];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-2xl font-bold text-white">Analytics</h2>
          <p className="text-sm text-slate-400">
            DAU: <strong className="text-white">{data.dau}</strong> · MAU:{' '}
            <strong className="text-white">{data.mau}</strong>
          </p>
        </div>
        <select
          value={days}
          onChange={(e) => setDays(Number(e.target.value))}
          className="rounded-xl border border-slate-700 bg-surface-900 px-3 py-2 text-sm text-white"
        >
          <option value={7}>Last 7 Days</option>
          <option value={14}>Last 14 Days</option>
          <option value={30}>Last 30 Days</option>
        </select>
      </div>

      <div className="grid gap-6 lg:grid-cols-2">
        <div className="rounded-2xl border border-slate-800 bg-surface-900 p-5">
          <h3 className="mb-4 text-sm font-semibold text-white">Registrations & Active Users</h3>
          <ResponsiveContainer width="100%" height={260}>
            <AreaChart data={data.series}>
              <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" />
              <XAxis dataKey="date" stroke="#64748b" fontSize={11} />
              <YAxis stroke="#64748b" fontSize={11} />
              <Tooltip contentStyle={{ background: '#0f172a', border: '1px solid #334155' }} />
              <Legend />
              <Area type="monotone" dataKey="registrations" stroke="#14b8a6" fill="#14b8a6" fillOpacity={0.2} />
              <Area type="monotone" dataKey="activeUsers" stroke="#38bdf8" fill="#38bdf8" fillOpacity={0.15} />
            </AreaChart>
          </ResponsiveContainer>
        </div>

        <div className="rounded-2xl border border-slate-800 bg-surface-900 p-5">
          <h3 className="mb-4 text-sm font-semibold text-white">Messages Sent per Day (Count Only)</h3>
          <ResponsiveContainer width="100%" height={260}>
            <BarChart data={data.series}>
              <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" />
              <XAxis dataKey="date" stroke="#64748b" fontSize={11} />
              <YAxis stroke="#64748b" fontSize={11} />
              <Tooltip contentStyle={{ background: '#0f172a', border: '1px solid #334155' }} />
              <Bar dataKey="messagesCount" fill="#8b5cf6" radius={[6, 6, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </div>

        <div className="rounded-2xl border border-slate-800 bg-surface-900 p-5 lg:col-span-2">
          <h3 className="mb-4 text-sm font-semibold text-white">Calling & Network Summary</h3>
          <ResponsiveContainer width="100%" height={240}>
            <BarChart data={callData}>
              <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" />
              <XAxis dataKey="name" stroke="#94a3b8" fontSize={12} />
              <YAxis stroke="#64748b" fontSize={11} />
              <Tooltip contentStyle={{ background: '#0f172a', border: '1px solid #334155' }} />
              <Bar dataKey="count" fill="#14b8a6" radius={[6, 6, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </div>
      </div>
    </div>
  );
}
