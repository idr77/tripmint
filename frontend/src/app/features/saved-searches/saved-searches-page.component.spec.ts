import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { SavedSearch } from '../../models/saved-search.model';
import { AlertService } from '../../services/alert.service';
import { AuthService } from '../../services/auth.service';
import { SavedSearchesPageComponent } from './saved-searches-page.component';

const STORED_USER = {
  id: 1,
  email: 'alice@tripmint.dev',
  displayName: 'Alice',
  role: 'USER',
  createdAt: '2026-12-10T10:00:00Z',
};

const FIXED_SEARCH: SavedSearch = {
  id: 1,
  label: 'Paris-Lisbonne mars',
  searchMode: 'FIXED',
  origin: 'CDG',
  destination: 'LIS',
  departureDate: '2027-03-12',
  returnDate: '2027-03-17',
  windowStartDate: null,
  windowEndDate: null,
  stayDurationDays: null,
  passengers: 2,
  cabinClass: 'ECONOMY',
  maxStops: 1,
  targetPrice: 160,
  active: true,
  lastCheckedPrice: 148.5,
  lastCheckedAt: '2026-12-10T06:00:12Z',
  unreadAlertsCount: 2,
  createdAt: '2026-12-09T10:00:00Z',
};

const FLEXIBLE_SEARCH: SavedSearch = {
  id: 2,
  label: 'Lisbonne printemps',
  searchMode: 'FLEXIBLE',
  origin: 'PAR',
  destination: 'LIS',
  departureDate: null,
  returnDate: null,
  windowStartDate: '2027-03-10',
  windowEndDate: '2027-03-20',
  stayDurationDays: 5,
  passengers: 1,
  cabinClass: 'ECONOMY',
  maxStops: 1,
  targetPrice: null,
  active: false,
  lastCheckedPrice: null,
  lastCheckedAt: null,
  unreadAlertsCount: 0,
  createdAt: '2026-12-08T10:00:00Z',
};

