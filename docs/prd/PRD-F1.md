# PRD-F1 — Recherche de Vols à Dates Fixes (`EPIC-F1`)

| Champ | Valeur |
| :--- | :--- |
| **EPIC Fonctionnelle** | `EPIC-F1` — Trouver le vol le moins cher sur des dates fixes (Parcours `P1`, Jalon **V1**, Priorité `P0`) |
| **User Stories Fonctionnelles** | `US-F01`, `US-F02`, `US-F03`, `US-F04` ([USER_STORIES.md](../USER_STORIES.md)) |
| **EPIC Technique associée** | `EPIC-T2` (`US-T05`, `US-T06`, `US-T07`, `US-T08`) |
| **Diagrammes UML associés** | [docs/uml/epic-f1-flight-search.md](../uml/epic-f1-flight-search.md) |
| **Statut** | 🟢 Validée (prête pour implémentation `US-T06` → `US-T08`) |

---

## 1. Contexte, Objectif & Périmètre

### Objectif produit
Permettre à un voyageur (sans compte utilisateur) de rechercher un vol **aller simple** ou **aller-retour** sur des **dates fixes**, d'appliquer un **plafond budgétaire optionnel**, de consulter les offres **triées par prix croissant** et d'afficher le **détail complet d'un itinéraire**.

### Dans le périmètre (`In Scope`)
* Saisie des critères : aéroport/ville de départ (code IATA 3 lettres), destination (IATA 3 lettres), date de départ, date de retour optionnelle, nombre de passagers adultes (`1..9`), plafond budgétaire optionnel (`EUR`), classe cabine optionnelle (`ECONOMY` par défaut), escales max optionnelles.
* Interrogation d'un fournisseur de vols isolé derrière l'interface `FlightProvider` :
  * **Duffel API v2 (Test Mode)** pour des échanges HTTP réalistes gratuits et illimités.
  * **Stub local (`StubFlightProvider`)** déterministe pour les tests, la CI et le dev hors ligne.
* Filtrage serveur sur `maxBudget` et tri croissant par prix total (puis par durée totale en cas d'égalité).
* Journalisation de chaque recherche dans la table `search_logs` (PostgreSQL / H2 via Flyway).
* Affichage Angular (Standalone, Zoneless, Signals, Reactive Forms) : formulaire, résultats triés, fiche détaillée d'une offre et gestion explicite des états (chargement, vide, 0 résultat sous budget, erreurs API).

### Hors périmètre (`Out of Scope` — reporté explicitement)
* Recherche à **dates flexibles** → `EPIC-F2` / `PRD-F2.md`.
* Réservation, paiement, émission de billets ou sélection de sièges/bagages.
* Authentification, favoris, historique de prix et alertes → `EPIC-F3` (V2).
* Autocomplétion dynamique d'aéroports via API externe (en V1 : saisie de code IATA + liste statique légère des principaux aéroports européens si utile côté UI).
* Multi-devises avancées / conversion FX (V1 normalisée en `EUR` ou devise renvoyée par le fournisseur affichée telle quelle).

---

## 2. Parcours Utilisateur `P1` & Règles Métier

### Scénario nominal
1. L'utilisateur ouvre TripMint et accède au formulaire de recherche (dates fixes).
2. Il saisit `PAR` (ou `CDG`) → `LIS`, date aller `2026-12-15`, retour `2026-12-20`, `1` passager, budget max `250 €` (optionnel) et clique sur **Rechercher**.
3. L'interface affiche un état de chargement et appelle `POST /api/v1/flights/search`.
4. Le back-end valide les critères, interroge `FlightProvider`, filtre les offres `<= maxBudget`, trie par prix croissant puis durée, journalise la recherche dans `search_logs` et retourne `200 OK`.
5. L'utilisateur voit la liste des offres (compagnie, horaires, durée, nombre d'escales, prix) et clique sur une offre pour afficher le détail segment par segment (aller + retour, numéros de vol, escales, compagnie opérante).

