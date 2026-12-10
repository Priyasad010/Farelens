import { Role } from '@prisma/client';
import jwt from 'jsonwebtoken';
import request from 'supertest';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { prisma } from '../src/db';
import {
  app,
  bearer,
  createAdmin,
  createDriver,
  createFreeDriver,
  daysFromNow,
  login,
  nextRequestId,
  resetDatabase,
  tripBody,
} from './helpers';

beforeEach(resetDatabase);
afterEach(() => vi.restoreAllMocks());

describe('health', () => {
  it('GET /api/health is ok while the database answers', async () => {
    const res = await request(app).get('/api/health');
    expect(res.status).toBe(200);
    expect(res.body).toMatchObject({ status: 'ok', database: 'ok' });
  });

  it('GET /api/health answers 503 when the database is down', async () => {
    vi.spyOn(console, 'error').mockImplementation(() => {});
    vi.spyOn(prisma, '$queryRaw').mockRejectedValueOnce(new Error('connection refused'));
    const res = await request(app).get('/api/health');
    expect(res.status).toBe(503);
    expect(res.body).toMatchObject({ status: 'degraded', database: 'unreachable' });
  });

  it('GET /api/health/live answers without touching the database', async () => {
    const spy = vi.spyOn(prisma, '$queryRaw');
    const res = await request(app).get('/api/health/live');
    expect(res.status).toBe(200);
    expect(res.body.status).toBe('ok');
    expect(spy).not.toHaveBeenCalled();
  });

  it('unknown routes get the standard error body', async () => {
    const res = await request(app).get('/api/nope');
    expect(res.status).toBe(404);
    expect(res.body.error.code).toBe('not_found');
  });
});

describe('authentication', () => {
  it('POST /api/trips without a token -> 401', async () => {
    const res = await request(app).post('/api/trips').send(tripBody());
    expect(res.status).toBe(401);
    expect(res.body.error.code).toBe('unauthorized');
  });

  it('POST /api/trips with a garbage token -> 401', async () => {
    const res = await request(app).post('/api/trips').set(bearer('not-a-jwt')).send(tripBody());
    expect(res.status).toBe(401);
  });

  it('a token signed with another secret is rejected', async () => {
    const driver = await createDriver();
    const forged = jwt.sign({ role: 'ADMIN' }, 'some-other-secret-some-other-secret-1234', {
      algorithm: 'HS256',
      subject: driver.id,
    });
    const res = await request(app).get('/api/billing').set(bearer(forged));
    expect(res.status).toBe(401);
  });

  it('POST /api/auth/token with a wrong key -> 401', async () => {
    await createDriver();
    const res = await request(app).post('/api/auth/token').send({ apiKey: 'rpa_wrong-key' });
    expect(res.status).toBe(401);
    expect(res.body.error.code).toBe('invalid_api_key');
  });

  it('POST /api/auth/token without a key -> 400', async () => {
    const res = await request(app).post('/api/auth/token').send({});
    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe('validation_error');
  });

  it('a valid key returns a token and the plan (new drivers start on the trial)', async () => {
    const { apiKey } = await createDriver();
    const res = await request(app).post('/api/auth/token').send({ apiKey });
    expect(res.status).toBe(200);
    expect(res.body.accessToken).toEqual(expect.any(String));
    expect(res.body.status).toMatchObject({ plan: 'PRO', source: 'TRIAL', daysLeft: 14 });
  });

  it('a deactivated driver cannot log in', async () => {
    const { apiKey } = await createDriver({ isActive: false });
    const res = await request(app).post('/api/auth/token').send({ apiKey });
    expect(res.status).toBe(401);
  });
});

