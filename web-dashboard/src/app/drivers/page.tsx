import Link from 'next/link';
import { describeError, searchDrivers } from '@/lib/api';
import { formatDate } from '@/lib/format';
import { getI18n } from '@/lib/i18n/server';
import { Card, EmptyState, ErrorState } from '@/components/ui';
import { StatusBadge } from '../billing/StatusBadge';
import { CreateDriverForm } from './CreateDriverForm';
import { DriverControls } from './DriverControls';

export const dynamic = 'force-dynamic';

export default async function DriversPage({ searchParams }: { searchParams: Promise<{ q?: string }> }) {
  const { t, locale } = await getI18n();
  const q = ((await searchParams).q ?? '').trim().slice(0, 100);

  let drivers;
  try {
    drivers = (await searchDrivers(q || undefined)).filter((d) => d.role === 'DRIVER');
  } catch (error) {
    return <ErrorState title={t('common.loadError')} message={describeError(error)} />;
  }

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-semibold">{t('drivers.title')}</h1>
        <p className="mt-1 max-w-2xl text-sm text-ink-2">{t('drivers.subtitle')}</p>
      </div>

      <Card title={t('drivers.create.title')}>
        <CreateDriverForm />
      </Card>

      <Card title={t('drivers.list.title')}>
        <form method="get" className="flex flex-wrap gap-2">
          <label htmlFor="q" className="sr-only">
            {t('billing.find.title')}
          </label>
          <input
            id="q"
            name="q"
            defaultValue={q}
            placeholder={t('billing.find.placeholder')}
            className="w-72 rounded-md border border-axis bg-surface px-3 py-2 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30"
          />
          <button type="submit" className="rounded-md bg-ink px-4 py-2 text-sm font-medium text-surface hover:opacity-90">
            {t('common.search')}
          </button>
          {q && (
            <Link href="/drivers" className="rounded-md px-3 py-2 text-sm text-ink-2 hover:bg-grid">
              {t('common.clear')}
            </Link>
          )}
        </form>

        <div className="mt-4 space-y-3">
          {drivers.length === 0 ? (
            <EmptyState message={q ? t('billing.find.noMatch') : t('drivers.empty')} />
          ) : (
            drivers.map((driver) => (
              <div key={driver.id} className="rounded-xl border border-border p-4">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <p className="font-semibold">
                      {driver.name}
                      {!driver.isActive && (
                        <span className="ml-2 text-xs font-normal text-critical">{t('billing.driver.inactive')}</span>
                      )}
                    </p>
                    <p className="text-xs text-ink-2">
                      <span className="font-mono">{driver.reference}</span> ·{' '}
                      {t('billing.driver.added', { date: formatDate(driver.createdAt, locale) })}
                    </p>
                  </div>
                  <StatusBadge status={driver.status} t={t} locale={locale} />
                </div>
                <div className="mt-3">
                  <DriverControls driverId={driver.id} driverName={driver.name} isActive={driver.isActive} />
                </div>
              </div>
            ))
          )}
        </div>
      </Card>
    </div>
  );
}
