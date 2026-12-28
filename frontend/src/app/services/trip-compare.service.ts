import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { TripCompareRequest, TripCompareResponse } from '../models/trip-compare.model';

@Injectable({ providedIn: 'root' })
export class TripCompareService {
  private readonly http = inject(HttpClient);
  private readonly endpoint = '/api/v1/trips/compare';

  compare(request: TripCompareRequest): Observable<TripCompareResponse> {
    return this.http.post<TripCompareResponse>(this.endpoint, request);
  }
}
