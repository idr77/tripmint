# Diagrammes UML — `EPIC-F3` (Tendances tarifaires, Comptes JWT, Favoris & Alertes)

Ce document complète [PRD-F3.md](../prd/PRD-F3.md) avec les diagrammes de séquence, l'architecture cible *Package by Feature*, le diagramme de classes et le modèle de données **V2** (`Flyway V4` & `V5`).

---

## 1. Séquence — Authentification JWT & Recherche publique avec Tendance (`US-F07`, `US-F08`)

```mermaid
sequenceDiagram
    actor User as Voyageur
    participant UI as Angular 22 (Signals + authInterceptor)
    participant Sec as JwtAuthenticationFilter
    participant Auth as AuthController / AuthService
    participant Search as FlightSearchService
    participant Pricing as PriceTrendService / SnapshotRepo
    participant DB as PostgreSQL 18

    Note over User,DB: 1. Recherche publique + tendance tarifaire (sans compte requis)
    User->>UI: Recherche PAR -> LIS (fixe ou flexible)
    UI->>Search: POST /api/v1/flights/search (ou /flexible)
    Search->>Pricing: recordSnapshot(route, cheapestPrice, SEARCH) [court @Transactional]
    Pricing->>DB: INSERT INTO price_snapshots (...)
    Search-->>UI: 200 OK (offres / créneaux)
    UI->>Pricing: GET /api/v1/pricing/trends?origin=PAR&destination=LIS&currentPrice=148
    Pricing->>DB: SELECT ... AVG/MIN/MAX/LAG OVER (...) [Window Functions]
    DB-->>Pricing: stats 30j + série glissante 7j
    Pricing-->>UI: 200 OK (verdict: GOOD_DEAL, -15.6%)
    UI-->>User: Affiche offres + badge "Bonne affaire"

    Note over User,DB: 2. Création de compte & sauvegarde en favori
    User->>UI: Clique "Suivre ce trajet" -> /register
    UI->>Auth: POST /api/v1/auth/register
    Auth->>DB: INSERT INTO users (email, bcrypt_hash, role)
    Auth-->>UI: 201 Created (JWT Bearer + UserProfile)
    UI->>Sec: POST /api/v1/saved-searches (Authorization: Bearer <jwt>)
    Sec->>Sec: Vérifie signature HS256 & expiration (Clock)
    Sec->>DB: INSERT INTO saved_searches (user_id, criteria, target_price)
    Sec-->>UI: 201 Created (SavedSearchResponse)
```

---

## 2. Séquence — Tâche planifiée `@Scheduled` & Détection d'Alerte (`US-F09`)

Respect strict d'`ADR-05` : **aucune transaction BDD ouverte pendant les appels HTTP fournisseur**.

```mermaid
sequenceDiagram
    participant Cron as PriceMonitoringScheduler (@Scheduled, SANS @Transactional)
    participant SavedRepo as SavedSearchRepository
    participant Cache as CachingFlightProvider (Decorator)
    participant Provider as Duffel / StubFlightProvider
    participant Eval as AlertEvaluationService (@Transactional)
    participant Notifier as InAppAlertNotifier (AlertNotifier)
    participant DB as PostgreSQL 18

    Cron->>SavedRepo: findActiveNonExpiredBatch(today, limit=50) [@Transactional(readOnly=true)]
    SavedRepo->>DB: SELECT * FROM saved_searches WHERE active = true ...
    DB-->>Cron: Liste des trajets suivis

    loop Pour chaque groupe de critères dédupliqué (HORS @Transactional)
        Cron->>Cache: searchFlights(criteria)
        alt Cache HIT
            Cache-->>Cron: Offres en mémoire
        else Cache MISS
            Cache->>Provider: Appel HTTP externe
            Provider-->>Cache: Offres triées
            Cache-->>Cron: Offres (mises en cache)
        end
    end

    loop Pour chaque recherche suivie évaluée avec succès
        Cron->>Eval: recordCheckAndEvaluate(savedSearchId, bestOffer)
        activate Eval
        Eval->>DB: INSERT INTO price_snapshots (..., source='SCHEDULED')
        Eval->>DB: UPDATE saved_searches SET last_checked_price, last_checked_at
        alt bestOffer.price <= savedSearch.targetPrice ET anti-spam 24h OK
            Eval->>Notifier: notify(savedSearch, bestOffer)
            Notifier->>DB: INSERT INTO price_alerts (is_read=false, ...)
        end
        deactivate Eval
    end
```

---

## 3. Architecture Cible V2 — Pivot *Package by Feature* & Classes Clés