describe('SavedSearchesPageComponent', () => {
  let httpMock: HttpTestingController;
  let router: Router;

  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [SavedSearchesPageComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  function createLoaded(items: SavedSearch[]): ComponentFixture<SavedSearchesPageComponent> {
    const fixture = TestBed.createComponent(SavedSearchesPageComponent);
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/saved-searches').flush(items);
    fixture.detectChanges();
    return fixture;
  }

  it('loads and renders saved searches with mode, prices and status badges', () => {
    const fixture = createLoaded([FIXED_SEARCH, FLEXIBLE_SEARCH]);
    const host = fixture.nativeElement as HTMLElement;
    const text = host.textContent ?? '';

    expect(host.querySelectorAll('.saved-card').length).toBe(2);
    expect(text).toContain('Paris-Lisbonne mars');
    expect(text).toContain('Lisbonne printemps');
    expect(text).toContain('Paris-CDG (CDG) → Lisbonne (LIS)');
    expect(text).toContain('Dates fixes');
    expect(text).toContain('Dates flexibles');
    expect(text).toContain('Actif');
    expect(text).toContain('En pause');
    expect(text).toContain('2 alertes');
    expect(text).toContain('160,00');
    expect(text).toContain('148,50');
    expect(text).toContain('Non défini');
  });

  it('shows an empty state when there are no saved searches', () => {
    const fixture = createLoaded([]);
    const host = fixture.nativeElement as HTMLElement;

    expect(host.textContent).toContain('Aucune recherche favorite');
  });

  it('edits the target price inline via PATCH and updates the list', () => {
    const fixture = createLoaded([FIXED_SEARCH]);
    const host = fixture.nativeElement as HTMLElement;

    (host.querySelector('.edit-btn') as HTMLButtonElement).click();
    fixture.detectChanges();

    const input = host.querySelector('.edit-form input') as HTMLInputElement;
    expect(input.value).toBe('160');

    input.value = '140';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    (host.querySelector('.edit-form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    const req = httpMock.expectOne('/api/v1/saved-searches/1');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ targetPrice: 140 });
    req.flush({ ...FIXED_SEARCH, targetPrice: 140 });
    fixture.detectChanges();

    expect(host.querySelector('.edit-form')).toBeNull();
    expect(host.textContent).toContain('140,00');
  });

  it('pauses and resumes a saved search via PATCH { active }', () => {
    const fixture = createLoaded([FIXED_SEARCH]);
    const host = fixture.nativeElement as HTMLElement;

    (host.querySelector('.toggle-btn') as HTMLButtonElement).click();
    fixture.detectChanges();

    const req = httpMock.expectOne('/api/v1/saved-searches/1');
    expect(req.request.method).toBe('PATCH');
    expect(req.request.body).toEqual({ active: false });
    req.flush({ ...FIXED_SEARCH, active: false });
    fixture.detectChanges();

    expect(host.textContent).toContain('En pause');
    expect(host.querySelector('.toggle-btn')?.textContent).toContain('Reprendre');
  });

  it('deletes a saved search after inline confirmation', () => {
    const fixture = createLoaded([FIXED_SEARCH, FLEXIBLE_SEARCH]);
    const host = fixture.nativeElement as HTMLElement;

    (host.querySelector('.delete-btn') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(host.querySelector('.confirm-delete-btn')).toBeTruthy();

    (host.querySelector('.confirm-delete-btn') as HTMLButtonElement).click();
    fixture.detectChanges();

    const req = httpMock.expectOne('/api/v1/saved-searches/1');
    expect(req.request.method).toBe('DELETE');
    req.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(host.querySelectorAll('.saved-card').length).toBe(1);
    expect(host.textContent).not.toContain('Paris-Lisbonne mars');
  });

  it('refreshes the unread alert count after deleting a saved search (cascade)', () => {
    localStorage.setItem('tripmint.accessToken', 'header.payload.signature');
    localStorage.setItem('tripmint.currentUser', JSON.stringify(STORED_USER));
    const alertService = TestBed.inject(AlertService);
    alertService.unreadCount.set(2);
    const fixture = createLoaded([FIXED_SEARCH]);
    const host = fixture.nativeElement as HTMLElement;

    (host.querySelector('.delete-btn') as HTMLButtonElement).click();
    fixture.detectChanges();
    (host.querySelector('.confirm-delete-btn') as HTMLButtonElement).click();
    fixture.detectChanges();

    httpMock
      .expectOne('/api/v1/saved-searches/1')
      .flush(null, { status: 204, statusText: 'No Content' });
    httpMock
      .expectOne((r) => r.url === '/api/v1/alerts' && r.params.get('unreadOnly') === 'true')
      .flush({ unreadCount: 0, alerts: [] });
    fixture.detectChanges();

    expect(alertService.unreadCount()).toBe(0);
  });

  it('clears displayed saved searches when the session is lost', () => {
    localStorage.setItem('tripmint.accessToken', 'header.payload.signature');
    localStorage.setItem('tripmint.currentUser', JSON.stringify(STORED_USER));
    const fixture = createLoaded([FIXED_SEARCH]);
    const host = fixture.nativeElement as HTMLElement;
    expect(host.querySelectorAll('.saved-card').length).toBe(1);

    TestBed.inject(AuthService).logout();
    fixture.detectChanges();

    const component = fixture.componentInstance as unknown as {
      items: () => readonly SavedSearch[];
    };
    expect(component.items()).toEqual([]);
    expect(host.textContent).not.toContain('Paris-Lisbonne mars');
  });

  it('shows a load error state with ApiError message and retries', () => {
    const fixture = TestBed.createComponent(SavedSearchesPageComponent);
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/saved-searches').flush(
      {
        timestamp: '2026-12-17T10:00:00Z',
        status: 401,
        error: 'Unauthorized',
        message: 'Authentication required',
        path: '/api/v1/saved-searches',
        fieldErrors: {},
      },
      { status: 401, statusText: 'Unauthorized' },
    );
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    expect(host.textContent).toContain('Impossible de charger vos favoris');
    expect(host.textContent).toContain('Authentication required');

    (host.querySelector('.state-error button') as HTMLButtonElement).click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/saved-searches').flush([FIXED_SEARCH]);
    fixture.detectChanges();

    expect(host.textContent).toContain('Paris-Lisbonne mars');
  });

  it('displays the server ApiError message (e.g. quota 20) when an action fails', () => {
    const fixture = createLoaded([FIXED_SEARCH]);
    const host = fixture.nativeElement as HTMLElement;

    (host.querySelector('.toggle-btn') as HTMLButtonElement).click();
    fixture.detectChanges();
    httpMock.expectOne('/api/v1/saved-searches/1').flush(
      {
        timestamp: '2026-12-17T10:00:00Z',
        status: 400,
        error: 'Bad Request',
        message: 'Maximum number of saved searches (20) reached',
        path: '/api/v1/saved-searches/1',
        fieldErrors: {},
      },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(host.querySelector('.action-error')?.textContent).toContain(
      'Maximum number of saved searches (20) reached',
    );
  });

  it('relaunches a flexible search with query params for the flight search page', () => {
    const fixture = createLoaded([FLEXIBLE_SEARCH]);
    const host = fixture.nativeElement as HTMLElement;
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    (host.querySelector('.relaunch-btn') as HTMLButtonElement).click();

    expect(navigateSpy).toHaveBeenCalledWith(['/'], {
      queryParams: {
        mode: 'flexible',
        origin: 'PAR',
        destination: 'LIS',
        windowStartDate: '2027-03-10',
        windowEndDate: '2027-03-20',
        stayDurationDays: '5',
        passengers: '1',
        cabinClass: 'ECONOMY',
        maxStops: '1',
      },
    });
  });
});
