import { Router } from 'express';
import { BillingPlan } from '@prisma/client';
import { config } from '../config';
import { prisma } from '../db';
import { HttpError } from '../lib/httpError';
import { PLAN_DAYS, computePlanStatus, driverReference, planPriceLkr } from '../lib/plan';
import { getAuth, requireAuth } from '../middleware/auth';

export const billingRouter = Router();

/**
 * GET /api/billing - everything the Upgrade screen needs, and the way the app
 * refreshes its plan after an admin activates Pro (no new login required).
 */
billingRouter.get('/', requireAuth, async (req, res) => {
  const { driverId } = getAuth(req);
  const driver = await prisma.driver.findUnique({ where: { id: driverId } });
  if (!driver || !driver.isActive) {
    throw new HttpError(401, 'Account is not active', 'unauthorized');
  }

  const whatsapp = config.WHATSAPP_NUMBER.replace(/\D/g, '');
  res.json({
    status: computePlanStatus(driver),
    plans: Object.values(BillingPlan).map((plan) => ({
      plan,
      priceLkr: planPriceLkr(plan),
      days: PLAN_DAYS[plan],
    })),
    payment: {
      method: 'BANK_TRANSFER',
      /** The driver writes this in the transfer remarks so the admin can match it. */
      reference: driverReference(driver.id),
      bank: {
        bankName: config.BANK_NAME,
        branch: config.BANK_BRANCH,
        accountName: config.BANK_ACCOUNT_NAME,
        accountNumber: config.BANK_ACCOUNT_NUMBER,
      },
      /** Receipts go here; empty until WHATSAPP_NUMBER is configured. */
      whatsappNumber: whatsapp,
    },
  });
});
