import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/** Match confirmation without changing either password or its validators. */
export const passwordsMatch: ValidatorFn = (group): ValidationErrors | null => {
  const password = group.get('password')?.value;
  const confirmation = group.get('confirmPassword')?.value;
  return password && confirmation && password !== confirmation ? { passwordsMismatch: true } : null;
};

export const notBlank: ValidatorFn = (control): ValidationErrors | null =>
  typeof control.value === 'string' && !control.value.trim() ? { required: true } : null;

@Component({
  selector: 'app-auth-field-error',
  changeDetection: ChangeDetectionStrategy.Eager,
  styles: ':host { display: contents; }',
  template: `@if (control.touched && control.invalid) {
    <p class="form-error" [id]="errorId">{{ message }}</p>
  }`,
})
export class AuthFieldError {
  @Input({ required: true }) control!: AbstractControl;
  @Input({ required: true }) label = '';
  @Input({ required: true }) errorId = '';

  get message(): string {
    if (this.control.hasError('required')) return `${this.label} is required.`;
    if (this.control.hasError('email')) return 'Enter a valid email address.';
    if (this.control.hasError('minlength'))
      return `${this.label} must contain at least ${this.control.getError('minlength').requiredLength} characters.`;
    if (this.control.hasError('maxlength'))
      return `${this.label} must contain at most ${this.control.getError('maxlength').requiredLength} characters.`;
    if (this.control.hasError('server'))
      return 'The server could not accept this value. Check it and try again.';
    return `Check ${this.label.toLowerCase()}.`;
  }
}
