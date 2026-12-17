import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AlertService } from './services/alert.service';
import { AuthService } from './services/auth.service';

const STORED_USER = {
  id: 1,
  email: 'alice@tripmint.dev',
  displayName: 'Alice',
  role: 'USER',
  createdAt: '2026-12-10T10:00:00Z',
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

  it('exposes navigation links to search, saved searches and alerts', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;
    const navText = compiled.querySelector('nav')?.textContent ?? '';
    expect(navText).toContain('Recherche');
    expect(navText).toContain('Mes favoris');
    expect(navText).toContain('Alertes');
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
