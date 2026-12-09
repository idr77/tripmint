# PRD-F2 — Recherche de Vols à Dates Flexibles (`EPIC-F2`)

| Champ | Valeur |
| :--- | :--- |
| **EPIC Fonctionnelle** | `EPIC-F2` — Explorer les meilleurs créneaux sur dates flexibles selon un budget (Parcours `P2`, Jalon **V1**, Priorité `P1`) |
| **User Stories Fonctionnelles** | `US-F05`, `US-F06` ([USER_STORIES.md](../USER_STORIES.md)) |
| **EPIC Technique associée** | `EPIC-T3` (`US-T09`, `US-T10`) |
| **Diagrammes UML associés** | [docs/uml/epic-f2-flexible-search.md](../uml/epic-f2-flexible-search.md) |
| **Documentation fournisseur** | [docs/providers/DUFFEL.md](../providers/DUFFEL.md) |
| **Dépendance stricte** | `EPIC-T2` (`EPIC-F1` ✅ mergée dans `develop`) |
| **Statut** | 🟢 Validée après challenge fonctionnel (prête pour `US-T09` → `US-T10`) |

---

## 1. Contexte, Objectif & Périmètre

### Objectif produit
Permettre à un voyageur disposant de **dates souples** (sans compte utilisateur) de saisir une **période de disponibilité globale** (`windowStartDate` → `windowEndDate`, **date de retour incluse**) et une **durée de séjour** (en jours, optionnelle pour un aller simple), ainsi qu'un **plafond budgétaire optionnel**, afin que TripMint explore automatiquement les créneaux possibles et mette en avant les **départs les plus économiques respectant son budget**.

