import { DOCUMENT } from '@angular/common';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { computed, DestroyRef, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, defer, finalize, map, Observable, of, shareReplay, throwError } from 'rxjs';
import { API_BASE_URL, AUTH_STORAGE, AUTH_TOKEN_KEY } from './auth.config';
import { Account, AuthResponse, LoginRequest, RegisterRequest } from './auth.models';

/** JWT decoding is only an expiry hint. The backend verifies signatures and authorization. */
function expiryOf(token: string): number | null {
  try {
    const parts = token.split('.');
    if (parts.length !== 3 || parts.some((part) => !/^[A-Za-z0-9_-]+$/.test(part))) return null;
    const payload = JSON.parse(atob(parts[1].replace(/-/g, '+').replace(/_/g, '/')));
    const expiry = payload.exp;
    return typeof expiry === 'number' && Number.isFinite(expiry) && expiry > 0
      ? expiry * 1000
      : null;
  } catch {
    return null;
  }
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly document = inject(DOCUMENT);
  private readonly storage = inject(AUTH_STORAGE);
  readonly apiUrl = inject(API_BASE_URL).replace(/\/+$/, '');
  private readonly accountState = signal<Account | null>(null);
  private readonly pending = signal(0);
  private readonly noticeState = signal<string | null>(null);
  readonly account = this.accountState.asReadonly();
  readonly loading = computed(() => this.pending() > 0);
  readonly authenticated = computed(() => this.account() !== null);
  readonly sessionNotice = this.noticeState.asReadonly();
  private token: string | null = this.readToken();
  private revision = 0;
  private expiryTimer: ReturnType<typeof setTimeout> | undefined;
  private accountRequest: Observable<Account> | null = null;

  constructor() {
    if (this.token) {
      if (this.getAccessToken()) this.scheduleExpiry();
    }
    inject(DestroyRef).onDestroy(() => clearTimeout(this.expiryTimer));
  }

  login(request: LoginRequest): Observable<Account> {
    return this.authenticate('login', {
      email: request.email.trim().toLowerCase(),
      password: request.password,
    });
  }

  register(request: RegisterRequest, reader = false): Observable<Account> {
    return this.authenticate(reader ? 'register-reader' : 'register', {
      email: request.email.trim().toLowerCase(),
      displayName: request.displayName.trim(),
      password: request.password,
    });
  }

  /** Restores through /me once, sharing concurrent guard/account reads. */
  ensureSession(): Observable<boolean> {
    return defer(() => {
      if (!this.getAccessToken()) return of(false);
      if (this.account()) return of(true);
      return this.refreshAccount().pipe(
        map(() => true),
        catchError(() => of(false)),
      );
    });
  }

  refreshAccount(): Observable<Account> {
    if (this.accountRequest) return this.accountRequest;
    const token = this.getAccessToken();
    if (!token) return throwError(() => new Error('Sign in to access your account.'));
    const revision = this.revision;
    const request = defer(() => {
      this.pending.update((value) => value + 1);
      return this.http.get<Account>(`${this.apiUrl}/auth/me`).pipe(
        map((account) => {
          this.assertCurrent(revision);
          this.accountState.set(account);
          this.noticeState.set(null);
          return account;
        }),
        catchError((error: unknown) => {
          if (this.revision === revision) {
            if (error instanceof HttpErrorResponse && error.status === 401) {
              this.invalidateSession(token);
            } else {
              this.noticeState.set('Your account could not be verified. Please try again.');
            }
          }
          return throwError(() => error);
        }),
        finalize(() => {
          this.pending.update((value) => value - 1);
          if (this.accountRequest === request) this.accountRequest = null;
        }),
      );
    }).pipe(shareReplay({ bufferSize: 1, refCount: true }));
    this.accountRequest = request;
    return request;
  }

  getAccessToken(): string | null {
    if (!this.token) return null;
    const expiry = expiryOf(this.token);
    if (!expiry || expiry <= Date.now()) {
      this.invalidateSession(this.token);
      return null;
    }
    return this.token;
  }

  /** Only exact API origin and path boundaries may receive the bearer token. */
  isApiUrl(url: string): boolean {
    try {
      const origin = this.document.location?.origin || 'http://localhost';
      const base = new URL(this.apiUrl, origin);
      const target = new URL(url, origin);
      return (
        /^https?:$/.test(target.protocol) &&
        !target.username &&
        !target.password &&
        target.origin === base.origin &&
        (target.pathname === base.pathname || target.pathname.startsWith(`${base.pathname}/`))
      );
    } catch {
      return false;
    }
  }

  /** A delayed 401 for an older token must not log out a newer login. */
  invalidateSession(expectedToken?: string): void {
    if (expectedToken !== undefined && expectedToken !== this.token) return;
    this.clearSession();
    this.noticeState.set('Your session has expired or is no longer valid. Please sign in again.');
    if (/^\/(studio|play|journey)(?:[/?#]|$)/.test(this.router.url)) {
      void this.router.navigate(['/login'], {
        queryParams: { reason: 'session-expired', returnUrl: this.router.url },
        replaceUrl: true,
      });
    }
  }

  logout(publicAccess = false): void {
    this.clearSession();
    this.noticeState.set(null);
    void this.router.navigate([publicAccess ? '/experiences' : '/login'], { replaceUrl: true });
  }

  private authenticate(
    kind: 'login' | 'register' | 'register-reader',
    body: LoginRequest | RegisterRequest,
  ): Observable<Account> {
    return defer(() => {
      const revision = ++this.revision;
      this.pending.update((value) => value + 1);
      return this.http.post<AuthResponse>(`${this.apiUrl}/auth/${kind}`, body).pipe(
        map((response) => {
          this.assertCurrent(revision);
          const expiry = expiryOf(response.accessToken);
          if (response.tokenType !== 'Bearer' || !expiry || expiry <= Date.now()) {
            throw new Error('The server returned an invalid session. Please sign in again.');
          }
          this.token = response.accessToken;
          this.writeToken(this.token);
          this.accountState.set(response.user);
          this.noticeState.set(null);
          this.accountRequest = null;
          this.scheduleExpiry();
          return response.user;
        }),
        finalize(() => this.pending.update((value) => value - 1)),
      );
    });
  }

  private assertCurrent(revision: number): void {
    if (revision !== this.revision) throw new Error('This sign-in request is no longer active.');
  }

  private clearSession(): void {
    ++this.revision;
    clearTimeout(this.expiryTimer);
    this.token = null;
    this.accountState.set(null);
    this.accountRequest = null;
    this.writeToken(null);
  }

  private scheduleExpiry(): void {
    clearTimeout(this.expiryTimer);
    const token = this.token;
    if (!token) return;
    const expiry = expiryOf(token)!;
    this.expiryTimer = setTimeout(
      () => {
        if (expiry <= Date.now()) this.invalidateSession(token);
        else this.scheduleExpiry();
      },
      Math.min(Math.max(expiry - Date.now(), 0), 2_147_483_647),
    );
  }

  private readToken(): string | null {
    try {
      return this.storage?.getItem(AUTH_TOKEN_KEY) ?? null;
    } catch {
      return null;
    }
  }

  private writeToken(token: string | null): void {
    try {
      if (token) this.storage?.setItem(AUTH_TOKEN_KEY, token);
      else this.storage?.removeItem(AUTH_TOKEN_KEY);
    } catch {
      // Private browsing/storage policy: retain only the in-memory token until reload.
    }
  }
}
