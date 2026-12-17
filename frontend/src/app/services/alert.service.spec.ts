import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AlertItem, AlertListResponse } from '../models/alert.model';
import { AuthResponse } from '../models/auth.model';
import { AlertService } from './alert.service';
import { AuthService } from './auth.service';

const AUTH_RESPONSE: AuthResponse = {
  accessToken: 'header.payload.signature',
  tokenType: 'Bearer',
  expiresAt: '2026-12-11T10:00:00Z',
  user: {
    id: 1,
    email: 'alice@tripmint.dev',
    displayName: 'Alice',
    role: 'USER',
    createdAt: '2026-12-10T10:00:00Z',
  },
};

const ALERT: AlertItem = {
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

const ALERT_LIST: AlertListResponse = {
  unreadCount: 2,
  alerts: [ALERT],
};

describe('AlertService', () => {
  let service: AlertService;
  let authService: AuthService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AlertService);
    authService = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  function authenticate(): void {
    authService.login({ email: 'alice@tripmint.dev', password: 'StrongPassword123' }).subscribe();
    httpMock.expectOne('/api/v1/auth/login').flush(AUTH_RESPONSE);
  }

  it('lists all alerts and updates the shared unread count', () => {
    let result: AlertListResponse | undefined;
    service.list(false).subscribe((res) => (result = res));

    const req = httpMock.expectOne(
      (r) => r.url === '/api/v1/alerts' && r.params.get('unreadOnly') === 'false',
    );
    expect(req.request.method).toBe('GET');
    req.flush(ALERT_LIST);

    expect(result).toEqual(ALERT_LIST);
    expect(service.unreadCount()).toBe(2);
  });

  it('requests unread-only alerts when unreadOnly is true', () => {
    service.list(true).subscribe();

    const req = httpMock.expectOne(
      (r) => r.url === '/api/v1/alerts' && r.params.get('unreadOnly') === 'true',
    );
    req.flush({ unreadCount: 1, alerts: [ALERT] });

    expect(service.unreadCount()).toBe(1);
  });

  it('marks one alert as read and resyncs the unread count from the API', () => {
    authenticate();
    service.unreadCount.set(2);
    let updated: AlertItem | undefined;
    service.markRead(42).subscribe((alert) => (updated = alert));

    const req = httpMock.expectOne('/api/v1/alerts/42/read');
    expect(req.request.method).toBe('PATCH');
    req.flush({ ...ALERT, read: true });
    httpMock
      .expectOne((r) => r.url === '/api/v1/alerts' && r.params.get('unreadOnly') === 'true')
      .flush({ unreadCount: 1, alerts: [] });

    expect(updated?.read).toBe(true);
    expect(service.unreadCount()).toBe(1);
  });

  it('keeps the unread count unchanged when marking an already-read alert', () => {
    authenticate();
    service.unreadCount.set(2);
    service.markRead(42).subscribe();

    const req = httpMock.expectOne('/api/v1/alerts/42/read');
    expect(req.request.method).toBe('PATCH');
    req.flush({ ...ALERT, read: true });
    httpMock
      .expectOne((r) => r.url === '/api/v1/alerts' && r.params.get('unreadOnly') === 'true')
      .flush({ unreadCount: 2, alerts: [ALERT] });

    expect(service.unreadCount()).toBe(2);
  });

  it('marks all alerts as read and resets the unread count to zero', () => {
    service.unreadCount.set(3);
    let completed = false;
    service.markAllRead().subscribe({ next: () => (completed = true) });

    const req = httpMock.expectOne('/api/v1/alerts/read-all');
    expect(req.request.method).toBe('PATCH');
    req.flush(null, { status: 204, statusText: 'No Content' });

    expect(completed).toBe(true);
    expect(service.unreadCount()).toBe(0);
  });

  it('skips the HTTP call when refreshing the count for anonymous visitors', () => {
    service.refreshUnreadCount();

    httpMock.expectNone('/api/v1/alerts');
    expect(service.unreadCount()).toBe(0);
  });

  it('refreshes the count for authenticated users and swallows server errors', () => {
    authenticate();
    service.refreshUnreadCount();

    const okReq = httpMock.expectOne(
      (r) => r.url === '/api/v1/alerts' && r.params.get('unreadOnly') === 'true',
    );
    okReq.flush({ unreadCount: 4, alerts: [] });
    expect(service.unreadCount()).toBe(4);

    service.refreshUnreadCount();
    const failing = httpMock.expectOne((r) => r.url === '/api/v1/alerts');
    failing.flush(
      { status: 500, message: 'boom' },
      { status: 500, statusText: 'Server Error' },
    );

    expect(service.unreadCount()).toBe(4);
  });

  it('resets the unread count', () => {
    service.unreadCount.set(5);

    service.reset();

    expect(service.unreadCount()).toBe(0);
  });
});
