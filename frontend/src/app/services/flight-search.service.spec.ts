import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { FlightSearchRequest, FlightSearchResponse } from '../models/flight-search.model';
import { FlightSearchService } from './flight-search.service';

describe('FlightSearchService', () => {
  let service: FlightSearchService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(FlightSearchService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('sends POST /api/v1/flights/search with the search payload', () => {
    const payload: FlightSearchRequest = {
      origin: 'CDG',
      destination: 'LIS',
      departureDate: '2026-12-15',
      returnDate: '2026-12-20',
      passengers: 1,
      maxBudget: 250,
      cabinClass: 'ECONOMY',
      maxStops: 1,
    };

    const mockResponse: FlightSearchResponse = {
      meta: {
        origin: 'CDG',
        destination: 'LIS',
        departureDate: '2026-12-15',
        returnDate: '2026-12-20',
        passengers: 1,
        maxBudget: 250,
        provider: 'duffel',
        totalReturned: 0,
        filteredOutByBudget: 0,
        cheapestAvailablePrice: null,
        currency: 'EUR',
        searchedAt: '2026-11-26T15:30:00Z',
      },
      offers: [],
    };

    let actual: FlightSearchResponse | undefined;
    service.search(payload).subscribe((res) => (actual = res));

    const req = httpMock.expectOne('/api/v1/flights/search');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(payload);
    req.flush(mockResponse);

    expect(actual).toEqual(mockResponse);
  });
});
