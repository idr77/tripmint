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
  protected readonly tagline = signal('Vos prochaines escapades au meilleur prix');
  protected readonly accountMenuOpen = signal(false);

  // Anonymes : la landing occupe `/`, la recherche reste accessible sur `/search`.
  protected readonly searchLink = computed(() =>
    this.authService.isAuthenticated() ? '/' : '/search',
  );

  constructor() {
    // Reactive sync: refresh the bell badge when a session appears/restores, reset on logout.
    effect(() => {
      if (this.authService.isAuthenticated()) {
        this.alertService.refreshUnreadCount();
      } else {
        this.alertService.reset();
        this.accountMenuOpen.set(false);
      }
    });
  }

  protected toggleAccountMenu(): void {
    this.accountMenuOpen.update((open) => !open);
  }

  protected closeAccountMenu(): void {
    this.accountMenuOpen.set(false);
  }

  protected logout(): void {
    this.accountMenuOpen.set(false);
    this.authService.logout();
    void this.router.navigateByUrl('/');
  }
}
