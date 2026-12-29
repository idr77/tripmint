# PRD-F4 — Comparaison Multi-modale (Avion / Train), Hébergement & Scoring (`EPIC-F4`)

| Champ | Valeur |
| :--- | :--- |
| **EPIC Fonctionnelle** | `EPIC-F4` — Comparer plusieurs modes de transport (train/avion) et l'hébergement dans un budget global (Parcours `P4`, Jalon **V3**, Priorité `P2`) |
| **User Stories Fonctionnelles** | `US-F10`, `US-F11`, `US-F12` ([USER_STORIES.md](../USER_STORIES.md)) |
| **EPIC Technique associée** | `EPIC-T6` (`US-T18` Strategy & Scoring, `US-T19` Virtual Threads bornés, `US-T20` Conteneurisation & Kubernetes) |
| **Diagrammes UML associés** | [docs/uml/epic-f4-multimodal-scoring.md](../uml/epic-f4-multimodal-scoring.md) |
| **Dépendance stricte** | V2 (`EPIC-F3`) & V2.1 (`US-F14` / `US-T21`) |
| **Statut** | 🟡 Implémenté (`feature/us-t18-multimodal-strategy`, `feature/us-t19-virtual-threads`, `feature/us-t20-docker-k8s`) — bouclé avec E2E Playwright (`feature/epic-f4-e2e-and-traceability`) |

---

## 1. Contexte, Objectif & Périmètre

### Objectif produit
Faire évoluer TripMint d'un comparateur de vols (V1/V2) vers un **comparateur de séjour complet (V3)** :
1. **Comparer avion et train (`US-F10`) :** afficher dans une même recherche les offres **avion** et **train** afin de choisir le meilleur compromis prix / temps / escales.
2. **Intégrer l'hébergement au budget global (`US-F11`) :** permettre au voyageur d'estimer le coût total `Transport + Hébergement` et de filtrer selon son **budget plafond global**.
3. **Classer intelligemment (`US-F12`) :** trier les propositions via un **score pondéré configurable** combinant prix total, durée totale et nombre de correspondances/escales.

### Décisions de cadrage (KISS / YAGNI / SOLID)
| Axe | Choix retenu pour V3 | Justification |
| :--- | :--- | :--- |
| **Fournisseurs train & hébergement (`US-T18`)** | **Pattern Strategy** (`TransportProvider`, `StayProvider`) + implémentations `StubTrainProvider` & `StubStayProvider` (extensibles vers API réelles SNCF/Booking) | 100 % testable localement et en CI sans dépendance réseau ni coûts API ; démontre **OCP** et **DIP** proprement. |
| **Modélisation des offres** | **`sealed interface TransportOption permits FlightTransportOption, TrainTransportOption`** (Java 25) | Exhaustivité garantie à la compilation dans les `switch` de scoring et de sérialisation. |
| **Scoring (`US-F12`)** | Formule linéaire normalisée `0..100` (poids prix / durée / escales) via **`Comparator`** multi-critères | Simple, déterministe, explicable à l'utilisateur et 100 % testable en unitaire pur. |
| **Parallélisation (`US-T19`)** | **Virtual Threads bornés** (`Executors.newVirtualThreadPerTaskExecutor()` + `Semaphore` + timeout par fournisseur) | Remplace les appels séquentiels dès que 3 fournisseurs (`flight`, `train`, `stay`) sont interrogés simultanément, **sans bloquer de connexion JDBC**. |
| **Persistence** | Aucune migration BDD requise pour `US-T18` | Les offres multi-modales sont calculées à la volée ; `search_logs` pourra être étendu plus tard si besoin d'analytics train/hébergement. |

---

## 2. Règles Métier & Algorithme de Scoring

### 2.1 Normalisation & Score pondéré (`US-F12`)
Pour un ensemble d'offres éligibles non vide, chaque métrique est normalisée sur `[0, 1]` (1 = meilleur, 0 = moins bon ; si toutes les offres ont la même valeur, la composante vaut `1.0`) :

* `priceScore` = `(maxPrice - totalPrice) / (maxPrice - minPrice)`
* `durationScore` = `(maxDuration - totalDuration) / (maxDuration - minDuration)`
* `stopsScore` = `1.0 / (1.0 + stops)`

Score final sur `100` (arrondi à 1 décimale) :
$$\text{score} = 100 \times (w_p \cdot \text{priceScore} + w_d \cdot \text{durationScore} + w_s \cdot \text{stopsScore})$$

Profils de tri prédéfinis (`sortBy`) :
| `sortBy` | `w_p` (Prix) | `w_d` (Durée) | `w_s` (Escales) | Usage |
| :--- | :---: | :---: | :---: | :--- |
| `BALANCED` *(défaut)* | `0.50` | `0.30` | `0.20` | Meilleur compromis global (`US-F12`) |
| `CHEAPEST` | `1.00` | `0.00` | `0.00` | Prix le plus bas |
| `FASTEST` | `0.00` | `1.00` | `0.00` | Durée totale la plus courte |

### 2.2 Budget global (`US-F11`)
* Si `includeStay = true` et `nights >= 1`, le service interroge `StayProvider` pour récupérer l'estimation d'hébergement la moins chère compatible (total pour le séjour et les voyageurs).
* `totalTripCost = transportPrice + (stayTotalPrice ?: 0)`.
* Si `maxBudget` est renseigné, seules les combinaisons avec `totalTripCost <= maxBudget` sont retournées ; les autres sont comptabilisées dans `meta.filteredOutByBudget`.

