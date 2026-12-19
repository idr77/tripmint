import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { AlertItem, AlertListResponse } from '../models/alert.model';
import { AuthService } from './auth.service';

@Injectable({ providedIn: 'root' })
export class AlertService {
  private readonly http = inject(HttpClient);
  private readonly authService = inject(AuthService);
  private readonly endpoint = '/api/v1/alerts';

  readonly unreadCount = signal(0);

  list(unreadOnly = false): Observable<AlertListResponse> {
    const params = new HttpParams().set('unreadOnly', String(unreadOnly));
    return this.http.get<AlertListResponse>(this.endpoint, { params }).pipe(
      tap((response) => this.unreadCount.set(response.unreadCount)),
    );
  }

  markRead(id: number): Observable<AlertItem> {
    return this.http.patch<AlertItem>(`${this.endpoint}/${id}/read`, {}).pipe(
      // Resync from the API instead of blindly decrementing: marking an already-read
      // alert must leave the shared unread count untouched.
      tap(() => this.refreshUnreadCount()),
    );
  }

  markAllRead(): Observable<void> {
    return this.http.patch<void>(`${this.endpoint}/read-all`, {}).pipe(
      tap(() => this.unreadCount.set(0)),
    );
  }

  /**
   * Refreshes the header badge without surfacing errors to the UI.
   * Skipped entirely for anonymous visitors so no protected request is fired.
   */
  refreshUnreadCount(): void {
    if (!this.authService.isAuthenticated()) {
      return;
    }
    this.list(true).subscribe({
      next: () => undefined,
      error: () => undefined,
    });
  }

  reset(): void {
    this.unreadCount.set(0);
  }
}
