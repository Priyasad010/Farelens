'use client';

import Link from 'next/link';
import { usePathname } from 'next/navigation';

const LINKS = [
  { href: '/', label: 'Dashboard' },
  { href: '/trips', label: 'Trips' },
  { href: '/rates', label: 'Rates' },
] as const;

export function Nav() {
  const pathname = usePathname();
  return (
    <nav aria-label="Main" className="flex gap-1">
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
            {label}
          </Link>
        );
      })}
    </nav>
  );
}
