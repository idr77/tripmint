import { Component, inject, input, output } from '@angular/core';
import { I18nService } from '../../i18n/i18n.service';
import {
  FlexibleTripCompareResponse,
  FlexibleTripCompareSlot,
} from '../../models/flexible-compare.model';
import { TransportMode } from '../../models/trip-compare.model';
import { formatDuration, formatPrice, formatShortDate } from './flight-format.utils';

@Component({
  selector: 'app-flexible-compare-results',
  template: `
    <section class="flex-results" [attr.aria-label]="i18n.t('flexCompare.aria')">
      <div class="summary-bar">
        <p class="muted">
          <strong>{{ i18n.t('flexCompare.slotsSummary', { returned: response().meta.returnedSlots, evaluated: response().meta.evaluatedSlots }) }}</strong>
          @if (response().meta.filteredOutByBudget > 0) {
            <span> · {{ i18n.t('compare.filteredByBudget', { count: response().meta.filteredOutByBudget }) }}</span>
          }
        </p>
      </div>

      @if (response().meta.failedSlots > 0) {
        <div class="partial-warning" role="status">
          {{ i18n.t('flexCompare.partialWarning', { count: response().meta.failedSlots }) }}
        </div>
      }

      @if (response().slots.length === 0) {
        <div class="empty-state">
          <h3>{{ i18n.t('flexCompare.emptyTitle') }}</h3>
          <p class="muted">{{ i18n.t('flexCompare.emptyText') }}</p>
        </div>
      } @else {
        <ul class="slot-list">
          @for (slot of response().slots; track slot.departureDate + '-' + (slot.returnDate ?? 'ow')) {
            <li class="slot-card">
              <div class="slot-main">
                <div class="slot-badges">
                  <span
                    class="mode-badge"
                    [class.train]="slot.bestOption.mode === 'TRAIN'"
                    [class.bus]="slot.bestOption.mode === 'BUS'"
                  >
                    {{ modeLabel(slot.bestOption.mode) }}
                  </span>
                  <span class="carrier-name">{{ slot.bestOption.carrierName }}</span>
                  <span class="score-pill">{{ i18n.t('compare.score', { score: slot.bestOption.score.toFixed(1) }) }}</span>
                  @if ((slot.bestOption.estimatedCo2Kg ?? 0) > 0) {
                    <span class="eco-pill" [class.eco-low]="isLowCo2(slot.bestOption.mode, slot.bestOption.estimatedCo2Kg ?? 0)">
                      {{ i18n.t('compare.co2Badge', { co2: formatCo2(slot.bestOption.estimatedCo2Kg ?? 0) }) }}
                    </span>
                  }
                </div>
                <p class="slot-dates">
                  {{ formatShortDate(slot.departureDate) }}
                  @if (slot.returnDate) {
                    → {{ formatShortDate(slot.returnDate) }}
                  } @else {
                    <span class="muted">· {{ i18n.t('common.oneWay') }}</span>
                  }
                </p>
                <p class="muted">
                  {{ formatDuration(slot.bestOption.totalDurationMinutes) }} · {{ stopsText(slot.bestOption.stops) }}
                </p>
              </div>

              <div class="slot-pricing">
                <strong class="total-price">
                  {{ formatPrice(slot.bestOption.totalTripPrice, slot.bestOption.currency) }}
                </strong>
                @if (slot.budgetDelta !== null) {
                  <span class="delta-badge">
                    @if (slot.budgetDelta === 0) {
                      {{ i18n.t('search.exactBudget') }}
                    } @else {
                      {{ i18n.t('search.underBudget', { amount: formatPrice(-slot.budgetDelta, slot.bestOption.currency) }) }}
                    }
                  </span>
                }
                <button
                  type="button"
                  class="tm-btn tm-btn-secondary slot-btn"
                  (click)="viewAllForSlot.emit(slot)"
                >
                  {{ i18n.t('flexCompare.viewAllOptions', { count: slot.matchingOptionsCount }) }}
                </button>
              </div>
            </li>
          }
        </ul>
      }
    </section>
  `,
  styles: `
    .flex-results { margin-top: 1.5rem; }
    .summary-bar { margin-bottom: 0.85rem; }
    .muted { margin: 0; font-size: 0.85rem; color: var(--tm-text-muted); }
    .partial-warning {
      margin-bottom: 0.9rem; padding: 0.65rem 0.9rem; border-radius: var(--tm-radius);
      background: #fef3c7; color: #92400e; font-size: 0.85rem; font-weight: 600;
    }
    .empty-state {
      padding: 1.8rem 1.2rem; text-align: center; border-radius: var(--tm-radius);
      border: 1px dashed var(--tm-border); background: var(--tm-surface-muted);
      h3 { margin: 0 0 0.4rem; font-size: 1rem; }
    }
    .slot-list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 0.85rem; }
    .slot-card {
      display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center;
      gap: 0.75rem 1rem; padding: 1.05rem 1.2rem; border-radius: var(--tm-radius);
      background: var(--tm-surface); border: 1px solid var(--tm-border);
      &:hover { border-color: var(--tm-primary); box-shadow: var(--tm-shadow); }
    }
    .slot-main { display: flex; flex-direction: column; gap: 0.3rem; }
    .slot-badges { display: flex; flex-wrap: wrap; align-items: center; gap: 0.4rem; }
    .carrier-name { font-weight: 700; }
    .slot-dates { margin: 0; font-weight: 600; font-size: 0.95rem; }
    .mode-badge, .score-pill, .eco-pill, .delta-badge {
      padding: 0.16rem 0.58rem; border-radius: 999px; font-size: 0.74rem; font-weight: 700;
    }
    .mode-badge {
      background: var(--tm-sky-soft); color: var(--tm-sky-text);
      &.train { background: var(--tm-sage-soft); color: var(--tm-sage-text); }
      &.bus { background: var(--tm-accent-soft); color: var(--tm-accent); }
    }
    .score-pill { background: var(--tm-surface-muted); color: var(--tm-text); }
    .eco-pill { background: #fef3c7; color: #92400e; &.eco-low { background: #dcfce7; color: #166534; } }
    .delta-badge { background: #dcfce7; color: #166534; }
    .slot-pricing { display: flex; flex-direction: column; align-items: flex-end; gap: 0.3rem; }
    .total-price { font-size: 1.3rem; color: var(--tm-primary-dark); }
    .slot-btn { margin-top: 0.2rem; padding: 0.4rem 0.85rem; font-size: 0.82rem; }
  `,
})
export class FlexibleCompareResultsComponent {
  protected readonly i18n = inject(I18nService);
  readonly response = input.required<FlexibleTripCompareResponse>();
  readonly viewAllForSlot = output<FlexibleTripCompareSlot>();

  protected readonly formatPrice = formatPrice;
  protected readonly formatDuration = formatDuration;
  protected readonly formatShortDate = formatShortDate;

  protected modeLabel(mode: TransportMode): string {
    switch (mode) {
      case 'TRAIN':
        return this.i18n.t('compare.modeTrain');
      case 'BUS':
        return this.i18n.t('compare.modeBus');
      default:
        return this.i18n.t('compare.modeFlight');
    }
  }

  protected stopsText(stops: number): string {
    if (stops <= 0) {
      return this.i18n.t('common.direct');
    }
    if (stops === 1) {
      return this.i18n.t('common.stopOne');
    }
    return this.i18n.t('common.stopsMany', { count: stops });
  }

  protected formatCo2(co2Kg: number): string {
    return this.i18n.isEnglish() ? co2Kg.toFixed(1) : co2Kg.toFixed(1).replace('.', ',');
  }

  protected isLowCo2(mode: TransportMode, co2Kg: number): boolean {
    return mode === 'TRAIN' || co2Kg <= 20;
  }
}
