import { fakeToken } from '../../../testing/jwt';
import { decodeJwt, isExpired } from './jwt';

describe('decodeJwt', () => {
  it('reads sub, email, roles and exp', () => {
    const claims = decodeJwt(
      fakeToken({ sub: '3', email: 'ana@demo.local', roles: ['CUSTOMER'], exp: 2_000_000_000 }),
    );
    expect(claims).toEqual({
      sub: '3',
      email: 'ana@demo.local',
      roles: ['CUSTOMER'],
      exp: 2_000_000_000,
    });
  });

  it('decodes UTF-8 and base64url payloads', () => {
    const claims = decodeJwt(
      fakeToken({ sub: '1', email: 'ñandú+test@demo.local', roles: ['ADMIN'], exp: 1 }),
    );
    expect(claims?.email).toBe('ñandú+test@demo.local');
  });

  it('ignores unknown roles', () => {
    expect(decodeJwt(fakeToken({ sub: '1', roles: ['ADMIN', 'ROOT'], exp: 1 }))?.roles).toEqual([
      'ADMIN',
    ]);
  });

  it('returns null for malformed tokens', () => {
    expect(decodeJwt(null)).toBeNull();
    expect(decodeJwt('abc')).toBeNull();
    expect(decodeJwt('a.b.c')).toBeNull();
    expect(decodeJwt(fakeToken({ sub: '1' }))).toBeNull();
  });
});

describe('isExpired', () => {
  const claims = { sub: '1', email: '', roles: [], exp: 1_000 } as const;

  it('is true at or after expiry and inside the skew', () => {
    expect(isExpired(claims, 1_000_000)).toBe(true);
    expect(isExpired(claims, 996_000)).toBe(true);
  });

  it('is false while the token is comfortably valid', () => {
    expect(isExpired(claims, 900_000)).toBe(false);
  });
});
