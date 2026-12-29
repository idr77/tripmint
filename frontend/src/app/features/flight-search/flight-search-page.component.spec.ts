import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { BehaviorSubject, of } from 'rxjs';
import {
  FlexibleFlightSearchResponse,
  FlightSearchResponse,
} from '../../models/flight-search.model';
import { PriceTrendResponse } from '../../models/pricing.model';
import { FlightSearchPageComponent } from './flight-search-page.component';
import { addDaysIso } from './flight-search.validators';

const futureDeparture = addDaysIso(7);
const futureReturn = addDaysIso(12);

const STORED_USER = {
  id: 1,
  email: 'alice@tripmint.dev',
  displayName: 'Alice',
  role: 'USER',
  createdAt: '2026-12-10T10:00:00Z',
};

function storeAuthenticatedSession(): void {
  localStorage.setItem('tripmint.accessToken', 'header.payload.signature');
  localStorage.setItem('tripmint.currentUser', JSON.stringify(STORED_USER));
}

describe('FlightSearchPageComponent', () => {
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [FlightSearchPageComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  function createSeededFixture() {
    const fixture = TestBed.createComponent(FlightSearchPageComponent);
    const component = fixture.componentInstance as unknown as {
      form: FlightSearchPageComponent['form'];
      flexibleForm: FlightSearchPageComponent['flexibleForm'];
    };
    component.form.patchValue({ origin: 'Paris-CDG (CDG)', destination: 'Lisbonne (LIS)' });
    component.flexibleForm.patchValue({ origin: 'Paris (PAR)', destination: 'Lisbonne (LIS)' });
    return fixture;
  }

  it('blocks submission and displays validation errors when origin equals destination or returnDate precedes departureDate', async () => {
    const fixture = TestBed.createComponent(FlightSearchPageComponent);
    const component = fixture.componentInstance as unknown as {
      form: FlightSearchPageComponent['form'];
      onSubmit: () => void;
    };
    await fixture.whenStable();

    component.form.patchValue({
      origin: 'CDG',
      destination: 'CDG',
      departureDate: addDaysIso(15),
      returnDate: addDaysIso(10),
    });
    component.onSubmit();
    await fixture.whenStable();

    httpMock.expectNone('/api/v1/flights/search');
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('La destination doit être différente du départ.');
    expect(text).toContain("Le retour doit être postérieur ou égal à l'aller.");
  });

  it('shows loading state, renders sorted offers with price trend badge, and opens the detail drawer on click', async () => {
    const fixture = createSeededFixture();
    await fixture.whenStable();

    const submitButton = (fixture.nativeElement as HTMLElement).querySelector(
      'button[type="submit"]',
    ) as HTMLButtonElement;
    submitButton.click();
    await fixture.whenStable();

    expect(submitButton.disabled).toBe(true);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Recherche des meilleures offres');

    const req = httpMock.expectOne('/api/v1/flights/search');
    req.flush(sampleSuccessResponse());
    flushTrend(httpMock, sampleGoodDealTrend());
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    expect(submitButton.disabled).toBe(false);
    expect(host.textContent).toContain('Duffel Airways');
    expect(host.textContent).toContain('Source : duffel');
    expect(host.querySelector('app-price-trend-badge')).toBeTruthy();
    expect(host.textContent).toContain('Bonne affaire');
    expect(host.textContent).toContain('−15,6 %');

    const detailButton = host.querySelector('.detail-btn') as HTMLButtonElement;
    detailButton.click();
    await fixture.whenStable();

    expect(host.querySelector('app-flight-offer-detail')).toBeTruthy();
    expect(host.textContent).toContain('Vol ZZ104');
    expect(host.textContent).toContain('Opéré par Iberia Express');

    const closeButton = host.querySelector('.close-btn') as HTMLButtonElement;
    closeButton.click();
    await fixture.whenStable();

    expect(host.querySelector('app-flight-offer-detail')).toBeNull();
  });

  it('shows budget-filtered guidance with cheapest available price and supports one-click adjustment', async () => {
    const fixture = createSeededFixture();
    await fixture.whenStable();

    const submitButton = (fixture.nativeElement as HTMLElement).querySelector(
      'button[type="submit"]',
    ) as HTMLButtonElement;
    submitButton.click();

    const req1 = httpMock.expectOne('/api/v1/flights/search');
    req1.flush({
      meta: {
        origin: 'CDG',
        destination: 'LIS',
        departureDate: addDaysIso(14),
        returnDate: addDaysIso(19),
        passengers: 1,
        maxBudget: 50,
        provider: 'stub',
        totalReturned: 0,
        filteredOutByBudget: 4,
        cheapestAvailablePrice: 156.63,
        currency: 'EUR',
        searchedAt: '2026-11-26T15:30:00Z',
      },
      offers: [],
    } satisfies FlightSearchResponse);
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    expect(host.textContent).toContain('Aucun vol sous votre budget');
    expect(host.textContent).toContain('4 vols existent');

    const adjustButton = host.querySelector('.state-budget button') as HTMLButtonElement;
    adjustButton.click();

    const req2 = httpMock.expectOne('/api/v1/flights/search');
    expect(req2.request.body.maxBudget).toBe(157);
    req2.flush(sampleSuccessResponse());
    flushTrend(httpMock, sampleGoodDealTrend());
    await fixture.whenStable();

    expect(host.textContent).toContain('Duffel Airways');
  });

  it('shows empty state when no flights exist on route', async () => {
    const fixture = createSeededFixture();
    await fixture.whenStable();

    const submitButton = (fixture.nativeElement as HTMLElement).querySelector(
      'button[type="submit"]',
    ) as HTMLButtonElement;
    submitButton.click();

    const req = httpMock.expectOne('/api/v1/flights/search');
    req.flush({
      meta: {
        origin: 'PVD',
        destination: 'RAI',
        departureDate: addDaysIso(14),
        returnDate: null,
        passengers: 1,
        maxBudget: null,
        provider: 'duffel',
        totalReturned: 0,
        filteredOutByBudget: 0,
        cheapestAvailablePrice: null,
        currency: 'EUR',
        searchedAt: '2026-11-26T15:30:00Z',
      },
      offers: [],
    } satisfies FlightSearchResponse);
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Aucun vol trouvé');
  });

  it('renders structured ApiError on 504 timeout and allows retrying', async () => {
    const fixture = createSeededFixture();
    await fixture.whenStable();

    const submitButton = (fixture.nativeElement as HTMLElement).querySelector(
      'button[type="submit"]',
    ) as HTMLButtonElement;
    submitButton.click();

    const req1 = httpMock.expectOne('/api/v1/flights/search');
    req1.flush(
      {
        timestamp: '2026-11-26T15:30:00Z',
        status: 504,
        error: 'Gateway Timeout',
        message: 'Flight provider timed out',
        path: '/api/v1/flights/search',
        fieldErrors: {},
      },
      { status: 504, statusText: 'Gateway Timeout' },
    );
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    expect(host.textContent).toContain('Le fournisseur de vols a mis trop de temps à répondre (504)');

    const retryButton = host.querySelector('.state-error button') as HTMLButtonElement;
    retryButton.click();

    const req2 = httpMock.expectOne('/api/v1/flights/search');
    req2.flush(sampleSuccessResponse());
    flushTrend(httpMock, sampleGoodDealTrend());
    await fixture.whenStable();

    expect(host.textContent).toContain('Duffel Airways');
  });

  it('switches to flexible mode, previews slot count in real time, and blocks submission above 7 combinations', async () => {
    const fixture = TestBed.createComponent(FlightSearchPageComponent);
    const component = fixture.componentInstance as unknown as {
      flexibleForm: FlightSearchPageComponent['flexibleForm'];
      onSubmit: () => void;
    };
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    const flexTab = host.querySelector('#tab-flexible') as HTMLButtonElement;
    flexTab.click();
    await fixture.whenStable();

    expect(host.textContent).toContain('6 créneaux à explorer');

    component.flexibleForm.patchValue({
      windowStartDate: addDaysIso(10),
      windowEndDate: addDaysIso(25),
      stayDurationDays: 5,
    });
    await fixture.whenStable();

    expect(host.textContent).toContain('11 créneaux');
    const submitButton = host.querySelector('button[type="submit"]') as HTMLButtonElement;
    expect(submitButton.disabled).toBe(true);

    component.onSubmit();
    httpMock.expectNone('/api/v1/flights/search/flexible');
  });

  it('executes flexible search, shows savings/real airport/partial warning, opens detail, and drills down to fixed offers', async () => {
    const fixture = createSeededFixture();
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    (host.querySelector('#tab-flexible') as HTMLButtonElement).click();
    await fixture.whenStable();

    (host.querySelector('button[type="submit"]') as HTMLButtonElement).click();
    await fixture.whenStable();

    expect(host.textContent).toContain('Exploration de 6 créneaux en cours');

    const flexReq = httpMock.expectOne('/api/v1/flights/search/flexible');
    expect(flexReq.request.method).toBe('POST');
    flexReq.flush(sampleFlexibleSuccessResponse());
    flushTrend(httpMock, sampleGoodDealTrend());
    await fixture.whenStable();

    expect(host.textContent).toContain('Meilleur prix');
    expect(host.textContent).toContain('Paris-Orly (ORY) → Lisbonne (LIS)');
    expect(host.textContent).toContain('sous budget');
    expect(host.textContent).toContain("1 créneau n'a pas pu être interrogé");
    expect(host.textContent).toContain('2 depuis le cache');
    expect(host.textContent).toContain('Bonne affaire');

    // Open detail drawer directly from flexible slot
    (host.querySelector('.detail-btn') as HTMLButtonElement).click();
    await fixture.whenStable();
    expect(host.querySelector('app-flight-offer-detail')).toBeTruthy();
    (host.querySelector('.close-btn') as HTMLButtonElement).click();
    await fixture.whenStable();

    // Drill down to all offers for that slot (switches to fixed mode + triggers POST /api/v1/flights/search)
    (host.querySelector('.all-offers-btn') as HTMLButtonElement).click();
    await fixture.whenStable();

    const fixedReq = httpMock.expectOne('/api/v1/flights/search');
    expect(fixedReq.request.body.origin).toBe('PAR');
    expect(fixedReq.request.body.departureDate).toBe(futureDeparture);
    expect(fixedReq.request.body.returnDate).toBe(futureReturn);
    fixedReq.flush(sampleSuccessResponse());
    flushTrend(httpMock, sampleGoodDealTrend());
    await fixture.whenStable();

    expect(host.textContent).toContain('Duffel Airways');
  });

  it('shows budget-filtered guidance in flexible mode with cheapest departure date and one-click adjustment', async () => {
    const fixture = createSeededFixture();
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    (host.querySelector('#tab-flexible') as HTMLButtonElement).click();
    await fixture.whenStable();

    (host.querySelector('button[type="submit"]') as HTMLButtonElement).click();

    const req1 = httpMock.expectOne('/api/v1/flights/search/flexible');
    req1.flush({
      meta: {
        origin: 'PAR',
        destination: 'LIS',
        windowStartDate: '2026-12-10',
        windowEndDate: '2026-12-20',
        stayDurationDays: 5,
        passengers: 1,
        maxBudget: 100,
        provider: 'stub',
        evaluatedSlots: 6,
        returnedSlots: 0,
        filteredOutByBudget: 6,
        failedSlots: 0,
        cacheHits: 0,
        cheapestAvailablePrice: 140.96,
        cheapestAvailableDepartureDate: futureDeparture,
        currency: 'EUR',
        searchedAt: '2026-12-09T14:15:00Z',
      },
      slots: [],
    } satisfies FlexibleFlightSearchResponse);
    await fixture.whenStable();

    expect(host.textContent).toContain('Aucun créneau sous votre budget');
    expect(host.textContent).toContain('6 créneaux existent');

    (host.querySelector('.state-budget button') as HTMLButtonElement).click();
    const req2 = httpMock.expectOne('/api/v1/flights/search/flexible');
    expect(req2.request.body.maxBudget).toBe(141);
    req2.flush(sampleFlexibleSuccessResponse());
    flushTrend(httpMock, sampleGoodDealTrend());
    await fixture.whenStable();

    expect(host.textContent).toContain('Meilleur prix');
  });

  it('redirects anonymous visitors to /login with returnUrl when following a search', async () => {
    const fixture = createSeededFixture();
    await fixture.whenStable();
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      'button[type="submit"]',
    )!.click();
    httpMock.expectOne('/api/v1/flights/search').flush(sampleSuccessResponse());
    flushTrend(httpMock, sampleGoodDealTrend());
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    expect(host.querySelector('.follow-btn')).toBeTruthy();
    host.querySelector<HTMLButtonElement>('.follow-btn')!.click();

    expect(navigateSpy).toHaveBeenCalledTimes(1);
    const [commands, extras] = navigateSpy.mock.calls[0];
    expect(commands).toEqual(['/login']);
    const returnUrl = (extras?.queryParams as { returnUrl: string } | undefined)?.returnUrl ?? '';
    expect(returnUrl).toContain('mode=fixed');
    expect(returnUrl).toContain('origin=CDG');
    expect(returnUrl).toContain('destination=LIS');
    expect(returnUrl).toContain(`departureDate=${addDaysIso(14)}`);
    expect(returnUrl).toContain(`returnDate=${addDaysIso(19)}`);
    expect(returnUrl).toContain('maxBudget=260');
  });

  it('follows a fixed search when authenticated: opens panel and POSTs the saved search', async () => {
    storeAuthenticatedSession();
    const fixture = createSeededFixture();
    await fixture.whenStable();

    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      'button[type="submit"]',
    )!.click();
    httpMock.expectOne('/api/v1/flights/search').flush(sampleSuccessResponse());
    flushTrend(httpMock, sampleGoodDealTrend());
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    host.querySelector<HTMLButtonElement>('.follow-btn')!.click();
    await fixture.whenStable();

    expect(host.querySelector('.follow-panel')).toBeTruthy();
    const labelInput = host.querySelector<HTMLInputElement>('#follow-label')!;
    expect(labelInput.value).toBe('CDG → LIS');

    labelInput.value = 'Paris-Lisbonne';
    labelInput.dispatchEvent(new Event('input'));
    const priceInput = host.querySelector<HTMLInputElement>('#follow-target-price')!;
    priceInput.value = '150';
    priceInput.dispatchEvent(new Event('input'));

    host.querySelector<HTMLFormElement>('.follow-panel')!.dispatchEvent(new Event('submit'));

    const req = httpMock.expectOne('/api/v1/saved-searches');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      label: 'Paris-Lisbonne',
      searchMode: 'FIXED',
      origin: 'CDG',
      destination: 'LIS',
      departureDate: addDaysIso(14),
      returnDate: addDaysIso(19),
      passengers: 1,
      cabinClass: 'ECONOMY',
      maxStops: null,
      targetPrice: 150,
    });
    req.flush({ id: 1 });
    await fixture.whenStable();

    expect(host.querySelector('.follow-panel')).toBeNull();
    expect(host.textContent).toContain('Favori enregistré');
  });

  it('shows the server quota error (400) when following fails, without blocking results', async () => {
    storeAuthenticatedSession();
    const fixture = createSeededFixture();
    await fixture.whenStable();

    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      'button[type="submit"]',
    )!.click();
    httpMock.expectOne('/api/v1/flights/search').flush(sampleSuccessResponse());
    flushTrend(httpMock, sampleGoodDealTrend());
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    host.querySelector<HTMLButtonElement>('.follow-btn')!.click();
    await fixture.whenStable();
    host.querySelector<HTMLFormElement>('.follow-panel')!.dispatchEvent(new Event('submit'));

    httpMock.expectOne('/api/v1/saved-searches').flush(
      {
        timestamp: '2026-12-17T10:00:00Z',
        status: 400,
        error: 'Bad Request',
        message: 'Maximum number of saved searches (20) reached',
        path: '/api/v1/saved-searches',
        fieldErrors: {},
      },
      { status: 400, statusText: 'Bad Request' },
    );
    await fixture.whenStable();

    expect(host.querySelector('.follow-error')?.textContent).toContain(
      'Maximum number of saved searches (20) reached',
    );
    expect(host.querySelector('.follow-panel')).toBeTruthy();
    expect(host.textContent).toContain('Duffel Airways');
  });

  it('rejects a whitespace-only favorite label without posting a saved search', async () => {
    storeAuthenticatedSession();
    const fixture = createSeededFixture();
    await fixture.whenStable();

    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      'button[type="submit"]',
    )!.click();
    httpMock.expectOne('/api/v1/flights/search').flush(sampleSuccessResponse());
    flushTrend(httpMock, sampleGoodDealTrend());
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    host.querySelector<HTMLButtonElement>('.follow-btn')!.click();
    await fixture.whenStable();
    const labelInput = host.querySelector<HTMLInputElement>('#follow-label')!;
    labelInput.value = '   ';
    labelInput.dispatchEvent(new Event('input'));
    host.querySelector<HTMLFormElement>('.follow-panel')!.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(host.querySelector('.follow-panel .field-error')?.textContent).toContain(
      'Nom obligatoire',
    );
    httpMock.expectNone('/api/v1/saved-searches');
  });

  it('routes to /api/v1/trips/compare when Train/Bus/Stay pills are enabled and applies city chips in unified mode', async () => {
    const fixture = createSeededFixture();
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    host.querySelector<HTMLButtonElement>('#mode-train')!.click();
    host.querySelector<HTMLButtonElement>('#mode-stay')!.click();
    await fixture.whenStable();

    expect(host.querySelector('#stay-type')).toBeTruthy();
    expect(host.querySelector('#stay-tier')).toBeTruthy();

    // Open dev/test tools toggle, then click the city chip in unified mode.
    host.querySelector<HTMLButtonElement>('.test-tools-toggle')!.click();
    await fixture.whenStable();
    host.querySelector<HTMLButtonElement>('.city-chip')!.click();
    await fixture.whenStable();
    expect(host.querySelector<HTMLInputElement>('#origin')!.value).toBe('Paris (PAR)');

    host.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    const req = httpMock.expectOne('/api/v1/trips/compare');
    expect(req.request.method).toBe('POST');
    expect(req.request.body.origin).toBe('PAR');
    expect(req.request.body.includeModes).toEqual(['FLIGHT', 'TRAIN']);
    expect(req.request.body.includeStay).toBe(true);
    req.flush({
      meta: {
        origin: 'PAR',
        destination: 'LIS',
        departureDate: addDaysIso(14),
        returnDate: addDaysIso(19),
        nights: 5,
        passengers: 1,
        maxBudget: 260,
        sortBy: 'BALANCED',
        totalResults: 1,
        filteredOutByBudget: 0,
        degradedProviders: [],
        dataSource: 'STUB_DEMO',
      },
      options: [
        {
          id: 'train-1',
          mode: 'TRAIN',
          provider: 'stub-train',
          carrierName: 'TGV',
          transportPrice: 110,
          stayPrice: 120,
          stayLabel: 'Hôtel 3* (5 nuits)',
          stayDetails: null,
          totalTripPrice: 230,
          currency: 'EUR',
          totalDurationMinutes: 300,
          stops: 0,
          score: 88.5,
          segments: [],
          bookingLinks: [],
        },
      ],
    });
    await fixture.whenStable();

    expect(host.querySelector('app-trip-compare-results')).toBeTruthy();
    expect(host.textContent).toContain('TGV');
  });

  it('blocks multimodal submission when all transport modes are toggled off', async () => {
    const fixture = TestBed.createComponent(FlightSearchPageComponent);
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    host.querySelector<HTMLButtonElement>('#mode-flight')!.click(); // FLIGHT off (all 3 off)
    await fixture.whenStable();

    host.querySelector<HTMLButtonElement>('button[type="submit"]')!.click();
    await fixture.whenStable();

    httpMock.expectNone('/api/v1/trips/compare');
    httpMock.expectNone('/api/v1/flights/search');
    expect(host.textContent).toContain('Sélectionnez au moins un mode de transport');
  });
});

