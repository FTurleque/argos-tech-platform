# Tâches : typer le contrat de l'IHM contre l'OpenAPI

<!--
Outillage et refactoring de l'IHM (skip_specs: true), audit du 2026-11-28, sprint 4 (/docs/audit/2026-11-28/sprints.md),
constat AUD-ARC-12 (fusionné avec AUD-QUA-13 et AUD-TST-30). Décision du porteur du 2026-11-26 : test de contrat, pas de
génération. Aucune migration, aucun appel ni vue modifiés.
-->

## 0. Décisions préalables

- [x] 0.1 Faire trancher Q-1 (publication de `required`, `nullable`, énumérations) et Q-2 (cinq classes REST sans appel de l'IHM) par le porteur du projet — tranchées le 2026-11-29 : changement séparé ultérieur, hors périmètre (design.md, D4) ; API seule, consignée dans les fiches et listée par le test, client IHM écarté (D3) — couvre AUD-ARC-12 — vérification : réponses datées dans proposal.md

## 1. Vérification des corps

- [x] 1.1 Étendre le test de contrat de l'IHM : lecture des interfaces exportées de `src/api` et `src/contenu` par l'API du compilateur TypeScript, confrontation des interfaces marquées à `components.schemas` selon DC-1 — couvre AUD-ARC-12, AUD-TST-30 — vérification : `npm --prefix argos-ui test` vert ; mutation locale (propriété renommée dans une copie de l'instantané) → échec — preuve : `argos-ui/tests/contrat-types.test.mjs` ; `npm --prefix argos-ui test` : 234 tests `node --test` et 58 tests Vitest, 0 échec ; la mutation (propriété `titre` de `AlerteVue` renommée dans une copie de l'instantané) est un test permanent
- [x] 1.2 Ajouter la règle de complétude (design.md D2) : chaque schéma de corps d'un appel recensé est couvert par une interface marquée — couvre AUD-ARC-12 — vérification : retrait d'une marque → échec ; test vert sur la base — preuve : tests « chaque corps échangé… » et « chaque type de réponse attendu… » verts ; le retrait des marques `AlerteVue` est détecté par un test permanent. La seconde règle (argument de type de `appelerApi`) couvre les appels à chemin construit, que le recensement des chemins littéraux ne voit pas
- [x] 1.3 Compléter les marques manquantes et corriger les types divergents révélés ; consigner dans ce fichier toute divergence qui révèle un défaut d'affichage, renvoyée à un changement fonctionnel — couvre AUD-ARC-12 — vérification : test vert ; `npm --prefix argos-ui run typecheck` vert — preuve : tests verts et `npm --prefix argos-ui run typecheck` sans erreur ; divergences listées sous « Divergences relevées »
- [x] 1.4 Documentation du groupe : arc42 §5.3 (ligne `API & Security`), §8.4, §8.11, convention de marque en §8.16 — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : arc42 §5.3, §8.4, §8.11, §8.16 ; `node scripts/verifier-docs.mjs` : aucune erreur

## 2. Un schéma, une interface

- [x] 2.1 Résorber le doublon `AlerteVue` (`src/api/client.ts`) / `AlerteRecue` (`src/contenu/alertes-poste.ts`) : vue réduite dérivée de l'interface unique, dans le respect de `tests/architecture.test.mjs` — couvre AUD-ARC-12, AUD-QUA-13 — vérification : `tests/alertes-poste.test.mjs` et `tests/architecture.test.mjs` verts ; une seule interface marquée `AlerteVue` — preuve : `AlerteRecue` et `ElementAlerte` dérivent de `AlerteVue` et `ProjetAlerte` (import de types seuls) ; `alertes-poste.test.mjs` et `architecture.test.mjs` verts ; une seule interface marquée `AlerteVue`
- [x] 2.2 Ajouter au test la règle « au plus une interface complète par schéma, les autres déclarées comme réduites » — couvre AUD-ARC-12 — vérification : un doublon introduit en local fait échouer le test — preuve : règle verte ; une seconde interface complète de `AlerteVue` est détectée par un test permanent

## 3. Classes REST API seule (décision Q-2)

- [x] 3.1 Ajouter au test de contrat la liste explicite des préfixes sans client de l'IHM (`/api/v1/veille-web`, `/api/v1/reglementaire`, `/api/v1/ops/sources`, `/api/v1/me/watch`, `/api/v1/invitations`) : échec si un préfixe de premier niveau de l'instantané n'est ni appelé ni listé, ou si un préfixe listé est appelé (design.md, D3) — couvre AUD-ARC-12 — vérification : test vert ; appel fictif d'un préfixe listé ajouté en local → échec ; préfixe retiré de la liste → échec — preuve : `contrat-api.test.mjs` ; l'appel fictif de `/api/v1/invitations`, le préfixe retiré et un préfixe sans opération sont détectés par des tests permanents. La famille d'un chemin est sa première ressource sous `/api/v1` (deux segments sous `me` et `ops`) ; `GET /api/v1/ops/impacts/integrity`, seule opération de sa famille et sans client, est listée à l'opération
- [x] 3.2 Fiches `/docs/specifications/veille-rss-web.md`, `/docs/specifications/veille-reglementaire.md`, `/docs/specifications/collecte-avis-securite.md`, `/docs/specifications/abonnements-veille.md`, `/docs/specifications/comptes-acces.md` : mention « API seule, sans client de l'IHM » pour leur classe REST, en [DÉCISION] du porteur du projet du 2026-11-29 (D3) — couvre AUD-ARC-12 — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : mention dans les cinq fiches ; `node scripts/verifier-docs.mjs` : aucune erreur
- [x] 3.3 Coordination avec `paginer-listes-restantes` : vérifier à la fusion que `/api/v1/me/watch` n'a toujours aucun client de l'IHM (seul le client du radar est adapté par ce changement-là) ; sinon retirer `me/watch` de la liste du test et de la fiche `abonnements-veille.md` — vérification : aucune occurrence de `me/watch` dans `argos-ui/src` hors `openapi.json`, ou liste ajustée — preuve à ce commit : aucune occurrence de `me/watch` dans `argos-ui/src` hors `openapi.json` ; un client ajouté ensuite fait échouer `contrat-api.test.mjs`

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate typer-contrat-ihm-openapi --strict` réussit et `node scripts/verifier-docs.mjs` sans erreur — preuve : `openspec validate typer-contrat-ihm-openapi --strict` réussit ; `node scripts/verifier-docs.mjs` : aucune erreur
- [x] 4.2 Non-régression : jobs `ihm` et `serveur` de l'intégration continue verts (`ContratClientIhmTest` inchangé) — vérification : exécution du workflow liée dans ce fichier — état (2026-12-01) : jobs « IHM » et « Serveur » verts, `ContratClientIhmTest` compris, sur le commit de fusion de la #101 ([exécution](https://github.com/FTurleque/argos-tech-platform/actions/runs/46600727743)) ; le job « Client desktop » de cette exécution est en échec pour la faille `cross-spawn` (GHSA-ghv9-86vm-4v8m), corrigée ensuite par la #104 ; les autres jobs sont verts

### Divergences relevées

Aucune ne révèle un défaut d'affichage.

- Marques visant un nom absent du contrat : `ContenuAlerte.Projet`, `ContenuAlerte.Source`, `ContenuAlerte.Element` et `Depot` ; les noms publiés sont `Projet`, `Source`, `Element` et `DepotProjet`.
- `ElementRecherche` visait `Element`, qui désigne l'élément d'une alerte ; le schéma d'un résultat de recherche est `Element1`.
- `ResumeOpportunite.mentionIa` n’est pas publié par le contrat : le serveur compose le résumé d’une opportunité sans IA. La partie publiée est `ResumeOpportuniteApi` ; la vue garde le champ facultatif prévu par ART-07-S3 (écart consigné dans la fiche `profil-artiste`).
- `ProjetConnu` et `ProjetVise` décrivaient le même schéma : une seule interface, `ProjetVise`.

Les noms `Element`, `Element1`, `Resume`, `Resume1` et `Page` sont attribués par le serveur aux records homonymes : un record de même nom ajouté côté serveur peut les renuméroter, et ce test désigne alors la marque à reprendre.

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-ARC-12 / AUD-TST-30 (types non vérifiés) | aucune (`skip_specs`) | design.md D1, DC-1 | 1.1, 1.3 | `argos-ui/tests/contrat-types.test.mjs` | vérifiée |
| AUD-ARC-12 (complétude) | aucune | design.md D2 | 1.2 | règles de complétude de `contrat-types.test.mjs` | vérifiée |
| AUD-ARC-12 / AUD-QUA-13 (doublon de schéma) | aucune | design.md « Composants » | 2.1, 2.2 | `tests/alertes-poste.test.mjs`, `contrat-types.test.mjs` | vérifiée |
| AUD-ARC-12 (classes sans appel) | aucune | design.md D3 | 3.1, 3.2, 3.3 | liste « API seule » du test de contrat ; fiches | vérifiée |
| Non-régression | aucune | — | 4.2 | intégration continue | non réalisée |

## Workflow follow-up

- Après la fusion, signaler au coordinateur de l'audit le passage d'AUD-ARC-12 à « Corrigé » selon les preuves (classes REST sans appel consignées API seule, décision Q-2).
- Ouvrir, quand le porteur le planifie, le changement séparé qui publie `required`, `nullable` et les énumérations dans l'OpenAPI servi (décision Q-1).
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive typer-contrat-ihm-openapi`).
- Après archivage, remplacer dans la documentation les liens vers `/openspec/changes/typer-contrat-ihm-openapi/` par le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