describe('POST /api/trips', () => {
  it('a valid key logs the trip (201) and replaying the same clientTripId is a no-op (200)', async () => {
    const { apiKey } = await createDriver();
    const token = await login(apiKey);

    const first = await request(app).post('/api/trips').set(bearer(token)).send(tripBody());
    expect(first.status).toBe(201);
    expect(first.body.trip).toMatchObject({ clientTripId: 'trip-0001', fare: 480, distanceKm: 8.4, grossRatePerKm: 57.14 });

    const replay = await request(app).post('/api/trips').set(bearer(token)).send(tripBody());
    expect(replay.status).toBe(200);
    expect(replay.body.trip.id).toBe(first.body.trip.id);
    expect(await prisma.trip.count()).toBe(1);
  });

  it('a Free driver (trial over, never paid) is told to upgrade -> 402', async () => {
    const { apiKey } = await createFreeDriver();
    const res = await request(app).post('/api/trips').set(bearer(await login(apiKey))).send(tripBody());
    expect(res.status).toBe(402);
    expect(res.body.error.code).toBe('pro_required');
    expect(await prisma.trip.count()).toBe(0);
  });

  it('rejects bad input: negative fare, zero distance, unknown field, future time', async () => {
    const token = await login((await createDriver()).apiKey);
    const post = (body: object) => request(app).post('/api/trips').set(bearer(token)).send(body);

    expect((await post(tripBody({ fare: -1 }))).status).toBe(400);
    expect((await post(tripBody({ distanceKm: 0 }))).status).toBe(400);
    expect((await post(tripBody({ passengerName: 'Nimal' }))).status).toBe(400);
    expect((await post(tripBody({ capturedAt: daysFromNow(1).toISOString() }))).status).toBe(400);
    expect(await prisma.trip.count()).toBe(0);
  });

  it('a driver only ever sees their own trips', async () => {
    const a = await createDriver({ name: 'A' });
    const b = await createDriver({ name: 'B' });
    const tokenA = await login(a.apiKey);
    const tokenB = await login(b.apiKey);
    await request(app).post('/api/trips').set(bearer(tokenB)).send(tripBody({ clientTripId: 'b-trip' }));

    const own = await request(app).get('/api/trips').set(bearer(tokenB));
    const other = await request(app).get('/api/trips').set(bearer(tokenA));
    expect(own.body.pagination.total).toBe(1);
    expect(other.body.pagination.total).toBe(0);
  });
});

describe('billing', () => {
  it('GET /api/billing gives the driver their bank-transfer reference and the plan prices', async () => {
    const { id, apiKey } = await createDriver();
    const res = await request(app).get('/api/billing').set(bearer(await login(apiKey)));
    expect(res.status).toBe(200);
    expect(res.body.payment.reference).toBe(`RP-${id.slice(-6).toUpperCase()}`);
    expect(res.body.plans).toEqual([
      { plan: 'MONTHLY', priceLkr: 300, days: 30 },
      { plan: 'YEARLY', priceLkr: 2500, days: 365 },
    ]);
    expect(res.body.payment.whatsappNumber).toBe('94771234567');
  });
});

describe('admin access control', () => {
  it('no token -> 401, driver token -> 403', async () => {
    expect((await request(app).get('/api/admin/summary')).status).toBe(401);

    const token = await login((await createDriver()).apiKey);
    const res = await request(app).get('/api/admin/summary').set(bearer(token));
    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe('forbidden');
  });

  it('a driver cannot give themselves Pro', async () => {
    const driver = await createFreeDriver();
    const token = await login(driver.apiKey);
    const res = await request(app)
      .post(`/api/admin/drivers/${driver.id}/grant-pro`)
      .set(bearer(token))
      .send({ plan: 'MONTHLY', requestId: nextRequestId() });
    expect(res.status).toBe(403);
    expect((await prisma.driver.findUniqueOrThrow({ where: { id: driver.id } })).proExpiresAt).toBeNull();
  });
});