describe('FlightSearchPageComponent query param prefill', () => {
  let httpMock: HttpTestingController;

  async function createWithParams(
    params: Record<string, string>,
  ): Promise<ReturnType<typeof TestBed.createComponent<FlightSearchPageComponent>>> {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [FlightSearchPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: { queryParamMap: convertToParamMap(params) },
            queryParamMap: of(convertToParamMap(params)),
          },
        },
      ],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(FlightSearchPageComponent);
    fixture.detectChanges();
    return fixture;
  }

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('prefills the fixed form from query params including maxBudget', async () => {
    const fixture = await createWithParams({
      mode: 'fixed',
      origin: 'PAR',
      destination: 'LIS',
      departureDate: '2027-03-12',
      returnDate: '2027-03-17',
      passengers: '2',
      maxBudget: '190',
      cabinClass: 'BUSINESS',
      maxStops: '0',
    });
    const component = fixture.componentInstance as unknown as {
      searchMode: () => string;
      form: FlightSearchPageComponent['form'];
    };

    expect(component.searchMode()).toBe('fixed');
    const values = component.form.getRawValue();
    expect(values.origin).toBe('Paris (PAR)');
    expect(values.destination).toBe('Lisbonne (LIS)');
    expect(values.departureDate).toBe('2027-03-12');
    expect(values.returnDate).toBe('2027-03-17');
    expect(values.passengers).toBe(2);
    expect(values.maxBudget).toBe(190);
    expect(values.cabinClass).toBe('BUSINESS');
    expect(values.maxStops).toBe(0);
  });

  it('prefills the flexible form and selects the flexible tab from query params', async () => {
    const fixture = await createWithParams({
      mode: 'flexible',
      origin: 'PAR',
      destination: 'LIS',
      windowStartDate: '2027-03-10',
      windowEndDate: '2027-03-20',
      stayDurationDays: '5',
      passengers: '2',
      maxBudget: '180',
      cabinClass: 'PREMIUM_ECONOMY',
      maxStops: '1',
    });
    const component = fixture.componentInstance as unknown as {
      searchMode: () => string;
      flexibleForm: FlightSearchPageComponent['flexibleForm'];
    };

    expect(component.searchMode()).toBe('flexible');
    const values = component.flexibleForm.getRawValue();
    expect(values.origin).toBe('Paris (PAR)');
    expect(values.destination).toBe('Lisbonne (LIS)');
    expect(values.windowStartDate).toBe('2027-03-10');
    expect(values.windowEndDate).toBe('2027-03-20');
    expect(values.stayDurationDays).toBe(5);
    expect(values.passengers).toBe(2);
    expect(values.maxBudget).toBe(180);
    expect(values.cabinClass).toBe('PREMIUM_ECONOMY');
    expect(values.maxStops).toBe(1);

    const host = fixture.nativeElement as HTMLElement;
    expect(host.querySelector('#tab-flexible')?.classList.contains('active')).toBe(true);
  });

  it('reapplies new query params on same-route navigation without overwriting unchanged input', async () => {
    localStorage.clear();
    const initialParams = {
      mode: 'fixed',
      origin: 'PAR',
      destination: 'LIS',
      departureDate: '2027-03-12',
      maxBudget: '190',
    };
    const queryParamMap = new BehaviorSubject(convertToParamMap(initialParams));
    await TestBed.configureTestingModule({
      imports: [FlightSearchPageComponent],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: { queryParamMap: queryParamMap.value },
            queryParamMap: queryParamMap.asObservable(),
          },
        },
      ],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(FlightSearchPageComponent);
    fixture.detectChanges();
    const component = fixture.componentInstance as unknown as {
      searchMode: () => string;
      form: FlightSearchPageComponent['form'];
      flexibleForm: FlightSearchPageComponent['flexibleForm'];
    };
    expect(component.searchMode()).toBe('fixed');
    expect(component.form.getRawValue().maxBudget).toBe(190);

    component.form.controls.origin.setValue('ORY');
    queryParamMap.next(convertToParamMap(initialParams));
    expect(component.form.getRawValue().origin).toBe('ORY');

    queryParamMap.next(
      convertToParamMap({
        mode: 'flexible',
        origin: 'LON',
        destination: 'NYC',
        windowStartDate: '2027-04-01',
        windowEndDate: '2027-04-05',
        stayDurationDays: '3',
        maxBudget: '450',
      }),
    );
    expect(component.searchMode()).toBe('flexible');
    const flexibleValues = component.flexibleForm.getRawValue();
    expect(flexibleValues.origin).toBe('Londres (LON)');
    expect(flexibleValues.destination).toBe('New York (NYC)');
    expect(flexibleValues.maxBudget).toBe(450);
  });
});

