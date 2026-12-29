import { Component, computed, inject, input, output } from '@angular/core';
import { I18nService } from '../../i18n/i18n.service';
import { HiddenCostsConfig, hasAnyHiddenCost } from './hidden-costs.utils';

@Component({
  selector: 'app-hidden-costs-bar',
  template: `
    <div class="hidden-costs-bar" role="group" [attr.aria-label]="i18n.t('hiddenCosts.aria')">
      <span class="bar-label">{{ i18n.t('hiddenCosts.title') }}</span>
      <div class="toggles">
        <button
          type="button"
          class="cost-chip"
          [class.active]="config().includeCabinBag"
          [attr.aria-pressed]="config().includeCabinBag"
          (click)="toggle('includeCabinBag')"
        >
          {{ i18n.t('hiddenCosts.cabinBag', { price: cabinPrice() }) }}
        </button>
        <button
          type="button"
          class="cost-chip"
          [class.active]="config().includeCheckedBag"
          [attr.aria-pressed]="config().includeCheckedBag"
          (click)="toggle('includeCheckedBag')"
        >
          {{ i18n.t('hiddenCosts.checkedBag', { price: checkedPrice() }) }}
        </button>
        <button
          type="button"
          class="cost-chip"
          [class.active]="config().includeAirportTransfer"
          [attr.aria-pressed]="config().includeAirportTransfer"
          (click)="toggle('includeAirportTransfer')"
        >
          {{ i18n.t('hiddenCosts.transfer', { price: transferPrice() }) }}
        </button>
      </div>
      @if (anyActive()) {
        <span class="bar-hint">{{ i18n.t('hiddenCosts.trainIncludedHint') }}</span>
      }
    </div>
  `,
  styles: `
    .hidden-costs-bar {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.45rem 0.7rem;
      margin-bottom: 0.85rem;
      padding: 0.55rem 0.8rem;
      border-radius: 0.65rem;
      border: 1px dashed var(--tm-border);
      background: var(--tm-surface-muted);
      font-size: 0.82rem;
    }
    .bar-label {
      font-weight: 700;
      color: var(--tm-text);
    }
    .toggles {
      display: flex;
      flex-wrap: wrap;
      gap: 0.4rem;
    }
    .cost-chip {
      padding: 0.25rem 0.65rem;
      border-radius: 999px;
      border: 1px solid var(--tm-border);
      background: var(--tm-surface);
      color: var(--tm-text);
      font: inherit;
      font-size: 0.78rem;
      font-weight: 600;
      cursor: pointer;
      transition: background 0.15s ease, border-color 0.15s ease;
    }
    .cost-chip.active {
      background: var(--tm-primary);
      border-color: var(--tm-primary);
      color: #fff;
    }
    .bar-hint {
      font-size: 0.76rem;
      color: #166534;
      font-weight: 600;
    }
  `,
})
export class HiddenCostsBarComponent {
  protected readonly i18n = inject(I18nService);
  readonly config = input.required<HiddenCostsConfig>();
  readonly passengers = input<number>(1);
  readonly isRoundTrip = input<boolean>(false);
  readonly configChange = output<HiddenCostsConfig>();

  private readonly multiplier = computed(() => Math.max(1, this.passengers()) * (this.isRoundTrip() ? 2 : 1));
  protected readonly cabinPrice = computed(() => 25 * this.multiplier());
  protected readonly checkedPrice = computed(() => 45 * this.multiplier());
  protected readonly transferPrice = computed(() => 18 * this.multiplier());
  protected readonly anyActive = computed(() => hasAnyHiddenCost(this.config()));

  protected toggle(key: keyof HiddenCostsConfig): void {
    const current = this.config();
    this.configChange.emit({ ...current, [key]: !current[key] });
  }
}
