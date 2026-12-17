# Intégration Fournisseur — Duffel API v2

Ce document décrit le fonctionnement, la configuration, le mapping et la gestion des erreurs de l'intégration **Duffel API v2** dans TripMint (`com.tripmint.search.duffel`, après le pivot *Package by Feature* de `US-T16`), décidée dans [ADR-03](../ARCHITECTURE.md#adr-03--isolation-du-fournisseur-de-vols-par-adapter-duffel-api-v2--stub-local).

---

## 1. Pourquoi Duffel API v2 ?

* Suite à la fermeture définitive d'**Amadeus for Developers Self-Service** (17 juillet 2026), TripMint s'appuie sur **Duffel API v2** derrière l'interface métier [`FlightProvider`](../../backend/src/main/java/com/tripmint/search/FlightProvider.java) (**Pattern Adapter** + *Dependency Inversion*).
* **Test Mode gratuit et illimité :** sans carte bancaire, retourne des offres réalistes simulées (*Duffel Airways*, code IATA `ZZ`), des escales, des routes vides et des scénarios de timeout.
* **Isolation totale :** aucun DTO Duffel (`DuffelOfferRequestPayload`, `DuffelOfferResponsePayload`) ne sort du package `com.tripmint.search.duffel`. Les services métier (`com.tripmint.search.*`) et l'API REST TripMint manipulent exclusivement le modèle domaine (`FlightOffer`, `FlightSlice`, `FlightSegment`).

---

## 2. Architecture & Classes Clés (`com.tripmint.search.duffel`)

| Classe | Rôle |
| :--- | :--- |
| `DuffelProperties` | `@ConfigurationProperties(prefix = "tripmint.duffel")` immuable (`record`) avec valeurs par défaut sûres (`baseUrl`, `accessToken`, `connectTimeout`, `readTimeout`, `supplierTimeoutMs`). |
| `DuffelClientConfig` | Configure le bean `RestClient` (`duffelRestClient`) uniquement si `tripmint.flight-provider.type=duffel`. Refuse de démarrer (`IllegalStateException`) si `DUFFEL_ACCESS_TOKEN` est vide en mode `duffel`. |
| `DuffelFlightAdapter` | Implémente `FlightProvider`. Construit le payload Duffel, appelle `POST /air/offer_requests`, traduit les erreurs réseau/HTTP en exceptions métier et mappe la réponse en `List<FlightOffer>`. |
| `DuffelAirportAdapter` | Implémente `AirportProvider` (`com.tripmint.search`) pour l'autocomplétion `GET /api/v1/airports?q=` via `/places/suggestions` et mappe les suggestions vers `AirportSuggestion`. |
| `DuffelOfferRequestPayload` / `DuffelOfferResponsePayload` | DTOs internes *package-private* strictement confinés à l'adapter. |
| `StubFlightProvider` / `StubAirportProvider` | Implémentations locales déterministes (`com.tripmint.search`) activées par défaut (`tripmint.flight-provider.type=stub`, `matchIfMissing = true`) pour les tests, la CI et le dev hors ligne. |

---

## 3. Configuration & Timeouts

Propriétés définies dans `backend/src/main/resources/application.yml` (variables documentées dans `.env.example`) :

```yaml
tripmint:
  flight-provider:
    type: ${FLIGHT_PROVIDER_TYPE:stub}   # stub | duffel
  duffel:
    base-url: ${DUFFEL_BASE_URL:https://api.duffel.com}
    access-token: ${DUFFEL_ACCESS_TOKEN:}
    connect-timeout: 3s
    read-timeout: 12s
    supplier-timeout-ms: 10000
```

### Pourquoi `readTimeout (12s) > supplierTimeoutMs (10s)` ?
* `supplier_timeout=10000` (query param Duffel) demande à Duffel de **plafonner l'attente côté compagnies aériennes à 10 s** puis de renvoyer les offres déjà reçues.
* `readTimeout=12s` côté `JdkClientHttpRequestFactory` laisse une marge de **2 secondes** pour la latence réseau + sérialisation JSON de Duffel, tout en garantissant que le thread Spring MVC ne reste jamais bloqué indéfiniment.
* **Rappel `ADR-05` :** cet appel HTTP a lieu **en dehors de toute transaction `@Transactional`** afin de ne jamais bloquer de connexion JDBC `HikariCP`.

