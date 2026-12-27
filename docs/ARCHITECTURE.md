# Décisions d'Architecture (ADR) & Compromis — TripMint

Chaque décision d'architecture ci-dessous **découle explicitement d'un besoin fonctionnel** ([USER_STORIES.md](USER_STORIES.md)) et documente ses **faiblesses selon le contexte** ainsi que l'**EPIC technique** chargée de la faire évoluer lorsque le contexte changera.

Pour l'arborescence du dépôt et la trajectoire d'évolution par phase, voir [ArchitectureRoadMap.md](ArchitectureRoadMap.md).

---

## ADR-01 — Monolithe Spring MVC classique (sans Spring Modulith ni Microservices) et pivot *Package by Feature*
* **Besoin fonctionnel / EPIC lié :** `EPIC-F1` & `EPIC-F2` (livrer vite un MVP de recherche de vols) → `EPIC-T1` / `EPIC-T2`, puis `EPIC-F3` (comptes, favoris, alertes, tendances) → `EPIC-T5` (`US-T16`).
* **Décision :**
  * En V1, architecture en couches simple sous `com.tripmint` (`config`, `controller`, `exception`, `service`, `repository`, `model`, `client.<fournisseur>`).
  * **Pivot *Package by Feature* réalisé en V2 (`US-T16`, `feature/epic-f3-p2`)** : le back-end est désormais organisé par domaine sous `com.tripmint` :
    * `common/` — configuration transversale (`AppConfig`, `SecurityConfig`), erreurs API (`GlobalExceptionHandler`, `ApiError`), exceptions métier (`NotFoundException`, `ConflictException`, `UnauthorizedException`, …), health et types partagés ;
    * `search/` — recherche vols fixes/flexibles, aéroports, cache Decorator, `search_logs`, et `search/duffel/` pour l'Adapter Duffel (DTOs externes confinés) ;
    * `pricing/` — `price_snapshots` et tendances tarifaires (*Window Functions*) ;
    * `user/` — authentification JWT stateless (`AuthController`, `AuthService`, `JwtService`, `JwtAuthenticationFilter`, `JwtProperties`, `AppUser`) ;
    * `alert/` — recherches sauvegardées, alertes, moteur d'évaluation et scheduler (`SavedSearch*`, `PriceAlert*`, `AlertEvaluationService`, `AlertNotifier`, `PriceMonitoringScheduler`).
