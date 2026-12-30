import { Component, computed, effect, HostListener, inject, input, signal } from '@angular/core';
import { catchError, of, switchMap } from 'rxjs';
import { I18nService } from '../../i18n/i18n.service';
import { PriceTrendResponse } from '../../models/pricing.model';
import {
  PriceType,
  StayOption,
  TripCompareOption,
  TripCompareResponse,
} from '../../models/trip-compare.model';
import { AuthService } from '../../services/auth.service';
import { PricingService } from '../../services/pricing.service';
import { TripBoardService } from '../../services/trip-board.service';
import {
  formatDuration,
  formatPlaceLabel,
  formatPrice,
  formatSegmentSchedule,
} from './flight-format.utils';
import {
  applyHiddenCostsToCompare,
  computeHiddenCosts,
  DEFAULT_HIDDEN_COSTS,
  HiddenCostsConfig,
} from './hidden-costs.utils';
import { HiddenCostsBarComponent } from './hidden-costs-bar.component';
import { CalendarSegmentInput, CalendarStayInput } from './ics-export.utils';
import {
  countActiveFilters,
  DEFAULT_MULTIMODAL_FILTERS,
  filterMultimodalOptions,
  filterStayOptions,
  MultimodalFilters,
} from './multimodal-filters.utils';
import { MultimodalFiltersBarComponent } from './multimodal-filters-bar.component';
import { PriceTrendChartComponent } from './price-trend-chart.component';
import { TripExportChecklistComponent } from './trip-export-checklist.component';

@Component({
  selector: 'app-trip-compare-results',
  imports: [
    HiddenCostsBarComponent,
    MultimodalFiltersBarComponent,
    PriceTrendChartComponent,
    TripExportChecklistComponent,
  ],
  templateUrl: './trip-compare-results.component.html',
  styleUrl: './trip-compare-results.component.scss',
})
export class TripCompareResultsComponent {
  private readonly pricingService = inject(PricingService);
  private readonly tripBoardService = inject(TripBoardService);
  protected readonly authService = inject(AuthService);
  protected readonly i18n = inject(I18nService);
  readonly response = input.required<TripCompareResponse>();
  protected readonly pageSize = 10;

  private readonly trendCache = new Map<string, PriceTrendResponse>();

  protected readonly currentPage = signal(1);
  protected readonly selectedOptionId = signal<string | null>(null);
  protected readonly selectedStayId = signal<string | null>(null);
  protected readonly selectedOptionTrend = signal<PriceTrendResponse | null>(null);
  protected readonly boardAddStatus = signal<'idle' | 'saving' | 'added' | 'error'>('idle');
  protected readonly hiddenCosts = signal<HiddenCostsConfig>(DEFAULT_HIDDEN_COSTS);
  protected readonly filters = signal<MultimodalFilters>(DEFAULT_MULTIMODAL_FILTERS);

  protected readonly isRoundTrip = computed(() => this.response().meta.returnDate !== null);

  protected readonly activeFilterCount = computed(() => countActiveFilters(this.filters()));

  protected readonly filteredRawOptions = computed(() =>
    filterMultimodalOptions(this.response().options, this.filters()),
  );

  protected readonly adjustedResult = computed(() => {
    const res = this.response();
    return applyHiddenCostsToCompare(
      this.filteredRawOptions(),
      this.hiddenCosts(),
      res.meta.passengers,
      this.isRoundTrip(),
      res.meta.maxBudget,
      res.meta.sortBy,
    );
  });

  protected readonly isEmpty = computed(() => this.adjustedResult().items.length === 0);

  protected readonly isFilteredOutByUserFilters = computed(
    () =>
      this.response().options.length > 0 &&
      this.filteredRawOptions().length === 0 &&
      this.activeFilterCount() > 0,
  );

  protected readonly totalPages = computed(() =>
    Math.max(1, Math.ceil(this.adjustedResult().items.length / this.pageSize)),
  );

