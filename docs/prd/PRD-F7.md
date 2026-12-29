# PRD-F7 — Recherche Unifiée Multi-modale : Avion, Train, Bus & Hébergement (`EPIC-F7`)

| Champ | Valeur |
| :--- | :--- |
| **EPIC Fonctionnelle** | `EPIC-F7` — Remplacer les 2 écrans séparés (`Vols` / `Avion + Train`) par **une seule vue de recherche unifiée** avec choix du mode de transport et options d'hébergement (Jalon **V4**, Priorité `P1`) |
| **User Stories Fonctionnelles** | `US-F21`, `US-F22`, `US-F23` ([USER_STORIES.md](../USER_STORIES.md)) |
| **EPIC Technique associée** | `EPIC-T9` (`US-T28`, `US-T29`, `US-T30`) |
| **Dépendance stricte** | `EPIC-F5` (`58cccda`) + `EPIC-F6` (`7282ed8`) |
| **Statut** | 🟡 Spécifié (`feature/epic-f7-prd-unified-search`) — en attente de validation avant code |

---

## 1. Problème Résolu & Vision Produit

Aujourd'hui, TripMint expose deux écrans redondants :
* **`Vols`** (`/search` ou `/` connecté) : complet (autocomplétion, dates flexibles, tendances 30 j, « Suivre ce trajet »), mais limité à l'avion.
* **`Avion + Train`** (`/compare`) : compare plusieurs modes + hébergement + score, mais sans dates flexibles, sans autocomplétion, ni favoris.

**Objectif d'`EPIC-F7` :** offrir **une seule entrée produit forte et différenciante** — un véritable **optimiseur de voyage multi-modal sous budget global** (`Avion` · `Train` · `Bus` · `+ Hébergement`), avec un parcours simple et un seul tiroir de détail menant à la réservation partenaire.

---

## 2. User Stories & Règles Métier

### `US-F21` — Ajouter le mode de transport **`BUS`**
* **En tant que** voyageur soucieux de mon budget, **je veux** pouvoir inclure le **bus longue distance** (`FlixBus` / `BlaBlaCar Bus`) dans ma recherche, **afin de** voir l'alternative la moins chère face au train et à l'avion.
* **Règles métier & architecture :**
  * Ajout de `BUS` dans `enum TransportMode { FLIGHT, TRAIN, BUS }`.
  * Ajout de `BusTransportOption` dans `sealed interface TransportOption permits FlightTransportOption, TrainTransportOption, BusTransportOption` *(exhaustive pattern matching garanti à la compilation)*.
  * Création de `StubBusProvider implements TransportProvider` (prix très bas, durées réalistes plus longues, segments horaires + arrêts).
  * Ajout du deep-link **FlixBus / Omio** dans `DefaultBookingLinkBuilder`.
  * *Aucune modification nécessaire dans `TripCompareService` ni `TripScoringService` (preuve concrète du principe **OCP** / pattern **Strategy**).*

### `US-F22` — Options d'hébergement modulables
* **En tant que** voyageur, **je veux** activer ou désactiver l'hébergement et choisir son type (`Hôtel`, `Appartement`, `Auberge de jeunesse`) ainsi qu'une gamme minimale (`Économique`, `Confort 3*`, `Supérieur 4*`), **afin de** piloter précisément mon budget global.
* **Règles métier :**
  * Nouveaux champs optionnels dans `TripCompareRequest` : `stayType` (`HOTEL` \| `APARTMENT` \| `HOSTEL`, défaut `HOTEL`) et `stayTier` (`BUDGET` \| `STANDARD` \| `COMFORT`, défaut `STANDARD`).
  * `StubStayProvider` applique des tarifs par nuit cohérents selon la destination, le type et la gamme (ex. `HOSTEL` moins cher, `APARTMENT` avantageux dès 3+ passagers, `COMFORT` plus élevé).
  * Si `returnDate == null` (aller simple) ou `includeStay == false`, aucun hébergement n'est ajouté au prix total.
  * Le détail de l'hébergement (nom, catégorie, quartier, nuits, chambres, prix/nuit) apparaît dans le tiroir de détail unifié et dans le lien Booking.com.

