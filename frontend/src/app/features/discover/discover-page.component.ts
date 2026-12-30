import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Subscription } from 'rxjs';
import { I18nService } from '../../i18n/i18n.service';
import { DiscoverDestinationOption, DiscoverRequest, DiscoverResponse } from '../../models/discover.model';
import { TransportMode, TripSortMode } from '../../models/trip-compare.model';
import { DiscoverService } from '../../services/discover.service';
import {
  extractPlaceCode,
  formatDuration,
  formatPlaceLabel,
  formatPrice,
} from '../flight-search/flight-format.utils';
import {
  addDaysIso,
  iataCodeValidator,
  nonBlankValidator,
  todayUtcIso,
} from '../flight-search/flight-search.validators';

type ViewStatus = 'idle' | 'loading' | 'error' | 'success';

function discoverDateRangeValidator(): ValidatorFn {
  return (group: AbstractControl): ValidationErrors | null => {
    const departureDate = (group.get('departureDate')?.value as string | null)?.trim() ?? '';
    const returnDate = (group.get('returnDate')?.value as string | null)?.trim() ?? '';
    const errors: ValidationErrors = {};
    if (departureDate && departureDate < todayUtcIso()) {
      errors['departureInPast'] = true;
    }
    if (departureDate && returnDate && returnDate < departureDate) {
      errors['returnBeforeDeparture'] = true;
    }
    return Object.keys(errors).length > 0 ? errors : null;
  };
}

