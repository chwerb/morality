import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { AUTH_STORAGE, AUTH_TOKEN_KEY, API_BASE_URL } from './auth.config';
import { Account, AuthResponse } from './auth.models';
import { AuthService } from './auth.service';

const account: Account = {
  id: 'writer-id',
  email: 'writer@example.com',
  displayName: 'Alex',
  role: 'WRITER',
};
function jwt(seconds = 3600): string {
  return `eyJhbGciOiJIUzI1NiJ9.${btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + seconds })).replace(/=/g, '')}.c2lnbmF0dXJl`;
}
function response(token = jwt()): AuthResponse {
  return { accessToken: token, tokenType: 'Bearer', expiresIn: 3600, user: account };
}

describe('AuthService', () => {
  let http: HttpTestingController;
  let storage: Storage;
  let router: { url: string; navigate: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    const values = new Map<string, string>();
    storage = {
      getItem: vi.fn((key: string) => values.get(key) ?? null),
      setItem: vi.fn((key: string, value: string) => {
        values.set(key, value);
      }),
      removeItem: vi.fn((key: string) => {
        values.delete(key);
      }),
      clear: vi.fn(() => values.clear()),
      key: vi.fn(() => null),
      length: 0,
    };
    router = { url: '/', navigate: vi.fn().mockResolvedValue(true) };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AUTH_STORAGE, useValue: storage },
        { provide: Router, useValue: router },
      ],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    vi.useRealTimers();
  });

  it('logs in through the actual DTO contract, preserves password bytes and exposes signal state', () => {
    const service = TestBed.inject(AuthService);
    const next = vi.fn();
    service.login({ email: ' Writer@Example.com ', password: '  unchanged  ' }).subscribe(next);
    expect(service.loading()).toBe(true);
    const request = http.expectOne('/api/auth/login');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({
      email: 'writer@example.com',
      password: '  unchanged  ',
    });
    const result = response();
    request.flush(result);
    expect(next).toHaveBeenCalledWith(account);
    expect(service.account()).toEqual(account);
    expect(service.authenticated()).toBe(true);
    expect(service.loading()).toBe(false);
    expect(storage.getItem(AUTH_TOKEN_KEY)).toBe(result.accessToken);
    expect(storage.setItem).toHaveBeenCalledExactlyOnceWith(AUTH_TOKEN_KEY, result.accessToken);
  });

  it('registers and immediately authenticates without sending confirmation password or role', () => {
    const service = TestBed.inject(AuthService);
    service
      .register({ email: ' Writer@Example.com ', displayName: ' Alex ', password: 'password123' })
      .subscribe();
    const request = http.expectOne('/api/auth/register');
    expect(request.request.body).toEqual({
      email: 'writer@example.com',
      displayName: 'Alex',
      password: 'password123',
    });
    request.flush(response());
    expect(service.account()?.displayName).toBe('Alex');
  });

  it('starts anonymous without a stored token and does not query /me', () => {
    const service = TestBed.inject(AuthService);
    const result = vi.fn();
    service.ensureSession().subscribe(result);
    expect(result).toHaveBeenCalledWith(false);
    expect(service.authenticated()).toBe(false);
    http.expectNone('/api/auth/me');
  });

  it('restores a stored token only after /me succeeds and shares simultaneous reads', () => {
    storage.setItem(AUTH_TOKEN_KEY, jwt());
    const service = TestBed.inject(AuthService);
    expect(service.account()).toBeNull();
    const first = vi.fn();
    const second = vi.fn();
    service.ensureSession().subscribe(first);
    service.ensureSession().subscribe(second);
    const request = http.expectOne('/api/auth/me');
    expect(request.request.method).toBe('GET');
    expect(service.loading()).toBe(true);
    request.flush(account);
    expect(first).toHaveBeenCalledWith(true);
    expect(second).toHaveBeenCalledWith(true);
    expect(service.account()).toEqual(account);
    expect(service.loading()).toBe(false);
    service.ensureSession().subscribe();
    http.expectNone('/api/auth/me');
  });

  it.each(['not-a-jwt', jwt(-5), 'e30.eyJleHAiOiJ0b21vcnJvdyJ9.c2ln'])(
    'removes malformed or expired storage (%s)',
    (token) => {
      storage.setItem(AUTH_TOKEN_KEY, token);
      const service = TestBed.inject(AuthService);
      expect(service.getAccessToken()).toBeNull();
      expect(storage.getItem(AUTH_TOKEN_KEY)).toBeNull();
      expect(service.sessionNotice()).toContain('expired');
      service.ensureSession().subscribe((valid) => expect(valid).toBe(false));
      http.expectNone('/api/auth/me');
    },
  );

  it('clears a stored token rejected by /me and reports unauthenticated', () => {
    storage.setItem(AUTH_TOKEN_KEY, jwt());
    const service = TestBed.inject(AuthService);
    const result = vi.fn();
    service.ensureSession().subscribe(result);
    http.expectOne('/api/auth/me').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(result).toHaveBeenCalledWith(false);
    expect(service.account()).toBeNull();
    expect(service.getAccessToken()).toBeNull();
    expect(storage.getItem(AUTH_TOKEN_KEY)).toBeNull();
  });

  it('keeps a non-expired token on network failure and allows current-account retry', () => {
    const token = jwt();
    storage.setItem(AUTH_TOKEN_KEY, token);
    const service = TestBed.inject(AuthService);
    service.ensureSession().subscribe((valid) => expect(valid).toBe(false));
    http.expectOne('/api/auth/me').error(new ProgressEvent('error'));
    expect(service.getAccessToken()).toBe(token);
    expect(service.sessionNotice()).toContain('could not be verified');
    expect(service.loading()).toBe(false);
    service.ensureSession().subscribe((valid) => expect(valid).toBe(true));
    http.expectOne('/api/auth/me').flush(account);
    expect(service.sessionNotice()).toBeNull();
  });

  it('propagates login errors and clears loading without creating authentication state', () => {
    const service = TestBed.inject(AuthService);
    const error = vi.fn();
    service.login({ email: account.email, password: 'wrong' }).subscribe({ error });
    http
      .expectOne('/api/auth/login')
      .flush({ message: 'Invalid email or password' }, { status: 401, statusText: 'Unauthorized' });
    expect(error).toHaveBeenCalled();
    expect(service.loading()).toBe(false);
    expect(service.account()).toBeNull();
    expect(service.getAccessToken()).toBeNull();
  });

  it('does not install an expired token returned by login', () => {
    const service = TestBed.inject(AuthService);
    const error = vi.fn();
    service.login({ email: account.email, password: 'password123' }).subscribe({ error });
    http.expectOne('/api/auth/login').flush(response(jwt(-1)));
    expect(error).toHaveBeenCalled();
    expect(service.authenticated()).toBe(false);
    expect(service.getAccessToken()).toBeNull();
  });

  it('performs client-only logout and ignores a late login response', () => {
    const service = TestBed.inject(AuthService);
    const error = vi.fn();
    service.login({ email: account.email, password: 'password123' }).subscribe({ error });
    const request = http.expectOne('/api/auth/login');
    service.logout();
    request.flush(response());
    expect(error).toHaveBeenCalled();
    expect(service.account()).toBeNull();
    expect(service.getAccessToken()).toBeNull();
    expect(router.navigate).toHaveBeenCalledWith(['/login'], { replaceUrl: true });
    http.expectNone('/api/auth/logout');
  });

  it('does not restore an account when /me completes after logout', () => {
    storage.setItem(AUTH_TOKEN_KEY, jwt());
    const service = TestBed.inject(AuthService);
    service.ensureSession().subscribe((valid) => expect(valid).toBe(false));
    const request = http.expectOne('/api/auth/me');
    service.logout();
    request.flush(account);
    expect(service.account()).toBeNull();
    expect(service.getAccessToken()).toBeNull();
  });

  it('expires an idle Studio session and retains a return destination', () => {
    vi.useFakeTimers();
    vi.setSystemTime(new Date('2026-12-04T00:00:00Z'));
    storage.setItem(AUTH_TOKEN_KEY, jwt(60));
    router.url = '/studio/experiences/new';
    const service = TestBed.inject(AuthService);
    service.ensureSession().subscribe();
    http.expectOne('/api/auth/me').flush(account);
    vi.advanceTimersByTime(60_000);
    expect(service.account()).toBeNull();
    expect(storage.getItem(AUTH_TOKEN_KEY)).toBeNull();
    expect(router.navigate).toHaveBeenCalledWith(['/login'], {
      queryParams: { reason: 'session-expired', returnUrl: '/studio/experiences/new' },
      replaceUrl: true,
    });
  });

  it('ignores invalidation from an older bearer token after a newer login', () => {
    const older = jwt(120);
    storage.setItem(AUTH_TOKEN_KEY, older);
    const service = TestBed.inject(AuthService);
    service.login({ email: account.email, password: 'password123' }).subscribe();
    const newer = jwt(3600);
    http.expectOne('/api/auth/login').flush(response(newer));
    service.invalidateSession(older);
    expect(service.account()).toEqual(account);
    expect(service.getAccessToken()).toBe(newer);
  });

  it('falls back to in-memory authentication when session storage is unavailable', () => {
    vi.mocked(storage.getItem).mockImplementation(() => {
      throw new Error('Storage blocked');
    });
    vi.mocked(storage.setItem).mockImplementation(() => {
      throw new Error('Storage blocked');
    });
    vi.mocked(storage.removeItem).mockImplementation(() => {
      throw new Error('Storage blocked');
    });
    const service = TestBed.inject(AuthService);
    service.login({ email: account.email, password: 'password123' }).subscribe();
    const result = response();
    http.expectOne('/api/auth/login').flush(result);
    expect(service.getAccessToken()).toBe(result.accessToken);
    expect(service.account()).toEqual(account);
    expect(() => service.logout()).not.toThrow();
    expect(service.getAccessToken()).toBeNull();
  });

  it('scopes API requests to the configured exact origin and path boundary', () => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AUTH_STORAGE, useValue: storage },
        { provide: Router, useValue: router },
        { provide: API_BASE_URL, useValue: 'https://api.example.com/api/' },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    const service = TestBed.inject(AuthService);
    expect(service.apiUrl).toBe('https://api.example.com/api');
    expect(service.isApiUrl('https://api.example.com/api/auth/me')).toBe(true);
    expect(service.isApiUrl('https://api.example.com/apievil')).toBe(false);
    expect(service.isApiUrl('https://other.example.com/api/auth/me')).toBe(false);
    expect(service.isApiUrl('https://api.example.com/api/../secret')).toBe(false);
    expect(service.isApiUrl('https://writer:password@api.example.com/api/auth/me')).toBe(false);
    expect(service.isApiUrl('javascript:alert(1)')).toBe(false);
  });
});
