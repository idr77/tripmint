import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, OnInit, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { I18nService } from '../../i18n/i18n.service';
import { ApiError } from '../../models/flight-search.model';
import { TripBoard, TripBoardItem } from '../../models/trip-board.model';
import { AuthService } from '../../services/auth.service';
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
  selector: 'app-trip-board-page',
  imports: [ReactiveFormsModule],
  template: `
    <section class="board-page">
      <header class="page-header">
        <div>
          <h2>{{ i18n.t('board.title') }}</h2>
          <p class="page-subtitle">{{ i18n.t('board.subtitle') }}</p>
        </div>
      </header>

      <form class="create-form" (submit)="createBoard($event)">
        <input
          class="title-input"
          type="text"
          maxlength="120"
          [formControl]="titleControl"
          [placeholder]="i18n.t('board.createPlaceholder')"
          [attr.aria-label]="i18n.t('board.createPlaceholder')"
        />
        <button
          type="submit"
          class="tm-btn tm-btn-primary create-btn"
          [disabled]="creating() || titleControl.invalid"
        >
          {{ i18n.t('board.createBtn') }}
        </button>
      </form>

      @if (actionError()) {
        <div class="action-error" role="alert">{{ actionError() }}</div>
      }

      @if (status() === 'loading') {
        <div class="tm-state-card">
          <div class="tm-spinner"></div>
          <p>{{ i18n.t('board.loading') }}</p>
        </div>
      } @else if (status() === 'error') {
        <div class="tm-state-card state-error" role="alert">
          <h2>{{ i18n.t('board.title') }}</h2>
          <p>{{ errorMessage() }}</p>
          <button type="button" class="tm-btn tm-btn-secondary" (click)="load()">
            {{ i18n.t('common.retry') }}
          </button>
        </div>
      } @else if (isEmpty()) {
        <div class="tm-state-card empty-state">
          <p>{{ i18n.t('board.emptyBoards') }}</p>
        </div>
      } @else {
        <div class="board-list">
          @for (board of boards(); track board.id) {
            <article class="board-card">
              <div class="board-header">
                <div class="board-heading">
                  <h3>{{ board.title }}</h3>
                  <span class="count-pill">{{ board.items.length }} / 6</span>
                </div>
                <div class="board-actions">
                  <button
                    type="button"
                    class="tm-btn tm-btn-secondary copy-btn"
                    (click)="copyShareLink(board)"
                  >
                    {{ copiedBoardId() === board.id ? i18n.t('board.linkCopied') : i18n.t('board.copyLink') }}
                  </button>
                  <button
                    type="button"
                    class="tm-btn tm-btn-danger delete-board-btn"
                    [disabled]="busyBoardId() === board.id"
                    (click)="deleteBoard(board.id)"
                  >
                    {{ i18n.t('board.deleteBoard') }}
                  </button>
                </div>
              </div>

              @if (board.items.length === 0) {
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
                      @for (item of board.items; track item.id) {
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
                          <td class="price-cell" [class.best]="isCheapest(board, item)">
                            {{ formatPrice(item.totalPrice, item.currency, i18n.locale()) }}
                          </td>
                          <td>{{ formatDuration(item.durationMinutes) }}</td>
                          <td>{{ stopsLabel(item.stops, i18n.locale()) }}</td>
                          <td>{{ item.co2Kg !== null ? item.co2Kg + ' kg' : '—' }}</td>
                          <td>
                            <div class="row-actions">
                              @if (safeUrl(item.bookingUrl); as url) {
                                <a class="book-link" [href]="url" target="_blank" rel="noopener noreferrer">
                                  {{ i18n.t('board.book') }}
                                </a>
                              }
                              <button
                                type="button"
                                class="remove-item-btn"
                                [disabled]="busyItemId() === item.id"
                                (click)="removeItem(board.id, item.id)"
                              >
                                {{ i18n.t('board.removeItem') }}
                              </button>
                            </div>
                          </td>
                        </tr>
                      }
                    </tbody>
                  </table>
                </div>
              }
            </article>
          }
        </div>
      }
    </section>
  `,
  styles: `
    .page-header { margin-bottom: 1rem; h2 { margin: 0 0 0.25rem; } }
    .page-subtitle { margin: 0; color: var(--tm-text-muted); font-size: 0.9rem; }
    .create-form { display: flex; flex-wrap: wrap; gap: 0.6rem; margin-bottom: 1.25rem; }
    .title-input {
      flex: 1 1 16rem;
      padding: 0.62rem 0.9rem;
      border: 1px solid var(--tm-border);
      border-radius: 999px;
      background: var(--tm-surface);
      color: var(--tm-text);
    }
    .create-btn { padding: 0.6rem 1.2rem; font-size: 0.9rem; }
    .action-error {
      margin-bottom: 1rem;
      padding: 0.7rem 0.9rem;
      border-radius: 0.55rem;
      background: var(--tm-error-bg);
      border: 1px solid var(--tm-error-border);
      color: var(--tm-error-text);
      font-size: 0.88rem;
    }
    .board-list { display: flex; flex-direction: column; gap: 1.15rem; }
    .board-card {
      padding: 1.15rem 1.25rem;
      border-radius: var(--tm-radius);
      background: var(--tm-surface);
      border: 1px solid var(--tm-border);
      box-shadow: var(--tm-shadow-sm);
    }
    .board-header {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      align-items: center;
      gap: 0.75rem;
      margin-bottom: 0.9rem;
    }
    .board-heading { display: flex; align-items: center; gap: 0.55rem; h3 { margin: 0; font-size: 1.1rem; } }
    .count-pill {
      padding: 0.14rem 0.6rem;
      border-radius: 999px;
      background: var(--tm-primary-soft);
      color: var(--tm-primary-dark);
      font-size: 0.75rem;
      font-weight: 700;
    }
    .board-actions { display: flex; flex-wrap: wrap; gap: 0.45rem; .tm-btn { padding: 0.4rem 0.85rem; font-size: 0.82rem; } }
    .empty-items { margin: 0.25rem 0 0; color: var(--tm-text-muted); font-size: 0.88rem; }
    .table-wrap { overflow-x: auto; }
    .compare-table { width: 100%; border-collapse: collapse; font-size: 0.86rem; }
    .compare-table th, .compare-table td {
      padding: 0.6rem 0.55rem;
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
    .row-actions { display: flex; flex-wrap: wrap; align-items: center; gap: 0.45rem; }
    .book-link { font-size: 0.8rem; font-weight: 600; color: var(--tm-primary-dark); text-decoration: none; &:hover { text-decoration: underline; } }
    .remove-item-btn {
      padding: 0.25rem 0.55rem;
      border: 1px solid var(--tm-error-border);
      border-radius: 999px;
      background: var(--tm-error-bg);
      color: var(--tm-error-text);
      font-size: 0.76rem;
      font-weight: 600;
      cursor: pointer;
      &:disabled { opacity: 0.55; cursor: not-allowed; }
    }
  `,
})
export class TripBoardPageComponent implements OnInit {
  private readonly boardService = inject(TripBoardService);
  private readonly authService = inject(AuthService);
  protected readonly i18n = inject(I18nService);

