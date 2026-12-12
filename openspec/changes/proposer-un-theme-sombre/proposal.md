# Proposition : proposer un thème clair ou sombre

## Why — Pourquoi

Le 2026-12-11, le porteur du projet a demandé un sélecteur entre un thème clair et un thème sombre [EXIGENCE]. Il a décidé le même jour que le thème s'applique au cadre et aux quatre mises en page, qu'il offre les choix « Système », « Clair » et « Sombre », « Système » par défaut, qu'il soit mémorisé sur le compte et partagé entre le portail web et le desktop, et que le sélecteur soit un bouton de la barre, repris dans « Mise en page » [DÉCISION].

## What Changes — Changements

- Une préférence de thème du compte : `SYSTEME` (défaut), `CLAIR` ou `SOMBRE`, lue et écrite comme la mise en page.
- Un bouton de la barre, à gauche de l'icône de paramétrage, qui ouvre les trois choix ; le même choix dans « Mise en page ».
- Une palette sombre pour le cadre et pour chacune des mises en page `classique`, `fantaisie`, `gazette` et `journal`, aux contrastes vérifiés comme les palettes claires (AFF-05).
- Avant la lecture de la préférence, et sans session, l'IHM suit le thème du système, sans éclair de couleur à l'ouverture.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `affichage-personnalise` : AFF-12 ajoutée (thème clair ou sombre).

## Périmètre

### Inclus

- Préférence serveur, bouton, palettes sombres du cadre et des quatre mises en page, tests de contraste.

### Exclu

- Thème des courriels et des notifications du système d'exploitation.
- Toute autre palette que claire et sombre.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur | choisit son thème | [EXIGENCE] — porteur, 2026-12-11 |
| Personne sans session | voit le thème de son système | [DÉCISION] — porteur, 2026-12-11 |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Sélecteur clair / sombre | [EXIGENCE] | porteur, 2026-12-11 |
| Cadre et quatre mises en page ; « Système » par défaut, sur le compte ; bouton dans la barre et dans « Mise en page » | [DÉCISION] | réponses du porteur, 2026-12-11 |
| Préférence partagée entre les clients | [EXIGENCE] | AFF-03 |
| Contrastes vérifiés par mise en page | [EXIGENCE] | AFF-05 ; `argos-ui/src/mises-en-page/contraste.ts` |
| Une palette par mise en page | [EXISTANT] | `argos-ui/src/mises-en-page/*/palette.ts` |

## Écarts constatés

Aucun écart constaté — comparés : AFF-01 à AFF-10, `contraste.ts`, les quatre `palette.ts`.

## Impact

- **Composants** (noms de arc42 §5) : Quarkus Backend : `workspace` (préférence), `api` (route) ; Vue.js 3 SPA (cadre, palettes, bouton) ; client desktop Electron (couleur de fond de la fenêtre au démarrage).
- **Contrats d'interface** : champs `theme` et `themeChoisi` de `PreferencesEffectives`, `PUT /api/v1/preferences/theme` ; ajout sans rupture.
- **Données et persistance** : migration Flyway V56 (colonne de thème des préférences).
- **Sécurité, confidentialité, droits** : aucune.
- **Exploitation et observabilité** : aucune.
- **Documentation durable à mettre à jour** : fiche `affichage-personnalise` ; arc42 §8.7 ; guide intégré.
- **ADR** : ADR-0023 (Accepté) — le thème est une variante de chaque mise en page, pas une mise en page de plus. Aucune décision candidate à un nouvel ADR.

## Conception requise

allégée — une préférence de plus sur le modèle de la mise en page ; l'essentiel est la vérification des contrastes.

## Questions ouvertes

Aucune.
