import { HttpErrorResponse } from '@angular/common/http';
import { FormGroup } from '@angular/forms';

/** Use approved messages; never render raw server errors or rejected values. */
export function authErrorMessage(error: unknown, form: FormGroup, registration = false): string {
  if (!(error instanceof HttpErrorResponse)) return 'We could not sign you in. Please try again.';
  if (error.status === 0) return 'Unable to connect. Check your connection and try again.';
  if (error.status === 401) return 'The email address or password is incorrect.';
  if (registration && error.status === 409)
    return 'This email is already registered. Sign in or use another email address.';
  if (error.status === 400) {
    const fields = error.error?.fieldErrors;
    if (fields && typeof fields === 'object') {
      for (const name of ['email', 'displayName', 'password']) {
        const control = form.get(name);
        if (control && typeof fields[name] === 'string') {
          control.setErrors({ ...control.errors, server: true });
          control.markAsTouched();
        }
      }
    }
    return 'Some details could not be accepted. Check the highlighted fields and try again.';
  }
  return 'The service is temporarily unavailable. Please try again.';
}

/** Server validation applies to the submitted snapshot, not a later retry. */
export function clearServerErrors(form: FormGroup): void {
  Object.values(form.controls).forEach((control) => {
    if (control.hasError('server')) control.updateValueAndValidity();
  });
}
