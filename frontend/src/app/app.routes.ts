import { Routes } from '@angular/router';
import { LoginPageComponent } from './features/auth/login-page.component';
import { RegisterPageComponent } from './features/auth/register-page.component';
import { FlightSearchPageComponent } from './features/flight-search/flight-search-page.component';

export const routes: Routes = [
  {
    path: '',
    component: FlightSearchPageComponent,
    title: 'TripMint – Recherche de vols',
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
