# Déploiement & Release — TripMint

Ce document décrit le pipeline CD `.github/workflows/cd.yml` (migrations **Flyway** sur PostgreSQL managé + publication des artefacts) et la procédure manuelle de release de jalon (`develop` → `main`, `v2.0.0`).

> **État actuel (`US-T17`) :** aucun hébergeur d'exécution n'est encore choisi. Le pipeline CD automatise le build qualifié, la migration Flyway de la base `prod` et la publication des artefacts ; l'hébergement de l'API (`jar`), de la SPA Angular et du reverse proxy `/api` reste à brancher (voir §5) et la PR `develop` → `main` (`v2.0.0`) est l'action manuelle finale (voir §6).

---

## 1. Pipeline CD (`.github/workflows/cd.yml`)

| Élément | Valeur |
| :--- | :--- |
| **Déclencheurs** | `push` sur `main` + `workflow_dispatch` manuel (rejouable depuis `main`) |
| **Permissions** | `contents: read` uniquement (aucun droit d'écriture sur le dépôt, pas de création automatique de tag/release) |
| **Concurrence** | `group: CD-production`, `cancel-in-progress: false` : les déploiements sont sérialisés et une migration en cours n'est jamais interrompue |
| **Job `build`** | Checkout → Java 25 (`temurin`, cache Maven) → `./mvnw -B test` (H2 + Testcontainers PostgreSQL 18 sur `ubuntu-latest`) → `./mvnw -B -DskipTests package` → Node 24 (`cache: npm`) → `npm ci` → `npm test -- --watch=false` → `npm run build` → publication des artefacts `backend-jar` et `frontend-dist` (rétention 14 jours) |
| **Job `deploy`** | `needs: build`, `environment: production` (approbation manuelle possible) → vérification des secrets `PROD_DB_*` → `./mvnw -B -DskipTests flyway:migrate` sur la base managée → téléchargement des artefacts, `SHA256SUMS.txt` + `RELEASE.txt`, puis publication de `release-bundle` (rétention 30 jours) |

### Checklist CI (`.github/workflows/ci.yml`)

Avant d'ouvrir la PR de jalon `v2.0.0` (action manuelle, voir §6), la CI doit être verte sur **tous** les jobs :

| Job CI | Contenu | Prérequis / particulier |
| :--- | :--- | :--- |
| `backend` | `./mvnw test` (H2 + Testcontainers PostgreSQL 18 réel sur `ubuntu-latest`) + rapport JaCoCo | Java 25, Maven Wrapper exécutable |
| `frontend` | `npm ci`, `npm test -- --watch=false`, `npm run build` | Node 24 |
| `e2e` | `npx playwright install --with-deps chromium` puis `npm run e2e` (P1, erreur 504, P2, P3 et retour anonyme après login) ; rapport `playwright-report`/`test-results` publié en échec | **Navigateur Chromium** + dépendances système (`--with-deps` sur Linux/CI), Java 25, Node 24, ports `8080`/`4200` libres |
| `docker` | `docker compose -f backend/docker-compose.yml --env-file .env.example config --quiet` | Docker Compose |
| `sonar` | Génère JaCoCo + LCOV puis lance `SonarSource/sonarqube-scan-action@v9` et attend le Quality Gate | Secret GitHub Actions **`SONAR_TOKEN`** requis (et `SONAR_HOST_URL` si serveur self-hosted) ; **sans `SONAR_TOKEN`, les étapes sont ignorées et le job reste vert** (aucune analyse publiée) |

---

## 2. Environnement GitHub `production` & secrets

Créer l'environnement **`production`** dans `Settings → Environments` et y stocker les secrets (jamais dans le dépôt ni dans `.env` versionné) :

| Secret / variable | Obligatoire | Utilisation |
| :--- | :---: | :--- |
| `PROD_DB_URL` | ✅ CD + runtime | URL **JDBC** PostgreSQL managé, ex. `jdbc:postgresql://<host>:5432/<db>?sslmode=require` (pas une URI `postgres://`). Utilisée par Flyway (`FLYWAY_URL`) et à mapper vers `DB_URL` côté application. |
| `PROD_DB_USERNAME` | ✅ CD + runtime | Utilisateur PostgreSQL dédié aux migrations/runtime (`FLYWAY_USER` → `DB_USERNAME`). |
| `PROD_DB_PASSWORD` | ✅ CD + runtime | Mot de passe associé (`FLYWAY_PASSWORD` → `DB_PASSWORD`). |
| `PROD_JWT_SECRET` | Runtime (hors `cd.yml`) | Clé HMAC Base64 décodant au moins 32 octets, obligatoire en profil `prod` (`JWT_SECRET`). |
| `PROD_DUFFEL_ACCESS_TOKEN` | Runtime si `FLIGHT_PROVIDER_TYPE=duffel` | Token Duffel API v2 (`DUFFEL_ACCESS_TOKEN`) ; inutile si `FLIGHT_PROVIDER_TYPE=stub`. |

Variables d'environnement (`vars` ou configuration de la future plateforme d'hébergement) pour l'exécution applicative en `prod` :