```mermaid
classDiagram
    direction LR

    namespace common {
        class GlobalExceptionHandler
        class ApiError
        class SecurityConfig
    }

    namespace user {
        class AppUser {
            +Long id
            +String email
            +String passwordHash
            +String displayName
            +UserRole role
        }
        class JwtService {
            +generateToken(AppUser) String
            +extractEmail(String) String
            +isValid(String) boolean
        }
        class AuthService {
            +register(RegisterRequest) AuthResponse
            +login(LoginRequest) AuthResponse
        }
    }

    namespace pricing {
        class PriceSnapshot {
            +Long id
            +String origin
            +String destination
            +BigDecimal price
            +SnapshotSource source
            +Instant recordedAt
        }
        class PriceTrendService {
            +recordSnapshot(...)
            +getTrend(origin, dest, cabin, currentPrice) PriceTrendResponse
        }
    }

    namespace alert {
        class SavedSearch {
            +Long id
            +Long userId
            +SearchMode searchMode
            +BigDecimal targetPrice
            +boolean active
        }
        class PriceAlert {
            +Long id
            +Long userId
            +Long savedSearchId
            +BigDecimal targetPrice
            +BigDecimal observedPrice
            +boolean read
        }
        class AlertNotifier {
            <<interface>>
            +notify(SavedSearch, FlightOffer) PriceAlert
        }
        class InAppAlertNotifier {
            +notify(SavedSearch, FlightOffer) PriceAlert
        }
        class PriceMonitoringScheduler {
            +checkActiveSavedSearches()
        }
    }

    AuthService --> JwtService
    AuthService --> AppUser
    InAppAlertNotifier ..|> AlertNotifier
    PriceMonitoringScheduler --> SavedSearch
    PriceMonitoringScheduler --> PriceTrendService
    PriceMonitoringScheduler --> AlertNotifier
    InAppAlertNotifier --> PriceAlert
```

---

## 4. Modèle Entité-Relation (`Flyway V1` → `V5`)

```mermaid
erDiagram
    USERS {
        BIGSERIAL id PK
        VARCHAR_255 email UK "NOT NULL (normalisé minuscules)"
        VARCHAR_255 password_hash "BCrypt NOT NULL"
        VARCHAR_80 display_name "NOT NULL"
        VARCHAR_20 role "USER (NOT NULL)"
        TIMESTAMPTZ created_at "NOT NULL"
    }

    SAVED_SEARCHES {
        BIGSERIAL id PK
        BIGINT user_id FK "ON DELETE CASCADE"
        VARCHAR_100 label "NOT NULL"
        VARCHAR_16 search_mode "FIXED | FLEXIBLE"
        VARCHAR_3 origin "NOT NULL"
        VARCHAR_3 destination "NOT NULL"
        DATE departure_date "Mode FIXED"
        DATE return_date "Optionnel"
        DATE window_start_date "Mode FLEXIBLE"
        DATE window_end_date "Mode FLEXIBLE (retour inclus)"
        INTEGER stay_duration_days "Mode FLEXIBLE (optionnel)"
        INTEGER passengers "1..9"
        VARCHAR_20 cabin_class "ECONOMY..."
        INTEGER max_stops "Optionnel"
        NUMERIC_10_2 target_price "Optionnel (active alerte)"
        BOOLEAN active "DEFAULT TRUE"
        NUMERIC_10_2 last_checked_price "Optionnel"
        TIMESTAMPTZ last_checked_at "Optionnel"
        TIMESTAMPTZ created_at "NOT NULL"
    }

    PRICE_ALERTS {
        BIGSERIAL id PK
        BIGINT user_id FK "ON DELETE CASCADE"
        BIGINT saved_search_id FK "ON DELETE CASCADE"
        DATE departure_date "NOT NULL"
        DATE return_date "Optionnel"
        NUMERIC_10_2 target_price "NOT NULL"
        NUMERIC_10_2 observed_price "NOT NULL"
        VARCHAR_3 currency "EUR"
        VARCHAR_100 airline_name "Optionnel"
        BOOLEAN is_read "DEFAULT FALSE"
        TIMESTAMPTZ triggered_at "NOT NULL"
    }

    PRICE_SNAPSHOTS {
        BIGSERIAL id PK
        VARCHAR_3 origin "NOT NULL"
        VARCHAR_3 destination "NOT NULL"
        DATE departure_date "NOT NULL"
        DATE return_date "Optionnel"
        VARCHAR_20 cabin_class "NOT NULL"
        NUMERIC_10_2 price "NOT NULL"
        VARCHAR_3 currency "EUR"
        VARCHAR_32 provider "duffel | stub"
        VARCHAR_16 source "SEARCH | SCHEDULED"
        TIMESTAMPTZ recorded_at "NOT NULL"
    }

    SEARCH_LOGS {
        BIGSERIAL id PK
        VARCHAR_16 search_mode "FIXED | FLEXIBLE (V3)"
        VARCHAR_3 origin "NOT NULL"
        VARCHAR_3 destination "NOT NULL"
        DATE departure_date "NOT NULL"
        DATE return_date "Optionnel"
        INTEGER stay_duration_days "Optionnel (V3)"
        NUMERIC_10_2 cheapest_price "Optionnel (V3)"
        TIMESTAMPTZ searched_at "NOT NULL"
    }

    USERS ||--o{ SAVED_SEARCHES : "possède (max 20)"
    USERS ||--o{ PRICE_ALERTS : "reçoit"
    SAVED_SEARCHES ||--o{ PRICE_ALERTS : "déclenche"
```
