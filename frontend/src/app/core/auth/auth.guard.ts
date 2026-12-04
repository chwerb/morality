import { inject } from '@angular/core';
import { CanActivateChildFn, CanActivateFn, Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { AuthService } from './auth.service';
import { safeStudioReturnUrl } from './auth-navigation';

/** The API remains authoritative: a stored token must pass /auth/me before entry. */
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const login = () =>
    router.createUrlTree(['/login'], {
      queryParams: { returnUrl: safeStudioReturnUrl(state.url) },
    });
  return auth.ensureSession().pipe(
    map((authenticated) => (authenticated ? true : login())),
    catchError(() => of(login())),
  );
};

// Protect child-to-child navigations as well as initial entry into StudioLayout.
export const authChildGuard: CanActivateChildFn = (route, state) => authGuard(route, state);
