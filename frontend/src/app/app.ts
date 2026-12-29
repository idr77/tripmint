import { Component, computed, effect, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AlertService } from './services/alert.service';
import { AuthService } from './services/auth.service';
import { I18nService } from './i18n/i18n.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {
  protected readonly authService = inject(AuthService);
  protected readonly alertService = inject(AlertService);
  protected readonly i18n = inject(I18nService);
  private readonly router = inject(Router);
  protected readonly appName = signal('TripMint');
  protected readonly tagline = computed(() => this.i18n.t('nav.tagline'));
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

  protected toggleLanguage(): void {
    this.i18n.toggleLocale();
  }
}
