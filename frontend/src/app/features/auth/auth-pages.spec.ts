import { HttpErrorResponse } from '@angular/common/http';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { Subject } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { Account } from '../../core/auth/auth.models';
import { Login } from './login/login';
import { Register } from './register/register';

describe('Authentication pages', () => {
  const account: Account = {
    id: 'writer-id',
    email: 'writer@example.com',
    displayName: 'Writer',
    role: 'WRITER',
  };
  let response: Subject<Account>;
  let auth: {
    login: ReturnType<typeof vi.fn>;
    register: ReturnType<typeof vi.fn>;
    sessionNotice: ReturnType<typeof signal<string | null>>;
  };
  let navigate: ReturnType<typeof vi.spyOn>;
  let route: { snapshot: { queryParamMap: ReturnType<typeof convertToParamMap> } };

  beforeEach(() => {
    response = new Subject<Account>();
    auth = {
      login: vi.fn(() => response),
      register: vi.fn(() => response),
      sessionNotice: signal<string | null>(null),
    };
    route = {
      snapshot: { queryParamMap: convertToParamMap({ returnUrl: '/studio/experiences/new' }) },
    };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: auth },
        { provide: ActivatedRoute, useValue: route },
      ],
    });
    navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
  });

  it('shows associated login validation errors and does not send invalid input', () => {
    const fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    fixture.componentInstance.form.setValue({ email: 'not-an-email', password: '   ' });
    fixture.nativeElement
      .querySelector('form')
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    fixture.detectChanges();
    expect(auth.login).not.toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('#login-email').getAttribute('aria-invalid')).toBe(
      'true',
    );
    expect(fixture.nativeElement.querySelector('#login-email-error').textContent).toContain(
      'valid email',
    );
    expect(fixture.nativeElement.querySelector('#login-password-error').textContent).toContain(
      'required',
    );
    expect(fixture.nativeElement.querySelector('label[for="login-email"]')).toBeTruthy();
  });

  it('binds login inputs, prevents duplicate requests and returns to the requested Studio page', () => {
    const fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    const email = fixture.nativeElement.querySelector('#login-email') as HTMLInputElement;
    email.value = 'Writer@Example.com';
    email.dispatchEvent(new Event('input'));
    fixture.componentInstance.form.controls.password.setValue(' short ');
    fixture.componentInstance.submit();
    fixture.componentInstance.submit();
    fixture.detectChanges();
    expect(auth.login).toHaveBeenCalledExactlyOnceWith({
      email: 'writer@example.com',
      password: ' short ',
    });
    expect(fixture.nativeElement.querySelector('fieldset').disabled).toBe(true);
    expect(fixture.nativeElement.querySelector('button').textContent).toContain('Signing in');
    expect(fixture.nativeElement.querySelector('form').getAttribute('aria-busy')).toBe('true');
    response.next(account);
    response.complete();
    expect(navigate).toHaveBeenCalledWith('/studio/experiences/new');
    expect(fixture.componentInstance.pending()).toBe(false);
    expect(fixture.nativeElement.querySelector('.auth-switch').getAttribute('href')).toContain(
      'returnUrl=',
    );
  });

  it('handles invalid credentials without discarding login form values', () => {
    const fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    fixture.componentInstance.form.setValue({ email: account.email, password: 'incorrect' });
    fixture.componentInstance.submit();
    response.error(
      new HttpErrorResponse({ status: 401, error: { message: 'sensitive upstream detail' } }),
    );
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain(
      'email address or password is incorrect',
    );
    expect(fixture.nativeElement.textContent).not.toContain('sensitive upstream detail');
    expect(fixture.componentInstance.form.controls.email.value).toBe(account.email);
    expect(fixture.componentInstance.pending()).toBe(false);
    expect(navigate).not.toHaveBeenCalled();
  });

  it('explains an expired session and prevents external return redirects', () => {
    route.snapshot.queryParamMap = convertToParamMap({
      returnUrl: 'https://example.com/steal',
      reason: 'session-expired',
    });
    const fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Your session has expired');
    expect(fixture.componentInstance.returnUrl).toBe('/studio');
  });

  it('requires a nonblank writer name and matching passwords before registration', () => {
    const fixture = TestBed.createComponent(Register);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    page.form.setValue({
      displayName: '  ',
      email: account.email,
      password: 'eightchars',
      confirmPassword: 'different',
    });
    page.submit();
    fixture.detectChanges();
    expect(auth.register).not.toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('#register-name-error').textContent).toContain(
      'required',
    );
    expect(fixture.nativeElement.querySelector('#register-match-error').textContent).toContain(
      'Passwords must match',
    );
    expect(
      fixture.nativeElement.querySelector('#register-confirm').getAttribute('aria-invalid'),
    ).toBe('true');
    page.form.patchValue({ displayName: 'Writer', confirmPassword: 'eightchars' });
    expect(page.form.valid).toBe(true);
    page.form.controls.password.setValue('passwordchanged');
    expect(page.form.hasError('passwordsMismatch')).toBe(true);
  });

  it('applies backend registration limits and never sends password confirmation', () => {
    const fixture = TestBed.createComponent(Register);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    page.form.setValue({
      displayName: 'Writer',
      email: account.email,
      password: 'short',
      confirmPassword: 'short',
    });
    page.submit();
    expect(auth.register).not.toHaveBeenCalled();
    page.form.patchValue({
      displayName: 'w'.repeat(81),
      password: 'x'.repeat(129),
      confirmPassword: 'x'.repeat(129),
    });
    expect(page.form.invalid).toBe(true);
    page.form.setValue({
      displayName: ' Writer ',
      email: 'Writer@Example.com',
      password: ' password ',
      confirmPassword: ' password ',
    });
    page.submit();
    page.submit();
    expect(auth.register).toHaveBeenCalledExactlyOnceWith(
      {
        displayName: 'Writer',
        email: account.email,
        password: ' password ',
      },
      false,
    );
    response.next(account);
    response.complete();
    expect(navigate).toHaveBeenCalledWith('/studio/experiences/new');
  });

  it('shows a duplicate-email error and permits retry without losing the writer name', () => {
    const fixture = TestBed.createComponent(Register);
    fixture.detectChanges();
    fixture.componentInstance.form.setValue({
      displayName: 'Writer',
      email: account.email,
      password: 'password',
      confirmPassword: 'password',
    });
    fixture.componentInstance.submit();
    response.error(new HttpErrorResponse({ status: 409 }));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain(
      'already registered',
    );
    expect(fixture.componentInstance.form.controls.displayName.value).toBe('Writer');
    expect(fixture.componentInstance.pending()).toBe(false);
  });

  it('maps server field validation safely and allows resubmission after correcting it', () => {
    const fixture = TestBed.createComponent(Register);
    fixture.detectChanges();
    const page = fixture.componentInstance;
    page.form.setValue({
      displayName: 'Writer',
      email: account.email,
      password: 'password',
      confirmPassword: 'password',
    });
    page.submit();
    response.error(
      new HttpErrorResponse({
        status: 400,
        error: { fieldErrors: { displayName: 'unsafe text that should not render' } },
      }),
    );
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('#register-name-error').textContent).toContain(
      'could not accept this value',
    );
    expect(fixture.nativeElement.textContent).not.toContain('unsafe text');
    response = new Subject<Account>();
    page.form.controls.displayName.setValue('Revised writer');
    page.submit();
    expect(auth.register).toHaveBeenCalledTimes(2);
  });

  it.each([0, 503])('shows recoverable connection/service failure %s', (status) => {
    const fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    fixture.componentInstance.form.setValue({ email: account.email, password: 'password' });
    fixture.componentInstance.submit();
    response.error(new HttpErrorResponse({ status }));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toContain(
      status === 0 ? 'Unable to connect' : 'temporarily unavailable',
    );
    expect(fixture.nativeElement.querySelector('fieldset').disabled).toBe(false);
  });

  it('does not navigate when a pending form is destroyed', () => {
    const fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
    fixture.componentInstance.form.setValue({ email: account.email, password: 'password' });
    fixture.componentInstance.submit();
    fixture.destroy();
    response.next(account);
    response.complete();
    expect(navigate).not.toHaveBeenCalled();
  });
});
