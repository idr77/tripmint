# PRD-F2 — Recherche de Vols à Dates Flexibles (`EPIC-F2`)

| Champ | Valeur |
| :--- | :--- |
| **EPIC Fonctionnelle** | `EPIC-F2` — Explorer les meilleurs créneaux sur dates flexibles selon un budget (Parcours `P2`, Jalon **V1**, Priorité `P1`) |
| **User Stories Fonctionnelles** | `US-F05`, `US-F06` ([USER_STORIES.md](../USER_STORIES.md)) |
| **EPIC Technique associée** | `EPIC-T3` (`US-T09`, `US-T10`) |
| **Diagrammes UML associés** | [docs/uml/epic-f2-flexible-search.md](../uml/epic-f2-flexible-search.md) |
| **Dépendance stricte** | `EPIC-T2` (`EPIC-F1` mergée et validée dans `develop`) |
| **Statut** | 🟡 Brouillon prêt pour revue (avant implémentation `US-T09` → `US-T10`) |

---

## 1. Contexte, Objectif & Périmètre

### Objectif produit
Permettre à un voyageur disposant de **dates souples** (sans compte utilisateur) de saisir une **fenêtre de dates** et une **durée de séjour** (en jours, optionnelle pour un aller simple), ainsi qu'un **plafond budgétaire optionnel**, afin que TripMint explore automatiquement les créneaux possibles et mette en avant les **départs les plus économiques** avec leur **écart par rapport au budget**.

