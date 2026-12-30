# PRD-F11 — Intelligence, Multi-étapes, Collaboratif & Performance (`EPIC-F11`)

| Champ | Valeur |
| :--- | :--- |
| **EPIC Fonctionnelle** | `EPIC-F11` — Expérience augmentée, planification de groupe, multi-étapes & robustesse produit (Jalon **V7**) |
| **User Stories couvertes** | `US-F43` (`#46`), `US-F44` (`#47`), `US-F45` (`#48`), `US-F46` (`#49`), `US-F47` (`#50`), `US-F48` (`#51`), `US-F49` (`#52`), `US-F50` (`#53`) |
| **EPIC Technique associée** | `EPIC-T13` (`US-T53` → `US-T60`) |
| **Dépendances** | `EPIC-F10` (`PRD-F10.md` — vagues 1 & 2 livrées sur `feature/epic-f10-wave2`) |
| **Statut** | ⚪ Planifié — prêt pour découpage et implémentation en 2 vagues |

---

## 1. Objectif Produit

Après avoir bouclé le comparateur multi-modal (`EPIC-F4`→`F8`), l'i18n (`EPIC-F9`) et l'aide à la décision complète (`EPIC-F10`), **`EPIC-F11`** vise à faire passer TripMint d'un comparateur avancé à un **véritable copilote de voyage collaboratif, rapide et observable** :

1. **Assistant en langage naturel (`US-F43`)** — `P1` · `M`
2. **Itinéraires multi-étapes (« Multi-city / Road-trip ») (`US-F44`)** — `P2` · `L`
3. **Carte interactive des destinations (`/discover`) (`US-F45`)** — `P1` · `M`
4. **Alertes intelligentes & résumé hebdomadaire (`US-F46`)** — `P1` · `M`
5. **Voyage en groupe & vote sur Trip Board (`US-F47`)** — `P1` · `M`
6. **Budget séjour complet : activités & restauration (`US-F48`)** — `P2` · `S`
7. **Mode PWA / Hors-ligne & performance bundle `< 500 kB` (`US-F49`)** — `P1` · `M`
8. **Observabilité & qualité des tarifs live (`US-F50`)** — `P2` · `M`

---

## 2. Spécifications Fonctionnelles & Règles Métier

### 2.1 `US-F43` — Assistant de recherche en langage naturel (`P1` · `M`)
* **Besoin :** saisir une phrase libre FR/EN (ex. *« Un week-end pas cher au soleil en mai depuis Lyon, train ou avion < 250 € »*) et pré-remplir automatiquement le formulaire `/search` ou `/discover`.
* **Architecture (`QueryParserStrategy`) :**
  * Implémentation par défaut **déterministe et sans appel externe** (`RuleBasedQueryParser`) : extraction de l'origine/destination (alias villes FR/EN + codes IATA), budget plafond (`< 250 €`, `moins de 200`), mois/période/week-end, modes (`train`, `bus`, `avion`, `vol`), durée et nombre de passagers.
  * Point d'extension `QueryParserStrategy` permettant de brancher un parseur LLM optionnel via flag de configuration, sans bloquer le mode hors-ligne ni imposer de clé API.
* **Contrat API :** `POST /api/v1/search/parse` (public, stateless) renvoyant `ParsedSearchIntent` (`targetRoute`: `search` | `discover`, critères extraits, `confidence`, `unmatchedTerms`).
* **UI :** barre d'intention compacte sur `/` et `/search` affichant les critères reconnus en chips éditables avant soumission.

### 2.2 `US-F44` — Itinéraires multi-étapes (« Multi-city / Road-trip ») (`P2` · `L`)
* **Besoin :** enchaîner 2 à 3 destinations séquentielles (ex. `PAR → BCN → MAD → PAR`) avec budget global et export `.ics` unifié.
* **Règles métier :**
  * Maximum **4 tronçons** (`legs` : origine, destination, date aller) afin de borner les appels fournisseurs (KISS / quota).
  * Validation stricte : dates croissantes ou égales, `origin != destination` par tronçon.
  * Fan-out en Virtual Threads bornés (`Semaphore(4)`), appelant `TripCompareService.compare(...)` par tronçon et calculant la meilleure combinaison sous budget global (total prix, durée cumulée, CO₂ total).
