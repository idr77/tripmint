import { TripCompareOption, TripSortMode, TransportMode } from '../../models/trip-compare.model';

export interface HiddenCostsConfig {
  readonly includeCabinBag: boolean;
  readonly includeCheckedBag: boolean;
  readonly includeAirportTransfer: boolean;
}

export interface HiddenCostBreakdown {
  readonly cabinBag: number;
  readonly checkedBag: number;
  readonly airportTransfer: number;
  readonly totalExtra: number;
}

export interface AdjustedCompareOption {
  readonly option: TripCompareOption;
  readonly breakdown: HiddenCostBreakdown;
  readonly adjustedTotalTripPrice: number;
}

export interface AdjustedCompareResult {
  readonly items: readonly AdjustedCompareOption[];
  readonly filteredOutByRealisticBudget: number;
}

export const DEFAULT_HIDDEN_COSTS: HiddenCostsConfig = {
  includeCabinBag: false,
  includeCheckedBag: false,
  includeAirportTransfer: false,
};

export function hasAnyHiddenCost(config: HiddenCostsConfig): boolean {
  return config.includeCabinBag || config.includeCheckedBag || config.includeAirportTransfer;
}

/**
 * Computes indicative hidden travel costs per passenger and per leg (x2 for round trips).
 * Trains include baggage and central stations at 0€ extra (US-F40 / US-T45).
 */
export function computeHiddenCosts(
  mode: TransportMode,
  passengers: number,
  isRoundTrip: boolean,
  config: HiddenCostsConfig,
): HiddenCostBreakdown {
  const legs = isRoundTrip ? 2 : 1;
  const pax = Math.max(1, passengers);

  const cabinBagUnit = mode === 'FLIGHT' ? 25 : 0;
  const checkedBagUnit = mode === 'FLIGHT' ? 45 : mode === 'BUS' ? 10 : 0;
  const transferUnit = mode === 'FLIGHT' ? 18 : 0;

  const cabinBag = config.includeCabinBag ? cabinBagUnit * pax * legs : 0;
  const checkedBag = config.includeCheckedBag ? checkedBagUnit * pax * legs : 0;
  const airportTransfer = config.includeAirportTransfer ? transferUnit * pax * legs : 0;

  return {
    cabinBag,
    checkedBag,
    airportTransfer,
    totalExtra: cabinBag + checkedBag + airportTransfer,
  };
}

export function applyHiddenCostsToCompare(
  options: readonly TripCompareOption[],
  config: HiddenCostsConfig,
  passengers: number,
  isRoundTrip: boolean,
  maxBudget: number | null,
  sortBy: TripSortMode,
): AdjustedCompareResult {
  const anyActive = hasAnyHiddenCost(config);

  const adjusted: AdjustedCompareOption[] = options.map((option) => {
    const breakdown = computeHiddenCosts(option.mode, passengers, isRoundTrip, config);
    return {
      option,
      breakdown,
      adjustedTotalTripPrice: option.totalTripPrice + breakdown.totalExtra,
    };
  });

  const withinBudget =
    anyActive && maxBudget !== null
      ? adjusted.filter((item) => item.adjustedTotalTripPrice <= maxBudget)
      : adjusted;
  const filteredOutByRealisticBudget = adjusted.length - withinBudget.length;

  const sorted = anyActive ? sortAdjustedItems(withinBudget, sortBy) : withinBudget;
  return { items: sorted, filteredOutByRealisticBudget };
}

function sortAdjustedItems(
  items: readonly AdjustedCompareOption[],
  sortBy: TripSortMode,
): readonly AdjustedCompareOption[] {
  const copy = [...items];
  switch (sortBy) {
    case 'CHEAPEST':
      return copy.sort(
        (a, b) =>
          a.adjustedTotalTripPrice - b.adjustedTotalTripPrice ||
          a.option.totalDurationMinutes - b.option.totalDurationMinutes,
      );
    case 'FASTEST':
      return copy.sort(
        (a, b) =>
          a.option.totalDurationMinutes - b.option.totalDurationMinutes ||
          a.adjustedTotalTripPrice - b.adjustedTotalTripPrice,
      );
    case 'GREEN':
    case 'BALANCED':
    default: {
      if (copy.length <= 1) {
        return copy;
      }
      const prices = copy.map((i) => i.adjustedTotalTripPrice);
      const minPrice = Math.min(...prices);
      const maxPrice = Math.max(...prices);
      const priceSpan = maxPrice - minPrice;
      const priceWeight = sortBy === 'GREEN' ? 0.2 : 0.5;
      const scoreOf = (item: AdjustedCompareOption): number => {
        const oldRatio =
          priceSpan === 0 ? 1 : (maxPrice - item.option.totalTripPrice) / priceSpan;
        const newRatio =
          priceSpan === 0 ? 1 : (maxPrice - item.adjustedTotalTripPrice) / priceSpan;
        return item.option.score + 100 * priceWeight * (newRatio - oldRatio);
      };
      return copy.sort(
        (a, b) =>
          scoreOf(b) - scoreOf(a) || a.adjustedTotalTripPrice - b.adjustedTotalTripPrice,
      );
    }
  }
}
