import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';
import {
  FlexibleTripCompareResponse,
  FlexibleTripCompareSlot,
} from '../../models/flexible-compare.model';
import { FlexibleCompareResultsComponent } from './flexible-compare-results.component';

function sampleResponse(overrides?: Partial<FlexibleTripCompareResponse>): FlexibleTripCompareResponse {
  return {
    meta: {
      origin: 'PAR',
      destination: 'LON',
      windowStartDate: '2027-05-10',
      windowEndDate: '2027-05-14',
      stayDurationDays: 2,
      passengers: 1,
      maxBudget: 150,
      includeModes: ['FLIGHT', 'TRAIN', 'BUS'],
      sortBy: 'CHEAPEST',
      evaluatedSlots: 3,
      returnedSlots: 2,
      filteredOutByBudget: 1,
      failedSlots: 0,
      currency: 'EUR',
      dataSource: 'STUB_DEMO',
      checkedAt: '2027-05-01T10:00:00Z',
      originCodes: ['PAR'],
    },
    slots: [
      {
        departureDate: '2027-05-10',
        returnDate: '2027-05-12',
        budgetDelta: -32,
        matchingOptionsCount: 3,
        bestOption: {
          id: 'train-1',
          mode: 'TRAIN',
          provider: 'stub-train',
          carrierName: 'Eurostar',
          transportPrice: 118,
          stayPrice: null,
          stayLabel: null,
          stayDetails: null,
          totalTripPrice: 118,
          currency: 'EUR',
          totalDurationMinutes: 140,
          stops: 0,
          score: 92.4,
          segments: [],
          bookingLinks: [],
          estimatedCo2Kg: 4.2,
        },
      },
      {
        departureDate: '2027-05-11',
        returnDate: null,
        budgetDelta: 0,
        matchingOptionsCount: 1,
        bestOption: {
          id: 'flight-2',
          mode: 'FLIGHT',
          provider: 'stub-flight',
          carrierName: 'Air France',
          transportPrice: 150,
          stayPrice: null,
          stayLabel: null,
          stayDetails: null,
          totalTripPrice: 150,
          currency: 'EUR',
          totalDurationMinutes: 80,
          stops: 1,
          score: 80.1,
          segments: [],
          bookingLinks: [],
          estimatedCo2Kg: 0,
        },
      },
    ],
    ...overrides,
  };
}

describe('FlexibleCompareResultsComponent', () => {
  it('renders slots with mode badges, CO2 only when > 0, budget delta, and emits viewAllForSlot', async () => {
    await TestBed.configureTestingModule({
      imports: [FlexibleCompareResultsComponent],
    }).compileComponents();

    const fixture: ComponentFixture<FlexibleCompareResultsComponent> = TestBed.createComponent(
      FlexibleCompareResultsComponent,
    );
    const data = sampleResponse();
    fixture.componentRef.setInput('response', data);

    const emitted: FlexibleTripCompareSlot[] = [];
    fixture.componentInstance.viewAllForSlot.subscribe((slot) => emitted.push(slot));
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('2 créneau(x) retenu(s) sur 3 explorés');
    expect(el.textContent).toContain('(1 écartée(s) par le budget)');
    expect(el.querySelector('.partial-warning')).toBeNull();
    expect(el.textContent).toContain('Train');
    expect(el.textContent).toContain('Avion');
    expect(el.textContent).toContain('Eurostar');
    expect(el.textContent).toContain('Air France');
    expect(el.textContent).toContain('4,2 kg CO₂');
    expect(el.querySelectorAll('.eco-pill').length).toBe(1);
    expect(el.textContent).toContain('sous budget');
    expect(el.textContent).toContain('Budget exact');
    expect(el.textContent).toContain('Aller simple');
    expect(el.textContent).toContain('1 escale');

    const buttons = el.querySelectorAll<HTMLButtonElement>('.slot-btn');
    expect(buttons.length).toBe(2);
    buttons[0].click();
    expect(emitted).toEqual([data.slots[0]]);
  });

  it('renders partial failure warning when failedSlots > 0', async () => {
    await TestBed.configureTestingModule({
      imports: [FlexibleCompareResultsComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(FlexibleCompareResultsComponent);
    const base = sampleResponse();
    fixture.componentRef.setInput(
      'response',
      sampleResponse({ meta: { ...base.meta, failedSlots: 2 } }),
    );
    fixture.detectChanges();

    const warning = (fixture.nativeElement as HTMLElement).querySelector('.partial-warning');
    expect(warning?.textContent).toContain('2 créneau(x) ignoré(s)');
  });

  it('renders empty state when no slots match', async () => {
    await TestBed.configureTestingModule({
      imports: [FlexibleCompareResultsComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(FlexibleCompareResultsComponent);
    const base = sampleResponse();
    fixture.componentRef.setInput(
      'response',
      sampleResponse({ meta: { ...base.meta, returnedSlots: 0 }, slots: [] }),
    );
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('.empty-state')).toBeTruthy();
    expect(el.textContent).toContain('Aucun créneau multi-modal sous votre budget');
  });
});
