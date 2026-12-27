import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { SearchHistoryResponse } from '../models/search-history.model';

@Injectable({ providedIn: 'root' })
export class SearchHistoryService {
  private readonly http = inject(HttpClient);
  private readonly endpoint = '/api/v1/search-history';

  list(): Observable<SearchHistoryResponse> {
    return this.http.get<SearchHistoryResponse>(this.endpoint);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.endpoint}/${id}`);
  }

  clearAll(): Observable<void> {
    return this.http.delete<void>(this.endpoint);
  }
}