### Dans le périmètre (`In Scope`)
* Saisie des critères flexibles : `origin` (code **aéroport ou ville IATA** 3 lettres, ex. `CDG`, `ORY` ou `PAR` pour tous les aéroports de Paris), `destination` (code aéroport ou ville IATA 3 lettres), `windowStartDate`, `windowEndDate` (**date limite de retour incluse** en aller-retour, ou dernière date de départ en aller simple), `stayDurationDays` (optionnel : si `null` = aller simple sur chaque date de la fenêtre ; si renseigné `1..30` = aller-retour `departureDate + stayDurationDays <= windowEndDate`), `passengers` (`1..9`), `maxBudget` (optionnel, `EUR`), `cabinClass` (`ECONOMY` par défaut), `maxStops` (`0..3`, optionnel).
* **Support natif des codes villes IATA (`PAR`, `LON`, `MIL`, `ROM`, `NYC`) :** permet de couvrir le besoin « partir d'un aéroport différent dans une métropole » en **un seul appel fournisseur** (sans explosion combinatoire), avec affichage de l'aéroport réel de départ sur chaque carte et panachage réaliste (`CDG`/`ORY`) dans `StubFlightProvider`.
* **Moteur combinatoire borné** (`FlexibleDateWindowGenerator`) générant tous les créneaux valides `(departureDate, returnDate)` contenus intégralement dans `[windowStartDate, windowEndDate]`, plafonné à **`MAX_SLOTS = 7` créneaux** (configurable via `tripmint.flexible-search.max-slots: 7`) afin de maîtriser latence et rate-limit fournisseur.
* **Cache applicatif court en mémoire (Pattern Decorator — `CachingFlightProvider`)** enveloppant `FlightProvider` (`TTL = 10 min`, taille max bornée, clé immuable) pour éviter de rappeler Duffel sur un créneau déjà interrogé récemment (y compris si l'utilisateur ajuste uniquement son `maxBudget`, relance une fenêtre chevauchante, ou clique sur *« Voir toutes les offres de cette date »*).
* **Comparaison, filtrage budget strict et classement des créneaux (`US-F06`) :** pour chaque créneau exploré, conservation de la **meilleure offre** (prix croissant puis durée totale croissante), **filtrage serveur strict `<= maxBudget`** (cohérent avec `EPIC-F1` pour ne pas alourdir l'UI d'offres hors budget), calcul de `budgetDelta` (`bestOffer.totalAmount - maxBudget`, toujours `<= 0.00`), puis tri global des créneaux retenus par prix croissant, durée totale, puis date de départ.
* **Résilience aux échecs partiels :** si un créneau échoue (timeout/erreur ponctuelle Duffel) pendant que d'autres réussissent, retourner `200 OK` avec les créneaux disponibles + compteur `meta.failedSlots` ; retourner `502`/`504` uniquement si **tous** les créneaux échouent.
* **Journalisation BDD enrichie (historique & analytics) :** une seule entrée dans `search_logs` par recherche via Flyway `V3__extend_search_logs_for_flexible_search.sql` ajoutant `search_mode`, `stay_duration_days` et `cheapest_price` (également renseigné en mode `FIXED` pour homogénéiser l'historique), toujours **hors `@Transactional`** pendant les appels HTTP externes (`ADR-05`).
* **Interface Angular (`US-T10`) :** bascule `Dates fixes` / `Dates flexibles` sur la page de recherche, suggestions de codes villes IATA, aperçu dynamique des créneaux générés, tableau comparatif des créneaux sous budget (dates, aéroport réel, prix, badge d'économie), ouverture directe de `FlightOfferDetailComponent` et bouton **« Voir toutes les offres de cette date »** basculant vers l'onglet dates fixes pré-rempli.

### Hors périmètre (`Out of Scope` — reporté explicitement)
* **Multi-aéroports explicites inter-villes** (ex. `origins: ["LYS", "GVA"]` ou `["MRS", "NCE"]`) et vols *open-jaw* (départ `CDG`, retour `ORY`) : reportés en V2 pour éviter une explosion combinatoire `aéroports × créneaux` en V1 (les métropoles multi-aéroports étant déjà couvertes nativement par les codes villes IATA `PAR`, `LON`, etc.).
* Plage de durée de séjour variable (`minStayDays..maxStayDays`) : reportée pour éviter une explosion combinatoire $N \times M$ sur les quotas fournisseur en V1.
* Parallélisation par **Virtual Threads** : reportée en `EPIC-T6` (`ADR-04`). En V1, les créneaux sont explorés séquentiellement avec garde-fou sur le temps total.
* Cache distribué **Redis** : inutile en V1 mono-instance (`ADR-07`).
* Sauvegarde des recherches, historique de prix dédié, compte utilisateur et alertes : `EPIC-F3` (`EPIC-T5`, V2).
* Recherche multi-destinations ou multi-transports (train / hébergement) : `EPIC-F4` (`EPIC-T6`, V3).

---

## 2. Parcours Utilisateur `P2` & Règles Métier

### Scénario nominal (`US-F05` + `US-F06`)
1. L'utilisateur sélectionne le mode **Dates flexibles** sur TripMint.
2. Il saisit `PAR` (ou `CDG`) → `LIS`, période de disponibilité du `2026-12-10` au `2026-12-20` (retour inclus), durée de séjour `5` jours, `1` passager, budget max `220 €`. L'UI affiche en direct *« 6 créneaux à explorer (du 10→15 au 15→20 déc.) »*, puis il clique sur **Explorer les créneaux**.
3. Le front-end valide la cohérence de la fenêtre (`<= 7` créneaux), affiche un état de chargement explicite (*« Exploration de 6 créneaux en cours… »*) et appelle `POST /api/v1/flights/search/flexible`.
4. Le back-end génère les 6 créneaux valides (`10→15`, `11→16`, `12→17`, `13→18`, `14→19`, `15→20`), interroge `FlightProvider` (via le décorateur de cache `CachingFlightProvider`), filtre par `maxStops`, sélectionne la meilleure offre par créneau, filtre strictement les créneaux `<= maxBudget` (et calcule `budgetDelta`), journalise 1 ligne dans `search_logs` (`search_mode = 'FLEXIBLE'`, `stay_duration_days = 5`, `cheapest_price = 156.63`) et retourne `200 OK`.
5. L'utilisateur compare uniquement les créneaux respectant son budget, triés du moins cher au plus cher (dates aller/retour, aéroport réel de départ, compagnie, durée, escales, prix, badge `−63,37 € sous budget`). Il peut cliquer sur un créneau pour ouvrir le détail de `bestOffer` (`FlightOfferDetailComponent`) **ou** cliquer sur **« Voir toutes les offres de cette date »** pour basculer vers le mode dates fixes pré-rempli (servi instantanément par le cache).

### Scénarios alternatifs & cas limites
* **Fenêtre incohérente ou trop large :**
  * `windowEndDate < windowStartDate` → `400 Bad Request` (`fieldErrors.windowEndDate`).
  * `stayDurationDays` supérieur à la largeur de la fenêtre (`windowStartDate + stayDurationDays > windowEndDate`) → 0 créneau générable → `400 Bad Request` (`fieldErrors.stayDurationDays`).
  * Plus de `7` créneaux générés (ex. fenêtre de 15 jours en aller simple, ou 15 jours avec séjour de 5 jours = 11 créneaux) → `400 Bad Request` (`fieldErrors.windowEndDate`: *"Flexible search is limited to 7 date combinations; please narrow your date window"*).
* **Créneaux trouvés mais tous au-dessus du budget :** `200 OK` avec `slots: []`, `meta.filteredOutByBudget > 0`, `meta.cheapestAvailablePrice` et `meta.cheapestAvailableDepartureDate` → l'UI n'affiche pas d'offres hors budget et propose un ajustement du budget en 1 clic (même UX que `EPIC-F1`).
* **Aucun vol sur aucun créneau de la fenêtre :** `200 OK` avec `slots: []`, `meta.evaluatedSlots > 0`, `meta.filteredOutByBudget: 0` → message UX dédié.
* **Échec partiel fournisseur (ex. 1 créneau sur 5 en timeout) :** `200 OK` avec les 4 créneaux valides + `meta.failedSlots: 1` → bandeau d'avertissement non bloquant dans l'UI.
* **Échec total fournisseur (tous les créneaux en timeout / erreur) :** `504 Gateway Timeout` (si tous en timeout) ou `502 Bad Gateway` au format `ApiError`.

### Règles de validation métier
| Champ | Contrainte | Code erreur HTTP |
| :--- | :--- | :---: |
| `origin` | Obligatoire, code aéroport ou ville IATA 3 lettres ASCII (`^[A-Z]{3}$`, normalisé en majuscules, ex. `CDG`, `PAR`) | `400` |
| `destination` | Obligatoire, code aéroport ou ville IATA 3 lettres ASCII (`^[A-Z]{3}$`), **différent de `origin`** | `400` |
| `windowStartDate` | Obligatoire, ISO `YYYY-MM-DD`, **>= aujourd'hui (UTC)**, <= aujourd'hui + 330 jours | `400` |
| `windowEndDate` | Obligatoire, ISO `YYYY-MM-DD`, **>= `windowStartDate`**, <= aujourd'hui + 330 jours (date de retour incluse) | `400` |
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
  "origin": "PAR",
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
    "origin": "PAR",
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
    "searchedAt": "2026-12-09T14:15:00Z"
  },
  "slots": [
    {
      "departureDate": "2026-12-12",
      "returnDate": "2026-12-17",
      "budgetDelta": -63.37,
      "matchingOffersCount": 4,
      "bestOffer": {
        "id": "off_00009htYpSCXrwaB9DnUm0",
        "provider": "duffel",
        "totalAmount": 156.63,
        "currency": "EUR",
        "airlineCode": "ZZ",
        "airlineName": "Duffel Airways",
        "expiresAt": "2026-12-09T14:45:00Z",
        "slices": []
      }
    }
  ]
}
```

> **Convention `budgetDelta` (filtrage strict) :**
> * Tous les créneaux présents dans `slots[]` respectent `bestOffer.totalAmount <= maxBudget` (pas de champ `withinBudget` redondant).
> * `budgetDelta` vaut `null` si `maxBudget` n'est pas renseigné.
> * Négatif (`-63.37`) si l'offre est **en dessous** du budget (économie de `63,37 €`), ou `0.00` si égale au budget.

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
* Migration `V3__extend_search_logs_for_flexible_search.sql` (SQL standard H2 `MODE=PostgreSQL` + PostgreSQL 18) pour préparer l'historique et l'analyse produit :
  ```sql
  ALTER TABLE search_logs ADD COLUMN search_mode VARCHAR(16) NOT NULL DEFAULT 'FIXED';
  ALTER TABLE search_logs ADD COLUMN stay_duration_days INTEGER;
  ALTER TABLE search_logs ADD COLUMN cheapest_price NUMERIC(10, 2);
  ```
* **Convention de stockage `search_logs` :**
  * Mode `FIXED` (`EPIC-F1`) : `search_mode = 'FIXED'`, `departure_date`, `return_date`, `stay_duration_days = NULL`, `cheapest_price = cheapestAvailablePrice` (prix le plus bas observé avant filtre budget, ou `NULL` si 0 vol).
  * Mode `FLEXIBLE` (`EPIC-F2`) : `search_mode = 'FLEXIBLE'`, `departure_date = windowStartDate`, `return_date = windowEndDate`, `stay_duration_days = request.stayDurationDays()`, `cheapest_price = cheapestAvailablePrice`.
* `FlexibleFlightSearchService.searchFlexible(...)` **n'est PAS `@Transactional`** : toutes les interrogations `FlightProvider` ont lieu sans aucune connexion JDBC ouverte.
* Une fois tous les créneaux agrégés et triés, un seul appel résilient (`try/catch` + `log.warn`) est fait vers `SearchLogService.recordFlexibleSearch(...)` (`@Transactional`, écriture < 5 ms).

### 5. Enrichissement de `StubFlightProvider` (dev hors ligne & CI)
* Variation déterministe du prix selon le jour de la semaine (ex. mardi/mercredi plus économiques que vendredi/dimanche) afin que le classement des créneaux flexibles soit réaliste sans appel réseau.
* Support réaliste des **codes villes IATA** : pour `origin = "PAR"` (ou `LON`), générer des offres panachées au départ de `CDG` et `ORY` (ou `LHR` / `LGW`) afin de valider l'affichage de l'aéroport réel côté UI.

---

## 5. Interface Utilisateur Angular (`US-T10`)

* **Bascule de mode dans `FlightSearchPageComponent` :**
  * `searchMode = signal<'fixed' | 'flexible'>('fixed')` (onglets accessibles `role="tablist"` : **Dates fixes** / **Dates flexibles**).
* **Formulaire flexible (Reactive Forms typé) :**
  * Réutilise `origin`, `destination`, `passengers`, `maxBudget`, `cabinClass`, `maxStops`, et remplace `departureDate`/`returnDate` par `windowStartDate`, `windowEndDate`, `stayDurationDays` (vide = aller simple).
  * **Guidage codes villes IATA :** libellé explicite *« Ville ou aéroport (ex. PAR, CDG, ORY) »* + suggestions rapides de métropoles multi-aéroports (`PAR — Paris (tous)`, `LON — Londres (tous)`, `NYC — New York (tous)`).
  * **Clarté sur `windowEndDate` :** mention explicite *« Période de disponibilité (date de retour incluse) »* + validateur cross-field affichant en direct l'aperçu des créneaux générés (ex. *« 6 créneaux à explorer : du 10→15 au 15→20 déc. (max 7) »*) et bloquant la soumission au-delà de `7` créneaux.
* **Affichage comparatif des créneaux (`US-F06`) :**
  * Liste/cartes triées par prix croissant (uniquement les créneaux respectant `maxBudget`) mettant en évidence :
    * Badge **Meilleur prix** sur le 1er créneau,
    * Plage de dates (`12 déc. → 17 déc. · 5 jours`),
    * **Aéroport réel** de départ/arrivée issu de `bestOffer.slices[0]` (ex. `ORY → LIS` lors d'une recherche `PAR`),
    * Compagnie, durée totale, escales,
    * Prix total + badge d'économie (`−63,37 € sous budget` en vert),
    * Bandeau d'info discret si `meta.failedSlots > 0` (*« 1 créneau n'a pas pu être interrogé »*).
  * Deux actions directes sur chaque créneau :
    1. **Voir le détail** → ouvre **`FlightOfferDetailComponent`** (existant `EPIC-F1`) avec `slot.bestOffer`, sans appel HTTP supplémentaire.
    2. **Voir toutes les offres de cette date** (si `matchingOffersCount > 1`) → bascule vers l'onglet **Dates fixes** pré-rempli avec `(origin, destination, departureDate, returnDate, ...)` et lance la recherche (servie instantanément par `CachingFlightProvider`).

---

## 6. Matrice de Tests Exigée (`AGENTS.md` §3)

| Type | Cible | Cas de tests obligatoires |
| :--- | :--- | :--- |
| **Unitaire Back** | `FlexibleDateWindowGenerator` | Aller simple (1 jour, 7 jours), aller-retour (fenêtre exacte = durée séjour → 1 créneau, fenêtre 10 jours / séjour 5 jours → 6 créneaux), cas limites (`windowEnd < windowStart`, séjour > fenêtre, dépassement `> 7` créneaux) |
| **Unitaire Back** | `CachingFlightProvider` | Cache miss puis cache hit (provider appelé 1 seule fois), expiration TTL via `Clock` fixe, éviction au-delà de `maxEntries`, indépendance de `maxBudget` (hit même si budget modifié), pas de mise en cache d'une exception |
| **Unitaire Back** | `FlexibleFlightSearchService` | Sélection meilleure offre par créneau, filtrage strict `<= maxBudget` + calcul `budgetDelta <= 0`, tri prix → durée → date, échec partiel (1 créneau timeout, autres OK → `200` + `failedSlots=1`), échec total (tous timeout → `ProviderTimeoutException`, tous erreur → `ExternalProviderException`), résilience si `SearchLogService` échoue |
| **Intégration Web** | `FlightSearchControllerWebMvcTest` | `POST /api/v1/flights/search/flexible` : `200 OK`, `400` sur fenêtre `> 7` créneaux / `stayDurationDays` trop grand / `origin == destination`, `502`/`504` formatés en `ApiError` |
| **Intégration Complète** | `FlightSearchControllerIntegrationTest` | Exécution Flyway `V1` + `V2` + `V3`, scénario complet flexible avec `StubFlightProvider` (variation de prix par jour + code ville `PAR` renvoyant `CDG`/`ORY`), vérification de l'insertion `search_mode='FLEXIBLE'`, `stay_duration_days` et `cheapest_price` dans `search_logs` (ainsi que `cheapest_price` en mode `FIXED`) |
| **Unitaire Front (Vitest)** | `FlightSearchService` + `FlightSearchPageComponent` | Bascule mode fixe ↔ flexible, aperçu temps réel des créneaux & blocage `> 7`, appel `POST /api/v1/flights/search/flexible`, affichage des créneaux sous budget + `budgetDelta` + aéroport réel, bandeau `failedSlots`, ouverture `FlightOfferDetailComponent` et bascule « Voir toutes les offres de cette date » |

---

## 7. Décisions Produit & Techniques Validées (avant `US-T09`)

| Sujet | Décision validée | Rationale |
| :--- | :--- | :--- |
| **Filtrage budget** | Filtrage strict `<= maxBudget` (suppression de `withinBudget`, `budgetDelta <= 0`) | Cohérence avec `EPIC-F1` ; ne pas alourdir l'UI avec des créneaux hors budget. |
| **Aéroport alternatif au départ** | **Codes villes IATA** (`PAR`, `LON`, `NYC`…) dès la V1 ; multi-aéroports inter-villes (`LYS` + `GVA`) reportés en V2 | Couvre les métropoles multi-aéroports en 1 seul appel Duffel sans explosion combinatoire. |
| **Sémantique `windowEndDate`** | Date de **retour incluse** (`departureDate + stayDurationDays <= windowEndDate`) | Correspond à la période globale de congés ; levée d'ambiguïté via wording + aperçu dynamique des créneaux dans l'UI. |
| **Enrichissement `search_logs` (`V3`)** | Ajout de `search_mode`, `stay_duration_days` et `cheapest_price` (renseigné aussi en `FIXED`) | Prépare l'historique et les analyses produit/tarifaires sans complexifier la transaction courte. |
| **Plafond & exécution** | `MAX_SLOTS = 7`, exécution séquentielle + Decorator `CachingFlightProvider` (`TTL = 10 min`) | Respecte `ADR-04` (KISS, pas de concurrence/Virtual Threads avant `EPIC-T6`). |
