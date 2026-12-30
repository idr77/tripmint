# Backlog & Suivi des EPICs / User Stories — TripMint

Ce document pilote le backlog produit et technique de **TripMint**. Le journal chronologique des commits est suivi séparément dans [COMMIT_LOG.md](COMMIT_LOG.md).

---

## 1. Processus Produit → Technique (Règle de travail)

Aucune fonctionnalité n'est codée « par la technique ». Chaque livraison suit cet enchaînement strict :

```text
1. EPIC Fonctionnelle       (Valeur métier & parcours utilisateur, sans jargon technique)
        │
        ▼
2. User Stories Fonctionnelles  (Découpage équilibré, priorisé P0/P1/P2, estimé S/M/L)
        │
        ▼
3. PRD (docs/prd/PRD-Fx.md)     (Règles métier précises, cas limites, contrats JSON, UML)
        │
        ▼
4. EPIC Technique           (Traduction en travaux back/front/BDD/infra/tests)
        │
        ▼
5. User Stories Techniques  (Implémentation atomique : 1 US ≈ 1 PR vers develop)
        │
        ▼
6. Architecture déduite     (ADRs & compromis tracés dans docs/ARCHITECTURE.md)
```

> **Légende :**
> * **Priorité :** `P0` Critique MVP · `P1` Important · `P2` Évolution ultérieure
> * **Charge (T-shirt sizing) :** `S` (< 0,5 j) · `M` (0,5–1,5 j) · `L` (2–3 j — à redécouper si > 3 j)
> * **Évolution prévue (non prioritaire) :** éclater ce fichier en **1 fichier par EPIC** (`docs/epics/EPIC-F1.md`, …) dès que le backlog actif grandira.

---

## 2. Personas & Parcours Utilisateurs (Source du Besoin)

* **Voyageur opportuniste (V1) :** dispose d'un budget plafond et cherche un vol au meilleur prix sur **dates fixes (Parcours P1)** ou sur une **fenêtre de dates flexibles (Parcours P2)**.
* **Planificateur attentif aux prix (V2) :** suit un trajet dans le temps, évalue si un prix est une bonne affaire et reçoit une alerte (**Parcours P3**).
* **Organisateur de séjour complet (V3) :** compare avion vs train et intègre l'hébergement dans un budget global (**Parcours P4**).

---

## 3. EPICs Fonctionnels (Valeur Métier Pure)

### Vue synthétique des EPICs Fonctionnels

| EPIC | Jalon | Parcours | Objectif métier | Priorité | Charge | PRD | Statut |
| :--- | :---: | :---: | :--- | :---: | :---: | :---: | :--- |
| **EPIC-F1** | **V1** | P1 | Trouver le vol le moins cher sur des dates fixes | `P0` | `L` | [PRD-F1.md](prd/PRD-F1.md) | ✅ **Mergé dans `develop`** |
| **EPIC-F2** | **V1** | P2 | Explorer les meilleurs créneaux sur dates flexibles selon un budget | `P1` | `L` | [PRD-F2.md](prd/PRD-F2.md) | ✅ **Mergé dans `develop` / `main` (`v1.0.0`)** |
| **EPIC-F3** | **V2** | P3 | Suivre l'évolution des prix, gérer son compte et recevoir des alertes | `P1` | `L` | [PRD-F3.md](prd/PRD-F3.md) | 🟡 Implémenté (`feature/epic-f3-p2` — **PR `#12` ouverte vers `feature/epic-f3-prd-pricing-alerts`** après PR `#11` → `develop` ; `US-F07`, `US-F08`, `US-F09`, `US-F13` livrées ; **`US-F14` planifiée V2.1** post-`v2.0.0` ; PR de jalon `develop` → `main` `v2.0.0` à ouvrir après merge) |
| **EPIC-F4** | **V3** | P4 | Comparer plusieurs modes de transport (train/avion) et l'hébergement | `P2` | `L` | [PRD-F4.md](prd/PRD-F4.md) | 🟡 Implémenté & E2E validé (`92e7710` / `cfae5da` / `feature/epic-f4-e2e-and-traceability` — `US-F10`, `US-F11`, `US-F12` bouclées) |
| **EPIC-F5** | **V3.1 / V4** | P4+ | Détails multi-modaux, redirection réservation, vérification manuelle des alertes & transparence des sources | `P1` | `L` | [PRD-F5.md](prd/PRD-F5.md) | 🟡 Implémenté (`feature/epic-f5-details-booking-check`) |
| **EPIC-F6** | **V3.1 / V4** | Transverse | Refonte UX/UI « Esprit Vacances » & navigation épurée | `P1` | `M` | [PRD-F6.md](prd/PRD-F6.md) | 🟡 Implémenté (`feature/epic-f6-vacation-ui` — `US-F19`, `US-F20` livrées) |
| **EPIC-F7** | **V4** | P4++ | Vue de recherche unifiée (Avion, Train, Bus & options d'hébergement) | `P1` | `L` | [PRD-F7.md](prd/PRD-F7.md) | 🟡 Implémenté (`feature/epic-f7-unified-search`) |
| **EPIC-F8** | **V5** | Partenariats | Connecteurs APIs réelles (Trains Navitia/SNCF, Bus, Hébergements multi-offres) & impacts UI | `P2` | `L` | [PRD-F8.md](prd/PRD-F8.md) | 🟡 Implémenté (`feature/epic-f8-real-api-adapters`) |
| **EPIC-F10** | **V6+** | Idées produit | Évolutions fonctionnelles & aide à la décision (Vague 1 + Vague 2) | `À définir` | `L` | [PRD-F10.md](prd/PRD-F10.md) | 🟡 Implémenté (`feature/epic-f10-wave2` — `US-F33` → `US-F42` bouclées) |
| **EPIC-F11** | **V7** | Copilote voyage | Assistant naturel, multi-étapes, carte interactive, alertes intelligentes, vote groupe, budget complet, PWA & observabilité | `P1` | `L` | [PRD-F11.md](prd/PRD-F11.md) | ⚪ Planifié (`US-F43` → `US-F50`) |

---

### EPIC-F1 — Trouver le vol le moins cher sur des dates fixes *(V1 · P0 · Parcours P1)*

> **Objectif :** permettre à un voyageur sans compte de comparer rapidement des vols sur un trajet et des dates précises, en mettant en avant le prix et la clarté de l'itinéraire.

| ID | User Story fonctionnelle | Priorité | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-F01** | **En tant que** voyageur, **je veux** saisir une ville/aéroport de départ, une destination, une date aller (et retour optionnelle) et le nombre de passagers, **afin de** consulter les vols disponibles triés du moins cher au plus cher. | `P0` | `M` | ✅ Mergé (`develop`) |
| **US-F02** | **En tant que** voyageur soucieux de mon budget, **je veux** indiquer un plafond budgétaire optionnel, **afin de** ne voir que les offres compatibles avec mon budget (ou être informé clairement si aucune ne convient). | `P0` | `S` | ✅ Mergé (`develop`) |
| **US-F03** | **En tant que** voyageur, **je veux** ouvrir le détail d'une offre (compagnie, horaires, durée totale, nombre et lieux d'escales, prix total), **afin de** décider si l'itinéraire me convient. | `P0` | `S` | ✅ Mergé (`develop`) |
| **US-F04** | **En tant que** voyageur, **je veux** avoir un retour clair pendant le chargement, en cas de critères invalides, d'absence de vols ou d'indisponibilité temporaire d'un partenaire, **afin de** savoir quoi corriger ou réessayer. | `P0` | `S` | ✅ Mergé (`develop`) |

