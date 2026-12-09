# Diagrammes UML — `EPIC-F2` Recherche de Vols à Dates Flexibles

Ces diagrammes accompagnent [docs/prd/PRD-F2.md](../prd/PRD-F2.md) et illustrent l'architecture cible de `EPIC-T3` (`US-T09` → `US-T10`).

---

## 1. Diagramme de Séquence — `POST /api/v1/flights/search/flexible`

Met en évidence le **Pattern Decorator** (`CachingFlightProvider`), l'exploration **bornée** (`<= 7` créneaux), la **résilience aux échecs partiels** et la **séparation stricte** entre appels HTTP externes (hors transaction) et journalisation courte (`@Transactional`).

```mermaid
sequenceDiagram
    actor User as Voyageur
    participant UI as Angular SPA (Signals)
    participant Ctrl as FlightSearchController
    participant Advice as GlobalExceptionHandler
    participant FlexSvc as FlexibleFlightSearchService
    participant Gen as FlexibleDateWindowGenerator
    participant Cache as CachingFlightProvider (Decorator)
    participant Prov as FlightProvider (Duffel / Stub)
    participant LogSvc as SearchLogService (@Transactional)
    participant DB as H2 / PostgreSQL 18

    User->>UI: Mode Dates flexibles (fenêtre + durée + budget)
    UI->>Ctrl: POST /api/v1/flights/search/flexible (JSON)

    alt Critères invalides ou > 7 créneaux (@Valid)
        Ctrl-->>Advice: MethodArgumentNotValidException
        Advice-->>UI: 400 Bad Request (ApiError + fieldErrors)
        UI-->>User: Affiche erreurs par champ
    else Critères valides
        Ctrl->>FlexSvc: searchFlexible(FlexibleFlightSearchRequest)
        FlexSvc->>Gen: generateSlots(windowStart, windowEnd, stayDays)
        Gen-->>FlexSvc: List<DateSlot> (1..7 créneaux)

        Note over FlexSvc,Prov: Hors transaction BDD (aucune connexion HikariCP bloquée)
        loop Pour chaque DateSlot (max 7)
            FlexSvc->>Cache: searchFlights(slotRequest)
            alt Cache HIT (TTL <= 10 min)
                Cache-->>FlexSvc: List<FlightOffer> (depuis mémoire)
            else Cache MISS
                Cache->>Prov: searchFlights(slotRequest)
                alt Succès fournisseur
                    Prov-->>Cache: List<FlightOffer>
                    Cache->>Cache: Stocke clé immuable (hors maxBudget)
                    Cache-->>FlexSvc: List<FlightOffer>
                else Timeout / Erreur sur ce créneau
                    Prov-->>FlexSvc: ProviderTimeoutException / ExternalProviderException
                    FlexSvc->>FlexSvc: Incrémente failedSlots (continue si autres créneaux)
                end
            end
        end

        alt Tous les créneaux ont échoué
            FlexSvc-->>Advice: ProviderTimeoutException / ExternalProviderException
            Advice-->>UI: 504 / 502 (ApiError)
            UI-->>User: Message erreur + bouton Réessayer
        else Au moins 1 créneau évalué avec succès
            FlexSvc->>FlexSvc: Meilleure offre par créneau + filtre strict <= maxBudget + budgetDelta + tri prix/durée/date
            FlexSvc->>LogSvc: recordFlexibleSearch(request, returnedSlots, cheapestPrice, provider)
            Note over LogSvc,DB: Transaction courte (@Transactional) — 1 ligne (search_mode='FLEXIBLE', stay_duration_days, cheapest_price)
            LogSvc->>DB: INSERT INTO search_logs (...)
            DB-->>LogSvc: OK
            FlexSvc-->>Ctrl: FlexibleFlightSearchResponse (meta + slots)
            Ctrl-->>UI: 200 OK (JSON)
            UI-->>User: Créneaux sous budget (+ détail offre / "Voir toutes les offres de cette date")
        end
    end
```

---

## 2. Diagramme de Classes — Pattern Decorator (`CachingFlightProvider`) & Moteur Flexible

