'use client';

import { useActionState, useState } from 'react';
import { useI18n } from '@/lib/i18n/client';
import { voidPaymentAction, type VoidState } from './actions';

const INITIAL: VoidState = { status: 'idle' };

/** Reverses a mistaken activation. Needs a reason; the backend keeps the row for the audit trail. */
export function VoidButton({ paymentId }: { paymentId: string }) {
  const { t } = useI18n();
  const [open, setOpen] = useState(false);
  const [state, formAction, pending] = useActionState(voidPaymentAction.bind(null, paymentId), INITIAL);

  if (!open) {
    return (
      <button type="button" onClick={() => setOpen(true)} className="text-sm text-critical underline-offset-2 hover:underline">
        {t('void.open')}
      </button>
    );
  }

  return (
    <form action={formAction} className="flex flex-wrap items-center gap-2">
      <label htmlFor={`void-${paymentId}`} className="sr-only">
        {t('void.reasonLabel')}
      </label>
      <input
        id={`void-${paymentId}`}
        name="reason"
        required
        minLength={3}
        maxLength={300}
        placeholder={t('void.placeholder')}
        className="w-56 rounded-md border border-axis bg-surface px-2 py-1 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30"
      />
      <button
        type="submit"
        disabled={pending}
        className="rounded-md bg-critical px-3 py-1 text-sm font-medium text-white hover:opacity-90 disabled:opacity-60"
      >
        {pending ? '…' : t('void.confirm')}
      </button>
      <button type="button" onClick={() => setOpen(false)} className="text-sm text-ink-2 hover:underline">
        {t('void.no')}
      </button>
      {state.status === 'error' && (
        <span role="alert" className="basis-full text-sm">
          <span aria-hidden className="mr-1 text-critical">
            ✕
          </span>
          {state.message}
        </span>
      )}
    </form>
  );
}
