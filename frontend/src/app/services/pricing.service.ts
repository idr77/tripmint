import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { CabinClass } from '../models/flight-search.model';
import { PriceTrendResponse } from '../models/pricing.model';

export interface PriceTrendQuery {
  readonly origin: string;
  readonly destination: string;
  readonly cabinClass: CabinClass;
  readonly currentPrice?: number | null;
  readonly windowDays?: number;
}

@Injectable({ providedIn: 'root' })
export class PricingService {
  private readonly http = inject(HttpClient);
  private readonly trendsEndpoint = '/api/v1/pricing/trends';

  getTrend(query: PriceTrendQuery): Observable<PriceTrendResponse> {
    let params = new HttpParams()
      .set('origin', query.origin.trim().toUpperCase())
      .set('destination', query.destination.trim().toUpperCase())
      .set('cabinClass', query.cabinClass);

    if (query.currentPrice !== null && query.currentPrice !== undefined) {
      params = params.set('currentPrice', query.currentPrice.toFixed(2));
    }
    if (query.windowDays !== undefined) {
      params = params.set('windowDays', String(query.windowDays));
    }

    return this.http.get<PriceTrendResponse>(this.trendsEndpoint, { params });
  }
}