  protected readonly pagedItems = computed(() => {
    const start = (this.currentPage() - 1) * this.pageSize;
    return this.adjustedResult().items.slice(start, start + this.pageSize);
  });

  protected readonly selectedOption = computed<TripCompareOption | null>(() => {
    const id = this.selectedOptionId();
    if (!id) {
      return null;
    }
    return this.response().options.find((opt) => opt.id === id) ?? null;
  });

  protected readonly selectedHiddenBreakdown = computed(() => {
    const option = this.selectedOption();
    if (!option) {
      return null;
    }
    return computeHiddenCosts(
      option.mode,
      this.response().meta.passengers,
      this.isRoundTrip(),
      this.hiddenCosts(),
    );
  });

  protected readonly allStayOptions = computed<readonly StayOption[]>(
    () => this.response().stayOptions ?? [],
  );

  protected readonly stayOptions = computed<readonly StayOption[]>(() =>
    filterStayOptions(this.allStayOptions(), this.filters().freeCancellationOnly),
  );

  protected readonly selectedStay = computed<StayOption | null>(() => {
    const options = this.stayOptions();
    if (options.length === 0) {
      return null;
    }
    const id = this.selectedStayId();
    return options.find((opt) => opt.id === id) ?? (options.length > 1 ? options[1] : options[0]);
  });

  protected readonly detailTotalPrice = computed<number | null>(() => {
    const option = this.selectedOption();
    if (!option) {
      return null;
    }
    const stay = this.selectedStay();
    const extra = this.selectedHiddenBreakdown()?.totalExtra ?? 0;
    return (stay ? option.transportPrice + stay.totalPrice : option.totalTripPrice) + extra;
  });

  protected readonly detailCalendarSegments = computed<readonly CalendarSegmentInput[]>(() => {
    const detail = this.selectedOption();
    if (!detail) {
      return [];
    }
    const primaryUrl = detail.bookingLinks[0]?.url ?? null;
    return detail.segments.map((seg) => {
      const originLabel = formatPlaceLabel(seg.originCode, this.i18n.locale());
      const destinationLabel = formatPlaceLabel(seg.destinationCode, this.i18n.locale());
      return {
        summary: `${seg.carrierName} ${seg.serviceNumber} — ${originLabel} → ${destinationLabel}`,
        departureAt: seg.departureAt,
        arrivalAt: seg.arrivalAt,
        originLabel,
        destinationLabel,
        carrier: seg.carrierName,
        serviceNumber: seg.serviceNumber,
        bookingUrl: primaryUrl,
      };
    });
  });

  protected readonly detailCalendarStay = computed<CalendarStayInput | null>(() => {
    const stay = this.selectedStay();
    const meta = this.response().meta;
    if (!stay || !meta.returnDate) {
      return null;
    }
    return {
      propertyName: stay.propertyName,
      neighborhood: stay.neighborhood,
      checkInDate: meta.departureDate,
      checkOutDate: meta.returnDate,
      bookingUrl: stay.bookingUrl,
    };
  });

  protected readonly detailHasHiddenBaggage = computed(() => {
    const hc = this.hiddenCosts();
    return hc.includeCabinBag || hc.includeCheckedBag;
  });

