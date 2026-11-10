'use client';

import { useActionState, useState } from 'react';
import { useI18n } from '@/lib/i18n/client';
import { rotateKeyAction, setActiveAction, type KeyState, type SimpleState } from './actions';
import { KeyPanel } from './KeyPanel';

const SIMPLE_INITIAL: SimpleState = { status: 'idle' };
const KEY_INITIAL: KeyState = { status: 'idle' };

const BUTTON = 'rounded-md border border-axis px-3 py-1.5 text-sm hover:bg-grid disabled:opacity-60';

/** Deactivate/reactivate and "new API key" for one driver. Both ask for confirmation first. */
export function DriverControls({ driverId, driverName, isActive }: { driverId: string; driverName: string; isActive: boolean }) {
  const { t } = useI18n();
  const [activeState, activeAction, activePending] = useActionState(
    setActiveAction.bind(null, driverId, !isActive),
    SIMPLE_INITIAL,
  );
  const [keyState, keyAction, keyPending] = useActionState(rotateKeyAction.bind(null, driverId, driverName), KEY_INITIAL);
  const [dismissedKey, setDismissedKey] = useState<string | null>(null);

  const showKey = keyState.status === 'success' && keyState.apiKey && keyState.apiKey !== dismissedKey;
  const error = activeState.status === 'error' ? activeState.message : keyState.status === 'error' ? keyState.message : null;

  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-center gap-2">
        <form
          action={activeAction}
          onSubmit={(e) => {
            // Only deactivation needs a warning; reactivating is harmless.
            if (isActive && !window.confirm(t('drivers.deactivateConfirm'))) e.preventDefault();
          }}
        >
          <button type="submit" disabled={activePending} className={`${BUTTON} ${isActive ? 'text-critical' : ''}`}>
            {isActive ? t('drivers.deactivate') : t('drivers.activate')}
          </button>
        </form>
        {isActive && (
          <form
            action={keyAction}
            onSubmit={(e) => {
              if (!window.confirm(t('drivers.rotateConfirm'))) e.preventDefault();
            }}
          >
            <button type="submit" disabled={keyPending} className={BUTTON}>
              {t('drivers.rotate')}
            </button>
          </form>
        )}
        {error && (
          <p role="alert" className="text-sm">
            <span aria-hidden className="mr-1 text-critical">
              ✕
            </span>
            {error}
          </p>
        )}
      </div>

      {showKey && (
        <KeyPanel driverName={driverName} apiKey={keyState.apiKey!} onDismiss={() => setDismissedKey(keyState.apiKey!)} />
      )}
    </div>
  );
}
