# PRD-F5 — Détail Multi-modal, Redirection Réservation, Alertes à la Demande & Données Réelles (`EPIC-F5`)

| Champ | Valeur |
| :--- | :--- |
| **EPIC Fonctionnelle** | `EPIC-F5` — Rendre la comparaison actionnable jusqu'à la réservation et la vérification live des alertes (Jalon **V3.1 / V4**, Priorité `P1`) |
| **User Stories Fonctionnelles** | `US-F15`, `US-F16`, `US-F17`, `US-F18` ([USER_STORIES.md](../USER_STORIES.md)) |
| **EPIC Technique associée** | `EPIC-T7` (`US-T22` → `US-T25`) |
| **Dépendance stricte** | `EPIC-F4` (`feature/epic-f4-e2e-and-traceability`) |
| **Statut** | 🟡 Spécifié (`feature/epic-f5-f6-prd`) — en attente de validation avant code |

---

## 1. Contexte & Objectif Produit

À l'issue d'`EPIC-F4`, TripMint permet de comparer avion, train et hébergement avec un score, mais plusieurs frustrations fonctionnelles subsistent :
1. Sur **`Comparer`** (`/compare`), les options restent **synthétiques** (pas d'horaires détaillés, ni segments/gares, ni détail d'hébergement).
2. Aucune action de **conversion / réservation** n'existe (pas de redirection vers les sites partenaires).
3. Sur un environnement de démo/VM (`cron` toutes les 6 h), il est impossible de **tester immédiatement une alerte** sur un favori.
4. L'utilisateur ne sait pas toujours clairement si les prix affichés proviennent de **Duffel Sandbox** ou des **stubs de démonstration**.

---

## 2. User Stories & Règles Métier

### `US-F15` — Fiche détail complète dans `Comparer` & passerelle `Recherche` ↔ `Comparer`
* **En tant que** voyageur, **je veux** ouvrir le détail d'une option dans `/compare` (horaires aller/retour, aéroports/gares, escales, transporteur, détail hébergement) et basculer facilement depuis `/search` vers `/compare` avec mes critères, **afin de** prendre ma décision sans ressaisir ma recherche.
* **Règles métier :**
  * Enrichir `TransportOption` (`FlightTransportOption`, `TrainTransportOption`) avec `segments` / `slices` structurés (`departureAt`, `arrivalAt`, `originCode`, `destinationCode`, `durationMinutes`, `carrierName`, `number`).
  * Enrichir `StayEstimate` avec `propertyName`, `category` (ex. `Hôtel 3*`), `neighborhood`, `nightlyPrice`, `nights`, `rooms`.
  * Ajouter un tiroir/panneau de détail réutilisable dans `ComparePageComponent` (fermeture `Échap`, accessible clavier).
  * Ajouter un lien « Comparer avec le train & séjour » dans `FlightSearchPageComponent` qui transmet `origin`, `destination`, `departureDate`, `returnDate`, `passengers`, `maxBudget` en query params vers `/compare`.

### `US-F16` — Redirection partenaire pour réserver (*deep-links*)
* **En tant que** voyageur, **je veux** cliquer sur un lien « Voir & réserver » depuis le détail d'un vol, d'un train ou d'un hébergement, **afin de** finaliser ma réservation sur le site partenaire avec mes critères pré-remplis.
* **Décision d'architecture (KISS / Sécurité) :**
  * **Phase V4 (retenue ici) :** **redirection externe (*deep-links*)** construite côté back-end derrière une interface `BookingLinkBuilder` (Google Flights / Skyscanner pour avion, Trainline / SNCF Connect pour train, Booking.com pour hébergement). Aucun paiement, aucune donnée bancaire, aucune conformité PCI-DSS ni SAV à porter.
  * **Hors périmètre (option future `EPIC-F7`) :** réservation in-app via *Duffel Orders API (Test Mode)* uniquement si un besoin de démo transactionnelle/idempotence est exprimé.
  * Tout lien externe s'ouvre dans un nouvel onglet (`target="_blank" rel="noopener noreferrer"`) avec un libellé explicite *« Redirection vers le partenaire — prix indicatifs »*.

