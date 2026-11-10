'use server';

import { revalidatePath } from 'next/cache';
import { createDriver, describeError, rotateDriverKey, setDriverActive } from '@/lib/api';
import { getI18n } from '@/lib/i18n/server';

export interface KeyState {
  status: 'idle' | 'success' | 'error';
  message?: string;
  /** Present only in the response that created or rotated the key. Never stored. */
  apiKey?: string;
  driverName?: string;
}

export interface SimpleState {
  status: 'idle' | 'success' | 'error';
  message?: string;
}

/** Creates a driver and returns the one-time API key. Revalidates the lists. */
export async function createDriverAction(_previous: KeyState, formData: FormData): Promise<KeyState> {
  const { t } = await getI18n();
  const name = String(formData.get('name') ?? '').trim();
  if (name.length < 1 || name.length > 80) return { status: 'error', message: t('drivers.err.name') };

  try {
    const { driver, apiKey } = await createDriver(name);
    revalidatePath('/drivers');
    revalidatePath('/billing');
    return { status: 'success', apiKey, driverName: driver.name };
  } catch (error) {
    return { status: 'error', message: describeError(error) };
  }
}

export async function setActiveAction(
  driverId: string,
  isActive: boolean,
  _previous: SimpleState,
  _formData: FormData,
): Promise<SimpleState> {
  try {
    await setDriverActive(driverId, isActive);
  } catch (error) {
    return { status: 'error', message: describeError(error) };
  }
  revalidatePath('/drivers');
  revalidatePath('/billing');
  return { status: 'success' };
}

/** Issues a new API key and revokes the old one at once. */
export async function rotateKeyAction(
  driverId: string,
  driverName: string,
  _previous: KeyState,
  _formData: FormData,
): Promise<KeyState> {
  try {
    const { apiKey } = await rotateDriverKey(driverId);
    return { status: 'success', apiKey, driverName };
  } catch (error) {
    return { status: 'error', message: describeError(error) };
  }
}
