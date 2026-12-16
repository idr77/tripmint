import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { AirportService } from './airport.service';
import { AirportSuggestion } from '../models/airport.model';

describe('AirportService', () => {
  let service: AirportService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AirportService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('returns empty array without HTTP call when query has fewer than 2 chars', () => {
    let result: AirportSuggestion[] = [];
    service.searchAirports('p').subscribe((res) => (result = res));
    expect(result).toEqual([]);
    httpMock.expectNone('/api/v1/airports');
  });

  it('calls GET /api/v1/airports with trimmed query', () => {
    const mockSuggestions: AirportSuggestion[] = [
      { iataCode: 'PAR', name: 'Paris (Tous les aéroports)', cityName: 'Paris', countryCode: 'FR' },
    ];

    let result: AirportSuggestion[] = [];
    service.searchAirports('  par  ').subscribe((res) => (result = res));

    const req = httpMock.expectOne('/api/v1/airports?q=par');
    expect(req.request.method).toBe('GET');
    req.flush(mockSuggestions);

    expect(result).toEqual(mockSuggestions);
  });
});