@Component({
  selector: 'app-discover-page',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <section class="discover-page">
      <header class="page-head">
        <h1>{{ i18n.t('discover.title') }}</h1>
        <p>{{ i18n.t('discover.subtitle') }}</p>
      </header>

      <form class="discover-form" [formGroup]="form" (ngSubmit)="onSubmit()" novalidate>
        <div class="modes-row" role="group" [attr.aria-label]="i18n.t('search.modesAria')">
          <button
            type="button"
            class="mode-pill"
            [class.active]="form.controls.includeFlight.value"
            [attr.aria-pressed]="form.controls.includeFlight.value"
            (click)="toggleControl('includeFlight')"
          >
            {{ i18n.t('search.modeFlight') }}
          </button>
          <button
            type="button"
            class="mode-pill train"
            [class.active]="form.controls.includeTrain.value"
            [attr.aria-pressed]="form.controls.includeTrain.value"
            (click)="toggleControl('includeTrain')"
          >
            {{ i18n.t('search.modeTrain') }}
          </button>
          <button
            type="button"
            class="mode-pill bus"
            [class.active]="form.controls.includeBus.value"
            [attr.aria-pressed]="form.controls.includeBus.value"
            (click)="toggleControl('includeBus')"
          >
            {{ i18n.t('search.modeBus') }}
          </button>
          <button
            type="button"
            class="mode-pill stay"
            [class.active]="form.controls.includeStay.value"
            [attr.aria-pressed]="form.controls.includeStay.value"
            (click)="toggleControl('includeStay')"
          >
            {{ i18n.t('search.modeStay') }}
          </button>
        </div>

        @if (modeError()) {
          <p class="field-error" role="alert">{{ i18n.t('search.modeError') }}</p>
        }

        <div class="fields-grid">
          <label class="field">
            <span>{{ i18n.t('search.origin') }}</span>
            <input
              type="text"
              formControlName="origin"
              [placeholder]="i18n.t('search.originPlaceholder')"
              autocomplete="off"
            />
            @if (submitted() && form.controls.origin.invalid) {
              <small class="field-error">{{ i18n.t('search.placeError') }}</small>
            }
          </label>

          <label class="field">
            <span>{{ i18n.t('search.departureDate') }}</span>
            <input type="date" formControlName="departureDate" />
            @if (submitted() && form.controls.departureDate.hasError('required')) {
              <small class="field-error">{{ i18n.t('search.departureRequired') }}</small>
            } @else if (submitted() && form.hasError('departureInPast')) {
              <small class="field-error">{{ i18n.t('search.departurePast') }}</small>
            }
          </label>

          <label class="field">
            <span>{{ i18n.t('search.returnDate') }}</span>
            <input type="date" formControlName="returnDate" />
            @if (submitted() && form.hasError('returnBeforeDeparture')) {
              <small class="field-error">{{ i18n.t('search.returnBeforeDep') }}</small>
            }
          </label>

          <label class="field">
            <span>{{ i18n.t('search.passengers') }}</span>
            <input type="number" min="1" max="9" formControlName="passengers" />
            @if (submitted() && form.controls.passengers.invalid) {
              <small class="field-error">{{ i18n.t('search.passengersError') }}</small>
            }
          </label>

          <label class="field">
            <span>{{ i18n.t('search.maxBudget') }}</span>
            <input type="number" min="1" step="10" formControlName="maxBudget" />
            @if (submitted() && form.controls.maxBudget.invalid) {
              <small class="field-error">{{ i18n.t('search.budgetError') }}</small>
            }
          </label>

          <label class="field">
            <span>{{ i18n.t('search.sortBy') }}</span>
            <select formControlName="sortBy">
              <option value="CHEAPEST">{{ i18n.t('search.sortCheapest') }}</option>
              <option value="BALANCED">{{ i18n.t('search.sortBalanced') }}</option>
              <option value="FASTEST">{{ i18n.t('search.sortFastest') }}</option>
              <option value="GREEN">{{ i18n.t('search.sortGreen') }}</option>
            </select>
          </label>
        </div>

        <div class="submit-row">
          <button type="submit" class="tm-btn tm-btn-primary" [disabled]="status() === 'loading'">
            {{ status() === 'loading' ? i18n.t('discover.loading') : i18n.t('discover.submit') }}
          </button>
        </div>
      </form>

      @if (status() === 'loading') {
        <div class="tm-state-card" aria-live="polite">
          <div class="tm-spinner"></div>
          <p>{{ i18n.t('discover.loading') }}</p>
        </div>
      } @else if (status() === 'error') {
        <div class="tm-state-card state-error" role="alert">
          <h2>{{ i18n.t('discover.errorTitle') }}</h2>
          @if (errorMessage()) {
            <p>{{ errorMessage() }}</p>
          }
          <button type="button" class="tm-btn tm-btn-secondary" (click)="onSubmit()">
            {{ i18n.t('common.retry') }}
          </button>
        </div>
      } @else if (status() === 'success' && response(); as res) {
        <div class="results-summary" aria-live="polite">
          {{
            i18n.t('discover.summary', {
              matched: res.matchedDestinations,
              evaluated: res.evaluatedDestinations,
            })
          }}
        </div>

        @if (res.destinations.length === 0) {
          <div class="tm-state-card state-budget">
            <h2>{{ i18n.t('discover.emptyTitle') }}</h2>
            <p>{{ i18n.t('discover.emptyText') }}</p>
          </div>
        } @else {
          <div class="cards-grid">
            @for (dest of res.destinations; track dest.destinationCode) {
              <article class="dest-card">
                <div class="card-top">
                  <div>
                    <h2 class="dest-name">{{ formatPlace(dest.destinationCode) }}</h2>
                    <span class="dest-meta">{{ dest.countryCode }} · {{ dest.carrierName }}</span>
                  </div>
                  <span class="mode-badge" [class]="dest.bestMode.toLowerCase()">
                    {{ modeLabel(dest.bestMode) }}
                  </span>
                </div>

                <div class="card-price">{{ formatMoney(dest.totalTripPrice, dest.currency) }}</div>

                <div class="card-stats">
                  <span>{{ formatDur(dest.totalDurationMinutes) }}</span>
                  <span>·</span>
                  <span>{{ stopsText(dest.stops) }}</span>
                  <span>·</span>
                  <span class="co2-pill">
                    {{ i18n.t('compare.co2Badge', { co2: dest.estimatedCo2Kg.toFixed(1) }) }}
                  </span>
                </div>

                <a
                  class="tm-btn tm-btn-secondary card-cta"
                  routerLink="/search"
                  [queryParams]="routeQueryParams(dest)"
                >
                  {{ i18n.t('discover.exploreRoute') }}
                </a>
              </article>
            }
          </div>
        }
      }
    </section>
  `,
  styles: `
    .discover-page {
      max-width: 1120px;
      margin: 0 auto;
      padding: 1.5rem 1rem 3rem;
    }
    .page-head {
      margin-bottom: 1.25rem;
      h1 { margin: 0 0 0.3rem; font-size: 1.65rem; }
      p { margin: 0; color: var(--tm-text-muted); }
    }
    .discover-form {
      background: var(--tm-surface);
      border: 1px solid var(--tm-border);
      border-radius: var(--tm-radius);
      padding: 1.15rem 1.25rem;
      box-shadow: var(--tm-shadow-sm);
    }
    .modes-row {
      display: flex;
      flex-wrap: wrap;
      gap: 0.45rem;
      margin-bottom: 0.9rem;
    }
    .fields-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
      gap: 0.75rem;
    }
    .field {
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
      font-size: 0.82rem;
      font-weight: 600;
      color: var(--tm-text-muted);
      input, select {
        padding: 0.5rem 0.65rem;
        border: 1px solid var(--tm-border);
        border-radius: 0.6rem;
        background: var(--tm-surface);
        color: var(--tm-text);
        font-weight: 500;
      }
    }
    .field-error {
      margin: 0.25rem 0 0;
      color: var(--tm-error-text);
      font-size: 0.76rem;
      font-weight: 500;
    }
    .submit-row {
      margin-top: 1rem;
      display: flex;
      justify-content: flex-end;
    }
    .results-summary {
      margin: 1.25rem 0 0.75rem;
      font-size: 0.92rem;
      font-weight: 600;
      color: var(--tm-text-muted);
    }
    .cards-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
      gap: 1rem;
    }
    .dest-card {
      display: flex;
      flex-direction: column;
      gap: 0.7rem;
      padding: 1.1rem;
      border-radius: var(--tm-radius);
      background: var(--tm-surface);
      border: 1px solid var(--tm-border);
      box-shadow: var(--tm-shadow-sm);
    }
    .card-top {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 0.5rem;
    }
    .dest-name {
      margin: 0;
      font-size: 1.05rem;
    }
    .dest-meta {
      font-size: 0.8rem;
      color: var(--tm-text-muted);
    }
    .mode-badge {
      padding: 0.2rem 0.55rem;
      border-radius: 999px;
      font-size: 0.72rem;
      font-weight: 700;
      background: var(--tm-sky-soft);
      color: var(--tm-sky-text);
      white-space: nowrap;
      &.train { background: var(--tm-sage-soft); color: var(--tm-sage-text); }
      &.bus { background: var(--tm-accent-soft); color: var(--tm-accent); }
    }
    .card-price {
      font-size: 1.45rem;
      font-weight: 800;
      color: var(--tm-primary-dark);
    }
    .card-stats {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.35rem;
      font-size: 0.8rem;
      color: var(--tm-text-muted);
    }
    .co2-pill {
      color: var(--tm-sage-text);
      font-weight: 600;
    }
    .card-cta {
      margin-top: auto;
      width: 100%;
      font-size: 0.86rem;
      padding: 0.5rem 1rem;
    }
  `,
})
export class DiscoverPageComponent {
  protected readonly i18n = inject(I18nService);
  private readonly fb = inject(FormBuilder);
  private readonly discoverService = inject(DiscoverService);
  private readonly destroyRef = inject(DestroyRef);

  private activeSubscription: Subscription | null = null;

  protected readonly status = signal<ViewStatus>('idle');
  protected readonly response = signal<DiscoverResponse | null>(null);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly submitted = signal(false);
  protected readonly modeError = signal(false);

  protected readonly form = this.fb.nonNullable.group(
    {
      origin: ['PAR', [Validators.required, nonBlankValidator(), iataCodeValidator()]],
      departureDate: [addDaysIso(14), [Validators.required]],
      returnDate: [addDaysIso(18)],
      passengers: [1, [Validators.required, Validators.min(1), Validators.max(9)]],
      maxBudget: [250, [Validators.required, Validators.min(1)]],
      includeFlight: [true],
      includeTrain: [true],
      includeBus: [true],
      includeStay: [false],
      sortBy: ['CHEAPEST' as TripSortMode],
    },
    { validators: [discoverDateRangeValidator()] },
  );

  constructor() {
    this.destroyRef.onDestroy(() => this.activeSubscription?.unsubscribe());
  }

  protected toggleControl(key: 'includeFlight' | 'includeTrain' | 'includeBus' | 'includeStay'): void {
    const control = this.form.controls[key];
    control.setValue(!control.value);
    if (key !== 'includeStay') {
      this.modeError.set(this.selectedModes().length === 0);
    }
  }

  protected onSubmit(): void {
    this.submitted.set(true);
    const modes = this.selectedModes();
    this.modeError.set(modes.length === 0);
    if (this.form.invalid || modes.length === 0) {
      return;
    }

    const raw = this.form.getRawValue();
    const request: DiscoverRequest = {
      origin: extractPlaceCode(raw.origin),
      departureDate: raw.departureDate.trim(),
      returnDate: raw.returnDate.trim() || null,
      passengers: Number(raw.passengers),
      maxBudget: Number(raw.maxBudget),
      includeModes: modes,
      includeStay: raw.includeStay,
      sortBy: raw.sortBy,
    };

    this.activeSubscription?.unsubscribe();
    this.status.set('loading');
    this.errorMessage.set(null);

    this.activeSubscription = this.discoverService.discover(request).subscribe({
      next: (res) => {
        this.response.set(res);
        this.status.set('success');
      },
      error: (err: unknown) => {
        const message =
          err instanceof HttpErrorResponse && typeof err.error?.message === 'string'
            ? err.error.message
            : null;
        this.errorMessage.set(message);
        this.status.set('error');
      },
    });
  }

  protected formatPlace(code: string): string {
    return formatPlaceLabel(code, this.i18n.locale());
  }

  protected formatMoney(amount: number, currency: string): string {
    return formatPrice(amount, currency, this.i18n.locale());
  }

  protected formatDur(minutes: number): string {
    return formatDuration(minutes);
  }

  protected modeLabel(mode: TransportMode): string {
    switch (mode) {
      case 'TRAIN':
        return this.i18n.t('compare.modeTrain');
      case 'BUS':
        return this.i18n.t('compare.modeBus');
      default:
        return this.i18n.t('compare.modeFlight');
    }
  }

  protected stopsText(stops: number): string {
    if (stops <= 0) {
      return this.i18n.t('common.direct');
    }
    return stops === 1
      ? this.i18n.t('common.stopOne')
      : this.i18n.t('common.stopsMany', { count: stops });
  }

  protected routeQueryParams(dest: DiscoverDestinationOption): Record<string, string | number> {
    const res = this.response();
    const raw = this.form.getRawValue();
    const params: Record<string, string | number> = {
      mode: 'fixed',
      origin: res?.origin ?? extractPlaceCode(raw.origin),
      destination: dest.destinationCode,
      departureDate: res?.departureDate ?? raw.departureDate,
      passengers: raw.passengers,
      maxBudget: res?.maxBudget ?? raw.maxBudget,
    };
    const returnDate = res?.returnDate ?? (raw.returnDate.trim() || null);
    if (returnDate) {
      params['returnDate'] = returnDate;
    }
    return params;
  }

  private selectedModes(): TransportMode[] {
    const raw = this.form.getRawValue();
    const modes: TransportMode[] = [];
    if (raw.includeFlight) {
      modes.push('FLIGHT');
    }
    if (raw.includeTrain) {
      modes.push('TRAIN');
    }
    if (raw.includeBus) {
      modes.push('BUS');
    }
    return modes;
  }
}
