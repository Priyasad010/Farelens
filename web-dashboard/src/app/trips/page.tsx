import Link from 'next/link';
import { describeError, getTrips } from '@/lib/api';
import {
  PLATFORM_LABELS,
  VEHICLE_LABELS,
  endOfDaySL,
  formatDateTime,
  formatInt,
  formatKm,
  formatRate,
  startOfDaySL,
} from '@/lib/format';
import { PLATFORMS, VEHICLE_TYPES, type Platform, type TripsResponse, type VehicleType } from '@/lib/types';
import { EmptyState, ErrorState, LevelBadge } from '@/components/ui';

export const dynamic = 'force-dynamic';

const PAGE_SIZE = 25;
const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

type SearchParams = Record<string, string | string[] | undefined>;

/** Reads filters from the URL, ignoring anything malformed. */
function parseFilters(params: SearchParams) {
  const one = (key: string) => (typeof params[key] === 'string' ? (params[key] as string) : undefined);
  const from = one('from');
  const to = one('to');
  const vehicleType = one('vehicleType');
  const platform = one('platform');
  const page = Number(one('page'));
  return {
    from: from && DATE_PATTERN.test(from) ? from : undefined,
    to: to && DATE_PATTERN.test(to) ? to : undefined,
    vehicleType: VEHICLE_TYPES.includes(vehicleType as VehicleType) ? (vehicleType as VehicleType) : undefined,
    platform: PLATFORMS.includes(platform as Platform) ? (platform as Platform) : undefined,
    page: Number.isInteger(page) && page > 0 ? page : 1,
  };
}

type Filters = ReturnType<typeof parseFilters>;

function pageHref(filters: Filters, page: number) {
  const params = new URLSearchParams();
  if (filters.from) params.set('from', filters.from);
  if (filters.to) params.set('to', filters.to);
  if (filters.vehicleType) params.set('vehicleType', filters.vehicleType);
  if (filters.platform) params.set('platform', filters.platform);
  if (page > 1) params.set('page', String(page));
  const query = params.toString();
  return query ? `/trips?${query}` : '/trips';
}

