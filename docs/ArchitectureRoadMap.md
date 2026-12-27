# Architecture Roadmap & Structure du Dépôt — TripMint

Ce document décrit **l'organisation actuelle du monorepo** (déplacée hors du `README.md` pour garder celui-ci concis) ainsi que la **trajectoire d'évolution de l'architecture** au fil des jalons **V1 → V2 → V3 → Phase 4**.

Les justifications détaillées et faiblesses de chaque choix sont documentées dans [ARCHITECTURE.md](ARCHITECTURE.md).

---

## 1. Structure Actuelle du Monorepo (V2 — *Package by Feature*)

```text
tripmint/
├── .github/
│   ├── ISSUE_TEMPLATE/
│   │   └── user_story.md                  # Modèle de User Story
│   └── workflows/
│       ├── ci.yml                         # CI : backend, frontend, e2e, docker, sonar (conditionnel SONAR_TOKEN)
│       └── cd.yml                         # CD : build, migration Flyway prod, artefacts de release
├── backend/                               # API REST Spring Boot 4 / Spring MVC (Java 25 / Maven)
│   ├── docker-compose.yml                 # PostgreSQL 18 isolé pour le back-end
│   ├── pom.xml                            # JaCoCo, Flyway Maven Plugin (prod), Testcontainers (test)
│   └── src/
│       ├── main/
│       │   ├── java/com/tripmint/
│       │   │   ├── TripmintBackendApplication.java
│       │   │   ├── common/                # Config (Clock, SecurityConfig), erreurs API (GlobalExceptionHandler/ApiError), health
│       │   │   ├── search/                # Recherche vols fixes/flexibles, aéroports, cache Decorator, search_logs
│       │   │   │   └── duffel/            # Adapter Duffel API v2 (vols + suggestions aéroports, DTOs confinés)
│       │   │   ├── pricing/               # price_snapshots, Window Functions, GET /api/v1/pricing/trends
│       │   │   ├── user/                  # Auth JWT stateless, BCrypt, AppUser, filtre Bearer
│       │   │   └── alert/                 # Favoris CRUD, PriceAlert, AlertNotifier, évaluation & scheduler @Scheduled
│       │   └── resources/
│       │       ├── application.yml        # Profil local actif par défaut
│       │       ├── application-local.yml  # H2 (MODE=PostgreSQL) + /h2-console (profil local uniquement) + ddl-auto=validate
│       │       ├── application-prod.yml   # PostgreSQL via DB_URL / DB_USERNAME / DB_PASSWORD
│       │       └── db/migration/          # Flyway : V1__init → V5__create_users_saved_searches_and_alerts
│       └── test/
│           ├── java/com/tripmint/         # Tests unitaires, MockMvc, @SpringBootTest, Postgres18IntegrationTest (Testcontainers PG 18)
│           └── resources/                 # application.properties + application-test.yml
├── frontend/                              # SPA Angular 22+ (Standalone, Zoneless, Signals, SCSS)
│   ├── angular.json
│   ├── proxy.conf.json                    # Redirection /api -> http://127.0.0.1:8080
│   ├── playwright.config.ts               # E2E P1/P2/P3 (Chromium, back-end local H2 + stub, scheduler accéléré)
│   ├── e2e/                               # Specs Playwright + lanceur support/start-backend.mjs
│   └── src/app/
│       ├── features/
│       │   ├── landing/                   # Landing page publique (/, /landing) et HomePageComponent (anonyme vs connecté)
│       │   ├── flight-search/             # Recherche fixes/flexibles (/search ou / connecté), détail, tendance, suivre ce trajet
│       │   ├── auth/                      # Pages /login et /register (+ returnUrl sûr)
│       │   ├── saved-searches/            # Page /saved-searches (favoris)
│       │   └── alerts/                    # Page /alerts (alertes in-app)
│       ├── guards/                        # authGuard
│       ├── services/                      # FlightSearch, Airport, Pricing, Auth, SavedSearch, Alert (+ authInterceptor)
│       └── models/
├── docs/
│   ├── README.md                          # Cartographie documentaire
│   ├── USER_STORIES.md                    # EPICs Fonctionnels & Techniques + User Stories
│   ├── COMMIT_LOG.md                      # Journal chronologique des commits
│   ├── ARCHITECTURE.md                    # ADRs, faiblesses & analyses
│   ├── ArchitectureRoadMap.md             # Ce document
│   ├── DEPLOYMENT.md                      # Pipeline CD, secrets production, release & rollback
│   ├── TECHNICAL_TARGETS.md               # Cibles techniques & compétences à travailler
│   ├── prd/                               # PRD-F1, PRD-F2, PRD-F3
│   ├── uml/                               # Diagrammes UML par EPIC
│   └── providers/DUFFEL.md                # Guide d'intégration Duffel API v2
├── AGENTS.md                              # Règles IA, principes code & stratégie de tests
├── sonar-project.properties               # Configuration SonarQube / SonarCloud monorepo
├── .env.example                           # Modèle des variables d'environnement
├── .gitignore
└── README.md                              # Point d'entrée rapide (développeurs & IA)
```

