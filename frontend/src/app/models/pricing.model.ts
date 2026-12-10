import { CabinClass } from './flight-search.model';

export type PriceVerdict = 'GOOD_DEAL' | 'FAIR' | 'HIGH' | 'INSUFFICIENT_DATA';

export interface PriceTrendPoint {
  readonly date: string;
  readonly minPrice: number;
  readonly rollingAvg7d: number;
  readonly deltaFromPrevious: number | null;
}

export interface PriceTrendResponse {
  readonly origin: string;
  readonly destination: string;
  readonly cabinClass: CabinClass;
  readonly currency: string;
  readonly windowDays: number;
  readonly sampleCount: number;
  readonly avgPrice: number | null;
  readonly minPrice: number | null;
  readonly maxPrice: number | null;
  readonly rollingAvg7d: number | null;
  readonly currentPrice: number | null;
  readonly deltaFromAvg: number | null;
  readonly deltaPercent: number | null;
  readonly verdict: PriceVerdict;
  readonly points: readonly PriceTrendPoint[];
}
