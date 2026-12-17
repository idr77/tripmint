import { CabinClass } from '../../models/flight-search.model';

export interface SearchLaunchParams {
  readonly mode: 'fixed' | 'flexible';
  readonly origin: string;
  readonly destination: string;
  readonly departureDate?: string | null;
  readonly returnDate?: string | null;
  readonly windowStartDate?: string | null;
  readonly windowEndDate?: string | null;
  readonly stayDurationDays?: number | null;
  readonly passengers?: number | null;
  readonly maxBudget?: number | null;
  readonly cabinClass?: CabinClass | null;
  readonly maxStops?: number | null;
}

/**
 * Builds the query params consumed by {@code FlightSearchPageComponent} to prefill its form
 * ("Relancer" from saved searches / alerts and the anonymous follow redirect after login).
 */
export function buildSearchQueryParams(input: SearchLaunchParams): Record<string, string> {
  const params: Record<string, string> = {
    mode: input.mode,
    origin: input.origin,
    destination: input.destination,
  };

  if (input.mode === 'fixed') {
    if (input.departureDate) {
      params['departureDate'] = input.departureDate;
    }
    if (input.returnDate) {
      params['returnDate'] = input.returnDate;
    }
  } else {
    if (input.windowStartDate) {
      params['windowStartDate'] = input.windowStartDate;
    }
    if (input.windowEndDate) {
      params['windowEndDate'] = input.windowEndDate;
    }
    if (input.stayDurationDays !== null && input.stayDurationDays !== undefined) {
      params['stayDurationDays'] = String(input.stayDurationDays);
    }
  }

  if (input.passengers !== null && input.passengers !== undefined) {
    params['passengers'] = String(input.passengers);
  }
  if (input.maxBudget !== null && input.maxBudget !== undefined) {
    params['maxBudget'] = String(input.maxBudget);
  }
  if (input.cabinClass) {
    params['cabinClass'] = input.cabinClass;
  }
  if (input.maxStops !== null && input.maxStops !== undefined) {
    params['maxStops'] = String(input.maxStops);
  }

  return params;
}