---

## 2. Évolution Architecturale Planifiée

| Phase / Jalon | Déclencheur fonctionnel | Évolution Back-end | Évolution Données & Qualité | Évolution Front-end & Ops |
| :--- | :--- | :--- | :--- | :--- |
| **Phase 1 (V1 — livrée)** | `EPIC-F1` & `EPIC-F2` *(recherche de vols dates fixes & flexibles)* | `EPIC-T2` et `EPIC-T3` mergés dans `develop` et `main` (`v1.0.0`) (`FlightProvider` + Adapter Duffel, `CachingFlightProvider`, frontières `@Transactional` courtes) | Flyway `V2__extend_search_logs.sql` et `V3__extend_search_logs_for_flexible_search.sql` ; H2 en local/CI + `backend/docker-compose.yml` PostgreSQL 18 | Formulaires Reactive Forms, état Signals, vues résultats & détail ; `docs/prd/` & `docs/uml/` |
| **Phase 2 (V2 — livrée sur branches, release `v2.0.0` en attente de PR manuelle)** | `EPIC-F3` *(historique, comptes, alertes)* + `EPIC-T4` *(audit qualité)* + `EPIC-T5` | **Package by Feature** réalisé (`common/`, `search/` + `search/duffel/`, `pricing/`, `user/`, `alert/`), Spring Security + JWT stateless + BCrypt, scheduler `@Scheduled` (`ALERT_SCHEDULER_*`) et `AlertNotifier` | Flyway `V4__create_price_snapshots.sql` et `V5__create_users_saved_searches_and_alerts.sql` ; **Testcontainers PostgreSQL 18 réel** (`Postgres18IntegrationTest`), **Window Functions**, **Playwright (E2E)**, **SonarQube/SonarCloud** conditionné à `SONAR_TOKEN` | Routes `/login`, `/register`, `/saved-searches`, `/alerts`, `authInterceptor` + `authGuard`, tendances & favoris ; CD `.github/workflows/cd.yml` sur PostgreSQL managé (hébergement runtime restant à brancher) |
| **Phase 3 (V3)** | `EPIC-F4` *(train + hébergement + scoring)* | Pattern **Strategy** (`TransportProvider`, `StayProvider`), moteur de scoring configurable | Évaluation d'un cache **Redis** si les quotas fournisseurs ou temps de réponse le justifient | Comparateur multi-modal & filtre budget global ; éventuel `frontend/docker-compose.yml` dédié |
| **Phase 4 (Scale)** | Montée en charge réelle (`EPIC-T6`) | **Virtual Threads** bornés (`Semaphore`, timeouts) pour paralléliser les appels fournisseurs ; éventuelle extraction de service si goulot mesuré | Réévaluation NoSQL (**MongoDB** TTL pour offres brutes hétérogènes) ou **Kafka** (événements d'alertes asynchrones) uniquement sur métriques | Images `Dockerfile` multi-stage, déploiement **Kubernetes** (Helm/manifests, probes `/api/v1/health`) |

> **État des branches (2026-12-27) :** `V1` (`EPIC-F1`/`EPIC-F2` & `EPIC-T1`→`EPIC-T3`) est mergée dans `develop` et `main` (`v1.0.0`). Pour la `V2`, deux PRs empilées restent ouvertes pour validation : **PR `#11`** (`feature/epic-f3-prd-pricing-alerts` → `develop` : `PRD-F3`, `US-T14`, `US-F13`, `US-T15`) et **PR `#12`** (`feature/epic-f3-p2` → `feature/epic-f3-prd-pricing-alerts` : `US-T16`, `US-T17`, `US-T11`, `US-T12`, `US-T13`, corrections de revue et landing page publique `/` / `/search` / `/landing`). La PR de jalon `develop` → `main` (`v2.0.0`) reste à ouvrir après merge (voir [DEPLOYMENT.md](DEPLOYMENT.md)). L'extension V2.1 `US-F14` (historique personnel des recherches, [PRD-F3.md §7](prd/PRD-F3.md#7-extension-v21--historique-des-recherches-utilisateur-us-f14)) est planifiée sur une branche empilée au-dessus de `feature/epic-f3-p2` pour conserver un historique linéaire.
