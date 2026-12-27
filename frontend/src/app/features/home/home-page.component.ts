import { Component, effect, inject } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { AuthService } from '../../services/auth.service';
import { FlightSearchPageComponent } from '../flight-search/flight-search-page.component';
import { LandingPageComponent } from '../landing/landing-page.component';

/**
 * Page d'accueil à la racine `/` : landing marketing publique pour les visiteurs
 * anonymes, application de recherche pour les utilisateurs authentifiés.
 *
 * Le choix est réactif au signal `AuthService.isAuthenticated()` afin qu'une
 * déconnexion ou une connexion depuis `/` bascule immédiatement de page sans
 * navigation supplémentaire.
 */
@Component({
  selector: 'app-home-page',
  imports: [FlightSearchPageComponent, LandingPageComponent],
  templateUrl: './home-page.component.html',
})
export class HomePageComponent {
  protected readonly authService = inject(AuthService);
  private readonly title = inject(Title);

  constructor() {
    effect(() => {
      this.title.setTitle(
        this.authService.isAuthenticated()
          ? 'TripMint – Recherche de vols'
          : 'TripMint – Le vol le moins cher, sous votre budget',
      );
    });
  }
}
