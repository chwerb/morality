import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

export function trimmedMinLength(min: number): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null =>
    typeof control.value === 'string' && control.value.trim().length >= min
      ? null
      : { trimmedMinLength: { min } };
}

export const wholeNumber: ValidatorFn = (control) =>
  Number.isInteger(control.value) ? null : { wholeNumber: true };

@Component({
  selector: 'app-field-error',
  // AbstractControl mutates in place; check its touched/errors state with the parent.
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `@if (control.touched && control.invalid) {
    <p class="form-error" [id]="errorId">{{ message }}</p>
  }`,
})
export class FieldError {
  @Input({ required: true }) control!: AbstractControl;
  @Input({ required: true }) label = '';
  @Input({ required: true }) errorId = '';
  get message(): string {
    if (this.control.hasError('required')) return `${this.label} is required.`;
    if (this.control.hasError('trimmedMinLength'))
      return `${this.label} needs at least ${this.control.getError('trimmedMinLength').min} non-padding characters.`;
    if (this.control.hasError('maxlength'))
      return `${this.label} must be at most ${this.control.getError('maxlength').requiredLength} characters.`;
    if (this.control.hasError('wholeNumber')) return `${this.label} must be a whole number.`;
    return `${this.label} must be between 1 and 240.`;
  }
}
