import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { AuthService } from '../../services/auth.service';

const STORED_USER = {
  id: 1,
  email: 'alice@tripmint.dev',
  displayName: 'Alice',
  role: 'USER',
  createdAt: '2026-12-10T10:00:00Z',
};

function storeAuthenticatedSession(): void {
  localStorage.setItem('tripmint.accessToken', 'header.payload.signature');
  localStorage.setItem('tripmint.currentUser', JSON.stringify(STORED_USER));
}

describe('HomePageComponent (route racine /)', () => {
  let harness: RouterTestingHarness;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('shows the public landing page on / for anonymous visitors', async () => {
    await harness.navigateByUrl('/');

    const root = harness.routeNativeElement as HTMLElement;
    expect(root.querySelector('#lp-hero-title')?.textContent).toContain('sous votre budget');
    expect(root.querySelector('app-flight-search-page')).toBeNull();
  });

  it('shows the normal flight search application on / for authenticated users', async () => {
    storeAuthenticatedSession();
    const router = TestBed.inject(Router);
    await harness.navigateByUrl('/');

    const root = harness.routeNativeElement as HTMLElement;
    expect(router.url).toBe('/');
    expect(root.querySelector('app-flight-search-page')).toBeTruthy();
    expect(root.querySelector('#lp-hero-title')).toBeNull();
  });

  it('keeps the anonymous flight search available on /search', async () => {
    const router = TestBed.inject(Router);
    await harness.navigateByUrl('/search');

    const root = harness.routeNativeElement as HTMLElement;
    expect(router.url).toBe('/search');
    expect(root.textContent).toContain('Comparez vos vols en un clic');
  });

  it('keeps the public landing page reachable on /landing', async () => {
    const router = TestBed.inject(Router);
    await harness.navigateByUrl('/landing');

    const root = harness.routeNativeElement as HTMLElement;
    expect(router.url).toBe('/landing');
    expect(root.querySelector('#lp-hero-title')).toBeTruthy();
  });

  it('switches from the application to the landing page when logging out on /', async () => {
    storeAuthenticatedSession();
    await harness.navigateByUrl('/');
    const authService = TestBed.inject(AuthService);
    expect(authService.isAuthenticated()).toBe(true);

    authService.logout();
    harness.fixture.detectChanges();
    await harness.fixture.whenStable();

    const root = harness.routeNativeElement as HTMLElement;
    expect(root.querySelector('#lp-hero-title')).toBeTruthy();
    expect(root.querySelector('app-flight-search-page')).toBeNull();
  });
});
