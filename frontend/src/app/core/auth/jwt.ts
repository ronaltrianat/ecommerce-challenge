import type { UserResponseRole } from '../../api/generated/models';

export type Role = UserResponseRole;

/** The claims the UI reads. The server stays the authority: this is only for navigation and display. */
export interface JwtClaims {
  readonly sub: string;
  readonly email: string;
  readonly roles: readonly Role[];
  /** Expiry as seconds since the epoch. */
  readonly exp: number;
}

const KNOWN_ROLES: readonly string[] = ['ADMIN', 'CUSTOMER'];

function base64UrlDecode(segment: string): string {
  const base64 = segment.replace(/-/g, '+').replace(/_/g, '/');
  const padded = base64.padEnd(base64.length + ((4 - (base64.length % 4)) % 4), '=');
  const binary = atob(padded);
  const bytes = Uint8Array.from(binary, (char) => char.charCodeAt(0));
  return new TextDecoder().decode(bytes);
}

/** Decodes (without verifying) a JWT payload. Returns null for anything that is not a usable token. */
export function decodeJwt(token: string | null | undefined): JwtClaims | null {
  if (!token) {
    return null;
  }
  const segments = token.split('.');
  if (segments.length !== 3) {
    return null;
  }
  try {
    const payload: unknown = JSON.parse(base64UrlDecode(segments[1]));
    if (typeof payload !== 'object' || payload === null) {
      return null;
    }
    const { sub, email, roles, exp } = payload as Record<string, unknown>;
    if (typeof sub !== 'string' || typeof exp !== 'number' || !Array.isArray(roles)) {
      return null;
    }
    return {
      sub,
      email: typeof email === 'string' ? email : '',
      roles: roles.filter((r): r is Role => typeof r === 'string' && KNOWN_ROLES.includes(r)),
      exp,
    };
  } catch {
    return null;
  }
}

/** True when the token expires within `skewSeconds` of `nowMs` (or already did). */
export function isExpired(claims: JwtClaims, nowMs: number = Date.now(), skewSeconds = 5): boolean {
  return claims.exp * 1000 <= nowMs + skewSeconds * 1000;
}
