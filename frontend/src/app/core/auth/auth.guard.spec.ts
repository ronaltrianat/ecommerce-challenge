import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import {
  type ActivatedRouteSnapshot,
  provideRouter,
  type RouterStateSnapshot,
  Router,
  type UrlTree,
} from '@angular/router';
import { sessionToken } from '../../../testing/jwt';
import { TOKEN_STORAGE_KEY } from '../config/app.constants';
import { authGuard, guestGuard, roleGuard } from './auth.guard';

const route = {} as ActivatedRouteSnapshot;
const state = (url: string) => ({ url }) as RouterStateSnapshot;

function run(guard: typeof authGuard, url = '/pedidos'): boolean | UrlTree {
  return TestBed.runInInjectionContext(() => guard(route, state(url))) as boolean | UrlTree;
}

describe('guards', () => {
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
  });

  const login = (roles: string[]) => sessionStorage.setItem(TOKEN_STORAGE_KEY, sessionToken(roles));
  const serialize = (tree: boolean | UrlTree) =>
    TestBed.inject(Router).serializeUrl(tree as UrlTree);

  it('authGuard sends anonymous users to login keeping the target url', () => {
    expect(serialize(run(authGuard, '/pedidos?x=1'))).toBe('/login?returnUrl=%2Fpedidos%3Fx%3D1');
  });

  it('authGuard lets authenticated users through', () => {
    login(['CUSTOMER']);
    expect(run(authGuard)).toBe(true);
  });

  it('guestGuard lets anonymous visitors in', () => {
    expect(run(guestGuard)).toBe(true);
  });

  it('guestGuard bounces authenticated users away from login', () => {
    login(['CUSTOMER']);
    expect(serialize(run(guestGuard))).toBe('/');
  });

  it('roleGuard allows the role and redirects the others to "sin permiso"', () => {
    login(['CUSTOMER']);
    expect(serialize(run(roleGuard(['ADMIN'])))).toBe('/sin-permiso');
    expect(run(roleGuard(['CUSTOMER']))).toBe(true);
  });

  it('roleGuard sends anonymous users to login', () => {
    expect(serialize(run(roleGuard(['ADMIN']), '/usuarios'))).toContain('/login?returnUrl=');
  });
});
