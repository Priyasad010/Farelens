'use client';

import { createContext, useContext, useMemo } from 'react';
import { INTL_LOCALES, makeT, type Lang, type TFn } from './messages';

interface I18n {
  lang: Lang;
  locale: string;
  t: TFn;
}

const I18nContext = createContext<I18n | null>(null);

/** Rendered once in the root layout with the language read from the cookie. */
export function I18nProvider({ lang, children }: { lang: Lang; children: React.ReactNode }) {
  const value = useMemo<I18n>(() => ({ lang, locale: INTL_LOCALES[lang], t: makeT(lang) }), [lang]);
  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}

/** For Client Components: `const { t, locale } = useI18n()`. */
export function useI18n(): I18n {
  const value = useContext(I18nContext);
  if (!value) throw new Error('useI18n must be used inside <I18nProvider>');
  return value;
}
