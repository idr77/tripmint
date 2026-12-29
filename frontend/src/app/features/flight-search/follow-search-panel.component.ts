import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiError } from '../../models/flight-search.model';
import { SavedSearchRequest } from '../../models/saved-search.model';
import { AuthService } from '../../services/auth.service';
import { SavedSearchService } from '../../services/saved-search.service';
import { I18nService } from '../../i18n/i18n.service';
import { nonBlankValidator } from './flight-search.validators';

type FollowBaseRequest = Omit<SavedSearchRequest, 'label' | 'targetPrice'>;

@Component({
  selector: 'app-follow-search-panel',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './follow-search-panel.component.html',
  styleUrl: './follow-search-panel.component.scss',
})
export class FollowSearchPanelComponent {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly savedSearchService = inject(SavedSearchService);
  protected readonly i18n = inject(I18nService);
  private readonly router = inject(Router);

  readonly baseRequest = input.required<FollowBaseRequest>();
  readonly routeLabel = input.required<string>();
  readonly returnQueryParams = input.required<Record<string, string>>();

  protected readonly panelOpen = signal(false);
  protected readonly saving = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly success = signal(false);

  protected readonly form = this.fb.group({
    label: this.fb.nonNullable.control('', [
      Validators.required,
      nonBlankValidator(),
      Validators.maxLength(100),
    ]),
    targetPrice: this.fb.control<number | null>(null, [Validators.min(0.01)]),
  });

  protected onFollowRoute(): void {
    if (!this.authService.isAuthenticated()) {
      this.redirectToLogin();
      return;
    }
    this.form.setValue({ label: this.routeLabel(), targetPrice: null });
    this.panelOpen.set(true);
    this.errorMessage.set(null);
    this.success.set(false);
  }

  protected closePanel(): void {
    this.panelOpen.set(false);
    this.errorMessage.set(null);
  }

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    const raw = this.form.getRawValue();
    const request: SavedSearchRequest = {
      ...this.baseRequest(),
      label: raw.label.trim(),
      targetPrice: raw.targetPrice,
    };
    this.saving.set(true);
    this.errorMessage.set(null);
    this.savedSearchService.create(request).subscribe({
      next: () => {
        this.saving.set(false);
        this.panelOpen.set(false);
        this.success.set(true);
      },
      error: (err: unknown) => {
        this.saving.set(false);
        this.errorMessage.set(this.toErrorMessage(err));
      },
    });
  }

  private redirectToLogin(): void {
    const currentPath = this.router.url.split('?')[0] || '/';
    const queryString = new URLSearchParams(this.returnQueryParams()).toString();
    const returnUrl = queryString ? `${currentPath}?${queryString}` : currentPath;
    void this.router.navigate(['/login'], { queryParams: { returnUrl } });
  }

  private toErrorMessage(err: unknown): string {
    if (err instanceof HttpErrorResponse) {
      const body = err.error as Partial<ApiError> | null;
      const fieldMessages = body?.fieldErrors ? Object.values(body.fieldErrors) : [];
      if (body?.message) {
        return fieldMessages.length > 0
          ? `${body.message} (${fieldMessages.join(', ')})`
          : body.message;
      }
      if (fieldMessages.length > 0) {
        return fieldMessages.join(', ');
      }
      if (err.status === 401) {
        return 'Votre session a expiré. Veuillez vous reconnecter.';
      }
      if (err.status === 400) {
        return 'Les critères de cette recherche favorite sont invalides.';
      }
    }
    return "Impossible d'enregistrer la recherche favorite. Veuillez réessayer.";
  }
}
