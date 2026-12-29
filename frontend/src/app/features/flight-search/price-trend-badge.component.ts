import { Component, computed, inject, input, signal } from '@angular/core';
import { PriceTrendResponse } from '../../models/pricing.model';
import { I18nService } from '../../i18n/i18n.service';
import { formatPrice } from './flight-format.utils';
import { PriceTrendChartComponent } from './price-trend-chart.component';

@Component({
  selector: 'app-price-trend-badge',
  imports: [PriceTrendChartComponent],
  template: `
    <div class="trend-banner" [class]="verdictClass()" role="status">
      <div class="trend-main">
        <span class="trend-pill">{{ verdictLabel() }}</span>
        @if (trend().verdict === 'INSUFFICIENT_DATA') {
          <span class="trend-text">
            {{ i18n.t('trend.historyInProgress', { count: trend().sampleCount, days: trend().windowDays }) }}
          </span>
        } @else {
          <span class="trend-text">
            {{ i18n.t('trend.vsAverage', { delta: formattedDelta(), days: trend().windowDays }) }}
            (<strong>{{ formatPrice(trend().avgPrice ?? 0, trend().currency, i18n.locale()) }}</strong>)
          </span>
        }
      </div>
      <div class="trend-actions">
        @if (trend().minPrice !== null && trend().maxPrice !== null) {
          <span class="trend-range">
            Min {{ formatPrice(trend().minPrice ?? 0, trend().currency, i18n.locale()) }} · Max
            {{ formatPrice(trend().maxPrice ?? 0, trend().currency, i18n.locale()) }}
          </span>
        }
        <button
          type="button"
          class="chart-toggle-btn"
          [attr.aria-expanded]="chartOpen()"
          (click)="chartOpen.set(!chartOpen())"
        >
          {{ chartOpen() ? i18n.t('chart.hideToggle') : i18n.t('chart.showToggle') }}
        </button>
      </div>
    </div>
    @if (chartOpen()) {
      <app-price-trend-chart [trend]="trend()" />
    }
  `,
  styles: `
    .trend-banner {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      align-items: center;
      gap: 0.5rem 1rem;
      margin-bottom: 0.9rem;
      padding: 0.65rem 0.95rem;
      border-radius: 0.65rem;
      border: 1px solid var(--tm-border);
      background: var(--tm-surface);
      font-size: 0.85rem;
    }

    .trend-banner.good-deal {
      background: var(--tm-primary-soft);
      border-color: var(--tm-primary);
      color: var(--tm-primary-dark);
    }

    .trend-banner.high-price {
      background: var(--tm-warn-bg);
      border-color: var(--tm-warn-border);
      color: var(--tm-warn-text);
    }

    .trend-banner.insufficient {
      background: var(--tm-surface-muted);
      color: var(--tm-text-muted);
    }

    .trend-main {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.5rem;
    }

    .trend-pill {
      padding: 0.14rem 0.55rem;
      border-radius: 999px;
      background: rgba(15, 23, 42, 0.08);
      font-size: 0.76rem;
      font-weight: 700;
      text-transform: uppercase;
    }

    .trend-banner.good-deal .trend-pill {
      background: var(--tm-primary);
      color: #fff;
    }

    .trend-actions {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.6rem;
    }

    .trend-range {
      font-size: 0.8rem;
      opacity: 0.88;
    }

    .chart-toggle-btn {
      padding: 0.22rem 0.6rem;
      border-radius: 999px;
      border: 1px solid currentColor;
      background: transparent;
      color: inherit;
      font: inherit;
      font-size: 0.76rem;
      font-weight: 600;
      cursor: pointer;
    }
  `,
})
export class PriceTrendBadgeComponent {
  protected readonly i18n = inject(I18nService);
  readonly trend = input.required<PriceTrendResponse>();
  protected readonly chartOpen = signal(false);

  protected readonly formatPrice = formatPrice;

  protected readonly verdictClass = computed(() => {
    switch (this.trend().verdict) {
      case 'GOOD_DEAL':
        return 'good-deal';
      case 'HIGH':
        return 'high-price';
      case 'FAIR':
        return 'fair-price';
      default:
        return 'insufficient';
    }
  });

  protected readonly verdictLabel = computed(() => {
    switch (this.trend().verdict) {
      case 'GOOD_DEAL':
        return this.i18n.t('trend.goodDeal');
      case 'HIGH':
        return this.i18n.t('trend.high');
      case 'FAIR':
        return this.i18n.t('trend.fair');
      default:
        return this.i18n.t('trend.insufficient');
    }
  });

  protected readonly formattedDelta = computed(() => {
    const delta = this.trend().deltaPercent;
    if (delta === null) {
      return '';
    }
    const sign = delta > 0 ? '+' : '−';
    const abs = this.i18n.isEnglish()
      ? Math.abs(delta).toFixed(1)
      : Math.abs(delta).toFixed(1).replace('.', ',');
    return this.i18n.isEnglish() ? `${sign}${abs}%` : `${sign}${abs} %`;
  });
}
