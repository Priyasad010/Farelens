import { NextResponse, type NextRequest } from 'next/server';

/**
 * HTTP Basic Auth for the whole dashboard (pages and Server Actions).
 *
 * The dashboard holds an ADMIN API key server-side, so anyone who can load
 * it can edit rates. In production it refuses to serve until
 * DASHBOARD_USER / DASHBOARD_PASSWORD are set. Use HTTPS, since Basic Auth
 * sends the password with every request.
 */
export function middleware(request: NextRequest) {
  const user = process.env.DASHBOARD_USER;
  const password = process.env.DASHBOARD_PASSWORD;

  if (!user || !password) {
    if (process.env.NODE_ENV === 'production') {
      return new NextResponse('Dashboard auth is not configured. Set DASHBOARD_USER and DASHBOARD_PASSWORD.', {
        status: 503,
      });
    }
    return NextResponse.next(); // Local development without auth.
  }

  const header = request.headers.get('authorization');
  if (header?.startsWith('Basic ')) {
    try {
      const decoded = atob(header.slice('Basic '.length));
      const separator = decoded.indexOf(':');
      if (
        separator >= 0 &&
        constantTimeEqual(decoded.slice(0, separator), user) &&
        constantTimeEqual(decoded.slice(separator + 1), password)
      ) {
        return NextResponse.next();
      }
    } catch {
      // Malformed base64: fall through to 401.
    }
  }

  return new NextResponse('Authentication required', {
    status: 401,
    headers: { 'WWW-Authenticate': 'Basic realm="RideProfit Dashboard", charset="UTF-8"' },
  });
}

/** Compares without exiting early on the first mismatch (timing-safe for equal lengths). */
function constantTimeEqual(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

export const config = {
  matcher: ['/((?!_next/static|_next/image|favicon.ico).*)'],
};