| Variable applicative | Valeur attendue |
| :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Mappés depuis `PROD_DB_URL`, `PROD_DB_USERNAME`, `PROD_DB_PASSWORD` |
| `JWT_SECRET`, `JWT_EXPIRATION_SECONDS` | `PROD_JWT_SECRET`, défaut `86400` (24 h) |
| `FLIGHT_PROVIDER_TYPE` | `composite`, `serpapi`, `travelpayouts`, `duffel` ou `stub` (défaut `stub`) |
| `TRAIN_PROVIDER_TYPE` | `transitous`, `navitia` ou `stub` (défaut `stub`, `EPIC-F8` / V5) |
| `BUS_PROVIDER_TYPE` | `transitous` ou `stub` (défaut `stub`, `EPIC-F8` / V5) |
| `STAY_PROVIDER_TYPE` | `serpapi`, `overpass` ou `stub` (défaut `stub`, `EPIC-F8` / V5) |
| `DUFFEL_ACCESS_TOKEN` | Mappé depuis `PROD_DUFFEL_ACCESS_TOKEN` si mode `duffel` |
| `TRAVELPAYOUTS_TOKEN` | Requis si `FLIGHT_PROVIDER_TYPE=travelpayouts` ou `composite` |
| `SERPAPI_KEY` | Requis si `FLIGHT_PROVIDER_TYPE=serpapi`/`composite` ou `STAY_PROVIDER_TYPE=serpapi` (quota free-tier 250 req/mois) |
| `NAVITIA_API_KEY` | Requis uniquement si `TRAIN_PROVIDER_TYPE=navitia` |
| `ALERT_SCHEDULER_ENABLED`, `ALERT_SCHEDULER_CRON` | `true` (prod) et `0 0 */6 * * *` par défaut |

**Bonne pratique :** ajouter une règle de protection sur l'environnement `production` (reviewers obligatoires, branches de déploiement limitées à `main`). Le job `deploy` échoue explicitement avec un message clair si `PROD_DB_URL`, `PROD_DB_USERNAME` ou `PROD_DB_PASSWORD` manquent.

---

## 3. Migrations Flyway sur PostgreSQL managé

Le plugin `flyway-maven-plugin` est configuré dans `backend/pom.xml` :

* version **12.4.0** héritée du BOM Spring Boot 4.1.2 (aucune version de Flyway en dur) ;
* dépendances de plugin `flyway-database-postgresql` et `postgresql` (versions `${flyway.version}` / `${postgresql.version}` du BOM) pour que le pilote PostgreSQL soit disponible dans le classpath du plugin ;
* location `filesystem:src/main/resources/db/migration` : le job `deploy` peut migrer depuis un checkout neuf sans étape `compile`, et applique exactement les scripts embarqués dans le jar (`classpath:db/migration` côté Spring Boot).

Le job `deploy` exécute :

```bash
cd backend
./mvnw -B -DskipTests flyway:migrate
```

avec `FLYWAY_URL`, `FLYWAY_USER`, `FLYWAY_PASSWORD` injectés depuis les secrets `PROD_DB_*` (jamais passés en arguments de ligne de commande). Flyway applique `V1` → `V5` (et les futures migrations) de façon ordonnée et enregistre l'historique dans `flyway_schema_history` ; l'application démarre avec `spring.jpa.hibernate.ddl-auto=validate` et refusera de démarrer si le schéma diverge des entités.

Test local possible sur PostgreSQL 18 Docker :

```bash
docker compose -f backend/docker-compose.yml --env-file .env up -d
cd backend
FLYWAY_URL="jdbc:postgresql://localhost:5432/tripmint" \
FLYWAY_USER="tripmint" \
FLYWAY_PASSWORD="change-me" \
./mvnw -B -DskipTests flyway:info
```

*(remplacer `flyway:info` par `flyway:migrate` pour appliquer les migrations en local).*

---

## 4. Publication des artefacts

Le job `deploy` télécharge `backend-jar` (`backend/target/tripmint-backend-*.jar`) et `frontend-dist` (`frontend/dist/tripmint-frontend/browser`), produit `RELEASE.txt` + `SHA256SUMS.txt`, écrit un résumé dans `$GITHUB_STEP_SUMMARY` et publie l'artefact `release-bundle` (rétention 30 jours). Les artefacts restent attachés au run GitHub Actions consultable dans l'onglet *Actions*.

---

## 5. Ce qui reste à brancher pour un déploiement runtime

Aucun hébergeur n'étant défini, `cd.yml` ne prétend pas déployer l'application. Lorsque la cible sera choisie (PaaS, VM, conteneur, etc.), ajouter dans le job `deploy` (ou un job `release` dédié `needs: deploy`) :

