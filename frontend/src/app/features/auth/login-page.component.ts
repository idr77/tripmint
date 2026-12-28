import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ApiError } from '../../models/flight-search.model';
import { AuthService } from '../../services/auth.service';
import { I18nService } from '../../i18n/i18n.service';
import { normalizeReturnUrl, returnUrlQueryParams } from './return-url';

@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './login-page.component.html',
  styleUrl: './auth-page.scss',
})
export class LoginPageComponent {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  protected readonly i18n = inject(I18nService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly fieldErrors = signal<Record<string, string>>({});

  protected readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]],
  });

  protected readonly switchQueryParams = returnUrlQueryParams(
    this.route.snapshot.queryParamMap.get('returnUrl'),
  );

  protected onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.fieldErrors.set({});
    this.authService.login(this.form.getRawValue()).subscribe({
      next: () => {
        const returnUrl = normalizeReturnUrl(this.route.snapshot.queryParamMap.get('returnUrl'));
        void this.router.navigateByUrl(returnUrl);
        this.submitting.set(false);
      },
      error: (error: HttpErrorResponse) => {
        const body = error.error as Partial<ApiError> | null;
        this.errorMessage.set(
          body?.message ??
            (error.status === 401
              ? 'Invalid email or password'
              : 'Unable to sign in right now. Please try again.'),
        );
        this.fieldErrors.set(body?.fieldErrors ?? {});
        this.submitting.set(false);
      },
    });
  }

  protected fieldError(field: string): string | null {
    const serverError = this.fieldErrors()[field];
    if (serverError) {
      return serverError;
    }
    const control = this.form.get(field);
    if (!control || !control.touched || !control.errors) {
      return null;
    }
    if (control.errors['required']) {
      return 'This field is required';
    }
    if (control.errors['email']) {
      return 'Enter a valid email address';
    }
    return 'Invalid value';
  }
}
