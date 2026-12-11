import {
  HttpClient,
  HttpErrorResponse,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthService } from './auth.service';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let http: HttpClient;
  let requests: HttpTestingController;
  const auth = {
    apiUrl: '/api',
    isApiUrl: vi.fn((url: string) => url === '/api' || url.startsWith('/api/')),
    getAccessToken: vi.fn((): string | null => 'signed-token'),
    invalidateSession: vi.fn(),
  };

  beforeEach(() => {
    vi.clearAllMocks();
    auth.getAccessToken.mockReturnValue('signed-token');
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: auth },
      ],
    });
    http = TestBed.inject(HttpClient);
    requests = TestBed.inject(HttpTestingController);
  });

  afterEach(() => requests.verify());

  it('adds a bearer token to API requests without enabling cookies', () => {
    http.get('/api/auth/me').subscribe();
    const request = requests.expectOne('/api/auth/me');
    expect(request.request.headers.get('Authorization')).toBe('Bearer signed-token');
    expect(request.request.withCredentials).toBe(false);
    request.flush({});
  });

  it.each(['/api/auth/login', '/api/auth/register?source=studio'])(
    'does not attach credentials to %s',
    (url) => {
      http.post(url, {}).subscribe();
      const request = requests.expectOne(url);
      expect(request.request.headers.has('Authorization')).toBe(false);
      request.flush({});
    },
  );

  it('recognizes an absolute public-auth URL inside the approved API boundary', () => {
    const url = 'https://morality.example/api/auth/login?source=studio';
    auth.isApiUrl.mockReturnValueOnce(true);
    http.post(url, {}).subscribe();
    const request = requests.expectOne(url);
    expect(request.request.headers.has('Authorization')).toBe(false);
    request.flush({});
  });

  it.each(['/api/public/experiences', '/api/public/experiences/story'])(
    'keeps the public read anonymous even for a signed-in writer: %s',
    (url) => {
      http.get(url).subscribe({ error: () => undefined });
      const request = requests.expectOne(url);
      expect(request.request.headers.has('Authorization')).toBe(false);
      request.flush(null, { status: 401, statusText: 'Unauthorized' });
      expect(auth.invalidateSession).not.toHaveBeenCalled();
    },
  );

  it.each(['https://external.example/api/stories', '/api-other/stories', '/images/cover.jpg'])(
    'leaves an out-of-boundary URL untouched: %s',
    (url) => {
      http.get(url).subscribe();
      const request = requests.expectOne(url);
      expect(request.request.headers.has('Authorization')).toBe(false);
      expect(auth.getAccessToken).not.toHaveBeenCalled();
      request.flush({});
    },
  );

  it('preserves unauthenticated API requests without fabricating a token', () => {
    auth.getAccessToken.mockReturnValue(null);
    http.get('/api/auth/me').subscribe();
    const request = requests.expectOne('/api/auth/me');
    expect(request.request.headers.has('Authorization')).toBe(false);
    request.flush({});
  });

  it('does not invalidate a session for a 401 from outside the configured API', () => {
    const url = 'https://external.example/api/stories';
    http.get(url).subscribe({ error: () => undefined });
    requests.expectOne(url).flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(auth.invalidateSession).not.toHaveBeenCalled();
  });

  it('invalidates only the token attached to a failed protected request and rethrows the error', () => {
    let received: HttpErrorResponse | undefined;
    http.get('/api/experiences').subscribe({ error: (error) => (received = error) });
    requests.expectOne('/api/experiences').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(auth.invalidateSession).toHaveBeenCalledExactlyOnceWith('signed-token');
    expect(received?.status).toBe(401);
  });

  it.each([403, 409, 500])('leaves session intact for a %s resource error', (status) => {
    http.get('/api/experiences').subscribe({ error: () => undefined });
    requests.expectOne('/api/experiences').flush({}, { status, statusText: 'Resource error' });
    expect(auth.invalidateSession).not.toHaveBeenCalled();
  });

  it('does not invalidate the current session for a failed login', () => {
    http.post('/api/auth/login', {}).subscribe({ error: () => undefined });
    requests.expectOne('/api/auth/login').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(auth.invalidateSession).not.toHaveBeenCalled();
  });
});
