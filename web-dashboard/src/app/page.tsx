import { describeError, getTrips } from '@/lib/api';
import { PLATFORM_LABELS, VEHICLE_LABELS, formatCompact, formatInt, formatKm, formatRate } from '@/lib/format';
import type { TripsResponse } from '@/lib/types';
import { ProfitabilityMix } from '@/components/ProfitabilityMix';
import { VehicleProfitChart } from '@/components/VehicleProfitChart';
import { Card, EmptyState, ErrorState, StatTile } from '@/components/ui';

// Live data on every request; nothing to prerender.
export const dynamic = 'force-dynamic';

export default async function DashboardPage() {
  let data: TripsResponse;
  try {
    // Analytics cover all trips; we only need one row of the list.
    data = await getTrips({ pageSize: 1 });
  } catch (error) {
    return <ErrorState message={describeError(error)} />;
  }
  const a = data.analytics;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Dashboard</h1>
        <p className="mt-1 text-sm text-ink-2">All trips logged by drivers.</p>
      </div>

      {a.tripCount === 0 ? (
        <EmptyState message="No trips yet. Trips appear here once drivers' apps start syncing." />
      ) : (
        <>
          <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
            <StatTile label="Trips" value={formatCompact(a.tripCount)} />
            <StatTile
              label="Avg net profit"
              value={formatRate(a.avgNetProfitPerKm)}
              unit="LKR/km"
              hint="After commission and running cost"
            />
            <StatTile label="Avg gross rate" value={formatRate(a.avgGrossRatePerKm)} unit="LKR/km" />
            <StatTile label="Distance" value={formatCompact(Math.round(a.totalDistanceKm))} unit="km" />
          </div>

          <div className="grid gap-4 lg:grid-cols-5">
            <Card
              className="lg:col-span-3"
              title="Average net profit by vehicle"
              subtitle={
                a.bestVehicleType && a.worstVehicleType
                  ? `${VEHICLE_LABELS[a.bestVehicleType]} earns the most per km, ${VEHICLE_LABELS[a.worstVehicleType]} the least.`
                  : undefined
              }
            >
              <VehicleProfitChart rows={a.byVehicleType} best={a.bestVehicleType} worst={a.worstVehicleType} />
            </Card>

            <div className="space-y-4 lg:col-span-2">
              <Card title="Trip ratings" subtitle="Share of trips rated Green, Amber or Red on the overlay.">
                <ProfitabilityMix counts={a.byProfitabilityLevel} />
              </Card>

              <Card title="By platform">
                <table className="w-full text-left text-sm tabular-nums">
                  <thead className="text-ink-2">
                    <tr>
                      <th className="py-1 font-medium">Platform</th>
                      <th className="py-1 text-right font-medium">Trips</th>
                      <th className="py-1 text-right font-medium">Avg net /km</th>
                    </tr>
                  </thead>
                  <tbody>
                    {a.byPlatform.map((p) => (
                      <tr key={p.platform} className="border-t border-grid">
                        <td className="py-1.5">{PLATFORM_LABELS[p.platform]}</td>
                        <td className="py-1.5 text-right">{formatInt(p.tripCount)}</td>
                        <td className="py-1.5 text-right">{formatRate(p.avgNetProfitPerKm)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                <p className="mt-3 text-xs text-ink-2">
                  Total fares LKR {formatCompact(a.totalFare)} over {formatKm(a.totalDistanceKm)} km.
                </p>
              </Card>
            </div>
          </div>
        </>
      )}
    </div>
  );
}
