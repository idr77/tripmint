import { Routes } from '@angular/router';
import { AlertsPageComponent } from './features/alerts/alerts-page.component';
import { LoginPageComponent } from './features/auth/login-page.component';
import { RegisterPageComponent } from './features/auth/register-page.component';
import { FlightSearchPageComponent } from './features/flight-search/flight-search-page.component';
import { HistoryPageComponent } from './features/history/history-page.component';
import { HomePageComponent } from './features/home/home-page.component';
import { LandingPageComponent } from './features/landing/landing-page.component';
import { SavedSearchesPageComponent } from './features/saved-searches/saved-searches-page.component';
import { authGuard } from './guards/auth.guard';

export const routes: Routes = [
  {
    path: '',
    component: HomePageComponent,
  },
  {
    path: 'search',
    component: FlightSearchPageComponent,
    title: 'TripMint – Recherche de vols',
  },
  {
    path: 'compare',
    redirectTo: 'search',
    pathMatch: 'full',
  },
  {
    path: 'discover',
    loadComponent: () =>
      import('./features/discover/discover-page.component').then((m) => m.DiscoverPageComponent),
    title: 'TripMint – Explorer',
  },
  {
    path: 'boards',
    loadComponent: () =>
      import('./features/trip-board/trip-board-page.component').then(
        (m) => m.TripBoardPageComponent,
      ),
    canActivate: [authGuard],
    title: 'TripMint – Trip Board',
  },
  {
    path: 'boards/shared/:token',
    loadComponent: () =>
      import('./features/trip-board/trip-board-public.component').then(
        (m) => m.TripBoardPublicComponent,
      ),
    title: 'TripMint – Trip Board partagé',
  },
  {
    path: 'saved-searches',
    component: SavedSearchesPageComponent,
    canActivate: [authGuard],
    title: 'TripMint – Mes favoris',
  },
  {
    path: 'history',
    component: HistoryPageComponent,
    canActivate: [authGuard],
    title: 'TripMint – Historique',
  },
  {
    path: 'alerts',
    component: AlertsPageComponent,
    canActivate: [authGuard],
    title: 'TripMint – Mes alertes',
  },
  {
    path: 'landing',
    component: LandingPageComponent,
    title: 'TripMint – Le vol le moins cher, sous votre budget',
  },
  {
    path: 'login',
    component: LoginPageComponent,
    title: 'TripMint – Connexion',
  },
  {
    path: 'register',
    component: RegisterPageComponent,
    title: 'TripMint – Inscription',
  },
];
