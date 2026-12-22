import { HttpErrorResponse } from '@angular/common/http';
import { expect, it } from 'vitest';
import { httpErrorMessage } from './http-error';

it.each([0, 429, 503])('handles HTTP %s without exposing the response', (status) => {
  const error = new HttpErrorResponse({ status, error: 'private detail' });
  const message = httpErrorMessage(error, 'fallback');
  expect(message).not.toBe('fallback');
  expect(message).not.toContain('private detail');
});

it('preserves feature-specific messages for domain errors', () => {
  expect(httpErrorMessage(new HttpErrorResponse({ status: 409 }), 'conflict')).toBe('conflict');
});
