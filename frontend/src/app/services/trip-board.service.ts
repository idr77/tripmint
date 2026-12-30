import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  AddBoardItemRequest,
  CreateBoardRequest,
  TripBoard,
  TripBoardItem,
} from '../models/trip-board.model';

@Injectable({ providedIn: 'root' })
export class TripBoardService {
  private readonly http = inject(HttpClient);
  private readonly endpoint = '/api/v1/boards';

  listBoards(): Observable<readonly TripBoard[]> {
    return this.http.get<readonly TripBoard[]>(this.endpoint);
  }

  createBoard(request: CreateBoardRequest): Observable<TripBoard> {
    return this.http.post<TripBoard>(this.endpoint, request);
  }

  addItem(boardId: number, request: AddBoardItemRequest): Observable<TripBoardItem> {
    return this.http.post<TripBoardItem>(`${this.endpoint}/${boardId}/items`, request);
  }

  removeItem(boardId: number, itemId: number): Observable<void> {
    return this.http.delete<void>(`${this.endpoint}/${boardId}/items/${itemId}`);
  }

  deleteBoard(boardId: number): Observable<void> {
    return this.http.delete<void>(`${this.endpoint}/${boardId}`);
  }

  getPublicBoard(shareToken: string): Observable<TripBoard> {
    return this.http.get<TripBoard>(
      `${this.endpoint}/public/${encodeURIComponent(shareToken)}`,
    );
  }
}
