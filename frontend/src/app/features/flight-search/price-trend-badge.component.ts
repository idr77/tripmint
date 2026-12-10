import { Component, computed, input } from '@angular/core';
import { PriceTrendResponse } from '../../models/pricing.model';
import { formatPrice } from './flight-format.utils';

@Component({
  selector: 'app-price-trend-badge',
  template: `
    <div class="trend-banner" [class]="verdictClass()" role="status">
      <div class="trend-main">
        <span class="trend-pill">{{ verdictLabel() }}</span>
        @if (trend().verdict === 'INSUFFICIENT_DATA') {
          <span class="trend-text">
            Historique en cours ({{ trend().sampleCount }}/3 relevés sur {{ trend().windowDays }} j)
          </span>
        } @else {
          <span class="trend-text">
            {{ formattedDelta() }} vs moyenne {{ trend().windowDays }} j
            (<strong>{{ formatPrice(trend().avgPrice ?? 0, trend().currency) }}</strong>)
          </span>
        }
      </div>
      @if (trend().minPrice !== null && trend().maxPrice !== null) {
        <span class="trend-range">
          Min {{ formatPrice(trend().minPrice ?? 0, trend().currency) }} · Max
          {{ formatPrice(trend().maxPrice ?? 0, trend().currency) }}
        </span>
      }
    </div>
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

    .trend-range {
      font-size: 0.8rem;
      opacity: 0.88;
    }
  `,
})
export class PriceTrendBadgeComponent {
  readonly trend = input.required<PriceTrendResponse>();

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
        return 'Bonne affaire';
      case 'HIGH':
        return 'Prix élevé';
      case 'FAIR':
        return 'Prix habituel';
      default:
        return 'Tendance';
    }
  });

  protected readonly formattedDelta = computed(() => {
    const delta = this.trend().deltaPercent;
    if (delta === null) {
      return '';
    }
    const sign = delta > 0 ? '+' : '−';
    const abs = Math.abs(delta).toFixed(1).replace('.', ',');
    return `${sign}${abs} %`;
  });
}
