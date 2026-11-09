import { config } from '../config';
import { refreshFromCeypetco } from './fuelPriceService';

let running = false;

/** One sync, logged. Never throws: a failed poll just waits for the next one. */
export async function syncFuelPricesOnce(): Promise<void> {
  if (running) return; // previous poll still in flight
  running = true;
  try {
    const result = await refreshFromCeypetco();
    if (result.status === 'updated') {
      const r = result.revision;
      console.log(
        `[fuel] New Ceypetco prices from ${r.effectiveFrom.toISOString().slice(0, 10)}: ` +
          `P92 ${r.petrol92} P95 ${r.petrol95} AD ${r.autoDiesel} SD ${r.superDiesel}`,
      );
    } else if (result.status === 'rejected') {
      console.warn(`[fuel] Ignored Ceypetco update: ${result.reason}. Set prices manually if this is real.`);
    }
  } catch (err) {
    console.warn(`[fuel] Sync failed: ${(err as Error).message}`);
  } finally {
    running = false;
  }
}

/**
 * Polls Ceypetco every FUEL_PRICE_SYNC_INTERVAL_MINUTES (default 30), plus
 * once shortly after startup. CPC revisions take effect at midnight, so
 * clients see a new price within about half an hour.
 */
export function startFuelPriceScheduler(): void {
  if (!config.FUEL_PRICE_SYNC_ENABLED) {
    console.log('[fuel] Ceypetco sync disabled (FUEL_PRICE_SYNC_ENABLED=false)');
    return;
  }
  const intervalMs = config.FUEL_PRICE_SYNC_INTERVAL_MINUTES * 60_000;
  setTimeout(() => void syncFuelPricesOnce(), 5_000).unref();
  setInterval(() => void syncFuelPricesOnce(), intervalMs).unref();
  console.log(`[fuel] Syncing Ceypetco prices every ${config.FUEL_PRICE_SYNC_INTERVAL_MINUTES} min`);
}
