import { InjectionToken } from '@angular/core';

/** Same-origin /api works with the dev proxy and an equivalent production reverse proxy. */
export const API_BASE_URL = new InjectionToken<string>('MORALITY API base URL', {
  providedIn: 'root',
  factory: () => '/api',
});

export const AUTH_TOKEN_KEY = 'morality.auth.accessToken';

/** Session-scoped persistence; blocked storage gracefully falls back to service memory. */
export const AUTH_STORAGE = new InjectionToken<Storage | null>('MORALITY auth storage', {
  providedIn: 'root',
  factory: () => {
    try {
      return typeof sessionStorage === 'undefined' ? null : sessionStorage;
    } catch {
      return null;
    }
  },
});
