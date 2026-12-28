import { Component, computed, input, output } from '@angular/core';
import { FlightOffer } from '../../models/flight-search.model';
import {
  formatDuration,
  formatPlaceLabel,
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
  protected readonly formatPlaceLabel = formatPlaceLabel;
  protected readonly formatPrice = formatPrice;
  protected readonly formatShortDate = formatShortDate;
  protected readonly formatTime = formatTime;
  protected readonly stopsLabel = stopsLabel;

  protected readonly bookingUrl = computed(() => {
    const offer = this.offer();
    const slices = offer.slices;
    if (slices.length === 0) {
      return null;
    }
    const outbound = slices[0];
    const depDate = outbound.departureAt.slice(0, 10);
    const retDate = slices.length > 1 ? slices[1].departureAt.slice(0, 10) : null;
    const carrierHint =
      offer.airlineName && offer.airlineName.length > 2 ? `${offer.airlineName} flights` : 'Flights';
    const query = retDate
      ? `${carrierHint} from ${outbound.origin} to ${outbound.destination} on ${depDate} through ${retDate}`
      : `${carrierHint} from ${outbound.origin} to ${outbound.destination} on ${depDate}`;
    return `https://www.google.com/travel/flights?q=${encodeURIComponent(query)}&curr=EUR&hl=fr`;
  });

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
