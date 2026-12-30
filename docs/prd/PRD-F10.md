# PRD-F10 — Aide à la Décision : Éco-score, Tendances 30 j, Coûts Cachés, Filtres Avancés & Export `.ics` (`EPIC-F10`)

| Champ | Valeur |
| :--- | :--- |
| **EPIC Fonctionnelle** | `EPIC-F10` — Évolutions d'aide à la décision & préparation du voyage (Jalon **V6+**) |
| **User Stories couvertes** | `US-F34` (`#37`), `US-F39` (`#42`), `US-F40` (`#43`), `US-F41` (`#44`), `US-F42` (`#45`) |
| **EPIC Technique associée** | `EPIC-T12` (`US-T43` → `US-T47`) |
| **Dépendances** | `EPIC-F3` (`GET /api/v1/pricing/trends`), `EPIC-F7`/`EPIC-F8` (`POST /api/v1/trips/compare`), `EPIC-F9` (i18n FR/EN) |
| **Statut** | 🟡 Vague 1 livrée (`feature/epic-f10-decision-aid`) · Vague 2 en cours (`feature/epic-f10-wave2`) |

---

## 1. Objectif Produit

Compléter le comparateur multi-modal et la recherche de vols avec **5 briques d'aide à la décision indépendantes, activables à la demande** (zéro régression sur les parcours existants : tous les nouveaux toggles et filtres sont **inactifs par défaut**) :

1. **Score éco-responsable `GREEN` (CO₂) & temps porte-à-porte (`US-F34`)**
2. **Graphique SVG 30 j des prix & conseil « Acheter ou attendre » (`US-F39`)**
3. **Budget réaliste (« Coût total caché » : bagages & transfert aéroport-centre) (`US-F40`)**
4. **Filtres avancés multi-modaux (horaires, escales, correspondance, annulation gratuite) (`US-F41`)**
5. **Export calendrier RFC 5545 (`.ics`) & checklist voyage interactive (`US-F42`)**

---

## 2. Spécifications Fonctionnelles & Règles Métier

### 2.1 `US-F34` — Score éco-responsable `GREEN` (CO₂) & temps porte-à-porte (`#37`)
* **Mode de tri `GREEN`** ajouté à `TripSortMode` :
  * `BALANCED(0.50, 0.30, 0.20, 0.00)`
  * `CHEAPEST(1.00, 0.00, 0.00, 0.00)`
  * `FASTEST(0.00, 1.00, 0.00, 0.00)`
  * `GREEN(0.20, 0.20, 0.10, 0.50)` *(poids prix, durée porte-à-porte, escales, CO₂)*
* **Estimation CO₂ (facteurs ADEME indicatifs, par passager, en kg CO₂e)** dans `TripMetricsEstimator` :
  * `hours = max(0.25, durationMinutes / 60.0)`
  * `FLIGHT` : `max(30.0, hours * 180.0) * (1.0 + 0.15 * max(0, stops))`
  * `TRAIN` : `max(1.0, hours * 0.9)`
  * `BUS` : `max(2.0, hours * 2.4)`
  * Multiplié par `max(1, passengers)`, arrondi à 1 décimale (`HALF_UP`).
* **Temps porte-à-porte (en minutes)** :
  * Marge aller simple ajoutée à `durationMinutes` : `FLIGHT = 150 min` (transfert + contrôles/embarquement + sortie aéroport), `TRAIN = 40 min` (gare centre-ville), `BUS = 45 min`.
  * Marge doublée (`× 2`) si `returnDate != null` (aller-retour).
* **Contrat JSON (`TripCompareOptionResponse`) :** ajout rétrocompatible de `estimatedCo2Kg` (`double`) et `doorToDoorMinutes` (`int`).
* **UI :** option `Éco-responsable (GREEN)` dans le sélecteur de tri, badge `🌿 X,X kg CO₂` (mis en valeur si `<= 20 kg`) et mention du temps porte-à-porte sur les cartes et dans le tiroir détail.

