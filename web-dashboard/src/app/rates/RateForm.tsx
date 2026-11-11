'use client';

import { useActionState } from 'react';
import { fractionToPercent } from '@/lib/format';
import { useI18n } from '@/lib/i18n/client';
import type { VehicleRate } from '@/lib/types';
import { updateRateAction, type RateFormState } from './actions';

const INITIAL_STATE: RateFormState = { status: 'idle' };

/** Edit form for one vehicle type. Works without JS (plain form POST); JS adds pending state. */
export function RateForm({ rate }: { rate: VehicleRate }) {
  const { t } = useI18n();
  const [state, formAction, pending] = useActionState(
    updateRateAction.bind(null, rate.vehicleType),
    INITIAL_STATE,
  );
  const id = (field: string) => `${rate.vehicleType}-${field}`;

  return (
    <form action={formAction} className="rounded-xl border border-border bg-surface p-5">
      <div className="flex items-baseline justify-between gap-2">
        <h2 className="font-semibold">{rate.displayName}</h2>
        <span className="text-xs text-ink-2">{rate.vehicleType}</span>
      </div>

      <div className="mt-4 grid grid-cols-2 gap-3">
        <Field id={id('name')} label={t('rates.displayName')} className="col-span-2">
          <input id={id('name')} name="displayName" defaultValue={rate.displayName} required maxLength={50} className={INPUT} />
        </Field>
        <Field id={id('pickme')} label={t('rates.pickme')}>
          <input id={id('pickme')} name="pickmePercent" inputMode="decimal" required defaultValue={fractionToPercent(rate.pickmeCommissionRate)} className={INPUT} />
        </Field>
        <Field id={id('uber')} label={t('rates.uber')}>
          <input id={id('uber')} name="uberPercent" inputMode="decimal" required defaultValue={fractionToPercent(rate.uberCommissionRate)} className={INPUT} />
        </Field>
        <Field id={id('cost')} label={t('rates.cost')}>
          <input id={id('cost')} name="runningCostPerKm" inputMode="decimal" required defaultValue={rate.runningCostPerKm} className={INPUT} />
        </Field>
        <Field id={id('min')} label={t('rates.min')}>
          <input id={id('min')} name="minProfitableRatePerKm" inputMode="decimal" required defaultValue={rate.minProfitableRatePerKm} className={INPUT} />
        </Field>
      </div>

      <div className="mt-4 flex items-center gap-3">
        <button
          type="submit"
          disabled={pending}
          className="rounded-md bg-accent px-4 py-2 text-sm font-medium text-white hover:opacity-90 disabled:opacity-60"
        >
          {pending ? t('rates.saving') : t('rates.save')}
        </button>
        <p role="status" aria-live="polite" className="text-sm">
          {state.status === 'success' && <span className="text-ink-2">✓ {state.message}</span>}
          {state.status === 'error' && (
            <span>
              <span aria-hidden className="mr-1 text-critical">✕</span>
              {state.message}
            </span>
          )}
        </p>
      </div>
    </form>
  );
}

const INPUT =
  'mt-1 w-full rounded-md border border-axis bg-surface px-3 py-2 text-sm tabular-nums focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30';

function Field({ id, label, className = '', children }: { id: string; label: string; className?: string; children: React.ReactNode }) {
  return (
    <div className={className}>
      <label htmlFor={id} className="text-xs text-ink-2">
        {label}
      </label>
      {children}
    </div>
  );
}
