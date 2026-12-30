export type CabinClass = 'ECONOMY' | 'PREMIUM_ECONOMY' | 'BUSINESS' | 'FIRST';

export type SliceDirection = 'OUTBOUND' | 'INBOUND';

export interface FlightSearchRequest {
  origin: string;
  destination: string;
  departureDate: string;
  returnDate?: string | null;
  passengers: number;
  maxBudget?: number | null;
  cabinClass: CabinClass;
  maxStops?: number | null;
  alternativeOrigins?: readonly string[];
}

export interface SearchMeta {
  origin: string;
  destination: string;
  departureDate: string;
  returnDate: string | null;
  passengers: number;
  maxBudget: number | null;
  provider: string;
  totalReturned: number;
  filteredOutByBudget: number;
  cheapestAvailablePrice: number | null;
  currency: string;
  searchedAt: string;
  originCodes?: readonly string[];
}

export interface FlightSegment {
  origin: string;
  destination: string;
  departureAt: string;
  arrivalAt: string;
  durationMinutes: number;
  marketingCarrierCode: string;
  marketingCarrierName: string;
  operatingCarrierName: string;
  flightNumber: string;
}

export interface FlightSlice {
  direction: SliceDirection;
  origin: string;
  destination: string;
  departureAt: string;
  arrivalAt: string;
  durationMinutes: number;
  stops: number;
  segments: FlightSegment[];
}

export interface FlightOffer {
  id: string;
  provider: string;
  totalAmount: number;
  currency: string;
  airlineCode: string;
  airlineName: string;
  expiresAt: string | null;
  slices: FlightSlice[];
  bookingUrl?: string | null;
}

export interface FlightSearchResponse {
  meta: SearchMeta;
  offers: FlightOffer[];
}

export type SearchMode = 'fixed' | 'flexible';

export interface FlexibleFlightSearchRequest {
  origin: string;
  destination: string;
  windowStartDate: string;
  windowEndDate: string;
  stayDurationDays?: number | null;
  passengers: number;
  maxBudget?: number | null;
  cabinClass: CabinClass;
  maxStops?: number | null;
  alternativeOrigins?: readonly string[];
}

export interface FlexibleSearchMeta {
  origin: string;
  destination: string;
  windowStartDate: string;
  windowEndDate: string;
  stayDurationDays: number | null;
  passengers: number;
  maxBudget: number | null;
  provider: string;
  evaluatedSlots: number;
  returnedSlots: number;
  filteredOutByBudget: number;
  failedSlots: number;
  cacheHits: number;
  cheapestAvailablePrice: number | null;
  cheapestAvailableDepartureDate: string | null;
  currency: string;
  searchedAt: string;
  originCodes?: readonly string[];
}

export interface FlexibleDateSlotOffer {
  departureDate: string;
  returnDate: string | null;
  budgetDelta: number | null;
  matchingOffersCount: number;
  bestOffer: FlightOffer;
}

export interface FlexibleFlightSearchResponse {
  meta: FlexibleSearchMeta;
  slots: FlexibleDateSlotOffer[];
}

export interface ApiError {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  fieldErrors: Record<string, string>;
}