### 2.2 `US-F39` — Graphique d'évolution des prix 30 j & conseil « Acheter ou attendre » (`#42`)
* **Source de données :** réutilisation directe de `GET /api/v1/pricing/trends` (`PriceTrendResponse` : `minPrice`, `maxPrice`, `avgPrice`, `rollingAvg7d`, `points[]`, `verdict`, `sampleCount`).
* **Heuristique de conseil (`computePriceAdvice`)** :
  * `INSUFFICIENT_DATA` si `verdict === 'INSUFFICIENT_DATA'` ou `sampleCount < 3`.
  * Pente récente calculée à partir de `rollingAvg7d` (premier vs dernier point, ou `avgPrice`).
  * `BUY_NOW` si `verdict === 'GOOD_DEAL'` ou (`currentPrice <= rollingAvg7d` et pente `>= 0`).
  * `WAIT` si `verdict === 'HIGH'` ou (`currentPrice > avgPrice * 1.05` et pente `< 0`).
  * `NEUTRAL` sinon.
* **Graphique SVG pur (zéro librairie externe, responsive `viewBox="0 0 420 140"`)** :
  * Ligne pointillée horizontale `avgPrice`, courbe `minPrice` journalière, courbe `rollingAvg7d`, repères min/max et dates début/fin.
  * Dégradation propre si `< 2` points (conseil + message pédagogique sans SVG cassé).
* **Points d'intégration :**
  * Toggle « Courbe 30 j » sous la bannière `PriceTrendBadgeComponent`.
  * Tiroir détail avion (`FlightOfferDetailComponent`).
  * Tiroir détail multi-modal (`TripCompareResultsComponent`) pour les options `FLIGHT` (chargement à la demande avec cache mémoire `Map`).

### 2.3 `US-F40` — Budget réaliste : coûts cachés (`#43`)
* **Grille indicative configurable côté client** (par passager et par trajet simple, `× 2` en aller-retour) :
  * **Bagage cabine :** `FLIGHT = 25 €`, `TRAIN = 0 €`, `BUS = 0 €`.
  * **Bagage soute :** `FLIGHT = 45 €`, `TRAIN = 0 €`, `BUS = 10 €`.
  * **Transfert aéroport-centre :** `FLIGHT = 18 €`, `TRAIN = 0 €`, `BUS = 0 €`.
* **Comportement :**
  * Tous les toggles sont `false` par défaut.
  * Recalcul temps réel du prix total (`totalTripPrice + extra`), du filtrage `maxBudget` (compteur `filteredOutByRealisticBudget`) et du tri (`CHEAPEST`, `FASTEST`, `BALANCED`, `GREEN`).
  * Intégré à la fois dans `TripCompareResultsComponent` et sur les résultats vols dates fixes de `FlightSearchPageComponent`.

### 2.4 `US-F41` — Filtres avancés multi-modaux (`#44`)
* **Critères côté client (inactifs par défaut)** :
  * **Plage horaire départ** (`ALL`, `MORNING` 05:00–11:59, `AFTERNOON` 12:00–17:59, `EVENING` 18:00–04:59) sur `segments[0].departureAt`.
  * **Plage horaire arrivée** (mêmes tranches) sur le dernier segment aller (ou dernier segment en aller simple).
  * **Escales / correspondances max** (`null`, `0`, `1`, `2`).
  * **Correspondance minimale** (`null`, `30`, `60`, `90` min) — les trajets directs (`1` segment) passent toujours ; les écarts `> 12 h` entre aller et retour sont ignorés.
  * **Annulation gratuite hébergement uniquement** (filtre `stayOptions` sur `freeCancellation === true`).
* **UI :** barre repliable « Filtres avancés » avec badge du nombre de filtres actifs, bouton « Réinitialiser » et état vide dédié si tous les résultats sont filtrés.

