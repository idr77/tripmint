import { PriceTrendResponse } from '../../models/pricing.model';

export type PriceAdviceAction = 'BUY_NOW' | 'WAIT' | 'NEUTRAL' | 'INSUFFICIENT_DATA';

export interface PriceAdvice {
  readonly action: PriceAdviceAction;
  readonly recentSlopePercent: number | null;
}

/**
 * Derives a simple Buy / Wait / Neutral recommendation from 30-day trend statistics
 * and the slope of the 7-day rolling average (US-F39 / US-T44).
 */
export function computePriceAdvice(trend: PriceTrendResponse): PriceAdvice {
  if (trend.verdict === 'INSUFFICIENT_DATA' || trend.sampleCount < 3) {
    return { action: 'INSUFFICIENT_DATA', recentSlopePercent: null };
  }

  let recentSlopePercent: number | null = null;
  if (trend.points.length >= 2) {
    const first = trend.points[0].rollingAvg7d;
    const last = trend.points[trend.points.length - 1].rollingAvg7d;
    if (first > 0) {
      recentSlopePercent = Number((((last - first) / first) * 100).toFixed(1));
    }
  } else if (trend.rollingAvg7d !== null && trend.avgPrice !== null && trend.avgPrice > 0) {
    recentSlopePercent = Number(
      (((trend.rollingAvg7d - trend.avgPrice) / trend.avgPrice) * 100).toFixed(1),
    );
  }

  const current = trend.currentPrice;
  const avg = trend.avgPrice;
  const rolling = trend.rollingAvg7d;
  const slope = recentSlopePercent ?? 0;

  if (
    trend.verdict === 'GOOD_DEAL' ||
    (current !== null && rolling !== null && current <= rolling && slope >= 0)
  ) {
    return { action: 'BUY_NOW', recentSlopePercent };
  }

  if (
    trend.verdict === 'HIGH' ||
    (current !== null && avg !== null && current > avg * 1.05 && slope < 0)
  ) {
    return { action: 'WAIT', recentSlopePercent };
  }

  return { action: 'NEUTRAL', recentSlopePercent };
}