* **Contrat API :** `POST /api/v1/trips/multi-city` (public, sans `@Transactional`).
* **UI :** mode dédié ou route lazy `/multi-city`, timeline visuelle des étapes et réutilisation de `TripExportChecklistComponent` pour exporter tout le road-trip en **un seul fichier `.ics`**.

### 2.3 `US-F45` — Carte interactive des destinations (`/discover`) (`P1` · `M`)
* **Besoin :** visualiser sur une carte les destinations accessibles retournées par `POST /api/v1/discover`, avec marqueurs colorés par prix et filtres rapides (*Train direct < 4 h*, *Soleil / Sud*, *Budget < 150 €*).
* **Règles métier :**
  * Enrichissement de `DiscoverDestinationOption` avec `latitude`, `longitude`, `tags` (ex. `SUN`, `CITY`, `COAST`) pour les villes du catalogue (ou géocodage `TransitousGeocoderService` en fallback).
  * Bascule Liste ↔ Carte sur `/discover` (Leaflet/OpenStreetMap chargé en lazy-loading pour préserver le chunk initial Angular).
  * Clic sur un marqueur → aperçu prix / mode gagnant / CO₂ + bouton « Explorer ce trajet » vers `/search`.

### 2.4 `US-F46` — Alertes intelligentes & résumé hebdomadaire (`P1` · `M`)
* **Besoin :** recevoir des alertes plus pertinentes sans spam :
  * **Règle « plus bas des 30 j »** : déclencher une alerte même sans `targetPrice` strict si le prix observé atteint le minimum sur 30 jours (avec au moins 5 relevés).
  * **Prix cible par mode** (`preferredModes` optionnel sur `saved_searches` : ex. alerter seulement pour `TRAIN`).
  * **Digest hebdomadaire** (`@Scheduled` optionnel désactivé par défaut) envoyant un récapitulatif des favoris via le canal `AFTER_COMMIT` (`WebhookAlertNotifier`).
* **BDD :** migration Flyway `V8__extend_saved_searches_smart_alerts.sql` (colonnes nullables rétrocompatibles `alert_on_lowest_30d`, `preferred_modes`, compatible H2 `MODE=PostgreSQL` et PostgreSQL 18).

### 2.5 `US-F47` — Voyage en groupe & vote sur Trip Board (`P1` · `M`)
* **Besoin :** permettre aux amis invités sur `/boards/shared/:token` de voter 👍/👎 sur les options d'un Trip Board (pseudo/emoji sans compte obligatoire) et mettre en évidence l'option gagnante.
* **BDD :** migration Flyway `V8` ou `V9` créant `trip_board_votes` (`id`, `item_id` FK `ON DELETE CASCADE`, `voter_name VARCHAR(40)`, `vote SMALLINT` `-1`/`+1`, `created_at`, contrainte unique `(item_id, voter_name)`).
* **API :**
  * `POST /api/v1/boards/public/{shareToken}/items/{itemId}/vote` (public, validation `voterName` non vide et `vote ∈ {-1, 1}`, upsert idempotent).
  * `TripBoardItemResponse` enrichi avec `upvotes`, `downvotes`, `scoreVotes` (rétrocompatible).
* **UI :** boutons 👍/👎 sur `/boards/shared/:token` et `/boards`, badge « Choix du groupe » sur l'item en tête.

### 2.6 `US-F48` — Budget séjour complet : activités & restauration (`P2` · `S`)
* **Besoin :** estimer un budget journalier *hors transport et hébergement* (repas, transports locaux, visites) par destination et par gamme (`BUDGET` / `STANDARD` / `COMFORT`) pour afficher le **vrai coût tout compris**.
* **Règles métier :**
  * Table de coefficients indicatifs par destination (fallback moyenne européenne), calcul pur côté client (`daily-living-cost.utils.ts`) sur le même principe que `hidden-costs.utils.ts` (`US-F40`).
  * Toggle désactivé par défaut dans `TripCompareResultsComponent` et `/discover`, compatible avec le recalcul `maxBudget`.

