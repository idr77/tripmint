import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  FlexibleTripCompareRequest,
  FlexibleTripCompareResponse,
} from '../models/flexible-compare.model';
import { TripCompareRequest, TripCompareResponse } from '../models/trip-compare.model';

@Injectable({ providedIn: 'root' })
export class TripCompareService {
  private readonly http = inject(HttpClient);
  private readonly endpoint = '/api/v1/trips/compare';
  private readonly flexibleEndpoint = '/api/v1/trips/compare/flexible';

  compare(request: TripCompareRequest): Observable<TripCompareResponse> {
    return this.http.post<TripCompareResponse>(this.endpoint, request);
  }

  compareFlexible(request: FlexibleTripCompareRequest): Observable<FlexibleTripCompareResponse> {
    return this.http.post<FlexibleTripCompareResponse>(this.flexibleEndpoint, request);
  }
}