### `US-F23` — Vue de recherche unifiée (`/` connecté & `/search`)
* **En tant que** voyageur, **je veux** rechercher avion, train, bus et hébergement depuis **un seul écran**, **afin de** ne plus choisir entre deux pages différentes.
* **Règles UX & parcours :**
  * **Pills de sélection rapide** au-dessus ou en bas du formulaire : **`✈ Avion`** · **`🚆 Train`** · **`🚌 Bus`** · **`🏨 + Hébergement`** *(au moins 1 mode transport obligatoire ; quand `+ Hébergement` est actif, les 2 sélecteurs compacts `Type` & `Gamme` apparaissent en ligne)*.
  * **Conservation des acquis V1/V2** sans régression :
    * Autocomplétion aéroports/villes sur `Départ` et `Destination`.
    * Onglets `Dates fixes` / `Dates flexibles` :
      * En mode **`Dates fixes` + multi-modes (`TRAIN`/`BUS`/`+ Hébergement` cochés)** → appelle `POST /api/v1/trips/compare`.
      * En mode **`Dates fixes` + `Avion` uniquement (sans hébergement)** → peut réutiliser `POST /api/v1/flights/search` (tendance prix 30 j + « Suivre ce trajet » conservés !).
      * En mode **`Dates flexibles`** → conserve `POST /api/v1/flights/search/flexible` *(avec une mention discrète « Dates flexibles : avion uniquement en V4 » pour garder le moteur simple et borné)*.
  * **Header ultra-épuré :** suppression de l'onglet doublon **`Avion + Train`** → il ne reste que **`Rechercher`** (`/` ou `/search`), puis à droite **`Alertes`** et **`Mon compte`** (`Mes favoris`, `Historique`, `Déconnexion`).
  * **Compatibilité ascendante :** la route `/compare` redirige proprement vers `/search` (`redirectTo: 'search'`).

---

## 3. Compromis & Garde-fous (KISS / YAGNI)

| Idée / Risque | Décision recommandée |
| :--- | :--- |
| **Fusionner `dates flexibles` avec `Train + Bus + Hôtel` dès maintenant ?** | **Non (reporté).** Multiplier `7 créneaux × 3 modes × hébergement` exploserait la complexité UI/back sans vraie donnée live. Mieux vaut afficher un rappel clair « Dates flexibles : avion » et garder un produit lisible. |
| **Sélecteur d'hôtels multi-propositions (liste de 10 hôtels par trajet) ?** | **Non en V4.** 1 estimation cohérente selon `type + gamme` suffit pour comparer le budget global ; une vraie liste d'hôtels n'a de sens qu'avec une API live partenaire. |
| **Conserver `POST /api/v1/flights/search*` et `POST /api/v1/trips/compare` séparés côté API ?** | **Oui.** Aucune régression sur les tests existants, les favoris, les alertes, ni les tendances `price_snapshots` ; seule la **couche UI** est unifiée intelligemment. |
| **Données réelles Bus / Train ?** | Pas d'API gratuite publique pour les prix bus/train (FlixBus/SNCF/Trainline sont privés). Rester assumé et transparent via le badge `dataSource` (`DUFFEL_SANDBOX` / `HYBRID_DEMO` / `STUB_DEMO`). |

---

## 4. Matrice Technique (`EPIC-T9`)

| US Tech | Sert | Contenu |
| :--- | :---: | :--- |
| **`US-T28`** | `US-F21` | `TransportMode.BUS`, `BusTransportOption`, `StubBusProvider`, lien partenaire FlixBus/Omio dans `DefaultBookingLinkBuilder`, tests unitaires & intégration |
| **`US-T29`** | `US-F22` | `StayType`, `StayTier`, enrichissement `TripCompareRequest` & `StubStayProvider` (tarifs/noms cohérents selon type + gamme + destination), tests unitaires |
| **`US-T30`** | `US-F23` | Unification UI sur `FlightSearchPageComponent` (`/search` & `/` connecté) : pills `Avion`/`Train`/`Bus`/`+ Hébergement`, délégation propre vers `TripCompareService` ou `FlightSearchService`, header épuré (`Rechercher` unique), redirect `/compare` → `/search`, tests Vitest & E2E Playwright |
