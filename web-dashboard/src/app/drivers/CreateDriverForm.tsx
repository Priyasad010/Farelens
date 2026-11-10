'use client';

import { useActionState, useEffect, useRef, useState } from 'react';
import { useI18n } from '@/lib/i18n/client';
import { createDriverAction, type KeyState } from './actions';
import { KeyPanel } from './KeyPanel';

const INITIAL: KeyState = { status: 'idle' };

export function CreateDriverForm() {
  const { t } = useI18n();
  const [state, formAction, pending] = useActionState(createDriverAction, INITIAL);
  const formRef = useRef<HTMLFormElement>(null);
  const [dismissedKey, setDismissedKey] = useState<string | null>(null);

  // Clear the name box once the account exists.
  useEffect(() => {
    if (state.status === 'success') formRef.current?.reset();
  }, [state]);

  const showKey = state.status === 'success' && state.apiKey && state.apiKey !== dismissedKey;

  return (
    <div className="space-y-4">
      <form ref={formRef} action={formAction} className="flex flex-wrap items-end gap-2">
        <div>
          <label htmlFor="driver-name" className="block text-xs text-ink-2">
            {t('drivers.create.name')}
          </label>
          <input
            id="driver-name"
            name="name"
            required
            maxLength={80}
            placeholder={t('drivers.create.placeholder')}
            className="mt-1 w-72 rounded-md border border-axis bg-surface px-3 py-2 text-sm focus:border-accent focus:outline-none focus:ring-2 focus:ring-accent/30"
          />
        </div>
        <button
          type="submit"
          disabled={pending}
          className="rounded-md bg-accent px-4 py-2 text-sm font-medium text-white hover:opacity-90 disabled:opacity-60"
        >
          {pending ? t('drivers.create.creating') : t('drivers.create.submit')}
        </button>
        {state.status === 'error' && (
          <p role="alert" className="text-sm">
            <span aria-hidden className="mr-1 text-critical">
              ✕
            </span>
            {state.message}
          </p>
        )}
      </form>

      {showKey && (
        <KeyPanel
          driverName={state.driverName ?? ''}
          apiKey={state.apiKey!}
          onDismiss={() => setDismissedKey(state.apiKey!)}
        />
      )}
    </div>
  );
}