### `US-F17` — Vérification manuelle d'un favori (« Vérifier maintenant »)
* **En tant qu'** utilisateur connecté, **je veux** déclencher la vérification tarifaire d'un favori à la demande depuis `/saved-searches`, **afin de** rafraîchir le dernier prix et tester/déclencher mes alertes sans attendre le cron de 6 h.
* **Règles métier :**
  * Endpoint authentifié **`POST /api/v1/saved-searches/{id}/check`**.
  * Isolation stricte propriétaire (`404` si le favori appartient à un autre utilisateur).
  * Réutilise **exactement** le flux sans transaction HTTP de `PriceMonitoringScheduler` + `AlertEvaluationService` (atomique snapshot + alerte + `lastCheckedAt`).
  * Garde-fou anti-abus : cooldown minimal configurable (ex. **60 secondes** par favori, sinon `429 Too Many Requests` en `ApiError`, désactivable en test/démo).

### `US-F18` — Transparence des sources de données & activation Duffel Sandbox
* **En tant que** voyageur (ou recruteur testant la démo), **je veux** voir clairement quelle source fournit les données affichées (`Duffel Sandbox`, `Stub démo`, etc.), **afin de** distinguer les offres de test réalistes des données simulées.
* **Règles métier :**
  * Afficher un badge discret en haut des résultats (`Données : Duffel Sandbox` / `Mode démo simulé`).
  * Documenter dans `docs/providers/DUFFEL.md` le basculement `FLIGHT_PROVIDER_TYPE=duffel` sur la VM (avec `DUFFEL_ACCESS_TOKEN` dans `.env` uniquement).
  * *Extension optionnelle documentée (non bloquante) :* connecteur `NavitiaTrainScheduleProvider` (API publique SNCF/Navitia gratuite pour horaires réels, prix restant estimés/stub faute d'API tarifaire publique gratuite).

---

## 3. Contrats API Impactés (Synthèse)

| Endpoint | Méthode | Évolution |
| :--- | :---: | :--- |
| `/api/v1/trips/compare` | `POST` | Ajout de `legs` / `segments` détaillés, `stayDetails` (`propertyName`, `category`, `nightlyPrice`, `rooms`) et `bookingLinks[]` (`label`, `url`, `partner`) |
| `/api/v1/saved-searches/{id}/check` | `POST` | *(Nouveau, JWT requis)* Vérifie immédiatement le favori ; retourne `{ savedSearch, alertTriggered, observedPrice, checkedAt }` ou `404` / `429` |
| `/api/v1/flights/search*` | `POST` | Ajout d'un `bookingUrl` optionnel par offre + `meta.dataSource` (`"DUFFEL_SANDBOX"` \| `"STUB_DEMO"`) |

---

## 4. Matrice Technique (`EPIC-T7`)

| US Tech | Sert | Contenu |
| :--- | :---: | :--- |
| **`US-T22`** | `US-F15` | Enrichir `TransportOption`/`StayEstimate` (segments + détail hôtel), tiroir détail Angular `/compare` et passerelle query params `/search` → `/compare` |
| **`US-T23`** | `US-F16` | Interface `BookingLinkBuilder` (Strategy/Factory), génération sûre d'URLs encodées (`UriComponentsBuilder`), boutons `Voir & réserver` + tests unitaires |
| **`US-T24`** | `US-F17` | Endpoint `POST /api/v1/saved-searches/{id}/check`, cooldown `429`, bouton « Vérifier maintenant » sur `/saved-searches`, rafraîchissement pastille alertes + tests |
| **`US-T25`** | `US-F18` | Badge source de données (`live sandbox` vs `stub`), doc d'activation `DUFFEL_ACCESS_TOKEN` sur VM + évaluation optionnelle Navitia |