function flushTrend(httpMock: HttpTestingController, payload: PriceTrendResponse): void {
  const trendReq = httpMock.expectOne((r) => r.url === '/api/v1/pricing/trends');
  expect(trendReq.request.method).toBe('GET');
  trendReq.flush(payload);
}

function sampleGoodDealTrend(): PriceTrendResponse {
  return {
    origin: 'PAR',
    destination: 'LIS',
    cabinClass: 'ECONOMY',
    currency: 'EUR',
    windowDays: 30,
    sampleCount: 5,
    avgPrice: 180,
    minPrice: 150,
    maxPrice: 210,
    rollingAvg7d: 174,
    currentPrice: 152,
    deltaFromAvg: -28,
    deltaPercent: -15.6,
    verdict: 'GOOD_DEAL',
    points: [],
  };
}

function sampleSuccessResponse(): FlightSearchResponse {
  return {
    meta: {
      origin: 'CDG',
      destination: 'LIS',
      departureDate: '2026-12-15',
      returnDate: '2026-12-20',
      passengers: 1,
      maxBudget: 260,
      provider: 'duffel',
      totalReturned: 1,
      filteredOutByBudget: 2,
      cheapestAvailablePrice: 142.5,
      currency: 'EUR',
      searchedAt: '2026-11-26T15:30:00Z',
    },
    offers: [
      {
        id: 'off_01',
        provider: 'duffel',
        totalAmount: 142.5,
        currency: 'EUR',
        airlineCode: 'ZZ',
        airlineName: 'Duffel Airways',
        expiresAt: '2026-11-26T16:00:00Z',
        slices: [
          {
            direction: 'OUTBOUND',
            origin: 'CDG',
            destination: 'LIS',
            departureAt: '2026-12-15T08:15:00',
            arrivalAt: '2026-12-15T09:50:00',
            durationMinutes: 155,
            stops: 0,
            segments: [
              {
                origin: 'CDG',
                destination: 'LIS',
                departureAt: '2026-12-15T08:15:00',
                arrivalAt: '2026-12-15T09:50:00',
                durationMinutes: 155,
                marketingCarrierCode: 'ZZ',
                marketingCarrierName: 'Duffel Airways',
                operatingCarrierName: 'Iberia Express',
                flightNumber: 'ZZ104',
              },
            ],
          },
        ],
      },
    ],
  };
}

