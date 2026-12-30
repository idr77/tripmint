import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { DiscoverRequest, DiscoverResponse } from '../models/discover.model';
import { DiscoverService } from './discover.service';

describe('DiscoverService', () => {
  let service: DiscoverService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(DiscoverService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('posts discover request to /api/v1/discover', () => {
    const request: DiscoverRequest = {
      origin: 'PAR',
      departureDate: '2027-06-10',
      returnDate: '2027-06-14',
      passengers: 1,
      maxBudget: 250,
      includeModes: ['FLIGHT', 'TRAIN', 'BUS'],
      includeStay: false,
      sortBy: 'CHEAPEST',
    };
    const mockResponse: DiscoverResponse = {
      origin: 'PAR',
      departureDate: '2027-06-10',
      returnDate: '2027-06-14',
      maxBudget: 250,
      currency: 'EUR',
      evaluatedDestinations: 8,
      matchedDestinations: 1,
      destinations: [
        {
          destinationCode: 'LON',
          destinationName: 'London',
          countryCode: 'GB',
          bestMode: 'TRAIN',
          carrierName: 'Eurostar',
          totalTripPrice: 112.5,
          transportPrice: 112.5,
          stayPrice: null,
          currency: 'EUR',
          totalDurationMinutes: 140,
          stops: 0,
          estimatedCo2Kg: 4.2,
          score: 92.4,
          bookingUrl: 'https://www.thetrainline.com/book/results?origin=PAR&destination=LON',
        },
      ],
    };
    let actual: DiscoverResponse | undefined;

    service.discover(request).subscribe((res) => (actual = res));

    const req = httpMock.expectOne('/api/v1/discover');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(request);
    req.flush(mockResponse);
    expect(actual).toEqual(mockResponse);
  });
});
