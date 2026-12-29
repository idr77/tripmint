import { Component, computed, inject, input } from '@angular/core';
import { I18nService } from '../../i18n/i18n.service';
import { PriceTrendResponse } from '../../models/pricing.model';
import { formatPrice, formatShortDate } from './flight-format.utils';
import { computePriceAdvice } from './price-advice.utils';

interface SvgPoint {
  readonly x: number;
  readonly y: number;
  readonly date: string;
  readonly price: number;
}

const VIEW_W = 420;
const VIEW_H = 140;
const PAD_L = 46;
const PAD_R = 14;
const PAD_T = 14;
const PAD_B = 26;

@Component({
  selector: 'app-price-trend-chart',
  template: `
    <div class="trend-chart-card">
      <div class="advice-row" [class]="adviceClass()">
        <span class="advice-badge">{{ adviceLabel() }}</span>
        <span class="advice-text">{{ adviceDescription() }}</span>
      </div>

      @if (hasPlot()) {
        <svg
          class="trend-svg"
          viewBox="0 0 420 140"
          role="img"
          [attr.aria-label]="i18n.t('chart.aria', { days: trend().windowDays })"
        >
          <line [attr.x1]="padL" [attr.y1]="padT" [attr.x2]="plotRight" [attr.y2]="padT" class="grid-line" />
          <line [attr.x1]="padL" [attr.y1]="plotBottom" [attr.x2]="plotRight" [attr.y2]="plotBottom" class="grid-line" />

          @if (avgLineY(); as avgY) {
            <line [attr.x1]="padL" [attr.y1]="avgY" [attr.x2]="plotRight" [attr.y2]="avgY" class="avg-line" />
          }

          <polyline [attr.points]="minPolyline()" class="min-line" />
          <polyline [attr.points]="rollingPolyline()" class="rolling-line" />

          @for (pt of minPoints(); track pt.date) {
            <circle [attr.cx]="pt.x" [attr.cy]="pt.y" r="3" class="min-dot">
              <title>{{ formatShortDate(pt.date, i18n.locale()) }} : {{ formatPrice(pt.price, trend().currency, i18n.locale()) }}</title>
            </circle>
          }

          <text [attr.x]="padL - 6" [attr.y]="padT + 4" text-anchor="end" class="axis-label">
            {{ maxLabel() }}
          </text>
          <text [attr.x]="padL - 6" [attr.y]="plotBottom + 4" text-anchor="end" class="axis-label">
            {{ minLabel() }}
          </text>
          <text [attr.x]="padL" [attr.y]="viewH - 6" text-anchor="start" class="axis-label">
            {{ firstDateLabel() }}
          </text>
          <text [attr.x]="plotRight" [attr.y]="viewH - 6" text-anchor="end" class="axis-label">
            {{ lastDateLabel() }}
          </text>
        </svg>

        <div class="legend">
          <span class="legend-item"><i class="swatch min"></i> {{ i18n.t('chart.legendMin') }}</span>
          <span class="legend-item"><i class="swatch rolling"></i> {{ i18n.t('chart.legendRolling') }}</span>
          @if (trend().avgPrice !== null) {
            <span class="legend-item">
              <i class="swatch avg"></i> {{ i18n.t('chart.legendAvg', { price: formatPrice(trend().avgPrice ?? 0, trend().currency, i18n.locale()) }) }}
            </span>
          }
        </div>
      } @else {
        <p class="no-plot-msg">
          {{ i18n.t('chart.needMorePoints', { count: trend().sampleCount }) }}
        </p>
      }
    </div>
  `,
  styles: `
    .trend-chart-card {
      margin-top: 0.65rem;
      padding: 0.8rem 0.9rem;
      border-radius: 0.7rem;
      border: 1px solid var(--tm-border);
      background: var(--tm-surface);
    }
    .advice-row {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.45rem 0.65rem;
      padding: 0.45rem 0.65rem;
      border-radius: 0.55rem;
      font-size: 0.82rem;
      background: var(--tm-surface-muted);
      color: var(--tm-text);
    }
    .advice-row.buy { background: #dcfce7; color: #166534; }
    .advice-row.wait { background: #fef3c7; color: #92400e; }
    .advice-badge { font-weight: 700; text-transform: uppercase; font-size: 0.72rem; letter-spacing: 0.03em; }
    .trend-svg { width: 100%; height: auto; max-height: 165px; margin-top: 0.65rem; display: block; }
    .grid-line { stroke: var(--tm-border); stroke-width: 1; }
    .avg-line { stroke: #64748b; stroke-width: 1.2; stroke-dasharray: 4 4; }
    .min-line { fill: none; stroke: #0d9488; stroke-width: 2; stroke-linejoin: round; stroke-linecap: round; }
    .rolling-line { fill: none; stroke: #f97316; stroke-width: 2; stroke-linejoin: round; stroke-linecap: round; }
    .min-dot { fill: #0d9488; stroke: #fff; stroke-width: 1; }
    .axis-label { font-size: 10px; fill: #64748b; }
    .legend { display: flex; flex-wrap: wrap; gap: 0.6rem 1rem; margin-top: 0.45rem; font-size: 0.75rem; color: var(--tm-text-muted); }
    .legend-item { display: inline-flex; align-items: center; gap: 0.3rem; }
    .swatch { display: inline-block; width: 12px; height: 3px; border-radius: 2px; }
    .swatch.min { background: #0d9488; }
    .swatch.rolling { background: #f97316; }
    .swatch.avg { border-top: 2px dashed #64748b; height: 0; }
    .no-plot-msg { margin: 0.55rem 0 0; font-size: 0.8rem; color: var(--tm-text-muted); }
  `,
})
export class PriceTrendChartComponent {
  protected readonly i18n = inject(I18nService);
  readonly trend = input.required<PriceTrendResponse>();

