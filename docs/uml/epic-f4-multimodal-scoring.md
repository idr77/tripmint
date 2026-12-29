# Diagrammes UML — `EPIC-F4` (Comparaison Multi-modale, Hébergement & Scoring)

> Associés à [PRD-F4.md](../prd/PRD-F4.md) (`US-F10`, `US-F11`, `US-F12`, `US-T18`, `US-T19`).

---

## 1. Architecture de Classes — Patterns *Strategy*, *Adapter* & `sealed interface`

```mermaid
classDiagram
    class TripCompareController {
        +compare(TripCompareRequest) TripCompareResponse
    }
    class TripCompareService {
        -List~TransportProvider~ transportProviders
        -StayProvider stayProvider
        -TripScoringService scoringService
        +compare(TripCompareRequest) TripCompareResponse
    }
    class TransportProvider {
        <<interface>>
        +mode() TransportMode
        +providerName() String
        +search(TripCompareRequest) List~TransportOption~
    }
    class FlightTransportProvider {
        -FlightProvider flightProvider
    }
    class StubTrainProvider
    class StayProvider {
        <<interface>>
        +estimate(TripCompareRequest) Optional~StayEstimate~
    }
    class StubStayProvider
    class TransportOption {
        <<sealed interface>>
        +id() String
        +mode() TransportMode
        +price() BigDecimal
        +durationMinutes() int
        +stops() int
    }
    class FlightTransportOption
    class TrainTransportOption
    class TripScoringService {
        +scoreAndSort(List, TripSortMode) List
    }

    TripCompareController --> TripCompareService
    TripCompareService --> TransportProvider
    TripCompareService --> StayProvider
    TripCompareService --> TripScoringService
    TransportProvider <|.. FlightTransportProvider
    TransportProvider <|.. StubTrainProvider
    StayProvider <|.. StubStayProvider
    TransportOption <|.. FlightTransportOption
    TransportOption <|.. TrainTransportOption
```

---

## 2. Séquence — Comparaison Multi-modale avec Dégradation Gracieuse (`POST /api/v1/trips/compare`)

```mermaid
sequenceDiagram
    actor User as Voyageur
    participant API as TripCompareController
    participant Svc as TripCompareService
    participant Flight as FlightTransportProvider
    participant Train as StubTrainProvider
    participant Stay as StubStayProvider
    participant Score as TripScoringService

    User->>API: POST /api/v1/trips/compare (FLIGHT+TRAIN, includeStay=true, maxBudget=550)
    API->>Svc: compare(request)
    par Appels fournisseurs (US-T19: Virtual Threads bornés)
        Svc->>Flight: search(request)
        Flight-->>Svc: List~FlightTransportOption~
    and
        Svc->>Train: search(request)
        Train-->>Svc: List~TrainTransportOption~ (ou erreur capturée -> degradedProviders)
    and
        Svc->>Stay: estimate(request)
        Stay-->>Svc: Optional~StayEstimate~
    end
    Svc->>Svc: Calcul totalTripPrice = transport + stay, filtre maxBudget
    Svc->>Score: scoreAndSort(options, sortBy)
    Score-->>Svc: List triée avec score 0..100
    Svc-->>API: TripCompareResponse
    API-->>User: 200 OK (meta + options classées)
```
