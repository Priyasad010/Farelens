import Link from 'next/link';
import { describeError, getBillingSummary, getPayments, getPlanOptions, searchDrivers } from '@/lib/api';
import { currentMonthSL, formatDate, formatDateTimeIn, formatInt, monthRangeSL } from '@/lib/format';
import { getI18n } from '@/lib/i18n/server';
import { Card, EmptyState, ErrorState, StatTile } from '@/components/ui';
import { GrantForm } from './GrantForm';
import { StatusBadge } from './StatusBadge';
import { VoidButton } from './VoidButton';

export const dynamic = 'force-dynamic';

const INPUT =
  'rounded-md border border-axis bg-surface px-3 py-2 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30';

interface SearchParams {
  q?: string;
  month?: string;
  page?: string;
}

export default async function BillingPage({ searchParams }: { searchParams: Promise<SearchParams> }) {
  const { t, locale } = await getI18n();
  const params = await searchParams;
  const q = (params.q ?? '').trim().slice(0, 100);
  const month = monthRangeSL(params.month ?? '') ? params.month! : currentMonthSL();
  const range = monthRangeSL(month)!;
  const page = Math.max(1, Number.parseInt(params.page ?? '1', 10) || 1);

  let data;
  try {
    const [summary, plans, drivers, payments] = await Promise.all([
      getBillingSummary(),
      getPlanOptions(),
      searchDrivers(q || undefined),
      getPayments({ from: range.from, to: range.to, page }),
    ]);
    data = { summary, plans, drivers: drivers.filter((d) => d.role === 'DRIVER'), payments };
  } catch (error) {
    return <ErrorState title={t('common.loadError')} message={describeError(error)} />;
  }
  const { summary, plans, drivers, payments } = data;

  const pageHref = (target: number) => {
    const next = new URLSearchParams({ month, page: String(target) });
    if (q) next.set('q', q);
    return `/billing?${next.toString()}`;
  };
  const planName = (plan: 'MONTHLY' | 'YEARLY') => t(plan === 'MONTHLY' ? 'plan.monthly' : 'plan.yearly');

  return (
    <div className="space-y-8">
      <div>
        <h1 className="text-2xl font-semibold">{t('billing.title')}</h1>
        <p className="mt-1 max-w-2xl text-sm text-ink-2">{t('billing.subtitle')}</p>
      </div>

      <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
        <StatTile label={t('billing.tile.paid')} value={formatInt(summary.paidDrivers)} unit={t('common.people')} />
        <StatTile label={t('billing.tile.trial')} value={formatInt(summary.trialDrivers)} unit={t('common.people')} />
        <StatTile label={t('billing.tile.expired')} value={formatInt(summary.expiredDrivers)} unit={t('common.people')} />
        <StatTile
          label={t('billing.tile.income')}
          value={`Rs. ${formatInt(summary.monthIncomeLkr)}`}
          hint={t('billing.tile.incomeHint')}
        />
      </div>

      <Card title={t('billing.find.title')} subtitle={t('billing.find.subtitle')}>
        <form method="get" className="flex flex-wrap gap-2">
          <input type="hidden" name="month" value={month} />
          <label htmlFor="q" className="sr-only">
            {t('billing.find.title')}
          </label>
          <input id="q" name="q" defaultValue={q} placeholder={t('billing.find.placeholder')} className={`${INPUT} w-72`} />
          <button type="submit" className="rounded-md bg-ink px-4 py-2 text-sm font-medium text-surface hover:opacity-90">
            {t('common.search')}
          </button>
          {q && (
            <Link href={`/billing?month=${month}`} className="rounded-md px-3 py-2 text-sm text-ink-2 hover:bg-grid">
              {t('common.clear')}
            </Link>
          )}
        </form>

        <div className="mt-4 space-y-3">
          {drivers.length === 0 ? (
            <EmptyState message={q ? t('billing.find.noMatch') : t('billing.find.none')} />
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
                {driver.isActive && (
                  <div className="mt-3">
                    <GrantForm driver={driver} plans={plans} />
                  </div>
                )}
              </div>
            ))
          )}
        </div>
      </Card>

      <Card title={t('billing.ledger.title')}>
        <form method="get" className="flex flex-wrap items-end gap-2">
          {q && <input type="hidden" name="q" value={q} />}
          <div>
            <label htmlFor="month" className="block text-xs text-ink-2">
              {t('billing.ledger.month')}
            </label>
            <input id="month" type="month" name="month" defaultValue={month} className={`mt-1 ${INPUT}`} />
          </div>
          <button type="submit" className="rounded-md bg-ink px-4 py-2 text-sm font-medium text-surface hover:opacity-90">
            {t('billing.ledger.show')}
          </button>
          <p className="ml-auto text-sm">
            {t('billing.ledger.total')} <strong className="text-base">Rs. {formatInt(payments.totalAmountLkr)}</strong>
          </p>
        </form>

        {payments.payments.length === 0 ? (
          <div className="mt-4">
            <EmptyState message={t('billing.ledger.empty')} />
          </div>
        ) : (
          <div className="mt-4 overflow-x-auto">
            <table className="w-full min-w-[720px] text-left text-sm">
              <thead className="text-xs text-ink-2">
                <tr className="border-b border-border">
                  <th className="py-2 pr-3 font-medium">{t('billing.col.date')}</th>
                  <th className="py-2 pr-3 font-medium">{t('billing.col.driver')}</th>
                  <th className="py-2 pr-3 font-medium">{t('billing.col.plan')}</th>
                  <th className="py-2 pr-3 text-right font-medium">{t('billing.col.amount')}</th>
                  <th className="py-2 pr-3 font-medium">{t('billing.col.expires')}</th>
                  <th className="py-2 font-medium" />
                </tr>
              </thead>
              <tbody>
                {payments.payments.map((p) => {
                  const voided = p.voidedAt !== null;
                  const dim = voided ? 'text-ink-2 line-through' : '';
                  return (
                    <tr key={p.id} className="border-b border-border align-top last:border-0">
                      <td className={`py-2 pr-3 whitespace-nowrap ${dim}`}>{formatDateTimeIn(p.createdAt, locale)}</td>
                      <td className={`py-2 pr-3 ${dim}`}>
                        {p.driverName}
                        <span className="ml-2 font-mono text-xs text-ink-2">{p.reference}</span>
                        {p.note && <p className="text-xs text-ink-2">{p.note}</p>}
                      </td>
                      <td className={`py-2 pr-3 ${dim}`}>{planName(p.plan)}</td>
                      <td className={`py-2 pr-3 text-right tabular-nums ${dim}`}>{formatInt(p.amountLkr)}</td>
                      <td className={`py-2 pr-3 whitespace-nowrap ${dim}`}>{formatDate(p.expiresTo, locale)}</td>
                      <td className="py-2">
                        {voided ? (
                          <span className="text-xs text-critical">
                            <span aria-hidden className="mr-1">
                              ✕
                            </span>
                            {t('void.voided', { reason: p.voidReason ?? '' })}
                          </span>
                        ) : (
                          <VoidButton paymentId={p.id} />
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}

        {payments.pagination.totalPages > 1 && (
          <div className="mt-4 flex items-center justify-between text-sm">
            {page > 1 ? (
              <Link href={pageHref(page - 1)} className="rounded-md px-3 py-1.5 hover:bg-grid">
                {t('billing.pager.prev')}
              </Link>
            ) : (
              <span />
            )}
            <span className="text-ink-2">
              {page} / {payments.pagination.totalPages}
            </span>
            {page < payments.pagination.totalPages ? (
              <Link href={pageHref(page + 1)} className="rounded-md px-3 py-1.5 hover:bg-grid">
                {t('billing.pager.next')}
              </Link>
            ) : (
              <span />
            )}
          </div>
        )}
      </Card>
    </div>
  );
}
