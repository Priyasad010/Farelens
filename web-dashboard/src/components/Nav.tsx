'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';
import { useI18n } from '@/lib/i18n/client';
import type { MessageKey } from '@/lib/i18n/messages';

const LINKS: { href: string; label: MessageKey }[] = [
  { href: '/', label: 'nav.dashboard' },
  { href: '/trips', label: 'nav.trips' },
  { href: '/rates', label: 'nav.rates' },
  { href: '/billing', label: 'nav.billing' },
  { href: '/drivers', label: 'nav.drivers' },
];

export function Nav() {
  const pathname = usePathname();
  const { t } = useI18n();
  return (
    <nav aria-label="Main" className="flex flex-wrap gap-1">
      {LINKS.map(({ href, label }) => {
        const active = href === '/' ? pathname === '/' : pathname.startsWith(href);
        return (
          <Link
            key={href}
            href={href}
            aria-current={active ? 'page' : undefined}
            className={`rounded-md px-3 py-1.5 text-sm ${
              active ? 'bg-ink text-surface font-medium' : 'text-ink-2 hover:bg-grid'
            }`}
          >
            {t(label)}
          </Link>
        );
      })}
    </nav>
  );
}
