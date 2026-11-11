'use server';

import { revalidatePath } from 'next/cache';
import { describeError, updateRate } from '@/lib/api';
import { getI18n } from '@/lib/i18n/server';
import { VEHICLE_TYPES, type VehicleType } from '@/lib/types';

export interface RateFormState {
  status: 'idle' | 'success' | 'error';
  message?: string;
}

/** Accepts "12.5" and "12,5". */
function parseNumber(value: FormDataEntryValue | null): number | null {
  if (typeof value !== 'string' || value.trim() === '') return null;
  const n = Number(value.trim().replace(',', '.'));
  return Number.isFinite(n) ? n : null;
}

/**
 * Saves one vehicle type's default rates. Server Actions are reachable by
 * POST from anyone who can load the dashboard, so inputs are re-validated
 * here (and again by the backend). Percent inputs become fractions.
 */
export async function updateRateAction(
  vehicleType: VehicleType,
  _previous: RateFormState,
  formData: FormData,
): Promise<RateFormState> {
  const { t } = await getI18n();
  if (!VEHICLE_TYPES.includes(vehicleType)) {
    return { status: 'error', message: t('rates.err.vehicle') };
  }

  const displayName = String(formData.get('displayName') ?? '').trim();
  const pickmePercent = parseNumber(formData.get('pickmePercent'));
  const uberPercent = parseNumber(formData.get('uberPercent'));
  const runningCost = parseNumber(formData.get('runningCostPerKm'));
  const minRate = parseNumber(formData.get('minProfitableRatePerKm'));

  const errors: string[] = [];
  if (!displayName || displayName.length > 50) errors.push(t('rates.err.name'));
  if (pickmePercent === null || pickmePercent < 0 || pickmePercent > 100) errors.push(t('rates.err.pickme'));
  if (uberPercent === null || uberPercent < 0 || uberPercent > 100) errors.push(t('rates.err.uber'));
  if (runningCost === null || runningCost < 0 || runningCost > 10_000) errors.push(t('rates.err.cost'));
  if (minRate === null || minRate < 0 || minRate > 10_000) errors.push(t('rates.err.min'));
  if (errors.length > 0) return { status: 'error', message: `${errors.join('. ')}.` };

  try {
    await updateRate(vehicleType, {
      displayName,
      pickmeCommissionRate: pickmePercent! / 100,
      uberCommissionRate: uberPercent! / 100,
      runningCostPerKm: runningCost!,
      minProfitableRatePerKm: minRate!,
    });
  } catch (error) {
    return { status: 'error', message: describeError(error) };
  }

  revalidatePath('/rates');
  return { status: 'success', message: t('rates.saved') };
}
