import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { FlightSearchRequest, FlightSearchResponse } from '../models/flight-search.model';

@Injectable({ providedIn: 'root' })
export class FlightSearchService {
  private readonly http = inject(HttpClient);
  private readonly endpoint = '/api/v1/flights/search';

  search(request: FlightSearchRequest): Observable<FlightSearchResponse> {
    return this.http.post<FlightSearchResponse>(this.endpoint, request);
  }
}
