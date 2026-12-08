# Conception : regrouper la navigation et séparer « Actualités » de « Ma veille »

**Niveau de conception** : allégée — IHM et une lecture d'API dérivée de lectures existantes, sans donnée nouvelle.

## Contexte technique

- [EXISTANT] Navigation à plat dans `argos-ui/src/App.vue` (dix entrées, dont « Alertes » et « Poste » sur le desktop et « Intégrité » pour l'administrateur plateforme), routes en historique « hash » dans `argos-ui/src/router.ts`.
- [EXISTANT] Les actualités des sources web sont collectées et conservées (`signal/web/ActualitesWeb`, table `actualite`) et lues par `GET /api/v1/veille-web/actualites`.
- [PROPOSITION] Le thème d'une source (WEB-08) et la présentation par thèmes (PRF-13) viennent du changement `enrichir-ma-veille`, non implémentés.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| AFF-10 | D1, D2 | DC-1 |
| PRF-20 | D3 | DC-1 |
| PRF-21 | D4 | Non applicable |

## Objectifs et non-objectifs

**Objectifs :** une barre courte qui ne s'allonge plus à chaque fonction ; une frontière nette entre ce qui demande une action et ce qui informe.

**Non-objectifs :** état « lu / non lu » ; ouverture au survol ; nouvelles adresses pour les vues existantes.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `argos-ui` navigation | sous-menus « Actualités », « Suivre » et paramètres, entrées conditionnelles, repère de page | filtrer un élément de veille | modifié |
| `argos-ui` vue « Actualités » | page par thème, pagination, état vide | appeler une source externe | nouveau |
| `api` | `GET /api/v1/me/actualites` et `GET /api/v1/me/actualites/themes`, sur la lecture d'`ActualitesWeb` et les règles de visibilité de « Ma veille » | porter une règle métier propre à un thème | modifié |

## Modèle de domaine et invariants

- INV-1 : un élément paraît dans « Ma veille » ou dans « Actualités », jamais dans les deux (PRF-21).
- INV-2 : un thème n'apparaît dans le sous-menu que s'il compte au moins un élément visible de l'utilisateur dans la fenêtre de veille (PRF-20).

## Traitements et interactions

DC-1 — Que montre la navigation ? Organigramme, cible, AFF-10, PRF-20.

```mermaid
flowchart LR
  barre["Barre de navigation"] --> veille["Ma veille (#/veille)"]
  barre --> actu["Actualités ▾"]
  barre --> suivre["Suivre ▾"]
  barre --> inv["Inventaire"]
  barre --> alertes["Alertes (desktop)"]
  barre --> param["Paramètres ▾"]
  actu --> toutes["Toutes les actualités (#/actualites)"]
  actu --> theme["Un thème non vide (#/actualites?theme=…)"]
  actu --> gerer["Gérer mes sujets"]
  suivre --> decouvrir["Découvrir, quand la page existe"]
  suivre --> abos["Abonnements"]
  suivre --> rech["Recherche"]
  param --> profil["Profil"]
  param --> mep["Mise en page"]
  param --> poste["Poste (desktop)"]
  param --> integ["Intégrité (admin plateforme)"]
  param --> apropos["À propos"]
```

« Gérer mes sujets » mène à la page « Découvrir » quand elle existe, sinon à « Abonnements ».

## Décisions, alternatives et compromis

### D1 — Ouverture au clic

Retenue sur maquette. Le survol se ferme au moindre écart, ne fonctionne pas au toucher et gêne la navigation au clavier.

### D2 — Modèle « bouton et liste de liens »

Les sous-menus mènent à des pages : un bouton `aria-expanded` qui montre une liste de liens suffit. Le rôle ARIA `menu`, fait pour les commandes d'une application, imposerait une navigation aux flèches que les lecteurs d'écran n'attendent pas dans une barre de navigation.

[DÉCISION] Porteur du projet, 2026-12-08 : le choix d'une entrée referme le sous-menu et rend le focus au bouton du sous-menu, comme Échap.

### D3 — « Actualités » sur la lecture existante

La page s'appuie sur `ActualitesWeb` et sur les règles de visibilité de « Ma veille ». Tant que WEB-08 n'est pas livré, toutes les actualités tombent dans « Sans thème » et le sous-menu ne propose que « Toutes les actualités » et « Gérer mes sujets ».

### D4 — Ce qui demande une action reste dans « Ma veille »

Décision du porteur : une nouvelle version ou une fin de support peut demander une mise à jour, elle relève de la veille ; un article qui en parle relève de l'actualité. Les baromètres de l'emploi vont dans « Actualités » « pour l'instant ».

## Risques

- Un utilisateur cherche un article dans « Ma veille » par habitude → le guide d'« À propos » décrit la répartition (APR-02).

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AFF-10-S1, S2 | composant | test de la navigation selon le rôle et le client | preuve livrée : `argos-ui/tests/navigation-entrees.test.mjs`, `argos-ui/tests/vues/navigation.spec.ts` |
| AFF-10-S3, S4 | E2E | banc `e2e/accessibilite` (clavier, Échap, `aria-current`) dans les quatre mises en page | preuve livrée : `e2e/accessibilite/barre.spec.ts` (banc), `argos-ui/tests/vues/sous-menu.spec.ts`, `e2e/tests/veille.spec.ts` (quatre mises en page) |
| AFF-10-S5 | composant | test des routes | preuve livrée : `argos-ui/tests/vues/navigation.spec.ts` (anciennes adresses) |
| PRF-20-S1 à S3 | intégration et composant | test de `GET /api/v1/me/actualites` et de la vue | preuve livrée : `argos-server/src/test/java/io/argos/api/veille/ActualitesParThemeTest.java`, `argos-ui/tests/vues/actualites.spec.ts`, `e2e/tests/actualites.spec.ts` ; thème réel en attente de WEB-08 |
| PRF-21-S1 à S3 | intégration | tests de « Ma veille » et d'« Actualités » sur les mêmes données | S2 livrée : `ActualitesParThemeTest#prf21S2UnElementNeParaitPasDansLesDeuxPages` ; S1 (PRF-15) et S3 (`barometres-emploi`) à écrire avec ces changements |

## Documentation durable impactée

- Fiches `affichage-personnalise` et `profils-veille` ; guide de la fiche `a-propos-aide` ; arc42 §5.4.1 ; inventaire des diagrammes (DC-1).
