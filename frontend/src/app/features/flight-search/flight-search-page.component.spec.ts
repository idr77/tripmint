import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import {
  FlexibleFlightSearchResponse,
  FlightSearchResponse,
} from '../../models/flight-search.model';
import { PriceTrendResponse } from '../../models/pricing.model';
import { FlightSearchPageComponent } from './flight-search-page.component';
import { addDaysIso } from './flight-search.validators';

const futureDeparture = addDaysIso(7);
const futureReturn = addDaysIso(12);

describe('FlightSearchPageComponent', () => {
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [FlightSearchPageComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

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
    const fixture = TestBed.createComponent(FlightSearchPageComponent);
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
    const fixture = TestBed.createComponent(FlightSearchPageComponent);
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
    const fixture = TestBed.createComponent(FlightSearchPageComponent);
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
    const fixture = TestBed.createComponent(FlightSearchPageComponent);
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
    const fixture = TestBed.createComponent(FlightSearchPageComponent);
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
    expect(host.textContent).toContain('ORY → LIS');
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
    const fixture = TestBed.createComponent(FlightSearchPageComponent);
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
