import { describeError, getTrips } from '@/lib/api';
import { formatCompact, formatInt, formatKm, formatRate } from '@/lib/format';
import { getI18n } from '@/lib/i18n/server';
import { platformLabel, vehicleLabel } from '@/lib/i18n/labels';
import type { TripsResponse } from '@/lib/types';
import { ProfitabilityMix } from '@/components/ProfitabilityMix';
import { VehicleProfitChart } from '@/components/VehicleProfitChart';
import { Card, EmptyState, ErrorState, StatTile } from '@/components/ui';

// Live data on every request; nothing to prerender.
export const dynamic = 'force-dynamic';

export default async function DashboardPage() {
  const { t } = await getI18n();
  let data: TripsResponse;
  try {
    // Analytics cover all trips; we only need one row of the list.
    data = await getTrips({ pageSize: 1 });
  } catch (error) {
    return <ErrorState title={t('common.loadError')} message={describeError(error)} />;
  }
  const a = data.analytics;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">{t('dash.title')}</h1>
        <p className="mt-1 text-sm text-ink-2">{t('dash.subtitle')}</p>
      </div>

      {a.tripCount === 0 ? (
        <EmptyState message={t('dash.empty')} />
      ) : (
        <>
          <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
            <StatTile label={t('dash.tile.trips')} value={formatCompact(a.tripCount)} />
            <StatTile
              label={t('dash.tile.avgNet')}
              value={formatRate(a.avgNetProfitPerKm)}
              unit="LKR/km"
              hint={t('dash.tile.avgNetHint')}
            />
            <StatTile label={t('dash.tile.avgGross')} value={formatRate(a.avgGrossRatePerKm)} unit="LKR/km" />
            <StatTile label={t('dash.tile.distance')} value={formatCompact(Math.round(a.totalDistanceKm))} unit="km" />
          </div>

          <div className="grid gap-4 lg:grid-cols-5">
            <Card
              className="lg:col-span-3"
              title={t('dash.chart.title')}
              subtitle={
                a.bestVehicleType && a.worstVehicleType
                  ? t('dash.chart.subtitle', { best: vehicleLabel(t, a.bestVehicleType), worst: vehicleLabel(t, a.worstVehicleType) })
                  : undefined
              }
            >
              <VehicleProfitChart rows={a.byVehicleType} best={a.bestVehicleType} worst={a.worstVehicleType} t={t} />
            </Card>

            <div className="space-y-4 lg:col-span-2">
              <Card title={t('dash.ratings.title')} subtitle={t('dash.ratings.subtitle')}>
                <ProfitabilityMix counts={a.byProfitabilityLevel} t={t} />
              </Card>

              <Card title={t('dash.platform.title')}>
                <table className="w-full text-left text-sm tabular-nums">
                  <thead className="text-ink-2">
                    <tr>
                      <th className="py-1 font-medium">{t('dash.col.platform')}</th>
                      <th className="py-1 text-right font-medium">{t('dash.col.trips')}</th>
                      <th className="py-1 text-right font-medium">{t('dash.col.avgNet')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {a.byPlatform.map((p) => (
                      <tr key={p.platform} className="border-t border-grid">
                        <td className="py-1.5">{platformLabel(p.platform)}</td>
                        <td className="py-1.5 text-right">{formatInt(p.tripCount)}</td>
                        <td className="py-1.5 text-right">{formatRate(p.avgNetProfitPerKm)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <p className="mt-3 text-xs text-ink-2">
                  {t('dash.totals', { fares: formatCompact(a.totalFare), km: formatKm(a.totalDistanceKm) })}
                </p>
              </Card>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