### 2.7 `US-F49` — Mode PWA / Hors-ligne & performance bundle `< 500 kB` (`P1` · `M`)
* **Besoin :** consultation fluide sur mobile, accès hors ligne aux Trip Boards, checklists et exports `.ics` dans le train/avion, et retour du chunk initial Angular sous le budget **`500 kB`** (actuellement `611.02 kB`).
* **Actions techniques :**
  * Passer `FlightSearchPageComponent`, `SavedSearchesPageComponent`, `AlertsPageComponent`, `HistoryPageComponent` et `LandingPageComponent` en `loadComponent` (lazy-loading par route).
  * Ajouter `manifest.webmanifest`, icônes PWA et Service Worker léger (caching des assets statiques + lecture hors ligne des dernières réponses Trip Board / checklists).
  * Rétablir un budget Angular propre (`initial` ≤ `500 kB` sans warning).

### 2.8 `US-F50` — Observabilité & qualité des tarifs live (`P2` · `M`)
* **Besoin :** suivre la santé réelle des fournisseurs (`SerpAPI`, `Travelpayouts`, `Duffel`, `Transitous`, `Overpass`), anticiper l'épuisement des quotas gratuits et mesurer le taux de cache hit et de fallback.
* **Règles métier :**
  * Compteurs thread-safe en mémoire (`ProviderMetricsRegistry` : `requests`, `successes`, `failures`, `cacheHits`, `fallbacks`, `avgLatencyMs`, `quotaWarning`).
  * Endpoint `GET /api/v1/ops/metrics` (protégé par rôle `ADMIN` ou flag local/dev) + alerte `WARN` automatique à 80 % du quota mensuel configuré.
  * Mini-vue Angular lazy `/ops/metrics` affichant jauges de quota, taux de cache et fraîcheur par fournisseur.

---

## 3. Compromis & Garde-fous (KISS / YAGNI)

| Sujet | Décision |
| :--- | :--- |
| **Langage naturel (`US-F43`)** | Parseur déterministe par défaut (zéro coût token, rapide, 100 % testable) ; LLM uniquement en extension optionnelle derrière `QueryParserStrategy`. |
| **Multi-étapes (`US-F44`)** | Borné strictement à 4 tronçons pour maîtriser latence et quotas externes. |
| **Votes publics (`US-F47`)** | Pseudo libre + contrainte unique `(item_id, voter_name)` (suffisant pour un groupe d'amis sans imposer la création de compte). |
| **Budget séjour (`US-F48`)** | Grille forfaitaire transparente côté client, désactivée par défaut (zéro migration BDD). |
| **Numérotation Flyway** | Vérifier l'ordre exact `V8` (`US-F46`) puis `V9` (`US-F47`) pour éviter tout conflit si les deux sont développées en parallèle. |

---

## 4. Matrice Technique (`EPIC-T13`) & Vagues recommandées

| US Tech | Sert | Priorité | Charge | Vague | Contenu |
| :--- | :---: | :---: | :---: | :---: | :--- |
| **`US-T53`** | `US-F43` | `P1` | `M` | **Vague 1** | `QueryParserStrategy`, `RuleBasedQueryParser`, `POST /api/v1/search/parse`, barre d'intention UI + tests |
| **`US-T55`** | `US-F45` | `P1` | `M` | **Vague 1** | Coordonnées/tags dans `DiscoverService`, vue carte Leaflet lazy sur `/discover` + tests |
| **`US-T57`** | `US-F47` | `P1` | `M` | **Vague 1** | Flyway `V9__create_trip_board_votes.sql`, endpoint vote public idempotent, badges vote UI + tests |
| **`US-T58`** | `US-F48` | `P2` | `S` | **Vague 1** | `daily-living-cost.utils.ts`, toggle coût quotidien dans `TripCompareResultsComponent` + tests |
| **`US-T59`** | `US-F49` | `P1` | `M` | **Vague 1** | Lazy-loading complet des routes (`initial < 500 kB`), `manifest.webmanifest` + Service Worker PWA + vérif build |
| **`US-T54`** | `US-F44` | `P2` | `L` | **Vague 2** | `MultiCityService` (max 4 tronçons, Virtual Threads), `POST /api/v1/trips/multi-city`, page `/multi-city` + export `.ics` unifié |
| **`US-T56`** | `US-F46` | `P1` | `M` | **Vague 2** | Flyway `V8__extend_saved_searches_smart_alerts.sql`, règle lowest-30d, filtre mode préféré, digest hebdomadaire `AFTER_COMMIT` |
| **`US-T60`** | `US-F50` | `P2` | `M` | **Vague 2** | `ProviderMetricsRegistry`, `GET /api/v1/ops/metrics` (`ADMIN`), dashboard `/ops/metrics` + tests |
