import React, { useEffect, useState } from 'react';
import {
  Flag,
  MessageSquare,
  Network,
  PhoneCall,
  Radio,
  ShieldAlert,
  UserPlus,
  Users,
  UsersRound,
} from 'lucide-react';
import { adminApi } from '../api/client';
import { StatCard } from '../components/StatCard';
import type { DashboardOverview } from '../types';

export function OverviewPage() {
  const [data, setData] = useState<DashboardOverview | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    adminApi
      .overview()
      .then(setData)
      .catch((e) => setError(e.response?.data?.message || 'Failed to load overview metrics'));
  }, []);

  if (error) {
    return <div className="rounded-xl border border-rose-500/30 bg-rose-500/10 p-4 text-rose-300">{error}</div>;
  }
  if (!data) {
    return <div className="text-sm text-slate-400">Loading operational overview...</div>;
  }

  return (
    <div className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h2 className="text-2xl font-bold text-white">Operational Overview</h2>
          <p className="text-sm text-slate-400">
            Real-time aggregate metrics across Alaap (end-to-end encrypted contents remain private).
          </p>
        </div>
        <span className="rounded-full border border-emerald-500/30 bg-emerald-500/10 px-3.5 py-1 text-xs font-medium text-emerald-300">
          Zero-Content Admin Mode
        </span>
      </header>

      <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        <StatCard title="Total Registered Users" value={data.totalUsers} icon={Users} accent="teal" />
        <StatCard title="Currently Online" value={data.onlineUsers} icon={Radio} accent="blue" />
        <StatCard title="Total Connections" value={data.totalConnections} icon={Network} accent="teal" />
        <StatCard
          title="Messages Sent (Count Only)"
          value={data.totalMessagesCount}
          subtitle="Ciphertext never exposed"
          icon={MessageSquare}
          accent="violet"
        />
        <StatCard
          title="Active Calls"
          value={data.activeCalls}
          subtitle={`${data.voiceCallsCount} voice · ${data.videoCallsCount} video total`}
          icon={PhoneCall}
          accent="blue"
        />
        <StatCard title="Total Groups" value={data.totalGroups} icon={UsersRound} accent="violet" />
        <StatCard
          title="New Registrations"
          value={data.newRegistrationsToday}
          subtitle={`${data.newRegistrationsWeek} this week · ${data.newRegistrationsMonth} this month`}
          icon={UserPlus}
          accent="teal"
        />
        <StatCard title="Suspended Accounts" value={data.suspendedAccounts} icon={ShieldAlert} accent="amber" />
        <StatCard title="Open User Reports" value={data.openReports} icon={Flag} accent="rose" />
      </section>
    </div>
  );
}
