import { ComponentFixture, TestBed } from '@angular/core/testing';
import { describe, expect, it } from 'vitest';
import { PriceTrendResponse } from '../../models/pricing.model';
import { computePriceAdvice } from './price-advice.utils';
import { PriceTrendChartComponent } from './price-trend-chart.component';

function buildTrend(overrides: Partial<PriceTrendResponse> = {}): PriceTrendResponse {
  return {
    origin: 'CDG',
    destination: 'LIS',
    cabinClass: 'ECONOMY',
    currency: 'EUR',
    windowDays: 30,
    sampleCount: 5,
    avgPrice: 180,
    minPrice: 140,
    maxPrice: 220,
    rollingAvg7d: 175,
    currentPrice: 150,
    deltaFromAvg: -30,
    deltaPercent: -16.7,
    verdict: 'GOOD_DEAL',
    points: [
      { date: '2026-12-01', minPrice: 190, rollingAvg7d: 190, deltaFromPrevious: null },
      { date: '2026-12-08', minPrice: 180, rollingAvg7d: 185, deltaFromPrevious: -10 },
      { date: '2026-12-15', minPrice: 170, rollingAvg7d: 180, deltaFromPrevious: -10 },
      { date: '2026-12-22', minPrice: 155, rollingAvg7d: 175, deltaFromPrevious: -15 },
      { date: '2026-12-29', minPrice: 150, rollingAvg7d: 170, deltaFromPrevious: -5 },
    ],
    ...overrides,
  };
}

describe('computePriceAdvice', () => {
  it('returns INSUFFICIENT_DATA when fewer than 3 snapshots', () => {
    const advice = computePriceAdvice(
      buildTrend({ verdict: 'INSUFFICIENT_DATA', sampleCount: 2, points: [] }),
    );
    expect(advice.action).toBe('INSUFFICIENT_DATA');
    expect(advice.recentSlopePercent).toBeNull();
  });

  it('returns BUY_NOW on GOOD_DEAL verdict', () => {
    const advice = computePriceAdvice(buildTrend({ verdict: 'GOOD_DEAL' }));
    expect(advice.action).toBe('BUY_NOW');
    expect(advice.recentSlopePercent).toBeLessThan(0);
  });

  it('returns WAIT on HIGH verdict', () => {
    const advice = computePriceAdvice(
      buildTrend({ verdict: 'HIGH', currentPrice: 215, deltaFromAvg: 35, deltaPercent: 19.4 }),
    );
    expect(advice.action).toBe('WAIT');
  });

  it('returns NEUTRAL when fare is around the average and rising slowly', () => {
    const advice = computePriceAdvice(
      buildTrend({
        verdict: 'FAIR',
        currentPrice: 182,
        rollingAvg7d: 180,
        avgPrice: 180,
        points: [
          { date: '2026-12-01', minPrice: 175, rollingAvg7d: 175, deltaFromPrevious: null },
          { date: '2026-12-15', minPrice: 182, rollingAvg7d: 180, deltaFromPrevious: 7 },
        ],
      }),
    );
    expect(advice.action).toBe('NEUTRAL');
  });
});

describe('PriceTrendChartComponent', () => {
  it('renders SVG chart with 5 points and buy advice', async () => {
    await TestBed.configureTestingModule({
      imports: [PriceTrendChartComponent],
    }).compileComponents();

    const fixture: ComponentFixture<PriceTrendChartComponent> =
      TestBed.createComponent(PriceTrendChartComponent);
    fixture.componentRef.setInput('trend', buildTrend());
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('svg.trend-svg')).toBeTruthy();
    expect(el.querySelectorAll('circle.min-dot').length).toBe(5);
    expect(el.textContent).toContain('Acheter maintenant');
  });

  it('renders fallback message instead of SVG when fewer than 2 points', async () => {
    await TestBed.configureTestingModule({
      imports: [PriceTrendChartComponent],
    }).compileComponents();

    const fixture = TestBed.createComponent(PriceTrendChartComponent);
    fixture.componentRef.setInput(
      'trend',
      buildTrend({
        verdict: 'INSUFFICIENT_DATA',
        sampleCount: 1,
        points: [{ date: '2026-12-29', minPrice: 150, rollingAvg7d: 150, deltaFromPrevious: null }],
      }),
    );
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('svg.trend-svg')).toBeNull();
    expect(el.textContent).toContain('Historique en cours');
    expect(el.textContent).toContain('Pas encore assez de relevés (1)');
  });
});
