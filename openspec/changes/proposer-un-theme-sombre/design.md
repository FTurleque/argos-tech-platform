# Conception : proposer un thème clair ou sombre

**Niveau de conception** : allégée — une préférence sur le modèle de la mise en page (AFF-03) ; l'enjeu est la vérification des contrastes des huit palettes.

## Contexte technique

- [EXISTANT] La mise en page est une préférence lue par `GET /api/v1/preferences` et écrite par `PUT /api/v1/preferences/mise-en-page` (`argos-ui/src/api/veille.ts`).
- [EXISTANT] Chaque mise en page déclare sa palette (`argos-ui/src/mises-en-page/*/palette.ts`) et `contraste.ts` en vérifie les rapports.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| AFF-12 | Composants ; Palettes | — |

## Objectifs et non-objectifs

**Objectifs :**
- Variables CSS par thème, sans dupliquer les composants des mises en page.

**Non-objectifs :**
- Thème par page ou par mise en page.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `workspace` | colonne de thème, valeurs admises | — | modifié |
| `api` | `theme`, `themeChoisi`, route de choix | — | modifié |
| Vue.js 3 SPA | attribut `data-theme` sur la racine, bouton, palettes sombres | lire le thème avant la session | modifié |
| Client desktop Electron | `nativeTheme.themeSource` et couleur de fond au démarrage selon le dernier thème connu | décider du thème à la place du serveur | modifié |

## Palettes

[DÉCISION] Chaque `palette.ts` exporte une variante `claire` et une variante `sombre` ; le cadre lit des variables CSS (`--fond`, `--texte`, `--accent`…) posées sous `:root[data-theme="sombre"]`. « Système » pose l'attribut d'après `prefers-color-scheme` et suit son changement. Un script inline de `index.html` pose l'attribut avant le premier rendu, d'après `prefers-color-scheme`, pour éviter l'éclair blanc. `contraste.ts` vérifie les deux variantes de chaque palette ; un test échoue si une paire texte/fond passe sous le seuil (AFF-12-S3).

## Persistance et intégrité

Migration V57 : colonne `theme` nullable de `workspace_preference_utilisateur`, contrainte `CHECK (theme IN ('SYSTEME','CLAIR','SOMBRE'))` ; nulle vaut `SYSTEME`.

## Sécurité et isolation

Non applicable — préférence d'affichage du seul appelant, sous la RLS existante des préférences.

## Performance et stratégie de mesure

Non applicable — aucune lecture supplémentaire : le thème arrive avec les préférences déjà lues.