describe('admin: drivers and Pro', () => {
  async function adminToken() {
    return login((await createAdmin()).apiKey);
  }

  it('creates a driver: the key is shown once and works, with a 14-day trial', async () => {
    const token = await adminToken();
    const res = await request(app).post('/api/admin/drivers').set(bearer(token)).send({ name: 'Kamal' });
    expect(res.status).toBe(201);
    expect(res.headers['cache-control']).toBe('no-store');
    expect(res.body.driver).toMatchObject({ name: 'Kamal', role: 'DRIVER', status: { plan: 'PRO', source: 'TRIAL' } });
    expect(res.body.apiKey).toMatch(/^rpa_/);

    // Only the hash is stored.
    const stored = await prisma.driver.findUniqueOrThrow({ where: { id: res.body.driver.id } });
    expect(stored.apiKeyHash).not.toContain(res.body.apiKey);
    expect(await login(res.body.apiKey)).toEqual(expect.any(String));
  });

  it('grant-pro on a Free driver turns Pro on, and the driver sees it without logging in again', async () => {
    const token = await adminToken();
    const driver = await createFreeDriver();
    const driverToken = await login(driver.apiKey);
    expect((await request(app).post('/api/trips').set(bearer(driverToken)).send(tripBody())).status).toBe(402);

    const res = await request(app)
      .post(`/api/admin/drivers/${driver.id}/grant-pro`)
      .set(bearer(token))
      .send({ plan: 'MONTHLY', requestId: nextRequestId(), note: 'BOC receipt' });
    expect(res.status).toBe(201);
    expect(res.body.payment).toMatchObject({ plan: 'MONTHLY', amountLkr: 300, daysGranted: 30, note: 'BOC receipt' });
    expect(res.body.driver.status).toMatchObject({ plan: 'PRO', source: 'PAID', daysLeft: 30 });

    // The same (older) driver token now works: the plan is read from the database on each request.
    const billing = await request(app).get('/api/billing').set(bearer(driverToken));
    expect(billing.body.status).toMatchObject({ plan: 'PRO', source: 'PAID' });
    expect((await request(app).post('/api/trips').set(bearer(driverToken)).send(tripBody())).status).toBe(201);
  });

  it('grant-pro is idempotent per requestId: a double click grants once', async () => {
    const token = await adminToken();
    const driver = await createFreeDriver();
    const body = { plan: 'MONTHLY', requestId: nextRequestId() };
    const url = `/api/admin/drivers/${driver.id}/grant-pro`;

    const first = await request(app).post(url).set(bearer(token)).send(body);
    const second = await request(app).post(url).set(bearer(token)).send(body);
    expect(first.status).toBe(201);
    expect(second.status).toBe(200);
    expect(second.body.payment.id).toBe(first.body.payment.id);
    expect(await prisma.payment.count()).toBe(1);
  });

  it('the same requestId cannot be reused for another driver -> 409', async () => {
    const token = await adminToken();
    const one = await createFreeDriver('One');
    const two = await createFreeDriver('Two');
    const body = { plan: 'MONTHLY', requestId: nextRequestId() };
    await request(app).post(`/api/admin/drivers/${one.id}/grant-pro`).set(bearer(token)).send(body);
    const res = await request(app).post(`/api/admin/drivers/${two.id}/grant-pro`).set(bearer(token)).send(body);
    expect(res.status).toBe(409);
  });

  it('renewing early adds to the days left instead of losing them', async () => {
    const token = await adminToken();
    const driver = await createFreeDriver();
    const url = `/api/admin/drivers/${driver.id}/grant-pro`;
    await request(app).post(url).set(bearer(token)).send({ plan: 'MONTHLY', requestId: nextRequestId() });
    const second = await request(app).post(url).set(bearer(token)).send({ plan: 'MONTHLY', requestId: nextRequestId() });
    expect(second.body.driver.status.daysLeft).toBe(60);
  });

  it('a custom amount (discount) is recorded as received', async () => {
    const token = await adminToken();
    const driver = await createFreeDriver();
    const res = await request(app)
      .post(`/api/admin/drivers/${driver.id}/grant-pro`)
      .set(bearer(token))
      .send({ plan: 'YEARLY', amountLkr: 2000, requestId: nextRequestId() });
    expect(res.body.payment).toMatchObject({ plan: 'YEARLY', amountLkr: 2000, daysGranted: 365 });
  });

  it('admin accounts cannot be granted Pro or edited from the API', async () => {
    const adminA = await createAdmin();
    const token = await login(adminA.apiKey);
    const grant = await request(app)
      .post(`/api/admin/drivers/${adminA.id}/grant-pro`)
      .set(bearer(token))
      .send({ plan: 'MONTHLY', requestId: nextRequestId() });
    expect(grant.status).toBe(400);
    const patch = await request(app).patch(`/api/admin/drivers/${adminA.id}`).set(bearer(token)).send({ isActive: false });
    expect(patch.status).toBe(400);
  });

  it('rotate-key revokes the old key at once', async () => {
    const token = await adminToken();
    const driver = await createDriver();
    const rotated = await request(app).post(`/api/admin/drivers/${driver.id}/rotate-key`).set(bearer(token));
    expect(rotated.status).toBe(200);
    expect((await request(app).post('/api/auth/token').send({ apiKey: driver.apiKey })).status).toBe(401);
    expect(await login(rotated.body.apiKey)).toEqual(expect.any(String));
  });
});