export default async function TripsPage({ searchParams }: { searchParams: Promise<SearchParams> }) {
  const filters = parseFilters(await searchParams);

  let data: TripsResponse;
  try {
    data = await getTrips({
      // Date inputs are whole days in Sri Lanka time.
      from: filters.from ? startOfDaySL(filters.from) : undefined,
      to: filters.to ? endOfDaySL(filters.to) : undefined,
      vehicleType: filters.vehicleType,
      platform: filters.platform,
      page: filters.page,
      pageSize: PAGE_SIZE,
    });
  } catch (error) {
    return <ErrorState message={describeError(error)} />;
  }

  const { trips, pagination, analytics } = data;
  const isFiltered = Boolean(filters.from || filters.to || filters.vehicleType || filters.platform);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Trips</h1>
        <p className="mt-1 text-sm text-ink-2">Every ride request the overlay rated. Times are Sri Lanka time.</p>
      </div>

      {/* Plain GET form: filters live in the URL, so views are shareable and work without JS. */}
      <form method="get" className="flex flex-wrap items-end gap-3 rounded-xl border border-border bg-surface p-4">
        <FilterField label="From" htmlFor="from">
          <input id="from" name="from" type="date" defaultValue={filters.from} className={CONTROL} />
        </FilterField>
        <FilterField label="To" htmlFor="to">
          <input id="to" name="to" type="date" defaultValue={filters.to} className={CONTROL} />
        </FilterField>
        <FilterField label="Vehicle" htmlFor="vehicleType">
          <select id="vehicleType" name="vehicleType" defaultValue={filters.vehicleType ?? ''} className={CONTROL}>
            <option value="">All vehicles</option>
            {VEHICLE_TYPES.map((type) => (
              <option key={type} value={type}>
                {VEHICLE_LABELS[type]}
              </option>
            ))}
          </select>
        </FilterField>
        <FilterField label="Platform" htmlFor="platform">
          <select id="platform" name="platform" defaultValue={filters.platform ?? ''} className={CONTROL}>
            <option value="">All platforms</option>
            {PLATFORMS.map((platform) => (
              <option key={platform} value={platform}>
                {PLATFORM_LABELS[platform]}
              </option>
            ))}
          </select>
        </FilterField>
        <button type="submit" className="rounded-md bg-accent px-4 py-2 text-sm font-medium text-white hover:opacity-90">
          Apply
        </button>
        {isFiltered && (
          <Link href="/trips" className="px-2 py-2 text-sm text-ink-2 underline-offset-2 hover:underline">
            Reset
          </Link>
        )}
      </form>

      {trips.length === 0 ? (
        <EmptyState message={isFiltered ? 'No trips match these filters.' : 'No trips logged yet.'} />
      ) : (
        <>
          <p className="text-sm text-ink-2">
            {formatInt(analytics.tripCount)} trips · avg net {formatRate(analytics.avgNetProfitPerKm)} LKR/km · avg gross{' '}
            {formatRate(analytics.avgGrossRatePerKm)} LKR/km
          </p>

          <div className="overflow-x-auto rounded-xl border border-border bg-surface">
            <table className="w-full min-w-[720px] text-left text-sm">
              <thead className="border-b border-border text-ink-2">
                <tr>
                  <th className="px-4 py-2.5 font-medium">Time</th>
                  <th className="px-4 py-2.5 font-medium">Platform</th>
                  <th className="px-4 py-2.5 font-medium">Vehicle</th>
                  <th className="px-4 py-2.5 text-right font-medium">Fare (LKR)</th>
                  <th className="px-4 py-2.5 text-right font-medium">Distance (km)</th>
                  <th className="px-4 py-2.5 text-right font-medium">Gross /km</th>
                  <th className="px-4 py-2.5 text-right font-medium">Net /km</th>
                  <th className="px-4 py-2.5 font-medium">Rating</th>
                </tr>
              </thead>
              <tbody className="tabular-nums">
                {trips.map((trip) => (
                  <tr key={trip.id} className="border-t border-grid">
                    <td className="whitespace-nowrap px-4 py-2.5">{formatDateTime(trip.capturedAt)}</td>
                    <td className="px-4 py-2.5">{PLATFORM_LABELS[trip.platform]}</td>
                    <td className="px-4 py-2.5">{VEHICLE_LABELS[trip.vehicleType]}</td>
                    <td className="px-4 py-2.5 text-right">{formatInt(trip.fare)}</td>
                    <td className="px-4 py-2.5 text-right">{formatKm(trip.distanceKm)}</td>
                    <td className="px-4 py-2.5 text-right">{formatRate(trip.grossRatePerKm)}</td>
                    <td className="px-4 py-2.5 text-right font-medium">{formatRate(trip.netProfitPerKm)}</td>
                    <td className="px-4 py-2.5">
                      <LevelBadge level={trip.profitabilityLevel} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <nav aria-label="Pagination" className="flex items-center justify-between text-sm">
            <span className="text-ink-2">
              Page {pagination.page} of {pagination.totalPages}
            </span>
            <span className="flex gap-2">
              <PageLink href={pageHref(filters, pagination.page - 1)} disabled={pagination.page <= 1}>
                Previous
              </PageLink>
              <PageLink href={pageHref(filters, pagination.page + 1)} disabled={pagination.page >= pagination.totalPages}>
                Next
              </PageLink>
            </span>
          </nav>
        </>
      )}
    </div>
  );
}

const CONTROL = 'mt-1 block rounded-md border border-axis bg-surface px-3 py-2 text-sm focus:border-accent focus:outline-none';

function FilterField({ label, htmlFor, children }: { label: string; htmlFor: string; children: React.ReactNode }) {
  return (
    <div>
      <label htmlFor={htmlFor} className="text-xs text-ink-2">
        {label}
      </label>
      {children}
    </div>
  );
}

function PageLink({ href, disabled, children }: { href: string; disabled: boolean; children: React.ReactNode }) {
  const base = 'rounded-md border border-axis px-3 py-1.5';
  return disabled ? (
    <span aria-disabled className={`${base} text-muted`}>
      {children}
    </span>
  ) : (
    <Link href={href} className={`${base} hover:bg-grid`}>
      {children}
    </Link>
  );
}
