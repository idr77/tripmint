import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { I18nService } from '../../i18n/i18n.service';
import { TransportMode } from '../../models/trip-compare.model';
import {
  buildTripIcs,
  CalendarSegmentInput,
  CalendarStayInput,
  downloadIcsFile,
} from './ics-export.utils';

interface ChecklistItem {
  readonly id: string;
  readonly label: string;
}

const STORAGE_PREFIX = 'tripmint.checklist.';

@Component({
  selector: 'app-trip-export-checklist',
  template: `
    <section class="export-checklist-card">
      <div class="export-row">
        <div>
          <h4>{{ i18n.t('export.title') }}</h4>
          <p class="subtitle">{{ i18n.t('export.progress', { done: doneCount(), total: items().length }) }}</p>
        </div>
        <button type="button" class="tm-btn tm-btn-secondary export-btn" (click)="exportIcs()">
          {{ i18n.t('export.icsBtn') }}
        </button>
      </div>

      @if (exportedNotice()) {
        <p class="export-notice" role="status">{{ i18n.t('export.icsDone') }}</p>
      }

      <ul class="checklist">
        @for (item of items(); track item.id) {
          <li>
            <label class="checklist-item" [class.checked]="isChecked(item.id)">
              <input
                type="checkbox"
                [checked]="isChecked(item.id)"
                (change)="toggleItem(item.id)"
              />
              <span>{{ item.label }}</span>
            </label>
          </li>
        }
      </ul>
    </section>
  `,
  styles: `
    .export-checklist-card {
      margin-top: 1.1rem;
      padding: 0.85rem 0.95rem;
      border-radius: 0.7rem;
      border: 1px solid var(--tm-border);
      background: var(--tm-surface-muted);
    }
    .export-row {
      display: flex;
      flex-wrap: wrap;
      justify-content: space-between;
      align-items: center;
      gap: 0.5rem;
      h4 { margin: 0 0 0.15rem; font-size: 0.92rem; }
    }
    .subtitle { margin: 0; font-size: 0.78rem; color: var(--tm-text-muted); }
    .export-btn { padding: 0.4rem 0.8rem; font-size: 0.82rem; }
    .export-notice {
      margin: 0.5rem 0 0;
      padding: 0.35rem 0.6rem;
      border-radius: 0.45rem;
      background: #dcfce7;
      color: #166534;
      font-size: 0.78rem;
      font-weight: 600;
    }
    .checklist {
      list-style: none;
      margin: 0.65rem 0 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: 0.38rem;
    }
    .checklist-item {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      font-size: 0.83rem;
      cursor: pointer;
      &.checked span {
        text-decoration: line-through;
        color: var(--tm-text-muted);
      }
    }
  `,
})
export class TripExportChecklistComponent {
  protected readonly i18n = inject(I18nService);

  readonly tripId = input.required<string>();
  readonly title = input.required<string>();
  readonly mode = input.required<TransportMode>();
  readonly segments = input.required<readonly CalendarSegmentInput[]>();
  readonly stay = input<CalendarStayInput | null>(null);
  readonly bookingUrl = input<string | null>(null);
  readonly hasHiddenBaggage = input<boolean>(false);
  readonly hasAirportTransfer = input<boolean>(false);

  private readonly checkedIds = signal<ReadonlySet<string>>(new Set());
  protected readonly exportedNotice = signal(false);

  protected readonly items = computed<readonly ChecklistItem[]>(() => {
    const mode = this.mode();
    const list: ChecklistItem[] = [
      { id: 'id', label: this.i18n.t('export.itemId') },
      { id: 'ticket', label: this.i18n.t('export.itemTicket') },
      {
        id: 'arrival',
        label:
          mode === 'FLIGHT'
            ? this.i18n.t('export.itemArriveFlight')
            : this.i18n.t('export.itemArriveStation'),
      },
    ];
    if (mode === 'FLIGHT' || this.hasHiddenBaggage()) {
      list.push({ id: 'baggage', label: this.i18n.t('export.itemBaggage') });
    }
    if (this.stay()) {
      list.push({ id: 'stay', label: this.i18n.t('export.itemStay') });
    }
    if (mode === 'FLIGHT' && this.hasAirportTransfer()) {
      list.push({ id: 'transfer', label: this.i18n.t('export.itemTransfer') });
    }
    return list;
  });

  protected readonly doneCount = computed(
    () => this.items().filter((item) => this.checkedIds().has(item.id)).length,
  );

  constructor() {
    effect(() => {
      const id = this.tripId();
      this.checkedIds.set(readChecked(id));
      this.exportedNotice.set(false);
    });
  }

  protected isChecked(itemId: string): boolean {
    return this.checkedIds().has(itemId);
  }

  protected toggleItem(itemId: string): void {
    const next = new Set(this.checkedIds());
    if (next.has(itemId)) {
      next.delete(itemId);
    } else {
      next.add(itemId);
    }
    this.checkedIds.set(next);
    persistChecked(this.tripId(), next);
  }

  protected exportIcs(): void {
    const content = buildTripIcs({
      tripId: this.tripId(),
      title: this.title(),
      segments: this.segments(),
      stay: this.stay(),
      bookingUrl: this.bookingUrl(),
    });
    const safeName = `tripmint-${this.tripId().replace(/[^a-zA-Z0-9_-]/g, '-')}.ics`;
    downloadIcsFile(safeName, content);
    this.exportedNotice.set(true);
  }
}

function readChecked(tripId: string): Set<string> {
  if (typeof localStorage === 'undefined') {
    return new Set();
  }
  try {
    const raw = localStorage.getItem(`${STORAGE_PREFIX}${tripId}`);
    if (!raw) {
      return new Set();
    }
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? new Set(parsed.filter((v): v is string => typeof v === 'string')) : new Set();
  } catch {
    return new Set();
  }
}

function persistChecked(tripId: string, ids: ReadonlySet<string>): void {
  if (typeof localStorage === 'undefined') {
    return;
  }
  try {
    localStorage.setItem(`${STORAGE_PREFIX}${tripId}`, JSON.stringify([...ids]));
  } catch {
    // Ignore storage errors (private mode / quota).
  }
}
