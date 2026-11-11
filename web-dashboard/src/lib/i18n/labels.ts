import type { Platform, ProfitabilityLevel, VehicleType } from '@/lib/types';
import type { MessageKey, TFn } from './messages';

/** Translated names for enum values (the keys exist in every language, checked by the compiler). */
export const vehicleLabel = (t: TFn, type: VehicleType) => t(`vehicle.${type}` as MessageKey);
export const levelLabel = (t: TFn, level: ProfitabilityLevel) => t(`level.${level}` as MessageKey);
/** Brand names are not translated. */
export const platformLabel = (platform: Platform) => (platform === 'PICKME' ? 'PickMe' : 'Uber');
