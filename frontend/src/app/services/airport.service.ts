import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, of } from 'rxjs';
import { AirportSuggestion, PlaceSuggestion } from '../models/airport.model';

@Injectable({ providedIn: 'root' })
export class AirportService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = '/api/v1/airports';
  private readonly placesUrl = '/api/v1/places';

  searchAirports(query: string): Observable<AirportSuggestion[]> {
    const trimmed = query.trim();
    if (trimmed.length < 2) {
      return of([]);
    }
    const params = new HttpParams().set('q', trimmed);
    return this.http.get<AirportSuggestion[]>(this.apiUrl, { params });
  }

  searchPlaces(query: string): Observable<PlaceSuggestion[]> {
    const trimmed = query.trim();
    if (trimmed.length < 2) {
      return of([]);
    }
    const params = new HttpParams().set('q', trimmed);
    return this.http.get<PlaceSuggestion[]>(this.placesUrl, { params });
  }
}
