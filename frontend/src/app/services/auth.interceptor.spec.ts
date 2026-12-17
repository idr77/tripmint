import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { AuthResponse } from '../models/auth.model';
import { authInterceptor } from './auth.interceptor';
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

describe('authInterceptor', () => {
  let authService: AuthService;
  let http: HttpClient;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    authService = TestBed.inject(AuthService);
    http = TestBed.inject(HttpClient);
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

  it('adds Authorization Bearer header to /api/v1 requests when authenticated', () => {
    authenticate();

    http.get('/api/v1/auth/me').subscribe();

    const req = httpMock.expectOne('/api/v1/auth/me');
    expect(req.request.headers.get('Authorization')).toBe('Bearer header.payload.signature');
    req.flush(AUTH_RESPONSE.user);
  });

  it('does not add Authorization header for anonymous requests', () => {
    http.get('/api/v1/pricing/trends').subscribe();

    const req = httpMock.expectOne('/api/v1/pricing/trends');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
  });

  it('logs out and redirects to /login when a protected request returns 401', () => {
    authenticate();
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);

    http.get('/api/v1/auth/me').subscribe({ error: () => undefined });
    httpMock.expectOne('/api/v1/auth/me').flush(
      { status: 401, message: 'Authentication required' },
      { status: 401, statusText: 'Unauthorized' },
    );

    expect(authService.isAuthenticated()).toBe(false);
    expect(localStorage.getItem('tripmint.accessToken')).toBeNull();
    expect(navigateSpy).toHaveBeenCalledWith('/login');
  });

  it('does not log out on 401 from /auth/login', () => {
    authenticate();
    const router = TestBed.inject(Router);
    const navigateSpy = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);

    http.post('/api/v1/auth/login', { email: 'alice@tripmint.dev', password: 'bad' }).subscribe({
      error: () => undefined,
    });
    httpMock.expectOne('/api/v1/auth/login').flush(
      { status: 401, message: 'Invalid email or password' },
      { status: 401, statusText: 'Unauthorized' },
    );

    expect(authService.isAuthenticated()).toBe(true);
    expect(navigateSpy).not.toHaveBeenCalled();
  });
});