### Scénarios alternatifs & cas d'erreur (`US-F04`)
* **Critères invalides** (ex. `origin == destination`, date dans le passé, `returnDate < departureDate`, IATA mal formé) : validation immédiate côté Angular **et** validation serveur `@Valid` renvoyant `400 Bad Request` (`ApiError.fieldErrors`).
* **Aucun vol disponible sur la route** : `200 OK` avec `offers: []`, `meta.totalFound: 0` → message UX dédié (*« Aucun vol trouvé pour ces dates »*).
* **Vols trouvés mais tous au-dessus du budget** : `200 OK` avec `offers: []`, `meta.totalFound: 0`, `meta.filteredOutByBudget: N`, `meta.cheapestAvailablePrice: 310.00` → message UX exploitable (*« N vols existent dès 310 € — essayez d'augmenter votre budget »*).
* **Timeout ou erreur fournisseur externe** : `504 Gateway Timeout` ou `502 Bad Gateway` au format `ApiError` → message clair avec bouton **Réessayer** (aucune stacktrace exposée).

### Règles de validation métier
| Champ | Contrainte | Code erreur HTTP |
| :--- | :--- | :---: |
| `origin` | Obligatoire, 3 lettres ASCII (`^[A-Z]{3}$`, normalisé en majuscules) | `400` |
| `destination` | Obligatoire, 3 lettres ASCII (`^[A-Z]{3}$`), **différent de `origin`** | `400` |
| `departureDate` | Obligatoire, format ISO `YYYY-MM-DD`, **>= date du jour (UTC)**, <= aujourd'hui + 330 jours | `400` |
| `returnDate` | Optionnel (si absent = aller simple), **>= `departureDate`** | `400` |
| `passengers` | Obligatoire, entier `1 <= passengers <= 9` (défaut `1`) | `400` |
| `maxBudget` | Optionnel, décimal strictement positif (`> 0.00`) | `400` |
| `cabinClass` | Optionnel, enum `ECONOMY`, `PREMIUM_ECONOMY`, `BUSINESS`, `FIRST` (défaut `ECONOMY`) | `400` |
| `maxStops` | Optionnel, entier `0 <= maxStops <= 3` (`0` = vol direct uniquement) | `400` |

---

## 3. Contrat API REST (`/api/v1/flights/search`)

### Choix HTTP : `POST /api/v1/flights/search`
* **Pourquoi `POST` plutôt que `GET` ?** La recherche possède déjà 8 paramètres structurés et évoluera en `EPIC-F2` (fenêtres de dates flexibles, durée de séjour) puis en `EPIC-F4` (transport + hébergement). Un corps JSON typé est plus lisible, validable avec `@Valid` sur un seul Java `record`, et évite des query strings longues et fragiles.
* **Faiblesse assumée :** un `POST` n'est pas cachable nativement par le navigateur ou un proxy HTTP (acceptable car les prix de vols évoluent vite et expirent ~30 min côté Duffel ; un cache applicatif dédié pourra être ajouté côté service si besoin).

### Requête — `POST /api/v1/flights/search`
```json
{
  "origin": "CDG",
  "destination": "LIS",
  "departureDate": "2026-12-15",
  "returnDate": "2026-12-20",
  "passengers": 1,
  "maxBudget": 250.00,
  "cabinClass": "ECONOMY",
  "maxStops": 1
}
```

### Réponse nominale — `200 OK`
```json
{
  "meta": {
    "origin": "CDG",
    "destination": "LIS",
    "departureDate": "2026-12-15",
    "returnDate": "2026-12-20",
    "passengers": 1,
    "maxBudget": 250.00,
    "provider": "duffel",
    "totalReturned": 2,
    "filteredOutByBudget": 4,
    "cheapestAvailablePrice": 142.50,
    "currency": "EUR",
    "searchedAt": "2026-11-26T15:30:00Z"
  },
  "offers": [
    {
      "id": "off_00009htYpSCXrwaB9DnUm0",
      "provider": "duffel",
      "totalAmount": 142.50,
      "currency": "EUR",
      "airlineCode": "ZZ",
      "airlineName": "Duffel Airways",
      "expiresAt": "2026-11-26T16:00:00Z",
      "slices": [
        {
          "direction": "OUTBOUND",
          "origin": "CDG",
          "destination": "LIS",
          "departureAt": "2026-12-15T08:15:00",
          "arrivalAt": "2026-12-15T09:50:00",
          "durationMinutes": 155,
          "stops": 0,
          "segments": [
            {
              "origin": "CDG",
              "destination": "LIS",
              "departureAt": "2026-12-15T08:15:00",
              "arrivalAt": "2026-12-15T09:50:00",
              "durationMinutes": 155,
              "marketingCarrierCode": "ZZ",
              "marketingCarrierName": "Duffel Airways",
              "operatingCarrierName": "Duffel Airways",
              "flightNumber": "ZZ104"
            }
          ]
        }
      ]
    }
  ]
}
```

### Réponses d'erreur (`ApiError` via `GlobalExceptionHandler`)

| Scénario | HTTP | `error` | Exemple `message` / `fieldErrors` |
| :--- | :---: | :--- | :--- |
| Validation DTO (`@Valid`) | `400` | `Bad Request` | `"Validation failed"` + `fieldErrors: { "destination": "Destination must differ from origin" }` |
| Fournisseur externe en erreur (`4xx`/`5xx` Duffel) | `502` | `Bad Gateway` | `"Flight provider returned an error"` |
| Timeout fournisseur externe | `504` | `Gateway Timeout` | `"Flight provider timed out"` |
| Erreur interne imprévue | `500` | `Internal Server Error` | `"An unexpected error occurred"` |

---

## 4. Intégration Fournisseur : Duffel API v2 + Stub Local (`US-T06`)

### Sélection du provider par configuration
Propriété applicative : `tripmint.flight-provider.type` (`stub` par défaut en `local`/tests si aucun token, ou `duffel`).
* **Mode `duffel` :** appelle `POST https://api.duffel.com/air/offer_requests?return_offers=true&supplier_timeout=10000` avec :
  * `Duffel-Version: v2`
  * `Authorization: Bearer ${DUFFEL_ACCESS_TOKEN}`
  * `Content-Type: application/json`, `Accept: application/json`, `Accept-Encoding: gzip`
  * Timeouts HTTP stricts sur `RestClient` : `connectTimeout = 3s`, `readTimeout = 12s`.
* **Mode `stub` :** renvoie un jeu déterministe d'offres réalistes (vols directs, avec escale, différents prix) permettant de tester tous les scénarios UI, filtres budget et la CI sans dépendance réseau.

### Mapping Duffel v2 → Domaine TripMint (Pattern Adapter)
| Champ Duffel (`data.offers[]`) | Champ TripMint (`FlightOffer`) |
| :--- | :--- |
| `id` | `id` |
| `total_amount` (String) → `BigDecimal` | `totalAmount` |
| `total_currency` | `currency` |
| `owner.iata_code` / `owner.name` | `airlineCode` / `airlineName` |
| `expires_at` | `expiresAt` |
| `slices[0]` / `slices[1]` | `slices[]` (`OUTBOUND` / `INBOUND`) |
| `slices[].duration` (ISO-8601 `PT2H35M`) → `Duration.parse(...)` | `durationMinutes` |
| `slices[].segments.size() - 1` | `stops` |
| `segments[].operating_carrier.name` | `operatingCarrierName` *(affiché dans la fiche détail)* |

### Routes de test natives Duffel Sandbox (pour validation manuelle)
* `LHR` → `DXB` : vols avec escales.
* `PVD` → `RAI` : 0 vol disponible (teste l'état vide).
* `STN` → `LHR` : simule un timeout fournisseur (teste le `504 Gateway Timeout`).

---

## 5. Modèle de Données & Frontières Transactionnelles (`US-T07`)

### Migration Flyway `V2__extend_search_logs.sql`
Évolution compatible H2 (`MODE=PostgreSQL`) et PostgreSQL 18 de la table `search_logs` créée en `V1__init.sql` :
* Ajout des colonnes : `departure_date DATE`, `return_date DATE`, `passengers INTEGER NOT NULL DEFAULT 1`, `results_count INTEGER NOT NULL DEFAULT 0`, `provider VARCHAR(32) NOT NULL DEFAULT 'stub'`.
* Les colonnes existantes (`id`, `origin_code`, `destination_code`, `max_budget`, `created_at`) restent inchangées (rétrocompatibilité Flyway).

### Stratégie `@Transactional` (respect de `ADR-05`)
1. `FlightSearchService.search(request)` **n'est PAS `@Transactional`** : il appelle `FlightProvider.searchFlights(request)` (réseau externe, plusieurs secondes possibles) **sans détenir aucune connexion JDBC**.
2. Une fois les offres filtrées et triées en mémoire, `FlightSearchService` délègue l'enregistrement à `SearchLogService.recordSearch(...)`, qui porte `@Transactional` (écriture unique, < 5 ms).
3. **Décision de résilience :** si la journalisation `search_logs` échoue exceptionnellement, on logge une erreur côté serveur (`log.warn`) mais on **ne fait pas échouer la recherche de vols** de l'utilisateur (la journalisation est secondaire par rapport au besoin `US-F01`).

---

## 6. Interface Utilisateur Angular (`US-T08`)

* **Formulaire (`FlightSearchForm`) :** Reactive Forms typés (`origin`, `destination`, `departureDate`, `returnDate`, `passengers`, `maxBudget`, `cabinClass`, `maxStops`), validations synchrones + validateur cross-field (`origin !== destination`, `returnDate >= departureDate`).
* **État réactif (Signals — Zoneless) :**
  * `status = signal<'idle' | 'loading' | 'success' | 'error'>('idle')`
  * `response = signal<FlightSearchResponse | null>(null)`
  * `selectedOfferId = signal<string | null>(null)`
  * `errorMessage = signal<string | null>(null)`
  * `selectedOffer = computed(...)` pour ouvrir la fiche détaillée (panneau/modale accessible) sans appel HTTP supplémentaire.
* **États UI obligatoires (`US-F04`) :**
  * `loading` : indicateur de chargement + bouton désactivé (anti double-clic).
  * `success` avec `offers.length === 0` : distinction claire entre *aucun vol sur cette route* et *tous les vols dépassent le budget* (avec affichage de `cheapestAvailablePrice`).
  * `error` : affichage du message structuré (`ApiError.message` + `fieldErrors` si `400`) + action « Réessayer ».

---

## 7. Matrice de Tests Exigée (`AGENTS.md` §3)

| Type | Cible | Cas de tests obligatoires |
| :--- | :--- | :--- |
| **Unitaire Back** | `FlightSearchService` | Filtrage `<= maxBudget`, calcul `filteredOutByBudget` & `cheapestAvailablePrice`, tri prix puis durée, aller simple vs aller-retour, résilience si `SearchLogService` lève une exception |
| **Unitaire Back** | `DuffelFlightAdapter` | Parsing montant `BigDecimal`, durées ISO-8601 (`PT2H35M`, `PT1D2H`), calcul `stops`, gestion champs optionnels manquants |
| **Intégration HTTP Client** | `DuffelFlightClient` (`MockRestServiceServer`) | `200 OK` nominal, headers (`Duffel-Version: v2`, `Bearer`), `401`/`422`/`500` Duffel → `ExternalProviderException` (`502`), timeout → `ProviderTimeoutException` (`504`) |
| **Intégration Web & BDD** | `FlightSearchController` + Flyway (`@SpringBootTest` + MockMvc) | `200 OK` nominal + insertion vérifiée dans `search_logs`, `400` sur chaque règle `@Valid` (`origin==destination`, `returnDate < departureDate`, `maxBudget <= 0`), `502`/`504` formatés en `ApiError` |
| **Unitaire Front (Vitest)** | `FlightSearchService` (Angular) + composants | Appel `POST /api/v1/flights/search`, validations Reactive Forms, états Signals (`loading`, vide, filtré par budget, erreur), ouverture fiche détail |

---

## 8. Points à Valider avant de démarrer `US-T06`

1. **Verbe HTTP :** `POST /api/v1/flights/search` te convient-il (plutôt que `GET` avec query params) ?
2. **Résilience journalisation :** OK pour que l'échec d'écriture dans `search_logs` soit loggé sans bloquer l'affichage des vols ?
3. **Mode local par défaut :** `stub` activé par défaut si `DUFFEL_ACCESS_TOKEN` est vide, et bascule automatique (ou explicite via `FLIGHT_PROVIDER_TYPE=duffel`) dès que tu renseignes ton token `duffel_test_...` dans `.env` ?
