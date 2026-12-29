import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';
import { TripCompareResponse } from '../../models/trip-compare.model';
import { TripCompareResultsComponent } from './trip-compare-results.component';

function sampleCompareResponse(): TripCompareResponse {
  return {
    meta: {
      origin: 'PAR',
      destination: 'LON',
      departureDate: '2027-05-10',
      returnDate: '2027-05-14',
      nights: 4,
      passengers: 1,
      maxBudget: null,
      sortBy: 'BALANCED',
      totalResults: 1,
      filteredOutByBudget: 0,
      degradedProviders: ['stub-stay'],
      dataSource: 'HYBRID_NAVITIA',
      checkedAt: '2027-05-01T10:15:00Z',
      originCodes: ['PAR', 'GVA'],
    },
    options: [
      {
        id: 'train-par-lon-direct',
        mode: 'TRAIN',
        provider: 'navitia-sncf',
        carrierName: 'Eurostar',
        originCode: 'GVA',
        transportPrice: 118,
        stayPrice: 200,
        stayLabel: 'Hôtel 3* (2 nuits)',
        stayDetails: null,
        totalTripPrice: 318,
        currency: 'EUR',
        totalDurationMinutes: 280,
        stops: 0,
        score: 92.4,
        priceType: 'ESTIMATED',
        estimatedCo2Kg: 4.2,
        doorToDoorMinutes: 360,
        segments: [
          {
            originCode: 'PAR',
            destinationCode: 'LON',
            departureAt: '2027-05-10T08:13',
            arrivalAt: '2027-05-10T10:33',
            durationMinutes: 140,
            carrierName: 'Eurostar',
            serviceNumber: 'ES 9009',
          },
        ],
        bookingLinks: [
          {
            partner: 'Trainline',
            label: 'Voir & réserver le train',
            url: 'https://www.thetrainline.com/book/results?origin=PAR&destination=LON',
          },
        ],
      },
    ],
    stayOptions: [
      {
        id: 'stay-lon-value',
        propertyName: 'Mint Express',
        category: 'Hôtel 3*',
        neighborhood: 'Bloomsbury',
        nightlyPrice: 80,
        rooms: 1,
        nights: 2,
        totalPrice: 160,
        currency: 'EUR',
        rating: 8.1,
        reviewCount: 220,
        freeCancellation: false,
        bookingUrl: 'https://www.booking.com/searchresults.html?ss=LON',
        priceType: 'DEMO',
      },
      {
        id: 'stay-lon-standard',
        propertyName: 'Mint Bloomsbury',
        category: 'Hôtel 3*',
        neighborhood: 'Bloomsbury',
        nightlyPrice: 100,
        rooms: 1,
        nights: 2,
        totalPrice: 200,
        currency: 'EUR',
        rating: 8.8,
        reviewCount: 510,
        freeCancellation: true,
        bookingUrl: 'https://www.booking.com/searchresults.html?ss=LON',
        priceType: 'DEMO',
      },
    ],
  };
}

describe('TripCompareResultsComponent', () => {
  it('renders priceType, Navitia source, and recalculates total price when switching stay options', async () => {
    await TestBed.configureTestingModule({
      imports: [TripCompareResultsComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    const fixture: ComponentFixture<TripCompareResultsComponent> = TestBed.createComponent(
      TripCompareResultsComponent,
    );
    fixture.componentRef.setInput('response', sampleCompareResponse());
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('Eurostar');
    expect(el.textContent).toContain('Score 92.4 / 100');
    expect(el.textContent).toContain('4,2 kg CO₂');
    expect(el.textContent).toContain('Porte-à-porte : 6h');
    expect(el.textContent).toContain('Prix estimé');
    expect(el.textContent).toContain('Open Data SNCF / Navitia');
    expect(el.textContent).toContain('Départs comparés : Paris (PAR), Genève (GVA)');
    expect(el.textContent).toContain('Départ Genève (GVA)');
    expect(el.textContent).toContain('Mode dégradé : stub-stay');

    el.querySelector<HTMLButtonElement>('.detail-btn')?.click();
    fixture.detectChanges();

    expect(el.querySelector('.detail-panel')).toBeTruthy();
    expect(el.textContent).toContain('10 mai · 08:13 → 10:33');
    expect(el.textContent).toContain('Paris (PAR) → Londres (LON)');
    expect(el.textContent).toContain('ES 9009');
    expect(el.textContent).toContain('Voir & réserver le train');
    expect(el.textContent).toContain('Annulation gratuite');

    const stayCards = el.querySelectorAll<HTMLButtonElement>('.stay-option-card');
    expect(stayCards.length).toBe(2);
    stayCards[0].click(); // switch to 160 € stay
    fixture.detectChanges();
    expect(el.textContent).toContain('278'); // 118 + 160
  });
});
