import {
  StayTier,
  StayType,
  TransportMode,
  TripCompareOption,
  TripSortMode,
} from './trip-compare.model';

export interface FlexibleTripCompareRequest {
  readonly origin: string;
  readonly destination: string;
  readonly windowStartDate: string;
  readonly windowEndDate: string;
  readonly stayDurationDays: number | null;
  readonly passengers: number;
  readonly includeModes: readonly TransportMode[];
  readonly includeStay: boolean;
  readonly stayType?: StayType;
  readonly stayTier?: StayTier;
  readonly maxBudget: number | null;
  readonly sortBy: TripSortMode;
  readonly alternativeOrigins?: readonly string[];
}

export interface FlexibleTripCompareSlot {
  readonly departureDate: string;
  readonly returnDate: string | null;
  readonly budgetDelta: number | null;
  readonly matchingOptionsCount: number;
  readonly bestOption: TripCompareOption;
}

export interface FlexibleTripCompareMeta {
  readonly origin: string;
  readonly destination: string;
  readonly windowStartDate: string;
  readonly windowEndDate: string;
  readonly stayDurationDays: number | null;
  readonly passengers: number;
  readonly maxBudget: number | null;
  readonly includeModes: readonly TransportMode[];
  readonly sortBy: TripSortMode;
  readonly evaluatedSlots: number;
  readonly returnedSlots: number;
  readonly filteredOutByBudget: number;
  readonly failedSlots: number;
  readonly currency: string;
  readonly dataSource: string;
  readonly checkedAt: string;
  readonly originCodes: readonly string[];
}

export interface FlexibleTripCompareResponse {
  readonly meta: FlexibleTripCompareMeta;
  readonly slots: readonly FlexibleTripCompareSlot[];
}
