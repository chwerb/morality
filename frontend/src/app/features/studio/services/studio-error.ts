import { httpErrorMessage } from '../../../core/http-error';
import { HttpErrorResponse } from '@angular/common/http';

export class StudioDataError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly saved = false,
  ) {
    super(message);
  }
}

/** Never display internal server errors/HTML. Both agreed API error DTOs are supported. */
export function normalizeStudioError(error: unknown): StudioDataError {
  if (error instanceof StudioDataError) return error;
  if (!(error instanceof HttpErrorResponse)) {
    return new StudioDataError(
      'The API response could not be read. Please reload and try again.',
      0,
    );
  }
  const messages: Record<number, string> = {
    400: 'Please check your entries and try again.',
    401: 'Your session has expired. Sign in again to continue.',
    403: 'You do not have permission to access this experience.',
    404: 'This experience or item could not be found. It may have been removed.',
    409: 'This change conflicts with the current data. Reload before trying again.',
  };
  const body = error.error;
  let message =
    messages[error.status] ??
    httpErrorMessage(error, 'The server could not complete your request. Please try again later.');
  if (error.status === 400 || error.status === 409) {
    const detail = body?.detail ?? body?.message;
    if (typeof detail === 'string' && detail.length <= 1000) message = detail;
    if (error.status === 400 && body?.fieldErrors && typeof body.fieldErrors === 'object') {
      const fields = Object.entries(body.fieldErrors)
        .filter(([, value]) => typeof value === 'string')
        .map(([field, value]) => `${field}: ${value}`)
        .join(' ');
      if (fields) message += ` ${fields}`;
    }
  }
  return new StudioDataError(message, error.status);
}

export function studioErrorMessage(error: unknown): string {
  return normalizeStudioError(error).message;
}
