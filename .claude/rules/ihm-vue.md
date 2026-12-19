---
paths:
  - "argos-ui/**"
---

# IHM Vue.js 3 (argos-ui)

S'applique au portail web, aussi embarqué tel quel par le client desktop. Références : GEN-0019, ARCH-0023 (mises en page), SEC-0057 (session OIDC), ARCH-0059 (pagination), ARCH-0061 (adresse du serveur), [arc42 §5.1 et §5.4.1](../../docs/architecture/arc42/05-vue-blocs.md), [§8.4 et §8.16](../../docs/architecture/arc42/08-concepts-transverses.md). Relecture : agent `relecteur-ihm-desktop`. Le desktop publié embarque l'IHM : une rupture du contrat REST le casse.

## Organisation de `src/`

| Dossier | Rôle |
|---|---|
| `api/` | seul à appeler le serveur, par `appelerApi` de `client.ts` ; un module par domaine ; `openapi.json` généré |
| `contenu/` | modèles de vue et composants partagés (`MentionsObligatoires.vue`, `PaginationListe.vue`), `guide.ts` et ses rubriques `guide-rubriques.json` |
| `views/` | écrans routés ; appellent `api/` et construisent les modèles de vue |
| `mises-en-page/` | présentation seule : `classique` (défaut et repli), `journal`, `fantaisie`, `gazette`, chacune `MiseEnPage<Nom>.vue` + `palette.ts`, registre `registre.ts` |
| `session/` | OIDC sans dépendance, seul à appeler l'émetteur |

- Ni Pinia ni bibliothèque d'i18n : état réactif de module, libellés français, dates `fr-FR`.
- Une lecture dépassée par une plus récente est ignorée (`contenu/lectures.ts`, `contenu/suivi-demontage.ts`).

## Mises en page (ARCH-0023)

- `mises-en-page/` n'importe que `vue`, les feuilles `@fontsource/…`, ses propres fichiers et `contenu/MentionsObligatoires.vue` ; aucun `fetch`, XHR, WebSocket, EventSource ni `sendBeacon` (`tests/architecture.test.mjs`).
- Les quatre mises en page reçoivent le même modèle (`mises-en-page/modele.ts`) et n'omettent aucun élément ni aucune mention (`tests/mises-en-page.test.mjs`). Un écran ou un élément nouveau se décline dans les quatre.
- Couleurs par les jetons de `palette.ts` ; contrastes 4,5:1 (texte) et 3:1 (composants), mouvement réduit respecté, contour de focus visible (`tests/contrastes.test.mjs`).

## API et contrat

- Tout appel passe par `appelerApi` (`api/client.ts`) : jeton porteur sur `/api/v1`, `ApiError(message, status, code)` en cas de refus, `motif` `DELAI_DEPASSE` ou `ANNULE` sans réponse. Pas de `fetch` direct hors de `session/`.
- Statuts HTTP : constantes de `api/statuts-http.ts` (`introuvableOuInterdit`, `nonAutorise`…), jamais un nombre en dur (`tests/statuts-http.test.mjs`).
- `api/openapi.json` est généré par le serveur ; le hook en refuse l'écriture. Régénération après un changement d'API : `mvn -f argos-server/pom.xml clean test -Dtest=ContratClientIhmTest -Dargos.contrat.regenerer=true`.
- Une interface qui décrit un schéma porte « (schéma `Nom`) » dans son commentaire ; un schéma a au plus une interface complète, les autres vues sont marquées « réduit » ou dérivées par `Pick` (`tests/contrat-types.test.mjs`, contrôle des `.ts` à plat de `api/` et `contenu/`).
- Chaque chemin et méthode appelés existent dans le contrat ; une famille de chemins non appelée par l'IHM figure dans `API_SEULE` (`tests/contrat-api.test.mjs`).
- Listes : format ARCH-0059 `{ items, page, size, total }`, navigation par `PaginationListe.vue`.
- Aucune règle de droits dans l'IHM : elle affiche ce que le serveur renvoie et traite 401, 403 et 404.

## Session et sécurité (SEC-0057)

