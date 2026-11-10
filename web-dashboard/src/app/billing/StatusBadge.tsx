import { formatDate } from '@/lib/format';
import type { TFn } from '@/lib/i18n/messages';
import type { PlanStatus } from '@/lib/types';

/** Plan status as icon + text + color, so it never relies on color alone. */
export function StatusBadge({ status, t, locale }: { status: PlanStatus; t: TFn; locale: string }) {
  let color: string;
  let icon: string;
  let text: string;

  if (status.source === 'PAID') {
    color = 'var(--good)';
    icon = '✓';
    text = t('status.paid', { date: formatDate(status.proUntil!, locale) });
  } else if (status.source === 'TRIAL') {
    color = 'var(--warning)';
    icon = '!';
    text = t('status.trial', { days: status.daysLeft ?? 0 });
  } else if (status.source === 'ADMIN') {
    color = 'var(--good)';
    icon = '✓';
    text = t('status.admin');
  } else {
    color = 'var(--critical)';
    icon = '✕';
    text = t('status.expired');
  }

  return (
    <span className="inline-flex items-center gap-1.5 whitespace-nowrap text-sm">
      <span
        aria-hidden
        className="inline-flex size-4 items-center justify-center rounded-full text-[10px] font-bold"
        style={{ background: color, color: status.source === 'TRIAL' ? 'var(--on-warning)' : 'var(--on-status)' }}
      >
        {icon}
      </span>
      {text}
    </span>
  );
}
