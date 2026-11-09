/**
 * Seeds default vehicle rates and a first admin API key.
 * Run with `npm run db:seed` (also runs after `prisma migrate dev` on a new DB).
 * Safe to re-run: existing rates and admins are left untouched.
 */
import { PrismaClient, Role, VehicleType } from '@prisma/client';
import { generateApiKey, hashApiKey } from '../src/lib/apiKey';

const prisma = new PrismaClient();

/**
 * Mirrors the Android defaults in data/model/VehicleType.kt and
 * data/model/VehicleProfile.kt. Running costs are estimates (LKR/km,
 * fuel at ~LKR 300/L plus maintenance).
 */
const DEFAULT_RATES: { vehicleType: VehicleType; displayName: string; runningCostPerKm: number }[] = [
  { vehicleType: VehicleType.BIKE, displayName: 'Bike', runningCostPerKm: 10 },
  { vehicleType: VehicleType.TUK_TUK, displayName: 'Tuk', runningCostPerKm: 16 },
  { vehicleType: VehicleType.ZIP, displayName: 'Zip', runningCostPerKm: 22 },
  { vehicleType: VehicleType.CAR, displayName: 'Car', runningCostPerKm: 26 },
  { vehicleType: VehicleType.SEDAN, displayName: 'Sedan', runningCostPerKm: 33 },
  { vehicleType: VehicleType.VAN_XL, displayName: 'Van / XL', runningCostPerKm: 43 },
  { vehicleType: VehicleType.COURIER, displayName: 'Courier', runningCostPerKm: 10 },
];

async function seedRates() {
  for (const rate of DEFAULT_RATES) {
    await prisma.vehicleRate.upsert({
      where: { vehicleType: rate.vehicleType },
      // Never overwrite rates an admin has already edited.
      update: {},
      create: {
        ...rate,
        pickmeCommissionRate: 0.15,
        uberCommissionRate: 0.2,
        minProfitableRatePerKm: 60,
      },
    });
  }
  console.log(`Vehicle rates: ${DEFAULT_RATES.length} types ensured`);
}

async function seedAdmin() {
  const existing = await prisma.driver.findFirst({ where: { role: Role.ADMIN } });
  if (existing) {
    console.log(`Admin already exists (${existing.name}); no key generated`);
    return;
  }
  const apiKey = process.env.SEED_ADMIN_API_KEY?.trim() || generateApiKey();
  await prisma.driver.create({
    data: { name: 'Dashboard admin', role: Role.ADMIN, apiKeyHash: hashApiKey(apiKey) },
  });
  if (process.env.SEED_ADMIN_API_KEY) {
    console.log('Admin created with SEED_ADMIN_API_KEY');
  } else {
    console.log('\nAdmin API key (shown once, put it in web-dashboard/.env.local as DASHBOARD_API_KEY):');
    console.log(`  ${apiKey}\n`);
  }
}

/**
 * Offline fallback so GET /api/fuel-prices works before the first Ceypetco
 * sync: the Ceypetco revision of 1 Nov 2026. The scheduler replaces it with
 * live prices on startup.
 */
async function seedFuelPrices() {
  const existing = await prisma.fuelPriceRevision.count();
  if (existing > 0) return;
  await prisma.fuelPriceRevision.create({
    data: {
      // Same convention as Ceypetco's feed: the calendar date at 00:00 UTC.
      effectiveFrom: new Date('2026-11-01T00:00:00.000Z'),
      petrol92: 424,
      petrol95: 490,
      autoDiesel: 397,
      superDiesel: 543,
      source: 'seed',
    },
  });
  console.log('Fuel prices: seeded Ceypetco 1 Nov 2026 revision');
}

seedRates()
  .then(seedAdmin)
  .then(seedFuelPrices)
  .catch((err: unknown) => {
    console.error(err);
    process.exitCode = 1;
  })
  .finally(() => prisma.$disconnect());
