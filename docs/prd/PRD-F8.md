# PRD-F8 — Intégration d'APIs Réelles : Vols, Trains, Bus & Hébergements (`EPIC-F8`)

| Champ | Valeur |
| :--- | :--- |
| **EPIC Fonctionnelle** | `EPIC-F8` — Remplacer progressivement les stubs `flight` (sandbox), `train`, `bus` et `stay` par des connecteurs d'APIs externes réelles (Jalon **V5 / Open Data & Partenariats**, Priorité `P2`) |
| **User Stories Fonctionnelles** | `US-F24`, `US-F25`, `US-F26`, `US-F29` ([USER_STORIES.md](../USER_STORIES.md)) |
| **EPIC Technique associée** | `EPIC-T10` (`US-T31`, `US-T32`, `US-T33`, `US-T36`, `US-T37`, `US-T38`) |
| **Dépendance stricte** | `EPIC-F7` (vue unifiée + `Strategy` `TransportProvider` / `StayProvider`) |
| **Statut** | 🟡 Implémenté (`feature/epic-f8-places-multi-origin`) |

---

## 1. Réalité du Marché des APIs (Vols, Trains, Bus & Hébergements)

| Domaine | API gratuite / accessible | Limite principale | Stratégie retenue |
| :--- | :--- | :--- | :--- |
| **Vols** | **Travelpayouts / Aviasales Data API v3** (inscription affiliée gratuite) ; **Duffel Sandbox** (données test) | Tarifs récents en cache (Travelpayouts) ou fictifs (Duffel Test) | **`TravelpayoutsFlightAdapter`** (`FLIGHT_PROVIDER_TYPE=travelpayouts`) + fallback autocomplétion `StubAirportProvider` |
| **Trains** | **Transitous / MOTIS 2** (`api.transitous.org`, gratuit sans clé, 720 req/24 h) ; **SNCF / Navitia Open Data** (portail token parfois indisponible) | Fournit **horaires, gares et correspondances réels**, mais pas les prix commerciaux | **`TransitousTrainAdapter`** (`TRAIN_PROVIDER_TYPE=transitous`) + **`NavitiaTrainAdapter`** (`navitia`), prix estimés + lien Trainline |
| **Bus** | **Transitous / MOTIS 2** mode `COACH,BUS` (gratuit sans clé) ; aucune API tarifaire publique gratuite (FlixBus / BlaBlaCar Bus) | Horaires/arrêts réels quand présents en GTFS, pas de prix temps réel | **`TransitousBusAdapter`** (`BUS_PROVIDER_TYPE=transitous`) + `StubBusProvider`, prix estimés + lien Omio |
| **Hébergements** | **OpenStreetMap Overpass API** (`overpass-api.de`, gratuit sans clé) | Vrais noms d'hôtels, catégories étoiles et rues/quartiers, mais sans prix live ni photos | **`OverpassStayAdapter`** (`STAY_PROVIDER_TYPE=overpass`) avec fallback `StubStayProvider` + lien Booking.com |

---

## 2. User Stories & Architecture Cible (`Adapter` + `Strategy` + `ConditionalOnProperty`)

### `US-F24` — Connecteur Trains réel (`Navitia / SNCF`)
* **En tant que** voyageur, **je veux** voir des **horaires et trajets train réels** (gares, durées, correspondances), **afin de** préparer un trajet réaliste même sans prix commercial direct.
* **Architecture :** `NavitiaTrainAdapter implements TransportProvider` (package `com.tripmint.multimodal.navitia/`, DTOs externes confinés comme `search/duffel/`), activé via `TRAIN_PROVIDER_TYPE=navitia` (sinon `stub`), timeouts stricts `RestClient` + fallback sans bloquer avion/bus.

### `US-F25` — Connecteur Bus externe prêt à brancher
* **En tant que** produit évolutif, **je veux** isoler le futur fournisseur bus derrière un `Adapter` configurable (`BUS_PROVIDER_TYPE=stub|<partner>`), **afin de** brancher une API commerciale (Omio/FlixBus/BlaBlaCar) sans modifier l'orchestrateur ni le front.

