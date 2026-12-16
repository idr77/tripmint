import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthResponse } from '../models/auth.model';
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

describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    localStorage.clear();
  });

  it('registers a user, stores the JWT and updates signals', () => {
    let responseToken: string | undefined;
    service
      .register({
        email: 'alice@tripmint.dev',
        password: 'StrongPassword123',
        displayName: 'Alice',
      })
      .subscribe((response) => {
        responseToken = response.accessToken;
      });

    const req = httpMock.expectOne('/api/v1/auth/register');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      email: 'alice@tripmint.dev',
      password: 'StrongPassword123',
      displayName: 'Alice',
    });
    req.flush(AUTH_RESPONSE);

    expect(responseToken).toBe(AUTH_RESPONSE.accessToken);
    expect(service.token()).toBe(AUTH_RESPONSE.accessToken);
    expect(service.currentUser()).toEqual(AUTH_RESPONSE.user);
    expect(service.isAuthenticated()).toBe(true);
    expect(localStorage.getItem('tripmint.accessToken')).toBe(AUTH_RESPONSE.accessToken);
    expect(localStorage.getItem('tripmint.currentUser')).toContain('alice@tripmint.dev');
  });

  it('logs in a user and can restore the session from storage', () => {
    service.login({ email: 'alice@tripmint.dev', password: 'StrongPassword123' }).subscribe();

    const req = httpMock.expectOne('/api/v1/auth/login');
    expect(req.request.method).toBe('POST');
    req.flush(AUTH_RESPONSE);
    expect(service.isAuthenticated()).toBe(true);

    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const restored = TestBed.inject(AuthService);

    expect(restored.isAuthenticated()).toBe(true);
    expect(restored.token()).toBe(AUTH_RESPONSE.accessToken);
    expect(restored.currentUser()?.email).toBe('alice@tripmint.dev');
    httpMock = TestBed.inject(HttpTestingController);
  });

  it('clears signals and storage on logout', () => {
    service.login({ email: 'alice@tripmint.dev', password: 'StrongPassword123' }).subscribe();
    httpMock.expectOne('/api/v1/auth/login').flush(AUTH_RESPONSE);

    service.logout();

    expect(service.token()).toBeNull();
    expect(service.currentUser()).toBeNull();
    expect(service.isAuthenticated()).toBe(false);
    expect(localStorage.getItem('tripmint.accessToken')).toBeNull();
    expect(localStorage.getItem('tripmint.currentUser')).toBeNull();
  });
});
