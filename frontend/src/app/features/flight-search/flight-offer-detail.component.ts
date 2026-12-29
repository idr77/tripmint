import { Component, computed, inject, input, output } from '@angular/core';
import { FlightOffer } from '../../models/flight-search.model';
import { PriceTrendResponse } from '../../models/pricing.model';
import { I18nService } from '../../i18n/i18n.service';
import {
  formatDuration,
  formatPlaceLabel,
  formatPrice,
  formatShortDate,
  formatTime,
  stopsLabel,
} from './flight-format.utils';
import { CalendarSegmentInput } from './ics-export.utils';
import { PriceTrendChartComponent } from './price-trend-chart.component';
import { TripExportChecklistComponent } from './trip-export-checklist.component';

@Component({
  selector: 'app-flight-offer-detail',
  imports: [PriceTrendChartComponent, TripExportChecklistComponent],
  templateUrl: './flight-offer-detail.component.html',
  styleUrl: './flight-offer-detail.component.scss',
  host: {
    '(document:keydown.escape)': 'closed.emit()',
  },
})
export class FlightOfferDetailComponent {
  protected readonly i18n = inject(I18nService);
  readonly offer = input.required<FlightOffer>();
  readonly priceTrend = input<PriceTrendResponse | null>(null);
  readonly closed = output<void>();

  protected readonly formatDuration = formatDuration;
  protected readonly formatPlaceLabel = formatPlaceLabel;
  protected readonly formatPrice = formatPrice;
  protected readonly formatShortDate = formatShortDate;
  protected readonly formatTime = formatTime;
  protected readonly stopsLabel = stopsLabel;

  protected readonly bookingUrl = computed(() => {
    const offer = this.offer();
    if (offer.bookingUrl) {
      return offer.bookingUrl;
    }
    const slices = offer.slices;
    if (slices.length === 0) {
      return null;
    }
    const outbound = slices[0];
    const depDate = outbound.departureAt.slice(0, 10);
    const retDate = slices.length > 1 ? slices[1].departureAt.slice(0, 10) : null;
    const query = retDate
      ? `Flights from ${outbound.origin} to ${outbound.destination} on ${depDate} through ${retDate}`
      : `Flights from ${outbound.origin} to ${outbound.destination} on ${depDate}`;
    return `https://www.google.com/travel/flights?q=${encodeURIComponent(query)}&curr=EUR`;
  });

  protected readonly calendarSegments = computed<readonly CalendarSegmentInput[]>(() => {
    const offer = this.offer();
    const bookingUrl = this.bookingUrl();
    const result: CalendarSegmentInput[] = [];
    for (const slice of offer.slices) {
      for (const seg of slice.segments) {
        const originLabel = formatPlaceLabel(seg.origin, this.i18n.locale());
        const destinationLabel = formatPlaceLabel(seg.destination, this.i18n.locale());
        result.push({
          summary: `${seg.marketingCarrierName} ${seg.flightNumber} — ${originLabel} → ${destinationLabel}`,
          departureAt: seg.departureAt,
          arrivalAt: seg.arrivalAt,
          originLabel,
          destinationLabel,
          carrier: seg.marketingCarrierName,
          serviceNumber: seg.flightNumber,
          bookingUrl,
        });
      }
    }
    return result;
  });

  protected formatExpiry(isoInstant: string | null): string | null {
    if (!isoInstant) {
      return null;
    }
    const parsed = new Date(isoInstant);
    if (Number.isNaN(parsed.getTime())) {
      return null;
    }
    return new Intl.DateTimeFormat(this.i18n.locale(), {
      hour: '2-digit',
      minute: '2-digit',
      day: 'numeric',
      month: 'short',
    }).format(parsed);
  }
}