### 2.5 `US-F42` — Export calendrier (`.ics`) & checklist voyage (`#45`)
* **Export `.ics` RFC 5545 pur TypeScript (`buildTripIcs`)** :
  * `BEGIN:VCALENDAR` (`VERSION:2.0`, `PRODID:-//TripMint//Travel Itinerary//FR`, `CALSCALE:GREGORIAN`), séparateurs CRLF `\r\n`, échappement `\`, `;`, `,`, `\n`.
  * `1 VEVENT` par segment transport (`DTSTART`/`DTEND` en UTC `YYYYMMDDTHHMMSSZ`, `SUMMARY`, `DESCRIPTION` avec lien partenaire) + `1 VEVENT` journée entière (`VALUE=DATE`) pour l'hébergement si sélectionné.
  * Téléchargement via `Blob('text/calendar;charset=utf-8')`.
* **Mini-checklist voyage interactive** :
  * 4 à 6 éléments adaptés au mode (`FLIGHT`/`TRAIN`/`BUS`), à la présence d'un hébergement, de bagages et du transfert aéroport-centre.
  * Persistance `localStorage` sous `tripmint.checklist.<tripId>` (protégée `try/catch`).
  * Compteur de progression (`X / Y prêts`).

---

## 3. Compromis & Garde-fous (KISS / YAGNI)

| Sujet | Décision |
| :--- | :--- |
| **Données CO₂ et transferts** | Facteurs indicatifs ADEME calculés sans appel externe (latence zéro, déterministe, traçable). |
| **Librairie graphique** | SVG natif réactif via Signals (`computed()`), zéro dépendance npm lourde (`chart.js` / `echarts`). |
| **Coûts cachés & filtres avancés** | Calculs 100 % côté client sur les offres déjà chargées : pas de migration BDD ni d'appel API supplémentaire. |
| **Budgets CSS Angular** | 1 composant standalone léger par brique (`price-trend-chart`, `hidden-costs-bar`, `multimodal-filters-bar`, `trip-export-checklist`) pour rester sous les seuils `anyComponentStyle`. |
| **i18n (`EPIC-F9`)** | Toutes les nouvelles clés ajoutées simultanément dans `translations.ts` (FR) et `translations.en.ts` (EN). |

---

## 4. Matrice Technique (`EPIC-T12`)

| US Tech | Sert | Contenu |
| :--- | :---: | :--- |
| **`US-T43`** | `US-F34` | `TripSortMode.GREEN`, `TripMetricsEstimator`, enrichissement `TripCompareOptionResponse`/`TripScoringService`/`TripCompareService`, badge CO₂ + temps porte-à-porte UI & tests |
| **`US-T44`** | `US-F39` | `price-advice.utils.ts`, `PriceTrendChartComponent` (SVG), intégration dans `PriceTrendBadgeComponent`, `FlightOfferDetailComponent` et `TripCompareResultsComponent` (cache mémoire) & tests |
| **`US-T45`** | `US-F40` | `hidden-costs.utils.ts`, `HiddenCostsBarComponent`, intégration multi-modal & vols dates fixes (prix réaliste, re-tri, filtrage `maxBudget`) & tests |
| **`US-T46`** | `US-F41` | `multimodal-filters.utils.ts`, `MultimodalFiltersBarComponent`, chaînage avec coûts cachés dans `TripCompareResultsComponent` & tests |
| **`US-T47`** | `US-F42` | `ics-export.utils.ts` (RFC 5545), `TripExportChecklistComponent` (export + checklist persistée), intégration dans les deux tiroirs détail & tests |

---

## 5. Vague 2 — `US-F33`, `US-F35`, `US-F36`, `US-F37`, `US-F38`

### 5.1 `US-F33` / `US-T50` — Mode Découverte « Où partir avec mon budget ? » (`#36`)
* Endpoint public `POST /api/v1/discover` (`DiscoverController` → `DiscoverService` sans `@Transactional`).
* Catalogue curaté de 10 destinations européennes majeures (`LON`, `LIS`, `BCN`, `MAD`, `ROM`, `AMS`, `BER`, `MIL`, `NCE`, `MRS`), excluant `origin` et borné à **8 destinations max** par requête.
* Parallélisation via Virtual Threads bornés (`Semaphore(4)`), appelant `TripCompareService.compare(...)` par destination.
* Conserve la meilleure option sous `maxBudget` et trie par prix croissant (ou score selon `sortBy`).
* UI Angular `/discover` : formulaire compact + grille de destinations avec lien « Explorer ce trajet » pré-remplissant `/search`.

