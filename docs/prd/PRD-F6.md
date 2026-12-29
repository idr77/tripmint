# PRD-F6 — Refonte UX/UI « Esprit Vacances » & Navigation Épurée (`EPIC-F6`)

| Champ | Valeur |
| :--- | :--- |
| **EPIC Fonctionnelle** | `EPIC-F6` — Offrir une expérience visuelle épurée, chaleureuse et orientée vacances (Transverse) |
| **User Stories Fonctionnelles** | `US-F19`, `US-F20` ([USER_STORIES.md](../USER_STORIES.md)) |
| **EPIC Technique associée** | `EPIC-T8` (`US-T26`, `US-T27`) |
| **Dépendance stricte** | Peut être réalisée indépendamment ou juste après `EPIC-F5` |
| **Statut** | 🟡 Spécifié (`feature/epic-f5-f6-prd`) — en attente de validation avant code |

---

## 1. Constat & Intention Design

Aujourd'hui, TripMint est fonctionnellement très riche mais son interface souffre de deux défauts :
1. **Un rendu trop « technique / brut »** (beaucoup de bordures grises, badges techniques comme `V2 · TripMint`, faible respiration visuelle, peu d'évocation du voyage).
2. **Une navigation trop chargée** (`Recherche`, `Comparer`, `Découvrir`, `Mes favoris`, `Historique`, `Alertes`, nom utilisateur, `Déconnexion` tous alignés au même niveau).

### Direction artistique : **« Esprit Vacances & Clarté »**
Évoquer l'évasion, la simplicité et le soleil **sans jamais surcharger ni perdre en lisibilité** :
* **Palette lumineuse & apaisante (tokens CSS dans `styles.scss`) :**
  * **Fond général :** sable très doux / crème (`#FAF8F4` ou `#F8FAFB`) au lieu du gris froid.
  * **Primaire (action / voyage) :** bleu-vert lagon / menthe profonde (`#0F766E` / `#0D9488`, fidèle au nom **TripMint**).
  * **Accent chaleureux (soleil / bonnes affaires) :** corail / ambre doux (`#EA580C` / `#F59E0B`) utilisé avec parcimonie (badges `Bonne affaire`, icône favori, CTA secondaires).
  * **Surfaces :** blanc pur (`#FFFFFF`), ombres légères diffuses (`box-shadow` subtil) plutôt que de lourdes bordures grises.
  * **Badges de mode :** codes couleur doux (bleu ciel pour **Avion**, vert sauge pour **Train**, sable/ambre pour **Hébergement**).
* **Typographie & hiérarchie :**
  * Police moderne et accueillante (`Plus Jakarta Sans` ou `Inter` avec fallback système propre).
  * Titres plus courts, sous-titres aérés, espacements généreux (`1.5rem–2rem` entre sections).
* **Évocation voyage discrète :**
  * Bandeau de recherche doux (dégradé subtil lagon → ciel pâle), pictogrammes cohérents (avion, train, hôtel, cloche, cœur), suppression des mentions techniques (`V2 · TripMint` → simple logo **TripMint**).
  * Messages et libellés orientés voyageur (*« Où partez-vous ? »*, *« Bonnes affaires du moment »*).

---

## 2. User Stories & Règles UX

### `US-F19` — Design System « Esprit Vacances » & cartes épurées
* **En tant que** voyageur, **je veux** une interface lumineuse, respirante et chaleureuse qui évoque les vacances, **afin que** la recherche d'un voyage soit agréable plutôt que laborieuse.
* **Critères d'acceptation :**
  * Tous les tokens visuels centralisés dans `frontend/src/styles.scss` (`--tm-bg`, `--tm-surface`, `--tm-primary`, `--tm-accent`, `--tm-radius-lg`, `--tm-shadow-soft`).
  * Uniformisation visuelle sur **toutes** les pages : `Home`/`Landing`, `Recherche` (`/search`), `Comparer` (`/compare`), `Favoris`, `Historique`, `Alertes`, `Login`/`Register`.
  * Cartes d'offres épurées : 1 information forte (prix total), 1 itinéraire lisible (départ → arrivée + durée + escales), actions secondaires discrètes.
  * Respect de l'accessibilité : contraste WCAG AA (`>= 4.5:1`), focus clavier visible, responsive mobile (`375px`) et desktop (`1280px+`).
  * Respect du budget CSS Angular (`anyComponentStyle` dans `angular.json`).

### `US-F20` — Navigation épurée & unifiée
* **En tant que** voyageur, **je veux** une barre de navigation courte et intuitive, **afin de** trouver immédiatement l'essentiel (`Rechercher`, `Comparer`, mon espace).
* **Architecture cible du header :**
  * **À gauche :** logo **TripMint** (lien vers `/`).
  * **Au centre (2 entrées principales maximum) :** **`Vols`** (`/search` ou `/` connecté) · **`Avion + Train`** (`/compare`).
  * **À droite :**
    * *Visiteur anonyme :* `Découvrir` (`/landing`, uniquement si hors `/`) · `Connexion` · bouton `Créer un compte`.
    * *Utilisateur connecté :* icône cloche **`Alertes`** (pastille compteur si `> 0`) · menu déroulant **`Mon compte`** (nom d'utilisateur) regroupant **`Mes favoris`**, **`Historique`**, **`Déconnexion`**. *(Le lien `Découvrir` est masqué pour les connectés.)*
  * **Responsive mobile :** barre compacte sans débordement ni empilement désordonné.

---

## 3. Matrice Technique (`EPIC-T8`)

| US Tech | Sert | Contenu |
| :--- | :---: | :--- |
| **`US-T26`** | `US-F19` | Refonte des tokens CSS « Esprit Vacances » dans `styles.scss`, épuration des cartes/formulaires/badges sur `/search`, `/compare`, `/saved-searches`, `/history`, `/alerts`, `/login`, `/register` |
| **`US-T27`** | `US-F20` | Simplification du header (`app.ts`/`app.html`/`app.scss`) avec menu `Mon compte`, masquage de `Découvrir` connecté, mise à jour des tests Vitest & E2E Playwright impactés par les nouveaux sélecteurs de navigation |