---

### EPIC-F2 — Explorer les meilleurs créneaux sur dates flexibles selon un budget *(V1 · P1 · Parcours P2)*

> **Objectif :** permettre au voyageur qui a des dates souples de trouver automatiquement les meilleures combinaisons de dates sous son budget plafond (y compris par code ville IATA multi-aéroports comme `PAR` ou `LON`).

| ID | User Story fonctionnelle | Priorité | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-F05** | **En tant que** voyageur flexible, **je veux** saisir un départ (aéroport ou code ville IATA), une destination, une période de disponibilité (retour inclus), une durée de séjour (en jours) et un budget maximum, **afin que** TripMint explore les créneaux possibles pour moi. | `P1` | `M` | ✅ Mergé (`develop` / `main` `v1.0.0`) |
| **US-F06** | **En tant que** voyageur flexible, **je veux** comparer les meilleurs créneaux respectant mon budget (dates aller/retour, aéroport réel, prix, économie réalisée) et consulter toutes les offres d'un créneau, **afin de** choisir le départ le plus avantageux. | `P1` | `M` | ✅ Mergé (`develop` / `main` `v1.0.0`) |

---

### EPIC-F3 — Suivre les prix, sauvegarder ses recherches & être alerté *(V2 · P1 · Parcours P3)*