### Dans le périmètre (`In Scope`)
* Saisie des critères flexibles : `origin` (IATA 3 lettres), `destination` (IATA 3 lettres), `windowStartDate`, `windowEndDate`, `stayDurationDays` (optionnel : si `null` = aller simple sur chaque date de la fenêtre ; si renseigné `1..30` = aller-retour `departureDate + stayDurationDays`), `passengers` (`1..9`), `maxBudget` (optionnel, `EUR`), `cabinClass` (`ECONOMY` par défaut), `maxStops` (`0..3`, optionnel).
* **Moteur combinatoire borné** (`FlexibleDateWindowGenerator`) générant tous les créneaux valides `(departureDate, returnDate)` contenus intégralement dans `[windowStartDate, windowEndDate]`, plafonné à **`MAX_SLOTS = 7` créneaux** (configurable via `tripmint.flexible-search.max-slots: 7`) afin de maîtriser latence et rate-limit fournisseur.
* **Cache applicatif court en mémoire (Pattern Decorator — `CachingFlightProvider`)** enveloppant `FlightProvider` (`TTL = 10 min`, taille max bornée, clé immuable) pour éviter de rappeler Duffel sur un créneau déjà interrogé récemment (y compris si l'utilisateur ajuste uniquement son `maxBudget` ou relance une fenêtre chevauchante).
* **Comparaison et classement des créneaux (`US-F06`) :** pour chaque créneau exploré, conservation de la **meilleure offre** (prix croissant puis durée totale croissante), calcul de `withinBudget` et `budgetDelta` (`bestOffer.totalAmount - maxBudget`), puis tri global des créneaux par prix croissant, durée totale, puis date de départ.
* **Résilience aux échecs partiels :** si un créneau échoue (timeout/erreur ponctuelle Duffel) pendant que d'autres réussissent, retourner `200 OK` avec les créneaux disponibles + compteur `meta.failedSlots` ; retourner `502`/`504` uniquement si **tous** les créneaux échouent.
* **Journalisation BDD :** une seule entrée dans `search_logs` par recherche flexible (ajout de la colonne `search_mode VARCHAR(16) NOT NULL DEFAULT 'FIXED'` via Flyway `V3__add_search_mode_to_search_logs.sql`), toujours **hors `@Transactional`** pendant les appels HTTP externes (`ADR-05`).
* **Interface Angular (`US-T10`) :** bascule `Dates fixes` / `Dates flexibles` sur la page de recherche, tableau comparatif des créneaux (dates, prix, badge économie / dépassement de budget), et réutilisation directe du panneau `FlightOfferDetailComponent` au clic sur un créneau.

### Hors périmètre (`Out of Scope` — reporté explicitement)
* Plage de durée de séjour variable (`minStayDays..maxStayDays`) : reportée pour éviter une explosion combinatoire $N \times M$ sur les quotas fournisseur en V1.
* Parallélisation par **Virtual Threads** : reportée en `EPIC-T6` (`ADR-04`). En V1, les créneaux sont explorés séquentiellement (ou sur un micro-pool fixe borné `<= 2` threads) avec garde-fou sur le temps total.
* Cache distribué **Redis** : inutile en V1 mono-instance (`ADR-07`).
* Sauvegarde des recherches, historique de prix et alertes : `EPIC-F3` (`EPIC-T5`, V2).
* Recherche multi-destinations ou multi-transports (train / hébergement) : `EPIC-F4` (`EPIC-T6`, V3).

---

## 2. Parcours Utilisateur `P2` & Règles Métier

### Scénario nominal (`US-F05` + `US-F06`)
1. L'utilisateur sélectionne le mode **Dates flexibles** sur TripMint.
2. Il saisit `CDG` → `LIS`, fenêtre du `2026-12-10` au `2026-12-20`, durée de séjour `5` jours, `1` passager, budget max `220 €`, et clique sur **Explorer les créneaux**.
3. Le front-end valide la cohérence de la fenêtre (et vérifie que le nombre de créneaux générés ne dépasse pas `7`), affiche un état de chargement explicite (*« Exploration de 6 créneaux en cours… »*) et appelle `POST /api/v1/flights/search/flexible`.
4. Le back-end génère les 6 créneaux valides (`10→15`, `11→16`, `12→17`, `13→18`, `14→19`, `15→20`), interroge `FlightProvider` (via le décorateur de cache `CachingFlightProvider`), filtre par `maxStops`, sélectionne la meilleure offre par créneau, applique le filtrage/calcul `maxBudget`, journalise 1 ligne dans `search_logs` (`search_mode = 'FLEXIBLE'`) et retourne `200 OK`.
5. L'utilisateur compare les créneaux triés du moins cher au plus cher (dates aller/retour, compagnie, durée, escales, prix, badge `−35,50 € sous budget` ou `+12,00 €`), puis clique sur un créneau pour ouvrir le détail complet de l'offre (`FlightOfferDetailComponent`).

### Scénarios alternatifs & cas limites
* **Fenêtre incohérente ou trop large :**
  * `windowEndDate < windowStartDate` → `400 Bad Request` (`fieldErrors.windowEndDate`).
  * `stayDurationDays` supérieur à la largeur de la fenêtre (`windowStartDate + stayDurationDays > windowEndDate`) → 0 créneau générable → `400 Bad Request` (`fieldErrors.stayDurationDays`).
  * Plus de `7` créneaux générés (ex. fenêtre de 15 jours en aller simple, ou 15 jours avec séjour de 5 jours = 11 créneaux) → `400 Bad Request` (`fieldErrors.windowEndDate`: *"Flexible search is limited to 7 date combinations; please narrow your date window"*).
* **Créneaux trouvés mais tous au-dessus du budget :** `200 OK` avec `slots: []`, `meta.filteredOutByBudget > 0`, `meta.cheapestAvailablePrice` et `meta.cheapestAvailableDepartureDate` → l'UI propose un ajustement du budget en 1 clic (même UX que `EPIC-F1`).
* **Aucun vol sur aucun créneau de la fenêtre :** `200 OK` avec `slots: []`, `meta.evaluatedSlots > 0`, `meta.filteredOutByBudget: 0` → message UX dédié.
* **Échec partiel fournisseur (ex. 1 créneau sur 5 en timeout) :** `200 OK` avec les 4 créneaux valides + `meta.failedSlots: 1` → bandeau d'avertissement non bloquant dans l'UI.
* **Échec total fournisseur (tous les créneaux en timeout / erreur) :** `504 Gateway Timeout` (si tous en timeout) ou `502 Bad Gateway` au format `ApiError`.

### Règles de validation métier
| Champ | Contrainte | Code erreur HTTP |
| :--- | :--- | :---: |
| `origin` | Obligatoire, 3 lettres ASCII (`^[A-Z]{3}$`, normalisé en majuscules) | `400` |
| `destination` | Obligatoire, 3 lettres ASCII (`^[A-Z]{3}$`), **différent de `origin`** | `400` |
| `windowStartDate` | Obligatoire, ISO `YYYY-MM-DD`, **>= aujourd'hui (UTC)**, <= aujourd'hui + 330 jours | `400` |
| `windowEndDate` | Obligatoire, ISO `YYYY-MM-DD`, **>= `windowStartDate`**, <= aujourd'hui + 330 jours | `400` |
| `stayDurationDays` | Optionnel (`null` = aller simple), si renseigné : entier `1 <= stayDurationDays <= 30` **et** `windowStartDate + stayDurationDays <= windowEndDate` | `400` |
| Nombre de créneaux générés | `1 <= slotCount <= 7` (`slotCount = (windowEndDate - windowStartDate) - stayDurationDays + 1`, avec `stayDurationDays = 0` en aller simple) | `400` |
| `passengers` | Obligatoire (défaut `1`), entier `1 <= passengers <= 9` | `400` |
| `maxBudget` | Optionnel, décimal strictement positif (`> 0.00`) | `400` |
| `cabinClass` | Optionnel, enum `ECONOMY`, `PREMIUM_ECONOMY`, `BUSINESS`, `FIRST` (défaut `ECONOMY`) | `400` |
| `maxStops` | Optionnel, entier `0 <= maxStops <= 3` | `400` |

---

## 3. Contrat API REST (`POST /api/v1/flights/search/flexible`)

### Choix d'endpoint dédié (plutôt que surcharger `/api/v1/flights/search`)
* **Pourquoi :** séparer les contrats `FlightSearchRequest` (`EPIC-F1`) et `FlexibleFlightSearchRequest` (`EPIC-F2`) conserve des Java `record` strictement typés, des validateurs `@Valid` simples sans combinatoire de champs nullables, et garantit **zéro régression** sur l'endpoint dates fixes (principes **SRP** et **Open/Closed**).

### Requête — `POST /api/v1/flights/search/flexible`
```json
{
  "origin": "CDG",
  "destination": "LIS",
  "windowStartDate": "2026-12-10",
  "windowEndDate": "2026-12-20",
  "stayDurationDays": 5,
  "passengers": 1,
  "maxBudget": 220.00,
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
    "windowStartDate": "2026-12-10",
    "windowEndDate": "2026-12-20",
    "stayDurationDays": 5,
    "passengers": 1,
    "maxBudget": 220.00,
    "provider": "duffel",
    "evaluatedSlots": 6,
    "returnedSlots": 3,
    "filteredOutByBudget": 2,
    "failedSlots": 0,
    "cacheHits": 2,
    "cheapestAvailablePrice": 156.63,
    "cheapestAvailableDepartureDate": "2026-12-12",
    "currency": "EUR",
    "searchedAt": "2026-12-08T10:15:00Z"
  },
  "slots": [
    {
      "departureDate": "2026-12-12",
      "returnDate": "2026-12-17",
      "withinBudget": true,
      "budgetDelta": -63.37,
      "matchingOffersCount": 4,
      "bestOffer": {
        "id": "off_00009htYpSCXrwaB9DnUm0",
        "provider": "duffel",
        "totalAmount": 156.63,
        "currency": "EUR",
        "airlineCode": "ZZ",
        "airlineName": "Duffel Airways",
        "expiresAt": "2026-12-08T10:45:00Z",
        "slices": []
      }
    }
  ]
}
```

> **Convention `budgetDelta` :**
> * `null` si `maxBudget` n'est pas renseigné.
> * Négatif (`-63.37`) si l'offre est **en dessous** du budget (économie de `63,37 €`).
> * `0.00` si l'offre est exactement égale au budget.

### Réponses d'erreur (`ApiError` via `GlobalExceptionHandler`)
| Scénario | HTTP | `error` | Exemple `message` / `fieldErrors` |
| :--- | :---: | :--- | :--- |
| Validation DTO (`@Valid`) ou fenêtre > 7 créneaux | `400` | `Bad Request` | `"Validation failed"` + `fieldErrors` |
| Échec partiel (au moins 1 créneau OK) | `200` | *(aucune)* | `meta.failedSlots > 0` |
| Tous les créneaux échouent en erreur fournisseur | `502` | `Bad Gateway` | `"Flight provider returned an error"` |
| Tous les créneaux échouent en timeout | `504` | `Gateway Timeout` | `"Flight provider timed out"` |

---

## 4. Architecture Technique : Moteur, Decorator Cache & Transactions (`US-T09`)

### 1. Générateur combinatoire pur (`FlexibleDateWindowGenerator`)
* Classe pure sans dépendance Spring ni I/O :
  * Prend `(windowStartDate, windowEndDate, stayDurationDays)` et renvoie une `List<DateSlot>` ordonnée chronologiquement.
  * Pour un aller simple (`stayDurationDays == null`) : `d` de `windowStartDate` à `windowEndDate`, `returnDate = null`.
  * Pour un aller-retour (`stayDurationDays != null`) : `d` de `windowStartDate` à `windowEndDate.minusDays(stayDurationDays)`, `returnDate = d.plusDays(stayDurationDays)`.
  * Formule de cardinalité :
    * Aller simple : `ChronoUnit.DAYS.between(windowStartDate, windowEndDate) + 1`
    * Aller-retour : `ChronoUnit.DAYS.between(windowStartDate, windowEndDate) - stayDurationDays + 1`

### 2. Pattern **Decorator** — `CachingFlightProvider`
* **Pourquoi un Decorator plutôt que `@Cacheable` opaque seul ou Redis ?**
  * Permet d'envelopper **n'importe quelle** implémentation de `FlightProvider` (`DuffelFlightAdapter` ou `StubFlightProvider`) sans modifier son code (principe **Open/Closed**).
  * Zéro dépendance infrastructure externe (pas de Redis en V1 — KISS/YAGNI).
  * Clé immuable `record FlightCacheKey(origin, destination, departureDate, returnDate, passengers, cabinClass, maxStops)` — notez que `maxBudget` n'est **pas** dans la clé : si l'utilisateur change uniquement son budget de `200 €` à `250 €`, **100 % des créneaux sont servis depuis le cache sans aucun appel Duffel !**
  * Garde-fous mémoire : TTL court (`tripmint.cache.flight-offers-ttl: 10m`), capacité bornée (`maxEntries: 200` avec éviction LRU/FIFO thread-safe) et `Clock` injecté pour tester l'expiration sans `Thread.sleep()`.
  * Configuration activable/désactivable (`tripmint.cache.enabled: true`, désactivable dans les tests qui veulent vérifier les appels réels).

### 3. Stratégie d'exécution bornée (respect `ADR-04`)
* En V1, exécution **séquentielle** des `<= 7` créneaux (avec budget temps global configurable, ex. `25s`, pour interrompre l'exploration si le fournisseur est lent et renvoyer les créneaux déjà obtenus).
* **Compromis assumé :** avec `StubFlightProvider` ou le cache chaud, la réponse prend `< 50 ms` ; avec Duffel live à froid sur 7 créneaux (~1–2 s par appel), cela peut prendre 7 à 14 s. Si ce temps devient gênant à l'usage réel, on introduira un petit pool borné (`max 2` appels simultanés) ou les Virtual Threads bornés en `EPIC-T6`.

### 4. Persistance Flyway `V3` & Frontières `@Transactional` (`ADR-05`)
* Migration `V3__add_search_mode_to_search_logs.sql` (SQL standard H2 + PostgreSQL 18) :
  ```sql
  ALTER TABLE search_logs ADD COLUMN search_mode VARCHAR(16) NOT NULL DEFAULT 'FIXED';
  ```
* `FlexibleFlightSearchService.searchFlexible(...)` **n'est PAS `@Transactional`** : toutes les interrogations `FlightProvider` ont lieu sans aucune connexion JDBC ouverte.
* Une fois tous les créneaux agrégés et triés, un seul appel résilient (`try/catch` + `log.warn`) est fait vers `SearchLogService.recordFlexibleSearch(...)` (`@Transactional`, écriture < 5 ms).

---

## 5. Interface Utilisateur Angular (`US-T10`)

* **Bascule de mode dans `FlightSearchPageComponent` :**
  * `searchMode = signal<'fixed' | 'flexible'>('fixed')` (onglets accessibles `role="tablist"` : **Dates fixes** / **Dates flexibles**).
* **Formulaire flexible (Reactive Forms typé) :**
  * Réutilise `origin`, `destination`, `passengers`, `maxBudget`, `cabinClass`, `maxStops`, et remplace `departureDate`/`returnDate` par `windowStartDate`, `windowEndDate`, `stayDurationDays` (vide = aller simple).
  * Validateur cross-field dédié affichant en temps réel le nombre de créneaux calculés (ex. `6 créneaux à explorer / max 7`) et bloquant la soumission au-delà de `7` créneaux avant même l'appel réseau.
* **Affichage comparatif des créneaux (`US-F06`) :**
  * Liste/cartes triées par prix croissant mettant en évidence :
    * Badge **Meilleur prix** sur le 1er créneau,
    * Plage de dates (`12 déc. → 17 déc. · 5 jours`),
    * Compagnie, durée totale, escales,
    * Prix total + badge d'écart budget (`−63,37 € sous budget` en vert),
    * Bandeau d'info discret si `meta.failedSlots > 0` (*« 1 créneau n'a pas pu être interrogé »*).
  * Clic sur un créneau → ouvre **`FlightOfferDetailComponent`** (déjà existant dans `EPIC-F1`) avec `slot.bestOffer`, sans aucun appel HTTP supplémentaire.

---

## 6. Matrice de Tests Exigée (`AGENTS.md` §3)

| Type | Cible | Cas de tests obligatoires |
| :--- | :--- | :--- |
| **Unitaire Back** | `FlexibleDateWindowGenerator` | Aller simple (1 jour, 7 jours), aller-retour (fenêtre exacte = durée séjour → 1 créneau, fenêtre 10 jours / séjour 5 jours → 6 créneaux), cas limites (`windowEnd < windowStart`, séjour > fenêtre, dépassement `> 7` créneaux) |
| **Unitaire Back** | `CachingFlightProvider` | Cache miss puis cache hit (provider appelé 1 seule fois), expiration TTL via `Clock` fixe, éviction au-delà de `maxEntries`, indépendance de `maxBudget` (hit même si budget modifié), pas de mise en cache d'une exception |
| **Unitaire Back** | `FlexibleFlightSearchService` | Sélection meilleure offre par créneau, calcul `budgetDelta` & `withinBudget`, filtrage `maxBudget`, tri prix → durée → date, échec partiel (1 créneau timeout, autres OK → `200` + `failedSlots=1`), échec total (tous timeout → `ProviderTimeoutException`, tous erreur → `ExternalProviderException`), résilience si `SearchLogService` échoue |
| **Intégration Web** | `FlightSearchControllerWebMvcTest` | `POST /api/v1/flights/search/flexible` : `200 OK`, `400` sur fenêtre `> 7` créneaux / `stayDurationDays` trop grand / `origin == destination`, `502`/`504` formatés en `ApiError` |
| **Intégration Complète** | `FlightSearchControllerIntegrationTest` | Exécution Flyway `V1` + `V2` + `V3`, scénario complet flexible avec `StubFlightProvider` (incluant variation de prix réaliste par jour dans le Stub), vérification de l'insertion `search_mode='FLEXIBLE'` dans `search_logs` |
| **Unitaire Front (Vitest)** | `FlightSearchService` + `FlightSearchPageComponent` | Bascule mode fixe ↔ flexible, calcul temps réel du nombre de créneaux & blocage `> 7`, appel `POST /api/v1/flights/search/flexible`, affichage des créneaux + `budgetDelta`, bandeau `failedSlots`, ouverture `FlightOfferDetailComponent` depuis un créneau |

---

## 7. Points à Valider avant de démarrer `US-T09`

1. **Plafond `MAX_SLOTS = 7` :** est-ce un bon compromis pour la V1 (permet une fenêtre d'une semaine en aller simple ou 11 jours pour un séjour de 5 jours tout en restant rapide sur Duffel) ?
2. **Exécution séquentielle vs micro-pool (2 threads) :** OK pour démarrer en séquentiel simple (+ cache Decorator) en `US-T09`, quitte à n'introduire la concurrence que si la latence réelle sur Duffel dépasse 10 s ?
3. **Variation tarifaire dans `StubFlightProvider` :** OK pour ajouter une légère variation déterministe selon le jour de la semaine dans `StubFlightProvider` (ex. mardi/mercredi moins chers que vendredi/dimanche) afin que la comparaison des créneaux flexibles soit réaliste même hors ligne ?
