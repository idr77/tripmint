import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { PricingService } from './pricing.service';

describe('PricingService', () => {
  let service: PricingService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(PricingService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('calls GET /api/v1/pricing/trends with normalized query params', () => {
    let verdict: string | undefined;
    service
      .getTrend({
        origin: 'par',
        destination: 'lis',
        cabinClass: 'ECONOMY',
        currentPrice: 148.5,
        windowDays: 30,
      })
      .subscribe((res) => {
        verdict = res.verdict;
      });

    const req = httpMock.expectOne(
      (r) =>
        r.url === '/api/v1/pricing/trends' &&
        r.params.get('origin') === 'PAR' &&
        r.params.get('destination') === 'LIS' &&
        r.params.get('cabinClass') === 'ECONOMY' &&
        r.params.get('currentPrice') === '148.50' &&
        r.params.get('windowDays') === '30',
    );
    expect(req.request.method).toBe('GET');

    req.flush({
      origin: 'PAR',
      destination: 'LIS',
      cabinClass: 'ECONOMY',
      currency: 'EUR',
      windowDays: 30,
      sampleCount: 5,
      avgPrice: 180,
      minPrice: 150,
      maxPrice: 210,
      rollingAvg7d: 175,
      currentPrice: 148.5,
      deltaFromAvg: -31.5,
      deltaPercent: -17.5,
      verdict: 'GOOD_DEAL',
      points: [],
    });

    expect(verdict).toBe('GOOD_DEAL');
  });
});