* **Pourquoi :** Un seul domaine métier actif en V1 (la recherche de vols) maximisait lisibilité et vélocité ; avec l'arrivée des comptes, favoris et alertes en V2, le découpage par domaine limite les couplages et rapproche chaque contrôleur, service, modèle et repository de son concept métier.
* **Faiblesses & Compromis :**
  * Aucun contrôle de modularité à la compilation : un couplage involontaire entre domaines reste possible si la revue de PR est légère (Spring Modulith ou ArchUnit pourraient l'automatiser plus tard).
  * Scalabilité globale (tout le back-end scale ensemble).
  * Le pivot ne change ni le schéma BDD ni les contrats REST (déplacements `git mv` + mise à jour des packages/imports).
* **Condition de révision / EPIC technique :** Pivot livré en `EPIC-T5` (`US-T16`). Envisager Spring Modulith / ArchUnit ou l'extraction de services uniquement si le couplage entre domaines ou les besoins de scalabilité le justifient (`EPIC-T6`).

---

## ADR-02 — Flyway dès la V1 + H2 (`MODE=PostgreSQL`) en local/tests + `backend/docker-compose.yml` (PostgreSQL 18)
* **Besoin fonctionnel / EPIC lié :** Fiabilité du schéma dès `EPIC-F1` (`search_logs`), puis requêtes analytiques en `EPIC-F3` → `EPIC-T1`, `EPIC-T4`.
* **Décision :**
  * Migrations SQL versionnées Flyway dès la V1 (`ddl-auto: validate`).
  * Profil `local` par défaut sur H2 en mémoire (`MODE=PostgreSQL`) pour un démarrage et une CI ultra-rapides.
  * Instance PostgreSQL 18 isolée dans **`backend/docker-compose.yml`** (séparée du front-end pour éviter un compose monolithique complexe).
* **Faiblesses & Compromis :**
  * **H2 ≠ PostgreSQL à 100 % :** les fonctionnalités spécifiques PostgreSQL (`JSONB`, index `GIN`, certaines *Window Functions* ou `UPSERT`) peuvent passer sur H2 et échouer en prod — ou inversement.
  * Un compose séparé dans `backend/` demande une commande dédiée pour lancer la BDD, puis un orchestrateur séparé si le front est conteneurisé plus tard.
* **Condition de révision / EPIC technique :** **`EPIC-T4` (`US-T13`)** a introduit **Testcontainers (PostgreSQL 18)** (`Postgres18IntegrationTest`, image `postgres:18-alpine`) pour valider les migrations `V1` → `V5` et les requêtes SQL avancées de `EPIC-F3`. Les tests sont ignorés proprement sans démon Docker (`disabledWithoutDocker = true`) et s'exécutent réellement en CI (`ubuntu-latest`, Docker disponible).

---

## ADR-03 — Isolation du fournisseur de vols par Adapter (Duffel API v2 + Stub local)
* **Besoin fonctionnel / EPIC lié :** `EPIC-F1` & `EPIC-F2` (données de vols fiables sans coupler le métier à un fournisseur) → `EPIC-T2` ([PRD-F1.md](prd/PRD-F1.md)).
* **Contexte clé :** Le portail **Amadeus for Developers Self-Service** (tier gratuit) a été **définitivement fermé le 17 juillet 2026** (accès désormais uniquement Enterprise sur contrat + accréditation IATA).
* **Décision :** Définir une interface métier `FlightProvider` côté back-end (`com.tripmint.search`) et isoler **Duffel API v2 (Test Mode, 100 % gratuit et illimité, sans CB)** derrière un **Adapter** (`com.tripmint.search.duffel`), complété par un `StubFlightProvider` déterministe (`com.tripmint.search`) pour les tests, la CI et le dev hors ligne (`FLIGHT_PROVIDER_TYPE=stub|duffel`). Les suggestions d'aéroports suivent le même principe (`AirportProvider` + `DuffelAirportAdapter` dans `search/duffel`).
* **Faiblesses & Compromis :**
  * Duffel Test Mode retourne des tarifs simulés (*Duffel Airways* `ZZ`) et non des prix publics live (en mode live : \$0,005/recherche sans réservation).
  * La couche Adapter ajoute un mapping supplémentaire, mais le pivot post-fermeture d'Amadeus prouve concrètement son intérêt (principe SOLID — *Dependency Inversion*).
* **Condition de révision / EPIC technique :** **`EPIC-T6` (`US-T18`)** étendra ce contrat en pattern **Strategy** (`TransportProvider` / `StayProvider`) pour supporter train et hébergement (`EPIC-F4`).

---

## ADR-04 — Absence volontaire d'Authentification et de Virtual Threads en V1, puis Auth JWT stateless en V2
* **Besoin fonctionnel / EPIC lié :** `EPIC-F1` & `EPIC-F2` ne nécessitent pas de compte utilisateur et n'interrogent qu'un seul fournisseur ; `EPIC-F3` (`US-F08`, `US-F09`) exige des favoris et alertes par utilisateur → `EPIC-T5` (`US-T15`).
* **Décision :**
  * En V1 : pas de Spring Security / JWT ni de `spring.threads.virtual.enabled=true`.
  * **En V2 (`US-T15`, `feature/epic-f3-prd-pricing-alerts`) :** authentification **Spring Security stateless + JWT HS256** dans le package `user/` (`JwtService` avec `Clock` injecté, secret Base64 `>= 32` octets via `JWT_SECRET`, `JwtAuthenticationFilter`, `BCryptPasswordEncoder`), **sans session serveur** (`SessionCreationPolicy.STATELESS`), `SecurityConfig` *fail-closed* avec liste blanche explicite des endpoints publics (`/api/v1/health`, recherche vols/aéroports, tendances, auth, `/h2-console/**` limité au profil `local`). Côté Angular : `AuthService` (Signals + `localStorage`), `authInterceptor` (Bearer + redirection `401`), `authGuard` sur `/saved-searches` et `/alerts`.
  * Virtual Threads toujours désactivés en V2.
* **Faiblesses & Compromis :**
  * JWT stateless : révocation immédiate impossible sans liste noire/rotation courte ; le token est stocké dans `localStorage` (exposé en cas de XSS — mitigé par l'échappement Angular, un cookie `HttpOnly` serait plus robuste si le besoin s'en fait sentir).
  * Sans Virtual Threads, les appels synchrones multiples (`EPIC-F2`, dates flexibles) restent séquentiels ou sur pool borné classique — volontaire pour ne pas exploser le rate-limit fournisseur ni le pool JDBC.
* **Condition de révision / EPIC technique :**
  * Auth → **livrée en `EPIC-T5` (`US-T15`)** pour servir `EPIC-F3` ; évolution cookies `HttpOnly`/refresh token à évaluer ultérieurement.
  * Virtual Threads bornés → **`EPIC-T6` (`US-T19`)** pour paralléliser les appels multi-fournisseurs de `EPIC-F4`.

---

## ADR-05 — Stratégie Erreurs API (`common/`) & Frontières Transactionnelles (`@Transactional`)
* **Besoin fonctionnel / EPIC lié :** `US-F04` (retours clairs en cas d'erreur de saisie ou de panne fournisseur) + intégrité BDD → `EPIC-T1`, `EPIC-T2`, étendu en V2 (`401`/`403`/`409`) par `EPIC-T5`.
* **Décision :**
  * `GlobalExceptionHandler` (`@RestControllerAdvice`) et `ApiError` isolés dans le package transverse **`com.tripmint.common`** (hors contrôleurs ; anciennement `com.tripmint.exception` avant le pivot *Package by Feature*), avec normalisation `400`/`404`/`409`/`401`/`403`/`502`/`504`/`500`.
  * `spring.jpa.open-in-view: false` pour interdire le chargement paresseux caché dans les contrôleurs.
  * Règles `@Transactional` : `@Transactional(readOnly = true)` par défaut en lecture, `@Transactional` uniquement sur des écritures courtes, et **jamais autour d'un appel HTTP externe** (afin de ne pas bloquer une connexion JDBC `HikariCP` pendant la latence réseau).
  * **Contrat `AlertNotifier` (`US-F09` / `US-T16`) :** le notifier in-app (`InAppAlertNotifier`) s'exécute **dans la transaction DB** de `AlertEvaluationService.recordCheckAndNotify` afin que snapshot, mise à jour `lastChecked*` et création de l'alerte soient atomiques (rollback complet si le notifier échoue). Tout futur canal externe (email, SMS, webhook/HTTP) devra être livré **après commit** (`TransactionSynchronization#afterCommit` ou `@TransactionalEventListener(phase = AFTER_COMMIT)`) pour ne jamais immobiliser une connexion `HikariCP` pendant une I/O distante.
* **Faiblesses & Compromis :**
  * Découpler appel HTTP et transaction implique l'absence de rollback distribué (acceptable pour la recherche en lecture ; demanderait un pattern Outbox / Saga si une réservation transactionnelle était ajoutée).
  * `open-in-view: false` peut provoquer des `LazyInitializationException` si une relation `LAZY` est accédée hors service — c'est un garde-fou volontaire contre le problème **N+1**.

---

## ADR-06 — Front-end Angular 22+ Standalone, Zoneless & Signals (vs l'existant historique)
* **Besoin fonctionnel / EPIC lié :** `EPIC-F1` & `EPIC-F2` (formulaire réactif, filtres rapides, états chargement/erreur fluides) → `EPIC-T1`, `EPIC-T2`.
* **Décision :** Angular 22+ en **Standalone Components**, mode **Zoneless** (sans `zone.js`) et **Signals** (`signal`, `computed`, `effect`), complété par **RxJS** uniquement pour les flux asynchrones complexes (`HttpClient`, `switchMap`, `debounceTime`, annulation).

| Axe | Avant (Angular 2 → 16) | Choix TripMint (Angular 22+) | Faiblesse / Vigilance |
| :--- | :--- | :--- | :--- |
| **Modules** | `NgModule` obligatoires | **Standalone Components** | Attention à garder des composants petits avec peu d'imports. |
| **Change Detection** | `Zone.js` vérifiait tout l'arbre (d'où `OnPush`) | **Zoneless** (mise à jour ciblée sur changement de Signal) | Une propriété mutée hors Signal ne rafraîchit plus la vue (piège avec libs tierces non réactives). |
| **État** | `BehaviorSubject` + `async` pipe + `unsubscribe` | **Signals** (synchrone, sans fuite mémoire) + **RxJS** pour HTTP/flux | Deux paradigmes à articuler proprement (`toSignal`) sans mélanger les rôles. |

* **Action de suivi :** Conventions front auditées sur `US-T08` (formulaire, gestion d'état, composants partagés) puis étendues en V2 aux routes protégées `/login`, `/register`, `/saved-searches`, `/alerts` (`authInterceptor`, `authGuard`, `effect` sur `AuthService`) ; couverture E2E **Playwright** livrée en **`EPIC-T4` (`US-T11`)** (P1, P2, P3, erreur 504 et parcours anonyme de retour après login).

---

## ADR-07 — Challenge NoSQL (MongoDB / Spark) & Infrastructure (Playwright, SonarQube, Kubernetes)
* **Besoin fonctionnel / EPIC lié :** Préparer l'évolution long terme (`EPIC-F3`, `EPIC-F4`) sans sur-ingénierie en V1 → `EPIC-T4`, `EPIC-T6`.
* **Analyse critique :**
  * **MongoDB :** ❌ Non pertinent en V1/V2 (données relationnelles simples + PostgreSQL 18 gère `JSONB` + index `GIN`). 🟡 À réévaluer en **`EPIC-T6` (`US-T20`)** uniquement si des catalogues d'offres multi-fournisseurs très hétérogènes à TTL court justifient une persistance polyglotte.
  * **Apache Spark :** ❌ Surdimensionné tant que le volume reste sous plusieurs millions d'événements/jour ; les **Window Functions PostgreSQL** (`EPIC-T5` / `US-T14`) couvrent largement l'analyse tarifaire.
  * **Playwright & SonarQube :** Livrés en **`EPIC-T4` (`US-T11`, `US-T12`)** : E2E Playwright (P1/P2/P3 + erreur 504) et analyse SonarQube / SonarCloud conditionnée au secret `SONAR_TOKEN` (rapports JaCoCo + LCOV, Quality Gate).
  * **Kubernetes :** Reporté en **Phase 3–4 (`EPIC-T6` / `US-T20`)** en raison de son coût opérationnel (manifests/Helm, ingress, observabilité, coordination Flyway multi-réplicas).

---

## ADR-08 — Cache applicatif Decorator (`CachingFlightProvider`) & combinatoire bornée en V1 (vs Redis)
* **Besoin fonctionnel / EPIC lié :** `EPIC-F2` (`US-F05`, `US-F06` — explorer des dates flexibles sans saturer le fournisseur et rendre instantané le drill-down « Voir toutes les offres ») → `EPIC-T3` (`US-T09`, [PRD-F2.md](prd/PRD-F2.md)).
* **Décision :**
  * Appliquer le pattern **Decorator** (`@Primary` + `@Qualifier("rawFlightProvider")`) avec `CachingFlightProvider` devant `FlightProvider`, partagé entre dates fixes (`EPIC-F1`) et dates flexibles (`EPIC-F2`).
  * Stockage en mémoire JVM via `LinkedHashMap(accessOrder = true)` borné (LRU 200 entrées max par défaut, configurable via `tripmint.cache.max-entries`, TTL 10 min via `tripmint.cache.flight-offers-ttl` et piloté par `Clock`), verrouillage `synchronized` strictement limité aux accès mémoire (jamais autour de l'appel HTTP), clé sans `maxBudget` et aucune mise en cache des erreurs/timeouts.
  * Exécution séquentielle bornée à **7 créneaux maximum** (`returnDate <= windowEndDate`) avec résilience partielle (`meta.failedSlots`).
* **Faiblesses & Compromis :**
  * Cache non partagé entre plusieurs instances back-end et vidé au redémarrage.
  * Latence cumulée sur cache froid (appels séquentiels) et absence de déduplication *single-flight* si deux requêtes strictement identiques arrivent simultanément.
* **Condition de révision / EPIC technique :** Parallélisation bornée par **Virtual Threads + `Semaphore`** en **`EPIC-T6` (`US-T19`)** et passage éventuel à **Redis** en **`EPIC-T6` (`US-T20`)** dès déploiement multi-instances.
