import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { sessionToken } from '../../../testing/jwt';
import { TOKEN_STORAGE_KEY } from '../config/app.constants';
import { AuthService } from './auth.service';

function setup(): {
  auth: AuthService;
  http: HttpTestingController;
  navigate: ReturnType<typeof vi.spyOn>;
} {
  TestBed.configureTestingModule({
    providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
  });
  const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
  return {
    auth: TestBed.inject(AuthService),
    http: TestBed.inject(HttpTestingController),
    navigate,
  };
}

describe('AuthService', () => {
  beforeEach(() => sessionStorage.clear());
  afterEach(() => vi.useRealTimers());

  it('is anonymous without a token', () => {
    const { auth } = setup();
    expect(auth.isAuthenticated()).toBe(false);
    expect(auth.accessToken()).toBeNull();
  });

  it('login stores the token and exposes the roles from its claims', () => {
    const { auth, http } = setup();
    const token = sessionToken(['ADMIN'], 3600, 'admin@demo.local');
    auth.login({ email: 'admin@demo.local', password: 'x' }).subscribe();

    const request = http.expectOne('/api/v1/auth/login');
    expect(request.request.body).toEqual({ email: 'admin@demo.local', password: 'x' });
    request.flush({ accessToken: token, tokenType: 'Bearer', expiresIn: 3600 });

    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.isAdmin()).toBe(true);
    expect(auth.hasRole('CUSTOMER')).toBe(false);
    expect(auth.email()).toBe('admin@demo.local');
    expect(sessionStorage.getItem(TOKEN_STORAGE_KEY)).toBe(token);
  });

  it('restores a still-valid session after a reload', () => {
    sessionStorage.setItem(TOKEN_STORAGE_KEY, sessionToken(['CUSTOMER']));
    const { auth } = setup();
    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.isAdmin()).toBe(false);
  });

  it('does not trust a stored token that already expired', () => {
    sessionStorage.setItem(TOKEN_STORAGE_KEY, sessionToken(['ADMIN'], -60));
    const { auth } = setup();
    expect(auth.isAuthenticated()).toBe(false);
    expect(auth.accessToken()).toBeNull();
    expect(auth.hasRole('ADMIN')).toBe(false);
  });

  it('logout clears the session and goes to the login screen', () => {
    sessionStorage.setItem(TOKEN_STORAGE_KEY, sessionToken(['CUSTOMER']));
    const { auth, navigate } = setup();
    auth.logout();
    expect(auth.isAuthenticated()).toBe(false);
    expect(sessionStorage.getItem(TOKEN_STORAGE_KEY)).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: undefined });
  });

  it('logs out by itself when the token expires', () => {
    vi.useFakeTimers();
    sessionStorage.setItem(TOKEN_STORAGE_KEY, sessionToken(['CUSTOMER'], 30));
    const { auth, navigate } = setup();
    expect(auth.isAuthenticated()).toBe(true);

    vi.advanceTimersByTime(31_000);

    expect(auth.isAuthenticated()).toBe(false);
    expect(auth.sessionEndedReason()).toBe('expired');
    expect(navigate).toHaveBeenCalled();
  });
});
