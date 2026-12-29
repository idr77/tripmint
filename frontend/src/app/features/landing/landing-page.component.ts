import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { I18nService } from '../../i18n/i18n.service';

interface LandingFeature {
  readonly icon: string;
  readonly title: string;
  readonly description: string;
  readonly tag: string;
}

interface LandingPlan {
  readonly name: string;
  readonly price: string;
  readonly period: string;
  readonly badge: string | null;
  readonly featured: boolean;
  readonly upcoming: boolean;
  readonly items: readonly string[];
  readonly ctaLabel: string;
  readonly ctaLink: string;
  readonly ctaVariant: 'primary' | 'secondary';
}

@Component({
  selector: 'app-landing-page',
  imports: [RouterLink],
  templateUrl: './landing-page.component.html',
})
export class LandingPageComponent {
  protected readonly i18n = inject(I18nService);

  protected readonly features = computed<readonly LandingFeature[]>(() =>
    this.i18n.isEnglish()
      ? [
          {
            icon: 'M11 3a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM21 21l-4.35-4.35',
            title: 'Fixed-date search',
            description:
              'One-way or round-trip, 1 to 9 passengers, cabin class, max stops, and optional budget cap. Offers are sorted by ascending price, then duration.',
            tag: 'V1',
          },
          {
            icon: 'M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6',
            title: 'Flexible dates',
            description:
              'Enter an availability window and stay duration: TripMint explores up to 7 date windows, displays the actual departure airport, and ranks options under your budget.',
            tag: 'V1',
          },
          {
            icon: 'M23 6l-9.5 9.5-5-5L1 18M17 6h6v6',
            title: '30-day price trend',
            description:
              'Every result is compared against the recent average on that route: good deal, fair price, or high price. Shown immediately without an account.',
            tag: 'V2',
          },
          {
            icon: 'M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z',
            title: 'Saved searches',
            description:
              'With a free account, keep up to 20 fixed or flexible routes, relaunch them in one click, pause tracking, or adjust your target price.',
            tag: 'V2',
          },
          {
            icon: 'M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9M13.73 21a2 2 0 0 1-3.46 0',
            title: 'Price drop alerts',
            description:
              'As soon as an offer drops below your target price, an in-app alert is created: bell badge, observed drop details, and one-click relaunch.',
            tag: 'V2',
          },
          {
            icon: 'M3 10h18M8 3v4M16 3v4M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z',
            title: 'Airport suggestions',
            description:
              'Type the first letters: airports and stations are suggested via API. City codes (PAR, LON, MIL, ROM, NYC) cover every airport in a metro area.',
            tag: 'V2',
          },
        ]
      : [
          {
            icon: 'M11 3a8 8 0 1 0 0 16 8 8 0 0 0 0-16zM21 21l-4.35-4.35',
            title: 'Recherche à dates fixes',
            description:
              'Aller simple ou aller-retour, 1 à 9 passagers, classe cabine, escales maximum et plafond budgétaire optionnel. Les offres sont triées par prix croissant, puis par durée.',
            tag: 'V1',
          },
          {
            icon: 'M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6',
            title: 'Dates flexibles',
            description:
              "Indiquez une fenêtre de disponibilité et une durée de séjour : TripMint explore jusqu'à 7 créneaux, affiche l'aéroport réel de départ et classe les départs sous votre budget.",
            tag: 'V1',
          },
          {
            icon: 'M23 6l-9.5 9.5-5-5L1 18M17 6h6v6',
            title: 'Tendance tarifaire sur 30 jours',
            description:
              "Chaque résultat est comparé à la moyenne observée sur le trajet : bonne affaire, prix habituel ou prix élevé. Le verdict s'affiche sans compte, dès la recherche.",
            tag: 'V2',
          },
          {
            icon: 'M12 2l3.09 6.26L22 9.27l-5 4.87 1.18 6.88L12 17.77l-6.18 3.25L7 14.14 2 9.27l6.91-1.01L12 2z',
            title: 'Recherches favorites',
            description:
              'Avec un compte gratuit, retrouvez vos trajets à dates fixes ou flexibles (jusqu’à 20 favoris), relancez-les en un clic, mettez-les en pause ou ajustez votre prix cible.',
            tag: 'V2',
          },
          {
            icon: 'M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9M13.73 21a2 2 0 0 1-3.46 0',
            title: 'Alertes de baisse de prix',
            description:
              'Dès qu’une offre passe sous votre prix cible, une alerte in-app est créée : cloche avec compteur, détail de la baisse observée et relance de la recherche en un clic.',
            tag: 'V2',
          },
          {
            icon: 'M3 10h18M8 3v4M16 3v4M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z',
            title: 'Aéroports suggérés',
            description:
              'Tapez les premières lettres : les aéroports sont proposés par l’API. Les codes villes (PAR, LON, MIL, ROM, NYC) couvrent en un seul essai tous les aéroports d’une métropole.',
            tag: 'V2',
          },
        ],
  );

