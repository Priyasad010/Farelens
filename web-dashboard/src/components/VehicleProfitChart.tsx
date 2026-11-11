import type { VehicleStats, VehicleType } from '@/lib/types';
import { formatInt, formatRate } from '@/lib/format';
import type { TFn } from '@/lib/i18n/messages';
import { vehicleLabel } from '@/lib/i18n/labels';

/**
 * Horizontal bar chart: average net profit per km for each vehicle type,
 * ranked best to worst. Plain HTML/CSS, rendered on the server.
 *
 * - Single series, so one hue (--series-1) and no legend; the card title names it.
 * - Bars are 16px thick with a 4px rounded data end, square at the zero baseline.
 *   Negative averages (losses) grow left from the same baseline.
 * - Value at each bar tip in text ink; "Best"/"Worst" tags label the extremes.
 * - Hover/focus tooltip with trip count; a table view below for exact values.
 */
export function VehicleProfitChart({
  rows,
  best,
  worst,
  t,
}: {
  rows: VehicleStats[];
  best: VehicleType | null;
  worst: VehicleType | null;
  t: TFn;
}) {
  const ranked = rows
    .filter((row): row is VehicleStats & { avgNetProfitPerKm: number } => row.avgNetProfitPerKm !== null)
    .sort((a, b) => b.avgNetProfitPerKm - a.avgNetProfitPerKm);

  const values = ranked.map((row) => row.avgNetProfitPerKm);
  const min = Math.min(0, ...values);
  const max = Math.max(0, ...values);
  const span = max - min || 1;
  /** Position of the zero baseline, % from the left of the track. */
  const zeroPct = ((0 - min) / span) * 100;

  return (
    <div>
      <ul className="space-y-2" aria-label={t('chart.aria')}>
        {ranked.map((row) => {
          const value = row.avgNetProfitPerKm;
          const widthPct = (Math.abs(value) / span) * 100;
          const leftPct = value >= 0 ? zeroPct : zeroPct - widthPct;
          const tag = row.vehicleType === best ? t('chart.best') : row.vehicleType === worst ? t('chart.worst') : null;
          const label = vehicleLabel(t, row.vehicleType);
          return (
            <li
              key={row.vehicleType}
              tabIndex={0}
              aria-label={t('chart.rowAria', { label, value: formatRate(value), count: row.tripCount })}
              className="group relative grid grid-cols-[6.5rem_1fr_4.5rem] items-center gap-3 rounded outline-none focus-visible:ring-2 focus-visible:ring-accent"
            >
              <span className="truncate text-sm">
                {label}
                {tag && <span className="ml-1.5 text-xs font-medium text-ink-2">· {tag}</span>}
              </span>

              {/* Track: generous hit area, thin mark. */}
              <span className="relative block h-7">
                <span aria-hidden className="absolute inset-y-0 w-px bg-axis" style={{ left: `${zeroPct}%` }} />
                <span
                  aria-hidden
                  className={`absolute top-1/2 h-4 -translate-y-1/2 bg-series-1 ${
                    value >= 0 ? 'rounded-r' : 'rounded-l'
                  } group-hover:opacity-85`}
                  style={{ left: `${leftPct}%`, width: `${Math.max(widthPct, 0.5)}%` }}
                />
              </span>

              <span className="text-right text-sm tabular-nums">{formatRate(value)}</span>

              {/* Tooltip */}
              <span
                role="tooltip"
                className="pointer-events-none invisible absolute bottom-full left-28 z-10 mb-1 rounded-md border border-border bg-surface px-3 py-2 text-xs shadow-sm group-hover:visible group-focus-visible:visible"
              >
                <span className="block font-medium">{label}</span>
                <span className="block text-ink-2">
                  {t('chart.tooltip', { value: formatRate(value), count: formatInt(row.tripCount) })}
                </span>
              </span>
            </li>
          );
        })}
      </ul>
      <p className="mt-2 text-xs text-ink-2">{t('chart.note')}</p>

      <details className="mt-4 text-sm">
        <summary className="cursor-pointer text-ink-2">{t('chart.showTable')}</summary>
        <table className="mt-2 w-full text-left tabular-nums">
          <thead className="text-ink-2">
            <tr>
              <th className="py-1 font-medium">{t('chart.col.vehicle')}</th>
              <th className="py-1 text-right font-medium">{t('dash.col.trips')}</th>
              <th className="py-1 text-right font-medium">{t('chart.col.gross')}</th>
              <th className="py-1 text-right font-medium">{t('chart.col.net')}</th>
            </tr>
          </thead>
          <tbody>
            {ranked.map((row) => (
              <tr key={row.vehicleType} className="border-t border-grid">
                <td className="py-1">{vehicleLabel(t, row.vehicleType)}</td>
                <td className="py-1 text-right">{formatInt(row.tripCount)}</td>
                <td className="py-1 text-right">{formatRate(row.avgGrossRatePerKm)}</td>
                <td className="py-1 text-right">{formatRate(row.avgNetProfitPerKm)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </div>
  );
}
