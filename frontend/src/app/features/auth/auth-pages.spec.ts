import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { AuthResponse } from '../../models/auth.model';
import { LoginPageComponent } from './login-page.component';
import { RegisterPageComponent } from './register-page.component';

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

describe('Auth pages', () => {
  let harness: RouterTestingHarness;
  let httpMock: HttpTestingController;

  beforeEach(async () => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'login', component: LoginPageComponent },
          { path: 'register', component: RegisterPageComponent },
        ]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    httpMock = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create();
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  function setInput(root: HTMLElement, selector: string, value: string): void {
    const input = root.querySelector(selector) as HTMLInputElement;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  it('preserves returnUrl between login and register links', async () => {
    await harness.navigateByUrl('/login?returnUrl=%2Falerts');
    let root = harness.routeNativeElement as HTMLElement;
    expect(root.querySelector('.auth-switch a')?.getAttribute('href')).toBe(
      '/register?returnUrl=%2Falerts',
    );

    await harness.navigateByUrl('/register?returnUrl=%2Falerts');
    root = harness.routeNativeElement as HTMLElement;
    expect(root.querySelector('.auth-switch a')?.getAttribute('href')).toBe(
      '/login?returnUrl=%2Falerts',
    );
  });

  it('omits returnUrl on login/register links when none is provided', async () => {
    await harness.navigateByUrl('/login');
    const root = harness.routeNativeElement as HTMLElement;
    expect(root.querySelector('.auth-switch a')?.getAttribute('href')).toBe('/register');
  });

  it('redirects to the normalized returnUrl after successful login', async () => {
    await harness.navigateByUrl('/login?returnUrl=%2Falerts');
    const root = harness.routeNativeElement as HTMLElement;
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);

    setInput(root, '#login-email', 'alice@tripmint.dev');
    setInput(root, '#login-password', 'StrongPassword123');
    (root.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));

    httpMock.expectOne('/api/v1/auth/login').flush(AUTH_RESPONSE);
    await harness.fixture.whenStable();

    expect(navigateSpy).toHaveBeenCalledWith('/alerts');
  });

  it('redirects to the prefilled search returnUrl after successful register', async () => {
    const returnUrl = '/?mode=fixed&origin=CDG&destination=LIS&maxBudget=260';
    await harness.navigateByUrl(`/register?returnUrl=${encodeURIComponent(returnUrl)}`);
    const root = harness.routeNativeElement as HTMLElement;
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);

    setInput(root, '#register-display-name', 'Alice');
    setInput(root, '#register-email', 'alice@tripmint.dev');
    setInput(root, '#register-password', 'StrongPassword123');
    (root.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));

    httpMock.expectOne('/api/v1/auth/register').flush(AUTH_RESPONSE);
    await harness.fixture.whenStable();

    expect(navigateSpy).toHaveBeenCalledWith(returnUrl);
  });

  it('falls back to / when returnUrl is an external URL', async () => {
    await harness.navigateByUrl(`/login?returnUrl=${encodeURIComponent('//evil.example/phish')}`);
    const root = harness.routeNativeElement as HTMLElement;
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);

    setInput(root, '#login-email', 'alice@tripmint.dev');
    setInput(root, '#login-password', 'StrongPassword123');
    (root.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));

    httpMock.expectOne('/api/v1/auth/login').flush(AUTH_RESPONSE);
    await harness.fixture.whenStable();

    expect(navigateSpy).toHaveBeenCalledWith('/');
  });

  it('submits login credentials and displays a 401 error message', async () => {
    await harness.navigateByUrl('/login');
    const root = harness.routeNativeElement as HTMLElement;

    setInput(root, '#login-email', 'alice@tripmint.dev');
    setInput(root, '#login-password', 'WrongPassword');
    (root.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));

    const req = httpMock.expectOne('/api/v1/auth/login');
    expect(req.request.body).toEqual({
      email: 'alice@tripmint.dev',
      password: 'WrongPassword',
    });
    req.flush(
      {
        timestamp: '2026-12-10T10:00:00Z',
        status: 401,
        error: 'Unauthorized',
        message: 'Invalid email or password',
        path: '/api/v1/auth/login',
        fieldErrors: {},
      },
      { status: 401, statusText: 'Unauthorized' },
    );
    await harness.fixture.whenStable();

    expect(root.querySelector('[role="alert"]')?.textContent).toContain(
      'Invalid email or password',
    );
  });

  it('validates register password length client-side before calling the API', async () => {
    await harness.navigateByUrl('/register');
    const root = harness.routeNativeElement as HTMLElement;

    setInput(root, '#register-display-name', 'Alice');
    setInput(root, '#register-email', 'alice@tripmint.dev');
    setInput(root, '#register-password', 'short');
    (root.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    await harness.fixture.whenStable();

    expect(root.textContent).toContain('Must be at least 8 characters');
    httpMock.expectNone('/api/v1/auth/register');
  });

  it('displays a 409 conflict message returned by register API', async () => {
    await harness.navigateByUrl('/register');
    const root = harness.routeNativeElement as HTMLElement;

    setInput(root, '#register-display-name', 'Alice');
    setInput(root, '#register-email', 'alice@tripmint.dev');
    setInput(root, '#register-password', 'StrongPassword123');
    (root.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));

    const req = httpMock.expectOne('/api/v1/auth/register');
    req.flush(
      {
        timestamp: '2026-12-10T10:00:00Z',
        status: 409,
        error: 'Conflict',
        message: 'An account with this email already exists',
        path: '/api/v1/auth/register',
        fieldErrors: {},
      },
      { status: 409, statusText: 'Conflict' },
    );
    await harness.fixture.whenStable();

    expect(root.querySelector('[role="alert"]')?.textContent).toContain(
      'An account with this email already exists',
    );
  });
});
