/**
 * Creates a driver (or admin) and prints its API key once.
 *
 *   npm run apikey:create -- --name "Kamal (Tuk)"
 *   npm run apikey:create -- --name "Ops" --role ADMIN
 */
import { parseArgs } from 'node:util';
import { PrismaClient, Role } from '@prisma/client';
import { generateApiKey, hashApiKey } from '../src/lib/apiKey';

const { values } = parseArgs({
  options: {
    name: { type: 'string' },
    role: { type: 'string', default: Role.DRIVER },
  },
});

async function main() {
  const name = values.name?.trim();
  if (!name) throw new Error('--name is required');
  const role = values.role as Role;
  if (!Object.values(Role).includes(role)) {
    throw new Error(`--role must be one of ${Object.values(Role).join(', ')}`);
  }

  const prisma = new PrismaClient();
  try {
    const apiKey = generateApiKey();
    const driver = await prisma.driver.create({
      data: { name, role, apiKeyHash: hashApiKey(apiKey) },
    });
    console.log(`Created ${role} "${driver.name}" (${driver.id})`);
    console.log(`API key (shown once): ${apiKey}`);
  } finally {
    await prisma.$disconnect();
  }
}

main().catch((err: unknown) => {
  console.error(err instanceof Error ? err.message : err);
  process.exitCode = 1;
});
