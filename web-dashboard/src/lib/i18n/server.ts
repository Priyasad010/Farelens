import 'server-only';
import { cookies } from 'next/headers';
import { DEFAULT_LANG, INTL_LOCALES, isLang, makeT, type Lang, type TFn } from './messages';

export const LANG_COOKIE = 'lang';

/** The dashboard language: the "lang" cookie, else Sinhala. */
export async function getLang(): Promise<Lang> {
  const value = (await cookies()).get(LANG_COOKIE)?.value;
  return isLang(value) ? value : DEFAULT_LANG;
}

/** For Server Components and Server Actions: `const { t, lang, locale } = await getI18n()`. */
export async function getI18n(): Promise<{ lang: Lang; locale: string; t: TFn }> {
  const lang = await getLang();
  return { lang, locale: INTL_LOCALES[lang], t: makeT(lang) };
}
