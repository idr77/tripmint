import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, OnInit, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiError } from '../../models/flight-search.model';
import { SavedSearch } from '../../models/saved-search.model';
import { AlertService } from '../../services/alert.service';
import { AuthService } from '../../services/auth.service';
import { SavedSearchService } from '../../services/saved-search.service';
import { I18nService } from '../../i18n/i18n.service';
import {
  formatDateTime,
  formatPlaceLabel,
  formatPrice,
  formatShortDate,
} from '../flight-search/flight-format.utils';
import { buildSearchQueryParams } from '../flight-search/search-query-params';

type LoadStatus = 'loading' | 'success' | 'error';

@Component({
  selector: 'app-saved-searches-page',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './saved-searches-page.component.html',
  styleUrl: './saved-searches-page.component.scss',
})
export class SavedSearchesPageComponent implements OnInit {
  private readonly savedSearchService = inject(SavedSearchService);
  private readonly alertService = inject(AlertService);
  private readonly authService = inject(AuthService);
  protected readonly i18n = inject(I18nService);
  private readonly fb = inject(FormBuilder);
  private readonly router = inject(Router);

  protected readonly status = signal<LoadStatus>('loading');
  protected readonly items = signal<readonly SavedSearch[]>([]);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly actionError = signal<string | null>(null);
  protected readonly editingId = signal<number | null>(null);
  protected readonly savingId = signal<number | null>(null);
  protected readonly checkingId = signal<number | null>(null);
  protected readonly checkMessage = signal<string | null>(null);
  protected readonly confirmingDeleteId = signal<number | null>(null);

  protected readonly editForm = this.fb.group({
    targetPrice: this.fb.control<number | null>(null, [
      Validators.required,
      Validators.min(0.01),
    ]),
  });

  protected readonly isEmpty = computed(
    () => this.status() === 'success' && this.items().length === 0,
  );

  protected readonly formatPrice = formatPrice;
  protected readonly formatPlaceLabel = formatPlaceLabel;
  protected readonly formatShortDate = formatShortDate;
  protected readonly formatDateTime = formatDateTime;

  constructor() {
    // Drop protected saved searches as soon as the session is lost (logout or 401).
    effect(() => {
      if (!this.authService.isAuthenticated()) {
        this.items.set([]);
        this.editingId.set(null);
        this.confirmingDeleteId.set(null);
        this.actionError.set(null);
      }
    });
  }

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.status.set('loading');
    this.errorMessage.set(null);
    this.savedSearchService.list().subscribe({
      next: (items) => {
        this.items.set(items);
        this.status.set('success');
      },
      error: (err: unknown) => {
        this.errorMessage.set(
          this.toErrorMessage(err, 'Impossible de charger vos recherches favorites.'),
        );
        this.status.set('error');
      },
    });
  }

  protected relaunch(search: SavedSearch): void {
    const params = buildSearchQueryParams({
      mode: search.searchMode === 'FLEXIBLE' ? 'flexible' : 'fixed',
      origin: search.origin,
      destination: search.destination,
      departureDate: search.departureDate,
      returnDate: search.returnDate,
      windowStartDate: search.windowStartDate,
      windowEndDate: search.windowEndDate,
      stayDurationDays: search.stayDurationDays,
      passengers: search.passengers,
      cabinClass: search.cabinClass,
      maxStops: search.maxStops,
    });
    void this.router.navigate(['/'], { queryParams: params });
  }

  protected startEdit(search: SavedSearch): void {
    this.actionError.set(null);
    this.confirmingDeleteId.set(null);
    this.editingId.set(search.id);
    this.editForm.setValue({ targetPrice: search.targetPrice });
  }

  protected cancelEdit(): void {
    this.editingId.set(null);
  }

  protected saveTargetPrice(search: SavedSearch): void {
    if (this.editForm.invalid) {
      this.editForm.markAllAsTouched();
      return;
    }
    const targetPrice = this.editForm.controls.targetPrice.value;
    this.savingId.set(search.id);
    this.actionError.set(null);
    this.savedSearchService.update(search.id, { targetPrice }).subscribe({
      next: (updated) => {
        this.replaceItem(updated);
        this.editingId.set(null);
        this.savingId.set(null);
      },
      error: (err: unknown) => {
        this.savingId.set(null);
        this.actionError.set(this.toErrorMessage(err, 'Impossible de modifier le prix cible.'));
      },
    });
  }

  protected toggleActive(search: SavedSearch): void {
    this.savingId.set(search.id);
    this.actionError.set(null);
    this.savedSearchService.update(search.id, { active: !search.active }).subscribe({
      next: (updated) => {
        this.replaceItem(updated);
        this.savingId.set(null);
      },
      error: (err: unknown) => {
        this.savingId.set(null);
        this.actionError.set(this.toErrorMessage(err, 'Impossible de mettre à jour ce favori.'));
      },
    });
  }

  protected checkNow(search: SavedSearch): void {
    this.checkingId.set(search.id);
    this.actionError.set(null);
    this.checkMessage.set(null);
    this.savedSearchService.checkNow(search.id).subscribe({
      next: (result) => {
        this.replaceItem(result.savedSearch);
        this.checkingId.set(null);
        if (result.alertTriggered && result.observedPrice !== null) {
          this.checkMessage.set(
            `Alerte déclenchée pour « ${search.label} » : ${formatPrice(result.observedPrice, 'EUR')}.`,
          );
          this.alertService.refreshUnreadCount();
        } else if (result.observedPrice !== null) {
          this.checkMessage.set(
            `Prix vérifié pour « ${search.label} » : ${formatPrice(result.observedPrice, 'EUR')} (pas de nouvelle alerte).`,
          );
        } else {
          this.checkMessage.set(`Aucune offre disponible pour « ${search.label} ».`);
        }
      },
      error: (err: unknown) => {
        this.checkingId.set(null);
        this.actionError.set(
          this.toErrorMessage(err, 'Impossible de vérifier ce favori pour le moment.'),
        );
      },
    });
  }

  protected askDelete(search: SavedSearch): void {
    this.actionError.set(null);
    this.editingId.set(null);
    this.confirmingDeleteId.set(search.id);
  }

  protected cancelDelete(): void {
    this.confirmingDeleteId.set(null);
  }

  protected confirmDelete(search: SavedSearch): void {
    this.savingId.set(search.id);
    this.actionError.set(null);
    this.savedSearchService.delete(search.id).subscribe({
      next: () => {
        this.items.update((list) => list.filter((item) => item.id !== search.id));
        this.confirmingDeleteId.set(null);
        this.savingId.set(null);
        // Deleting a favorite cascades its alerts server-side: resync the bell badge.
        this.alertService.refreshUnreadCount();
      },
      error: (err: unknown) => {
        this.savingId.set(null);
        this.actionError.set(this.toErrorMessage(err, 'Impossible de supprimer ce favori.'));
      },
    });
  }

  private replaceItem(updated: SavedSearch): void {
    this.items.update((list) => list.map((item) => (item.id === updated.id ? updated : item)));
  }

  private toErrorMessage(err: unknown, fallback: string): string {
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
    }
    return fallback;
  }
}
