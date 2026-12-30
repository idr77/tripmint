import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, DestroyRef, inject, isDevMode, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, ParamMap } from '@angular/router';
import {
  catchError,
  debounceTime,
  distinctUntilChanged,
  of,
  startWith,
  Subject,
  Subscription,
  switchMap,
} from 'rxjs';
import { AirportSuggestion, PlaceSuggestion, PlaceType } from '../../models/airport.model';
import {
  ApiError,
  CabinClass,
  FlexibleDateSlotOffer,
  FlexibleFlightSearchRequest,
  FlexibleFlightSearchResponse,
  FlightOffer,
  FlightSearchRequest,
  FlightSearchResponse,
  SearchMode,
} from '../../models/flight-search.model';
import { PriceTrendResponse } from '../../models/pricing.model';
import { SavedSearchRequest } from '../../models/saved-search.model';
import {
  FlexibleTripCompareResponse,
  FlexibleTripCompareSlot,
} from '../../models/flexible-compare.model';
import {
  StayTier,
  StayType,
  TransportMode,
  TripCompareResponse,
  TripSortMode,
} from '../../models/trip-compare.model';
import { AirportService } from '../../services/airport.service';
import { FlightSearchService } from '../../services/flight-search.service';
import { PricingService } from '../../services/pricing.service';
import { TripCompareService } from '../../services/trip-compare.service';
import { I18nService } from '../../i18n/i18n.service';
import {
  extractPlaceCode,
  formatDuration,
  formatPlaceLabel,
  formatPrice,
  formatShortDate,
  formatTime,
  registerPlaceName,
  stopsLabel,
} from './flight-format.utils';
import { FlexibleCompareResultsComponent } from './flexible-compare-results.component';
import { FlightOfferDetailComponent } from './flight-offer-detail.component';
import {
  addDaysIso,
  computeFlexibleSlotPreview,
  flexibleSearchCrossFieldValidator,
  flightSearchCrossFieldValidator,
  iataCodeValidator,
  MAX_FLEXIBLE_SLOTS,
  todayUtcIso,
} from './flight-search.validators';
import { FollowSearchPanelComponent } from './follow-search-panel.component';
import {
  computeHiddenCosts,
  DEFAULT_HIDDEN_COSTS,
  hasAnyHiddenCost,
  HiddenCostsConfig,
} from './hidden-costs.utils';
import { HiddenCostsBarComponent } from './hidden-costs-bar.component';
import { PriceTrendBadgeComponent } from './price-trend-badge.component';
import { buildSearchQueryParams } from './search-query-params';
import { TripCompareResultsComponent } from './trip-compare-results.component';

type SearchStatus = 'idle' | 'loading' | 'success' | 'error';
type PlaceField = 'origin' | 'destination' | 'altOrigin' | 'flexOrigin' | 'flexDestination';

interface QuickRoutePreset {
  readonly label: string;
  readonly origin: string;
  readonly destination: string;
  readonly maxBudget: number | null;
  readonly multimodal?: boolean;
}

interface CityCodeSuggestion {
  readonly code: string;
  readonly label: string;
}

