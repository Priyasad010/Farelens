'use server';

import { revalidatePath } from 'next/cache';
import { cookies } from 'next/headers';
import { isLang } from './messages';
import { LANG_COOKIE } from './server';

/** Saves the chosen language in a cookie and re-renders every page in it. */
export async function setLangAction(lang: string): Promise<void> {
  if (!isLang(lang)) return;
  (await cookies()).set(LANG_COOKIE, lang, {
    path: '/',
    maxAge: 60 * 60 * 24 * 365,
    sameSite: 'lax',
  });
  revalidatePath('/', 'layout');
}
