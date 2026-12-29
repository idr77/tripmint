import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';
import { AlertItem } from './models/alert.model';
import { AlertService } from './services/alert.service';
import { AuthService } from './services/auth.service';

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

describe('App', () => {
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  function storeSession(): void {
    localStorage.setItem('tripmint.accessToken', 'header.payload.signature');
    localStorage.setItem('tripmint.currentUser', JSON.stringify(STORED_USER));
  }

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    expect(fixture.componentInstance).toBeTruthy();
  });

  it('should render the TripMint heading', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('h1')?.textContent).toContain('TripMint');
  });

  it('shows login and register links for anonymous visitors', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('nav')?.textContent).toContain('Connexion');
    expect(compiled.querySelector('nav')?.textContent).toContain('Inscription');
  });

  it('exposes clean navigation links for anonymous visitors', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;
    const navText = compiled.querySelector('nav')?.textContent ?? '';
    expect(navText).toContain('Vols');
    expect(navText).toContain('Avion + Train');
    expect(navText).toContain('Découvrir');
    expect(navText).toContain('Connexion');
    expect(navText).toContain('Inscription');
    expect(compiled.querySelector('nav a')?.getAttribute('href')).toBe('/search');
  });

  it('does not call the alerts API for anonymous visitors', async () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    await fixture.whenStable();

    httpMock.expectNone((r) => r.url === '/api/v1/alerts');
  });

  it('refreshes the unread count on session restore and shows the badge', async () => {
    storeSession();
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    await fixture.whenStable();

    const req = httpMock.expectOne(
      (r) => r.url === '/api/v1/alerts' && r.params.get('unreadOnly') === 'true',
    );
    req.flush({ unreadCount: 3, alerts: [] });
    fixture.detectChanges();
    await fixture.whenStable();

    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.nav-badge')?.textContent).toContain('3');
    expect(compiled.querySelector('nav')?.textContent).toContain('Alice');
  });

  it('logs out and redirects to / when clicking Déconnexion inside account menu', async () => {
    storeSession();
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    await fixture.whenStable();
    httpMock.expectOne((r) => r.url === '/api/v1/alerts').flush({ unreadCount: 1, alerts: [] });
    fixture.detectChanges();

    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    const authService = TestBed.inject(AuthService);
    const alertService = TestBed.inject(AlertService);

    (fixture.nativeElement.querySelector('.account-trigger') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Mes favoris');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Historique');
    (fixture.nativeElement.querySelector('.nav-logout') as HTMLButtonElement).click();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(navigateSpy).toHaveBeenCalledWith('/');
    expect(authService.isAuthenticated()).toBe(false);
    expect(alertService.unreadCount()).toBe(0);
    expect((fixture.nativeElement as HTMLElement).querySelector('nav')?.textContent).toContain(
      'Connexion',
    );
  });

  it('resets the unread count on logout and stops showing the badge', async () => {
    storeSession();
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    await fixture.whenStable();
    httpMock.expectOne((r) => r.url === '/api/v1/alerts').flush({ unreadCount: 2, alerts: [] });
    fixture.detectChanges();

    const authService = TestBed.inject(AuthService);
    const alertService = TestBed.inject(AlertService);
    expect(alertService.unreadCount()).toBe(2);

    authService.logout();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(alertService.unreadCount()).toBe(0);
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.nav-badge')).toBeNull();
    expect(compiled.querySelector('nav')?.textContent).toContain('Connexion');
  });
});

describe('App logout from a protected page', () => {
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    localStorage.clear();
    localStorage.setItem('tripmint.accessToken', 'header.payload.signature');
    localStorage.setItem('tripmint.currentUser', JSON.stringify(STORED_USER));
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter(routes)],
    }).compileComponents();
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('logs out from /alerts, redirects to / and clears displayed alerts', async () => {
    const fixture = TestBed.createComponent(App);
    const router = TestBed.inject(Router);
    fixture.detectChanges();
    await fixture.whenStable();
    httpMock
      .expectOne((r) => r.url === '/api/v1/alerts' && r.params.get('unreadOnly') === 'true')
      .flush({ unreadCount: 1, alerts: [] });

    await router.navigateByUrl('/alerts');
    fixture.detectChanges();
    httpMock
      .expectOne((r) => r.url === '/api/v1/alerts' && r.params.get('unreadOnly') === 'false')
      .flush({ unreadCount: 1, alerts: [UNREAD_ALERT] });
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    expect(host.querySelector('.alert-card')).toBeTruthy();
    expect(host.textContent).toContain('Lisbonne printemps');

    (host.querySelector('.account-trigger') as HTMLButtonElement).click();
    fixture.detectChanges();
    (host.querySelector('.nav-logout') as HTMLButtonElement).click();
    fixture.detectChanges();
    await fixture.whenStable();

    expect(router.url).toBe('/');
    expect(host.querySelector('.alert-card')).toBeNull();
    expect(TestBed.inject(AlertService).unreadCount()).toBe(0);
    expect(host.querySelector('nav')?.textContent).toContain('Connexion');
    expect(host.querySelector('nav a')?.getAttribute('href')).toBe('/search');
  });
});
