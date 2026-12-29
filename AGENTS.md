# AGENTS.md — Règles & Conventions du projet TripMint

Ce fichier définit les principes d'ingénierie, les conventions techniques, la stratégie de tests et les règles de collaboration avec l'IA sur le monorepo **TripMint**.

---

## 1. Principes d'ingénierie & Qualité du code (Priorité absolue)

### Principes fondamentaux
* **KISS (*Keep It Simple, Stupid*) & YAGNI :** privilégier la solution la plus simple et lisible répondant au besoin fonctionnel actuel. Ne jamais introduire d'abstraction spéculative ou de brique anticipée (pas de Spring Modulith, pas de microservices, pas de Virtual Threads, pas d'authentification, pas de NoSQL/Kubernetes en V1).
* **DRY (*Don't Repeat Yourself*) :** factoriser la logique métier réellement partagée sans coupler deux concepts métier distincts.
* **SOLID :**
  * **S (Single Responsibility) :** une classe / méthode = une responsabilité unique (contrôleur = HTTP, `common/` = transverse/erreurs/sécurité, service = métier, adapter fournisseur = API externe, repository = BDD).
  * **O (Open/Closed) :** exposer des interfaces sur les vrais points d'extension (fournisseurs externes).
  * **L (Liskov Substitution) :** toute implémentation respecte strictement le contrat de son interface.
  * **I (Interface Segregation) :** préférer des interfaces ciblées et courtes.
  * **D (Dependency Inversion) :** dépendre d'abstractions pour les dépendances externes ou variables (`FlightProvider`, `Clock`) et **toujours injecter par constructeur**.

### Design Patterns (uniquement quand le problème existe)
* **Adapter :** isoler tout fournisseur externe (ex. `com.tripmint.search.duffel`) afin qu'aucun DTO brut externe ne fuite dans les services métier ou dans l'API REST TripMint.
* **Strategy :** à introduire dès que plusieurs algorithmes ou fournisseurs interchangeables coexistent (V3 : avion / train / hébergement).
* **DTO / Record :** découpler systématiquement les contrats JSON exposés (Java `record`) des entités JPA (`@Entity`).

### Lisibilité, Erreurs & Transactions
* **Nommage métier explicite :** noms orientés domaine (ex. `findCheapestFlights` plutôt que `processData`).
* **Méthodes courtes & garde-fous :** retours anticipés (*early returns*), faible imbrication, zéro code mort ou commenté.
* **Immutabilité par défaut :** Java `record` et champs `final` côté back-end ; `readonly`, `signal()` et `computed()` côté Angular.
* **Gestion d'erreurs centralisée :** ne jamais avaler d'exception silencieusement ; remonter des exceptions explicites traduites en `ApiError` par `com.tripmint.common.GlobalExceptionHandler` (`@RestControllerAdvice`), sans jamais exposer de stacktrace au client.
* **Transactions (`@Transactional`) :**
  * Déclarer les frontières transactionnelles dans les services (jamais dans les contrôleurs).
  * Utiliser `@Transactional(readOnly = true)` par défaut sur les lectures.
  * **Règle d'or :** ne **jamais** ouvrir une transaction `@Transactional` autour d'un appel HTTP externe (fournisseur de vols), afin de ne pas bloquer une connexion du pool JDBC (`HikariCP`) pendant la latence réseau.
  * Maintenir `spring.jpa.open-in-view=false` et éviter le problème N+1 (`JOIN FETCH`, `@EntityGraph`, projections DTO).
* **Sécurité & Secrets :** aucune clé API ou mot de passe en dur dans le code ou Git ; toute variable d'environnement documentée dans `.env.example`.

---

## 2. Architecture Cible & Conventions Techniques

Sources de vérité détaillées : [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) (ADRs & compromis) et [docs/ArchitectureRoadMap.md](docs/ArchitectureRoadMap.md) (structure du dépôt & trajectoire).

### Règles Back-end (`backend/`)
* **Stack :** Java 25 (LTS), Spring Boot 4.x (Spring MVC classique), Spring Data JPA, Spring Security stateless + JWT HS256 + BCrypt, Flyway, H2 (`MODE=PostgreSQL` en local/tests), PostgreSQL 18 (`backend/docker-compose.yml`, profil `prod` et Testcontainers).
* **Packages (`com.tripmint`) — *Package by Feature* effectif (V2, `US-T16`) :**
  * `common/` : configuration transverse (`AppConfig`, `SecurityConfig`), erreurs API (`GlobalExceptionHandler`, `ApiError`, exceptions), health ;
  * `search/` : recherche vols fixes/flexibles, aéroports, cache Decorator, `search_logs`, avec `search/duffel/` pour l'Adapter Duffel (DTOs externes confinés) ;
  * `pricing/` : `price_snapshots`, tendances tarifaires et requêtes SQL avancées ;
  * `user/` : authentification JWT stateless (`AuthController`, `AuthService`, `JwtService`, filtre Bearer, `AppUser`) ;
  * `alert/` : recherches sauvegardées, alertes, moteur d'évaluation, `AlertNotifier` et scheduler `@Scheduled`.
  * Ne **pas** créer de dossiers ou fichiers placeholders vides (`package-info.java` sans annotation réelle) et ne **pas** revenir à une organisation par couches miroir (`controller/`, `service/`, `model/`).
  * Une nouvelle fonctionnalité crée ses classes dans son package de domaine ; n'aller dans `common/` que ce qui est réellement transverse.
* **Base de données & Flyway :**
  * Migrations existantes : `V1__init.sql` (socle), `V2`/`V3` (`search_logs` fixes/flexibles), `V4__create_price_snapshots.sql`, `V5__create_users_saved_searches_and_alerts.sql`. Ne jamais modifier une migration Flyway déjà appliquée/mergée : toujours ajouter `V<n+1>__<description>.sql`.
  * Écrire du **SQL standard compatible H2 (`MODE=PostgreSQL`) et PostgreSQL 18**, validé par `spring.jpa.hibernate.ddl-auto=validate` et par les tests Testcontainers PostgreSQL 18 (`Postgres18IntegrationTest`).
* **Infrastructure Docker :** garder les `docker-compose.yml` séparés par périmètre (`backend/docker-compose.yml` pour PostgreSQL 18).

### Règles Front-end (`frontend/`)
* **Angular 22+ Standalone** uniquement (aucun `NgModule`), mode **Zoneless** (sans `zone.js`), **SCSS**, TypeScript strict (`strict: true`, `strictTemplates: true`).
* **Signals & RxJS :** `signal()`, `computed()`, `effect()` pour l'état UI ; réserver **RxJS** aux flux HTTP / asynchrones complexes (`switchMap`, `debounceTime`, annulation).
* **Reactive Forms** typés pour tous les formulaires ; appels API relatifs `/api/v1/...` (via `proxy.conf.json`).
* Composants fins : déléguer les appels HTTP et transformations aux services (`providedIn: 'root'`). Routes protégées via `authGuard` (`/saved-searches`, `/alerts`) et `authInterceptor` (Bearer + `401` → `/login`).
* Organisation par feature sous `src/app/features/` (`flight-search/`, `auth/`, `saved-searches/`, `alerts/`).

---

## 3. Stratégie de Tests (Exigences par Couche)

Tout nouveau code métier ou technique doit être accompagné des tests adaptés à son niveau de risque :

### 1. Tests Unitaires (Rapides, isolés, sans contexte Spring)
* **Logique métier complexe (prioritaire) :** moteur de dates flexibles (`EPIC-T3`), filtrage budgétaire, tri multi-critères, scoring, calculs de moyennes/tendances, génération de fenêtres de dates et cas limites (bornes de dates, budget nul/égal, listes vides, devises).
* **Adapters & mapping :** traduction des réponses brutes fournisseur → modèles métier TripMint (y compris champs manquants, escales multiples, réponses partielles).
* **Front-end (Vitest) :** logique des services, validateurs personnalisés de Reactive Forms, `authInterceptor`/`authGuard` et états dérivés (`computed` Signals). Couverture V8/LCOV via `npm run test:coverage` ; rapport JaCoCo back-end généré par `./mvnw test`.

### 2. Tests d'Intégration Techniques (Back-end)
* **Couche HTTP & Erreurs (`@WebMvcTest` / MockMvc) :** vérifier les contrats JSON, les règles `@Valid` (erreurs `400` champ par champ dans `ApiError.fieldErrors`), les `401`/`403`/`404`/`409`, et la traduction des timeouts/erreurs fournisseur (`502`/`503`/`504`).
* **Clients HTTP externes (`MockRestServiceServer`) :** tester succès, erreurs HTTP `4xx`/`5xx`, timeouts et renouvellement de token si applicable, sans appel réseau réel.
* **Persistence, Flyway & Transactions (`@SpringBootTest` / `@DataJpaTest`) :**
  * Vérifier l'exécution des migrations Flyway et la cohérence `ddl-auto=validate`.
  * Tester les comportements transactionnels critiques (rollback sur exception, persistance `search_logs` indépendante d'un échec annexe si attendu, atomicité snapshot + alerte).
  * **Testcontainers PostgreSQL 18 (`US-T13`, `Postgres18IntegrationTest`) :** exécuter les migrations `V1` → `V5` et les requêtes SQL avancées (*Window Functions*, isolation propriétaire, cascade) sur un vrai conteneur `postgres:18-alpine` (ignorés proprement sans démon Docker via `@Testcontainers(disabledWithoutDocker = true)`, exécutés en CI `ubuntu-latest`).

### 3. Tests Fonctionnels & End-to-End (E2E)
* **Back-end :** tests de bout en bout d'un scénario API complet (requête HTTP → service → provider mocké → persistance BDD → réponse JSON).
* **Full Stack (Playwright — `EPIC-T4` / `US-T11`) :** specs `frontend/e2e/` automatisant **P1** (dates fixes + détail), l'**erreur fournisseur 504**, **P2** (dates flexibles + détail + « Voir toutes les offres ») et **P3** (inscription → favori → alerte `@Scheduled` → marquage lu), plus le parcours anonyme « Suivre ce trajet → login → inscription → retour pré-rempli », avec back-end `local` H2 + `FLIGHT_PROVIDER_TYPE=stub` et Chromium.

---

## 4. Règles de Collaboration avec l'IA & Workflow

### 1. Flux Produit → Technique
Respecter systématiquement l'ordre défini dans [docs/USER_STORIES.md](docs/USER_STORIES.md) :
**`EPIC Fonctionnelle` → `User Stories Fonctionnelles` → `PRD (docs/prd/)` → `EPIC Technique` → `User Stories Techniques` → `Code`**.
Toute décision d'architecture introduite doit être reliée au besoin fonctionnel dans [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

### 2. Transparence pédagogique (Annotations & Mécanismes « niche »)
* Chaque fois que l'IA introduit une annotation, option ou mécanique non triviale (ex. `@PrePersist`, `@RestControllerAdvice`, `@Transactional(readOnly = true)`, `open-in-view: false`, `toSignal`, `MockRestServiceServer`…), elle **doit expliquer brièvement son rôle, pourquoi elle est choisie et quelles alternatives existent**, afin que le développeur maîtrise 100 % du code livré.

### 3. Suivi Backlog, Issues GitHub, Project v2 & Journal des Commits obligatoires
* **À chaque commit :**
  1. Mettre à jour **[docs/COMMIT_LOG.md](docs/COMMIT_LOG.md)** (date, hash/référence, branche, EPIC/US, résumé).
  2. Mettre à jour le statut / cases d'acceptation dans **[docs/USER_STORIES.md](docs/USER_STORIES.md)** si une US avance ou se termine.
* **À chaque ajout ou modification d'une User Story fonctionnelle :**
  1. Documenter l'EPIC / US dans **[docs/USER_STORIES.md](docs/USER_STORIES.md)** en référençant le numéro d'issue (`#<id>`).
  2. Créer ou mettre à jour l'**issue GitHub** correspondante (label `enhancement` pour une nouvelle feature, priorité/statut alignés).
  3. Laisser le workflow **[.github/workflows/project-sync.yml](.github/workflows/project-sync.yml)** (ou l'ajout CLI via `gh project item-add`) rattacher l'issue au **GitHub Project v2**.
  4. Le workflow vérifie également que les références `#<id>` présentes dans `docs/USER_STORIES.md` pointent vers des issues existantes.

### 4. Challenge critique avant chaque Pull Request
* Avant l'ouverture ou la finalisation d'une PR, l'IA présente un court bilan :
  1. **Décisions prises** et le besoin fonctionnel dont elles découlent.
  2. **Faiblesses & compromis** selon le contexte actuel.
  3. **Tests ajoutés** (unitaires / techniques / fonctionnels) et limites de couverture restantes.

### 5. Branches, PR & Definition of Done
* **Branches de travail** depuis `develop` : `feature/<id>-nom`, `fix/<id>-nom`, `chore/<id>-nom`.
* **PR courantes → `develop`** ; **PR de jalons (`V1`, `V2`, `V3`…) → `main`**.
* **Validation avant commit / PR :**
  1. `backend/` : `./mvnw test` au vert (**Java 25**, JaCoCo généré ; 4 tests Testcontainers PG 18 skippés sans Docker en local).
  2. `frontend/` : `npm test -- --watch=false` et `npm run build` au vert (**Node 24 LTS** ou `>= 22.22.3`) ; `npm run test:coverage` pour le rapport LCOV ; `npm run e2e` si le parcours E2E est concerné (Chromium installé).
  3. Infra : `docker compose -f backend/docker-compose.yml --env-file .env.example config --quiet` valide.
  4. CI GitHub Actions (`.github/workflows/ci.yml`) au vert sur tous les jobs (`backend`, `frontend`, `e2e`, `docker`, `sonar` — `sonar` conditionnel au secret `SONAR_TOKEN`).
  5. Aucun fichier généré (`target/`, `dist/`, `node_modules/`, `coverage/`, `playwright-report/`, `test-results/`), `.env` ni note personnelle (`Notes.md`) commité.
