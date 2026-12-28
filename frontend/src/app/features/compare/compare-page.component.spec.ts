import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { TripCompareService } from '../../services/trip-compare.service';
import { ComparePageComponent } from './compare-page.component';

describe('ComparePageComponent', () => {
  it('submits multimodal search and displays ranked options with score', async () => {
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
            totalTripPrice: 118,
            currency: 'EUR',
            totalDurationMinutes: 280,
            stops: 0,
            score: 92.4,
          },
        ],
      }),
    );

    await TestBed.configureTestingModule({
      imports: [ComparePageComponent],
      providers: [{ provide: TripCompareService, useValue: { compare } }],
    }).compileComponents();

    const fixture: ComponentFixture<ComparePageComponent> =
      TestBed.createComponent(ComparePageComponent);
    fixture.detectChanges();

    const form = fixture.nativeElement.querySelector('form') as HTMLFormElement;
    form.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(compare).toHaveBeenCalledTimes(1);
    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Eurostar');
    expect(text).toContain('Train');
    expect(text).toContain('Score 92.4 / 100');
    expect(text).toContain('Mode dégradé : stub-stay');
  });

  it('blocks submission when no transport mode is selected', async () => {
    const compare = vi.fn();

    await TestBed.configureTestingModule({
      imports: [ComparePageComponent],
      providers: [{ provide: TripCompareService, useValue: { compare } }],
    }).compileComponents();

    const fixture: ComponentFixture<ComparePageComponent> =
      TestBed.createComponent(ComparePageComponent);
    fixture.detectChanges();

    const checkboxes = fixture.nativeElement.querySelectorAll(
      'input[type="checkbox"]',
    ) as NodeListOf<HTMLInputElement>;
    checkboxes[0].click(); // FLIGHT off
    checkboxes[1].click(); // TRAIN off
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