  protected readonly status = signal<LoadStatus>('loading');
  protected readonly boards = signal<readonly TripBoard[]>([]);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly actionError = signal<string | null>(null);
  protected readonly creating = signal(false);
  protected readonly busyBoardId = signal<number | null>(null);
  protected readonly busyItemId = signal<number | null>(null);
  protected readonly copiedBoardId = signal<number | null>(null);

  protected readonly titleControl = new FormControl('', {
    nonNullable: true,
    validators: [Validators.required, Validators.maxLength(120)],
  });

  protected readonly isEmpty = computed(
    () => this.status() === 'success' && this.boards().length === 0,
  );

  protected readonly formatDuration = formatDuration;
  protected readonly formatPlaceLabel = formatPlaceLabel;
  protected readonly formatPrice = formatPrice;
  protected readonly formatShortDate = formatShortDate;
  protected readonly stopsLabel = stopsLabel;

  constructor() {
    effect(() => {
      if (!this.authService.isAuthenticated()) {
        this.boards.set([]);
        this.actionError.set(null);
        this.copiedBoardId.set(null);
      }
    });
  }

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.status.set('loading');
    this.errorMessage.set(null);
    this.boardService.listBoards().subscribe({
      next: (boards) => {
        this.boards.set(boards);
        this.status.set('success');
      },
      error: (err: unknown) => {
        this.errorMessage.set(this.toErrorMessage(err, this.i18n.t('board.publicError')));
        this.status.set('error');
      },
    });
  }

  protected createBoard(event: Event): void {
    event.preventDefault();
    const title = this.titleControl.value.trim();
    if (!title || this.creating()) {
      return;
    }
    this.creating.set(true);
    this.actionError.set(null);
    this.boardService.createBoard({ title }).subscribe({
      next: (created) => {
        this.boards.update((list) => [created, ...list]);
        this.titleControl.reset('');
        this.creating.set(false);
        this.status.set('success');
      },
      error: (err: unknown) => {
        this.creating.set(false);
        this.actionError.set(this.toErrorMessage(err, this.i18n.t('board.addError')));
      },
    });
  }

  protected removeItem(boardId: number, itemId: number): void {
    this.busyItemId.set(itemId);
    this.actionError.set(null);
    this.boardService.removeItem(boardId, itemId).subscribe({
      next: () => {
        this.boards.update((list) =>
          list.map((board) =>
            board.id === boardId
              ? { ...board, items: board.items.filter((item) => item.id !== itemId) }
              : board,
          ),
        );
        this.busyItemId.set(null);
      },
      error: (err: unknown) => {
        this.busyItemId.set(null);
        this.actionError.set(this.toErrorMessage(err, this.i18n.t('board.addError')));
      },
    });
  }

  protected deleteBoard(boardId: number): void {
    this.busyBoardId.set(boardId);
    this.actionError.set(null);
    this.boardService.deleteBoard(boardId).subscribe({
      next: () => {
        this.boards.update((list) => list.filter((board) => board.id !== boardId));
        this.busyBoardId.set(null);
      },
      error: (err: unknown) => {
        this.busyBoardId.set(null);
        this.actionError.set(this.toErrorMessage(err, this.i18n.t('board.publicError')));
      },
    });
  }

  protected copyShareLink(board: TripBoard): void {
    const shareUrl = `${window.location.origin}/boards/shared/${board.shareToken}`;
    const clipboard = navigator?.clipboard;
    if (clipboard?.writeText) {
      void clipboard.writeText(shareUrl).catch(() => undefined);
    }
    this.copiedBoardId.set(board.id);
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

  private toErrorMessage(err: unknown, fallback: string): string {
    if (err instanceof HttpErrorResponse) {
      const body = err.error as Partial<ApiError> | null;
      if (body?.message) {
        return body.message;
      }
    }
    return fallback;
  }
}