### 2.3 Résilience partielle
* Si **un seul** fournisseur (`train` ou `stay`) échoue ou dépasse son timeout, la recherche retourne quand même les offres valides des autres fournisseurs et renseigne `meta.degradedProviders: ["train"]`.
* Si **tous** les fournisseurs de transport échouent, l'API renvoie `502` / `504` au format `ApiError` standard.

---

## 3. Contrat API REST (`POST /api/v1/trips/compare`)

Endpoint public (pas de compte requis, même philosophie que `POST /api/v1/flights/search`).

### Requête
```json
{
  "origin": "PAR",
  "destination": "LON",
  "departureDate": "2027-05-10",
  "returnDate": "2027-05-14",
  "passengers": 1,
  "includeModes": ["FLIGHT", "TRAIN"],
  "includeStay": true,
  "maxBudget": 550.00,
  "sortBy": "BALANCED"
}
```

### Réponse `200 OK`
```json
{
  "meta": {
    "origin": "PAR",
    "destination": "LON",
    "departureDate": "2027-05-10",
    "returnDate": "2027-05-14",
    "nights": 4,
    "passengers": 1,
    "maxBudget": 550.00,
    "sortBy": "BALANCED",
    "totalResults": 5,
    "filteredOutByBudget": 2,
    "degradedProviders": []
  },
  "options": [
    {
      "id": "train-par-lon-1",
      "mode": "TRAIN",
      "provider": "stub-train",
      "carrierName": "Eurostar",
      "transportPrice": 118.00,
      "stayPrice": 320.00,
      "stayLabel": "Hôtel centre (4 nuits)",
      "totalTripPrice": 438.00,
      "currency": "EUR",
      "totalDurationMinutes": 140,
      "stops": 0,
      "score": 92.4
    }
  ]
}
```

---

## 4. Architecture Cible (`com.tripmint.multimodal`)

Respecte strictement *Package by Feature* (`AGENTS.md`) sans coupler `search/` :
```text
com.tripmint.multimodal/
├── TransportMode.java               # enum FLIGHT, TRAIN
├── TripSortMode.java                # enum BALANCED, CHEAPEST, FASTEST
├── TransportOption.java             # sealed interface TransportOption permits FlightTransportOption, TrainTransportOption
├── FlightTransportOption.java       # record
├── TrainTransportOption.java        # record
├── StayEstimate.java                # record (label, nights, totalPrice, currency)
├── TransportProvider.java           # Strategy interface (supports(TransportMode), search(...))
├── FlightTransportProvider.java     # Adapter/Strategy réutilisant FlightProvider existant
├── StubTrainProvider.java           # Strategy train déterministe (Eurostar, TGV, etc.)
├── StayProvider.java                # Strategy interface hébergement
├── StubStayProvider.java            # Strategy hébergement déterministe
├── TripScoringService.java          # Calcul normalisé 0..100 + Comparator multi-critères
├── TripCompareService.java          # Orchestration hors @Transactional (séquentiel US-T18 -> Virtual Threads US-T19)
├── TripCompareController.java       # POST /api/v1/trips/compare
└── TripCompare{Request,Response,Meta,OptionResponse}.java
```

---

## 5. Matrice de Tests Exigée (`US-T18` / `US-T19`)

| Couche | Scénarios obligatoires |
| :--- | :--- |
| **Unitaires Back-end** | `TripScoringService` (égalité des prix/durées sans division par zéro, `BALANCED` vs `CHEAPEST` vs `FASTEST`, `Comparator` déterministe), filtrage budget global `transport + stay`, dégradation partielle si un `TransportProvider` échoue |
| **Intégration HTTP (`@WebMvcTest` / `@SpringBootTest`)** | `POST /api/v1/trips/compare` public (`200`), validation `@Valid` (`400`), comparaison avion + train + hébergement, `502`/`504` si tous les fournisseurs transport échouent |
| **Tests Front-end (Vitest)** | Service `TripCompareService`, formulaire multi-modal (modes cochables, toggle hébergement, `sortBy`), affichage du score et badge mode `Avion`/`Train` |
| **Performance (`US-T19`)** | Test de concurrence bornée (`Semaphore`) + comparaison latence séquentiel vs Virtual Threads sur fournisseurs simulés avec délai |
| **E2E (Playwright — `EPIC-F4`)** | `frontend/e2e/multimodal-compare.spec.ts` : comparaison avion + train (`US-F10`), hébergement + filtre budget strict (`US-F11`), score + re-tri `FASTEST` (`US-F12`) |

---

## 6. Traçabilité US Fonctionnelles → Branches / Commits

| US Fonctionnelle | US Technique | Branche / Commit | Fichiers principaux |
| :--- | :---: | :--- | :--- |
| **`US-F10`** *(comparer avion & train)* | `US-T18`, `US-T19` | `feature/us-t18-multimodal-strategy` (`92e7710`) · `feature/us-t19-virtual-threads` (`cfae5da`) | `TransportProvider`, `FlightTransportProvider`, `StubTrainProvider`, `TransportOption`, `TripCompareService`, `compare-page.component.*` |
| **`US-F11`** *(hébergement dans le budget global)* | `US-T18`, `US-T19` | `feature/us-t18-multimodal-strategy` (`92e7710`) · `feature/us-t19-virtual-threads` (`cfae5da`) | `StayProvider`, `StubStayProvider`, `StayEstimate`, `TripCompareService`, `compare-page.component.*` |
| **`US-F12`** *(score prix / durée / escales)* | `US-T18` | `feature/us-t18-multimodal-strategy` (`92e7710`) | `TripScoringService`, `TripSortMode`, `compare-page.component.*` |
