import { DOCUMENT, inject } from '@angular/core';
import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

/** Bearer credentials are sent only to the configured API, never asset/third-party URLs. */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const document = inject(DOCUMENT);
  if (!auth.isApiUrl(request.url)) return next(request);

  const origin = document.location?.origin ?? 'http://localhost';
  const path = new URL(request.url, origin).pathname.replace(/\/$/, '');
  const apiPath = new URL(auth.apiUrl, origin).pathname.replace(/\/$/, '');
  const publicAuth =
    request.method === 'POST' &&
    ['login', 'register', 'register-reader'].some((action) => path === `${apiPath}/auth/${action}`);
  const publicExperiences =
    request.method === 'GET' &&
    (path === `${apiPath}/public/experiences` || path.startsWith(`${apiPath}/public/experiences/`));
  if (publicAuth || publicExperiences) return next(request);

  const token = auth.getAccessToken();
  const authenticated = token
    ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : request;

  return next(authenticated).pipe(
    catchError((error: unknown) => {
      // The expected token prevents a late failure from invalidating a newer login.
      // 403 means insufficient permission, not an expired session.
      if (token && error instanceof HttpErrorResponse && error.status === 401) {
        auth.invalidateSession(token);
      }
      return throwError(() => error);
    }),
  );
};
