import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  SavedSearch,
  SavedSearchCheckResponse,
  SavedSearchPatchRequest,
  SavedSearchRequest,
} from '../models/saved-search.model';

@Injectable({ providedIn: 'root' })
export class SavedSearchService {
  private readonly http = inject(HttpClient);
  private readonly endpoint = '/api/v1/saved-searches';

  list(): Observable<SavedSearch[]> {
    return this.http.get<SavedSearch[]>(this.endpoint);
  }

  create(request: SavedSearchRequest): Observable<SavedSearch> {
    return this.http.post<SavedSearch>(this.endpoint, request);
  }

  update(id: number, patch: SavedSearchPatchRequest): Observable<SavedSearch> {
    return this.http.patch<SavedSearch>(`${this.endpoint}/${id}`, patch);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.endpoint}/${id}`);
  }

  checkNow(id: number): Observable<SavedSearchCheckResponse> {
    return this.http.post<SavedSearchCheckResponse>(`${this.endpoint}/${id}/check`, {});
  }
}
