import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Subscription } from 'rxjs';
import {
  ApiError,
  CabinClass,
  FlightSearchRequest,
  FlightSearchResponse,
} from '../../models/flight-search.model';
import { FlightSearchService } from '../../services/flight-search.service';
import {
  formatDuration,
  formatPrice,
  formatShortDate,
  formatTime,
  stopsLabel,
} from './flight-format.utils';
import { FlightOfferDetailComponent } from './flight-offer-detail.component';
import {
  addDaysIso,
  flightSearchCrossFieldValidator,
  iataCodeValidator,
  todayUtcIso,
} from './flight-search.validators';

type SearchStatus = 'idle' | 'loading' | 'success' | 'error';

interface QuickRoutePreset {
  readonly label: string;
  readonly origin: string;
  readonly destination: string;
  readonly maxBudget: number | null;
}

@Component({
  selector: 'app-flight-search-page',
  imports: [ReactiveFormsModule, FlightOfferDetailComponent],
  templateUrl: './flight-search-page.component.html',
  styleUrl: './flight-search-page.component.scss',
})
export class FlightSearchPageComponent {
  private readonly fb = inject(FormBuilder);
  private readonly flightSearchService = inject(FlightSearchService);
  private readonly destroyRef = inject(DestroyRef);

  private activeSubscription: Subscription | null = null;

  protected readonly minDate = todayUtcIso();

  protected readonly presets: readonly QuickRoutePreset[] = [
    { label: 'CDG → LIS (Nominal)', origin: 'CDG', destination: 'LIS', maxBudget: 260 },
    { label: 'LHR → DXB (Escales)', origin: 'LHR', destination: 'DXB', maxBudget: null },
    { label: 'PVD → RAI (0 vol)', origin: 'PVD', destination: 'RAI', maxBudget: null },
    { label: 'STN → LHR (Timeout 504)', origin: 'STN', destination: 'LHR', maxBudget: null },
  ];

  protected readonly cabinOptions: readonly { value: CabinClass; label: string }[] = [
    { value: 'ECONOMY', label: 'Économique' },
    { value: 'PREMIUM_ECONOMY', label: 'Premium Éco' },
    { value: 'BUSINESS', label: 'Affaires' },
    { value: 'FIRST', label: 'Première' },
  ];

  protected readonly form = this.fb.group(
    {
      origin: this.fb.nonNullable.control('CDG', [Validators.required, iataCodeValidator()]),
      destination: this.fb.nonNullable.control('LIS', [Validators.required, iataCodeValidator()]),
      departureDate: this.fb.nonNullable.control(addDaysIso(14), [Validators.required]),
      returnDate: this.fb.control<string | null>(addDaysIso(19)),
      passengers: this.fb.nonNullable.control(1, [
        Validators.required,
        Validators.min(1),
        Validators.max(9),
      ]),
      maxBudget: this.fb.control<number | null>(260, [Validators.min(0.01)]),
      cabinClass: this.fb.nonNullable.control<CabinClass>('ECONOMY'),
      maxStops: this.fb.control<number | null>(null),
    },
    { validators: [flightSearchCrossFieldValidator()] },
  );

  protected readonly status = signal<SearchStatus>('idle');
  protected readonly response = signal<FlightSearchResponse | null>(null);
  protected readonly selectedOfferId = signal<string | null>(null);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly apiFieldErrors = signal<Record<string, string>>({});

  protected readonly selectedOffer = computed(() => {
    const id = this.selectedOfferId();
    const offers = this.response()?.offers ?? [];
    return id ? (offers.find((offer) => offer.id === id) ?? null) : null;
  });

  protected readonly apiFieldErrorEntries = computed(() => Object.entries(this.apiFieldErrors()));

  protected readonly isFilteredOutByBudget = computed(() => {
    const current = this.response();
    return current !== null && current.offers.length === 0 && current.meta.filteredOutByBudget > 0;
  });

  protected readonly formatDuration = formatDuration;
  protected readonly formatPrice = formatPrice;
  protected readonly formatShortDate = formatShortDate;
  protected readonly formatTime = formatTime;
  protected readonly stopsLabel = stopsLabel;

  constructor() {
    this.destroyRef.onDestroy(() => this.activeSubscription?.unsubscribe());
  }

  protected onSubmit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }

    const raw = this.form.getRawValue();
    const payload: FlightSearchRequest = {
      origin: raw.origin.trim().toUpperCase(),
      destination: raw.destination.trim().toUpperCase(),
      departureDate: raw.departureDate,
      returnDate: raw.returnDate?.trim() ? raw.returnDate.trim() : null,
      passengers: Number(raw.passengers),
      maxBudget: raw.maxBudget !== null && raw.maxBudget !== undefined ? Number(raw.maxBudget) : null,
      cabinClass: raw.cabinClass,
      maxStops: raw.maxStops !== null && raw.maxStops !== undefined ? Number(raw.maxStops) : null,
    };

    this.activeSubscription?.unsubscribe();
    this.status.set('loading');
    this.errorMessage.set(null);
    this.apiFieldErrors.set({});
    this.selectedOfferId.set(null);

    this.activeSubscription = this.flightSearchService.search(payload).subscribe({
      next: (result) => {
        this.response.set(result);
        this.status.set('success');
      },
      error: (err: unknown) => {
        this.handleHttpError(err);
      },
    });
  }

  protected swapAirports(): void {
    const origin = this.form.controls.origin.value;
    const destination = this.form.controls.destination.value;
    this.form.patchValue({ origin: destination, destination: origin });
  }

  protected applyPreset(preset: QuickRoutePreset): void {
    this.form.patchValue({
      origin: preset.origin,
      destination: preset.destination,
      maxBudget: preset.maxBudget,
    });
    this.onSubmit();
  }

  protected raiseBudgetToCheapest(): void {
    const cheapest = this.response()?.meta.cheapestAvailablePrice;
    if (cheapest === null || cheapest === undefined) {
      return;
    }
    this.form.controls.maxBudget.setValue(Math.ceil(cheapest));
    this.onSubmit();
  }

  protected openOfferDetail(offerId: string): void {
    this.selectedOfferId.set(offerId);
  }

  protected closeOfferDetail(): void {
    this.selectedOfferId.set(null);
  }

  private handleHttpError(err: unknown): void {
    this.status.set('error');
    this.response.set(null);

    if (err instanceof HttpErrorResponse) {
      if (err.status === 0) {
        this.errorMessage.set(
          'Impossible de joindre le serveur TripMint. Vérifiez que le back-end tourne sur le port 8080.',
        );
        return;
      }

      const apiError = err.error as Partial<ApiError> | null;
      if (apiError?.message) {
        this.errorMessage.set(this.translateApiErrorMessage(err.status, apiError.message));
        this.apiFieldErrors.set(apiError.fieldErrors ?? {});
        return;
      }
    }

    this.errorMessage.set('Une erreur inattendue est survenue lors de la recherche de vols.');
  }

  private translateApiErrorMessage(status: number, fallback: string): string {
    if (status === 504) {
      return 'Le fournisseur de vols a mis trop de temps à répondre (504). Veuillez réessayer.';
    }
    if (status === 502) {
      return 'Le fournisseur de vols est temporairement indisponible (502). Veuillez réessayer.';
    }
    if (status === 400) {
      return 'Certains critères de recherche sont invalides (400).';
    }
    return fallback;
  }
}