### 5.2 `US-F35` / `US-T51` — Dates flexibles multi-modales (`#38`)
* Endpoint public `POST /api/v1/trips/compare/flexible` (`TripCompareController` → `FlexibleTripCompareService` sans `@Transactional`).
* Réutilise `FlexibleDateWindowGenerator` (max 7 créneaux) + `TripCompareService.compare(...)` par créneau.
* Tolère les échecs partiels (throw si 100 % des créneaux échouent), calcule `budgetDelta` et `matchingOptionsCount`.
* UI Angular : pills `Avion`/`Train`/`Bus`/`+ Hébergement` disponibles sur l'onglet `Dates flexibles` (avion seul par défaut), affichage via `FlexibleCompareResultsComponent` avec bouton « Voir toutes les options de cette date ».

### 5.3 `US-F36` / `US-T52` — Recherche multi-origines vols fixes & flexibles (`#39`)
* Ajout rétrocompatible de `alternativeOrigins` (normalisé 3 lettres majuscules, max 3, dédupliqué, excluant `origin` et `destination`) sur `FlightSearchRequest` et `FlexibleFlightSearchRequest`, et `originCodes` sur `SearchMeta` et `FlexibleSearchMeta`.
* `FlightSearchService` : fan-out concurrent en Virtual Threads bornés (`Semaphore(4)`) lorsque `originCodes.size() > 1`, déduplication par `id`, tri `CHEAPEST_THEN_FASTEST`, tolérance aux échecs partiels.
* `FlexibleFlightSearchService` : interroge toutes les origines par créneau et retient la meilleure offre globale (avec l'aéroport réel gagnant).
* UI Angular : champ `Autres départs` accessible aussi en vols fixes seuls et en dates flexibles, avec badges « Départs comparés » et « Départ XXX ».

### 5.4 `US-F37` / `US-T48` — Alertes hors application (`AFTER_COMMIT`, `#40`)
* `PriceAlertCreatedEvent` publié par `InAppAlertNotifier` (`@Primary`) après `priceAlertRepository.save(alert)`.
* `WebhookAlertNotifier` (`@ConditionalOnProperty("tripmint.alert.webhook.enabled", havingValue="true")`) implémente `AlertNotifier` (OCP) et écoute `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` pour garantir **zéro I/O HTTP pendant la transaction JDBC** (`ADR-05`).
* Payload JSON structuré (`channel`: `EMAIL` | `WEB_PUSH` | `WEBHOOK`), erreurs HTTP attrapées et loguées en `WARN`.

### 5.5 `US-F38` / `US-T49` — Partage & comparateur de scénarios « Trip Board / Wishlist » (`#41`)
* Migration Flyway `V7__create_trip_boards.sql` (`trip_boards` + `trip_board_items`, SQL standard H2 `MODE=PostgreSQL` + PostgreSQL 18).
* API `com.tripmint.board` : `GET/POST /api/v1/boards`, `POST/DELETE /api/v1/boards/{boardId}/items[/{itemId}]`, `DELETE /api/v1/boards/{boardId}` (isolation propriétaire, max 10 boards/user, max 6 items/board) et `GET /api/v1/boards/public/{shareToken}` (public lecture seule).
* UI Angular : `/boards` (protégé `authGuard`), `/boards/shared/:token` (public lecture seule), et bouton « Ajouter au Trip Board » dans `TripCompareResultsComponent`.

| US Tech | Sert | Contenu |
| :--- | :---: | :--- |
| **`US-T48`** | `US-F37` | `PriceAlertCreatedEvent`, `AlertWebhookProperties`, `WebhookAlertNotifier` (`AFTER_COMMIT`, `RestClient`), `InAppAlertNotifier` (`@Primary`) + tests `MockRestServiceServer` & intégration |
| **`US-T49`** | `US-F38` | Migration `V7__create_trip_boards.sql`, package `com.tripmint.board`, service/pages `/boards` & `/boards/shared/:token`, bouton d'ajout dans les résultats + tests |
| **`US-T50`** | `US-F33` | Package `com.tripmint.discover` (Virtual Threads `Semaphore(4)`), service/page `/discover` + lien nav `Explorer` + tests |
| **`US-T51`** | `US-F35` | `FlexibleTripCompareRequest/Slot/Response/Service`, endpoint `POST /api/v1/trips/compare/flexible`, `FlexibleCompareResultsComponent` + pills flexibles + tests |
| **`US-T52`** | `US-F36` | `alternativeOrigins`/`originCodes` rétrocompatibles sur vols fixes & flexibles (fan-out Virtual Threads) + champ UI & badges + tests |