---

## 4. Contrat HTTP Duffel v2

### Endpoint appelé
```http
POST https://api.duffel.com/air/offer_requests?return_offers=true&supplier_timeout=10000
Duffel-Version: v2
Authorization: Bearer duffel_test_...
Content-Type: application/json
Accept: application/json
```

* `return_offers=true` : retourne directement les offres dans la réponse de création de l'`offer_request` (1 seul aller-retour HTTP au lieu de 2).
* Durée de validité d'une offre Duffel (`expires_at`) : généralement **~30 minutes** (justifie le TTL court de `10 min` du `CachingFlightProvider` livré en `EPIC-F2`, configurable via `tripmint.cache.flight-offers-ttl`).

### Exemple de payload envoyé (`DuffelOfferRequestPayload`)
```json
{
  "data": {
    "slices": [
      { "origin": "PAR", "destination": "LIS", "departure_date": "2026-12-15" },
      { "origin": "LIS", "destination": "PAR", "departure_date": "2026-12-20" }
    ],
    "passengers": [{ "type": "adult" }],
    "cabin_class": "economy",
    "max_connections": 1
  }
}
```
* `max_connections` est omis du JSON (`@JsonInclude(NON_NULL)`) si `maxStops` n'est pas spécifié.
* En aller simple (`returnDate == null`), `slices` ne contient qu'un seul élément.

### Codes aéroports vs codes villes IATA (multi-aéroports natif)
Duffel accepte nativement dans `slices[].origin` et `slices[].destination` aussi bien :
* un **code aéroport IATA** précis (`CDG`, `ORY`, `LHR`, `LIS`),
* qu'un **code ville IATA** couvrant tous les aéroports de la métropole en **un seul appel HTTP** :
  * `PAR` → Paris (`CDG`, `ORY`, `BVA`)
  * `LON` → Londres (`LHR`, `LGW`, `STN`, `LTN`, `LCY`)
  * `MIL` → Milan (`MXP`, `LIN`, `BGY`)
  * `ROM` → Rome (`FCO`, `CIA`)
  * `NYC` → New York (`JFK`, `EWR`, `LGA`)

Chaque offre retournée précise ensuite l'aéroport exact de départ/arrivée dans `slices[].origin.iata_code` et `slices[].segments[].origin.iata_code`, ce qui permet à TripMint d'afficher l'aéroport réel à l'utilisateur sans multiplier les appels API.

---

## 5. Mapping Duffel v2 → Modèle Domaine TripMint

| Source Duffel (`data.offers[]`) | Cible TripMint | Détails & garde-fous |
| :--- | :--- | :--- |
| `id` | `FlightOffer.id` | Identifiant unique de l'offre Duffel (`off_...`) |
| `total_amount` (String) | `FlightOffer.totalAmount` (`BigDecimal`) | Obligatoire ; lève `ExternalProviderException` si absent ou non numérique |
| `total_currency` | `FlightOffer.currency` | Fallback `"EUR"` si absent |
| `owner.iata_code` / `owner.name` | `airlineCode` / `airlineName` | Fallbacks `"??"` / `"Unknown Airline"` |
| `expires_at` (ISO-8601 offset) | `FlightOffer.expiresAt` (`Instant`) | `null` si absent ou mal formé |
| `slices[0]` / `slices[1]` | `FlightSlice` (`OUTBOUND` / `INBOUND`) | Ordre de la liste Duffel |
| `slices[].duration` (`PT2H35M`) | `FlightSlice.durationMinutes` | Parsé via `Duration.parse(...)` ; fallback sur la somme des durées des segments |
| `slices[].segments.size() - 1` | `FlightSlice.stops` | Borné à `>= 0` |
| `segments[].operating_carrier.name` | `FlightSegment.operatingCarrierName` | Fallback sur `marketing_carrier.name` |
| `marketing_carrier.iata_code` + `marketing_carrier_flight_number` | `FlightSegment.flightNumber` | Évite la duplication du préfixe (ex. `"ZZ104"` et non `"ZZZZ104"`) |

