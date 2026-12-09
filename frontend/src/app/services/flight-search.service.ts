import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  FlexibleFlightSearchRequest,
  FlexibleFlightSearchResponse,
  FlightSearchRequest,
  FlightSearchResponse,
} from '../models/flight-search.model';

@Injectable({ providedIn: 'root' })
export class FlightSearchService {
  private readonly http = inject(HttpClient);
  private readonly fixedEndpoint = '/api/v1/flights/search';
  private readonly flexibleEndpoint = '/api/v1/flights/search/flexible';

  search(request: FlightSearchRequest): Observable<FlightSearchResponse> {
    return this.http.post<FlightSearchResponse>(this.fixedEndpoint, request);
  }

  searchFlexible(request: FlexibleFlightSearchRequest): Observable<FlexibleFlightSearchResponse> {
    return this.http.post<FlexibleFlightSearchResponse>(this.flexibleEndpoint, request);
  }
}
