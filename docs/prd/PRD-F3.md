# PRD-F3 — Suivi des Prix, Comptes Utilisateurs, Favoris & Alertes (`EPIC-F3`)

| Champ | Valeur |
| :--- | :--- |
| **EPIC Fonctionnelle** | `EPIC-F3` — Suivre les prix, sauvegarder ses recherches & être alerté (Parcours `P3`, Jalon **V2**, Priorité `P1`) |
| **User Stories Fonctionnelles** | `US-F07`, `US-F08`, `US-F09`, `US-F13`, `US-F14` *(extension V2.1)* ([USER_STORIES.md](../USER_STORIES.md)) |
| **EPICs Techniques associées** | `EPIC-T4` (`US-T13` Testcontainers PG 18 en prérequis SQL) + `EPIC-T5` (`US-T14`, `US-T15`, `US-T16`, `US-T17`, `US-T21` *(V2.1)*) |
| **Diagrammes UML associés** | [docs/uml/epic-f3-pricing-auth-alerts.md](../uml/epic-f3-pricing-auth-alerts.md) |
| **Dépendance stricte** | V1 complète (`EPIC-F1` + `EPIC-F2` mergées dans `develop` / `v1.0.0`) |
| **Statut** | 🟡 Implémenté en V2 (`feature/epic-f3-p2`, **PR ouverte vers `develop`**) ; extension V2.1 `US-F14` spécifiée (§7) et planifiée après `v2.0.0` |

---

## 1. Contexte, Objectif & Périmètre

### Objectif produit
Faire passer TripMint d'un comparateur ponctuel (V1) à un **assistant d'achat intelligent (V2)** :
1. **Évaluer la qualité d'un prix (`US-F07`) :** indiquer immédiatement au voyageur (même sans compte) si un tarif est une **bonne affaire**, un **prix normal** ou **élevé** par rapport à l'historique récent observé sur ce trajet.
2. **Retrouver ses recherches (`US-F08`) :** permettre à un voyageur régulier de créer un compte personnel et de sauvegarder ses recherches favorites (dates fixes ou flexibles).
3. **Ne rater aucune baisse (`US-F09`) :** permettre à l'utilisateur connecté de fixer un **prix cible** sur un trajet suivi et de recevoir une **alerte in-app** dès qu'une offre passe dessous.

### Décisions de cadrage validées
| Axe | Choix retenu pour V2 | Justification (KISS / YAGNI / SOLID) |
| :--- | :--- | :--- |
| **Compte utilisateur (`US-F08`)** | **Email + mot de passe (`BCrypt`) + JWT stateless (`Access Token`)** | Couvre la cible sécurité (`TECHNICAL_TARGETS.md`) sans complexité OAuth2 / Refresh Token / SMTP de réinitialisation en V2. |
| **Notification d'alerte (`US-F09`)** | **Alertes in-app** (cloche non-lu, page *Mes alertes*, statut lu/non-lu) derrière une interface `AlertNotifier` | 100 % testable en local et CI sans dépendance email externe, tout en restant ouvert (OCP) à un futur `EmailAlertNotifier`. |
| **Alimentation historique (`US-F07`)** | **Hybride :** capture passive à chaque recherche V1 (`FIXED`/`FLEXIBLE`) **+** tâche planifiée `@Scheduled` sur les trajets suivis | L'indicateur de tendance s'enrichit dès les premières recherches utilisateurs et reste frais automatiquement pour les trajets suivis. |
| **Multi-aéroports inter-villes** | **Hors périmètre `EPIC-F3`** (reporté ultérieurement) | Garde `EPIC-F3` focalisé sur Prix / Auth / Alertes ; les métropoles (`PAR`, `LON`, `MIL`, `ROM`, `NYC`) sont déjà couvertes nativement en V1. |
| **Fiabilité SQL (`US-T13`)** | **Testcontainers (PostgreSQL 18)** introduit avant `US-T14` | Indispensable pour tester les *Window Functions* PostgreSQL sur un vrai moteur PG 18 (pas uniquement H2). |

### Dans le périmètre (`In Scope`)
* **Historisation tarifaire (`price_snapshots` — `US-F07` / `US-T14`) :**
  * Capture passive non bloquante du meilleur prix observé à chaque recherche réussie (`FIXED` et `FLEXIBLE`, uniquement si au moins 1 offre existe).
  * Requête analytique PostgreSQL utilisant des **Window Functions** (`AVG() OVER`, `MIN()/MAX() OVER`, `LAG() OVER`) calculant sur 30 jours : moyenne, min, max, moyenne glissante 7 jours, variation par rapport au relevé précédent, nombre d'échantillons et verdict (`GOOD_DEAL`, `FAIR`, `HIGH`, `INSUFFICIENT_DATA`).
  * Endpoint public `GET /api/v1/pricing/trends` utilisable sans compte sur les écrans de recherche.
