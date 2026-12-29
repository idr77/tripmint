import { CabinClass } from './flight-search.model';

export interface SearchHistoryEntry {
  readonly id: number;
  readonly searchMode: 'FIXED' | 'FLEXIBLE';
  readonly origin: string;
  readonly destination: string;
  readonly departureDate: string | null;
  readonly returnDate: string | null;
  readonly windowStartDate: string | null;
  readonly windowEndDate: string | null;
  readonly stayDurationDays: number | null;
  readonly passengers: number;
  readonly cabinClass: CabinClass;
  readonly maxStops: number | null;
  readonly maxBudget: number | null;
  readonly cheapestPrice: number | null;
  readonly resultsCount: number;
  readonly searchedAt: string;
}

export interface SearchHistoryResponse {
  readonly entries: readonly SearchHistoryEntry[];
}
