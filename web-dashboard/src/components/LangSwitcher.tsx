'use client';

import { setLangAction } from '@/lib/i18n/actions';
import { useI18n } from '@/lib/i18n/client';
import { LANGS, LANG_LABELS } from '@/lib/i18n/messages';

/** English / සිංහල / தமிழ் switch. Saves the choice in a cookie and re-renders the page. */
export function LangSwitcher() {
  const { lang, t } = useI18n();
  return (
    <div role="group" aria-label={t('nav.language')} className="flex gap-1">
      {LANGS.map((code) => (
        <form key={code} action={setLangAction.bind(null, code)}>
          <button
            type="submit"
            aria-pressed={lang === code}
            className={`rounded-md border px-2.5 py-1 text-sm ${
              lang === code ? 'border-ink bg-ink font-medium text-surface' : 'border-axis text-ink-2 hover:bg-grid'
            }`}
          >
            {LANG_LABELS[code]}
          </button>
        </form>
      ))}
    </div>
  );
}
