/** Builds an unsigned JWT-shaped token for tests (the UI never verifies signatures). */
export function fakeToken(payload: Record<string, unknown>): string {
  const encode = (value: unknown): string =>
    btoa(String.fromCharCode(...new TextEncoder().encode(JSON.stringify(value))))
      .replace(/\+/g, '-')
      .replace(/\//g, '_')
      .replace(/=+$/, '');
  return `${encode({ alg: 'HS256', typ: 'JWT' })}.${encode(payload)}.signature`;
}

/** Token for `email` with the given roles, expiring `ttlSeconds` from now (negative = already expired). */
export function sessionToken(
  roles: string[],
  ttlSeconds = 3600,
  email = 'ana@demo.local',
  sub = '7',
): string {
  return fakeToken({ sub, email, roles, exp: Math.floor(Date.now() / 1000) + ttlSeconds });
}
