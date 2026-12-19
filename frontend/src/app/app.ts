import { Component, computed, effect, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AlertService } from './services/alert.service';
import { AuthService } from './services/auth.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  protected readonly authService = inject(AuthService);
  protected readonly alertService = inject(AlertService);
  private readonly router = inject(Router);
  protected readonly appName = signal('TripMint');
  protected readonly tagline = signal(
    'Optimiseur de voyages multi-critères à bas coût (dates fixes & flexibles)',
  );
  // Anonymes : la landing occupe `/`, la recherche reste accessible sur `/search`.
  protected readonly searchLink = computed(() =>
    this.authService.isAuthenticated() ? '/' : '/search',
  );

  constructor() {
    // Reactive sync: refresh the bell badge when a session appears/restores, reset on logout.
    // The effect only depends on isAuthenticated() so badge updates never re-trigger HTTP calls.
    effect(() => {
      if (this.authService.isAuthenticated()) {
        this.alertService.refreshUnreadCount();
      } else {
        this.alertService.reset();
      }
    });
  }

  protected logout(): void {
    this.authService.logout();
    void this.router.navigateByUrl('/');
  }
}