### `US-F26` — Connecteur Hébergements réel (multi-offres & détails riches)
* **En tant que** voyageur, **je veux** consulter de **vraies propositions d'hébergement** (nom, photo, note voyageurs, politique d'annulation, prix/nuit réel) au lieu d'une estimation unique, **afin de** choisir un séjour concret sous mon budget.
* **Architecture :** faire évoluer `StayProvider` de `Optional<StayEstimate>` vers `List<StayOption>` (avec `StayOption` enrichi : `photoUrl`, `rating`, `reviewCount`, `freeCancellation`, `bookingUrl`), activé via `STAY_PROVIDER_TYPE=stub|<partner>`.

---

## 3. Impacts UI à prévoir lors du passage aux APIs réelles

| Impact | Modification UI nécessaire |
| :--- | :--- |
| **1. Prix estimé vs prix confirmé** *(Navitia / horaires sans tarif)* | Badge clair **`Prix estimé`** (vs **`Tarif live`** / **`Sandbox`**) sur chaque carte + tooltip explicatif ; ne pas mélanger silencieusement une estimation et un prix temps réel dans le score `BALANCED` sans l'indiquer. |
| **2. Latences & échecs hétérogènes** *(1 API lente ou quota 429 dépassé)* | Affichage **progressif ou bannière partielle précise** par mode (*« Train temporairement indisponible — offres avion & bus affichées »*), bouton « Réessayer ce mode » au lieu de tout faire échouer. |
| **3. Liste multi-hôtels** *(au lieu d'1 estimation)* | Dans le tiroir détail ou un onglet `+ Hébergement`, afficher un **sélecteur compact de 3–5 hébergements** (miniature photo, note `/10`, badge `Annulation gratuite`, prix/nuit) et recalculer instantanément `totalTripPrice = transport + séjour sélectionné`. |
| **4. Qualité des gares / stations** | L'autocomplétion devra accepter les **gares/stations** (ex. `Paris Gare de Lyon`, `London St Pancras`) en plus des codes IATA (`PAR`, `LON`), via une abstraction `PlaceSuggestion` (`AIRPORT`, `CITY`, `TRAIN_STATION`, `BUS_STATION`). |
| **5. Mentions légales & fraîcheur** | Horodatage du relevé (*« Mis à jour il y a 2 min »*), lien direct vers le partenaire pour le prix définitif, et conformité d'attribution (ex. mention *Open Data SNCF / Navitia*). |

---

## 4. Matrice Technique (`EPIC-T10`)

| US Tech | Sert | Contenu |
| :--- | :---: | :--- |
| **`US-T31`** | `US-F24` | `NavitiaTrainAdapter` (`RestClient`, DTOs confinés, `MockRestServiceServer`), flag `TRAIN_PROVIDER_TYPE`, distinction `priceType: LIVE \| ESTIMATED \| SANDBOX \| DEMO` |
| **`US-T32`** | `US-F25` | Configuration `BUS_PROVIDER_TYPE`, contrat d'adaptateur prêt + résilience/circuit-breaker simple par fournisseur |
| **`US-T33`** | `US-F26` | Évolution `StayProvider` → `List<StayOption>` (note, annulation gratuite, deep-link), sélecteur d'hébergement UI + autocomplétion `PlaceSuggestion` + `alternativeOrigins` |
| **`US-T36`** | `US-F24` | `TransitousTrainAdapter` (`api.transitous.org/api/v1/plan`, sans clé, `PriceType.ESTIMATED`, `MockRestServiceServer`) + flag `TRAIN_PROVIDER_TYPE=transitous` |
| **`US-T37`** | `US-F26` | `OverpassStayAdapter` (`overpass-api.de`, vrais hôtels OSM, fallback `StubStayProvider`, `MockRestServiceServer`) + flag `STAY_PROVIDER_TYPE=overpass` |
| **`US-T38`** | `US-F29` | `TravelpayoutsFlightAdapter` (`aviasales/v3/prices_for_dates`, vrais prix cachés via `TRAVELPAYOUTS_TOKEN`, `MockRestServiceServer`) + flag `FLIGHT_PROVIDER_TYPE=travelpayouts` + fix `StubAirportProvider` |
