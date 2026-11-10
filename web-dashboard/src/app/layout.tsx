import type { Metadata } from 'next';
import { LangSwitcher } from '@/components/LangSwitcher';
import { Nav } from '@/components/Nav';
import { I18nProvider } from '@/lib/i18n/client';
import { getLang } from '@/lib/i18n/server';
import './globals.css';

export const metadata: Metadata = {
  title: 'RideProfit Dashboard',
  description: 'Trip profitability for PickMe and Uber drivers',
};

export default async function RootLayout({ children }: { children: React.ReactNode }) {
  const lang = await getLang();
  return (
    <html lang={lang}>
      <body className="min-h-screen font-sans antialiased">
        <I18nProvider lang={lang}>
          <header className="border-b border-border bg-surface">
            <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-3 px-4 py-3">
              <span className="text-base font-semibold">RideProfit Dashboard</span>
              <Nav />
              <LangSwitcher />
            </div>
          </header>
          <main className="mx-auto max-w-6xl px-4 py-8">{children}</main>
        </I18nProvider>
      </body>
    </html>
  );
}
