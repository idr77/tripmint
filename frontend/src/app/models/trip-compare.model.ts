export type TransportMode = 'FLIGHT' | 'TRAIN';
export type TripSortMode = 'BALANCED' | 'CHEAPEST' | 'FASTEST';

export interface TripCompareRequest {
  readonly origin: string;
  readonly destination: string;
  readonly departureDate: string;
  readonly returnDate: string | null;
  readonly passengers: number;
  readonly includeModes: readonly TransportMode[];
  readonly includeStay: boolean;
  readonly maxBudget: number | null;
  readonly sortBy: TripSortMode;
}

export interface TripCompareMeta {
  readonly origin: string;
  readonly destination: string;
  readonly departureDate: string;
  readonly returnDate: string | null;
  readonly nights: number;
  readonly passengers: number;
  readonly maxBudget: number | null;
  readonly sortBy: TripSortMode;
  readonly totalResults: number;
  readonly filteredOutByBudget: number;
  readonly degradedProviders: readonly string[];
}

export interface TripCompareOption {
  readonly id: string;
  readonly mode: TransportMode;
  readonly provider: string;
  readonly carrierName: string;
  readonly transportPrice: number;
  readonly stayPrice: number | null;
  readonly stayLabel: string | null;
  readonly totalTripPrice: number;
  readonly currency: string;
  readonly totalDurationMinutes: number;
  readonly stops: number;
  readonly score: number;
}

export interface TripCompareResponse {
  readonly meta: TripCompareMeta;
  readonly options: readonly TripCompareOption[];
}