* **Autocomplétion des aéroports (`US-F13`) :**
  * Endpoint public `GET /api/v1/airports?q=<query>` retournant une liste d'aéroports (`iataCode`, `name`, `cityName`, `countryCode`) via l'API Duffel (`/places/suggestions`) ou un jeu de données stub en mode local/test, sans exposer de DTO brut externe.
  * Champs départ/arrivée du formulaire Angular enrichis par une autocomplétion réactive (`debounceTime`, `switchMap`).
* **Authentification & Comptes (`US-F08` / `US-T15`) :**
  * Endpoints `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `GET /api/v1/auth/me`.
  * Spring Security stateless + JWT signé HMAC-SHA256 (`HS256`, secret externe via `JWT_SECRET`, TTL configurable par défaut 24 h), hachage `BCrypt`, réponses d'erreurs `401`/`403` normalisées au format `ApiError`.
  * Recherche de vols (`POST /api/v1/flights/search*`), santé (`/api/v1/health`) et tendances (`/api/v1/pricing/trends`) restent **100 % accessibles sans authentification**.
* **Recherches favorites & Alertes (`US-F08`, `US-F09` / `US-T16`) :**
  * CRUD complet `/api/v1/saved-searches` (supporte `FIXED` et `FLEXIBLE`, prix cible `targetPrice` optionnel, activation/désactivation, limite de **20 favoris par utilisateur**, isolation stricte par propriétaire).
  * Tâche planifiée `@Scheduled` (activable/désactivable par propriété, désactivée dans les tests par défaut) vérifiant les recherches suivies actives **hors `@Transactional` pendant les appels `FlightProvider`** (`ADR-05`), enregistrant un `price_snapshot` et déclenchant une `price_alert` (avec anti-spam 24 h) lorsque `bestPrice <= targetPrice`.
  * Endpoints in-app `/api/v1/alerts` (`GET`, `PATCH /{id}/read`, `PATCH /read-all`) + point d'extension `AlertNotifier` (`InAppAlertNotifier`).
* **Refactorisation architecturale (`ADR-01`) :** pivot vers **Package by Feature** côté back-end (`common/`, `search/`, `pricing/`, `user/`, `alert/`) lors de `EPIC-T5`.
* **Front-end Angular 22 (`US-T15`, `US-T16`) :**
  * Badge de tendance tarifaire affiché directement sur les résultats de recherche (y compris pour les visiteurs anonymes).
  * Barre de navigation (`Recherche`, `Mes favoris`, cloche `Alertes` avec compteur non-lu, `Connexion / Compte`).
  * Pages `/login`, `/register`, `/saved-searches`, `/alerts`, `AuthService` (Signals), `authInterceptor` (`HttpInterceptorFn`) et `authGuard` (`CanActivateFn`).
  * Action **« ⭐ Suivre ce trajet »** depuis un résultat de recherche (redirige vers `/login` avec retour automatique si non connecté).

### Hors périmètre (`Out of Scope`)
* OAuth2 / Social Login (Google, Apple), Refresh Tokens rotatifs, vérification d'email / mot de passe oublié par SMTP.
* Envoi d'emails réels, SMS ou notifications Web Push (prévu en extension ultérieure via `AlertNotifier`).
* Recherche multi-aéroports inter-villes (`origins: ["LYS", "GVA"]`).
* Comparaison train / hébergement et scoring multi-modal (`EPIC-F4` / V3).

---

## 2. Parcours Utilisateur `P3` & Règles Métier

### Scénario A — Évaluer un prix sans compte (`US-F07`)
1. Un voyageur lance une recherche `PAR → LIS` (dates fixes ou flexibles) et obtient un meilleur tarif à `148 €`.
2. En parallèle ou dans la foulée, le front-end interroge `GET /api/v1/pricing/trends?origin=PAR&destination=LIS&cabinClass=ECONOMY&currentPrice=148`.
3. Si au moins **3 relevés** existent sur les 30 derniers jours (ex. moyenne `175 €`), TripMint affiche un badge : **`Bonne affaire · −15 % vs moyenne 30 j (175 €)`** + mini-résumé min/max.
4. S'il y a moins de 3 relevés, l'API retourne `verdict: "INSUFFICIENT_DATA"` et l'UI affiche un libellé discret *« Historique en cours de constitution »* sans fausse promesse.

#### Règles de calcul du verdict tarifaire (`US-F07`)
| Condition | `verdict` | Signification UX |
| :--- | :---: | :--- |
| `sampleCount < 3` ou `currentPrice == null` | `INSUFFICIENT_DATA` | Pas assez d'historique sur les 30 derniers jours |
| `currentPrice <= avgPrice30d * 0.90` (`<= −10 %`) | `GOOD_DEAL` | **Bonne affaire** (badge vert) |
| `currentPrice >= avgPrice30d * 1.10` (`>= +10 %`) | `HIGH` | **Prix élevé** (badge orange) |
| Entre `−10 %` exclus et `+10 %` exclus | `FAIR` | **Prix habituel** (badge neutre) |

### Scénario B — Créer un compte & sauvegarder une recherche (`US-F08`)
1. Depuis un résultat de recherche, le voyageur clique sur **« ⭐ Suivre ce trajet »**.
2. Non connecté, il est redirigé vers `/login` (ou `/register`), crée son compte (`email` unique insensible à la casse + mot de passe `>= 8` caractères) et reçoit un JWT.
3. Il enregistre sa recherche favorite (ex. `PAR → LIS`, mode `FLEXIBLE`, fenêtre + séjour 5 j, prix cible `160 €`).
4. Sur `/saved-searches`, il retrouve ses favoris (max 20), peut les relancer en 1 clic, modifier le prix cible, mettre en pause (`active = false`) ou supprimer un favori.

### Scénario C — Détection proactive d'une baisse de prix (`US-F09`)
1. À intervalle régulier (par défaut toutes les 6 h en prod, configurable), le job `@Scheduled` (`PriceMonitoringScheduler`) récupère les recherches favorites actives ayant un `targetPrice` (ou suivies pour l'historique).
2. Il déduplique les requêtes identiques et interroge `FlightProvider` (via `CachingFlightProvider`) **hors transaction BDD**.
3. Pour chaque prix observé, il persiste un `price_snapshot` (source `SCHEDULED`).
4. Si `observedPrice <= savedSearch.targetPrice` **et** qu'aucune alerte n'a déjà été créée pour cette recherche dans les **24 dernières heures** (règle anti-spam ; ou si le nouveau prix baisse encore d'au moins `5 %` par rapport à la dernière alerte), il crée une `price_alert` (`read = false`) via `AlertNotifier`.
5. À sa connexion suivante, l'utilisateur voit un badge numérique sur la cloche **Alertes** ; sur `/alerts`, il consulte la baisse détectée, relance la recherche en 1 clic et marque l'alerte comme lue.

### Cas limites & Sécurité
* **Isolation stricte des données :** un utilisateur B qui appelle `PATCH /api/v1/saved-searches/{idDeA}`, `DELETE` ou `PATCH /api/v1/alerts/{idDeA}/read` reçoit **`404 Not Found`** (ne révèle pas l'existence de la ressource d'un autre utilisateur).
* **Échec de connexion :** email inconnu **ou** mauvais mot de passe → même réponse **`401 Unauthorized`** (`"Invalid email or password"`) pour empêcher l'énumération des comptes.
* **Email déjà utilisé à l'inscription :** **`409 Conflict`** (`"An account with this email already exists"`).
* **Quota de favoris dépassé (> 20) :** **`400 Bad Request`** (`"Maximum number of saved searches (20) reached"`).
* **Recherche expirée (`departureDate < today` ou `windowEndDate < today`) :** ignorée automatiquement par le job `@Scheduled` (et désactivée proprement) sans provoquer d'erreur fournisseur.
* **Panne fournisseur pendant le job `@Scheduled` :** loguée et ignorée pour le trajet en échec afin de ne pas interrompre le traitement des autres favoris ; aucun snapshot corrompu n'est inséré.

---

## 3. Contrats API REST (`/api/v1/*`)

### Matrice d'accès (Spring Security)
| Endpoint | Accès |
| :--- | :---: |
| `GET /api/v1/health` | Public |
| `POST /api/v1/flights/search`, `POST /api/v1/flights/search/flexible` | Public |
| `GET /api/v1/pricing/trends` | Public |
| `POST /api/v1/auth/register`, `POST /api/v1/auth/login` | Public |
| `GET /api/v1/auth/me` | Authentifié (`Bearer JWT`) |
| `/api/v1/saved-searches/**`, `/api/v1/alerts/**` | Authentifié (`Bearer JWT`) |
| `/api/v1/search-history/**` *(extension V2.1 — `US-F14`)* | Authentifié (`Bearer JWT`) |
| `/h2-console/**` | Profil `local` uniquement |

### 3.1 Authentification (`/api/v1/auth`)

#### `POST /api/v1/auth/register` → `201 Created`
```json
// Requête
{
  "email": "alice@tripmint.dev",
  "password": "StrongPassword123",
  "displayName": "Alice"
}
```
```json
// Réponse 201 Created (même structure que /login)
{
  "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
  "tokenType": "Bearer",
  "expiresAt": "2026-12-11T10:00:00Z",
  "user": {
    "id": 1,
    "email": "alice@tripmint.dev",
    "displayName": "Alice",
    "role": "USER"
  }
}
```

#### `POST /api/v1/auth/login` → `200 OK`
```json
// Requête
{
  "email": "alice@tripmint.dev",
  "password": "StrongPassword123"
}
```
Retourne le même `AuthResponse` JSON (ou `401 Unauthorized` en cas d'échec).

#### `GET /api/v1/auth/me` → `200 OK`
Retourne `UserProfileResponse` (`id`, `email`, `displayName`, `role`, `createdAt`).

### 3.2 Tendances tarifaires (`/api/v1/pricing/trends`)

#### `GET /api/v1/pricing/trends?origin=PAR&destination=LIS&cabinClass=ECONOMY&currentPrice=148.00` → `200 OK`
```json
{
  "origin": "PAR",
  "destination": "LIS",
  "cabinClass": "ECONOMY",
  "currency": "EUR",
  "windowDays": 30,
  "sampleCount": 14,
  "avgPrice": 175.40,
  "minPrice": 142.00,
  "maxPrice": 219.50,
  "rollingAvg7d": 168.20,
  "currentPrice": 148.00,
  "deltaFromAvg": -27.40,
  "deltaPercent": -15.6,
  "verdict": "GOOD_DEAL",
  "points": [
    {
      "date": "2026-12-08",
      "minPrice": 170.00,
      "rollingAvg7d": 174.10,
      "deltaFromPrevious": -4.50
    },
    {
      "date": "2026-12-09",
      "minPrice": 156.63,
      "rollingAvg7d": 168.20,
      "deltaFromPrevious": -13.37
    }
  ]
}
```

### 3.3 Recherches favorites (`/api/v1/saved-searches`)

#### `POST /api/v1/saved-searches` → `201 Created`
```json
{
  "label": "Lisbonne printemps",
  "searchMode": "FLEXIBLE",
  "origin": "PAR",
  "destination": "LIS",
  "departureDate": null,
  "returnDate": null,
  "windowStartDate": "2027-03-10",
  "windowEndDate": "2027-03-20",
  "stayDurationDays": 5,
  "passengers": 1,
  "cabinClass": "ECONOMY",
  "maxStops": 1,
  "targetPrice": 160.00
}
```
Validation cross-field réutilisant les mêmes règles que V1 (`FIXED` exige `departureDate` ; `FLEXIBLE` exige `windowStartDate`/`windowEndDate` avec `1 <= slotCount <= 7`).

* `GET /api/v1/saved-searches` → `200 OK` : liste triée par `createdAt DESC`, enrichie de `lastCheckedPrice`, `lastCheckedAt` et `unreadAlertsCount`.
* `PATCH /api/v1/saved-searches/{id}` → `200 OK` : mise à jour partielle (`label`, `targetPrice`, `active`).
* `DELETE /api/v1/saved-searches/{id}` → `204 No Content` (cascade propre sur `price_alerts`).

### 3.4 Alertes in-app (`/api/v1/alerts`)

#### `GET /api/v1/alerts?unreadOnly=false` → `200 OK`
```json
{
  "unreadCount": 1,
  "alerts": [
    {
      "id": 42,
      "savedSearchId": 7,
      "savedSearchLabel": "Lisbonne printemps",
      "origin": "PAR",
      "destination": "LIS",
      "departureDate": "2027-03-12",
      "returnDate": "2027-03-17",
      "targetPrice": 160.00,
      "observedPrice": 148.50,
      "currency": "EUR",
      "airlineName": "TAP Air Portugal",
      "read": false,
      "triggeredAt": "2026-12-10T06:00:12Z"
    }
  ]
}
```
* `PATCH /api/v1/alerts/{id}/read` → `200 OK`
* `PATCH /api/v1/alerts/read-all` → `204 No Content`

---

## 4. Architecture Back-end, SQL Avancé & Transactions

### 4.1 Pivot vers *Package by Feature* (`ADR-01` → `EPIC-T5`)
À partir de `EPIC-T5`, le package `com.tripmint` bascule proprement en modules métier cohérents (monolithe modulaire léger, sans Spring Modulith) :

```text
com.tripmint/
├── common/        # ClockConfig, GlobalExceptionHandler, ApiError, HealthController, SecurityConfig
├── search/        # FlightSearch*, FlexibleFlightSearch*, FlightProvider, CachingFlightProvider, duffel/, SearchLog*
├── pricing/       # PriceSnapshot, PriceSnapshotRepository (Window Functions), PriceTrendService, PricingController
├── user/          # AppUser, UserRepository, JwtService, JwtAuthenticationFilter, AuthService, AuthController
└── alert/         # SavedSearch*, PriceAlert*, AlertNotifier, InAppAlertNotifier, PriceMonitoringScheduler, AlertController
```

> **Discipline de migration :** effectuer le refactoring de packages dans un commit dédié *avant* ou *au début* de `US-T16`, avec tous les tests au vert avant/après, afin de garder les diffs lisibles.

### 4.2 Migrations Flyway (`V4` et `V5`)
Toutes les migrations restent en SQL standard (compatible PostgreSQL 18, validé par **Testcontainers PG 18** dès `US-T13` et `ddl-auto=validate`) :

* **`V4__create_price_snapshots.sql` (`US-T14`) :**
  * Table `price_snapshots` : `id BIGSERIAL PRIMARY KEY`, `origin VARCHAR(3) NOT NULL`, `destination VARCHAR(3) NOT NULL`, `departure_date DATE NOT NULL`, `return_date DATE`, `cabin_class VARCHAR(20) NOT NULL`, `price NUMERIC(10, 2) NOT NULL`, `currency VARCHAR(3) NOT NULL DEFAULT 'EUR'`, `provider VARCHAR(32) NOT NULL`, `source VARCHAR(16) NOT NULL` (`SEARCH` | `SCHEDULED`), `recorded_at TIMESTAMP WITH TIME ZONE NOT NULL`.
  * Index composite `idx_price_snapshots_route_date ON price_snapshots (origin, destination, cabin_class, recorded_at DESC)`.
* **`V5__create_users_saved_searches_and_alerts.sql` (`US-T15` / `US-T16`) :**
  * Table `users` : `id BIGSERIAL PRIMARY KEY`, `email VARCHAR(255) NOT NULL UNIQUE`, `password_hash VARCHAR(255) NOT NULL`, `display_name VARCHAR(80) NOT NULL`, `role VARCHAR(20) NOT NULL DEFAULT 'USER'`, `created_at TIMESTAMP WITH TIME ZONE NOT NULL`.
  * Table `saved_searches` : `id BIGSERIAL PRIMARY KEY`, `user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE`, `label VARCHAR(100) NOT NULL`, `search_mode VARCHAR(16) NOT NULL`, `origin VARCHAR(3) NOT NULL`, `destination VARCHAR(3) NOT NULL`, `departure_date DATE`, `return_date DATE`, `window_start_date DATE`, `window_end_date DATE`, `stay_duration_days INTEGER`, `passengers INTEGER NOT NULL DEFAULT 1`, `cabin_class VARCHAR(20) NOT NULL DEFAULT 'ECONOMY'`, `max_stops INTEGER`, `target_price NUMERIC(10, 2)`, `active BOOLEAN NOT NULL DEFAULT TRUE`, `last_checked_price NUMERIC(10, 2)`, `last_checked_at TIMESTAMP WITH TIME ZONE`, `created_at TIMESTAMP WITH TIME ZONE NOT NULL`.
  * Table `price_alerts` : `id BIGSERIAL PRIMARY KEY`, `user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE`, `saved_search_id BIGINT NOT NULL REFERENCES saved_searches(id) ON DELETE CASCADE`, `departure_date DATE NOT NULL`, `return_date DATE`, `target_price NUMERIC(10, 2) NOT NULL`, `observed_price NUMERIC(10, 2) NOT NULL`, `currency VARCHAR(3) NOT NULL DEFAULT 'EUR'`, `airline_name VARCHAR(100)`, `is_read BOOLEAN NOT NULL DEFAULT FALSE`, `triggered_at TIMESTAMP WITH TIME ZONE NOT NULL`.
  * Index : `idx_saved_searches_user_active (user_id, active)` et `idx_price_alerts_user_unread (user_id, is_read, triggered_at DESC)`.

### 4.3 Requête SQL Avancée — *Window Functions* PostgreSQL (`US-T14`)
Requête native PostgreSQL exécutée sur `price_snapshots` (validée via **Testcontainers PostgreSQL 18**) :

```sql
WITH daily_best AS (
    SELECT
        CAST(recorded_at AS DATE) AS snapshot_date,
        MIN(price) AS daily_min_price
    FROM price_snapshots
    WHERE origin = :origin
      AND destination = :destination
      AND cabin_class = :cabinClass
      AND recorded_at >= :since
    GROUP BY CAST(recorded_at AS DATE)
)
SELECT
    snapshot_date,
    daily_min_price,
    ROUND(AVG(daily_min_price) OVER (
        ORDER BY snapshot_date
        ROWS BETWEEN 6 PRECEDING AND CURRENT ROW
    ), 2) AS rolling_avg_7d,
    daily_min_price - LAG(daily_min_price) OVER (
        ORDER BY snapshot_date
    ) AS delta_from_previous,
    ROUND(AVG(daily_min_price) OVER (), 2) AS avg_30d,
    MIN(daily_min_price) OVER () AS min_30d,
    MAX(daily_min_price) OVER () AS max_30d,
    COUNT(*) OVER () AS sample_count
FROM daily_best
ORDER BY snapshot_date ASC;
```

> **Pourquoi des *Window Functions* plutôt qu'un calcul en mémoire Java ?**
> Agrégation et fenêtrage glissant directement dans PostgreSQL sur l'index composite `(origin, destination, cabin_class, recorded_at DESC)` : transfère au maximum 30 lignes au lieu de milliers de snapshots bruts, et couvre exactement la cible SQL avancé de [`TECHNICAL_TARGETS.md`](../TECHNICAL_TARGETS.md).

### 4.4 Frontières Transactionnelles (`ADR-05`) & Résilience `@Scheduled`
* **Capture passive (`SEARCH`) :** appelée en fin de `FlightSearchService` / `FlexibleFlightSearchService` dans une transaction courte dédiée (`PriceSnapshotService.recordSnapshot`), attrapée et loguée sans jamais faire échouer la recherche utilisateur.
* **Tâche planifiée (`PriceMonitoringScheduler`) :**
  1. Méthode sans `@Transactional` !
  2. Étape 1 : `@Transactional(readOnly = true)` lit les `saved_searches` actives non expirées (lot borné, ex. `50` max par cycle).
  3. Étape 2 : appels `FlightProvider` / `FlexibleFlightSearchService` **strictement hors transaction** (aucune connexion `HikariCP` immobilisée).
  4. Étape 3 : pour chaque favori évalué avec succès, appel d'une méthode dédiée `@Transactional` (`AlertEvaluationService.recordCheckAndNotify(...)`) qui insère le `price_snapshot`, met à jour `last_checked_price` / `last_checked_at`, vérifie l'anti-spam 24 h et crée la `price_alert` de manière atomique.
* **Prévention N+1 :** requêtes JPQL avec `JOIN FETCH` ou projections DTO dédiées sur `GET /api/v1/saved-searches` et `GET /api/v1/alerts` (`open-in-view: false` maintenu).

### 4.5 Configuration & Secrets (`.env.example`)
Nouvelles variables d'environnement à documenter dans `.env.example` (avec valeurs sûres par défaut uniquement pour le profil `local` / tests) :
* `JWT_SECRET` (clé HMAC Base64 `>= 32` octets, obligatoire en profil `prod`)
* `JWT_EXPIRATION_SECONDS` (défaut `86400` = 24 h)
* `ALERT_SCHEDULER_ENABLED` (`true` en local/prod, `false` en tests)
* `ALERT_SCHEDULER_CRON` (défaut `0 0 */6 * * *` — toutes les 6 h)

---

## 5. UX Front-end Angular 22 (Standalone, Zoneless & Signals)

* **Header applicatif (`app.html`) :** navigation minimaliste vers `/search` (défaut), `/saved-searches`, `/alerts` (avec pastille `unreadCount()` réactive), et bouton `Connexion` / menu `displayName` + `Déconnexion`.
* **Badge de tendance tarifaire (`PriceTrendBadgeComponent`) :** composant standalone fin affiché sur la barre de résumé des résultats fixes et flexibles (`Bonne affaire`, `Prix habituel`, `Prix élevé` ou discret si `INSUFFICIENT_DATA`).
* **Sécurité Angular :**
  * `AuthService` (`providedIn: 'root'`) stockant le token JWT et exposant `currentUser = signal<UserProfile | null>(null)` + `isAuthenticated = computed(...)`.
  * `authInterceptor: HttpInterceptorFn` ajoutant `Authorization: Bearer <token>` sur les requêtes `/api/v1/*` et déconnectant proprement sur `401 Unauthorized` (hors `/auth/login`).
  * `authGuard: CanActivateFn` protégeant `/saved-searches` et `/alerts` (redirection vers `/login?returnUrl=...`).
* **Pages dédiées :**
  * `LoginPageComponent` & `RegisterPageComponent` (Reactive Forms typés, affichage erreurs `400`/`401`/`409`).
  * `SavedSearchesPageComponent` (liste des favoris, édition du prix cible, toggle actif/pause, bouton **Relancer** qui pré-remplit la page de recherche, suppression).
  * `AlertsPageComponent` (liste des baisses détectées, marquage lu / tout marquer lu, lien direct vers la recherche).

---

## 6. Stratégie de Tests & Plan d'Implémentation V2

### Ordre d'exécution recommandé
1. **`US-T13` (`EPIC-T4`) — Testcontainers PostgreSQL 18 :** socle de test d'intégration sur un vrai conteneur `postgres:18-alpine` (prérequis immédiat des *Window Functions*).
2. **`US-T14` (`EPIC-T5`) — `price_snapshots` + *Window Functions* + Badge tendance (`US-F07`) :** Flyway `V4`, capture passive, `GET /api/v1/pricing/trends`, tests Testcontainers PG 18 + UI badge.
3. **`US-T15` (`EPIC-T5`) — Spring Security + JWT + Auth Angular (`US-F08` socle) :** Flyway `V5` (`users`), `/api/v1/auth/*`, `AuthService`, `authInterceptor`, `authGuard`, pages Login/Register.
4. **`US-T16` (`EPIC-T5`) — Pivot *Package by Feature*, Favoris CRUD, `@Scheduled` & Alertes (`US-F08`, `US-F09`) :** `saved_searches`, `price_alerts`, `AlertNotifier`, `PriceMonitoringScheduler`, pages Angular Favoris & Alertes.
5. **`US-T11` & `US-T12` (`EPIC-T4`) — Playwright E2E (P1, P2, P3) + SonarCloud / JaCoCo.**
6. **`US-T17` (`EPIC-T5`) — Pipeline CD PostgreSQL managé + PR de jalon `develop` → `main` (`v2.0.0`).**

### Matrice de tests exigée
| Couche | Scénarios obligatoires |
| :--- | :--- |
| **Unitaires Back-end** | Calcul des verdicts (`GOOD_DEAL` à −10 %, `HIGH` à +10 %, `FAIR`, `< 3` échantillons), génération/validation/expiration JWT (`Clock` injecté), règle anti-spam 24 h d'alerte, déduplication des favoris dans le scheduler |
| **Intégration HTTP (`@WebMvcTest`)** | Endpoints publics accessibles sans token, `/saved-searches` & `/alerts` renvoient `401` sans token (`ApiError`), inscription `201` / doublon `409`, login invalide `401`, validation `@Valid` `400` |
| **Intégration SQL (`Testcontainers` PostgreSQL 18)** | Exécution Flyway `V1` → `V5` + `ddl-auto=validate`, requête **Window Functions** (`rolling_avg_7d`, `LAG`, `avg_30d`, `min/max`), isolation propriétaire (`404` sur ressource d'un autre user), rollback transactionnel en cas d'exception |
| **Tests Front-end (Vitest)** | `authInterceptor` (injection Bearer + reset sur `401`), `authGuard` (redirection `/login?returnUrl=...`), `PriceTrendBadgeComponent`, formulaires Login/Register, CRUD favoris & marquage lu des alertes |
| **E2E (Playwright — `US-T11`)** | Parcours P1 (dates fixes), P2 (dates flexibles) et P3 (inscription → favori → alerte) avec fournisseur mocké en CI |

---

## 7. Extension V2.1 — Historique des recherches utilisateur (`US-F14`)

> **Statut :** spécifié **après la release `v2.0.0`** pour ne pas élargir le périmètre de la PR `feature/epic-f3-p2`. Rattaché à `EPIC-F3` (compte & assistant d'achat) et `EPIC-T5` (`US-T21`), car il réutilise l'authentification JWT, la table `users` et la journalisation `search_logs` existantes.

### 7.1 Objectif produit & décisions de cadrage
Permettre à un **utilisateur authentifié** de retrouver ses **recherches récentes** (dates fixes et flexibles), même celles qu'il n'a pas sauvegardées en favori, et de relancer une recherche en un clic. L'historique complète les favoris (`US-F08`) : les favoris sont une sélection intentionnelle et suivie, l'historique une trace automatique et éphémère.

| Axe | Choix retenu pour V2.1 | Justification (KISS / YAGNI / RGPD) |
| :--- | :--- | :--- |
| **Utilisateurs concernés** | **Utilisateurs authentifiés uniquement** (JWT Bearer valide) | Les recherches anonymes restent uniquement dans `search_logs` sans lien utilisateur (analytics) ; pas de consentement/cookie à gérer. |
| **Stockage** | Réutiliser la table **`search_logs`** avec ajout d'une colonne `user_id` nullable (`ON DELETE CASCADE`) + colonnes de critères manquantes | DRY : la capture passive existe déjà pour `FIXED` et `FLEXIBLE`, hors appel HTTP, avec résilience si la journalisation échoue. |
| **Captures** | Toute recherche **valide et traitée avec succès** (`200 OK`, y compris 0 résultat) lance avec un JWT valide ; **pas** de capture sur `400`/`401`/`502`/`504` | Évite de polluer l'historique avec des erreurs ou des tentatives invalides. |
| **Rétention** | **50 dernières recherches par utilisateur** (les plus anciennes sont élaguées à l'insertion) | Stockage borné sans tâche de purge dédiée ; permet aussi « Effacer mon historique » et suit la suppression du compte en cascade. |
| **Confidentialité** | Isolation stricte par propriétaire (`404` sur l'historique/entrée d'un autre utilisateur), suppression unitaire ou globale possible | Même contrat que `saved-searches` / `alerts` (`PRD-F3` §2) ; aucune fuite par énumération d'ID. |

### 7.2 Scénario utilisateur
1. Connecté, l'utilisateur lance une recherche fixe ou flexible ; la recherche réussie est enregistrée avec son `user_id` sans impact sur la latence ni sur le résultat en cas d'échec de journalisation.
2. Depuis la navigation, il ouvre **`/history`** (protégée par `authGuard`) : liste triée par **`searchedAt DESC`** avec mode, origine → destination, dates/fenêtre/séjour, passagers, budget max, meilleur prix observé et nombre de résultats.
3. Il clique sur **« Relancer »** : les critères sont pré-remplis dans le formulaire de recherche existant (mêmes query params que la relance d'un favori), avec possibilité de modifier avant de soumettre.
4. Il peut **supprimer une entrée** (`DELETE /api/v1/search-history/{id}`) ou **effacer tout son historique** (`DELETE /api/v1/search-history`).

### 7.3 Contrats API REST (extension)

#### `GET /api/v1/search-history` → `200 OK` *(authentifié)*
```json
{
  "entries": [
    {
      "id": 128,
      "searchMode": "FIXED",
      "origin": "CDG",
      "destination": "LIS",
      "departureDate": "2027-04-02",
      "returnDate": "2027-04-09",
      "windowStartDate": null,
      "windowEndDate": null,
      "stayDurationDays": null,
      "passengers": 1,
      "cabinClass": "ECONOMY",
      "maxStops": null,
      "maxBudget": 250.00,
      "cheapestPrice": 148.50,
      "resultsCount": 12,
      "searchedAt": "2026-12-17T10:15:30Z"
    }
  ]
}
```
* Pour `FIXED` : `departureDate`/`returnDate` renseignées, champs de fenêtre `null`.
* Pour `FLEXIBLE` : `windowStartDate`/`windowEndDate` et `stayDurationDays` renseignés, `departureDate`/`returnDate` `null`.
* Liste bornée aux **50 dernières entrées** de l'utilisateur connecté, triées par `searchedAt DESC`.

#### `DELETE /api/v1/search-history/{id}` → `204 No Content` *(authentifié)*
* Entrée inconnue ou appartenant à un autre utilisateur → **`404 Not Found`** (`ApiError`).

#### `DELETE /api/v1/search-history` → `204 No Content` *(authentifié)*
* Efface toutes les entrées de l'utilisateur connecté.

### 7.4 Back-end, migration Flyway `V6` & Front-end
* **Migration `V6__extend_search_logs_for_user_history.sql` (`US-T21`) :**
  * `ALTER TABLE search_logs ADD COLUMN user_id BIGINT REFERENCES users(id) ON DELETE CASCADE;`
  * `ALTER TABLE search_logs ADD COLUMN cabin_class VARCHAR(20) NOT NULL DEFAULT 'ECONOMY';`
  * `ALTER TABLE search_logs ADD COLUMN max_stops INTEGER;`
  * Index `idx_search_logs_user_created (user_id, created_at DESC)` pour la lecture paginée/bornée de l'historique.
  * Les lignes existantes restent avec `user_id = NULL` (historique anonyme analytics inchangé).
* **Capture :** `SearchLogService` reçoit `userId` optionnel depuis le `SecurityContext` (le filtre `JwtAuthenticationFilter` authentifie déjà les endpoints publics de recherche lorsqu'un Bearer est présent) et persiste les nouveaux champs dans sa transaction courte existante ; toute erreur de journalisation reste attrapée et loguée sans faire échouer la recherche (`ADR-05`).
* **Package by Feature :** `SearchHistoryController` / `SearchHistoryService` dans `search/` (la table `search_logs` appartient déjà à ce domaine), requêtes dérivées `findTop50ByUserIdOrderByCreatedAtDesc(...)` et suppression contrôlée par `userId`.
* **Front-end Angular 22 :** `SearchHistoryService` (`providedIn: 'root'`), route `/history` protégée par `authGuard` et lien dans le header, page `HistoryPageComponent` (liste, états vide/erreur, boutons Relancer / Supprimer / Tout effacer avec confirmation), réutilisation de `buildSearchQueryParams` pour préremplir la recherche.

### 7.5 Matrice de tests exigée (`US-T21`)
| Couche | Scénarios obligatoires |
| :--- | :--- |
| **Unitaires Back-end** | Capture avec `userId` pour `FIXED` et `FLEXIBLE` (y compris 0 résultat), non-capture sur erreur fournisseur/validation, élagage au-delà de 50 entrées, résilience si l'écriture d'historique échoue |
| **Intégration HTTP (`@WebMvcTest` / MockMvc)** | `401` sans token sur `/api/v1/search-history/**`, `200` avec seulement les entrées de l'utilisateur connecté, `404` suppression d'une entrée d'un autre utilisateur, `204` suppression unitaire et globale |
| **Intégration SQL (Testcontainers PostgreSQL 18)** | Flyway `V1` → `V6` + `ddl-auto=validate`, `user_id` nullable conservé pour les recherches anonymes, cascade à la suppression de `users`, index `(user_id, created_at DESC)` utilisé |
| **Tests Front-end (Vitest)** | `SearchHistoryService` (URLs + mapping), `HistoryPageComponent` (états chargement/vide/erreur, Relancer avec query params, suppression confirmée), `authGuard` sur `/history` |
| **E2E (Playwright — extension `US-T11`)** | Parcours connecté : recherche → `/history` → Relancer pré-rempli → suppression, et vérification qu'une recherche anonyme n'apparaît pas dans `/history` |