  protected readonly steps = computed<readonly { title: string; text: string }[]>(() =>
    this.i18n.isEnglish()
      ? [
          {
            title: 'Describe your trip',
            text: 'Origin, destination, exact dates or date window with stay length, passengers, and max budget: everything fits in one form.',
          },
          {
            title: 'Compare offers and trends',
            text: 'Flights matching your budget appear from cheapest to highest, with full itinerary details and a fair-price verdict.',
          },
          {
            title: 'Track your prices',
            text: 'Create a free account, save your route with a target price, and let TripMint monitor drops for you.',
          },
        ]
      : [
          {
            title: 'Décrivez votre trajet',
            text: 'Départ, destination, dates précises ou fenêtre de dates avec durée de séjour, passagers et budget maximum : tout se saisit dans un seul formulaire.',
          },
          {
            title: 'Comparez les offres et la tendance',
            text: 'Les vols compatibles avec votre budget s’affichent du moins cher au plus cher, avec le détail de chaque itinéraire et un verdict sur la qualité du prix.',
          },
          {
            title: 'Suivez vos prix',
            text: 'Créez un compte gratuit, enregistrez votre trajet avec un prix cible et laissez TripMint surveiller les baisses pour vous.',
          },
        ],
  );

  protected readonly plans = computed<readonly LandingPlan[]>(() =>
    this.i18n.isEnglish()
      ? [
          {
            name: 'Discovery',
            price: '€0',
            period: 'no account, unlimited',
            badge: null,
            featured: false,
            upcoming: false,
            items: [
              'Unlimited fixed-date searches',
              'Flexible date exploration (up to 7 windows)',
              '30-day price trend',
              'Airport & city-code autocomplete',
            ],
            ctaLabel: 'Search flights',
            ctaLink: '/search',
            ctaVariant: 'secondary',
          },
          {
            name: 'Traveler',
            price: '€0',
            period: 'free account',
            badge: 'Recommended',
            featured: true,
            upcoming: false,
            items: [
              'Everything in Discovery',
              'Up to 20 saved searches (fixed or flexible)',
              'In-app alerts when fares drop below target',
              'Editable target price, pause and resume',
              'Price history on tracked routes',
            ],
            ctaLabel: 'Create free account',
            ctaLink: '/register',
            ctaVariant: 'primary',
          },
          {
            name: 'Plus',
            price: '€4.99',
            period: '/ month — coming soon (V3)',
            badge: 'Soon',
            featured: false,
            upcoming: true,
            items: [
              'Flight + train comparison in one search',
              'Accommodation estimate in global budget',
              'Combined price / duration / stops score',
              'Email alerts alongside in-app alerts',
            ],
            ctaLabel: 'Start for free',
            ctaLink: '/register',
            ctaVariant: 'secondary',
          },
        ]
      : [
          {
            name: 'Découverte',
            price: '0 €',
            period: 'sans compte, sans limite',
            badge: null,
            featured: false,
            upcoming: false,
            items: [
              'Recherches illimitées en dates fixes',
              'Exploration de dates flexibles (jusqu’à 7 créneaux)',
              'Tendance tarifaire sur 30 jours',
              'Autocomplétion des aéroports et codes villes',
            ],
            ctaLabel: 'Rechercher un vol',
            ctaLink: '/search',
            ctaVariant: 'secondary',
          },
          {
            name: 'Voyageur',
            price: '0 €',
            period: 'compte gratuit',
            badge: 'Recommandé',
            featured: true,
            upcoming: false,
            items: [
              'Tout le palier Découverte',
              'Jusqu’à 20 recherches favorites (dates fixes ou flexibles)',
              'Alertes in-app dès qu’une offre passe sous votre prix cible',
              'Prix cible modifiable, pause et reprise du suivi',
              'Historique de prix sur les trajets suivis',
            ],
            ctaLabel: 'Créer mon compte gratuit',
            ctaLink: '/register',
            ctaVariant: 'primary',
          },
          {
            name: 'Plus',
            price: '4,99 €',
            period: '/ mois — en préparation (V3)',
            badge: 'Bientôt',
            featured: false,
            upcoming: true,
            items: [
              'Comparaison avion + train dans une même recherche',
              'Estimation de l’hébergement dans le budget global',
              'Score combiné prix / durée / escales',
              'Alertes par email en complément des alertes in-app',
            ],
            ctaLabel: 'Commencer gratuitement',
            ctaLink: '/register',
            ctaVariant: 'secondary',
          },
        ],
  );

