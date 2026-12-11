import { inject } from '@angular/core';
import { CanActivateChildFn, CanActivateFn, Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { AuthService } from './auth.service';
import { participantReturnUrl, safeStudioReturnUrl } from './auth-navigation';

/** The API remains authoritative: a stored token must pass /auth/me before entry. */
function requireSession(url: string, studio: boolean) {
  const auth = inject(AuthService);
  const router = inject(Router);
  const login = () =>
    router.createUrlTree(['/login'], {
      queryParams: {
        returnUrl: studio
          ? safeStudioReturnUrl(url)
          : (participantReturnUrl(url) ?? '/experiences'),
      },
    });
  return auth.ensureSession().pipe(
    map((authenticated) => {
      if (!authenticated) return login();
      if (studio && auth.account()?.role !== 'WRITER')
        return router.createUrlTree(['/experiences']);
      return true;
    }),
    catchError(() => of(login())),
  );
}

export const authGuard: CanActivateFn = (_route, state) => requireSession(state.url, true);
export const participantGuard: CanActivateFn = (_route, state) => requireSession(state.url, false);

// Protect child-to-child navigations as well as initial entry into StudioLayout.
export const authChildGuard: CanActivateChildFn = (route, state) => authGuard(route, state);
