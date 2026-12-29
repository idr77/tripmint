# Documentation — TripMint

Ce dossier regroupe l'ensemble de la documentation vivante du projet. Chaque fichier a une **responsabilité unique** pour éviter la duplication et faciliter la navigation (humains et agents IA).

---

## Cartographie & Liens entre Documentations

```text
[README.md]  (Entrée rapide & commandes)
     │
     ├──► [AGENTS.md]                    (Règles IA, principes code, stratégie tests, workflow)
     │
     └──► [docs/README.md]               (Ce hub)
               │
               ├──► [USER_STORIES.md]           (1. EPICs Fonctionnels → US Fonctionnelles → EPICs/US Techniques)
               │         │
               │         ├──► docs/prd/         (2. PRD & Contrats API JSON par EPIC fonctionnel)
               │         ├──► docs/uml/         (3. Diagrammes UML : séquences, classes, MCD)
               │         ├──► docs/providers/   (4. Documentation des fournisseurs externes — Duffel API v2)
               │         └──► [COMMIT_LOG.md]   (Suivi chronologique des commits liés aux US)
               │
               ├──► [ARCHITECTURE.md]           (5. ADRs déduits du fonctionnel, faiblesses & compromis)
               ├──► [ArchitectureRoadMap.md]    (6. Structure du dépôt & trajectoire d'évolution V1 → Phase 4)
               ├──► [TECHNICAL_TARGETS.md]      (7. Cibles techniques & compétences à travailler)
               └──► [DEPLOYMENT.md]             (8. Pipeline CD, environnement production, release & rollback)
```

---

## Index des Fichiers

| Fichier / Dossier | Contenu | Quand le mettre à jour |
| :--- | :--- | :--- |
| **[USER_STORIES.md](USER_STORIES.md)** | EPICs fonctionnels, EPICs techniques, User Stories, priorités (`P0`–`P2`), charges (`S`/`M`/`L`) et statuts | À chaque création, avancement ou clôture d'une US |
| **[COMMIT_LOG.md](COMMIT_LOG.md)** | Journal chronologique des commits reliés aux EPICs / US | **À chaque commit** |
| **[ARCHITECTURE.md](ARCHITECTURE.md)** | Décisions d'architecture (**ADR**) rattachées aux besoins fonctionnels et EPICs techniques + faiblesses/compromis | À chaque décision structurante ou changement de fournisseur/stack |
| **[ArchitectureRoadMap.md](ArchitectureRoadMap.md)** | Arborescence du monorepo et évolution cible par phase (V1 → V2 → V3 → Phase 4) | Lorsqu'un dossier/module structurant évolue ou qu'une phase est franchie |
| **[TECHNICAL_TARGETS.md](TECHNICAL_TARGETS.md)** | Objectifs d'apprentissage & sujets techniques ciblés (SQL, Patterns, Playwright, SonarQube, K8s…) | À chaque jalon ou compétence validée |
| **[DEPLOYMENT.md](DEPLOYMENT.md)** | Pipeline CD GitHub Actions, environnement `production`, secrets, migrations Flyway PostgreSQL managé, procédure de release `develop` → `main` & rollback | À chaque évolution du pipeline CD, des secrets ou de la cible d'hébergement |
| **[providers/DUFFEL.md](providers/DUFFEL.md)** | Guide technique de l'intégration **Duffel API v2** (config, timeouts, codes villes IATA, mapping, gestion `502`/`504`/`200`, routes sandbox) | À chaque évolution du connecteur ou changement d'API fournisseur |
| **[prd/PRD-F1.md](prd/PRD-F1.md)** | PRD & contrats JSON de `EPIC-F1` (recherche de vols à dates fixes, Duffel v2 + Stub) | Avant de coder `EPIC-T2`, et à chaque évolution de contrat API |
| **[uml/epic-f1-flight-search.md](uml/epic-f1-flight-search.md)** | Diagrammes UML Mermaid (séquence, classes Adapter, ERD `search_logs` V1→V2) | En parallèle des PRD et des migrations Flyway |
| **[prd/PRD-F2.md](prd/PRD-F2.md)** | PRD & contrats JSON de `EPIC-F2` (recherche à dates flexibles, Decorator cache, résilience, `search_logs` V3) | Avant de coder `EPIC-T3`, et à chaque évolution de contrat API |
| **[uml/epic-f2-flexible-search.md](uml/epic-f2-flexible-search.md)** | Diagrammes UML Mermaid de `EPIC-F2` (séquence flexible, Pattern Decorator `CachingFlightProvider`, ERD `search_logs` V3) | En parallèle de `PRD-F2.md` et de la migration Flyway `V3` |
| **[prd/PRD-F3.md](prd/PRD-F3.md)** | PRD & contrats JSON de `EPIC-F3` (tendances tarifaires *Window Functions*, Auth JWT stateless, favoris CRUD, alertes in-app `@Scheduled`, Flyway `V4`/`V5`) + **extension V2.1 `US-F14`** (historique personnel des recherches, Flyway `V6`, `/api/v1/search-history`, planifié post-`v2.0.0`) | Avant de coder `EPIC-T5`/`US-T21`, et à chaque évolution de contrat API |
| **[uml/epic-f3-pricing-auth-alerts.md](uml/epic-f3-pricing-auth-alerts.md)** | Diagrammes UML Mermaid de `EPIC-F3` (séquences Auth/Tendances & `@Scheduled`, architecture *Package by Feature*, ERD `V1`→`V5`) | En parallèle de `PRD-F3.md` et de la migration Flyway `V4`/`V5` |
| **[prd/PRD-F4.md](prd/PRD-F4.md)** | PRD & contrats JSON de `EPIC-F4` (comparateur multi-modal avion/train + hébergement, pattern Strategy, scoring `0..100`) | Jalon **V3** (`PR #18` → `#22`) |
| **[uml/epic-f4-multimodal-scoring.md](uml/epic-f4-multimodal-scoring.md)** | Diagrammes UML Mermaid de `EPIC-F4` (classes Strategy, séquence `TripCompareService`, scoring) | Jalon **V3** |
| **[prd/PRD-F5.md](prd/PRD-F5.md)** | PRD de `EPIC-F5` (détails multi-modaux, deep-links réservation partenaires, check manuel favori `429`, badge `dataSource`) | Jalon **V3.1 / V4** (`PR #23`, `#25`) |
| **[prd/PRD-F6.md](prd/PRD-F6.md)** | PRD de `EPIC-F6` (refonte UX/UI « Esprit Vacances » & navigation épurée avec menu `Mon compte`) | Jalon **V3.1 / V4** (`PR #23`, `#24`) |
| **[prd/PRD-F7.md](prd/PRD-F7.md)** | PRD de `EPIC-F7` (recherche unifiée Avion / Train / Bus / Hébergement, options `StayType`/`StayTier`) | Jalon **V4** (`PR #26`, `#27`) |
| **[prd/PRD-F8.md](prd/PRD-F8.md)** | PRD de `EPIC-F8` (APIs réelles Navitia/Transitous/Overpass/Travelpayouts/SerpAPI, géocodage dynamique, multi-offres hébergement & badges `priceType`) | Jalon **V5** (`PR #26`, `#28`, `#29`) |

> **Commandes de validation, couverture (JaCoCo/Vitest), tests E2E Playwright, Sonar et CD :** voir [README.md](../README.md) (commandes locales) et [DEPLOYMENT.md](DEPLOYMENT.md) (jobs CI `backend`/`frontend`/`e2e`/`docker`/`sonar`, CD et release `v2.0.0`).