---

## 6. Gestion des Erreurs, Timeouts et Réponses Vides (`502`, `504` vs `200`)

| Situation côté Duffel | Exception interne (`DuffelFlightAdapter`) | Réponse API TripMint (`GlobalExceptionHandler`) | Pourquoi ce choix ? |
| :--- | :--- | :---: | :--- |
| Offres présentes (`200`/`201`) | *(aucune)* → `List<FlightOffer>` | **`200 OK`** (`offers: [...]`) | Flux nominal |
| Aucune offre trouvée (`offers: []` ou corps `null` / `204`) | *(aucune)* → `List.of()` | **`200 OK`** (`offers: []`, `meta.totalReturned: 0`) | **Pas de `204 No Content`** : TripMint renvoie toujours l'objet `meta` structuré pour que le front-end distingue *« aucun vol sur la route »* de *« tous les vols dépassent le budget »* (`filteredOutByBudget > 0`). |
| Timeout HTTP (`408`, `504`) ou `HttpTimeoutException` / `SocketTimeoutException` | `ProviderTimeoutException` | **`504 Gateway Timeout`** (`ApiError`) | Indique un dépassement de délai fournisseur (action utilisateur : *Réessayer*). |
| Erreur HTTP Duffel (`400`, `401`, `422`, `429`, `500`, `503`), erreur réseau ou JSON invalide | `ExternalProviderException` | **`502 Bad Gateway`** (`ApiError`) | TripMint agit comme passerelle vers un service amont défaillant ; aucun détail technique ou token Duffel n'est exposé au client. |

> **Impact pour `EPIC-F2` (dates flexibles) :**
> * Les appels étant multiples (`<= 7` créneaux), une erreur `ExternalProviderException` ou `ProviderTimeoutException` sur **un seul créneau** est isolée (`meta.failedSlots++`) pour ne pas bloquer les autres créneaux valides.
> * Les codes `502` / `504` ne sont retournés que si **100 % des créneaux** échouent.
> * Le **Pattern Decorator** `CachingFlightProvider` ne met **jamais** une exception en cache, et applique un TTL de `10 min` (< expiration Duffel de ~30 min) pour limiter le rate-limit et la latence.

---

## 7. Routes de Test Natives Duffel Sandbox (Validation Manuelle)

En mode `FLIGHT_PROVIDER_TYPE=duffel` avec un token `duffel_test_...`, Duffel fournit des routes déterministes pour tester tous les scénarios :

| Route | Comportement Duffel Test Mode | Scénario TripMint testé |
| :--- | :--- | :--- |
| `CDG` → `LIS` ou `PAR` → `LIS` | Offres *Duffel Airways* (`ZZ`), vols directs et avec escales | Scénario nominal + filtrage budget + codes villes |
| `LHR` → `DXB` | Vols long-courriers avec escales multiples | Détail multi-segments + filtre `maxStops` |
| `PVD` → `RAI` | 0 offre retournée (`offers: []`) | État vide `200 OK` (`totalReturned: 0`) |
| `STN` → `LHR` | Simule un timeout fournisseur | Traduction `ProviderTimeoutException` → `504 Gateway Timeout` |

---

## 8. Tests Associés

* **Unitaires (`DuffelFlightAdapterTest`) :** mapping nominal, durées ISO-8601 (`PT2H35M`, `PT1D2H`), calcul d'escales, champs optionnels manquants, montants invalides.
* **Intégration HTTP (`DuffelFlightAdapterHttpTest` via `MockRestServiceServer`) :** vérifie l'URL, les headers (`Duffel-Version: v2`, `Bearer`), le payload JSON (`max_connections`), et la traduction des codes `401`/`422`/`500`/`504`/timeout sans appel réseau réel.
* **Aéroports (`DuffelAirportAdapterTest`) :** mapping des suggestions `/places/suggestions` et gestion des réponses partielles/erreurs.
