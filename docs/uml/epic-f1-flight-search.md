# Diagrammes UML — `EPIC-F1` Recherche de Vols à Dates Fixes

Ces diagrammes accompagnent [docs/prd/PRD-F1.md](../prd/PRD-F1.md) et illustrent l'architecture cible de `EPIC-T2` (`US-T06` → `US-T08`).

---

## 1. Diagramme de Séquence — `POST /api/v1/flights/search`

Met en évidence la **séparation stricte** entre l'appel réseau vers Duffel (hors transaction) et la persistance courte dans `search_logs` (`@Transactional`).

```mermaid
sequenceDiagram
    actor User as Voyageur
    participant UI as Angular SPA (Signals)
    participant Ctrl as FlightSearchController
    participant Advice as GlobalExceptionHandler
    participant Svc as FlightSearchService
    participant Prov as FlightProvider (DuffelFlightAdapter)
    participant Duffel as Duffel API v2
    participant LogSvc as SearchLogService (@Transactional)
    participant DB as H2 / PostgreSQL 18

    User->>UI: Saisit critères (CDG -> LIS, dates, budget)
    UI->>Ctrl: POST /api/v1/flights/search (JSON)

    alt Critères invalides (@Valid)
        Ctrl-->>Advice: MethodArgumentNotValidException
        Advice-->>UI: 400 Bad Request (ApiError + fieldErrors)
        UI-->>User: Affiche les erreurs par champ
    else Critères valides
        Ctrl->>Svc: search(FlightSearchRequest)
        Note over Svc,Duffel: Hors transaction BDD (aucune connexion HikariCP bloquée)
        Svc->>Prov: searchFlights(request)
        Prov->>Duffel: POST /air/offer_requests?return_offers=true

        alt Timeout / Erreur Duffel
            Duffel-->>Prov: Timeout ou 4xx/5xx
            Prov-->>Advice: ProviderTimeoutException / ExternalProviderException
            Advice-->>UI: 504 / 502 (ApiError)
            UI-->>User: Message d'erreur + bouton Réessayer
        else Réponse Duffel 200 OK
            Duffel-->>Prov: data.offers[] (JSON brut Duffel)
            Prov-->>Svc: List<FlightOffer> (modèle métier TripMint)
            Svc->>Svc: Filtre <= maxBudget + tri prix puis durée
            Svc->>LogSvc: recordSearch(request, resultsCount, provider)
            Note over LogSvc,DB: Transaction courte (@Transactional)
            LogSvc->>DB: INSERT INTO search_logs (...)
            DB-->>LogSvc: OK
            Svc-->>Ctrl: FlightSearchResponse (meta + offers)
            Ctrl-->>UI: 200 OK (JSON)
            UI-->>User: Affiche offres triées (ou état vide / budget)
        end
    end
```

---

## 2. Diagramme de Classes — Domaine & Pattern Adapter (`EPIC-T2`)

```mermaid
classDiagram
    class FlightSearchController {
        -FlightSearchService flightSearchService
        +search(FlightSearchRequest) ResponseEntity~FlightSearchResponse~
    }

    class FlightSearchService {
        -FlightProvider flightProvider
        -SearchLogService searchLogService
        -Clock clock
        +search(FlightSearchRequest) FlightSearchResponse
    }

    class FlightProvider {
        <<interface>>
        +providerName() String
        +searchFlights(FlightSearchRequest) List~FlightOffer~
    }

    class DuffelFlightAdapter {
        -RestClient duffelRestClient
        +providerName() String
        +searchFlights(FlightSearchRequest) List~FlightOffer~
    }

    class StubFlightProvider {
        +providerName() String
        +searchFlights(FlightSearchRequest) List~FlightOffer~
    }

    class SearchLogService {
        -SearchLogRepository repository
        +recordSearch(FlightSearchRequest, int, String) void
    }

    class SearchLogRepository {
        <<interface>>
    }

    class FlightSearchRequest {
        <<record>>
        +String origin
        +String destination
        +LocalDate departureDate
        +LocalDate returnDate
        +int passengers
        +BigDecimal maxBudget
        +CabinClass cabinClass
        +Integer maxStops
    }

    class FlightSearchResponse {
        <<record>>
        +SearchMeta meta
        +List~FlightOffer~ offers
    }

    class FlightOffer {
        <<record>>
        +String id
        +String provider
        +BigDecimal totalAmount
        +String currency
        +String airlineCode
        +String airlineName
        +Instant expiresAt
        +List~FlightSlice~ slices
    }

    class FlightSlice {
        <<record>>
        +SliceDirection direction
        +String origin
        +String destination
        +LocalDateTime departureAt
        +LocalDateTime arrivalAt
        +int durationMinutes
        +int stops
        +List~FlightSegment~ segments
    }

    class FlightSegment {
        <<record>>
        +String origin
        +String destination
        +LocalDateTime departureAt
        +LocalDateTime arrivalAt
        +int durationMinutes
        +String marketingCarrierCode
        +String marketingCarrierName
        +String operatingCarrierName
        +String flightNumber
    }

    FlightSearchController --> FlightSearchService
    FlightSearchService --> FlightProvider : Dependency Inversion
    FlightSearchService --> SearchLogService
    FlightProvider <|.. DuffelFlightAdapter : Adapter
    FlightProvider <|.. StubFlightProvider : Test / Offline
    SearchLogService --> SearchLogRepository
    FlightSearchService ..> FlightSearchRequest
    FlightSearchService ..> FlightSearchResponse
    FlightSearchResponse *-- FlightOffer
    FlightOffer *-- FlightSlice
    FlightSlice *-- FlightSegment
```

---

## 3. Modèle de Données — Évolution `search_logs` (`V1` → `V2`)

```mermaid
erDiagram
    SEARCH_LOGS {
        BIGINT id PK "GENERATED BY DEFAULT AS IDENTITY (V1)"
        VARCHAR_10 origin_code "NOT NULL (V1)"
        VARCHAR_10 destination_code "NULLABLE (V1)"
        NUMERIC_10_2 max_budget "NULLABLE (V1)"
        TIMESTAMPTZ created_at "NOT NULL DEFAULT CURRENT_TIMESTAMP (V1)"
        DATE departure_date "NULLABLE (V2)"
        DATE return_date "NULLABLE (V2)"
        INTEGER passengers "NOT NULL DEFAULT 1 (V2)"
        INTEGER results_count "NOT NULL DEFAULT 0 (V2)"
        VARCHAR_32 provider "NOT NULL DEFAULT 'stub' (V2)"
    }
```