1. la publication du jar back-end avec `SPRING_PROFILES_ACTIVE=prod` et le mapping des secrets `PROD_DB_*` → `DB_*`, `PROD_JWT_SECRET` → `JWT_SECRET`, `PROD_DUFFEL_ACCESS_TOKEN` → `DUFFEL_ACCESS_TOKEN` ;
2. l'hébergement statique de `frontend/dist/tripmint-frontend/browser` + un reverse proxy `/api` → back-end (les appels Angular sont relatifs `/api/v1/...`) ;
3. un *smoke test* post-déploiement (`GET /api/v1/health`, `GET /api/v1/pricing/trends/...`) et éventuellement un *deploy hook* propre à la plateforme ;
4. la gestion du multi-instances : le cache `CachingFlightProvider` est en mémoire JVM et le `@Scheduled` d'alertes est embarqué dans l'application (prévoir un seul réplica actif pour le scheduler ou un verrou distribué avant de scaler).

---

## 6. Procédure de release `v2.0.0` (`develop` → `main`)

> **Action manuelle finale obligatoire :** la branche `feature/epic-f3-p2` est poussée et sa **PR vers `develop` est ouverte** ; après merge et CI verte, la PR de jalon `develop` → `main` (`v2.0.0`) doit être ouverte manuellement. Le workflow CD ne crée ni PR, ni tag, ni release GitHub (`contents: read`).

1. **Vérifier `develop` :** toutes les PR `feature/*` de `V2` mergées (dont `feature/epic-f3-p2`), CI GitHub Actions verte sur tous les jobs (`backend`, `frontend`, `e2e`, `docker`, et `sonar` si `SONAR_TOKEN` est configuré — voir checklist §1).
2. **Validation locale avant PR :**
   ```bash
   cd backend && ./mvnw test
   cd ../frontend && npm test -- --watch=false && npm run build
   npm run test:coverage
   npx playwright install chromium && npm run e2e   # --with-deps sur Linux/CI
   cd .. && docker compose -f backend/docker-compose.yml --env-file .env.example config --quiet
   ```
3. **Préparer l'environnement `production`** sur GitHub : secrets `PROD_DB_*` (et `PROD_JWT_SECRET` / `PROD_DUFFEL_ACCESS_TOKEN` pour le runtime), reviewers éventuels, branche `main` autorisée.
4. **Ouvrir la PR de jalon `develop` → `main`** (titre suggéré `release: v2.0.0`), y présenter le bilan critique exigé par `AGENTS.md` (décisions, compromis, tests) et la faire valider/merger.
5. **Déclencher/laisser tourner le CD sur `main`** : le push de merge déclenche `cd.yml` (ou lancer `workflow_dispatch` sur `main`). Approuver le déploiement de l'environnement `production` si des reviewers sont configurés. Vérifier que `build` puis `deploy` sont verts et que Flyway a appliqué `V1` → `V5`.
6. **Tagger la release (manuel) :**
   ```bash
   git checkout main && git pull
   git tag -a v2.0.0 -m "TripMint v2.0.0"
   git push origin v2.0.0
   ```
   Créer ensuite la GitHub Release `v2.0.0` à partir du tag (les artefacts sont disponibles dans le run CD).

---

## 7. Rollback & points d'attention

* **Flyway Community n'a pas de `undo` automatique :** ne jamais modifier une migration déjà appliquée ; privilégier une migration correctrice `V6__...sql` en avant. Pour une régression critique, restaurer un *snapshot*/sauvegarde de la base managée pris **avant** l'approbation du job `deploy`.
* **Sauvegarde obligatoire avant release :** prendre un snapshot PostgreSQL managé avant de déclencher le CD ; vérifier `flyway_schema_history` après migration.
* **Cohérence schéma / application :** `ddl-auto=validate` empêche l'application de démarrer sur un schéma incompatible. Un rollback du jar seul n'est sûr que si la migration est rétro-compatible ; sinon corriger en avant.
* **Secrets :** aucune valeur réelle dans le dépôt ; utiliser uniquement les secrets de l'environnement `production`. `PROD_JWT_SECRET` doit être une clé Base64 décodant au moins 32 octets ; le profil `prod` n'a aucune valeur par défaut.
* **URL JDBC :** `PROD_DB_URL` doit commencer par `jdbc:postgresql://` (le job vérifie ce format) et inclure les paramètres TLS exigés par le fournisseur (`?sslmode=require`).
* **Rétention des artefacts :** `backend-jar` / `frontend-dist` 14 jours, `release-bundle` 30 jours ; archiver le bundle si nécessaire pour un rollback applicatif au-delà.
* **Concurrence :** les runs CD sont sérialisés (`cancel-in-progress: false`) pour ne jamais interrompre une migration ; ne pas lancer plusieurs `workflow_dispatch` simultanés.
