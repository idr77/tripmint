import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { SavedSearch, SavedSearchRequest } from '../models/saved-search.model';
import { SavedSearchService } from './saved-search.service';

const SAVED_SEARCH: SavedSearch = {
  id: 7,
  label: 'Lisbonne printemps',
  searchMode: 'FLEXIBLE',
  origin: 'PAR',
  destination: 'LIS',
  departureDate: null,
  returnDate: null,
  windowStartDate: '2027-03-10',
  windowEndDate: '2027-03-20',
  stayDurationDays: 5,
  passengers: 1,
  cabinClass: 'ECONOMY',
  maxStops: 1,
  targetPrice: 160,
  active: true,
  lastCheckedPrice: 148.5,
  lastCheckedAt: '2026-12-10T06:00:12Z',
  unreadAlertsCount: 1,
  createdAt: '2026-12-09T10:00:00Z',
};

describe('SavedSearchService', () => {
  let service: SavedSearchService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(SavedSearchService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('lists saved searches via GET /api/v1/saved-searches', () => {
    let result: SavedSearch[] | undefined;
    service.list().subscribe((res) => (result = res));

    const req = httpMock.expectOne('/api/v1/saved-searches');
    expect(req.request.method).toBe('GET');
    req.flush([SAVED_SEARCH]);

    expect(result).toEqual([SAVED_SEARCH]);
  });

  it('creates a saved search via POST /api/v1/saved-searches with the payload', () => {
    const payload: SavedSearchRequest = {
      label: 'Lisbonne printemps',
      searchMode: 'FLEXIBLE',
      origin: 'PAR',
      destination: 'LIS',
      windowStartDate: '2027-03-10',
      windowEndDate: '2027-03-20',
      stayDurationDays: 5,
      passengers: 1,
      cabinClass: 'ECONOMY',
      maxStops: 1,
      targetPrice: 160,
    };
    let result: SavedSearch | undefined;
    service.create(payload).subscribe((res) => (result = res));

    const req = httpMock.expectOne('/api/v1/saved-searches');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(payload);
    req.flush(SAVED_SEARCH);

    expect(result).toEqual(SAVED_SEARCH);
  });

  it('patches targetPrice and active via PATCH /api/v1/saved-searches/{id}', () => {
    let result: SavedSearch | undefined;
    service.update(7, { targetPrice: 150 }).subscribe((res) => (result = res));

    const req = httpMock.expectOne('/api/v1/saved-searches/7');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ targetPrice: 150 });
    req.flush({ ...SAVED_SEARCH, targetPrice: 150 });

    expect(result?.targetPrice).toBe(150);
  });

  it('deletes a saved search via DELETE /api/v1/saved-searches/{id}', () => {
    let completed = false;
    service.delete(7).subscribe({ next: () => (completed = true) });

    const req = httpMock.expectOne('/api/v1/saved-searches/7');
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });

    expect(completed).toBe(true);
  });
});
