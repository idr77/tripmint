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
}

export interface FlightSearchResponse {
  meta: SearchMeta;
  offers: FlightOffer[];
}

export interface ApiError {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
  fieldErrors: Record<string, string>;
}
