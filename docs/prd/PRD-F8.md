# PRD-F8 — Intégration d'APIs Réelles : Trains, Bus & Hébergements (`EPIC-F8`)

| Champ | Valeur |
| :--- | :--- |
| **EPIC Fonctionnelle** | `EPIC-F8` — Remplacer progressivement les stubs `train`, `bus` et `stay` par des connecteurs d'APIs externes réelles (Jalon **V5 / Partenariats**, Priorité `P2`) |
| **User Stories Fonctionnelles** | `US-F24`, `US-F25`, `US-F26` ([USER_STORIES.md](../USER_STORIES.md)) |
| **EPIC Technique associée** | `EPIC-T10` (`US-T31`, `US-T32`, `US-T33`) |
| **Dépendance stricte** | `EPIC-F7` (vue unifiée + `Strategy` `TransportProvider` / `StayProvider`) |
| **Statut** | 🟡 Spécifié (`feature/epic-f7-prd-unified-search`) — cadrage préparatoire avant accès API / partenariats |

---

## 1. Réalité du Marché des APIs (Train, Bus & Hébergement)

| Domaine | API gratuite / accessible | Limite principale | Stratégie recommandée |
| :--- | :--- | :--- | :--- |
| **Trains** | **SNCF / Navitia Open Data** (gratuit, clé API simple) | Fournit **horaires, gares et correspondances réels**, mais **rarement les prix commerciaux** (réservés aux partenaires Trainline / SNCF Connect / Omio) | Phase 1 : **`NavitiaTrainProvider`** (horaires réels + prix estimé clairement marqué « estimé »). Phase 2 : API commerciale partenaire |
| **Bus** | Aucune API tarifaire publique gratuite (FlixBus / BlaBlaCar Bus / Omio = partenaires) | Pas d'accès libre aux prix temps réel | Adapter prêt (`BusTransportProvider`) alimenté par `StubBusProvider` par défaut, activable par `@ConditionalOnProperty` dès qu'un partenariat est ouvert |
| **Hébergements** | Comptes affiliés/sandbox (**Booking.com Demand API**, **Expedia Rapid**, **Hotelbeds Test** — parfois sur dossier) | Validation partenaire nécessaire, quotas stricts, données riches (photos, notes, annulation) | Adapter prêt (`StayProvider` → `listOptions(...)`) avec fallback `StubStayProvider` en local/CI |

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
| **`US-T33`** | `US-F26` | Évolution `StayProvider` → `List<StayOption>` (photo, note, annulation gratuite, deep-link), sélecteur d'hébergement UI + autocomplétion `PlaceSuggestion` |
