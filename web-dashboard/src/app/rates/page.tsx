import { describeError, getRates } from '@/lib/api';
import type { VehicleRate } from '@/lib/types';
import { ErrorState } from '@/components/ui';
import { RateForm } from './RateForm';

export const dynamic = 'force-dynamic';

export default async function RatesPage() {
  let rates: VehicleRate[];
  try {
    rates = await getRates();
  } catch (error) {
    return <ErrorState message={describeError(error)} />;
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold">Default rates</h1>
        <p className="mt-1 max-w-2xl text-sm text-ink-2">
          Starting values for each vehicle type. Drivers can still adjust their own vehicle in the app. Net profit per km at
          or above the green threshold shows Green; Amber starts at two-thirds of it.
        </p>
      </div>
      <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
        {rates.map((rate) => (
          // Key on updatedAt so the form resets to saved values after a save.
          <RateForm key={`${rate.vehicleType}-${rate.updatedAt}`} rate={rate} />
        ))}
      </div>
    </div>
  );
}
