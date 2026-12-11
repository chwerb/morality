import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AuthService } from '../../../core/auth/auth.service';
import {
  accountReturnUrl,
  participantReturnUrl,
  safeStudioReturnUrl,
} from '../../../core/auth/auth-navigation';
import { AuthFieldError, notBlank, passwordsMatch } from '../auth-validation';
import { authErrorMessage, clearServerErrors } from '../auth-errors';

@Component({
  selector: 'app-register',
  imports: [ReactiveFormsModule, RouterLink, AuthFieldError],
  templateUrl: './register.html',
  styleUrl: '../auth-page.css',
})
export class Register {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  readonly pending = signal(false);
  readonly error = signal('');
  private readonly requestedReturn = this.route.snapshot.queryParamMap.get('returnUrl');
  readonly publicReturn = participantReturnUrl(this.requestedReturn);
  readonly returnUrl = this.publicReturn ?? safeStudioReturnUrl(this.requestedReturn);
  readonly form = inject(FormBuilder).nonNullable.group(
    {
      displayName: ['', [Validators.required, notBlank, Validators.maxLength(80)]],
      email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
      password: [
        '',
        [Validators.required, notBlank, Validators.minLength(8), Validators.maxLength(128)],
      ],
      confirmPassword: ['', [Validators.required, Validators.maxLength(128)]],
    },
    { validators: passwordsMatch },
  );

  invalid(name: keyof typeof this.form.controls): boolean {
    const control = this.form.controls[name];
    return (
      control.touched &&
      (control.invalid || (name === 'confirmPassword' && this.form.hasError('passwordsMismatch')))
    );
  }

  submit(): void {
    if (this.pending()) return;
    clearServerErrors(this.form);
    this.form.markAllAsTouched();
    this.error.set('');
    if (this.form.invalid) return;
    this.pending.set(true);
    const value = this.form.getRawValue();
    this.auth
      .register(
        {
          displayName: value.displayName.trim(),
          email: value.email.trim().toLowerCase(),
          password: value.password,
        },
        !!this.publicReturn,
      )
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.pending.set(false)),
      )
      .subscribe({
        next: (account) => {
          void this.router.navigateByUrl(accountReturnUrl(this.returnUrl, account.role));
        },
        error: (error) => this.error.set(authErrorMessage(error, this.form, true)),
      });
  }
}
