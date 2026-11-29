# Proposition : typer le contrat de l'IHM contre l'OpenAPI

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Le contrat client de l'IHM est vérifié contre l'OpenAPI servi pour les chemins et les méthodes (instantané `argos-ui/src/api/openapi.json` comparé à `/q/openapi` par `ContratClientIhmTest`, appels du client confrontés à l'instantané par `tests/contrat-api.test.mjs`), mais les types TypeScript des corps de requête et de réponse restent écrits à la main et ne sont confrontés à rien : une évolution d'un record Java (`AlerteVue`, `PreferencesEffectives`) ne casse aucune vérification côté IHM ; deux interfaces décrivent encore le même schéma `AlerteVue` [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-ARC-12, statut Partiel, fusionné avec AUD-QUA-13 et AUD-TST-30]. Le critère de sortie du sprint 4 (`/docs/audit/2026-11-28/sprints.md`) demande que « les types de requête et de réponse de l'IHM [soient] générés depuis /q/openapi ou vérifiés contre lui ». Le porteur du projet a déjà écarté la génération par openapi-typescript au profit du test de contrat le 2026-11-26 : ce changement étend le test de contrat à la forme des corps. Outillage et refactoring de l'IHM, sans comportement visible modifié.

## What Changes — Changements

- Le test de contrat de l'IHM vérifie, pour chaque interface TypeScript qui déclare un schéma OpenAPI (marque `(schéma \`Nom\`)` déjà employée dans `src/api` et `src/contenu`), que le schéma existe dans l'instantané et que chaque propriété de l'interface existe dans le schéma avec un type compatible (chaîne, nombre, booléen, tableau, objet, référence) ; une interface réduite (sous-ensemble des propriétés) reste admise.
- Règle de complétude : chaque schéma de corps de requête ou de réponse d'une opération appelée par l'IHM est décrit par au moins une interface marquée ; une interface marquée qui vise un schéma disparu fait échouer le test.
- Le doublon `AlerteVue` (`src/api/client.ts`) / `AlerteRecue` (`src/contenu/alertes-poste.ts`) est résorbé : la vue réduite dérive de l'interface unique, dans le respect de la règle des couches.
- Les cinq classes REST sans appel de l'IHM (`veille-web`, `reglementaire`, `ops/sources`, `me/watch`, `invitations`) sont consignées comme API seule dans leurs fiches et listées explicitement par le test de contrat comme sans client ; une opération de ces classes appelée par l'IHM, ou une classe sans appel absente de la liste, fait échouer le test [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D3].
- Aucun appel, aucune vue, aucune route modifiés ; **BREAKING** : aucun.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — outillage et refactoring sans changement de comportement spécifié : `skip_specs: true` dans `.openspec.yaml`.

## Périmètre

### Inclus

- `argos-ui/tests/` : extension de `contrat-api.test.mjs` (ou test voisin) à la forme des corps.
- `argos-ui/src/api/*.ts`, `argos-ui/src/contenu/*.ts` : marques de schéma manquantes, corrections des types divergents révélés par le test, résorption du doublon `AlerteVue` / `AlerteRecue`.
- arc42 §5.3 (ligne `API & Security`, contrat), §8.4 (interfaces et versionnement), §8.11 (tests de contrat).
- Fiches de capacité des cinq classes sans client : mention « API seule, sans client de l'IHM » [DÉCISION — porteur du projet, 2026-11-29, Q-2] : `veille-rss-web.md` (`/api/v1/veille-web`), `veille-reglementaire.md` (`/api/v1/reglementaire`), `collecte-avis-securite.md` (`/api/v1/ops/sources`), `abonnements-veille.md` (`/api/v1/me/watch`), `comptes-acces.md` (`/api/v1/invitations`).

### Exclu

- Génération des types par openapi-typescript : écartée par le porteur le 2026-11-26 ([DÉCISION], voir « Sources et preuves »).
- Un client ou une vue de l'IHM pour les cinq classes REST sans appel (`veille-web`, `reglementaire`, `ops/sources`, `me/watch`, `invitations`) : ces classes restent API seule [DÉCISION — porteur du projet, 2026-11-29, Q-2].
- La publication de `required`, `nullable` et des énumérations dans le document OpenAPI servi : changement séparé ultérieur, suite de celui-ci [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D4].

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Développeur de l'IHM (humain ou agent) | apprend par un test rouge qu'un type ne suit plus le contrat servi | [PROPOSITION] — AUD-ARC-12 |
| Développeur du serveur | une modification d'un record exposé fait échouer la suite de l'IHM via l'instantané | [EXISTANT] — `ContratClientIhmTest` |
| Porteur du projet | a tranché Q-1 et Q-2 le 2026-11-29 | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Contrat client par test de contrat, génération openapi-typescript écartée | [DÉCISION] | porteur du projet, 2026-11-26 : `/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md` (« Exclu », « Sources ») et `design.md` D7 ; rappelé en tête de `argos-ui/tests/contrat-api.test.mjs:1` |
| Instantané comparé au document servi | [EXISTANT] | `argos-server/src/test/java/io/argos/api/ContratClientIhmTest.java:30` (instantané), `:55-64` (comparaison) |
| Test IHM limité aux chemins et méthodes, aucune lecture de `components.schemas` | [EXISTANT] | `argos-ui/tests/contrat-api.test.mjs` (motifs `LITTERAL_API`, `APPEL_DIRECT`, l. 17-19) |
| Aucun générateur de types | [EXISTANT] | `argos-ui/package.json` (devDependencies : `typescript`, `vue-tsc`, `vitest`… ; aucun openapi-typescript) |
| Marque de schéma dans les commentaires d'interface | [EXISTANT] | 63 occurrences de « schéma » dans `argos-ui/src/api/*.ts` et `src/contenu/*.ts`, par exemple `src/api/artiste.ts:8` « (schéma `ValeurListeArtiste`) » |
| Doublon du schéma `AlerteVue` | [EXISTANT] | `argos-ui/src/api/client.ts:198` `interface AlerteVue` ; `argos-ui/src/contenu/alertes-poste.ts:25` `interface AlerteRecue` |
| 144 schémas dans l'instantané ; `AlerteVue` sans `required` ni énumération (`nature`, `etat` : `string`) | [EXISTANT] | `argos-ui/src/api/openapi.json`, `components.schemas` |
| Cinq classes REST sans appel de l'IHM | [EXISTANT] | 23 classes `@Path` de premier niveau dans `argos-server/src/main/java` ; aucune occurrence de `/api/v1/veille-web`, `/reglementaire`, `/ops/sources`, `/me/watch`, `/invitations` dans `argos-ui/src` hors `openapi.json` |
| Couche mise en page sans import du client API | [DÉCISION] | ADR-0023 point 1 ; `argos-ui/tests/architecture.test.mjs` |
| Action de l'audit : générer ou ajouter un test de contrat | [PROPOSITION] | AUD-ARC-12, champ « action » |
| Publication de `required`, `nullable`, énumérations : changement séparé ultérieur | [DÉCISION] | porteur du projet, 2026-11-29, Q-1 |
| Cinq classes REST sans appel : API seule, consignée dans les fiches et listée par le test | [DÉCISION] | porteur du projet, 2026-11-29, Q-2 |

## Écarts constatés

- Preuves de l'audit tenues à `f441c47` : `client.ts:198` et `alertes-poste.ts:25` (doublon), aucun générateur, 5 classes REST sur 23 sans appel. La duplication `getJson` / `putJson` / `postJson` citée par AUD-QUA-13 ne tient plus : `getJson` et `postJson` délèguent à l'unique `appelerApi` (`client.ts:81`, `:128-133`).
- Le document OpenAPI servi ne déclare ni `required` ni énumération pour `AlerteVue` : la vérification ne peut confronter que les noms et types de base des propriétés ; l'optionalité et les unions TypeScript (`nature`, `etat`) restent non vérifiables jusqu'au changement séparé qui les publiera [DÉCISION — porteur du projet, 2026-11-29, Q-1].

## Impact

- **Composants** (noms de arc42 §5) : IHM `argos-ui` (conteneur Vue.js 3 SPA, couche contenu et client API) ; `API & Security` inchangé (contrat servi).
- **Contrats d'interface** : aucun changement ; le contrat est vérifié plus finement.
- **Données et persistance** : non applicable — aucune donnée.
- **Sécurité, confidentialité, droits** : aucun.
- **Exploitation et observabilité** : aucun ; job `ihm` de l'intégration continue un peu plus long.
- **Dépendances entre changes** : `paginer-listes-restantes` (même sprint) régénère l'instantané : le premier fusionné impose au second de reprendre l'instantané. Ce changement-là pagine `/api/v1/me/watch` sans lui donner de client IHM (seul le client du radar est adapté) : `me/watch` reste dans la liste « API seule » ; si un client IHM de `me/watch` apparaît, il retire `me/watch` de cette liste et de la fiche `abonnements-veille.md`.
- **Suite** : changement séparé ultérieur publiant `required`, `nullable` et les énumérations dans l'OpenAPI servi, puis étendant ce test à l'optionalité et aux unions [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- **Documentation durable à mettre à jour** : arc42 §5.3 (ligne `API & Security`), §8.4, §8.11 ; fiches `veille-rss-web.md` (`/api/v1/veille-web`), `veille-reglementaire.md` (`/api/v1/reglementaire`), `collecte-avis-securite.md` (`/api/v1/ops/sources`), `abonnements-veille.md` (`/api/v1/me/watch`), `comptes-acces.md` (`/api/v1/invitations`) : mention « API seule » [DÉCISION — porteur du projet, 2026-11-29, Q-2], sans comportement nouveau.
- **ADR** : ADR-0019 (Accepté, API REST + OpenAPI) et ADR-0023 (Accepté) inchangés ; aucune décision candidate à un ADR.

## Conception requise

allégée — outillage de test ; la conception fixe la lecture des interfaces, la règle de compatibilité des types et le traitement des interfaces réduites.

## Questions ouvertes

Aucune : Q-1 et Q-2 sont tranchées par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Faut-il, dans un changement séparé, publier `required`, `nullable` et les énumérations dans le document OpenAPI servi, pour vérifier aussi l'optionalité et les unions de l'IHM ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D4] : oui, dans un changement séparé ultérieur, hors périmètre ; ce changement-ci vérifie noms et types de base | porteur du projet |
| Q-2 | Les cinq classes REST sans appel de l'IHM (`veille-web`, `reglementaire`, `ops/sources`, `me/watch`, `invitations`) doivent-elles recevoir un client dans l'IHM, ou être consignées comme API seule dans leurs fiches ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D3] : API seule, consignée dans leurs fiches et listée explicitement par le test de contrat comme sans client ; client IHM écarté. `me/watch` reste sans client après `paginer-listes-restantes` | porteur du projet |