> **Périmètre validé ([PRD-F3.md](prd/PRD-F3.md), [UML](uml/epic-f3-pricing-auth-alerts.md)) :** compte email + mot de passe (`BCrypt`) + **JWT stateless**, alertes **in-app** extensibles (`AlertNotifier`), historisation **hybride** (`price_snapshots` passif + `@Scheduled`), **Testcontainers PostgreSQL 18** (`US-T13`) en prérequis des *Window Functions* ; multi-aéroports inter-villes (`LYS`/`GVA`) laissé hors périmètre `EPIC-F3`.
>
> **Extension V2.1 (`US-F14`) :** l'historique personnel des recherches est rattaché à `EPIC-F3` (même compte utilisateur, même objectif « retrouver ses recherches », réutilisation de l'auth JWT et de `search_logs`) mais **planifié après la release `v2.0.0`** pour ne pas élargir le périmètre de la PR en cours — spécification détaillée dans [PRD-F3.md §7](prd/PRD-F3.md#7-extension-v21--historique-des-recherches-utilisateur-us-f14).

| ID | User Story fonctionnelle | Priorité | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-F07** | **En tant que** voyageur, **je veux** voir si le tarif affiché est inférieur ou supérieur au prix moyen observé récemment sur ce trajet, **afin de** savoir si c'est le bon moment pour acheter. | `P1` | `M` | 🟡 Implémenté (`feature/epic-f3-prd-pricing-alerts`, repris dans `feature/epic-f3-p2` — **PR ouverte vers `develop`**) |
| **US-F08** | **En tant que** voyageur régulier, **je veux** créer un compte personnel et sauvegarder mes recherches favorites, **afin de** les retrouver facilement sans les ressaisir. | `P1` | `M` | 🟡 Implémenté (`feature/epic-f3-p2` — **PR ouverte vers `develop`**) |
| **US-F09** | **En tant qu'** utilisateur connecté, **je veux** définir un prix cible sur un trajet suivi et être alerté dès qu'une offre passe dessous, **afin de** ne rater aucune baisse tarifaire. | `P1` | `M` | 🟡 Implémenté (`feature/epic-f3-p2` — **PR ouverte vers `develop`**) |
| **US-F13** | **En tant que** voyageur, **je veux** sélectionner mon aéroport de départ et d'arrivée depuis une liste récupérée via API (autocomplétion), **afin d'** éviter les erreurs de saisie de code IATA. | `P1` | `S` | 🟡 Implémenté (`feature/epic-f3-prd-pricing-alerts`, repris dans `feature/epic-f3-p2` — **PR ouverte vers `develop`**) |
| **US-F14** | **En tant qu'** utilisateur connecté, **je veux** consulter l'historique de mes recherches récentes (dates fixes et flexibles) et relancer une recherche en un clic, **afin de** retrouver mes critères sans les ressaisir et suivre mes intentions de voyage. | `P1` | `M` | 🟡 Implémenté (`feature/us-t21-search-history`) |

---

### EPIC-F4 — Comparer avion, train et hébergement dans un budget global *(V3 · P2 · Parcours P4)*

| ID | User Story fonctionnelle | Priorité | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-F10** | **En tant que** voyageur, **je veux** comparer des trajets en train et en avion dans une même recherche, **afin de** choisir le meilleur compromis prix / temps / confort. | `P2` | `L` | 🟡 Implémenté (`92e7710` / `cfae5da`, E2E `multimodal-compare.spec.ts`) |
| **US-F11** | **En tant que** voyageur, **je veux** inclure une estimation d'hébergement dans mon budget plafond, **afin de** piloter le coût total de mon séjour. | `P2` | `L` | 🟡 Implémenté (`92e7710` / `cfae5da`, E2E `multimodal-compare.spec.ts`) |
| **US-F12** | **En tant que** voyageur, **je veux** trier les propositions selon un score combinant prix, durée et escales, **afin de** repérer immédiatement l'option la plus équilibrée. | `P2` | `M` | 🟡 Implémenté (`92e7710`, E2E `multimodal-compare.spec.ts`) |

---

### EPIC-F5 — Détails Multi-modaux, Réservation Partenaire, Alertes à la Demande & Sources Live *(V3.1 / V4 · P1)*

| ID | User Story fonctionnelle | Priorité | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-F15** | **En tant que** voyageur, **je veux** ouvrir le détail complet d'une option dans `/compare` (horaires, segments, gares/aéroports, détail hébergement) et basculer depuis `/search` vers `/compare` avec mes critères, **afin de** décider sans ressaisir ma recherche. | `P1` | `M` | 🟡 Implémenté (`feature/epic-f5-details-booking-check`) |
| **US-F16** | **En tant que** voyageur, **je veux** cliquer sur un lien « Voir & réserver » vers le site partenaire (avion, train, hébergement), **afin de** finaliser ma réservation avec mes critères pré-remplis. | `P1` | `S` | 🟡 Implémenté (`feature/epic-f5-details-booking-check`) |
| **US-F17** | **En tant qu'** utilisateur connecté, **je veux** cliquer sur « Vérifier maintenant » sur un favori, **afin de** rafraîchir son prix et tester le déclenchement d'une alerte sans attendre le cron 6 h. | `P1` | `S` | 🟡 Implémenté (`feature/epic-f5-details-booking-check`) |
| **US-F18** | **En tant que** voyageur, **je veux** savoir si les prix affichés proviennent de `Duffel Sandbox` ou d'un `stub démo`, **afin de** situer clairement la fiabilité des données. | `P2` | `S` | 🟡 Implémenté (`feature/epic-f5-details-booking-check`) |

---

### EPIC-F6 — Refonte UX/UI « Esprit Vacances » & Navigation Épurée *(V3.1 / V4 · P1 · Transverse)*

| ID | User Story fonctionnelle | Priorité | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-F19** | **En tant que** voyageur, **je veux** une interface lumineuse, aérée et chaleureuse évoquant les vacances (palette lagon/sable/soleil, cartes épurées), **afin que** la préparation du voyage soit agréable. | `P1` | `M` | 🟡 Implémenté (`feature/epic-f6-vacation-ui`) |
| **US-F20** | **En tant que** voyageur, **je veux** une navigation courte et intuitive (`Vols`, `Avion + Train`, cloche `Alertes`, menu `Mon compte`), **afin de** trouver immédiatement l'essentiel sans surcharge. | `P1` | `S` | 🟡 Implémenté (`feature/epic-f6-vacation-ui`) |

---

### EPIC-F7 — Recherche Unifiée Multi-modale *(V4 · P1)*

| ID | User Story fonctionnelle | Priorité | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-F21** | **En tant que** voyageur budget, **je veux** inclure le **bus longue distance** dans ma recherche, **afin de** comparer l'option la moins chère face au train et à l'avion. | `P1` | `S` | 🟡 Implémenté (`feature/epic-f7-unified-search`) |
| **US-F22** | **En tant que** voyageur, **je veux** activer/désactiver l'hébergement et choisir son type (`Hôtel`, `Appartement`, `Auberge`) et sa gamme, **afin de** piloter précisément mon budget global. | `P1` | `S` | 🟡 Implémenté (`feature/epic-f7-unified-search`) |
| **US-F23** | **En tant que** voyageur, **je veux** rechercher avion, train, bus et hébergement depuis **une seule vue**, **afin de** ne plus choisir entre deux écrans redondants. | `P1` | `M` | 🟡 Implémenté (`feature/epic-f7-unified-search`) |

---

### EPIC-F8 — APIs Réelles : Vols, Trains, Bus & Hébergements *(V5 · P2 · Open Data & Partenariats)*

| ID | User Story fonctionnelle | Priorité | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-F24** | **En tant que** voyageur, **je veux** voir des **horaires et gares train réels** (via SNCF/Navitia Open Data ou **Transitous / MOTIS 2** sans clé API), avec mention claire si le prix est estimé. | `P2` | `M` | 🟡 Implémenté (`feature/epic-f8-places-multi-origin`) |
| **US-F25** | **En tant que** produit évolutif, **je veux** disposer d'un point d'extension `Adapter` bus activable par configuration dès qu'un partenariat est ouvert. | `P2` | `S` | 🟡 Implémenté (`feature/epic-f8-real-api-adapters`) |
| **US-F26** | **En tant que** voyageur, **je veux** choisir parmi plusieurs **vraies offres d'hébergement** (noms réels via **OpenStreetMap Overpass**, note, annulation gratuite, prix/nuit estimé) et voir le budget total se recalculer. | `P2` | `L` | 🟡 Implémenté (`feature/epic-f8-places-multi-origin`) |
| **US-F29** | **En tant que** voyageur, **je veux** consulter des **tarifs de vols réels en cache** (via **Travelpayouts / Aviasales Data API v3**, alternative gratuite à Duffel Sandbox), **afin de** comparer de vrais prix de compagnies. | `P2` | `M` | 🟡 Implémenté (`feature/epic-f8-places-multi-origin`) |
| **US-F30** | **En tant que** voyageur, **je veux** obtenir des **vols temps réel à la date exacte** (via **SerpAPI `google_flights`** free tier) combinés en **multi-providers** avec fallback automatique (ex. `serpapi` + `travelpayouts`), avec badge clair **`Tarif live`** / **`Date approchante`**, **afin de** ne plus obtenir `0` vol ni de badge `Démo` trompeur. | `P1` | `L` | 🟡 Implémenté (`feature/epic-f8-places-multi-origin` — **PR `#29`**) |
| **US-F31** | **En tant que** voyageur, **je veux** rechercher **n'importe quelle ville ou gare** (sans liste en dur) grâce au **géocodage dynamique** (Transitous `/geocode`), **afin que** toute destination européenne fonctionne en train, bus et hébergement. | `P1` | `M` | 🟡 Implémenté (`feature/epic-f8-places-multi-origin`) |
| **US-F32** | **En tant que** voyageur, **je veux** consulter des **prix d'hébergements réels en temps réel** (via **SerpAPI `google_hotels`**), avec vraies notes, avis et liens directs, et bascule automatique sur OpenStreetMap Overpass si le quota est atteint, **afin que** le budget global Transport + Séjour reflète la réalité. | `P1` | `M` | 🟡 Implémenté (`feature/epic-f8-places-multi-origin`) |

---

## 4. EPICs Techniques (Déduits des EPICs Fonctionnels & Audits)

### Vue synthétique des EPICs Techniques

| EPIC Tech | Jalon | Sert l'EPIC Fonctionnelle | Objectif technique | Priorité | Charge | Statut |
| :--- | :---: | :---: | :--- | :---: | :---: | :--- |
| **EPIC-T1** | **V1** | Socle commun | Monorepo Spring MVC, Flyway, H2/PostgreSQL Docker, Angular 22+, Conventions & CI | `P0` | `L` | ✅ **Mergé dans `develop`** |
| **EPIC-T2** | **V1** | `EPIC-F1` | PRD, contrats API, connecteur vols (**Duffel v2** + Stub / Adapter), API dates fixes, transactions & UI Angular | `P0` | `L` | ✅ **Mergé dans `develop`** |
| **EPIC-T3** | **V1** | `EPIC-F2` | Moteur combinatoire dates flexibles, Decorator cache, Flyway `V3` (`search_logs` enrichi), UI flexibles & release V1 | `P1` | `M` | ✅ **Mergé dans `develop` / `main` (`v1.0.0`)** |
| **EPIC-T4** | **V2** | Audit Qualité & CI | Tests E2E **Playwright**, analyse **SonarQube**, **Testcontainers** PostgreSQL 18 | `P1` | `M` | 🟡 Implémenté (US-T11, US-T12, US-T13 livrées sur `feature/epic-f3-p2` — **PR `#12` ouverte** ; analyse Sonar CI conditionnée au secret `SONAR_TOKEN`) |
| **EPIC-T5** | **V2 / V2.1** | `EPIC-F3` | Historisation SQL (Window Functions), Auth JWT, alertes & CD PostgreSQL `prod`, historique personnel (`US-T21`) | `P1` | `L` | 🟡 Implémenté en V2 (US-T14/T15 sur `feature/epic-f3-prd-pricing-alerts` — **PR `#11`** ; US-T16/T17 sur `feature/epic-f3-p2` — **PR `#12`** ; PR `develop` → `main` `v2.0.0` à ouvrir après merge) ; `US-T21` planifiée V2.1 |
| **EPIC-T6** | **V3 / Ph. 3–4** | `EPIC-F4` & Ops | Strategy multi-fournisseurs, Virtual Threads bornés, **Kubernetes** & étude NoSQL | `P2` | `L` | 🟡 Implémenté (`US-T18`→`US-T20` livrées sur branches empilées) |
| **EPIC-T7** | **V3.1 / V4** | `EPIC-F5` | Segments détaillés `/compare`, `BookingLinkBuilder`, check manuel favori `POST /{id}/check` + cooldown `429`, badge source données | `P1` | `M` | 🟡 Implémenté (`feature/epic-f5-details-booking-check`) |
| **EPIC-T8** | **V3.1 / V4** | `EPIC-F6` | Tokens CSS « Esprit Vacances » dans `styles.scss`, épuration des pages & refonte header avec menu `Mon compte` | `P1` | `M` | 🟡 Implémenté (`feature/epic-f6-vacation-ui`) |
| **EPIC-T9** | **V4** | `EPIC-F7` | Mode `BUS` (`StubBusProvider`), options d'hébergement (`StayType`/`StayTier`), unification UI `/search` + redirect `/compare` | `P1` | `M` | 🟡 Implémenté (`feature/epic-f7-unified-search`) |
| **EPIC-T10** | **V5** | `EPIC-F8` | `NavitiaTrainAdapter`, config `BUS_PROVIDER_TYPE`, `StayProvider` multi-offres, `PlaceSuggestion` & badges `priceType` | `P2` | `L` | 🟡 Implémenté (`feature/epic-f8-real-api-adapters`) |
| **EPIC-T12** | **V6+** | `EPIC-F10` | Éco-score `GREEN`, courbe SVG 30 j, coûts cachés, filtres avancés, `.ics`, `/discover`, Trip Board `V7`, flexible multi-modal, multi-origines & webhook `AFTER_COMMIT` | `P1` | `L` | 🟡 Implémenté (`feature/epic-f10-wave2` — `US-T43` → `US-T52`) |
| **EPIC-T13** | **V7** | `EPIC-F11` | Parseur langage naturel, multi-étapes, carte Leaflet, alertes lowest-30d/digest, votes `V9`, coût journalier, PWA (`< 500 kB`) & observabilité | `P1` | `L` | ⚪ Planifié (`US-T53` → `US-T60`) |

---

### EPIC-T1 — Socle Monorepo, Conventions, Docker & CI *(V1 · P0 — ✅ Mergé dans `develop`)*

| ID | User Story technique | Issue GitHub | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-T01** | Configuration Git (`develop`/`main`), `.gitignore`, `.env.example`, `AGENTS.md`, doc structurée et CI GitHub Actions | `#1` | `S` | ✅ Mergé *(protections branches GitHub à confirmer)* |
| **US-T02** | Environnement local PostgreSQL 18 isolé dans `backend/docker-compose.yml` (volume `/var/lib/postgresql`, `pg_isready`, validation `prod`) | `#2` | `S` | ✅ Mergé |
| **US-T03** | Socle Back-end Spring MVC (Java 25, Spring Boot 4.1.2, Flyway `V1__init.sql`, H2/PostgreSQL, `/api/v1/health`, `GlobalExceptionHandler` — déplacé ensuite dans `common/`) | `#3` | `M` | ✅ Mergé |
| **US-T04** | Socle Front-end Angular 22.3 Standalone Zoneless / Signals, SCSS, strict, proxy `/api`, Vitest | — | `S` | ✅ Mergé |

---

### EPIC-T2 — Implémentation Technique de `EPIC-F1` (Vols dates fixes) *(V1 · P0 — ✅ Mergé dans `develop`)*

> **Prérequis strict :** [docs/prd/PRD-F1.md](prd/PRD-F1.md) + [docs/uml/epic-f1-flight-search.md](uml/epic-f1-flight-search.md) + [docs/providers/DUFFEL.md](providers/DUFFEL.md).

| ID | User Story technique | Sert | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-T05** | Rédiger [PRD-F1.md](prd/PRD-F1.md) (règles métier, cas d'erreur, contrats JSON `POST /api/v1/flights/search`), diagrammes UML ([epic-f1-flight-search.md](uml/epic-f1-flight-search.md)) et acter le fournisseur **Duffel API v2 (Test Mode) + Stub local** | `US-F01`→`F04` | `S` | ✅ Mergé |
| **US-T06** | Implémenter l'interface `FlightProvider`, l'**Adapter** `DuffelFlightAdapter` (`RestClient`, `com.tripmint.search.duffel` après pivot V2) + `StubFlightProvider` pour tests/CI + gestion timeouts/erreurs fournisseur | `US-F01`, `US-F04` | `M` | ✅ Mergé |
| **US-T07** | Implémenter `POST /api/v1/flights/search` (`@Valid`, filtrage budget, tri prix/durée, migration `V2__extend_search_logs.sql`, journalisation en `@Transactional` courte hors appel HTTP) + tests unitaires & MockMvc | `US-F01`, `US-F02`, `US-F04` | `M` | ✅ Mergé |
| **US-T08** | Implémenter l'interface Angular de `EPIC-F1` (service HTTP, formulaire Reactive Forms typé, état Signals, liste triée, vue détail itinéraire, états chargement/vide/erreur) + tests Vitest | `US-F01`→`F04` | `M` | ✅ Mergé |

---

### EPIC-T3 — Implémentation Technique de `EPIC-F2` (Dates flexibles & Release V1) *(V1 · P1)*

> **Prérequis strict :** `EPIC-T2` ✅ mergée + [docs/prd/PRD-F2.md](prd/PRD-F2.md) ✅ validé ([UML](uml/epic-f2-flexible-search.md)).

| ID | User Story technique | Sert | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-T09** | Implémenter le moteur combinatoire borné de dates flexibles (`<= 7`), le Decorator `CachingFlightProvider`, le filtrage budget strict, l'enrichissement `StubFlightProvider` (variation jour + codes villes `PAR`), et Flyway `V3__extend_search_logs_for_flexible_search.sql` (`search_mode`, `stay_duration_days`, `cheapest_price`) + tests unitaires & intégration | `US-F05`, `US-F06` | `M` | ✅ Mergé (`develop` / `main` `v1.0.0`) |
| **US-T10** | Ajouter le mode « Dates flexibles » dans Angular (fenêtre retour inclus + aperçu créneaux, suggestions codes villes IATA, aéroport réel, bouton « Voir toutes les offres de cette date ») + tests Vitest + **PR de jalon `develop` → `main` (`v1.0.0`)** | `US-F05`, `US-F06` | `M` | ✅ Mergé (`develop` / `main` `v1.0.0`) |

---

### EPIC-T4 — Audit Qualité, Tests E2E & Fiabilité CI *(V2 · P1 — issu de l'audit d'architecture)*

| ID | User Story technique | Objectif | Charge | Statut |
| :--- | :--- | :--- | :---: | :--- |
| **US-T11** | Mettre en place **Playwright** et écrire les tests E2E fonctionnels des parcours P1, P2 & P3 (avec fournisseur mocké en CI) | Détecter les régressions front/back | `M` | 🟡 Implémenté (`feature/epic-f3-p2` — **PR ouverte vers `develop`**) — specs P1, erreur 504, P2, P3 et retour anonyme après login |
| **US-T12** | Intégrer **SonarQube / SonarCloud** dans la CI (export couverture JaCoCo + Vitest, Quality Gate) | Suivre dette technique, bugs et couverture | `S` | 🟡 Implémenté (`feature/epic-f3-p2` — **PR ouverte vers `develop`**) — JaCoCo + Vitest/LCOV, Quality Gate ; analyse CI conditionnée à `SONAR_TOKEN` |
| **US-T13** | Ajouter **Testcontainers (PostgreSQL 18)** sur les tests d'intégration SQL critiques | Éliminer le risque de divergence H2 vs PostgreSQL 18 | `S` | 🟡 Implémenté (`feature/epic-f3-p2` — **PR ouverte vers `develop`**) — validation locale skippée sans démon Docker (`disabledWithoutDocker = true`), exécution réelle en CI `ubuntu-latest` |

---

### EPIC-T5 — Implémentation Technique de `EPIC-F3` (Historique, Auth, Alertes & Prod) *(V2 · P1)*

> **Prérequis strict :** [docs/prd/PRD-F3.md](prd/PRD-F3.md) ([UML](uml/epic-f3-pricing-auth-alerts.md)) · validation des *Window Functions* sur PostgreSQL 18 réel assurée par `US-T13` (`EPIC-T4`, `Postgres18IntegrationTest`).

| ID | User Story technique | Sert | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-T14** | Migration Flyway `V4__create_price_snapshots.sql`, capture passive (`SEARCH`), requêtes analytiques SQL (*Window Functions*), API `GET /api/v1/pricing/trends` & badge Angular *(branchement `@Scheduled` sur `saved_searches` complété en `US-T16`)* | `US-F07` | `M` | 🟡 Implémenté (`feature/epic-f3-prd-pricing-alerts`, repris dans `feature/epic-f3-p2` — **PR ouverte vers `develop`**) |
| **US-T15** | Authentification Spring Security + JWT (hachage BCrypt, rôles) + intercepteur & route guard Angular | `US-F08` | `M` | 🟡 Implémenté (`feature/epic-f3-prd-pricing-alerts`, repris dans `feature/epic-f3-p2` — **PR ouverte vers `develop`**) |
| **US-T16** | CRUD recherches favorites, tâche `@Scheduled` de surveillance & moteur de détection d'alertes sous budget (pivot *Package by Feature*) | `US-F08`, `US-F09` | `M` | 🟡 Implémenté (`feature/epic-f3-p2` — **PR ouverte vers `develop`**) |
| **US-T17** | Pipeline CD `.github/workflows/cd.yml` sur PostgreSQL managé (`prod`) + **PR `develop` → `main` (`v2.0.0`)** | Déploiement V2 | `M` | 🟡 Implémenté (`feature/epic-f3-p2` — **PR ouverte vers `develop`**) — pipeline CD + `docs/DEPLOYMENT.md` livrés ; PR `develop` → `main` `v2.0.0` à ouvrir après merge |
| **US-T21** | Historique de recherches personnel (`US-F14`) : migration Flyway `V6` (`search_logs.user_id` nullable + `cabin_class`/`max_stops` + index), capture conditionnelle sur recherche authentifiée, endpoints `GET/DELETE /api/v1/search-history`, page Angular `/history` protégée par `authGuard` + tests | `US-F14` | `M` | 🟡 Implémenté (`feature/us-t21-search-history`) |

---

### EPIC-T6 — Implémentation Technique de `EPIC-F4` & Scalabilité *(V3 / Phase 3–4 · P2)*

| ID | User Story technique | Sert | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-T18** | Refactoring en pattern **Strategy** (`TransportProvider`, `StayProvider`), connecteurs train & hébergement, algorithme de scoring prix/durée | `US-F10`→`F12` | `L` | 🟡 Implémenté (`feature/us-t18-multimodal-strategy`) |
| **US-T19** | Parallélisation multi-fournisseurs par **Virtual Threads** bornés (`Semaphore`, timeouts) + benchmark de charge | Perf. multi-fournisseurs | `M` | 🟡 Implémenté (`feature/us-t19-virtual-threads`) |
| **US-T20** | Conteneurisation complète (`Dockerfile` multi-stage), déploiement **Kubernetes** (manifests/Helm, probes `/api/v1/health`) + réévaluation NoSQL/Cache (Redis/MongoDB) sur métriques réelles | Scalabilité Ph. 3–4 | `L` | 🟡 Implémenté (`feature/us-t20-docker-k8s` — Dockerfiles + manifests `k8s/`) |

---

### EPIC-T7 — Implémentation Technique de `EPIC-F5` *(V3.1 / V4 · P1)*

| ID | User Story technique | Sert | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-T22** | Enrichir `TransportOption`/`StayEstimate` (segments, horaires, détail hôtel), tiroir détail Angular `/compare` et passerelle query params `/search` → `/compare` | `US-F15` | `M` | 🟡 Implémenté (`feature/epic-f5-details-booking-check`) |
| **US-T23** | Interface `BookingLinkBuilder` (deep-links encodés avion/train/hébergement) + boutons `Voir & réserver` | `US-F16` | `S` | 🟡 Implémenté (`feature/epic-f5-details-booking-check`) |
| **US-T24** | Endpoint `POST /api/v1/saved-searches/{id}/check` (hors transaction HTTP, cooldown `429`) + bouton « Vérifier maintenant » sur `/saved-searches` | `US-F17` | `S` | 🟡 Implémenté (`feature/epic-f5-details-booking-check`) |
| **US-T25** | Badge source de données (`DUFFEL_SANDBOX` / `STUB_DEMO`) + doc d'activation `DUFFEL_ACCESS_TOKEN` sur VM | `US-F18` | `S` | 🟡 Implémenté (`feature/epic-f5-details-booking-check`) |

---

### EPIC-T8 — Implémentation Technique de `EPIC-F6` *(V3.1 / V4 · P1)*

| ID | User Story technique | Sert | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-T26** | Refonte design system « Esprit Vacances » (`styles.scss`, palette lagon/sable/corail, typographie, cartes épurées) sur toutes les vues | `US-F19` | `M` | 🟡 Implémenté (`feature/epic-f6-vacation-ui`) |
| **US-T27** | Refonte header (`app.ts`/`app.html`/`app.scss`) avec menu `Mon compte`, masquage `Découvrir` connecté + mise à jour tests Vitest/Playwright | `US-F20` | `S` | 🟡 Implémenté (`feature/epic-f6-vacation-ui`) |

---

### EPIC-T9 — Implémentation Technique de `EPIC-F7` *(V4 · P1)*

| ID | User Story technique | Sert | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-T28** | Ajouter `TransportMode.BUS`, `BusTransportOption`, `StubBusProvider`, lien FlixBus/Omio + tests | `US-F21` | `S` | 🟡 Implémenté (`feature/epic-f7-unified-search`) |
| **US-T29** | Ajouter `StayType`/`StayTier` dans `TripCompareRequest` et `StubStayProvider` + tests | `US-F22` | `S` | 🟡 Implémenté (`feature/epic-f7-unified-search`) |
| **US-T30** | Unifier `FlightSearchPageComponent` (onglet `Avion · Train · Bus · Séjour`), supprimer l'onglet doublon, redirect `/compare` → `/search` + tests | `US-F23` | `M` | 🟡 Implémenté (`feature/epic-f7-unified-search`) |

---

### EPIC-T10 — Implémentation Technique de `EPIC-F8` *(V5 · P2)*

| ID | User Story technique | Sert | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-T31** | `NavitiaTrainAdapter` (`RestClient`, `MockRestServiceServer`), flag `TRAIN_PROVIDER_TYPE` et `priceType` (`LIVE`/`ESTIMATED`/`SANDBOX`/`DEMO`) | `US-F24` | `M` | 🟡 Implémenté (`feature/epic-f8-real-api-adapters`) |
| **US-T32** | Configuration `BUS_PROVIDER_TYPE` + `TransitousBusAdapter` (`api.transitous.org/api/v1/plan` mode `COACH,BUS`, sans clé API, `PriceType.ESTIMATED`, `MockRestServiceServer`) | `US-F25` | `S` | 🟡 Implémenté (`feature/epic-f8-places-multi-origin`) |
| **US-T33** | `StayProvider` → `List<StayOption>`, sélecteur hébergement UI & autocomplétion `PlaceSuggestion` + multi-aéroports/gares inter-villes | `US-F26` | `L` | 🟡 Implémenté (`feature/epic-f8-places-multi-origin` — `StayOption`, `GET /api/v1/places`, autocomplétion unifiée & `alternativeOrigins`) |
| **US-T36** | `TransitousTrainAdapter` (`api.transitous.org/api/v1/plan`, sans clé API, DTOs confinés, `PriceType.ESTIMATED`, `MockRestServiceServer`) + flag `TRAIN_PROVIDER_TYPE=transitous` | `US-F24` | `M` | 🟡 Implémenté (`5c560a6`) |
| **US-T37** | `OverpassStayAdapter` (`overpass-api.de`, vrais hôtels OSM, fallback `StubStayProvider`, `MockRestServiceServer`) + flag `STAY_PROVIDER_TYPE=overpass` | `US-F26` | `M` | 🟡 Implémenté (`5c560a6`) |
| **US-T38** | `TravelpayoutsFlightAdapter` (`aviasales/v3/prices_for_dates`, vrais prix cachés via `TRAVELPAYOUTS_TOKEN`, `MockRestServiceServer`) + flag `FLIGHT_PROVIDER_TYPE=travelpayouts` | `US-F29` | `M` | 🟡 Implémenté (`5c560a6` / `789ca8f`) |
| **US-T39** | `TransitousGeocoderService` (`api.transitous.org/api/v1/geocode`, cache mémoire thread-safe) branché dans `PlaceService`, `TransitousTrainAdapter`, `TransitousBusAdapter` et `OverpassStayAdapter` pour supprimer les listes/coordonnées en dur | `US-F31` | `M` | 🟡 Implémenté (`feature/epic-f8-places-multi-origin` — **PR `#29`**) |
| **US-T40** | `SerpApiFlightAdapter` (`google_flights` via `SERPAPI_KEY`, `MockRestServiceServer`) + `CompositeFlightProvider` (`FLIGHT_PROVIDER_TYPE=composite`, fallback/agrégation + déduplication) | `US-F30` | `L` | 🟡 Implémenté (`feature/epic-f8-places-multi-origin` — **PR `#29`**) |
| **US-T41** | Propagation correcte de `PriceType` (`LIVE`/`SANDBOX`/`ESTIMATED`/`DEMO`) dans `FlightTransportOption`/`FlightTransportProvider`, badge **`Date approchante`** en UI et suppression du pré-remplissage `Paris → Lisbonne` | `US-F30` | `S` | 🟡 Implémenté (`c648105`) |
| **US-T42** | `SerpApiStayAdapter` (`engine=google_hotels` via `SERPAPI_KEY`, DTOs confinés, cache mémoire TTL 30 min, `PriceType.LIVE`, fallback automatique `OverpassStayAdapter`, flag `STAY_PROVIDER_TYPE=serpapi`, tests `MockRestServiceServer`) | `US-F32` | `M` | 🟡 Implémenté (`feature/epic-f8-places-multi-origin`) |

---

### EPIC-F9 — Internationalisation & Traduction FR / EN *(V5 / Backlog · P2)*

| ID | User Story fonctionnelle | Priorité | Statut |
| :--- | :--- | :---: | :--- |
| **US-F27** | En tant que voyageur international, je veux basculer la langue de l'interface entre **Français (`fr-FR`)** et **Anglais (`en-GB`/`en-US`)** depuis le header, afin d'utiliser TripMint dans ma langue. | `P2` | 🟡 Implémenté (`feature/epic-f9-i18n-fr-en`) |
| **US-F28** | En tant que voyageur, je veux que les **dates, heures, devises et libellés** (ex. `11 janv. · 07:55 → 09:17` vs `Jan 11 · 07:55 → 09:17`) suivent automatiquement la locale choisie. | `P2` | 🟡 Implémenté (`feature/epic-f9-i18n-fr-en`) |

### EPIC-T11 — Implémentation Technique de `EPIC-F9` *(V5 / Backlog · P2)*

| ID | User Story technique | Sert | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-T34** | Mettre en place l'infrastructure i18n Angular (`@angular/localize` ou dictionnaire Signals léger) + persistance locale `localStorage` | `US-F27` | `M` | 🟡 Implémenté (`feature/epic-f9-i18n-fr-en` — `I18nService` Signals + `localStorage` + `<html lang>` + bouton `FR / EN`) |
| **US-T35** | Externaliser les libellés FR/EN et adapter `flight-format.utils.ts` (`Intl.DateTimeFormat` / `Intl.NumberFormat` pilotés par la locale active) + tests Vitest | `US-F28` | `M` | 🟡 Implémenté (`feature/epic-f9-i18n-fr-en` — lazy-loading `translations.en.ts` 14,7 kB, 105/105 Vitest ; `initial` 538 kB vs budget 500 kB) |

---

### EPIC-T12 — Implémentation Technique d'`EPIC-F10` (Aide à la décision) *(V6+)*

> **Prérequis strict :** [docs/prd/PRD-F10.md](prd/PRD-F10.md).

| ID | User Story technique | Sert | Charge | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-T43** | `TripSortMode.GREEN`, `TripMetricsEstimator` (CO₂ ADEME & porte-à-porte), enrichissement `TripCompareOptionResponse`/`TripScoringService`, sélecteur & badges UI + tests | `US-F34` | `M` | 🟡 Implémenté (`feature/epic-f10-decision-aid`) |
| **US-T44** | `price-advice.utils.ts`, `PriceTrendChartComponent` (SVG pur sans dépendance), intégration badge + tiroirs détail avion/multi-modal (cache mémoire) + tests | `US-F39` | `M` | 🟡 Implémenté (`feature/epic-f10-decision-aid`) |
| **US-T45** | `hidden-costs.utils.ts`, `HiddenCostsBarComponent`, recalcul prix réaliste + re-tri + filtrage `maxBudget` (multi-modal & vols fixes) + tests | `US-F40` | `M` | 🟡 Implémenté (`feature/epic-f10-decision-aid`) |
| **US-T46** | `multimodal-filters.utils.ts`, `MultimodalFiltersBarComponent`, chaînage filtres + coûts cachés + état vide dédié + tests | `US-F41` | `M` | 🟡 Implémenté (`feature/epic-f10-decision-aid`) |
| **US-T47** | `ics-export.utils.ts` (RFC 5545), `TripExportChecklistComponent` (export `.ics` + checklist `localStorage`), intégration tiroirs détail + tests | `US-F42` | `M` | 🟡 Implémenté (`feature/epic-f10-decision-aid`) |
| **US-T48** | `PriceAlertCreatedEvent`, `AlertWebhookProperties`, `WebhookAlertNotifier` (`AFTER_COMMIT`), `InAppAlertNotifier` (`@Primary`) + tests | `US-F37` | `M` | 🟡 Implémenté (`feature/epic-f10-wave2`) |
| **US-T49** | Flyway `V7__create_trip_boards.sql`, package `com.tripmint.board`, pages `/boards` & `/boards/shared/:token`, bouton d'ajout + tests | `US-F38` | `L` | 🟡 Implémenté (`feature/epic-f10-wave2`) |
| **US-T50** | Package `com.tripmint.discover` (Virtual Threads `Semaphore(4)`), `POST /api/v1/discover`, page `/discover` + tests | `US-F33` | `M` | 🟡 Implémenté (`feature/epic-f10-wave2`) |
| **US-T51** | `FlexibleTripCompareRequest/Slot/Response/Service`, `POST /api/v1/trips/compare/flexible`, `FlexibleCompareResultsComponent` + tests | `US-F35` | `M` | 🟡 Implémenté (`feature/epic-f10-wave2`) |
| **US-T52** | `alternativeOrigins`/`originCodes` rétrocompatibles sur vols fixes & flexibles (fan-out Virtual Threads) + champ UI & badges + tests | `US-F36` | `M` | 🟡 Implémenté (`feature/epic-f10-wave2`) |

---

### EPIC-F10 — Idées Produit & Aide à la Décision *(V6+ / Backlog · Priorité à définir)*

> **Note :** pistes fonctionnelles identifiées après lecture de `PRD-F1` → `PRD-F8`. **Priorités et PRD à définir** avant lancement de l'implémentation (workflow `EPIC → US → PRD → Code`).

| ID | User Story fonctionnelle | Issue GitHub | Priorité | Statut |
| :--- | :--- | :---: | :---: | :--- |
| **US-F33** | **Mode Découverte (« Où partir avec mon budget ? ») :** saisir départ, période/durée et budget plafond (sans destination) afin de découvrir les destinations accessibles et le mode le plus avantageux. | `#36` | `À définir` | 🟡 Implémenté (`feature/epic-f10-wave2` — `US-T50`) |
| **US-F34** | **Score éco-responsable `GREEN` (CO₂) & temps porte-à-porte :** trier selon l'empreinte CO₂ estimée et intégrer les marges aéroport vs gare centre-ville. | `#37` | `À définir` | 🟡 Implémenté (`feature/epic-f10-decision-aid` — `US-T43`) |
| **US-F35** | **Dates flexibles multi-modales :** étendre la recherche par fenêtre de dates aux modes `TRAIN` et `BUS` (extension de `PRD-F7`). | `#38` | `À définir` | 🟡 Implémenté (`feature/epic-f10-wave2` — `US-T51`) |
| **US-F36** | **Recherche multi-origines :** sélectionner 2–3 villes/aéroports de départ proches en une requête (ex. `LYS` + `GVA`, laissé hors périmètre dans `PRD-F3`). | `#39` | `À définir` | 🟡 Implémenté (`feature/epic-f10-wave2` — `US-T52`) |
| **US-F37** | **Alertes hors application (Email / Web Push) :** nouvelle implémentation de `AlertNotifier` exécutée après commit (`AFTER_COMMIT`). | `#40` | `À définir` | 🟡 Implémenté (`feature/epic-f10-wave2` — `US-T48`) |
| **US-F38** | **Partage & comparateur de scénarios (« Trip Board / Wishlist ») :** regrouper 2–3 options côte à côte avec lien public en lecture seule. | `#41` | `À définir` | 🟡 Implémenté (`feature/epic-f10-wave2` — `US-T49`) |
| **US-F39** | **Graphique d'évolution des prix 30 j & conseil « Acheter ou attendre » :** courbe min/max/moyenne/rolling 7 j dans le détail exploitant `GET /api/v1/pricing/trends`. | `#42` | `À définir` | 🟡 Implémenté (`feature/epic-f10-decision-aid` — `US-T44`) |
| **US-F40** | **Budget réaliste (« Coût total caché ») :** toggles optionnels bagage soute/cabine et transfert aéroport-centre recalculant total, tri et budget max. | `#43` | `À définir` | 🟡 Implémenté (`feature/epic-f10-decision-aid` — `US-T45`) |
| **US-F41** | **Filtres avancés multi-modaux :** plages horaires départ/arrivée, escales max, correspondance min. et annulation gratuite hébergement. | `#44` | `À définir` | 🟡 Implémenté (`feature/epic-f10-decision-aid` — `US-T46`) |
| **US-F42** | **Export calendrier (`.ics`) & checklist voyage :** export de l'itinéraire retenu avec lien partenaire et mini-checklist de préparation. | `#45` | `À définir` | 🟡 Implémenté (`feature/epic-f10-decision-aid` — `US-T47`) |

---

### EPIC-F11 — Intelligence, Multi-étapes, Collaboratif & Performance *(V7 · Planifié)*

> **Périmètre planifié ([PRD-F11.md](prd/PRD-F11.md)) :** 8 pistes priorisées en 2 vagues parallélisables. Les numéros d'issues GitHub seront renseignés après exécution de `gh issue create` (CLI non authentifiée lors de la planification).

| ID | User Story fonctionnelle | Issue GitHub | Priorité | Charge | Statut |
| :--- | :--- | :---: | :---: | :---: | :--- |
| **US-F43** | **Assistant de recherche en langage naturel :** saisir une phrase libre FR/EN pour pré-remplir automatiquement `/search` ou `/discover` (parseur déterministe + extension LLM `QueryParserStrategy`). | À créer | `P1` | `M` | ⚪ Planifié |
| **US-F44** | **Itinéraires multi-étapes (« Multi-city / Road-trip ») :** enchaîner 2 à 4 tronçons séquentiels avec budget global et export `.ics` unifié. | À créer | `P2` | `L` | ⚪ Planifié |
| **US-F45** | **Carte interactive des destinations (`/discover`) :** marqueurs colorés par prix, filtres *Train direct < 4 h* / *Soleil* et pré-remplissage `/search` au clic. | À créer | `P1` | `M` | ⚪ Planifié |
| **US-F46** | **Alertes intelligentes & résumé hebdomadaire :** règle « plus bas des 30 j », prix cible par mode (`TRAIN`/`FLIGHT`/`BUS`) et digest hebdomadaire `AFTER_COMMIT`. | À créer | `P1` | `M` | ⚪ Planifié |
| **US-F47** | **Voyage en groupe & vote sur Trip Board :** votes 👍/👎 avec pseudo sur `/boards/shared/:token` sans compte obligatoire et mise en avant de l'option gagnante. | À créer | `P1` | `M` | ⚪ Planifié |
| **US-F48** | **Budget séjour complet (activités & restauration) :** estimation journalière par destination et gamme (toggle optionnel recalculant le coût total). | À créer | `P2` | `S` | ⚪ Planifié |
| **US-F49** | **Mode PWA / Hors-ligne & performance bundle :** lazy-loading de toutes les routes (`initial < 500 kB`) et consultation hors ligne des Trip Boards, checklists et `.ics`. | À créer | `P1` | `M` | ⚪ Planifié |
| **US-F50** | **Observabilité & qualité des tarifs live :** suivi des quotas API (`SerpAPI`/`Travelpayouts`), taux cache hit, fraîcheur, fallbacks et alerte 80 % quota. | À créer | `P2` | `M` | ⚪ Planifié |

### EPIC-T13 — Implémentation Technique d'`EPIC-F11` *(V7 · Planifié)*

> **Prérequis strict :** [docs/prd/PRD-F11.md](prd/PRD-F11.md).

| ID | User Story technique | Sert | Priorité | Charge | Vague | Statut |
| :--- | :--- | :---: | :---: | :---: | :---: | :--- |
| **US-T53** | `QueryParserStrategy`, `RuleBasedQueryParser`, `POST /api/v1/search/parse`, barre d'intention UI + tests | `US-F43` | `P1` | `M` | Vague 1 | ⚪ À faire |
| **US-T54** | `MultiCityService` (max 4 tronçons, Virtual Threads), `POST /api/v1/trips/multi-city`, page `/multi-city` + export `.ics` unifié + tests | `US-F44` | `P2` | `L` | Vague 2 | ⚪ À faire |
| **US-T55** | Coordonnées/tags dans `DiscoverService`, vue carte Leaflet lazy-loaded sur `/discover` + tests | `US-F45` | `P1` | `M` | Vague 1 | ⚪ À faire |
| **US-T56** | Migration Flyway `V8__extend_saved_searches_smart_alerts.sql`, règle lowest-30d, filtre mode préféré, digest hebdomadaire `AFTER_COMMIT` + tests | `US-F46` | `P1` | `M` | Vague 2 | ⚪ À faire |
| **US-T57** | Migration Flyway `V9__create_trip_board_votes.sql`, endpoint vote public idempotent, badges vote UI + tests | `US-F47` | `P1` | `M` | Vague 1 | ⚪ À faire |
| **US-T58** | `daily-living-cost.utils.ts`, toggle coût quotidien dans `TripCompareResultsComponent` / `/discover` + tests | `US-F48` | `P2` | `S` | Vague 1 | ⚪ À faire |
| **US-T59** | Lazy-loading complet des routes Angular (`initial < 500 kB`), `manifest.webmanifest`, Service Worker PWA + vérif build | `US-F49` | `P1` | `M` | Vague 1 | ⚪ À faire |
| **US-T60** | `ProviderMetricsRegistry`, `GET /api/v1/ops/metrics` (`ADMIN`), dashboard `/ops/metrics` + tests | `US-F50` | `P2` | `M` | Vague 2 | ⚪ À faire |
