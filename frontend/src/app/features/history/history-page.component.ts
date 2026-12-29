import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, OnInit, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { ApiError } from '../../models/flight-search.model';
import { SearchHistoryEntry } from '../../models/search-history.model';
import { AuthService } from '../../services/auth.service';
import { SearchHistoryService } from '../../services/search-history.service';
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
  selector: 'app-history-page',
  imports: [RouterLink],
  templateUrl: './history-page.component.html',
  styleUrl: './history-page.component.scss',
})
export class HistoryPageComponent implements OnInit {
  private readonly searchHistoryService = inject(SearchHistoryService);
  private readonly authService = inject(AuthService);
  protected readonly i18n = inject(I18nService);
  private readonly router = inject(Router);

  protected readonly status = signal<LoadStatus>('loading');
  protected readonly entries = signal<readonly SearchHistoryEntry[]>([]);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly actionError = signal<string | null>(null);
  protected readonly deletingId = signal<number | null>(null);
  protected readonly confirmingDeleteId = signal<number | null>(null);
  protected readonly confirmingClearAll = signal(false);
  protected readonly clearingAll = signal(false);

  protected readonly isEmpty = computed(
    () => this.status() === 'success' && this.entries().length === 0,
  );

  protected readonly formatPrice = formatPrice;
  protected readonly formatPlaceLabel = formatPlaceLabel;
  protected readonly formatShortDate = formatShortDate;
  protected readonly formatDateTime = formatDateTime;

  constructor() {
    // Drop protected search history as soon as the session is lost (logout or 401).
    effect(() => {
      if (!this.authService.isAuthenticated()) {
        this.entries.set([]);
        this.confirmingDeleteId.set(null);
        this.confirmingClearAll.set(false);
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
    this.searchHistoryService.list().subscribe({
      next: (response) => {
        this.entries.set(response.entries);
        this.status.set('success');
      },
      error: (err: unknown) => {
        this.errorMessage.set(
          this.toErrorMessage(err, 'Impossible de charger votre historique de recherches.'),
        );
        this.status.set('error');
      },
    });
  }

  protected relaunch(entry: SearchHistoryEntry): void {
    const params = buildSearchQueryParams({
      mode: entry.searchMode === 'FLEXIBLE' ? 'flexible' : 'fixed',
      origin: entry.origin,
      destination: entry.destination,
      departureDate: entry.departureDate,
      returnDate: entry.returnDate,
      windowStartDate: entry.windowStartDate,
      windowEndDate: entry.windowEndDate,
      stayDurationDays: entry.stayDurationDays,
      passengers: entry.passengers,
      maxBudget: entry.maxBudget,
      cabinClass: entry.cabinClass,
      maxStops: entry.maxStops,
    });
    void this.router.navigate(['/'], { queryParams: params });
  }

  protected askDelete(entry: SearchHistoryEntry): void {
    this.actionError.set(null);
    this.confirmingClearAll.set(false);
    this.confirmingDeleteId.set(entry.id);
  }

  protected cancelDelete(): void {
    this.confirmingDeleteId.set(null);
  }

  protected confirmDelete(entry: SearchHistoryEntry): void {
    this.deletingId.set(entry.id);
    this.actionError.set(null);
    this.searchHistoryService.delete(entry.id).subscribe({
      next: () => {
        this.entries.update((list) => list.filter((item) => item.id !== entry.id));
        this.confirmingDeleteId.set(null);
        this.deletingId.set(null);
      },
      error: (err: unknown) => {
        this.deletingId.set(null);
        this.actionError.set(
          this.toErrorMessage(err, "Impossible de supprimer cette entrée d'historique."),
        );
      },
    });
  }

  protected askClearAll(): void {
    this.actionError.set(null);
    this.confirmingDeleteId.set(null);
    this.confirmingClearAll.set(true);
  }

  protected cancelClearAll(): void {
    this.confirmingClearAll.set(false);
  }

  protected confirmClearAll(): void {
    this.clearingAll.set(true);
    this.actionError.set(null);
    this.searchHistoryService.clearAll().subscribe({
      next: () => {
        this.entries.set([]);
        this.confirmingClearAll.set(false);
        this.clearingAll.set(false);
      },
      error: (err: unknown) => {
        this.clearingAll.set(false);
        this.actionError.set(
          this.toErrorMessage(err, "Impossible d'effacer votre historique de recherches."),
        );
      },
    });
  }

  private toErrorMessage(err: unknown, fallback: string): string {
    if (err instanceof HttpErrorResponse) {
      const body = err.error as Partial<ApiError> | null;
      if (body?.message) {
        return body.message;
      }
    }
    return fallback;
  }
}
