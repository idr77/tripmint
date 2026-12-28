import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { TripCompareService } from '../../services/trip-compare.service';
import { ComparePageComponent } from './compare-page.component';

describe('ComparePageComponent', () => {
  it('submits multimodal search, opens detail panel with segments and booking link', async () => {
    const compare = vi.fn(() =>
      of({
        meta: {
          origin: 'PAR',
          destination: 'LON',
          departureDate: '2027-05-10',
          returnDate: '2027-05-14',
          nights: 4,
          passengers: 1,
          maxBudget: null,
          sortBy: 'BALANCED' as const,
          totalResults: 1,
          filteredOutByBudget: 0,
          degradedProviders: ['stub-stay'],
          dataSource: 'STUB_DEMO',
        },
        options: [
          {
            id: 'train-par-lon-direct',
            mode: 'TRAIN' as const,
            provider: 'stub-train',
            carrierName: 'Eurostar',
            transportPrice: 118,
            stayPrice: null,
            stayLabel: null,
            stayDetails: null,
            totalTripPrice: 118,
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
      }),
    );

    await TestBed.configureTestingModule({
      imports: [ComparePageComponent],
      providers: [provideRouter([]), { provide: TripCompareService, useValue: { compare } }],
    }).compileComponents();

    const fixture: ComponentFixture<ComparePageComponent> =
      TestBed.createComponent(ComparePageComponent);
    fixture.detectChanges();

    const form = fixture.nativeElement.querySelector('form') as HTMLFormElement;
    form.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(compare).toHaveBeenCalledTimes(1);
    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('Eurostar');
    expect(el.textContent).toContain('Score 92.4 / 100');
    expect(el.textContent).toContain('Mode démo simulé');
    expect(el.textContent).toContain('Mode dégradé : stub-stay');

    el.querySelector<HTMLButtonElement>('.detail-btn')?.click();
    fixture.detectChanges();

    expect(el.querySelector('.detail-panel')).toBeTruthy();
    expect(el.textContent).toContain('ES 9009');
    expect(el.textContent).toContain('Voir & réserver le train');
  });

  it('blocks submission when no transport mode is selected', async () => {
    const compare = vi.fn();

    await TestBed.configureTestingModule({
      imports: [ComparePageComponent],
      providers: [provideRouter([]), { provide: TripCompareService, useValue: { compare } }],
    }).compileComponents();

    const fixture: ComponentFixture<ComparePageComponent> =
      TestBed.createComponent(ComparePageComponent);
    fixture.detectChanges();

    const checkboxes = fixture.nativeElement.querySelectorAll(
      'input[type="checkbox"]',
    ) as NodeListOf<HTMLInputElement>;
    checkboxes[0].click(); // FLIGHT off
    checkboxes[1].click(); // TRAIN off
    checkboxes[2].click(); // BUS off
    fixture.detectChanges();

    const form = fixture.nativeElement.querySelector('form') as HTMLFormElement;
    form.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(compare).not.toHaveBeenCalled();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Sélectionnez au moins un mode de transport',
    );
  });
});
