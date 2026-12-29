import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { describe, expect, it, vi } from 'vitest';
import { SearchHistoryEntry } from '../../models/search-history.model';
import { AuthService } from '../../services/auth.service';
import { SearchHistoryService } from '../../services/search-history.service';
import { HistoryPageComponent } from './history-page.component';

const SAMPLE_ENTRY: SearchHistoryEntry = {
  id: 101,
  searchMode: 'FIXED',
  origin: 'CDG',
  destination: 'LIS',
  departureDate: '2027-04-02',
  returnDate: '2027-04-09',
  windowStartDate: null,
  windowEndDate: null,
  stayDurationDays: null,
  passengers: 1,
  cabinClass: 'ECONOMY',
  maxStops: 0,
  maxBudget: 250,
  cheapestPrice: 148.5,
  resultsCount: 12,
  searchedAt: '2026-12-27T10:15:30Z',
};

describe('HistoryPageComponent', () => {
  async function setup(options?: {
    entries?: SearchHistoryEntry[];
    failLoad?: boolean;
  }) {
    const isAuthenticated = signal(true);
    const list = vi.fn(() =>
      options?.failLoad
        ? throwError(() => new Error('boom'))
        : of({ entries: options?.entries ?? [SAMPLE_ENTRY] }),
    );
    const del = vi.fn(() => of(undefined));
    const clearAll = vi.fn(() => of(undefined));

    await TestBed.configureTestingModule({
      imports: [HistoryPageComponent],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: { isAuthenticated: isAuthenticated.asReadonly() } },
        { provide: SearchHistoryService, useValue: { list, delete: del, clearAll } },
      ],
    }).compileComponents();

    const fixture: ComponentFixture<HistoryPageComponent> =
      TestBed.createComponent(HistoryPageComponent);
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    fixture.detectChanges();
    return { fixture, list, del, clearAll, navigateSpy, isAuthenticated };
  }

  it('renders history entries and relaunches with query params', async () => {
    const { fixture, navigateSpy } = await setup();
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).toContain('Paris-CDG (CDG) → Lisbonne (LIS)');
    expect(el.textContent).toContain('12 résultats');

    el.querySelector<HTMLButtonElement>('.relaunch-btn')?.click();
    expect(navigateSpy).toHaveBeenCalledWith(['/'], {
      queryParams: {
        mode: 'fixed',
        origin: 'CDG',
        destination: 'LIS',
        departureDate: '2027-04-02',
        returnDate: '2027-04-09',
        passengers: '1',
        maxBudget: '250',
        cabinClass: 'ECONOMY',
        maxStops: '0',
      },
    });
  });

  it('renders empty state when there are no entries', async () => {
    const { fixture } = await setup({ entries: [] });
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Aucune recherche récente');
  });

  it('renders error state when loading fails', async () => {
    const { fixture } = await setup({ failLoad: true });
    expect((fixture.nativeElement as HTMLElement).textContent).toContain(
      'Impossible de charger votre historique',
    );
  });

  it('confirms and deletes a single entry', async () => {
    const { fixture, del } = await setup();
    const el = fixture.nativeElement as HTMLElement;

    el.querySelector<HTMLButtonElement>('.delete-btn')?.click();
    fixture.detectChanges();
    el.querySelector<HTMLButtonElement>('.confirm-delete-btn')?.click();
    fixture.detectChanges();

    expect(del).toHaveBeenCalledWith(101);
    expect(el.textContent).toContain('Aucune recherche récente');
  });

  it('confirms and clears all entries', async () => {
    const { fixture, clearAll } = await setup();
    const el = fixture.nativeElement as HTMLElement;

    el.querySelector<HTMLButtonElement>('.clear-all-btn')?.click();
    fixture.detectChanges();
    el.querySelector<HTMLButtonElement>('.confirm-clear-btn')?.click();
    fixture.detectChanges();

    expect(clearAll).toHaveBeenCalledTimes(1);
    expect(el.textContent).toContain('Aucune recherche récente');
  });
});