function sampleFlexibleSuccessResponse(): FlexibleFlightSearchResponse {
  return {
    meta: {
      origin: 'PAR',
      destination: 'LIS',
      windowStartDate: '2026-12-10',
      windowEndDate: '2026-12-20',
      stayDurationDays: 5,
      passengers: 1,
      maxBudget: 220,
      provider: 'stub',
      evaluatedSlots: 5,
      returnedSlots: 1,
      filteredOutByBudget: 2,
      failedSlots: 1,
      cacheHits: 2,
      cheapestAvailablePrice: 156.63,
      cheapestAvailableDepartureDate: futureDeparture,
      currency: 'EUR',
      searchedAt: '2026-12-09T14:15:00Z',
    },
    slots: [
      {
        departureDate: futureDeparture,
        returnDate: futureReturn,
        budgetDelta: -63.37,
        matchingOffersCount: 4,
        bestOffer: {
          id: 'stub_off_01',
          provider: 'stub',
          totalAmount: 156.63,
          currency: 'EUR',
          airlineCode: 'TM',
          airlineName: 'TripMint Air',
          expiresAt: '2026-12-09T14:45:00Z',
          slices: [
            {
              direction: 'OUTBOUND',
              origin: 'ORY',
              destination: 'LIS',
              departureAt: '2026-12-12T07:15:00',
              arrivalAt: '2026-12-12T09:40:00',
              durationMinutes: 145,
              stops: 0,
              segments: [
                {
                  origin: 'ORY',
                  destination: 'LIS',
                  departureAt: '2026-12-12T07:15:00',
                  arrivalAt: '2026-12-12T09:40:00',
                  durationMinutes: 145,
                  marketingCarrierCode: 'TM',
                  marketingCarrierName: 'TripMint Air',
                  operatingCarrierName: 'TripMint Air',
                  flightNumber: 'TM104',
                },
              ],
            },
          ],
        },
      },
    ],
  };
}
