import type { ProfitabilityLevel } from '@/lib/types';
import { PROFITABILITY_LEVELS } from '@/lib/types';
import { formatInt } from '@/lib/format';
import type { TFn } from '@/lib/i18n/messages';
import { levelLabel } from '@/lib/i18n/labels';
import { LEVEL_STYLE } from './ui';

/** Narrower blocks than this don't get an inline label (it stays in the table). */
const MIN_LABEL_SHARE = 0.1;

/**
 * Share of trips rated Green / Amber / Red, as one tall segmented bar.
 * Status colors with an icon + name legend; exact counts in the table view.
 */
export function ProfitabilityMix({ counts, t }: { counts: Record<ProfitabilityLevel, number>; t: TFn }) {
  const total = PROFITABILITY_LEVELS.reduce((sum, level) => sum + counts[level], 0);
  if (total === 0) return null;

  const parts = PROFITABILITY_LEVELS.map((level) => ({
    level,
    count: counts[level],
    share: counts[level] / total,
  })).filter((part) => part.count > 0);

  const describe = (p: (typeof parts)[number]) =>
    t('mix.part', { label: levelLabel(t, p.level), count: formatInt(p.count), pct: Math.round(p.share * 100) });

  return (
    <div>
      <div
        role="img"
        aria-label={t('mix.aria', { parts: parts.map(describe).join('; ') })}
        className="flex h-7 w-full gap-0.5"
      >
        {parts.map((part) => (
          <div
            key={part.level}
            title={describe(part)}
            className="flex items-center rounded px-2 text-xs font-semibold"
            style={{
              width: `${part.share * 100}%`,
              background: LEVEL_STYLE[part.level].color,
              color: part.level === 'AMBER' ? 'var(--on-warning)' : 'var(--on-status)',
            }}
          >
            {part.share >= MIN_LABEL_SHARE ? `${Math.round(part.share * 100)}%` : ''}
          </div>
        ))}
      </div>

      <ul className="mt-3 flex flex-wrap gap-x-4 gap-y-1 text-sm" aria-hidden>
        {parts.map((part) => (
          <li key={part.level} className="flex items-center gap-1.5">
            <span
              className="inline-flex size-4 items-center justify-center rounded-full text-[10px] font-bold"
              style={{
                background: LEVEL_STYLE[part.level].color,
                color: part.level === 'AMBER' ? 'var(--on-warning)' : 'var(--on-status)',
              }}
            >
              {LEVEL_STYLE[part.level].icon}
            </span>
            {levelLabel(t, part.level)}
          </li>
        ))}
      </ul>

      <details className="mt-4 text-sm">
        <summary className="cursor-pointer text-ink-2">{t('chart.showTable')}</summary>
        <table className="mt-2 w-full text-left tabular-nums">
          <thead className="text-ink-2">
            <tr>
              <th className="py-1 font-medium">{t('mix.col.rating')}</th>
              <th className="py-1 text-right font-medium">{t('dash.col.trips')}</th>
              <th className="py-1 text-right font-medium">{t('mix.col.share')}</th>
            </tr>
          </thead>
          <tbody>
            {PROFITABILITY_LEVELS.map((level) => (
              <tr key={level} className="border-t border-grid">
                <td className="py-1">{levelLabel(t, level)}</td>
                <td className="py-1 text-right">{formatInt(counts[level])}</td>
                <td className="py-1 text-right">{Math.round((counts[level] / total) * 100)}%</td>
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </div>
  );
}
