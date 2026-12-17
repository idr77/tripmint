# Décisions d'Architecture (ADR) & Compromis — TripMint

Chaque décision d'architecture ci-dessous **découle explicitement d'un besoin fonctionnel** ([USER_STORIES.md](USER_STORIES.md)) et documente ses **faiblesses selon le contexte** ainsi que l'**EPIC technique** chargée de la faire évoluer lorsque le contexte changera.

Pour l'arborescence du dépôt et la trajectoire d'évolution par phase, voir [ArchitectureRoadMap.md](ArchitectureRoadMap.md).

---

## ADR-01 — Monolithe Spring MVC classique en V1 (sans Spring Modulith ni Microservices)
* **Besoin fonctionnel / EPIC lié :** `EPIC-F1` & `EPIC-F2` (livrer vite un MVP de recherche de vols) → `EPIC-T1` / `EPIC-T2`.
* **Décision :** Architecture en couches simple sous `com.tripmint` (`config`, `controller`, `exception`, `service`, `repository`, `model`, et `client.<fournisseur>` dès `EPIC-T2`).
* **Pourquoi :** Un seul domaine métier actif en V1 (la recherche de vols). Maximise la lisibilité, le débogage et la vélocité.
* **Faiblesses & Compromis :**
  * Aucun contrôle de modularité à la compilation : un couplage involontaire entre domaines reste possible si la revue de PR est légère.
  * Scalabilité globale (tout le back-end scale ensemble).
* **Condition de révision / EPIC technique :** À l'introduction des comptes et alertes (**`EPIC-F3` / `EPIC-T5`**), basculer vers du **Package by Feature** (`common/`, `search/`, `pricing/`, `alert/`, `user/`).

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
* **Décision :** Définir une interface métier `FlightProvider` côté back-end et isoler **Duffel API v2 (Test Mode, 100 % gratuit et illimité, sans CB)** derrière un **Adapter** (`com.tripmint.client.duffel`), complété par un `StubFlightProvider` déterministe pour les tests, la CI et le dev hors ligne (`FLIGHT_PROVIDER_TYPE=stub|duffel`).
* **Faiblesses & Compromis :**
  * Duffel Test Mode retourne des tarifs simulés (*Duffel Airways* `ZZ`) et non des prix publics live (en mode live : \$0,005/recherche sans réservation).
  * La couche Adapter ajoute un mapping supplémentaire, mais le pivot post-fermeture d'Amadeus prouve concrètement son intérêt (principe SOLID — *Dependency Inversion*).
* **Condition de révision / EPIC technique :** **`EPIC-T6` (`US-T18`)** étendra ce contrat en pattern **Strategy** (`TransportProvider` / `StayProvider`) pour supporter train et hébergement (`EPIC-F4`).

---

## ADR-04 — Absence volontaire d'Authentification et de Virtual Threads en V1
* **Besoin fonctionnel / EPIC lié :** `EPIC-F1` & `EPIC-F2` ne nécessitent pas de compte utilisateur et n'interrogent qu'un seul fournisseur.
* **Décision :** Pas de Spring Security / JWT ni de `spring.threads.virtual.enabled=true` en V1.
* **Faiblesses & Compromis :**
  * Sans auth, impossible de persister des favoris ou alertes par utilisateur en V1, et l'API devra être protégée par du rate-limiting si exposée publiquement.
  * Sans Virtual Threads, les appels synchrones multiples (`EPIC-F2`, dates flexibles) restent séquentiels ou sur pool borné classique — volontaire en V1 pour ne pas exploser le rate-limit fournisseur ni le pool JDBC.
* **Condition de révision / EPIC technique :**
  * Auth → **`EPIC-T5` (`US-T15`)** pour servir `EPIC-F3`.
  * Virtual Threads bornés → **`EPIC-T6` (`US-T19`)** pour paralléliser les appels multi-fournisseurs de `EPIC-F4`.

---

## ADR-05 — Stratégie Erreurs API (`exception/`) & Frontières Transactionnelles (`@Transactional`)
* **Besoin fonctionnel / EPIC lié :** `US-F04` (retours clairs en cas d'erreur de saisie ou de panne fournisseur) + intégrité BDD → `EPIC-T1`, `EPIC-T2`.
* **Décision :**
  * `GlobalExceptionHandler` (`@RestControllerAdvice`) et `ApiError` isolés dans un package dédié **`com.tripmint.exception`** (hors `controller/`).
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

* **Action de suivi :** Auditer les conventions front (formulaire, gestion d'état, composants partagés) lors du passage à `EPIC-T2` (`US-T08`) et compléter la couverture par **Playwright** en **`EPIC-T4` (`US-T11`)**.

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
  * Stockage en mémoire JVM via `LinkedHashMap(accessOrder = true)` borné (LRU 256 entrées max, TTL 5 min piloté par `Clock`), verrouillage `synchronized` strictement limité aux accès mémoire (jamais autour de l'appel HTTP), clé sans `maxBudget` et aucune mise en cache des erreurs/timeouts.
  * Exécution séquentielle bornée à **7 créneaux maximum** (`returnDate <= windowEndDate`) avec résilience partielle (`meta.failedSlots`).
* **Faiblesses & Compromis :**
  * Cache non partagé entre plusieurs instances back-end et vidé au redémarrage.
  * Latence cumulée sur cache froid (appels séquentiels) et absence de déduplication *single-flight* si deux requêtes strictement identiques arrivent simultanément.
* **Condition de révision / EPIC technique :** Parallélisation bornée par **Virtual Threads + `Semaphore`** en **`EPIC-T6` (`US-T19`)** et passage éventuel à **Redis** en **`EPIC-T6` (`US-T20`)** dès déploiement multi-instances.
