import { describe, expect, it } from 'vitest';
import { TripCompareOption } from '../../models/trip-compare.model';
import {
  applyHiddenCostsToCompare,
  computeHiddenCosts,
  DEFAULT_HIDDEN_COSTS,
} from './hidden-costs.utils';

function makeOption(overrides: Partial<TripCompareOption>): TripCompareOption {
  return {
    id: 'opt-1',
    mode: 'FLIGHT',
    provider: 'stub',
    carrierName: 'Carrier',
    transportPrice: 100,
    stayPrice: null,
    stayLabel: null,
    stayDetails: null,
    totalTripPrice: 100,
    currency: 'EUR',
    totalDurationMinutes: 120,
    stops: 0,
    score: 80,
    segments: [],
    bookingLinks: [],
    ...overrides,
  };
}

describe('hidden-costs utils', () => {
  it('computes flight, bus and train fees for one-way and round-trip', () => {
    const full = { includeCabinBag: true, includeCheckedBag: true, includeAirportTransfer: true };

    expect(computeHiddenCosts('TRAIN', 2, true, full).totalExtra).toBe(0);
    expect(computeHiddenCosts('BUS', 2, true, full)).toEqual({
      cabinBag: 0,
      checkedBag: 40,
      airportTransfer: 0,
      totalExtra: 40,
    });
    expect(computeHiddenCosts('FLIGHT', 1, false, full)).toEqual({
      cabinBag: 25,
      checkedBag: 45,
      airportTransfer: 18,
      totalExtra: 88,
    });
    expect(computeHiddenCosts('FLIGHT', 2, true, full).totalExtra).toBe(352);
  });

  it('re-sorts cheapest options and filters by maxBudget when realistic fees are active', () => {
    const flight = makeOption({ id: 'flight', mode: 'FLIGHT', totalTripPrice: 90, score: 90 });
    const train = makeOption({ id: 'train', mode: 'TRAIN', totalTripPrice: 120, score: 75 });

    const unchanged = applyHiddenCostsToCompare(
      [flight, train],
      DEFAULT_HIDDEN_COSTS,
      1,
      false,
      150,
      'CHEAPEST',
    );
    expect(unchanged.items.map((i) => i.option.id)).toEqual(['flight', 'train']);
    expect(unchanged.filteredOutByRealisticBudget).toBe(0);

    const adjusted = applyHiddenCostsToCompare(
      [flight, train],
      { includeCabinBag: true, includeCheckedBag: true, includeAirportTransfer: false },
      1,
      false,
      150,
      'CHEAPEST',
    );
    expect(adjusted.filteredOutByRealisticBudget).toBe(1);
    expect(adjusted.items.map((i) => i.option.id)).toEqual(['train']);
    expect(adjusted.items[0].adjustedTotalTripPrice).toBe(120);

    const noBudget = applyHiddenCostsToCompare(
      [flight, train],
      { includeCabinBag: true, includeCheckedBag: true, includeAirportTransfer: false },
      1,
      false,
      null,
      'CHEAPEST',
    );
    expect(noBudget.items.map((i) => i.option.id)).toEqual(['train', 'flight']);
    expect(noBudget.items[1].adjustedTotalTripPrice).toBe(160);
  });
});
