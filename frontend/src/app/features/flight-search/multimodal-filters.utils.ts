import {
  StayOption,
  TransportSegment,
  TripCompareOption,
} from '../../models/trip-compare.model';

export type TimeWindow = 'ALL' | 'MORNING' | 'AFTERNOON' | 'EVENING';

export interface MultimodalFilters {
  readonly departureWindow: TimeWindow;
  readonly arrivalWindow: TimeWindow;
  readonly maxStops: number | null;
  readonly minConnectionMinutes: number | null;
  readonly freeCancellationOnly: boolean;
}

export const DEFAULT_MULTIMODAL_FILTERS: MultimodalFilters = {
  departureWindow: 'ALL',
  arrivalWindow: 'ALL',
  maxStops: null,
  minConnectionMinutes: null,
  freeCancellationOnly: false,
};

export function countActiveFilters(filters: MultimodalFilters): number {
  let count = 0;
  if (filters.departureWindow !== 'ALL') {
    count++;
  }
  if (filters.arrivalWindow !== 'ALL') {
    count++;
  }
  if (filters.maxStops !== null) {
    count++;
  }
  if (filters.minConnectionMinutes !== null) {
    count++;
  }
  if (filters.freeCancellationOnly) {
    count++;
  }
  return count;
}

function extractHour(isoDateTime: string): number | null {
  const match = /T(\d{2}):\d{2}/.exec(isoDateTime);
  if (match) {
    const parsed = Number(match[1]);
    return Number.isFinite(parsed) ? parsed : null;
  }
  const date = new Date(isoDateTime);
  return Number.isNaN(date.getTime()) ? null : date.getHours();
}

export function matchesTimeWindow(isoDateTime: string, window: TimeWindow): boolean {
  if (window === 'ALL') {
    return true;
  }
  const hour = extractHour(isoDateTime);
  if (hour === null) {
    return true;
  }
  switch (window) {
    case 'MORNING':
      return hour >= 5 && hour < 12;
    case 'AFTERNOON':
      return hour >= 12 && hour < 18;
    case 'EVENING':
      return hour >= 18 || hour < 5;
  }
}

/**
 * Computes the shortest positive layover between consecutive segments of the same leg.
 * Gaps longer than 12 hours are treated as outbound/return separation and ignored.
 * Returns null when there are no same-leg connections (direct itinerary).
 */
export function computeMinLayoverMinutes(segments: readonly TransportSegment[]): number | null {
  if (segments.length < 2) {
    return null;
  }
  let minLayover: number | null = null;
  for (let i = 0; i < segments.length - 1; i++) {
    const prevArrival = new Date(segments[i].arrivalAt).getTime();
    const nextDeparture = new Date(segments[i + 1].departureAt).getTime();
    if (Number.isNaN(prevArrival) || Number.isNaN(nextDeparture)) {
      continue;
    }
    const diffMinutes = Math.round((nextDeparture - prevArrival) / 60000);
    if (diffMinutes < 0 || diffMinutes > 720) {
      continue;
    }
    if (minLayover === null || diffMinutes < minLayover) {
      minLayover = diffMinutes;
    }
  }
  return minLayover;
}

function findOutboundArrival(segments: readonly TransportSegment[]): string | null {
  if (segments.length === 0) {
    return null;
  }
  for (let i = 0; i < segments.length - 1; i++) {
    const prevArrival = new Date(segments[i].arrivalAt).getTime();
    const nextDeparture = new Date(segments[i + 1].departureAt).getTime();
    if (!Number.isNaN(prevArrival) && !Number.isNaN(nextDeparture)) {
      const diffMinutes = (nextDeparture - prevArrival) / 60000;
      if (diffMinutes > 720) {
        return segments[i].arrivalAt;
      }
    }
  }
  return segments[segments.length - 1].arrivalAt;
}

export function filterMultimodalOptions(
  options: readonly TripCompareOption[],
  filters: MultimodalFilters,
): readonly TripCompareOption[] {
  if (
    filters.departureWindow === 'ALL' &&
    filters.arrivalWindow === 'ALL' &&
    filters.maxStops === null &&
    filters.minConnectionMinutes === null
  ) {
    return options;
  }
  return options.filter((option) => {
    if (filters.maxStops !== null && option.stops > filters.maxStops) {
      return false;
    }
    if (filters.departureWindow !== 'ALL' && option.segments.length > 0) {
      if (!matchesTimeWindow(option.segments[0].departureAt, filters.departureWindow)) {
        return false;
      }
    }
    if (filters.arrivalWindow !== 'ALL' && option.segments.length > 0) {
      const arrivalAt = findOutboundArrival(option.segments);
      if (arrivalAt && !matchesTimeWindow(arrivalAt, filters.arrivalWindow)) {
        return false;
      }
    }
    if (filters.minConnectionMinutes !== null) {
      const minLayover = computeMinLayoverMinutes(option.segments);
      if (minLayover !== null && minLayover < filters.minConnectionMinutes) {
        return false;
      }
    }
    return true;
  });
}

export function filterStayOptions(
  stays: readonly StayOption[],
  freeCancellationOnly: boolean,
): readonly StayOption[] {
  if (!freeCancellationOnly) {
    return stays;
  }
  return stays.filter((stay) => stay.freeCancellation);
}
