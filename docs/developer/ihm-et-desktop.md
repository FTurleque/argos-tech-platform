# IHM et client desktop

## Organisation de l'IHM

| Dossier de `argos-ui/src/` | Rôle |
|---|---|
| `api/` | seul à appeler le serveur, par `appelerApi` |
| `contenu/` | modèles de vue et composants partagés |
| `views/` | écrans : appellent `api/`, préparent le modèle |
| `mises-en-page/` | quatre présentations du même modèle |
| `session/` | connexion OIDC, seul à appeler l'émetteur |

Les liens entre ces dossiers sont dessinés en [D-30](../architecture/arc42/05-vue-blocs.md#d-30--couches-de-lihm).

L'état est réactif et local au module ; il n'y a ni Pinia ni bibliothèque de traduction.

## Changer un écran

1. Préparez les données dans `views/`, jamais dans une mise en page.
2. Déclinez l'élément dans les quatre mises en page : `classique`, `journal`, `fantaisie`, `gazette`. Aucune n'omet un élément ni une mention.
3. Prenez les couleurs dans `palette.ts`.
4. Essayez au clavier, à 320 px de large, avec les états vide, en erreur et refusé.
5. Mettez à jour le guide de l'application, `argos-ui/src/contenu/guide-rubriques.json`, puis le guide du portail :

   ```bash
   node scripts/generer-guide-portail.mjs
   ```

6. Si l'écran a changé d'aspect, refaites sa capture : [Captures du guide utilisateur](../../e2e/README.md#captures-du-guide-utilisateur). Elle se prend sur la pile de test, jamais sur une installation réelle.

Une vue rare se charge à la demande dans `router.ts` : le paquet initial a un budget.

## Règles à ne pas contourner

- Les jetons restent en mémoire : ni stockage du navigateur, ni cookie, ni adresse, ni journal.
- Un contenu collecté s'affiche en texte : pas de `v-html`.
- L'IHM ne décide d'aucun droit. Elle montre ce que le serveur rend et traite 401, 403 et 404.
- Aucune adresse de serveur n'est figée dans le bundle.

Raisons : [ARCH-0023](../architecture/adr/ARCH-0023-mises-en-page-selectionnables.md), [SEC-0057](../architecture/adr/SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md).

## Client desktop

Le client affiche l'IHM, notifie et tient les réglages du poste. Il n'a ni base, ni logique métier. Processus et canaux : [D-31](../architecture/arc42/05-vue-blocs.md#d-31--processus-du-client-desktop). Modules et commandes : [README du client](../../argos-desktop/README.md).

La page et le processus principal ne se parlent que par les canaux de `argos-desktop/src/canaux.js`. Pour en ajouter un :

1. déclarez-le dans `canaux.js` et recopiez son nom dans `preload.js`, qui ne peut pas l'importer ;
2. ajoutez-le au type `ArgosDesktopBridge` de `argos-ui/src/env.d.ts` ;
3. dans le processus principal, vérifiez l'émetteur, le type et la taille de chaque argument ;
4. couvrez-le dans `argos-desktop/test/`.

Pour travailler avec rechargement à chaud, lancez `npm run dev` dans `argos-ui`, puis dans `argos-desktop`.

## Vérifier

```bash
npm --prefix argos-ui test
npm --prefix argos-ui run typecheck
npm --prefix argos-ui run build
node scripts/verifier-budget-ihm.mjs argos-ui/dist
npm --prefix argos-desktop run check
```