  protected readonly dataSourceLabel = computed(() => {
    const en = this.i18n.isEnglish();
    switch (this.response().meta.dataSource) {
      case 'DUFFEL_SANDBOX':
        return en ? 'Duffel Sandbox (real test flights)' : 'Duffel Sandbox (vols réels test)';
      case 'HYBRID_DEMO':
        return en
          ? 'Hybrid: Duffel Sandbox + stub train/stay'
          : 'Hybride : Duffel Sandbox + stubs train/séjour';
      case 'TRANSITOUS_OPEN_DATA':
        return en
          ? 'Transitous / OpenStreetMap (live schedules, estimated price)'
          : 'Transitous / OpenStreetMap (horaires réels, prix estimé)';
      case 'HYBRID_TRANSITOUS':
        return en
          ? 'Hybrid: Transitous / OpenStreetMap + other modes'
          : 'Hybride : Transitous / OpenStreetMap + autres modes';
      case 'TRAVELPAYOUTS_LIVE':
        return en
          ? 'Travelpayouts / Aviasales (cached live fares)'
          : 'Travelpayouts / Aviasales (tarifs réels en cache)';
      case 'HYBRID_TRAVELPAYOUTS':
        return en
          ? 'Hybrid: Travelpayouts + other modes'
          : 'Hybride : Travelpayouts + autres modes';
      case 'NAVITIA_OPEN_DATA':
        return en
          ? 'Open Data SNCF / Navitia (live schedules, estimated price)'
          : 'Open Data SNCF / Navitia (horaires réels, prix estimé)';
      case 'HYBRID_NAVITIA':
        return en
          ? 'Hybrid: Open Data SNCF / Navitia + other modes'
          : 'Hybride : Open Data SNCF / Navitia + autres modes';
      default:
        return en
          ? 'Simulated demo mode (indicative data)'
          : 'Mode démo simulé (données indicatives)';
    }
  });

  protected readonly freshnessLabel = computed(() => {
    const raw = this.response().meta.checkedAt;
    if (!raw) {
      return null;
    }
    const date = new Date(raw);
    if (Number.isNaN(date.getTime())) {
      return null;
    }
    return date.toLocaleTimeString(this.i18n.locale(), { hour: '2-digit', minute: '2-digit' });
  });

  protected readonly formatPrice = formatPrice;
  protected readonly formatDuration = formatDuration;
  protected readonly formatPlaceLabel = formatPlaceLabel;
  protected readonly formatSegmentSchedule = formatSegmentSchedule;

  constructor() {
    effect(() => {
      this.response();
      this.currentPage.set(1);
    });
  }

  protected formatCo2(co2Kg: number): string {
    return this.i18n.isEnglish()
      ? co2Kg.toFixed(1)
      : co2Kg.toFixed(1).replace('.', ',');
  }

  protected isLowCo2(option: TripCompareOption): boolean {
    if (option.mode === 'TRAIN') {
      return true;
    }
    return option.estimatedCo2Kg !== undefined && option.estimatedCo2Kg <= 20;
  }

  protected formatOriginList(codes: readonly string[] | undefined): string {
    return (codes ?? []).map((code) => formatPlaceLabel(code)).join(', ');
  }

  protected onHiddenCostsChange(next: HiddenCostsConfig): void {
    this.hiddenCosts.set(next);
    this.currentPage.set(1);
  }

  protected onFiltersChange(next: MultimodalFilters): void {
    this.filters.set(next);
    this.currentPage.set(1);
  }

  protected resetFilters(): void {
    this.filters.set(DEFAULT_MULTIMODAL_FILTERS);
    this.currentPage.set(1);
  }

  protected goToPage(page: number): void {
    const clamped = Math.min(Math.max(1, page), this.totalPages());
    this.currentPage.set(clamped);
  }

  protected isNearbyDate(option: TripCompareOption, requestedDate: string): boolean {
    if (option.mode !== 'FLIGHT' || option.segments.length === 0 || !requestedDate) {
      return false;
    }
    const firstDep = option.segments[0].departureAt?.slice(0, 10);
    return Boolean(firstDep && firstDep !== requestedDate.slice(0, 10));
  }

  protected priceTypeLabel(priceType?: PriceType): string {
    const en = this.i18n.isEnglish();
    switch (priceType) {
      case 'LIVE':
        return en ? 'Live fare' : 'Tarif live';
      case 'SANDBOX':
        return 'Sandbox';
      case 'ESTIMATED':
        return en ? 'Estimated' : 'Prix estimé';
      default:
        return en ? 'Demo' : 'Démo';
    }
  }

