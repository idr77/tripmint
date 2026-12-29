import { describe, expect, it } from 'vitest';
import { StayOption, TripCompareOption } from '../../models/trip-compare.model';
import {
  computeMinLayoverMinutes,
  DEFAULT_MULTIMODAL_FILTERS,
  filterMultimodalOptions,
  filterStayOptions,
  matchesTimeWindow,
} from './multimodal-filters.utils';

function makeOption(overrides: Partial<TripCompareOption>): TripCompareOption {
  return {
    id: 'opt-1',
    mode: 'TRAIN',
    provider: 'stub',
    carrierName: 'Carrier',
    transportPrice: 100,
    stayPrice: null,
    stayLabel: null,
    stayDetails: null,
    totalTripPrice: 100,
    currency: 'EUR',
    totalDurationMinutes: 180,
    stops: 0,
    score: 80,
    segments: [
      {
        originCode: 'PAR',
        destinationCode: 'LON',
        departureAt: '2027-05-10T08:15:00Z',
        arrivalAt: '2027-05-10T10:35:00Z',
        durationMinutes: 140,
        carrierName: 'Eurostar',
        serviceNumber: 'ES9009',
      },
    ],
    bookingLinks: [],
    ...overrides,
  };
}

describe('multimodal-filters utils', () => {
  it('matches morning, afternoon and evening windows', () => {
    expect(matchesTimeWindow('2027-05-10T08:15:00Z', 'MORNING')).toBe(true);
    expect(matchesTimeWindow('2027-05-10T14:00:00Z', 'AFTERNOON')).toBe(true);
    expect(matchesTimeWindow('2027-05-10T21:30:00Z', 'EVENING')).toBe(true);
    expect(matchesTimeWindow('2027-05-10T02:00:00Z', 'EVENING')).toBe(true);
    expect(matchesTimeWindow('2027-05-10T14:00:00Z', 'MORNING')).toBe(false);
  });

  it('computes shortest same-leg layover and ignores round-trip gap > 12h', () => {
    expect(computeMinLayoverMinutes(makeOption({}).segments)).toBeNull();

    const roundTripDirect = [
      {
        originCode: 'PAR',
        destinationCode: 'LON',
        departureAt: '2027-05-10T08:00:00Z',
        arrivalAt: '2027-05-10T10:00:00Z',
        durationMinutes: 120,
        carrierName: 'Eurostar',
        serviceNumber: 'ES1',
      },
      {
        originCode: 'LON',
        destinationCode: 'PAR',
        departureAt: '2027-05-14T18:00:00Z',
        arrivalAt: '2027-05-14T20:00:00Z',
        durationMinutes: 120,
        carrierName: 'Eurostar',
        serviceNumber: 'ES2',
      },
    ];
    expect(computeMinLayoverMinutes(roundTripDirect)).toBeNull();

    const withShortConnection = [
      ...roundTripDirect.slice(0, 1),
      {
        originCode: 'LON',
        destinationCode: 'EDI',
        departureAt: '2027-05-10T10:40:00Z',
        arrivalAt: '2027-05-10T14:00:00Z',
        durationMinutes: 200,
        carrierName: 'LNER',
        serviceNumber: 'LN2',
      },
    ];
    expect(computeMinLayoverMinutes(withShortConnection)).toBe(40);
  });

  it('filters options by time window, maxStops, and minConnectionMinutes while keeping direct routes', () => {
    const morningDirect = makeOption({ id: 'morning-direct', stops: 0 });
    const eveningShortLayover = makeOption({
      id: 'evening-short',
      stops: 1,
      segments: [
        {
          originCode: 'PAR',
          destinationCode: 'LYS',
          departureAt: '2027-05-10T19:00:00Z',
          arrivalAt: '2027-05-10T21:00:00Z',
          durationMinutes: 120,
          carrierName: 'TGV',
          serviceNumber: 'TGV1',
        },
        {
          originCode: 'LYS',
          destinationCode: 'MRS',
          departureAt: '2027-05-10T21:25:00Z',
          arrivalAt: '2027-05-10T23:00:00Z',
          durationMinutes: 95,
          carrierName: 'TGV',
          serviceNumber: 'TGV2',
        },
      ],
    });

    const all = [morningDirect, eveningShortLayover];
    expect(filterMultimodalOptions(all, DEFAULT_MULTIMODAL_FILTERS).length).toBe(2);
    expect(
      filterMultimodalOptions(all, { ...DEFAULT_MULTIMODAL_FILTERS, departureWindow: 'MORNING' }).map(
        (o) => o.id,
      ),
    ).toEqual(['morning-direct']);
    expect(
      filterMultimodalOptions(all, { ...DEFAULT_MULTIMODAL_FILTERS, maxStops: 0 }).map((o) => o.id),
    ).toEqual(['morning-direct']);
    expect(
      filterMultimodalOptions(all, { ...DEFAULT_MULTIMODAL_FILTERS, minConnectionMinutes: 45 }).map(
        (o) => o.id,
      ),
    ).toEqual(['morning-direct']);
  });

  it('filters stay options by freeCancellation', () => {
    const stays: StayOption[] = [
      {
        id: 's1',
        propertyName: 'NoCancel',
        category: 'Hotel',
        neighborhood: 'Center',
        nightlyPrice: 80,
        rooms: 1,
        nights: 2,
        totalPrice: 160,
        currency: 'EUR',
        rating: 8.0,
        reviewCount: 100,
        freeCancellation: false,
        bookingUrl: 'https://example.com',
        priceType: 'DEMO',
      },
      {
        id: 's2',
        propertyName: 'FreeCancel',
        category: 'Hotel',
        neighborhood: 'Center',
        nightlyPrice: 95,
        rooms: 1,
        nights: 2,
        totalPrice: 190,
        currency: 'EUR',
        rating: 8.5,
        reviewCount: 200,
        freeCancellation: true,
        bookingUrl: 'https://example.com',
        priceType: 'DEMO',
      },
    ];
    expect(filterStayOptions(stays, false).length).toBe(2);
    expect(filterStayOptions(stays, true).map((s) => s.id)).toEqual(['s2']);
  });
});
