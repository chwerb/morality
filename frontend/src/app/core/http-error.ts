import { HttpErrorResponse } from '@angular/common/http';

/** Shared transport failures. Callers retain domain-specific 4xx handling. */
export function httpErrorMessage(error: unknown, fallback: string): string {
  if (!(error instanceof HttpErrorResponse)) return fallback;
  if (error.status === 0) return 'Unable to connect. Check your connection and try again.';
  if (error.status === 429) return 'Too many requests. Please wait before trying again.';
  if (error.status >= 500) return 'The service is temporarily unavailable. Please try again.';
  return fallback;
}
