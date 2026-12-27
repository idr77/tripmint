import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  provideRouter,
  Router,
  RouterStateSnapshot,
  UrlTree,
} from '@angular/router';
import { AuthService } from '../services/auth.service';
import { authGuard } from './auth.guard';

describe('authGuard', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideRouter([])],
    });
  });

  afterEach(() => {
    localStorage.clear();
  });

  function runGuard(url: string): boolean | UrlTree {
    return TestBed.runInInjectionContext(() =>
      authGuard({} as ActivatedRouteSnapshot, { url } as RouterStateSnapshot),
    ) as boolean | UrlTree;
  }

  it('allows access when the user is authenticated', () => {
    localStorage.setItem('tripmint.accessToken', 'header.payload.signature');
    localStorage.setItem(
      'tripmint.currentUser',
      JSON.stringify({
        id: 1,
        email: 'alice@tripmint.dev',
        displayName: 'Alice',
        role: 'USER',
        createdAt: '2026-12-10T10:00:00Z',
      }),
    );
    TestBed.inject(AuthService);

    expect(runGuard('/saved-searches')).toBe(true);
  });

  it('redirects anonymous users to /login with returnUrl', () => {
    TestBed.inject(AuthService);
    const router = TestBed.inject(Router);

    const result = runGuard('/alerts');

    expect(result instanceof UrlTree).toBe(true);
    expect(router.serializeUrl(result as UrlTree)).toBe('/login?returnUrl=%2Falerts');
  });
});