- Jetons en mémoire seulement, jamais dans une adresse ni un journal ; aucun cookie. Seuls `session/session.ts` (demande transitoire de connexion) et `contenu/suivi-poste.ts` touchent au stockage du navigateur (`tests/securite-session.test.mjs`, hook).
- Aucun `console.` dans `session/` ni `api/` ; l'ordre de démarrage de `main.ts` (`installerSession`, `demarrerSession`, `router.replace`, `createApp`) est figé par le même test.
- Contenu externe collecté : texte échappé par Vue, aucun `v-html`. Seuls les liens `http` et `https` sont cliquables (`contenu/liens.ts`, `tests/liens.test.mjs`), avec `rel="noopener noreferrer"`.
- Aucune adresse de serveur ni d'émetteur figée dans le bundle de production ; `localhost` seulement sous `import.meta.env.DEV` (`tests/bundle.test.mjs`, `scripts/verifier-adresses-figees.mjs`). Priorité de l'adresse : pont desktop, `VITE_ARGOS_API_URL`, origine (`api/adresse-serveur.ts`).
- Aucune requête hors du serveur et de l'émetteur OIDC ; polices embarquées par `@fontsource`, licence OFL dans `NOTICE` (`tests/polices.test.mjs`).
- Un fichier de `public/` est servi sans session : son chemin figure dans `quarkus.http.auth.permission.public.paths` d'`argos-server` et dans la liste fermée `CHEMINS_PUBLICS_ADMIS` de `CheminsPublicsTest`.
- Toute vue sauf les quatre publiques (`/a-propos`, `/a-propos/guide`, `/connexion`, `/compte-non-cree`) exige une session (`tests/garde.test.mjs`).

## Accessibilité (RGAA)

- Clavier complet, focus visible, aucun `tabindex` positif, noms accessibles sur chaque contrôle, structure de titres, lecture à 320 px sans défilement horizontal (vérifiée en E2E : `e2e/tests/accessibilite-ecrans.spec.ts`, `e2e/accessibilite/`).
- Un élément qui peut disparaître pendant qu'il porte le focus (bouton, lien, bandeau) cède le focus à une cible choisie avec le porteur (`focaliserVueOuverte` de `src/focus.ts` pour l'ouverture d'une vue).
- Un test de focus sous happy-dom vérifie aussi le `tabindex` de la cible : happy-dom focalise n'importe quel élément, un navigateur ne focalise un titre ou un paragraphe que s'il en porte un.
- Un geste, un libellé ou une restriction d'une page se décrit aussi dans le guide (`contenu/guide-rubriques.json`, typé par `contenu/guide.ts`) : les tests ne contrôlent que la liste des entrées de menu.

## Code et tests

- TypeScript strict (`noUnusedLocals`, `noUnusedParameters`), ni `any`, ni `// @ts-ignore`, ni `@ts-nocheck`. `vue-tsc` ne vérifie que `src/` : garder les tests aussi typés.
- Aucun identifiant d'une ou deux lettres ; « espace » plutôt que « workspace » (`scripts/verifier-nommage.mjs`).
- Tests de règle sans navigateur : `tests/*.test.mjs` (`node --test`) ; tests de vue : `tests/vues/*.spec.ts` (Vitest, happy-dom, `@vue/test-utils`, `fetch` simulé par `vi.stubGlobal`).
- Une vue rare (exploitation, espaces, recherche, aide, réglages) se déclare dans `router.ts` par `const Vue = () => import('./views/Vue.vue')` ; toute autre vue s'importe statiquement. La liste est fixée par `tests/vues-a-la-demande.test.mjs` et le paquet initial par `scripts/verifier-budget-ihm.mjs` (arc42 §8.10).
- Une navigation vers une vue différée se termine après le chargement de son fichier, en plusieurs tours de la boucle d'événements : un test l'attend (`await router.push`, ou `vi.waitFor` sur la route), jamais par un nombre fixe de `flushPromises`. Une vue qui navigue vérifie l'issue par `naviguerSansErreur` (`contenu/chargement-vues.ts`) avant de déplacer le focus.
- Fichiers produits, jamais édités à la main : `src/api/openapi.json`, `public/licences-polices.txt` (`node scripts/licences-polices.mjs`), `package-lock.json`.
- Une dépendance npm livrée a une licence permissive et gratuite : `node scripts/verifier-licences-npm.mjs --paquet argos-ui` ; installations avec `--ignore-scripts`.

## Vérifier

- `npm --prefix argos-ui test` (node --test puis Vitest).
- `npm --prefix argos-ui run typecheck`.
- `npm --prefix argos-ui run build`, puis `node scripts/verifier-budget-ihm.mjs argos-ui/dist` (budget du paquet initial, arc42 §8.10 : une vue rare se charge à la demande).
- `node scripts/verifier-nommage.mjs`.
