import { computed, DestroyRef, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { map, type Observable, tap } from 'rxjs';
import { AuthService as AuthApi } from '../../api/generated/endpoints';
import type { LoginRequest, RegisterRequest, UserResponse } from '../../api/generated/models';
import { localErrors } from './http-context';
import { decodeJwt, isExpired, type Role } from './jwt';
import { TokenStore } from './token-store';

/** Longest delay `setTimeout` accepts (about 24.8 days). */
const MAX_TIMER_MS = 2_147_483_647;

/** Session state (signals) and the login/logout use cases. Login and register report failures in their own forms. */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly api = inject(AuthApi);
  private readonly tokens = inject(TokenStore);
  private readonly router = inject(Router);
  private expiryTimer: ReturnType<typeof setTimeout> | undefined;

  private readonly token = signal<string | null>(this.tokens.get());
  readonly claims = computed(() => decodeJwt(this.token()));
  readonly isAuthenticated = computed(() => {
    const claims = this.claims();
    return claims !== null && !isExpired(claims);
  });
  readonly email = computed(() => this.claims()?.email ?? '');
  readonly isAdmin = computed(() => this.hasRole('ADMIN'));
  /** Profile from `/auth/me` (adds the full name); loaded lazily by the shell. */
  readonly profile = signal<UserResponse | null>(null);
  /** Set when the session ended on its own (expiry or 401) so the login screen can explain it. */
  readonly sessionEndedReason = signal<'expired' | null>(null);

  constructor() {
    this.scheduleExpiry();
    inject(DestroyRef).onDestroy(() => clearTimeout(this.expiryTimer));
  }

  /** Current bearer token, or null when there is no valid session. */
  accessToken(): string | null {
    return this.isAuthenticated() ? this.token() : null;
  }

  hasRole(...roles: readonly Role[]): boolean {
    const claims = this.claims();
    return (
      this.isAuthenticated() && claims !== null && roles.some((role) => claims.roles.includes(role))
    );
  }

  login(credentials: LoginRequest): Observable<void> {
    return this.api.login(credentials, { context: localErrors() }).pipe(
      tap((response) => {
        this.tokens.set(response.accessToken);
        this.token.set(response.accessToken);
        this.sessionEndedReason.set(null);
        this.scheduleExpiry();
      }),
      map(() => undefined),
    );
  }

  register(request: RegisterRequest): Observable<UserResponse> {
    return this.api.register(request, { context: localErrors() });
  }

  loadProfile(): Observable<UserResponse> {
    return this.api.getMe().pipe(tap((profile) => this.profile.set(profile)));
  }

  /** Ends the session. `expired` explains the redirect on the login screen. */
  logout(options: { expired?: boolean; returnUrl?: string } = {}): void {
    clearTimeout(this.expiryTimer);
    this.tokens.clear();
    this.token.set(null);
    this.profile.set(null);
    this.sessionEndedReason.set(options.expired ? 'expired' : null);
    void this.router.navigate(['/login'], {
      queryParams: options.returnUrl ? { returnUrl: options.returnUrl } : undefined,
    });
  }

  private scheduleExpiry(): void {
    clearTimeout(this.expiryTimer);
    const claims = this.claims();
    if (!claims) {
      return;
    }
    const remaining = claims.exp * 1000 - Date.now();
    this.expiryTimer = setTimeout(
      () => this.logout({ expired: true, returnUrl: this.router.url }),
      Math.min(Math.max(remaining, 0), MAX_TIMER_MS),
    );
  }
}