describe('admin: voiding a payment', () => {
  /** Admin token, a Free driver, and a way to grant Pro to that driver. */
  async function setup() {
    const token = await login((await createAdmin()).apiKey);
    const driver = await createFreeDriver();
    const grant = async () => {
      const res = await request(app)
        .post(`/api/admin/drivers/${driver.id}/grant-pro`)
        .set(bearer(token))
        .send({ plan: 'MONTHLY', requestId: nextRequestId() });
      return res.body.payment as { id: string; expiresTo: string };
    };
    const reload = () => prisma.driver.findUniqueOrThrow({ where: { id: driver.id } });
    const voidPayment = (id: string, reason = 'Wrong driver') =>
      request(app).post(`/api/admin/payments/${id}/void`).set(bearer(token)).send({ reason });
    return { token, driver, grant, reload, voidPayment };
  }

  it('voiding the only payment puts the driver back on Free', async () => {
    const { grant, voidPayment, reload } = await setup();
    const payment = await grant();
    expect((await reload()).proExpiresAt).not.toBeNull();

    const res = await voidPayment(payment.id);
    expect(res.status).toBe(200);
    expect(res.body.payment.voidedAt).not.toBeNull();
    expect(res.body.payment.voidReason).toBe('Wrong driver');
    expect(res.body.driver.status).toMatchObject({ plan: 'FREE', source: 'NONE' });
    expect((await reload()).proExpiresAt).toBeNull();
  });

  it('only the newest payment can be voided; older ones need the newer voided first', async () => {
    const { grant, voidPayment, reload } = await setup();
    const older = await grant();
    const newer = await grant();

    const blocked = await voidPayment(older.id);
    expect(blocked.status).toBe(409);
    expect((await reload()).proExpiresAt?.toISOString()).toBe(newer.expiresTo);

    const ok = await voidPayment(newer.id);
    expect(ok.status).toBe(200);
    // Expiry is restored to what it was after the older payment.
    expect((await reload()).proExpiresAt?.toISOString()).toBe(older.expiresTo);

    expect((await voidPayment(older.id)).status).toBe(200);
    expect((await reload()).proExpiresAt).toBeNull();
  });

  it('a payment cannot be voided twice, and needs a real reason', async () => {
    const { grant, voidPayment } = await setup();
    const payment = await grant();
    expect((await voidPayment(payment.id, 'no')).status).toBe(400);
    expect((await voidPayment(payment.id)).status).toBe(200);
    expect((await voidPayment(payment.id)).status).toBe(409);
  });

  it('voided payments stay in the ledger but never count as income', async () => {
    const { token, grant, voidPayment } = await setup();
    const kept = await grant();
    const reversed = await grant();
    await voidPayment(reversed.id);

    const res = await request(app).get('/api/admin/payments').set(bearer(token));
    expect(res.body.payments).toHaveLength(2);
    expect(res.body.totalAmountLkr).toBe(300);
    expect(res.body.payments.find((p: { id: string }) => p.id === kept.id).voidedAt).toBeNull();
  });
});

describe('admin: summary', () => {
  it('counts paid, trial and expired drivers (admins excluded)', async () => {
    const token = await login((await createAdmin()).apiKey);
    await createDriver({ name: 'In trial' });
    await createFreeDriver('Expired');
    await createDriver({ name: 'Paid', trialEndsAt: daysFromNow(-5), proExpiresAt: daysFromNow(20) });
    await createDriver({ name: 'Paid and still in trial', proExpiresAt: daysFromNow(20) });

    const res = await request(app).get('/api/admin/summary').set(bearer(token));
    expect(res.status).toBe(200);
    expect(res.body).toMatchObject({ paidDrivers: 2, trialDrivers: 1, expiredDrivers: 1, totalDrivers: 4 });
  });

  it('income this month counts payments that were not voided', async () => {
    const token = await login((await createAdmin()).apiKey);
    const driver = await createFreeDriver();
    const grant = (requestId: string) =>
      request(app).post(`/api/admin/drivers/${driver.id}/grant-pro`).set(bearer(token)).send({ plan: 'MONTHLY', requestId });
    await grant('summary-request-1');
    const second = await grant('summary-request-2');
    await request(app).post(`/api/admin/payments/${second.body.payment.id}/void`).set(bearer(token)).send({ reason: 'Mistake' });

    const res = await request(app).get('/api/admin/summary').set(bearer(token));
    expect(res.body.monthIncomeLkr).toBe(300);
  });
});

describe('fuel price cron', () => {
  it('GET /api/fuel-prices/cron without the secret -> 401', async () => {
    const res = await request(app).get('/api/fuel-prices/cron');
    expect(res.status).toBe(401);
  });

  it('GET /api/fuel-prices/cron with a wrong secret -> 401', async () => {
    const res = await request(app).get('/api/fuel-prices/cron').set('Authorization', 'Bearer wrong-secret-wrong-secret');
    expect(res.status).toBe(401);
  });
});

describe('roles', () => {
  it('the login response reports the role stored in the database', async () => {
    const admin = await createAdmin();
    const res = await request(app).post('/api/auth/token').send({ apiKey: admin.apiKey });
    expect(res.body.driver.role).toBe(Role.ADMIN);
  });
});
