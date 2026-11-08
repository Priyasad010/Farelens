import type { ProfitabilityLevel } from '@/lib/types';
import { LEVEL_LABELS } from '@/lib/format';

/** Panel on the chart surface. */
export function Card({
  title,
  subtitle,
  children,
  className = '',
}: {
  title?: string;
  subtitle?: string;
  children: React.ReactNode;
  className?: string;
}) {
  return (
    <section className={`rounded-xl border border-border bg-surface p-5 ${className}`}>
      {title && <h2 className="text-base font-semibold">{title}</h2>}
      {subtitle && <p className="mt-0.5 text-sm text-ink-2">{subtitle}</p>}
      <div className={title || subtitle ? 'mt-4' : ''}>{children}</div>
    </section>
  );
}

/** Stat tile: label, value, optional unit and hint. */
export function StatTile({ label, value, unit, hint }: { label: string; value: string; unit?: string; hint?: string }) {
  return (
    <div className="rounded-xl border border-border bg-surface p-5">
      <p className="text-sm text-ink-2">{label}</p>
      <p className="mt-1 text-3xl font-semibold">
        {value}
        {unit && <span className="ml-1 text-base font-normal text-ink-2">{unit}</span>}
      </p>
      {hint && <p className="mt-1 text-xs text-ink-2">{hint}</p>}
    </div>
  );
}

export function ErrorState({ title = 'Could not load data', message }: { title?: string; message: string }) {
  return (
    <div role="alert" className="rounded-xl border border-border bg-surface p-6">
      <p className="font-semibold">
        <span aria-hidden className="mr-2 text-critical">
          ✕
        </span>
        {title}
      </p>
      <p className="mt-1 text-sm text-ink-2">{message}</p>
    </div>
  );
}

export function EmptyState({ message }: { message: string }) {
  return <p className="rounded-xl border border-dashed border-axis p-8 text-center text-sm text-ink-2">{message}</p>;
}

/** Status color + icon + text, so the level never relies on color alone. */
export const LEVEL_STYLE: Record<ProfitabilityLevel, { color: string; icon: string }> = {
  GREEN: { color: 'var(--good)', icon: '✓' },
  AMBER: { color: 'var(--warning)', icon: '!' },
  RED: { color: 'var(--critical)', icon: '✕' },
};

export function LevelBadge({ level }: { level: ProfitabilityLevel }) {
  const { color, icon } = LEVEL_STYLE[level];
  return (
    <span className="inline-flex items-center gap-1.5 whitespace-nowrap text-sm">
      <span
        aria-hidden
        className="inline-flex size-4 items-center justify-center rounded-full text-[10px] font-bold"
        style={{ background: color, color: level === 'AMBER' ? 'var(--on-warning)' : 'var(--on-status)' }}
      >
        {icon}
      </span>
      {LEVEL_LABELS[level]}
    </span>
  );
}