  protected readonly faqs = computed<readonly { question: string; answer: string }[]>(() =>
    this.i18n.isEnglish()
      ? [
          {
            question: 'Do I need an account to search for flights?',
            answer:
              'No. Fixed-date search, flexible-date search, and price trends are all public. A free account lets you save favorites and receive price drop alerts.',
          },
          {
            question: 'What does the "Good deal" badge mean?',
            answer:
              'TripMint compares the current price with the average of the last 30 days on the same route. Below −10% it is marked as a good deal; above +10% as a high price. At least 3 snapshots are required.',
          },
          {
            question: 'How many searches can I save?',
            answer:
              'Each account can save up to 20 favorite searches (fixed or flexible). Each favorite can be relaunched, paused, or paired with a target price.',
          },
          {
            question: 'How are my alerts checked?',
            answer:
              'A scheduled job regularly checks active favorites and logs the lowest observed price. If it falls below your target, an in-app alert is created with anti-spam protection (24h window unless at least 5% cheaper).',
          },
          {
            question: 'Does TripMint sell tickets or ask for a credit card?',
            answer:
              'No. TripMint is a trip optimizer: it compares offers and helps you pick the right moment. Booking happens directly on partner sites.',
          },
        ]
      : [
          {
            question: 'Faut-il un compte pour rechercher un vol ?',
            answer:
              'Non. La recherche à dates fixes, la recherche à dates flexibles et la tendance tarifaire sont accessibles sans compte. Le compte gratuit sert à enregistrer vos recherches favorites et à recevoir des alertes de baisse de prix.',
          },
          {
            question: 'Que signifie le badge « Bonne affaire » ?',
            answer:
              'TripMint compare le prix courant à la moyenne des relevés des 30 derniers jours sur le même trajet. En dessous de −10 % par rapport à cette moyenne, le prix est signalé comme une bonne affaire ; au-dessus de +10 %, comme un prix élevé. Il faut au moins 3 relevés pour afficher un verdict.',
          },
          {
            question: 'Combien de recherches puis-je sauvegarder ?',
            answer:
              'Chaque compte peut conserver jusqu’à 20 recherches favorites, en dates fixes comme en dates flexibles. Chaque favori peut être relancé, mis en pause ou associé à un prix cible.',
          },
          {
            question: 'Comment mes alertes sont-elles vérifiées ?',
            answer:
              'Une tâche planifiée contrôle régulièrement les favoris actifs et enregistre le meilleur prix observé. Si ce prix passe sous votre prix cible, une alerte in-app est créée. Pour éviter le spam, une même recherche ne déclenche pas deux alertes à moins de 24 heures d’intervalle, sauf baisse supplémentaire d’au moins 5 %.',
          },
          {
            question: 'TripMint vend-il des billets ou demande-t-il une carte bancaire ?',
            answer:
              'Non. TripMint est un optimiseur de voyages : il compare des offres et vous aide à choisir le bon moment. La réservation et le paiement restent hors périmètre, et aucun moyen de paiement n’est demandé.',
          },
        ],
  );
}
