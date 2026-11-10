'use server';

import { revalidatePath } from 'next/cache';
import { describeError, grantPro, voidPayment } from '@/lib/api';
import { getI18n } from '@/lib/i18n/server';
import { BILLING_PLANS, type BillingPlan } from '@/lib/types';

export interface GrantState {
  status: 'idle' | 'success' | 'error';
  message?: string;
  /** Set on success, for the confirmation panel and the WhatsApp message. */
  expiresTo?: string;
}

export interface VoidState {
  status: 'idle' | 'success' | 'error';
  message?: string;
}

/**
 * Activates Pro after a bank transfer. Server Actions are reachable by POST
 * from anyone who can load the dashboard, so everything is re-validated here
 * and again by the backend. The requestId makes a double submit harmless.
 * Messages are returned in the dashboard's current language.
 */
export async function grantProAction(
  driverId: string,
  _previous: GrantState,
  formData: FormData,
): Promise<GrantState> {
  const { t } = await getI18n();
  const plan = String(formData.get('plan') ?? '') as BillingPlan;
  const requestId = String(formData.get('requestId') ?? '');
  const note = String(formData.get('note') ?? '').trim();
  const amountRaw = String(formData.get('amountLkr') ?? '').trim().replace(/,/g, '');
  const confirmed = formData.get('confirmed') === 'on';

  if (!confirmed) return { status: 'error', message: t('grant.err.confirm') };
  if (!BILLING_PLANS.includes(plan)) return { status: 'error', message: t('grant.err.plan') };
  if (requestId.length < 8 || requestId.length > 64) return { status: 'error', message: t('grant.err.form') };
  if (note.length > 300) return { status: 'error', message: t('grant.err.note') };

  let amountLkr: number | undefined;
  if (amountRaw !== '') {
    amountLkr = Number(amountRaw);
    if (!Number.isInteger(amountLkr) || amountLkr <= 0 || amountLkr > 1_000_000) {
      return { status: 'error', message: t('grant.err.amount') };
    }
  }

  try {
    const { payment } = await grantPro(driverId, { plan, amountLkr, note: note || undefined, requestId });
    revalidatePath('/billing');
    return { status: 'success', expiresTo: payment.expiresTo };
  } catch (error) {
    return { status: 'error', message: describeError(error) };
  }
}

/** Reverses a mistaken activation. The backend only allows the driver's newest payment. */
export async function voidPaymentAction(paymentId: string, _previous: VoidState, formData: FormData): Promise<VoidState> {
  const { t } = await getI18n();
  const reason = String(formData.get('reason') ?? '').trim();
  if (reason.length < 3 || reason.length > 300) {
    return { status: 'error', message: t('void.err.reason') };
  }
  try {
    await voidPayment(paymentId, reason);
  } catch (error) {
    return { status: 'error', message: describeError(error) };
  }
  revalidatePath('/billing');
  return { status: 'success' };
}
