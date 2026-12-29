export type TransportMode = 'FLIGHT' | 'TRAIN' | 'BUS';
export type TripSortMode = 'BALANCED' | 'CHEAPEST' | 'FASTEST' | 'GREEN';
export type StayType = 'HOTEL' | 'APARTMENT' | 'HOSTEL';
export type StayTier = 'BUDGET' | 'STANDARD' | 'COMFORT';
export type PriceType = 'LIVE' | 'SANDBOX' | 'ESTIMATED' | 'DEMO';

export interface TransportSegment {
  readonly originCode: string;
  readonly destinationCode: string;
  readonly departureAt: string;
  readonly arrivalAt: string;
  readonly durationMinutes: number;
  readonly carrierName: string;
  readonly serviceNumber: string;
}

export interface BookingLink {
  readonly partner: string;
  readonly label: string;
  readonly url: string;
}

export interface StayEstimateDetails {
  readonly label: string;
  readonly propertyName: string;
  readonly category: string;
  readonly neighborhood: string;
  readonly nightlyPrice: number;
  readonly rooms: number;
  readonly nights: number;
  readonly totalPrice: number;
  readonly currency: string;
}

export interface TripCompareRequest {
  readonly origin: string;
  readonly destination: string;
  readonly departureDate: string;
  readonly returnDate: string | null;
  readonly passengers: number;
  readonly includeModes: readonly TransportMode[];
  readonly includeStay: boolean;
  readonly stayType?: StayType;
  readonly stayTier?: StayTier;
  readonly maxBudget: number | null;
  readonly sortBy: TripSortMode;
  readonly alternativeOrigins?: readonly string[];
}

export interface StayOption {
  readonly id: string;
  readonly propertyName: string;
  readonly category: string;
  readonly neighborhood: string;
  readonly nightlyPrice: number;
  readonly rooms: number;
  readonly nights: number;
  readonly totalPrice: number;
  readonly currency: string;
  readonly rating: number;
  readonly reviewCount: number;
  readonly freeCancellation: boolean;
  readonly bookingUrl: string;
  readonly priceType: PriceType;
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
  readonly dataSource: string;
  readonly checkedAt?: string;
  readonly originCodes?: readonly string[];
}

export interface TripCompareOption {
  readonly id: string;
  readonly mode: TransportMode;
  readonly provider: string;
  readonly carrierName: string;
  readonly transportPrice: number;
  readonly stayPrice: number | null;
  readonly stayLabel: string | null;
  readonly stayDetails: StayEstimateDetails | null;
  readonly totalTripPrice: number;
  readonly currency: string;
  readonly totalDurationMinutes: number;
  readonly stops: number;
  readonly score: number;
  readonly segments: readonly TransportSegment[];
  readonly bookingLinks: readonly BookingLink[];
  readonly priceType?: PriceType;
  readonly originCode?: string;
  readonly estimatedCo2Kg?: number;
  readonly doorToDoorMinutes?: number;
}

export interface TripCompareResponse {
  readonly meta: TripCompareMeta;
  readonly options: readonly TripCompareOption[];
  readonly stayOptions?: readonly StayOption[];
}
