import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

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

/**
 * Page marketing publique (`/` pour les visiteurs anonymes, également accessible
 * sur `/landing`).
 *
 * Les styles de cette page vivent dans `landing-page.scss`, enregistré dans le
 * tableau `styles` de `angular.json` (feuille globale) plutôt que via `styleUrl` :
 * la feuille dépasse le budget `anyComponentStyle` (8 kB) configuré pour les
 * composants, alors que le budget `initial` de l'application l'absorbe sans peine.
 * Tous les sélecteurs sont préfixés `.lp` pour éviter toute fuite de style.
 */
@Component({
  selector: 'app-landing-page',
  imports: [RouterLink],
  templateUrl: './landing-page.component.html',
})
export class LandingPageComponent {
  protected readonly features: readonly LandingFeature[] = [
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
  ];

  protected readonly steps: readonly { title: string; text: string }[] = [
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
  ];

  protected readonly plans: readonly LandingPlan[] = [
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
  ];

  protected readonly faqs: readonly { question: string; answer: string }[] = [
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
  ];
}
