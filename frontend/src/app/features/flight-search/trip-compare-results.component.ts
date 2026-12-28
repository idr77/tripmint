import { Component, computed, HostListener, input, signal } from '@angular/core';
import { TripCompareOption, TripCompareResponse } from '../../models/trip-compare.model';
import { formatDuration, formatPrice } from './flight-format.utils';

@Component({
  selector: 'app-trip-compare-results',
  templateUrl: './trip-compare-results.component.html',
  styleUrl: './trip-compare-results.component.scss',
})
export class TripCompareResultsComponent {
  readonly response = input.required<TripCompareResponse>();

  protected readonly selectedOptionId = signal<string | null>(null);

  protected readonly isEmpty = computed(() => this.response().options.length === 0);

  protected readonly selectedOption = computed<TripCompareOption | null>(() => {
    const id = this.selectedOptionId();
    if (!id) {
      return null;
    }
    return this.response().options.find((opt) => opt.id === id) ?? null;
  });

  protected readonly dataSourceLabel = computed(() => {
    switch (this.response().meta.dataSource) {
      case 'DUFFEL_SANDBOX':
        return 'Duffel Sandbox (vols réels test)';
      case 'HYBRID_DEMO':
        return 'Hybride : Duffel Sandbox + stubs train/séjour';
      default:
        return 'Mode démo simulé (données indicatives)';
    }
  });

  protected readonly formatPrice = formatPrice;
  protected readonly formatDuration = formatDuration;

  @HostListener('document:keydown.escape')
  protected closeDetail(): void {
    this.selectedOptionId.set(null);
  }

  protected openDetail(option: TripCompareOption): void {
    this.selectedOptionId.set(option.id);
  }
}
