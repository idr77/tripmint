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
      dataSource: 'STUB_DEMO',
    },
    options: [
      {
        id: 'train-par-lon-direct',
        mode: 'TRAIN',
        provider: 'stub-train',
        carrierName: 'Eurostar',
        transportPrice: 118,
        stayPrice: 200,
        stayLabel: 'Hôtel 3* (2 nuits)',
        stayDetails: {
          label: 'Hôtel 3* (2 nuits)',
          propertyName: 'Mint Bloomsbury',
          category: 'Hôtel 3*',
          neighborhood: 'Bloomsbury',
          nightlyPrice: 100,
          rooms: 1,
          nights: 2,
          totalPrice: 200,
          currency: 'EUR',
        },
        totalTripPrice: 318,
        currency: 'EUR',
        totalDurationMinutes: 280,
        stops: 0,
        score: 92.4,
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
  };
}

describe('TripCompareResultsComponent', () => {
  it('renders multimodal options and opens the slide-over detail drawer with segments, stay and booking link', async () => {
    await TestBed.configureTestingModule({
      imports: [TripCompareResultsComponent],
    }).compileComponents();

    const fixture: ComponentFixture<TripCompareResultsComponent> = TestBed.createComponent(
      TripCompareResultsComponent,
    );
    fixture.componentRef.setInput('response', sampleCompareResponse());
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('Eurostar');
    expect(el.textContent).toContain('Score 92.4 / 100');
    expect(el.textContent).toContain('Mode dégradé : stub-stay');

    el.querySelector<HTMLButtonElement>('.detail-btn')?.click();
    fixture.detectChanges();

    expect(el.querySelector('.detail-panel')).toBeTruthy();
    expect(el.textContent).toContain('ES 9009');
    expect(el.textContent).toContain('Mint Bloomsbury');
    expect(el.textContent).toContain('Voir & réserver le train');
  });
});
