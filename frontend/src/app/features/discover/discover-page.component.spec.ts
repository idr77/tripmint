import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { DiscoverResponse } from '../../models/discover.model';
import { DiscoverService } from '../../services/discover.service';
import { DiscoverPageComponent } from './discover-page.component';

function sampleResponse(): DiscoverResponse {
  return {
    origin: 'PAR',
    departureDate: '2027-06-10',
    returnDate: '2027-06-14',
    maxBudget: 250,
    currency: 'EUR',
    evaluatedDestinations: 8,
    matchedDestinations: 2,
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
        bookingUrl: 'https://example.com/lon',
      },
      {
        destinationCode: 'LIS',
        destinationName: 'Lisbon',
        countryCode: 'PT',
        bestMode: 'FLIGHT',
        carrierName: 'TAP',
        totalTripPrice: 189,
        transportPrice: 189,
        stayPrice: null,
        currency: 'EUR',
        totalDurationMinutes: 160,
        stops: 0,
        estimatedCo2Kg: 120.5,
        score: 78.1,
        bookingUrl: 'https://example.com/lis',
      },
    ],
  };
}

describe('DiscoverPageComponent', () => {
  const discoverMock = vi.fn();
  let fixture: ComponentFixture<DiscoverPageComponent>;

  beforeEach(async () => {
    discoverMock.mockReset();
    await TestBed.configureTestingModule({
      imports: [DiscoverPageComponent],
      providers: [
        provideRouter([]),
        { provide: DiscoverService, useValue: { discover: discoverMock } },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(DiscoverPageComponent);
    fixture.detectChanges();
  });

  it('submits the form and renders sorted destination cards with /search links', () => {
    discoverMock.mockReturnValue(of(sampleResponse()));

    const el = fixture.nativeElement as HTMLElement;
    el.querySelector('form')?.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(discoverMock).toHaveBeenCalledTimes(1);
    expect(discoverMock).toHaveBeenCalledWith(
      expect.objectContaining({
        origin: 'PAR',
        passengers: 1,
        maxBudget: 250,
        includeModes: ['FLIGHT', 'TRAIN', 'BUS'],
        includeStay: false,
        sortBy: 'CHEAPEST',
      }),
    );

    const cards = el.querySelectorAll('.dest-card');
    expect(cards.length).toBe(2);
    expect(cards[0].textContent).toContain('Londres (LON)');
    expect(cards[0].textContent).toContain('Train');
    expect(cards[0].textContent).toContain('Eurostar');
    expect(cards[0].textContent).toContain('2h 20');
    expect(cards[0].textContent).toContain('4.2 kg CO₂');
    expect(cards[1].textContent).toContain('Lisbonne (LIS)');

    const href = cards[0].querySelector<HTMLAnchorElement>('a.card-cta')?.getAttribute('href') ?? '';
    expect(href).toContain('/search');
    expect(href).toContain('mode=fixed');
    expect(href).toContain('origin=PAR');
    expect(href).toContain('destination=LON');
    expect(href).toContain('maxBudget=250');
  });

  it('shows empty state when no destination fits within budget', () => {
    discoverMock.mockReturnValue(
      of({
        ...sampleResponse(),
        matchedDestinations: 0,
        destinations: [],
      }),
    );

    const el = fixture.nativeElement as HTMLElement;
    el.querySelector('form')?.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(el.textContent).toContain('Aucune destination sous ce budget');
    expect(el.querySelectorAll('.dest-card').length).toBe(0);
  });

  it('shows error state when discover request fails', () => {
    discoverMock.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 502,
            error: { message: 'Provider unavailable' },
          }),
      ),
    );

    const el = fixture.nativeElement as HTMLElement;
    el.querySelector('form')?.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(el.textContent).toContain('Impossible d’explorer les destinations');
    expect(el.textContent).toContain('Provider unavailable');
  });
});
