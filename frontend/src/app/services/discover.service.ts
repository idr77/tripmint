import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { DiscoverRequest, DiscoverResponse } from '../models/discover.model';

@Injectable({ providedIn: 'root' })
export class DiscoverService {
  private readonly http = inject(HttpClient);
  private readonly endpoint = '/api/v1/discover';

  discover(request: DiscoverRequest): Observable<DiscoverResponse> {
    return this.http.post<DiscoverResponse>(this.endpoint, request);
  }
}
