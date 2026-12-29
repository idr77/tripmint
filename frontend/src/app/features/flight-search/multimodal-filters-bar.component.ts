import { Component, computed, inject, input, output, signal } from '@angular/core';
import { I18nService } from '../../i18n/i18n.service';
import {
  countActiveFilters,
  DEFAULT_MULTIMODAL_FILTERS,
  MultimodalFilters,
  TimeWindow,
} from './multimodal-filters.utils';

@Component({
  selector: 'app-multimodal-filters-bar',
  template: `
    <div class="filters-wrapper">
      <div class="filters-header">
        <button
          type="button"
          class="filters-toggle"
          [attr.aria-expanded]="open()"
          (click)="open.set(!open())"
        >
          {{ i18n.t('filters.toggleLabel') }}
          @if (activeCount() > 0) {
            <span class="active-badge">{{ activeCount() }}</span>
          }
        </button>

        @if (activeCount() > 0) {
          <span class="filters-summary">
            {{ i18n.t('filters.showingCount', { shown: totalAfterFilter(), total: totalBeforeFilter() }) }}
          </span>
          <button type="button" class="reset-btn" (click)="reset()">
            {{ i18n.t('filters.reset') }}
          </button>
        }
      </div>

      @if (open()) {
        <div class="filters-grid">
          <label class="filter-field">
            <span>{{ i18n.t('filters.departureWindow') }}</span>
            <select
              [value]="filters().departureWindow"
              (change)="update('departureWindow', $any($event.target).value)"
            >
              <option value="ALL">{{ i18n.t('filters.windowAll') }}</option>
              <option value="MORNING">{{ i18n.t('filters.windowMorning') }}</option>
              <option value="AFTERNOON">{{ i18n.t('filters.windowAfternoon') }}</option>
              <option value="EVENING">{{ i18n.t('filters.windowEvening') }}</option>
            </select>
          </label>

          <label class="filter-field">
            <span>{{ i18n.t('filters.arrivalWindow') }}</span>
            <select
              [value]="filters().arrivalWindow"
              (change)="update('arrivalWindow', $any($event.target).value)"
            >
              <option value="ALL">{{ i18n.t('filters.windowAll') }}</option>
              <option value="MORNING">{{ i18n.t('filters.windowMorning') }}</option>
              <option value="AFTERNOON">{{ i18n.t('filters.windowAfternoon') }}</option>
              <option value="EVENING">{{ i18n.t('filters.windowEvening') }}</option>
            </select>
          </label>

          <label class="filter-field">
            <span>{{ i18n.t('filters.maxStops') }}</span>
            <select
              [value]="filters().maxStops === null ? '' : filters().maxStops"
              (change)="updateNullableNumber('maxStops', $any($event.target).value)"
            >
              <option value="">{{ i18n.t('search.stopsAny') }}</option>
              <option value="0">{{ i18n.t('common.direct') }}</option>
              <option value="1">{{ i18n.t('search.stopsOneMax') }}</option>
              <option value="2">{{ i18n.t('search.stopsTwoMax') }}</option>
            </select>
          </label>

          <label class="filter-field">
            <span>{{ i18n.t('filters.minConnection') }}</span>
            <select
              [value]="filters().minConnectionMinutes === null ? '' : filters().minConnectionMinutes"
              (change)="updateNullableNumber('minConnectionMinutes', $any($event.target).value)"
            >
              <option value="">{{ i18n.t('search.stopsAny') }}</option>
              <option value="30">30 min</option>
              <option value="60">60 min</option>
              <option value="90">90 min</option>
            </select>
          </label>

          @if (hasStayOptions()) {
            <label class="filter-checkbox">
              <input
                type="checkbox"
                [checked]="filters().freeCancellationOnly"
                (change)="update('freeCancellationOnly', $any($event.target).checked)"
              />
              <span>{{ i18n.t('filters.freeCancelStay') }}</span>
            </label>
          }
        </div>
      }
    </div>
  `,
  styles: `
    .filters-wrapper {
      margin-bottom: 0.85rem;
      padding: 0.5rem 0.8rem;
      border-radius: 0.65rem;
      border: 1px solid var(--tm-border);
      background: var(--tm-surface);
      font-size: 0.82rem;
    }
    .filters-header {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.5rem 0.75rem;
    }
    .filters-toggle {
      display: inline-flex;
      align-items: center;
      gap: 0.4rem;
      padding: 0.25rem 0.65rem;
      border-radius: 999px;
      border: 1px solid var(--tm-border);
      background: var(--tm-surface-muted);
      color: var(--tm-text);
      font: inherit;
      font-weight: 600;
      cursor: pointer;
    }
    .active-badge {
      padding: 0.05rem 0.42rem;
      border-radius: 999px;
      background: var(--tm-primary);
      color: #fff;
      font-size: 0.72rem;
      font-weight: 700;
    }
    .filters-summary {
      color: var(--tm-text-muted);
      font-size: 0.78rem;
    }
    .reset-btn {
      margin-left: auto;
      background: transparent;
      border: none;
      color: var(--tm-primary-dark);
      font: inherit;
      font-weight: 600;
      cursor: pointer;
      text-decoration: underline;
    }
    .filters-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
      gap: 0.6rem 0.85rem;
      margin-top: 0.65rem;
      padding-top: 0.65rem;
      border-top: 1px solid var(--tm-border);
    }
    .filter-field {
      display: flex;
      flex-direction: column;
      gap: 0.2rem;
      font-size: 0.76rem;
      font-weight: 600;
      color: var(--tm-text-muted);
    }
    .filter-field select {
      padding: 0.35rem 0.5rem;
      border-radius: 0.45rem;
      border: 1px solid var(--tm-border);
      background: var(--tm-surface);
      color: var(--tm-text);
      font: inherit;
      font-weight: 400;
    }
    .filter-checkbox {
      display: inline-flex;
      align-items: center;
      gap: 0.4rem;
      align-self: end;
      padding-bottom: 0.35rem;
      font-weight: 600;
      color: var(--tm-text);
      cursor: pointer;
    }
  `,
})
export class MultimodalFiltersBarComponent {
  protected readonly i18n = inject(I18nService);
  readonly filters = input.required<MultimodalFilters>();
  readonly hasStayOptions = input<boolean>(false);
  readonly totalBeforeFilter = input<number>(0);
  readonly totalAfterFilter = input<number>(0);
  readonly filtersChange = output<MultimodalFilters>();

  protected readonly open = signal(false);
  protected readonly activeCount = computed(() => countActiveFilters(this.filters()));

  protected update<K extends keyof MultimodalFilters>(
    key: K,
    value: MultimodalFilters[K] | TimeWindow,
  ): void {
    this.filtersChange.emit({ ...this.filters(), [key]: value });
  }

  protected updateNullableNumber(
    key: 'maxStops' | 'minConnectionMinutes',
    rawValue: string,
  ): void {
    const parsed = rawValue === '' ? null : Number(rawValue);
    this.filtersChange.emit({
      ...this.filters(),
      [key]: parsed !== null && Number.isFinite(parsed) ? parsed : null,
    });
  }

  protected reset(): void {
    this.filtersChange.emit(DEFAULT_MULTIMODAL_FILTERS);
  }
}
