import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute } from '@angular/router';
import { of, switchMap, catchError } from 'rxjs';
import { I18nService } from '../../i18n/i18n.service';
import { TripBoard, TripBoardItem } from '../../models/trip-board.model';
import { TripBoardService } from '../../services/trip-board.service';
import {
  formatDuration,
  formatPlaceLabel,
  formatPrice,
  formatShortDate,
  stopsLabel,
} from '../flight-search/flight-format.utils';

type LoadStatus = 'loading' | 'success' | 'error';

@Component({
  selector: 'app-trip-board-public',
  template: `
    <section class="public-board">
      @if (status() === 'loading') {
        <div class="tm-state-card">
          <div class="tm-spinner"></div>
          <p>{{ i18n.t('board.loading') }}</p>
        </div>
      } @else if (status() === 'error' || !board()) {
        <div class="tm-state-card state-error" role="alert">
          <h2>{{ i18n.t('board.title') }}</h2>
          <p>{{ i18n.t('board.publicError') }}</p>
        </div>
      } @else {
        @if (board(); as b) {
          <article class="board-card">
            <header class="board-header">
              <div>
                <span class="public-badge">{{ i18n.t('board.publicBadge') }}</span>
                <h2>{{ b.title }}</h2>
              </div>
              <span class="count-pill">{{ b.items.length }}</span>
            </header>

            @if (b.items.length === 0) {
              <p class="empty-items">{{ i18n.t('board.emptyItems') }}</p>
            } @else {
              <div class="table-wrap">
                <table class="compare-table">
                  <thead>
                    <tr>
                      <th>{{ i18n.t('board.colOption') }}</th>
                      <th>{{ i18n.t('board.colMode') }}</th>
                      <th>{{ i18n.t('board.colRoute') }}</th>
                      <th>{{ i18n.t('board.colPrice') }}</th>
                      <th>{{ i18n.t('board.colDuration') }}</th>
                      <th>{{ i18n.t('board.colStops') }}</th>
                      <th>{{ i18n.t('board.colCo2') }}</th>
                      <th>{{ i18n.t('board.colAction') }}</th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (item of b.items; track item.id) {
                      <tr>
                        <td>
                          <strong class="item-label">{{ item.label }}</strong>
                          <span class="item-carrier">{{ item.carrierName }}</span>
                        </td>
                        <td>
                          <span
                            class="mode-badge"
                            [class.train]="isMode(item.mode, 'TRAIN')"
                            [class.bus]="isMode(item.mode, 'BUS')"
                          >
                            {{ modeLabel(item.mode) }}
                          </span>
                        </td>
                        <td>
                          <div class="route-cell">
                            <span>{{ formatPlaceLabel(item.origin, i18n.locale()) }} → {{ formatPlaceLabel(item.destination, i18n.locale()) }}</span>
                            <span class="dates-muted">
                              {{ formatShortDate(item.departureDate, i18n.locale()) }}
                              @if (item.returnDate) {
                                – {{ formatShortDate(item.returnDate, i18n.locale()) }}
                              }
                            </span>
                          </div>
                        </td>
                        <td class="price-cell" [class.best]="isCheapest(b, item)">
                          {{ formatPrice(item.totalPrice, item.currency, i18n.locale()) }}
                        </td>
                        <td>{{ formatDuration(item.durationMinutes) }}</td>
                        <td>{{ stopsLabel(item.stops, i18n.locale()) }}</td>
                        <td>{{ item.co2Kg !== null ? item.co2Kg + ' kg' : '—' }}</td>
                        <td>
                          @if (safeUrl(item.bookingUrl); as url) {
                            <a class="book-link" [href]="url" target="_blank" rel="noopener noreferrer">
                              {{ i18n.t('board.book') }}
                            </a>
                          } @else {
                            <span>—</span>
                          }
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            }
          </article>
        }
      }
    </section>
  `,
  styles: `
    .board-card {
      padding: 1.25rem;
      border-radius: var(--tm-radius);
      background: var(--tm-surface);
      border: 1px solid var(--tm-border);
      box-shadow: var(--tm-shadow-sm);
    }
    .board-header {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      align-items: flex-start;
      gap: 0.75rem;
      margin-bottom: 1rem;
      h2 { margin: 0.4rem 0 0; }
    }
    .public-badge {
      display: inline-block;
      padding: 0.18rem 0.65rem;
      border-radius: 999px;
      background: var(--tm-sky-soft);
      color: var(--tm-sky-text);
      font-size: 0.76rem;
      font-weight: 700;
    }
    .count-pill {
      padding: 0.18rem 0.65rem;
      border-radius: 999px;
      background: var(--tm-primary-soft);
      color: var(--tm-primary-dark);
      font-size: 0.78rem;
      font-weight: 700;
    }
    .empty-items { margin: 0; color: var(--tm-text-muted); font-size: 0.9rem; }
    .table-wrap { overflow-x: auto; }
    .compare-table { width: 100%; border-collapse: collapse; font-size: 0.86rem; }
    .compare-table th, .compare-table td {
      padding: 0.62rem 0.55rem;
      border-bottom: 1px solid var(--tm-border);
      text-align: left;
      vertical-align: middle;
    }
    .compare-table th { font-size: 0.76rem; color: var(--tm-text-muted); text-transform: uppercase; letter-spacing: 0.03em; }
    .item-label { display: block; color: var(--tm-text); }
    .item-carrier, .dates-muted { display: block; font-size: 0.78rem; color: var(--tm-text-muted); }
    .route-cell { display: flex; flex-direction: column; gap: 0.1rem; white-space: nowrap; }
    .mode-badge {
      padding: 0.16rem 0.55rem;
      border-radius: 999px;
      font-size: 0.74rem;
      font-weight: 700;
      background: var(--tm-sky-soft);
      color: var(--tm-sky-text);
      &.train { background: var(--tm-sage-soft); color: var(--tm-sage-text); }
      &.bus { background: var(--tm-accent-soft); color: var(--tm-accent); }
    }
    .price-cell { font-weight: 700; white-space: nowrap; &.best { color: var(--tm-primary-dark); } }
    .book-link { font-size: 0.8rem; font-weight: 600; color: var(--tm-primary-dark); text-decoration: none; &:hover { text-decoration: underline; } }
  `,
})
export class TripBoardPublicComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly boardService = inject(TripBoardService);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly i18n = inject(I18nService);

  protected readonly status = signal<LoadStatus>('loading');
  protected readonly board = signal<TripBoard | null>(null);

  protected readonly formatDuration = formatDuration;
  protected readonly formatPlaceLabel = formatPlaceLabel;
  protected readonly formatPrice = formatPrice;
  protected readonly formatShortDate = formatShortDate;
  protected readonly stopsLabel = stopsLabel;

  constructor() {
    this.route.paramMap
      .pipe(
        switchMap((params) => {
          const token = params.get('token');
          if (!token) {
            this.status.set('error');
            return of(null);
          }
          this.status.set('loading');
          return this.boardService.getPublicBoard(token).pipe(
            catchError(() => {
              this.status.set('error');
              return of(null);
            }),
          );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((loaded) => {
        if (loaded) {
          this.board.set(loaded);
          this.status.set('success');
        }
      });
  }

  protected modeLabel(mode: string): string {
    switch (mode.toUpperCase()) {
      case 'TRAIN':
        return this.i18n.t('compare.modeTrain');
      case 'BUS':
        return this.i18n.t('compare.modeBus');
      case 'FLIGHT':
        return this.i18n.t('compare.modeFlight');
      default:
        return mode;
    }
  }

  protected isMode(mode: string, target: string): boolean {
    return mode.toUpperCase() === target;
  }

  protected isCheapest(board: TripBoard, item: TripBoardItem): boolean {
    if (board.items.length < 2) {
      return false;
    }
    const min = Math.min(...board.items.map((candidate) => candidate.totalPrice));
    return item.totalPrice === min;
  }

  protected safeUrl(url: string | null): string | null {
    if (!url) {
      return null;
    }
    return /^https?:\/\//i.test(url) ? url : null;
  }
}
