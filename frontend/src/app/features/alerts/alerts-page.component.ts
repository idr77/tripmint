import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, OnInit, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AlertItem } from '../../models/alert.model';
import { ApiError } from '../../models/flight-search.model';
import { AlertService } from '../../services/alert.service';
import { AuthService } from '../../services/auth.service';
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
  selector: 'app-alerts-page',
  imports: [RouterLink],
  templateUrl: './alerts-page.component.html',
  styleUrl: './alerts-page.component.scss',
})
export class AlertsPageComponent implements OnInit {
  private readonly alertService = inject(AlertService);
  private readonly authService = inject(AuthService);
  protected readonly i18n = inject(I18nService);
  private readonly router = inject(Router);

  protected readonly alertServiceRef = this.alertService;

  protected readonly status = signal<LoadStatus>('loading');
  protected readonly alerts = signal<readonly AlertItem[]>([]);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly actionError = signal<string | null>(null);
  protected readonly unreadOnly = signal(false);
  protected readonly busyId = signal<number | null>(null);
  protected readonly markingAll = signal(false);

  protected readonly isEmpty = computed(
    () => this.status() === 'success' && this.alerts().length === 0,
  );

  protected readonly formatPrice = formatPrice;
  protected readonly formatPlaceLabel = formatPlaceLabel;
  protected readonly formatShortDate = formatShortDate;
  protected readonly formatDateTime = formatDateTime;

  constructor() {
    // Drop protected alert data as soon as the session is lost (logout or 401).
    effect(() => {
      if (!this.authService.isAuthenticated()) {
        this.alerts.set([]);
        this.actionError.set(null);
        this.busyId.set(null);
        this.markingAll.set(false);
      }
    });
  }

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.status.set('loading');
    this.errorMessage.set(null);
    this.alertService.list(this.unreadOnly()).subscribe({
      next: (response) => {
        this.alerts.set(response.alerts);
        this.status.set('success');
      },
      error: (err: unknown) => {
        this.errorMessage.set(this.toErrorMessage(err, 'Impossible de charger vos alertes.'));
        this.status.set('error');
      },
    });
  }

  protected toggleUnreadOnly(): void {
    this.unreadOnly.update((value) => !value);
    this.load();
  }

  protected markRead(alert: AlertItem): void {
    if (alert.read) {
      return;
    }
    this.busyId.set(alert.id);
    this.actionError.set(null);
    this.alertService.markRead(alert.id).subscribe({
      next: (updated) => {
        this.alerts.update((list) => {
          const next = list.map((item) =>
            item.id === updated.id ? { ...item, read: updated.read } : item,
          );
          return this.unreadOnly() ? next.filter((item) => !item.read) : next;
        });
        this.busyId.set(null);
      },
      error: (err: unknown) => {
        this.busyId.set(null);
        this.actionError.set(this.toErrorMessage(err, "Impossible de marquer l'alerte comme lue."));
      },
    });
  }

  protected markAllRead(): void {
    this.markingAll.set(true);
    this.actionError.set(null);
    this.alertService.markAllRead().subscribe({
      next: () => {
        this.alerts.update((list) => {
          const next = list.map((item) => ({ ...item, read: true }));
          return this.unreadOnly() ? [] : next;
        });
        this.markingAll.set(false);
      },
      error: (err: unknown) => {
        this.markingAll.set(false);
        this.actionError.set(this.toErrorMessage(err, 'Impossible de marquer toutes les alertes.'));
      },
    });
  }

  protected relaunch(alert: AlertItem): void {
    if (!alert.origin || !alert.destination) {
      return;
    }
    const params = buildSearchQueryParams({
      mode: 'fixed',
      origin: alert.origin,
      destination: alert.destination,
      departureDate: alert.departureDate,
      returnDate: alert.returnDate,
    });
    void this.router.navigate(['/'], { queryParams: params });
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