@Component({
  selector: 'app-flight-search-page',
  imports: [
    ReactiveFormsModule,
    FlexibleCompareResultsComponent,
    FlightOfferDetailComponent,
    FollowSearchPanelComponent,
    HiddenCostsBarComponent,
    PriceTrendBadgeComponent,
    TripCompareResultsComponent,
  ],
  templateUrl: './flight-search-page.component.html',
  styleUrl: './flight-search-page.component.scss',
})
export class FlightSearchPageComponent {
  private readonly fb = inject(FormBuilder);
  private readonly airportService = inject(AirportService);
  private readonly flightSearchService = inject(FlightSearchService);
  private readonly tripCompareService = inject(TripCompareService);
  private readonly pricingService = inject(PricingService);
  protected readonly i18n = inject(I18nService);
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);

  private activeSubscription: Subscription | null = null;
  private trendSubscription: Subscription | null = null;
  private lastAppliedQueryParams: string | null = null;
  private readonly placeQuery$ = new Subject<{ field: PlaceField; query: string }>();

  protected readonly minDate = todayUtcIso();
  protected readonly maxFlexibleSlots = MAX_FLEXIBLE_SLOTS;
  protected readonly pageSize = 10;
  protected readonly testToolsAvailable = signal(isDevMode());
  protected readonly testToolsOpen = signal(false);
  protected readonly currentPage = signal(1);

  protected readonly cityCodeSuggestions: readonly CityCodeSuggestion[] = [
    { code: 'PAR', label: 'PAR — Paris (tous)' },
    { code: 'LON', label: 'LON — Londres (tous)' },
    { code: 'NYC', label: 'NYC — New York (tous)' },
  ];

  protected readonly originSuggestions = signal<readonly AirportSuggestion[]>([]);
  protected readonly destinationSuggestions = signal<readonly AirportSuggestion[]>([]);
  protected readonly activePlaceField = signal<PlaceField | null>(null);
  protected readonly placeSuggestions = signal<readonly PlaceSuggestion[]>([]);

  protected readonly presets: readonly QuickRoutePreset[] = [
    { label: 'PAR → LON (Multi-modal)', origin: 'PAR', destination: 'LON', maxBudget: null, multimodal: true },
    { label: 'PAR → LIS (Multi-aéroports)', origin: 'PAR', destination: 'LIS', maxBudget: 220 },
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
      origin: this.fb.nonNullable.control('', [Validators.required, iataCodeValidator()]),
      alternativeOrigins: this.fb.nonNullable.control(''),
      destination: this.fb.nonNullable.control('', [Validators.required, iataCodeValidator()]),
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
      includeFlight: this.fb.nonNullable.control(true),
      includeTrain: this.fb.nonNullable.control(false),
      includeBus: this.fb.nonNullable.control(false),
      includeStay: this.fb.nonNullable.control(false),
      stayType: this.fb.nonNullable.control<StayType>('HOTEL'),
      stayTier: this.fb.nonNullable.control<StayTier>('STANDARD'),
      sortBy: this.fb.nonNullable.control<TripSortMode>('BALANCED'),
    },
    { validators: [flightSearchCrossFieldValidator()] },
  );

  protected readonly flexibleForm = this.fb.group(
    {
      origin: this.fb.nonNullable.control('', [Validators.required, iataCodeValidator()]),
      alternativeOrigins: this.fb.nonNullable.control(''),
      destination: this.fb.nonNullable.control('', [Validators.required, iataCodeValidator()]),
      windowStartDate: this.fb.nonNullable.control(addDaysIso(14), [Validators.required]),
      windowEndDate: this.fb.nonNullable.control(addDaysIso(24), [Validators.required]),
      stayDurationDays: this.fb.control<number | null>(5, [Validators.min(1), Validators.max(30)]),
      passengers: this.fb.nonNullable.control(1, [
        Validators.required,
        Validators.min(1),
        Validators.max(9),
      ]),
      maxBudget: this.fb.control<number | null>(220, [Validators.min(0.01)]),
      cabinClass: this.fb.nonNullable.control<CabinClass>('ECONOMY'),
      maxStops: this.fb.control<number | null>(null),
      includeFlight: this.fb.nonNullable.control(true),
      includeTrain: this.fb.nonNullable.control(false),
      includeBus: this.fb.nonNullable.control(false),
      includeStay: this.fb.nonNullable.control(false),
      sortBy: this.fb.nonNullable.control<TripSortMode>('BALANCED'),
    },
    { validators: [flexibleSearchCrossFieldValidator()] },
  );

  private readonly flexibleFormValues = toSignal(
    this.flexibleForm.valueChanges.pipe(startWith(this.flexibleForm.getRawValue())),
    { initialValue: this.flexibleForm.getRawValue() },
  );

  private readonly fixedFormValues = toSignal(
    this.form.valueChanges.pipe(startWith(this.form.getRawValue())),
    { initialValue: this.form.getRawValue() },
  );

  protected readonly searchMode = signal<SearchMode>('fixed');
  protected readonly status = signal<SearchStatus>('idle');
  protected readonly response = signal<FlightSearchResponse | null>(null);
  protected readonly flexibleResponse = signal<FlexibleFlightSearchResponse | null>(null);
  protected readonly flexibleCompareResponse = signal<FlexibleTripCompareResponse | null>(null);
  protected readonly compareResponse = signal<TripCompareResponse | null>(null);
  protected readonly priceTrend = signal<PriceTrendResponse | null>(null);
  protected readonly selectedOffer = signal<FlightOffer | null>(null);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly modeSelectionError = signal(false);
  protected readonly apiFieldErrors = signal<Record<string, string>>({});
  protected readonly flightHiddenCosts = signal<HiddenCostsConfig>(DEFAULT_HIDDEN_COSTS);

  protected readonly flightIsRoundTrip = computed(() => {
    const res = this.response();
    return Boolean(res?.meta.returnDate);
  });

  protected readonly flightHiddenExtra = computed(() => {
    const res = this.response();
    if (!res) {
      return 0;
    }
    return computeHiddenCosts(
      'FLIGHT',
      res.meta.passengers,
      this.flightIsRoundTrip(),
      this.flightHiddenCosts(),
    ).totalExtra;
  });

  protected readonly filteredFixedOffers = computed(() => {
    const res = this.response();
    if (!res) {
      return { offers: [] as readonly FlightOffer[], filteredByRealisticBudget: 0 };
    }
    const extra = this.flightHiddenExtra();
    const budget = res.meta.maxBudget;
    const anyActive = hasAnyHiddenCost(this.flightHiddenCosts());
    const kept =
      anyActive && budget !== null
        ? res.offers.filter((offer) => offer.totalAmount + extra <= budget)
        : res.offers;
    return {
      offers: kept,
      filteredByRealisticBudget: res.offers.length - kept.length,
    };
  });

  protected readonly selectedTransportModes = computed<readonly TransportMode[]>(() => {
    const val = this.fixedFormValues();
    const modes: TransportMode[] = [];
    if (val.includeFlight) {
      modes.push('FLIGHT');
    }
    if (val.includeTrain) {
      modes.push('TRAIN');
    }
    if (val.includeBus) {
      modes.push('BUS');
    }
    return modes;
  });

  protected readonly isMultimodal = computed(() => {
    if (this.searchMode() !== 'fixed') {
      return false;
    }
    const val = this.fixedFormValues();
    return Boolean(val.includeTrain || val.includeBus || val.includeStay || !val.includeFlight);
  });

  protected readonly isFlexibleMultimodal = computed(() => {
    if (this.searchMode() !== 'flexible') {
      return false;
    }
    const val = this.flexibleFormValues();
    return Boolean(val.includeTrain || val.includeBus || val.includeStay || !val.includeFlight);
  });

  protected readonly selectedFlexibleModes = computed<readonly TransportMode[]>(() => {
    const val = this.flexibleFormValues();
    const modes: TransportMode[] = [];
    if (val.includeFlight) {
      modes.push('FLIGHT');
    }
    if (val.includeTrain) {
      modes.push('TRAIN');
    }
    if (val.includeBus) {
      modes.push('BUS');
    }
    return modes;
  });

  protected readonly slotPreview = computed(() => {
    const val = this.flexibleFormValues();
    return computeFlexibleSlotPreview(
      val.windowStartDate,
      val.windowEndDate,
      val.stayDurationDays ?? null,
    );
  });

  protected readonly apiFieldErrorEntries = computed(() => Object.entries(this.apiFieldErrors()));

  protected readonly isFilteredOutByBudget = computed(() => {
    if (this.searchMode() === 'flexible') {
      const current = this.flexibleResponse();
      return current !== null && current.slots.length === 0 && current.meta.filteredOutByBudget > 0;
    }
    const current = this.response();
    return current !== null && current.offers.length === 0 && current.meta.filteredOutByBudget > 0;
  });

  protected readonly loadingSlotCount = computed(() => this.slotPreview()?.count ?? 0);

  protected readonly hasFlightResults = computed(() => {
    if (this.searchMode() === 'flexible') {
      return (this.flexibleResponse()?.slots.length ?? 0) > 0;
    }
    if (this.compareResponse() !== null) {
      return false;
    }
    return (this.response()?.offers.length ?? 0) > 0;
  });

  protected readonly followBaseRequest = computed<Omit<SavedSearchRequest, 'label' | 'targetPrice'>>(
    () => {
      if (this.searchMode() === 'flexible') {
        const raw = this.flexibleFormValues();
        return {
          searchMode: 'FLEXIBLE',
          origin: extractPlaceCode(raw.origin),
          destination: extractPlaceCode(raw.destination),
          windowStartDate: raw.windowStartDate,
          windowEndDate: raw.windowEndDate,
          stayDurationDays: raw.stayDurationDays ?? null,
          passengers: Number(raw.passengers),
          cabinClass: raw.cabinClass,
          maxStops: raw.maxStops,
        };
      }
      const raw = this.fixedFormValues();
      return {
        searchMode: 'FIXED',
        origin: extractPlaceCode(raw.origin),
        destination: extractPlaceCode(raw.destination),
        departureDate: raw.departureDate,
        returnDate: raw.returnDate?.trim() ? raw.returnDate.trim() : null,
        passengers: Number(raw.passengers),
        cabinClass: raw.cabinClass,
        maxStops: raw.maxStops,
      };
    },
  );

  protected readonly followRouteLabel = computed(() => {
    const base = this.followBaseRequest();
    return `${base.origin} → ${base.destination}`;
  });

  protected readonly followQueryParams = computed<Record<string, string>>(() => {
    const base = this.followBaseRequest();
    const maxBudget =
      base.searchMode === 'FLEXIBLE'
        ? this.flexibleFormValues().maxBudget
        : this.fixedFormValues().maxBudget;
    return buildSearchQueryParams({
      mode: base.searchMode === 'FLEXIBLE' ? 'flexible' : 'fixed',
      origin: base.origin,
      destination: base.destination,
      departureDate: base.departureDate,
      returnDate: base.returnDate,
      windowStartDate: base.windowStartDate,
      windowEndDate: base.windowEndDate,
      stayDurationDays: base.stayDurationDays,
      passengers: base.passengers,
      maxBudget,
      cabinClass: base.cabinClass,
      maxStops: base.maxStops,
    });
  });

  protected readonly totalPages = computed(() =>
    Math.max(1, Math.ceil(this.filteredFixedOffers().offers.length / this.pageSize)),
  );

  protected readonly pagedOffers = computed(() => {
    const offers = this.filteredFixedOffers().offers;
    const start = (this.currentPage() - 1) * this.pageSize;
    return offers.slice(start, start + this.pageSize);
  });

  protected onFlightHiddenCostsChange(next: HiddenCostsConfig): void {
    this.flightHiddenCosts.set(next);
    this.currentPage.set(1);
  }

  protected readonly formatDuration = formatDuration;
  protected readonly formatPlaceLabel = formatPlaceLabel;
  protected readonly formatPrice = formatPrice;
  protected readonly formatShortDate = formatShortDate;
  protected readonly formatTime = formatTime;
  protected readonly stopsLabel = stopsLabel;

  constructor() {
    this.placeQuery$
      .pipe(
        debounceTime(200),
        distinctUntilChanged((a, b) => a.field === b.field && a.query === b.query),
        switchMap(({ query }) =>
          query.length < 2
            ? of([] as PlaceSuggestion[])
            : this.airportService
                .searchPlaces(query)
                .pipe(catchError(() => of([] as PlaceSuggestion[]))),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((suggestions) => this.placeSuggestions.set(suggestions));
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const key = this.serializeQueryParams(params);
      if (key === this.lastAppliedQueryParams) {
        return;
      }
      this.lastAppliedQueryParams = key;
      this.applyQueryParams(params);
    });
    this.destroyRef.onDestroy(() => {
      this.activeSubscription?.unsubscribe();
      this.trendSubscription?.unsubscribe();
    });
  }

  private bindAirportAutocomplete(
    control: { valueChanges: import('rxjs').Observable<string> },
    target: ReturnType<typeof signal<readonly AirportSuggestion[]>>,
  ): void {
    control.valueChanges
      .pipe(
        debounceTime(250),
        distinctUntilChanged(),
        switchMap((query) =>
          this.airportService.searchAirports(query ?? '').pipe(catchError(() => of([]))),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((suggestions) => target.set(suggestions));
  }

  protected switchMode(mode: SearchMode): void {
    if (this.searchMode() === mode) {
      return;
    }
    this.syncSharedCriteria(this.searchMode(), mode);
    this.activeSubscription?.unsubscribe();
    this.trendSubscription?.unsubscribe();
    this.searchMode.set(mode);
    this.status.set('idle');
    this.compareResponse.set(null);
    this.priceTrend.set(null);
    this.errorMessage.set(null);
    this.modeSelectionError.set(false);
    this.apiFieldErrors.set({});
    this.selectedOffer.set(null);
  }

  protected toggleTestTools(): void {
    this.testToolsOpen.update((open) => !open);
  }

  protected goToPage(page: number): void {
    const clamped = Math.min(Math.max(1, page), this.totalPages());
    this.currentPage.set(clamped);
  }

  protected toggleFlexibleControl(
    controlName: 'includeFlight' | 'includeTrain' | 'includeBus' | 'includeStay',
  ): void {
    const ctrl = this.flexibleForm.controls[controlName];
    ctrl.setValue(!ctrl.value);
    this.modeSelectionError.set(false);
  }

  protected formatOriginList(codes: readonly string[] | undefined): string {
    return (codes ?? []).map((code) => formatPlaceLabel(code, this.i18n.locale())).join(', ');
  }

  protected viewAllOptionsForFlexibleCompareSlot(slot: FlexibleTripCompareSlot): void {
    const flexMeta = this.flexibleCompareResponse()?.meta;
    const rawFlex = this.flexibleForm.getRawValue();
    this.form.patchValue({
      origin: formatPlaceLabel(flexMeta?.origin ?? extractPlaceCode(rawFlex.origin)),
      destination: formatPlaceLabel(flexMeta?.destination ?? extractPlaceCode(rawFlex.destination)),
      alternativeOrigins: rawFlex.alternativeOrigins,
      departureDate: slot.departureDate,
      returnDate: slot.returnDate,
      passengers: flexMeta?.passengers ?? rawFlex.passengers,
      maxBudget: flexMeta ? flexMeta.maxBudget : rawFlex.maxBudget,
      includeFlight: rawFlex.includeFlight,
      includeTrain: rawFlex.includeTrain,
      includeBus: rawFlex.includeBus,
      includeStay: rawFlex.includeStay,
      sortBy: rawFlex.sortBy,
    });
    this.searchMode.set('fixed');
    this.submitMultimodal();
  }

  protected toggleControl(
    controlName: 'includeFlight' | 'includeTrain' | 'includeBus' | 'includeStay',
  ): void {
    const ctrl = this.form.controls[controlName];
    ctrl.setValue(!ctrl.value);
    this.modeSelectionError.set(false);
  }

  protected placeTypeLabel(type: PlaceType): string {
    switch (type) {
      case 'CITY':
        return 'Ville';
      case 'TRAIN_STATION':
        return 'Gare';
      case 'BUS_STATION':
        return 'Bus';
      default:
        return 'Aéroport';
    }
  }

  protected onPlaceInput(field: PlaceField, value: string): void {
    const token = field === 'altOrigin' ? (value.split(',').pop() ?? '').trim() : value.trim();
    this.activePlaceField.set(field);
    this.placeQuery$.next({ field, query: token });
  }

  protected selectPlace(field: PlaceField, place: PlaceSuggestion): void {
    registerPlaceName(place.code, place.cityName || place.name);
    if (field === 'altOrigin') {
      const existingCodes = this.form.controls.alternativeOrigins.value
        .split(',')
        .map((c) => extractPlaceCode(c))
        .filter((c) => /^[A-Z]{3}$/.test(c));
      if (!existingCodes.includes(place.code)) {
        existingCodes.push(place.code);
      }
      this.form.controls.alternativeOrigins.setValue(
        existingCodes.slice(0, 3).map((code) => formatPlaceLabel(code)).join(', '),
      );
    } else if (field === 'origin') {
      this.form.controls.origin.setValue(formatPlaceLabel(place.code));
      this.form.controls.origin.markAsTouched();
    } else if (field === 'destination') {
      this.form.controls.destination.setValue(formatPlaceLabel(place.code));
      this.form.controls.destination.markAsTouched();
    } else if (field === 'flexOrigin') {
      this.flexibleForm.controls.origin.setValue(formatPlaceLabel(place.code));
      this.flexibleForm.controls.origin.markAsTouched();
    } else {
      this.flexibleForm.controls.destination.setValue(formatPlaceLabel(place.code));
      this.flexibleForm.controls.destination.markAsTouched();
    }
    this.closeSuggestions();
  }

  protected closeSuggestions(): void {
    this.activePlaceField.set(null);
    this.placeSuggestions.set([]);
  }

  protected onSubmit(): void {
    if (this.searchMode() === 'flexible') {
      this.submitFlexible();
      return;
    }
    if (this.isMultimodal()) {
      this.submitMultimodal();
      return;
    }
    this.submitFixed();
  }

  protected swapAirports(): void {
    if (this.searchMode() === 'flexible') {
      const origin = this.flexibleForm.controls.origin.value;
      const destination = this.flexibleForm.controls.destination.value;
      this.flexibleForm.patchValue({ origin: destination, destination: origin });
      return;
    }
    const origin = this.form.controls.origin.value;
    const destination = this.form.controls.destination.value;
    this.form.patchValue({ origin: destination, destination: origin });
  }

  protected applyCityOrigin(code: string): void {
    const label = formatPlaceLabel(code);
    if (this.searchMode() === 'flexible') {
      this.flexibleForm.controls.origin.setValue(label);
      this.flexibleForm.controls.origin.markAsTouched();
      return;
    }
    this.form.controls.origin.setValue(label);
    this.form.controls.origin.markAsTouched();
  }

  protected applyPreset(preset: QuickRoutePreset): void {
    const originLabel = formatPlaceLabel(preset.origin);
    const destinationLabel = formatPlaceLabel(preset.destination);
    if (this.searchMode() === 'flexible' && !preset.multimodal) {
      this.flexibleForm.patchValue({
        origin: originLabel,
        destination: destinationLabel,
        maxBudget: preset.maxBudget,
      });
      this.submitFlexible();
      return;
    }
    if (preset.multimodal) {
      this.searchMode.set('fixed');
      this.form.patchValue({
        origin: originLabel,
        destination: destinationLabel,
        maxBudget: preset.maxBudget,
        includeFlight: true,
        includeTrain: true,
        includeBus: true,
        includeStay: true,
      });
      this.submitMultimodal();
      return;
    }
    this.form.patchValue({
      origin: originLabel,
      destination: destinationLabel,
      maxBudget: preset.maxBudget,
    });
    if (this.isMultimodal()) {
      this.submitMultimodal();
      return;
    }
    this.submitFixed();
  }

  protected raiseBudgetToCheapest(): void {
    if (this.searchMode() === 'flexible') {
      const cheapest = this.flexibleResponse()?.meta.cheapestAvailablePrice;
      if (cheapest === null || cheapest === undefined) {
        return;
      }
      this.flexibleForm.controls.maxBudget.setValue(Math.ceil(cheapest));
      this.submitFlexible();
      return;
    }
    const cheapest = this.response()?.meta.cheapestAvailablePrice;
    if (cheapest === null || cheapest === undefined) {
      return;
    }
    this.form.controls.maxBudget.setValue(Math.ceil(cheapest));
    this.submitFixed();
  }

  protected isNearbyFlightDate(offer: FlightOffer, requestedDate: string): boolean {
    if (!offer.slices.length || !requestedDate) {
      return false;
    }
    return offer.slices[0].departureAt.slice(0, 10) !== requestedDate.slice(0, 10);
  }

  protected openOfferDetail(offer: FlightOffer): void {
    this.selectedOffer.set(offer);
  }

  protected closeOfferDetail(): void {
    this.selectedOffer.set(null);
  }

  protected viewAllOffersForSlot(slot: FlexibleDateSlotOffer): void {
    const flexMeta = this.flexibleResponse()?.meta;
    const rawFlex = this.flexibleForm.getRawValue();
    this.form.patchValue({
      origin: formatPlaceLabel(flexMeta?.origin ?? extractPlaceCode(rawFlex.origin)),
      destination: formatPlaceLabel(flexMeta?.destination ?? extractPlaceCode(rawFlex.destination)),
      departureDate: slot.departureDate,
      returnDate: slot.returnDate,
      passengers: flexMeta?.passengers ?? rawFlex.passengers,
      maxBudget: flexMeta ? flexMeta.maxBudget : rawFlex.maxBudget,
      cabinClass: rawFlex.cabinClass,
      maxStops: rawFlex.maxStops,
      includeFlight: true,
      includeTrain: false,
      includeBus: false,
      includeStay: false,
    });
    this.searchMode.set('fixed');
    this.submitFixed();
  }

  protected totalDurationMinutes(offer: FlightOffer): number {
    return offer.slices.reduce((sum, slice) => sum + slice.durationMinutes, 0);
  }

  protected maxStopsInOffer(offer: FlightOffer): number {
    return offer.slices.reduce((max, slice) => Math.max(max, slice.stops), 0);
  }

  private serializeQueryParams(params: ParamMap): string {
    return params.keys
      .slice()
      .sort()
      .map((key) => `${key}=${params.getAll(key).join(',')}`)
      .join('&');
  }

  private applyQueryParams(params: ParamMap): void {
    if (params.get('dev') === '1' || params.get('test') === '1') {
      this.testToolsAvailable.set(true);
      this.testToolsOpen.set(true);
    }
    const mode = params.get('mode');
    if (mode === 'flexible') {
      this.resetSearchForPrefill();
      this.applyFlexibleQueryParams(params);
    } else if (mode === 'fixed' || params.has('origin') || params.has('destination')) {
      this.resetSearchForPrefill();
      this.applyFixedQueryParams(params);
    }
  }

  private resetSearchForPrefill(): void {
    this.activeSubscription?.unsubscribe();
    this.trendSubscription?.unsubscribe();
    this.status.set('idle');
    this.response.set(null);
    this.flexibleResponse.set(null);
    this.flexibleCompareResponse.set(null);
    this.compareResponse.set(null);
    this.priceTrend.set(null);
    this.errorMessage.set(null);
    this.modeSelectionError.set(false);
    this.apiFieldErrors.set({});
    this.selectedOffer.set(null);
  }

  private applyFixedQueryParams(params: ParamMap): void {
    const values = this.form.getRawValue();
    const rawPassengers = params.get('passengers');
    const rawReturnDate = params.get('returnDate');
    const rawMaxStops = params.get('maxStops');
    this.form.patchValue({
      origin: params.get('origin') ? formatPlaceLabel(params.get('origin')) : values.origin,
      destination: params.get('destination')
        ? formatPlaceLabel(params.get('destination'))
        : values.destination,
      departureDate: params.get('departureDate') ?? values.departureDate,
      returnDate: params.has('returnDate') ? rawReturnDate || null : values.returnDate,
      passengers: rawPassengers ? Number(rawPassengers) : values.passengers,
      maxBudget: this.parseOptionalNumber(params, 'maxBudget', values.maxBudget),
      cabinClass: this.asCabinClass(params.get('cabinClass')) ?? values.cabinClass,
      maxStops:
        params.has('maxStops') && rawMaxStops !== null && rawMaxStops !== ''
          ? Number(rawMaxStops)
          : values.maxStops,
    });
    this.searchMode.set('fixed');
  }

  private applyFlexibleQueryParams(params: ParamMap): void {
    const values = this.flexibleForm.getRawValue();
    const rawPassengers = params.get('passengers');
    const rawStay = params.get('stayDurationDays');
    const rawMaxStops = params.get('maxStops');
    this.flexibleForm.patchValue({
      origin: params.get('origin') ? formatPlaceLabel(params.get('origin')) : values.origin,
      destination: params.get('destination')
        ? formatPlaceLabel(params.get('destination'))
        : values.destination,
      windowStartDate: params.get('windowStartDate') ?? values.windowStartDate,
      windowEndDate: params.get('windowEndDate') ?? values.windowEndDate,
      stayDurationDays:
        params.has('stayDurationDays') && rawStay !== null && rawStay !== ''
          ? Number(rawStay)
          : values.stayDurationDays,
      passengers: rawPassengers ? Number(rawPassengers) : values.passengers,
      maxBudget: this.parseOptionalNumber(params, 'maxBudget', values.maxBudget),
      cabinClass: this.asCabinClass(params.get('cabinClass')) ?? values.cabinClass,
      maxStops:
        params.has('maxStops') && rawMaxStops !== null && rawMaxStops !== ''
          ? Number(rawMaxStops)
          : values.maxStops,
    });
    this.searchMode.set('flexible');
  }

  private parseOptionalNumber(
    params: ParamMap,
    key: string,
    fallback: number | null,
  ): number | null {
    if (!params.has(key)) {
      return fallback;
    }
    const raw = params.get(key)?.trim() ?? '';
    if (!raw) {
      return null;
    }
    const parsed = Number(raw);
    return Number.isFinite(parsed) ? parsed : fallback;
  }

  private asCabinClass(value: string | null): CabinClass | null {
    if (
      value === 'ECONOMY' ||
      value === 'PREMIUM_ECONOMY' ||
      value === 'BUSINESS' ||
      value === 'FIRST'
    ) {
      return value;
    }
    return null;
  }

  private submitMultimodal(): void {
    this.form.markAllAsTouched();
    const includeModes = this.selectedTransportModes();
    if (includeModes.length === 0) {
      this.modeSelectionError.set(true);
      return;
    }
    this.modeSelectionError.set(false);
    if (this.form.invalid) {
      return;
    }

    const raw = this.form.getRawValue();
    const alternativeOrigins = raw.alternativeOrigins
      .split(',')
      .map((c) => extractPlaceCode(c))
      .filter((c) => /^[A-Z]{3}$/.test(c));
    this.closeSuggestions();
    this.prepareLoadingState();
    this.activeSubscription = this.tripCompareService
      .compare({
        origin: extractPlaceCode(raw.origin),
        destination: extractPlaceCode(raw.destination),
        departureDate: raw.departureDate,
        returnDate: raw.returnDate?.trim() ? raw.returnDate.trim() : null,
        passengers: Number(raw.passengers),
        includeModes,
        includeStay: raw.includeStay,
        stayType: raw.stayType,
        stayTier: raw.stayTier,
        maxBudget:
          raw.maxBudget !== null && raw.maxBudget !== undefined ? Number(raw.maxBudget) : null,
        sortBy: raw.sortBy,
        alternativeOrigins: alternativeOrigins.length > 0 ? alternativeOrigins : undefined,
      })
      .subscribe({
        next: (result) => {
          this.compareResponse.set(result);
          this.status.set('success');
        },
        error: (err: unknown) => {
          this.handleHttpError(err);
        },
      });
  }

  private submitFixed(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      return;
    }

    const raw = this.form.getRawValue();
    const alternativeOrigins = this.parseAlternativeOrigins(raw.alternativeOrigins);
    const payload: FlightSearchRequest = {
      origin: extractPlaceCode(raw.origin),
      destination: extractPlaceCode(raw.destination),
      departureDate: raw.departureDate,
      returnDate: raw.returnDate?.trim() ? raw.returnDate.trim() : null,
      passengers: Number(raw.passengers),
      maxBudget:
        raw.maxBudget !== null && raw.maxBudget !== undefined ? Number(raw.maxBudget) : null,
      cabinClass: raw.cabinClass,
      maxStops: raw.maxStops !== null && raw.maxStops !== undefined ? Number(raw.maxStops) : null,
      alternativeOrigins: alternativeOrigins.length > 0 ? alternativeOrigins : undefined,
    };

    this.prepareLoadingState();
    this.activeSubscription = this.flightSearchService.search(payload).subscribe({
      next: (result) => {
        this.response.set(result);
        this.status.set('success');
        if (result.offers.length > 0) {
          this.loadPriceTrend(
            result.meta.origin,
            result.meta.destination,
            payload.cabinClass,
            result.offers[0].totalAmount,
          );
        }
      },
      error: (err: unknown) => {
        this.handleHttpError(err);
      },
    });
  }

  private parseAlternativeOrigins(raw: string): string[] {
    return raw
      .split(',')
      .map((c) => extractPlaceCode(c))
      .filter((c) => /^[A-Z]{3}$/.test(c));
  }

  private submitFlexible(): void {
    this.flexibleForm.markAllAsTouched();
    if (this.isFlexibleMultimodal()) {
      const includeModes = this.selectedFlexibleModes();
      if (includeModes.length === 0) {
        this.modeSelectionError.set(true);
        return;
      }
      this.modeSelectionError.set(false);
      if (this.flexibleForm.invalid) {
        return;
      }
      const raw = this.flexibleForm.getRawValue();
      const stay =
        raw.stayDurationDays !== null &&
        raw.stayDurationDays !== undefined &&
        `${raw.stayDurationDays}` !== ''
          ? Number(raw.stayDurationDays)
          : null;
      const alternativeOrigins = this.parseAlternativeOrigins(raw.alternativeOrigins);
      this.closeSuggestions();
      this.prepareLoadingState();
      this.activeSubscription = this.tripCompareService
        .compareFlexible({
          origin: extractPlaceCode(raw.origin),
          destination: extractPlaceCode(raw.destination),
          windowStartDate: raw.windowStartDate,
          windowEndDate: raw.windowEndDate,
          stayDurationDays: stay,
          passengers: Number(raw.passengers),
          includeModes,
          includeStay: raw.includeStay,
          maxBudget:
            raw.maxBudget !== null && raw.maxBudget !== undefined ? Number(raw.maxBudget) : null,
          sortBy: raw.sortBy,
          alternativeOrigins: alternativeOrigins.length > 0 ? alternativeOrigins : undefined,
        })
        .subscribe({
          next: (result) => {
            this.flexibleCompareResponse.set(result);
            this.status.set('success');
          },
          error: (err: unknown) => {
            this.handleHttpError(err);
          },
        });
      return;
    }

    if (this.flexibleForm.invalid) {
      return;
    }

    const raw = this.flexibleForm.getRawValue();
    const stay =
      raw.stayDurationDays !== null &&
      raw.stayDurationDays !== undefined &&
      `${raw.stayDurationDays}` !== ''
        ? Number(raw.stayDurationDays)
        : null;
    const alternativeOrigins = this.parseAlternativeOrigins(raw.alternativeOrigins);
    const payload: FlexibleFlightSearchRequest = {
      origin: extractPlaceCode(raw.origin),
      destination: extractPlaceCode(raw.destination),
      windowStartDate: raw.windowStartDate,
      windowEndDate: raw.windowEndDate,
      stayDurationDays: stay,
      passengers: Number(raw.passengers),
      maxBudget:
        raw.maxBudget !== null && raw.maxBudget !== undefined ? Number(raw.maxBudget) : null,
      cabinClass: raw.cabinClass,
      maxStops: raw.maxStops !== null && raw.maxStops !== undefined ? Number(raw.maxStops) : null,
      alternativeOrigins: alternativeOrigins.length > 0 ? alternativeOrigins : undefined,
    };

    this.prepareLoadingState();
    this.activeSubscription = this.flightSearchService.searchFlexible(payload).subscribe({
      next: (result) => {
        this.flexibleResponse.set(result);
        this.status.set('success');
        if (result.slots.length > 0) {
          this.loadPriceTrend(
            result.meta.origin,
            result.meta.destination,
            payload.cabinClass,
            result.slots[0].bestOffer.totalAmount,
          );
        }
      },
      error: (err: unknown) => {
        this.handleHttpError(err);
      },
    });
  }

  private loadPriceTrend(
    origin: string,
    destination: string,
    cabinClass: CabinClass,
    currentPrice: number,
  ): void {
    this.trendSubscription?.unsubscribe();
    this.trendSubscription = this.pricingService
      .getTrend({ origin, destination, cabinClass, currentPrice })
      .subscribe({
        next: (trend) => this.priceTrend.set(trend),
        error: () => this.priceTrend.set(null),
      });
  }

  private prepareLoadingState(): void {
    this.activeSubscription?.unsubscribe();
    this.trendSubscription?.unsubscribe();
    this.status.set('loading');
    this.currentPage.set(1);
    this.response.set(null);
    this.flexibleResponse.set(null);
    this.flexibleCompareResponse.set(null);
    this.compareResponse.set(null);
    this.priceTrend.set(null);
    this.errorMessage.set(null);
    this.apiFieldErrors.set({});
    this.selectedOffer.set(null);
  }

  private syncSharedCriteria(from: SearchMode, to: SearchMode): void {
    if (from === 'fixed' && to === 'flexible') {
      const raw = this.form.getRawValue();
      this.flexibleForm.patchValue({
        origin: raw.origin,
        destination: raw.destination,
        passengers: raw.passengers,
        maxBudget: raw.maxBudget,
        cabinClass: raw.cabinClass,
        maxStops: raw.maxStops,
      });
    } else if (from === 'flexible' && to === 'fixed') {
      const raw = this.flexibleForm.getRawValue();
      this.form.patchValue({
        origin: raw.origin,
        destination: raw.destination,
        passengers: raw.passengers,
        maxBudget: raw.maxBudget,
        cabinClass: raw.cabinClass,
        maxStops: raw.maxStops,
      });
    }
  }

  private handleHttpError(err: unknown): void {
    this.status.set('error');
    this.response.set(null);
    this.flexibleResponse.set(null);
    this.flexibleCompareResponse.set(null);
    this.compareResponse.set(null);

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

    this.errorMessage.set('Une erreur inattendue est survenue lors de la recherche.');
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
