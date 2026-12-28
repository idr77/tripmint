import { CabinClass } from './flight-search.model';

export type SavedSearchMode = 'FIXED' | 'FLEXIBLE';

export interface SavedSearch {
  readonly id: number;
  readonly label: string;
  readonly searchMode: SavedSearchMode;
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
  readonly targetPrice: number | null;
  readonly active: boolean;
  readonly lastCheckedPrice: number | null;
  readonly lastCheckedAt: string | null;
  readonly unreadAlertsCount: number;
  readonly createdAt: string;
}

export interface SavedSearchRequest {
  label: string;
  searchMode: SavedSearchMode;
  origin: string;
  destination: string;
  departureDate?: string | null;
  returnDate?: string | null;
  windowStartDate?: string | null;
  windowEndDate?: string | null;
  stayDurationDays?: number | null;
  passengers?: number;
  cabinClass?: CabinClass;
  maxStops?: number | null;
  targetPrice?: number | null;
}

export interface SavedSearchPatchRequest {
  label?: string | null;
  targetPrice?: number | null;
  active?: boolean | null;
}

export interface SavedSearchCheckResponse {
  readonly savedSearch: SavedSearch;
  readonly alertTriggered: boolean;
  readonly observedPrice: number | null;
  readonly checkedAt: string;
}