  protected readonly viewH = VIEW_H;
  protected readonly padL = PAD_L;
  protected readonly padT = PAD_T;
  protected readonly plotRight = VIEW_W - PAD_R;
  protected readonly plotBottom = VIEW_H - PAD_B;

  protected readonly formatPrice = formatPrice;
  protected readonly formatShortDate = formatShortDate;

  protected readonly advice = computed(() => computePriceAdvice(this.trend()));

  protected readonly adviceClass = computed(() => {
    switch (this.advice().action) {
      case 'BUY_NOW':
        return 'buy';
      case 'WAIT':
        return 'wait';
      default:
        return 'neutral';
    }
  });

  protected readonly adviceLabel = computed(() => {
    switch (this.advice().action) {
      case 'BUY_NOW':
        return this.i18n.t('chart.adviceBuyLabel');
      case 'WAIT':
        return this.i18n.t('chart.adviceWaitLabel');
      case 'NEUTRAL':
        return this.i18n.t('chart.adviceNeutralLabel');
      default:
        return this.i18n.t('chart.adviceInsufficientLabel');
    }
  });

  protected readonly adviceDescription = computed(() => {
    switch (this.advice().action) {
      case 'BUY_NOW':
        return this.i18n.t('chart.adviceBuyDesc');
      case 'WAIT':
        return this.i18n.t('chart.adviceWaitDesc');
      case 'NEUTRAL':
        return this.i18n.t('chart.adviceNeutralDesc');
      default:
        return this.i18n.t('chart.adviceInsufficientDesc');
    }
  });

  protected readonly hasPlot = computed(() => this.trend().points.length >= 2);

  private readonly bounds = computed(() => {
    const t = this.trend();
    const values: number[] = [];
    for (const pt of t.points) {
      values.push(pt.minPrice, pt.rollingAvg7d);
    }
    if (t.avgPrice !== null) {
      values.push(t.avgPrice);
    }
    if (values.length === 0) {
      return { min: 0, max: 100 };
    }
    const rawMin = Math.min(...values);
    const rawMax = Math.max(...values);
    if (rawMax === rawMin) {
      return { min: Math.max(0, rawMin - 10), max: rawMax + 10 };
    }
    const pad = (rawMax - rawMin) * 0.08;
    return { min: Math.max(0, rawMin - pad), max: rawMax + pad };
  });

  private scaleX(index: number, count: number): number {
    if (count <= 1) {
      return PAD_L;
    }
    return PAD_L + (index / (count - 1)) * (this.plotRight - PAD_L);
  }

  private scaleY(value: number): number {
    const { min, max } = this.bounds();
    const ratio = (value - min) / (max - min || 1);
    return this.plotBottom - ratio * (this.plotBottom - PAD_T);
  }

  protected readonly minPoints = computed<readonly SvgPoint[]>(() => {
    const pts = this.trend().points;
    return pts.map((pt, idx) => ({
      x: Number(this.scaleX(idx, pts.length).toFixed(1)),
      y: Number(this.scaleY(pt.minPrice).toFixed(1)),
      date: pt.date,
      price: pt.minPrice,
    }));
  });

  protected readonly minPolyline = computed(() =>
    this.minPoints()
      .map((p) => `${p.x},${p.y}`)
      .join(' '),
  );

  protected readonly rollingPolyline = computed(() => {
    const pts = this.trend().points;
    return pts
      .map(
        (pt, idx) =>
          `${this.scaleX(idx, pts.length).toFixed(1)},${this.scaleY(pt.rollingAvg7d).toFixed(1)}`,
      )
      .join(' ');
  });

  protected readonly avgLineY = computed<number | null>(() => {
    const avg = this.trend().avgPrice;
    if (avg === null || !this.hasPlot()) {
      return null;
    }
    return Number(this.scaleY(avg).toFixed(1));
  });

  protected readonly minLabel = computed(() =>
    formatPrice(this.bounds().min, this.trend().currency, this.i18n.locale()),
  );

  protected readonly maxLabel = computed(() =>
    formatPrice(this.bounds().max, this.trend().currency, this.i18n.locale()),
  );

  protected readonly firstDateLabel = computed(() => {
    const pts = this.trend().points;
    return pts.length > 0 ? formatShortDate(pts[0].date, this.i18n.locale()) : '';
  });

  protected readonly lastDateLabel = computed(() => {
    const pts = this.trend().points;
    return pts.length > 0 ? formatShortDate(pts[pts.length - 1].date, this.i18n.locale()) : '';
  });
}