  protected resolveBookingUrl(link: { readonly partner: string; readonly url: string }): string {
    if (link.partner.toLowerCase().includes('booking')) {
      const stay = this.selectedStay();
      if (stay?.bookingUrl) {
        return stay.bookingUrl;
      }
    }
    return link.url;
  }

  protected resolveBookingPartner(link: { readonly partner: string; readonly url: string }): string {
    if (link.partner.toLowerCase().includes('booking')) {
      const stayUrl = this.selectedStay()?.bookingUrl ?? '';
      if (stayUrl.includes('google.com')) {
        return 'Google Hotels';
      }
      if (stayUrl && !stayUrl.includes('booking.com')) {
        return 'Site hôtel';
      }
    }
    return link.partner;
  }

  protected selectStay(stay: StayOption): void {
    this.selectedStayId.set(stay.id);
  }

  @HostListener('document:keydown.escape')
  protected closeDetail(): void {
    this.selectedOptionId.set(null);
    this.selectedOptionTrend.set(null);
    this.boardAddStatus.set('idle');
  }

  protected openDetail(option: TripCompareOption): void {
    this.selectedOptionId.set(option.id);
    this.boardAddStatus.set('idle');
    this.loadTrendForOption(option);
  }

  protected addSelectedToBoard(option: TripCompareOption): void {
    if (!this.authService.isAuthenticated()) {
      return;
    }
    const meta = this.response().meta;
    const totalPrice = this.detailTotalPrice() ?? option.totalTripPrice;
    const origin = (option.originCode || meta.origin).trim().toUpperCase();
    const bookingUrl = option.bookingLinks[0]?.url ?? null;
    this.boardAddStatus.set('saving');
    this.tripBoardService
      .listBoards()
      .pipe(
        switchMap((boards) =>
          boards.length > 0
            ? of(boards[0])
            : this.tripBoardService.createBoard({ title: this.i18n.t('board.defaultTitle') }),
        ),
        switchMap((board) =>
          this.tripBoardService.addItem(board.id, {
            label: `${option.carrierName} — ${formatPlaceLabel(origin, this.i18n.locale())} → ${formatPlaceLabel(meta.destination, this.i18n.locale())}`,
            mode: option.mode,
            origin,
            destination: meta.destination,
            departureDate: meta.departureDate,
            returnDate: meta.returnDate,
            carrierName: option.carrierName,
            totalPrice,
            currency: option.currency,
            durationMinutes: option.totalDurationMinutes,
            stops: option.stops,
            co2Kg: option.estimatedCo2Kg ?? null,
            bookingUrl,
          }),
        ),
      )
      .subscribe({
        next: () => this.boardAddStatus.set('added'),
        error: () => this.boardAddStatus.set('error'),
      });
  }

  private loadTrendForOption(option: TripCompareOption): void {
    if (option.mode !== 'FLIGHT') {
      this.selectedOptionTrend.set(null);
      return;
    }
    const meta = this.response().meta;
    const origin = (option.originCode || meta.origin).trim().toUpperCase();
    const destination = meta.destination.trim().toUpperCase();
    const cacheKey = `${origin}:${destination}:${Math.round(option.transportPrice)}`;
    const cached = this.trendCache.get(cacheKey);
    if (cached) {
      this.selectedOptionTrend.set(cached);
      return;
    }
    this.selectedOptionTrend.set(null);
    this.pricingService
      .getTrend({
        origin,
        destination,
        cabinClass: 'ECONOMY',
        currentPrice: option.transportPrice,
        windowDays: 30,
      })
      .pipe(catchError(() => of(null)))
      .subscribe((trend) => {
        if (trend) {
          this.trendCache.set(cacheKey, trend);
        }
        if (this.selectedOptionId() === option.id) {
          this.selectedOptionTrend.set(trend);
        }
      });
  }
}
