import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
  TestRequest,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from './app.routes';
import { AUTH_STORAGE, AUTH_TOKEN_KEY } from './core/auth/auth.config';
import { authInterceptor } from './core/auth/auth.interceptor';
import { AuthService } from './core/auth/auth.service';
import { Account } from './core/auth/auth.models';
import { STUDIO_DATA } from './features/studio/services/studio-data';

const account: Account = {
  id: 'writer-id',
  displayName: 'Alex',
  email: 'alex@example.com',
  role: 'WRITER',
};
const jwt = () =>
  `eyJhbGciOiJIUzI1NiJ9.${btoa(JSON.stringify({ exp: Math.floor(Date.now() / 1000) + 3600 })).replace(/=/g, '')}.c2lnbmF0dXJl`;

describe('Authentication application integration', () => {
  let harness: RouterTestingHarness;
  let http: HttpTestingController;
  let values: Map<string, string>;

  beforeEach(async () => {
    values = new Map<string, string>();
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        {
          provide: AUTH_STORAGE,
          useValue: {
            getItem: (key: string) => values.get(key) ?? null,
            setItem: (key: string, value: string) => values.set(key, value),
            removeItem: (key: string) => values.delete(key),
          },
        },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
  });

  afterEach(() => http.verify());

  it('redirects an anonymous Studio deep link, signs in and returns through the real guard', async () => {
    await harness.navigateByUrl('/studio/experiences/new');
    expect(TestBed.inject(Router).url).toBe('/login?returnUrl=%2Fstudio%2Fexperiences%2Fnew');
    expect(harness.routeNativeElement!.querySelector('.public-layout')).toBeNull();
    const email = harness.routeNativeElement!.querySelector('#login-email') as HTMLInputElement;
    const password = harness.routeNativeElement!.querySelector(
      '#login-password',
    ) as HTMLInputElement;
    email.value = account.email;
    email.dispatchEvent(new Event('input'));
    password.value = 'password123';
    password.dispatchEvent(new Event('input'));
    harness
      .routeNativeElement!.querySelector('form')!
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    const request = http.expectOne('/api/auth/login');
    expect(request.request.headers.has('Authorization')).toBe(false);
    expect(request.request.body).toEqual({ email: account.email, password: 'password123' });
    request.flush({ accessToken: jwt(), tokenType: 'Bearer', expiresIn: 3600, user: account });
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/studio/experiences/new'));
    harness.detectChanges();
    expect(harness.routeNativeElement!.querySelector('app-studio-account')?.textContent).toContain(
      account.email,
    );
    expect(harness.routeNativeElement!.querySelectorAll('.studio-layout')).toHaveLength(1);
    http.expectNone('/api/auth/me');
    (
      harness.routeNativeElement!.querySelector('app-studio-account button') as HTMLButtonElement
    ).click();
    await vi.waitFor(() => expect(TestBed.inject(Router).url).toBe('/login'));
    expect(TestBed.inject(AuthService).account()).toBeNull();
    expect(values.has(AUTH_TOKEN_KEY)).toBe(false);
    http.expectNone('/api/auth/logout');
  });

  it('restores via a bearer-authenticated /me and invalidates a server-rejected session', async () => {
    const token = jwt();
    values.set(AUTH_TOKEN_KEY, token);
    const navigation = harness.navigateByUrl('/studio/media');
    let request!: TestRequest;
    await vi.waitFor(() => {
      request = http.expectOne('/api/auth/me');
    });
    expect(request.request.headers.get('Authorization')).toBe(`Bearer ${token}`);
    request.flush(account);
    await navigation;
    expect(TestBed.inject(Router).url).toBe('/studio/media');
    expect(TestBed.inject(AuthService).account()).toEqual(account);
    const list = http.expectOne('/api/experiences');
    expect(list.request.headers.get('Authorization')).toBe(`Bearer ${token}`);
    list.flush([]);
    harness.detectChanges();
    expect(harness.routeNativeElement!.textContent).toContain('Every story starts with a question');
    const failure = vi.fn();
    TestBed.inject(STUDIO_DATA).listExperiences().subscribe({ error: failure });
    http
      .expectOne('/api/experiences')
      .flush({ message: 'Invalid token' }, { status: 401, statusText: 'Unauthorized' });
    await vi.waitFor(() =>
      expect(TestBed.inject(Router).url).toBe(
        '/login?reason=session-expired&returnUrl=%2Fstudio%2Fmedia',
      ),
    );
    harness.detectChanges();
    expect(harness.routeNativeElement!.textContent).toContain('session');
    expect(failure).toHaveBeenCalledOnce();
    expect(TestBed.inject(AuthService).account()).toBeNull();
    expect(values.has(AUTH_TOKEN_KEY)).toBe(false);
  });
});
