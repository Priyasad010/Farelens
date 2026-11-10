'use client';

import { useState } from 'react';
import { useI18n } from '@/lib/i18n/client';

/**
 * Shows a freshly issued API key exactly once. It lives only in this
 * component's props/state: closing or leaving the page loses it for good.
 */
export function KeyPanel({ driverName, apiKey, onDismiss }: { driverName: string; apiKey: string; onDismiss: () => void }) {
  const { t } = useI18n();
  const [copied, setCopied] = useState(false);

  const copy = async () => {
    try {
      await navigator.clipboard.writeText(apiKey);
      setCopied(true);
    } catch {
      // Clipboard can be blocked (non-HTTPS origin, permissions): the key is selectable text below.
      setCopied(false);
    }
  };

  const whatsappUrl = `https://wa.me/?text=${encodeURIComponent(t('drivers.key.waMessage', { name: driverName, key: apiKey }))}`;

  return (
    <div role="status" className="rounded-lg border border-warning bg-page p-4">
      <p className="font-semibold">{t('drivers.key.title', { name: driverName })}</p>
      <p className="mt-1 text-sm text-ink-2">{t('drivers.key.warn')}</p>
      <p className="mt-3 select-all break-all rounded-md border border-axis bg-surface px-3 py-2 font-mono text-sm">{apiKey}</p>
      <div className="mt-3 flex flex-wrap gap-3">
        <button type="button" onClick={copy} className="rounded-md bg-accent px-4 py-2 text-sm font-medium text-white hover:opacity-90">
          {copied ? `✓ ${t('drivers.key.copied')}` : t('drivers.key.copy')}
        </button>
        <a
          href={whatsappUrl}
          target="_blank"
          rel="noopener noreferrer"
          className="rounded-md bg-ink px-4 py-2 text-sm font-medium text-surface hover:opacity-90"
        >
          {t('drivers.key.whatsapp')}
        </a>
        <button type="button" onClick={onDismiss} className="rounded-md px-3 py-2 text-sm text-ink-2 hover:bg-grid">
          {t('drivers.key.dismiss')}
        </button>
      </div>
    </div>
  );
}
