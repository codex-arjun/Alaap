import React from 'react';
import type { LucideIcon } from 'lucide-react';

interface StatCardProps {
  title: string;
  value: string | number;
  subtitle?: string;
  icon: LucideIcon;
  accent?: 'teal' | 'blue' | 'amber' | 'rose' | 'violet';
}

const ACCENT_MAP = {
  teal: 'bg-brand-500/15 text-brand-400 border-brand-500/25',
  blue: 'bg-sky-500/15 text-sky-400 border-sky-500/25',
  amber: 'bg-amber-500/15 text-amber-400 border-amber-500/25',
  rose: 'bg-rose-500/15 text-rose-400 border-rose-500/25',
  violet: 'bg-violet-500/15 text-violet-400 border-violet-500/25',
};

export function StatCard({ title, value, subtitle, icon: Icon, accent = 'teal' }: StatCardProps) {
  return (
    <div className="rounded-2xl border border-slate-800 bg-surface-900/90 p-5 shadow-lg transition hover:border-slate-700">
      <div className="flex items-start justify-between">
        <div>
          <p className="text-xs font-medium uppercase tracking-wider text-slate-400">{title}</p>
          <p className="mt-2 text-3xl font-bold tracking-tight text-white">{value}</p>
          {subtitle && <p className="mt-1 text-xs text-slate-400">{subtitle}</p>}
        </div>
        <div className={`rounded-xl border p-2.5 ${ACCENT_MAP[accent]}`}>
          <Icon className="h-5 w-5" />
        </div>
      </div>
    </div>
  );
}
