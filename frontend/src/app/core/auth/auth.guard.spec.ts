import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  provideRouter,
  Router,
  RouterStateSnapshot,
  UrlTree,
} from '@angular/router';
import { firstValueFrom, Observable, of, throwError } from 'rxjs';
import { AuthService } from './auth.service';
import { authChildGuard, authGuard, participantGuard } from './auth.guard';

describe('Studio authentication guards', () => {
  const auth = { ensureSession: vi.fn(), account: vi.fn() };

  beforeEach(() => {
    auth.ensureSession.mockReturnValue(of(false));
    auth.account.mockReturnValue({ role: 'WRITER' });
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AuthService, useValue: auth }],
    });
  });

  function check(url = '/studio/experiences/story/edit', child = false) {
    return firstValueFrom(
      TestBed.runInInjectionContext(() =>
        (child ? authChildGuard : authGuard)(
          {} as ActivatedRouteSnapshot,
          { url } as RouterStateSnapshot,
        ),
      ) as Observable<boolean | UrlTree>,
    );
  }

  it.each([false, true])('permits a server-verified session (child guard: %s)', async (child) => {
    auth.ensureSession.mockReturnValue(of(true));
    expect(await check('/studio', child)).toBe(true);
  });

  it('denies Studio to a reader but allows participation', async () => {
    auth.ensureSession.mockReturnValue(of(true));
    auth.account.mockReturnValue({ role: 'READER' });
    const router = TestBed.inject(Router);
    expect(router.serializeUrl((await check()) as UrlTree)).toBe('/experiences');
    const route = {} as ActivatedRouteSnapshot;
    const state = { url: '/play/session-id' } as RouterStateSnapshot;
    const result = () =>
      TestBed.runInInjectionContext(
        () => participantGuard(route, state) as Observable<boolean | UrlTree>,
      );
    expect(await firstValueFrom(result())).toBe(true);
    auth.ensureSession.mockReturnValue(of(false));
    expect(router.serializeUrl((await firstValueFrom(result())) as UrlTree)).toBe(
      '/login?returnUrl=%2Fplay%2Fsession-id',
    );
  });

  it('redirects anonymous writers and preserves a safe deep link', async () => {
    const result = await check();
    const tree = result as UrlTree;
    expect(TestBed.inject(Router).serializeUrl(tree)).toContain('/login?returnUrl=');
    expect(tree.queryParams['returnUrl']).toBe('/studio/experiences/story/edit');
  });

  it('fails closed when current-account verification is unavailable', async () => {
    auth.ensureSession.mockReturnValue(throwError(() => new Error('offline')));
    expect((await check()) instanceof UrlTree).toBe(true);
  });

  it('does not forward an unsafe destination to login', async () => {
    expect((await check('//evil.example')) as UrlTree).toEqual(
      TestBed.inject(Router).createUrlTree(['/login'], { queryParams: { returnUrl: '/studio' } }),
    );
  });
});
