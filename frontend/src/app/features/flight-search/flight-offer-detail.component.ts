import { Component, input, output } from '@angular/core';
import { FlightOffer } from '../../models/flight-search.model';
import {
  formatDuration,
  formatPrice,
  formatShortDate,
  formatTime,
  stopsLabel,
} from './flight-format.utils';

@Component({
  selector: 'app-flight-offer-detail',
  templateUrl: './flight-offer-detail.component.html',
  styleUrl: './flight-offer-detail.component.scss',
  host: {
    '(document:keydown.escape)': 'closed.emit()',
  },
})
export class FlightOfferDetailComponent {
  readonly offer = input.required<FlightOffer>();
  readonly closed = output<void>();

  protected readonly formatDuration = formatDuration;
  protected readonly formatPrice = formatPrice;
  protected readonly formatShortDate = formatShortDate;
  protected readonly formatTime = formatTime;
  protected readonly stopsLabel = stopsLabel;

  protected formatExpiry(isoInstant: string | null): string | null {
    if (!isoInstant) {
      return null;
    }
    const parsed = new Date(isoInstant);
    if (Number.isNaN(parsed.getTime())) {
      return null;
    }
    return new Intl.DateTimeFormat('fr-FR', {
      hour: '2-digit',
      minute: '2-digit',
      day: 'numeric',
      month: 'short',
    }).format(parsed);
  }
}
