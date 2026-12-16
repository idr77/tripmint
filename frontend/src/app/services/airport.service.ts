import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, of } from 'rxjs';
import { AirportSuggestion } from '../models/airport.model';

@Injectable({ providedIn: 'root' })
export class AirportService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = '/api/v1/airports';

  searchAirports(query: string): Observable<AirportSuggestion[]> {
    const trimmed = query.trim();
    if (trimmed.length < 2) {
      return of([]);
    }
    const params = new HttpParams().set('q', trimmed);
    return this.http.get<AirportSuggestion[]>(this.apiUrl, { params });
  }
}
