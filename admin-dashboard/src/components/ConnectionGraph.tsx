import React, { useMemo } from 'react';
import type { ConnectionEdge } from '../types';

interface Props {
  edges: ConnectionEdge[];
  mode: 'ACTIVE' | 'PENDING' | 'BLOCKED';
}

const STROKE_BY_MODE = {
  ACTIVE: '#14b8a6',
  PENDING: '#f59e0b',
  BLOCKED: '#f43f5e',
};

export function ConnectionGraph({ edges, mode }: Props) {
  const { nodes, links } = useMemo(() => {
    const map = new Map<string, string>();
    edges.slice(0, 40).forEach((e) => {
      map.set(e.userAId, e.userAUsername);
      map.set(e.userBId, e.userBUsername);
    });
    const list = Array.from(map.entries());
    const cx = 320;
    const cy = 190;
    const r = Math.min(150, Math.max(90, list.length * 14));
    const positioned = list.map(([id, label], i) => {
      const angle = (2 * Math.PI * i) / Math.max(1, list.length) - Math.PI / 2;
      return {
        id,
        label,
        x: cx + r * Math.cos(angle),
        y: cy + r * Math.sin(angle),
      };
    });
    const byId = new Map(positioned.map((n) => [n.id, n]));
    const resolvedLinks = edges
      .slice(0, 40)
      .map((e) => ({ from: byId.get(e.userAId), to: byId.get(e.userBId), id: e.id }))
      .filter((l) => l.from && l.to) as Array<{
      id: string;
      from: { x: number; y: number };
      to: { x: number; y: number };
    }>;
    return { nodes: positioned, links: resolvedLinks };
  }, [edges]);

  if (nodes.length === 0) {
    return (
      <div className="flex h-72 items-center justify-center rounded-xl border border-dashed border-slate-700 text-sm text-slate-400">
        No {mode.toLowerCase()} relationships to visualize yet.
      </div>
    );
  }

  return (
    <div className="overflow-x-auto rounded-xl border border-slate-800 bg-surface-950/70 p-2">
      <svg viewBox="0 0 640 380" className="mx-auto h-80 w-full max-w-3xl">
        {links.map((l) => (
          <line
            key={l.id}
            x1={l.from.x}
            y1={l.from.y}
            x2={l.to.x}
            y2={l.to.y}
            stroke={STROKE_BY_MODE[mode]}
            strokeOpacity={0.55}
            strokeWidth={2}
            strokeDasharray={mode === 'PENDING' ? '5 4' : undefined}
          />
        ))}
        {nodes.map((n) => (
          <g key={n.id}>
            <circle cx={n.x} cy={n.y} r={18} fill="#0f172a" stroke={STROKE_BY_MODE[mode]} strokeWidth={2} />
            <text x={n.x} y={n.y + 4} textAnchor="middle" fill="#e2e8f0" fontSize={10} fontWeight={600}>
              {n.label.slice(0, 3).toUpperCase()}
            </text>
            <text x={n.x} y={n.y + 32} textAnchor="middle" fill="#94a3b8" fontSize={10}>
              @{n.label}
            </text>
          </g>
        ))}
      </svg>
    </div>
  );
}
