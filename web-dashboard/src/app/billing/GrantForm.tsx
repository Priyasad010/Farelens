'use client';

import { useActionState, useState } from 'react';
import { formatDate, formatInt } from '@/lib/format';
import { useI18n } from '@/lib/i18n/client';
import type { AdminDriver, BillingPlan, PlanOption } from '@/lib/types';
import { grantProAction, type GrantState } from './actions';

const INITIAL: GrantState = { status: 'idle' };

const INPUT =
  'mt-1 w-full rounded-md border border-axis bg-surface px-3 py-2 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30';

/**
 * "Give Pro" for one driver. Collapsed by default. Each time it is opened (or
 * "another payment" is pressed) the body remounts with a fresh requestId, so a
 * double click or a re-submit of the same form can never grant twice.
 */
export function GrantForm({ driver, plans }: { driver: AdminDriver; plans: PlanOption[] }) {
  const { t } = useI18n();
  const [session, setSession] = useState<number | null>(null);

  if (session === null) {
    return (
      <button
        type="button"
        onClick={() => setSession(1)}
        className="rounded-md bg-accent px-4 py-2 text-sm font-medium text-white hover:opacity-90"
      >
        {t('grant.open')}
      </button>
    );
  }
  return (
    <GrantFormBody
      key={session}
      driver={driver}
      plans={plans}
      onClose={() => setSession(null)}
      onAnother={() => setSession(session + 1)}
    />
  );
}

function GrantFormBody({
  driver,
  plans,
  onClose,
  onAnother,
}: {
  driver: AdminDriver;
  plans: PlanOption[];
  onClose: () => void;
  onAnother: () => void;
}) {
  const { t, locale } = useI18n();
  const [state, formAction, pending] = useActionState(grantProAction.bind(null, driver.id), INITIAL);
  // Generated once per mount; stays the same across retries of this form.
  const [requestId] = useState(() => crypto.randomUUID());
  const [plan, setPlan] = useState<BillingPlan>(plans[0]?.plan ?? 'MONTHLY');
  const [confirmed, setConfirmed] = useState(false);

  const planName = (p: BillingPlan) => t(p === 'MONTHLY' ? 'plan.monthly' : 'plan.yearly');
  const selected = plans.find((p) => p.plan === plan);
  const preview = selected ? previewExpiry(driver.proExpiresAt, selected.days) : null;

  if (state.status === 'success' && state.expiresTo) {
    return (
      <SuccessPanel driverName={driver.name} expiresTo={state.expiresTo} onAnother={onAnother} onClose={onClose} />
    );
  }

  return (
    <form action={formAction} className="rounded-lg border border-border bg-page p-4">
      <input type="hidden" name="requestId" value={requestId} />

      <fieldset>
        <legend className="text-sm font-medium">{t('grant.planLegend')}</legend>
        <div className="mt-2 flex flex-wrap gap-3">
          {plans.map((p) => (
            <label
              key={p.plan}
              className={`flex cursor-pointer items-center gap-2 rounded-md border px-3 py-2 text-sm ${
                plan === p.plan ? 'border-accent bg-surface' : 'border-axis'
              }`}
            >
              <input type="radio" name="plan" value={p.plan} checked={plan === p.plan} onChange={() => setPlan(p.plan)} />
              {t('grant.planOption', { plan: planName(p.plan), price: formatInt(p.priceLkr), days: p.days })}
            </label>
          ))}
        </div>
      </fieldset>

      <div className="mt-4 grid gap-3 sm:grid-cols-2">
        <div>
          <label htmlFor={`amt-${driver.id}`} className="text-xs text-ink-2">
            {t('grant.amountLabel')}
          </label>
          <input
            id={`amt-${driver.id}`}
            name="amountLkr"
            inputMode="numeric"
            placeholder={selected ? String(selected.priceLkr) : ''}
            className={INPUT}
          />
        </div>
        <div>
          <label htmlFor={`note-${driver.id}`} className="text-xs text-ink-2">
            {t('grant.noteLabel')}
          </label>
          <input
            id={`note-${driver.id}`}
            name="note"
            maxLength={300}
            placeholder={t('grant.notePlaceholder')}
            className={INPUT}
          />
        </div>
      </div>

      {preview && (
        <p className="mt-4 text-sm">
          {t('grant.preview', { date: formatDate(preview.toISOString(), locale) })}
        </p>
      )}

      <label className="mt-4 flex items-start gap-2 text-sm">
        <input
          type="checkbox"
          name="confirmed"
          checked={confirmed}
          onChange={(e) => setConfirmed(e.target.checked)}
          className="mt-0.5"
        />
        <span>{t('grant.confirmCheck')}</span>
      </label>

      <div className="mt-4 flex flex-wrap items-center gap-3">
        <button
          type="submit"
          disabled={pending || !confirmed}
          className="rounded-md bg-accent px-4 py-2 text-sm font-medium text-white hover:opacity-90 disabled:opacity-50"
        >
          {pending ? t('grant.saving') : t('grant.submit')}
        </button>
        <button type="button" onClick={onClose} className="rounded-md px-3 py-2 text-sm text-ink-2 hover:bg-grid">
          {t('common.cancel')}
        </button>
        <p role="status" aria-live="polite" className="text-sm">
          {state.status === 'error' && (
            <span>
              <span aria-hidden className="mr-1 text-critical">
                ✕
              </span>
              {state.message}
            </span>
          )}
        </p>
      </div>
    </form>
  );
}

function SuccessPanel({
  driverName,
  expiresTo,
  onAnother,
  onClose,
}: {
  driverName: string;
  expiresTo: string;
  onAnother: () => void;
  onClose: () => void;
}) {
  const { t, locale } = useI18n();
  const until = formatDate(expiresTo, locale);
  const message = t('grant.waMessage', { name: driverName, date: until });
  // No phone number is stored for drivers, so wa.me opens WhatsApp's contact picker with the text filled in.
  const whatsappUrl = `https://wa.me/?text=${encodeURIComponent(message)}`;

  return (
    <div role="status" className="rounded-lg border border-border bg-page p-4">
      <p className="font-medium">
        <span aria-hidden className="mr-2 text-good">
          ✓
        </span>
        {t('grant.success', { date: until })}
      </p>
      <div className="mt-3 flex flex-wrap gap-3">
        <a
          href={whatsappUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="rounded-md bg-ink px-4 py-2 text-sm font-medium text-surface hover:opacity-90"
        >
          {t('grant.whatsapp')}
        </a>
        <button type="button" onClick={onAnother} className="rounded-md px-3 py-2 text-sm text-ink-2 hover:bg-grid">
          {t('grant.another')}
        </button>
        <button type="button" onClick={onClose} className="rounded-md px-3 py-2 text-sm text-ink-2 hover:bg-grid">
          {t('common.close')}
        </button>
      </div>
    </div>
  );
}

/** Mirrors the backend: extends from the current paid expiry if it is still in the future, else from now. */
function previewExpiry(proExpiresAt: string | null, days: number): Date {
  const now = Date.now();
  const current = proExpiresAt ? new Date(proExpiresAt).getTime() : 0;
  return new Date(Math.max(now, current) + days * 24 * 60 * 60 * 1000);
}