```mermaid
classDiagram
    class FlightSearchController {
        -FlightSearchService flightSearchService
        -FlexibleFlightSearchService flexibleFlightSearchService
        +search(FlightSearchRequest) ResponseEntity~FlightSearchResponse~
        +searchFlexible(FlexibleFlightSearchRequest) ResponseEntity~FlexibleFlightSearchResponse~
    }

    class FlexibleFlightSearchService {
        -FlightProvider flightProvider
        -FlexibleDateWindowGenerator windowGenerator
        -SearchLogService searchLogService
        -Clock clock
        +searchFlexible(FlexibleFlightSearchRequest) FlexibleFlightSearchResponse
    }

    class FlexibleDateWindowGenerator {
        +generateSlots(LocalDate, LocalDate, Integer) List~DateSlot~
        +countSlots(LocalDate, LocalDate, Integer) long
    }

    class FlightProvider {
        <<interface>>
        +providerName() String
        +searchFlights(FlightSearchRequest) List~FlightOffer~
    }

    class CachingFlightProvider {
        -FlightProvider delegate
        -Clock clock
        -Duration ttl
        -int maxEntries
        +providerName() String
        +searchFlights(FlightSearchRequest) List~FlightOffer~
    }

    class DuffelFlightAdapter {
        +providerName() String
        +searchFlights(FlightSearchRequest) List~FlightOffer~
    }

    class StubFlightProvider {
        +providerName() String
        +searchFlights(FlightSearchRequest) List~FlightOffer~
    }

    class FlexibleFlightSearchRequest {
        <<record>>
        +String origin
        +String destination
        +LocalDate windowStartDate
        +LocalDate windowEndDate
        +Integer stayDurationDays
        +Integer passengers
        +BigDecimal maxBudget
        +CabinClass cabinClass
        +Integer maxStops
    }

    class FlexibleFlightSearchResponse {
        <<record>>
        +FlexibleSearchMeta meta
        +List~FlexibleDateSlotOffer~ slots
    }

    class FlexibleDateSlotOffer {
        <<record>>
        +LocalDate departureDate
        +LocalDate returnDate
        +BigDecimal budgetDelta
        +int matchingOffersCount
        +FlightOffer bestOffer
    }

    FlightSearchController --> FlexibleFlightSearchService
    FlexibleFlightSearchService --> FlexibleDateWindowGenerator
    FlexibleFlightSearchService --> FlightProvider : Dependency Inversion
    FlightProvider <|.. CachingFlightProvider : Decorator
    CachingFlightProvider o--> FlightProvider : wraps delegate
    FlightProvider <|.. DuffelFlightAdapter : Adapter
    FlightProvider <|.. StubFlightProvider : Test / Offline
    FlexibleFlightSearchService ..> FlexibleFlightSearchRequest
    FlexibleFlightSearchService ..> FlexibleFlightSearchResponse
    FlexibleFlightSearchResponse *-- FlexibleDateSlotOffer
```

---

## 3. Évolution du Modèle de Données (`search_logs` — Flyway `V2` → `V3`)

```mermaid
erDiagram
    search_logs {
        BIGINT id PK
        VARCHAR_10 origin_code "NOT NULL (ex. CDG, PAR)"
        VARCHAR_10 destination_code "ex. LIS"
        DATE departure_date "FIXED: départ / FLEXIBLE: windowStartDate"
        DATE return_date "FIXED: retour / FLEXIBLE: windowEndDate"
        INTEGER passengers "NOT NULL DEFAULT 1"
        NUMERIC_10_2 max_budget "NULLABLE"
        INTEGER results_count "NOT NULL DEFAULT 0"
        VARCHAR_32 provider "NOT NULL DEFAULT 'stub'"
        VARCHAR_16 search_mode "V3: NOT NULL DEFAULT 'FIXED' (FIXED | FLEXIBLE)"
        INTEGER stay_duration_days "V3: NULLABLE (durée séjour en mode FLEXIBLE)"
        NUMERIC_10_2 cheapest_price "V3: NULLABLE (meilleur prix observé avant filtre budget)"
        TIMESTAMPTZ created_at "NOT NULL DEFAULT CURRENT_TIMESTAMP"
    }
```
