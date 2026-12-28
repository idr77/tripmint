import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { AlertItem, AlertListResponse } from '../../models/alert.model';
import { AlertService } from '../../services/alert.service';
import { AuthService } from '../../services/auth.service';
import { AlertsPageComponent } from './alerts-page.component';

const STORED_USER = {
  id: 1,
  email: 'alice@tripmint.dev',
  displayName: 'Alice',
  role: 'USER',
  createdAt: '2026-12-10T10:00:00Z',
};

const UNREAD_ALERT: AlertItem = {
  id: 42,
  savedSearchId: 7,
  savedSearchLabel: 'Lisbonne printemps',
  origin: 'PAR',
  destination: 'LIS',
  departureDate: '2027-03-12',
  returnDate: '2027-03-17',
  targetPrice: 160,
  observedPrice: 148.5,
  currency: 'EUR',
  airlineName: 'TAP Air Portugal',
  read: false,
  triggeredAt: '2026-12-10T06:00:12Z',
};

const READ_ALERT: AlertItem = {
  ...UNREAD_ALERT,
  id: 43,
  observedPrice: 155,
  read: true,
};

describe('AlertsPageComponent', () => {
  let httpMock: HttpTestingController;
  let router: Router;
  let alertService: AlertService;

  beforeEach(async () => {
    localStorage.clear();
    localStorage.setItem('tripmint.accessToken', 'header.payload.signature');
    localStorage.setItem('tripmint.currentUser', JSON.stringify(STORED_USER));
    await TestBed.configureTestingModule({
      imports: [AlertsPageComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
    alertService = TestBed.inject(AlertService);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  function createLoaded(response: AlertListResponse): ComponentFixture<AlertsPageComponent> {
    const fixture = TestBed.createComponent(AlertsPageComponent);
    fixture.detectChanges();
    const req = httpMock.expectOne(
      (r) => r.url === '/api/v1/alerts' && r.params.get('unreadOnly') === 'false',
    );
    req.flush(response);
    fixture.detectChanges();
    return fixture;
  }

  it('loads and renders alerts with prices, airline, status and unread counter', () => {
    const fixture = createLoaded({ unreadCount: 1, alerts: [UNREAD_ALERT, READ_ALERT] });
    const host = fixture.nativeElement as HTMLElement;
    const text = host.textContent ?? '';

    expect(host.querySelectorAll('.alert-card').length).toBe(2);
    expect(text).toContain('Lisbonne printemps');
    expect(text).toContain('Paris (PAR) → Lisbonne (LIS)');
    expect(text).toContain('148,50');
    expect(text).toContain('155,00');
    expect(text).toContain('160,00');
    expect(text).toContain('TAP Air Portugal');
    expect(host.querySelector('.unread-pill')?.textContent).toContain('1 non lue');
    expect(host.querySelectorAll('.read-badge.unread').length).toBe(1);
    expect(host.querySelectorAll('.read-badge.read').length).toBe(1);
  });

  it('marks a single alert as read and updates the shared unread counter', () => {
    const fixture = createLoaded({ unreadCount: 1, alerts: [UNREAD_ALERT] });
    const host = fixture.nativeElement as HTMLElement;
    expect(alertService.unreadCount()).toBe(1);

    (host.querySelector('.mark-read-btn') as HTMLButtonElement).click();
    fixture.detectChanges();

    const req = httpMock.expectOne('/api/v1/alerts/42/read');
    expect(req.request.method).toBe('PATCH');
    req.flush({ ...UNREAD_ALERT, read: true });
    httpMock
      .expectOne((r) => r.url === '/api/v1/alerts' && r.params.get('unreadOnly') === 'true')
      .flush({ unreadCount: 0, alerts: [] });
    fixture.detectChanges();

    expect(alertService.unreadCount()).toBe(0);
    expect(host.querySelector('.read-badge')?.textContent?.trim()).toBe('Lue');
    expect(host.querySelector('.mark-read-btn')).toBeNull();
    expect(host.querySelector('.unread-pill')?.textContent).toContain('0 non lue');
  });

  it('clears displayed alerts when the session is lost', () => {
    const fixture = createLoaded({ unreadCount: 1, alerts: [UNREAD_ALERT] });
    const host = fixture.nativeElement as HTMLElement;
    expect(host.querySelectorAll('.alert-card').length).toBe(1);

    TestBed.inject(AuthService).logout();
    fixture.detectChanges();

    const component = fixture.componentInstance as unknown as {
      alerts: () => readonly AlertItem[];
    };
    expect(component.alerts()).toEqual([]);
    expect(host.textContent).not.toContain('Lisbonne printemps');
  });

  it('marks all alerts as read via PATCH /read-all and resets the counter', () => {
    const fixture = createLoaded({ unreadCount: 1, alerts: [UNREAD_ALERT, READ_ALERT] });
    const host = fixture.nativeElement as HTMLElement;

    (host.querySelector('.mark-all-btn') as HTMLButtonElement).click();
    fixture.detectChanges();

    const req = httpMock.expectOne('/api/v1/alerts/read-all');
    expect(req.request.method).toBe('PATCH');
    req.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(alertService.unreadCount()).toBe(0);
    expect(host.querySelectorAll('.mark-read-btn').length).toBe(0);
    expect((host.querySelector('.mark-all-btn') as HTMLButtonElement).disabled).toBe(true);
  });

  it('shows an empty state when no alerts exist', () => {
    const fixture = createLoaded({ unreadCount: 0, alerts: [] });
    const host = fixture.nativeElement as HTMLElement;

    expect(host.textContent).toContain('Aucune alerte pour le moment');
  });

  it('reloads with unreadOnly=true when toggling the unread-only filter', () => {
    const fixture = createLoaded({ unreadCount: 1, alerts: [UNREAD_ALERT] });
    const host = fixture.nativeElement as HTMLElement;

    (host.querySelector('.filter-toggle input') as HTMLInputElement).click();
    fixture.detectChanges();

    const req = httpMock.expectOne(
      (r) => r.url === '/api/v1/alerts' && r.params.get('unreadOnly') === 'true',
    );
    req.flush({ unreadCount: 1, alerts: [UNREAD_ALERT] });
    fixture.detectChanges();

    expect(host.querySelectorAll('.alert-card').length).toBe(1);
  });

  it('relaunches the alert search with prefilled query params', () => {
    const fixture = createLoaded({ unreadCount: 1, alerts: [UNREAD_ALERT] });
    const host = fixture.nativeElement as HTMLElement;
    const navigateSpy = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    (host.querySelector('.relaunch-btn') as HTMLButtonElement).click();

    expect(navigateSpy).toHaveBeenCalledWith(['/'], {
      queryParams: {
        mode: 'fixed',
        origin: 'PAR',
        destination: 'LIS',
        departureDate: '2027-03-12',
        returnDate: '2027-03-17',
      },
    });
  });

  it('shows a load error state with ApiError message and retries', () => {
    const fixture = TestBed.createComponent(AlertsPageComponent);
    fixture.detectChanges();
    httpMock.expectOne((r) => r.url === '/api/v1/alerts').flush(
      {
        timestamp: '2026-12-17T10:00:00Z',
        status: 500,
        error: 'Internal Server Error',
        message: 'Database unavailable',
        path: '/api/v1/alerts',
        fieldErrors: {},
      },
      { status: 500, statusText: 'Server Error' },
    );
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    expect(host.textContent).toContain('Impossible de charger vos alertes');
    expect(host.textContent).toContain('Database unavailable');

    (host.querySelector('.state-error button') as HTMLButtonElement).click();
    fixture.detectChanges();
    httpMock
      .expectOne((r) => r.url === '/api/v1/alerts')
      .flush({ unreadCount: 0, alerts: [] });
    fixture.detectChanges();

    expect(host.textContent).toContain('Aucune alerte pour le moment');
  });
});
