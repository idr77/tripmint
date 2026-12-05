import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { FlightSearchResponse } from '../../models/flight-search.model';
import { FlightSearchPageComponent } from './flight-search-page.component';
import { addDaysIso } from './flight-search.validators';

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

  it('shows loading state, renders sorted offers, and opens the detail drawer on click', async () => {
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
    await fixture.whenStable();

    const host = fixture.nativeElement as HTMLElement;
    expect(submitButton.disabled).toBe(false);
    expect(host.textContent).toContain('Duffel Airways');
    expect(host.textContent).toContain('Source : duffel');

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
    await fixture.whenStable();

    expect(host.textContent).toContain('Duffel Airways');
  });
});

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
