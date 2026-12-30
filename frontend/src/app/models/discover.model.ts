import { TransportMode, TripSortMode } from './trip-compare.model';

export interface DiscoverRequest {
  readonly origin: string;
  readonly departureDate: string;
  readonly returnDate: string | null;
  readonly passengers: number;
  readonly maxBudget: number;
  readonly includeModes: readonly TransportMode[];
  readonly includeStay: boolean;
  readonly sortBy: TripSortMode;
}

export interface DiscoverDestinationOption {
  readonly destinationCode: string;
  readonly destinationName: string;
  readonly countryCode: string;
  readonly bestMode: TransportMode;
  readonly carrierName: string;
  readonly totalTripPrice: number;
  readonly transportPrice: number;
  readonly stayPrice: number | null;
  readonly currency: string;
  readonly totalDurationMinutes: number;
  readonly stops: number;
  readonly estimatedCo2Kg: number;
  readonly score: number;
  readonly bookingUrl: string | null;
}

export interface DiscoverResponse {
  readonly origin: string;
  readonly departureDate: string;
  readonly returnDate: string | null;
  readonly maxBudget: number;
  readonly currency: string;
  readonly evaluatedDestinations: number;
  readonly matchedDestinations: number;
  readonly destinations: readonly DiscoverDestinationOption[];
}
