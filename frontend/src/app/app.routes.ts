import { Routes } from '@angular/router';
import { FlightSearchPageComponent } from './features/flight-search/flight-search-page.component';

export const routes: Routes = [
  {
    path: '',
    component: FlightSearchPageComponent,
    title: 'TripMint — Recherche de vols',
  },
];
