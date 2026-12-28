import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { TripCompareRequest, TripCompareResponse } from '../models/trip-compare.model';
import { TripCompareService } from './trip-compare.service';

describe('TripCompareService', () => {
  let service: TripCompareService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(TripCompareService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('posts comparison request to /api/v1/trips/compare', () => {
    const request: TripCompareRequest = {
      origin: 'PAR',
      destination: 'LON',
      departureDate: '2027-05-10',
      returnDate: '2027-05-14',
      passengers: 1,
      includeModes: ['FLIGHT', 'TRAIN'],
      includeStay: true,
      maxBudget: 550,
      sortBy: 'BALANCED',
    };
    const mockResponse: TripCompareResponse = {
      meta: {
        origin: 'PAR',
        destination: 'LON',
        departureDate: '2027-05-10',
        returnDate: '2027-05-14',
        nights: 4,
        passengers: 1,
        maxBudget: 550,
        sortBy: 'BALANCED',
        totalResults: 0,
        filteredOutByBudget: 0,
        degradedProviders: [],
        dataSource: 'STUB_DEMO',
      },
      options: [],
    };
    let actual: TripCompareResponse | undefined;

    service.compare(request).subscribe((res) => (actual = res));

    const req = httpMock.expectOne('/api/v1/trips/compare');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(request);
    req.flush(mockResponse);
    expect(actual).toEqual(mockResponse);
  });
});
