# Journal des Commits — TripMint

Ce fichier trace chronologiquement les commits significatifs du dépôt et leur rattachement aux **EPICs** et **User Stories** définis dans [USER_STORIES.md](USER_STORIES.md).

Conformément à [AGENTS.md](../AGENTS.md), ce journal est mis à jour **à chaque commit**.

---

| Date | Commit | Branche / PR | EPIC / US | Résumé |
| :--- | :--- | :--- | :---: | :--- |
| 2026-11-19 | `dc00ded` | `chore/init-skeleton` (PR `#4`) | `EPIC-T1` / `US-T01`, `US-T03`, `US-T04` | Initialisation du squelette monorepo V1 (Spring MVC Java 25, Flyway/H2/PostgreSQL, Angular 22.3 Zoneless, `AGENTS.md`, CI) |
| 2026-11-25 | `1d79c98` | `chore/init-skeleton` (PR `#4`) | `EPIC-T1` / `US-T01` | Alignement workflow PR (`develop` pour features, `main` pour jalons), CI sur `develop`/`main` et création du backlog |
| 2026-11-26 | `329574f` | `chore/init-skeleton` (PR `#4`) | `EPIC-T1` / `US-T02` | Ajout de `docker-compose.yml` (`postgres:18-alpine`, volume `/var/lib/postgresql`, healthcheck `pg_isready`) et variables `DB_NAME`/`DB_PORT` |
| 2026-11-26 | `2d9339a` | `chore/init-skeleton` (PR `#4`) | `EPIC-T1` / `US-T01` | Enrichissement de la CI (tests Vitest, validation Docker Compose, `push` sur `develop`/`main`, `concurrency`) |
| 2026-11-26 | `25a6d37` | `chore/init-skeleton` (PR `#4`) | `EPIC-T1` / `US-T01` | Ajout `docs/ARCHITECTURE.md` (ADR, faiblesses, Signals, NoSQL, transactions) et règles IA dans `AGENTS.md` |
| 2026-11-26 | `8a93679` | `chore/init-skeleton` (PR `#4`) | `EPIC-T1` / `US-T02` | Validation runtime Docker Compose PostgreSQL 18.7 (`healthy`, persistance volume après restart, tests Spring Boot/Flyway `prod` OK) |
| 2026-11-26 | `5b65f47` | `develop` (Merge PR `#4`) | `EPIC-T1` | Merge du socle complet V1 dans `develop` |
| 2026-11-26 | `6a549a0` | `chore/refactor-docs-and-conventions` | `EPIC-T1` (`US-T02`, `US-T03`) | Déplacement `GlobalExceptionHandler` & `ApiError` dans `com.tripmint.exception`, suppression `client/package-info.java`, isolation `backend/docker-compose.yml` (+ CI), ajout `Notes.md` au `.gitignore` |
| 2026-11-26 | `a27e046` | `chore/refactor-docs-and-conventions` | `EPIC-T1` (`US-T01`) | Refonte documentaire post-point 26/11 : séparation EPICs Fonctionnels/Techniques (`USER_STORIES.md`), `COMMIT_LOG.md`, `ArchitectureRoadMap.md`, `TECHNICAL_TARGETS.md`, `ARCHITECTURE.md` relié au fonctionnel, `README.md` orienté dev/IA et stratégie de tests détaillée dans `AGENTS.md` |
| 2026-11-26 | `9e4a7a0` | `feature/us-t05-prd-flight-search` | `EPIC-F1` / `EPIC-T2` (`US-T05`) | Rédaction de `docs/prd/PRD-F1.md` (contrat `POST /api/v1/flights/search`, règles métier, mapping Duffel API v2 + Stub, stratégie `@Transactional`, matrice de tests), diagrammes UML (`docs/uml/epic-f1-flight-search.md`), mise à jour `ADR-03` et `.env.example` |
| 2026-11-26 | `96086d2` | `feature/epic-f1-flight-search` | `EPIC-F1` / `EPIC-T2` (`US-T06`) | Modèles domaine vols + validation cross-field (`@ValidFlightSearchRequest`), interface `FlightProvider`, `DuffelFlightAdapter` (`RestClient` v2, timeouts stricts, mapping ISO-8601), `StubFlightProvider`, handlers `502`/`504` dans `GlobalExceptionHandler` et tests unitaires + `MockRestServiceServer` |
| 2026-11-26 | `e64f134` | `feature/epic-f1-flight-search` | `EPIC-F1` / `EPIC-T2` (`US-T07`) | Endpoint `POST /api/v1/flights/search`, `FlightSearchService` (hors `@Transactional`, filtrage budget/escales, tri prix/durée, résilience logs), `SearchLogService` (`@Transactional`), migration `V2__extend_search_logs.sql` (H2 + PostgreSQL 18) et 14 nouveaux tests (unitaires, `@WebMvcTest`, `@SpringBootTest`) |
| 2026-11-26 | `9c2145b` | `feature/epic-f1-flight-search` | `EPIC-F1` / `EPIC-T2` (`US-T08`) | Interface Angular 22 Standalone Zoneless (`FlightSearchService`, `FlightSearchPageComponent`, `FlightOfferDetailComponent`, Reactive Forms + validateurs cross-field, Signals, états loading/vide/budget/erreur, presets sandbox) et tests Vitest |
| 2026-12-05 | `b00d8fe` | `feature/epic-f1-flight-search` | `EPIC-T2` (`US-T08`) | Ajout `TODO.md` et `Alignerr.md` au `.gitignore`, désactivation télémétrie Angular CLI (`analytics: false`) et mise à jour du journal des commits |
| 2026-12-08 | `11df097` | `feature/epic-f1-flight-search` | `EPIC-T1` / `EPIC-T2` | Mise à jour des actions GitHub CI vers les versions natives Node 24 (`actions/checkout@v7`, `actions/setup-java@v6`, `actions/setup-node@v7`) pour supprimer les warnings de dépréciation Node 20 / `setup-java@v4` |
| 2026-12-08 | *(PRD `EPIC-F2`)* | `feature/epic-f2-prd-flexible-search` | `EPIC-F2` (`US-F05`, `US-F06`) | Rédaction de `docs/prd/PRD-F2.md` (contrat `POST /api/v1/flights/search/flexible`, combinatoire bornée `<= 7`, Decorator `CachingFlightProvider`, résilience partielle, Flyway `V3`, UI Angular, matrice de tests), diagrammes UML (`docs/uml/epic-f2-flexible-search.md`), mise à jour `USER_STORIES.md`, `docs/README.md` et `.gitignore` (`INTERVIEW_BANK.md`) |
