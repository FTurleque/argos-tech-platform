# Tâches : prouver l'isolation entre espaces

<!--
Changement de tests (skip_specs: true), audit du 2026-11-28, sprint 4 (/docs/audit/2026-11-28/sprints.md), constat AUD-SEC-37
(fusionné avec AUD-TST-29). Exigences prouvées, inchangées : ACC-04, MCP-04, RCH-04, ABO-08. Aucune migration, aucun code de
production modifié ; une fuite découverte part dans un changement correctif.
-->

## 1. Décisions préalables

- [x] 1.1 Faire trancher Q-1 (matrice distincte ou colonne de `matrice-roles.tsv`) et Q-2 (exigence dédiée dans un changement dédié) par le porteur du projet — tranchées le 2026-11-29 : fichier distinct `matrice-isolation.tsv`, colonne écartée (design.md, D1) ; pas d'exigence dédiée, ACC-04 suffit, `skip_specs: true` maintenu (D3) — couvre AUD-SEC-37 — vérification : réponses datées dans proposal.md

## 2. Isolation par objet de l'API REST

- [x] 2.1 Créer le jeu d'objets réels de l'espace E (impact, signal rattaché, actualité, source web, invitation) et du compte `LECTEUR` (vue, abonnement personnel, alerte), avec une lecture de l'état hors RLS — couvre AUD-SEC-37, ACC-04-S1, RCH-04-S2, ABO-08-S2 — vérification : le jeu se crée et se nettoie dans la suite Docker sans perturber `MatriceRolesTest` — preuve : `testsupport.JeuIsolation` ; `mvn -B -f argos-server/pom.xml clean verify` en local (JDK 24) : 1 401 tests, 0 échec, 0 erreur, 1 ignoré (`MesurePerformanceRechercheTest`), dont `IsolationObjetsTest` (83) puis `MatriceRolesTest` (106) dans la même campagne
- [x] 2.2 Écrire la matrice d'isolation (design.md D1) dans le fichier distinct `matrice-isolation.tsv` (à créer dans `argos-server/src/test/resources/securite/`), sans toucher `matrice-roles.tsv` : une ligne par opération sur objet, rôles non autorisés, 404 attendu, état inchangé après une opération à effet (preuve rattachée à ACC-04, D3) ; les 19 opérations aujourd'hui à 404 pour tous y figurent toutes — couvre AUD-SEC-37, ACC-04-S1, RCH-04-S2, ABO-08-S2 — vérification : test vert ; contrôle par mutation locale (retrait du filtre d'espace d'une lecture d'impact) → échec — preuve : `IsolationObjetsTest` vert ; mutation locale de `ImpactQueries.find` (filtre d'espace et contexte RLS retirés, puis rétablis) : échec des deux seules lignes `GET /api/v1/impacts/{id}` et `POST /api/v1/impacts/{id}/transitions`. Des 19 opérations, 17 sont des lignes d'appel et 2 des exclusions « public » (`GET /api/v1/signals/{id}` et son contenu brut)
- [x] 2.3 Ajouter la règle de complétude : toute opération de `/q/openapi` dont le chemin porte un identifiant d'objet figure dans la matrice d'isolation ou dans une exclusion motivée — couvre AUD-SEC-37 — vérification : une opération fictive de test absente fait échouer la règle — preuve : `OperationsSurObjetTest` (opération fictive absente détectée) ; la règle couvre les paramètres de chemin et les identifiants (format `uuid`) en requête ou dans le corps
- [x] 2.4 Documentation du groupe : arc42 §8.1 (« Matrice des droits » : isolation par objet), §8.11 ; fiche `/docs/specifications/comptes-acces.md` (Traçabilité d'ACC-04 : la matrice d'isolation prouve aussi le refus sans effet, sans exigence nouvelle, décision Q-2 du porteur, 2026-11-29) — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : arc42 §8.1 et §8.11, fiche `comptes-acces` ; `node scripts/verifier-docs.mjs` : aucune erreur

## 3. Isolation des outils MCP

- [x] 3.1 Écrire la matrice des outils MCP (design.md D2) : pour chaque outil à argument d'objet, compte membre (données présentes) et compte d'un autre espace (aucune donnée de l'objet) ; outils sans objet listés avec leur justification — couvre AUD-SEC-37, ACC-04, MCP-04-S1 — vérification : test vert ; un outil ajouté sans ligne fait échouer la complétude (contrôle contre `tools/list`) — preuve : `IsolationOutilsMcpTest` : 14 tests verts (13 appels et la complétude) ; `CouvertureOutilsMcpTest` : un outil ou un argument d'identifiant sans ligne est détecté. Les outils sans argument d'identifiant sont appelés eux aussi, sur les données d'espace qu'ils restituent
- [x] 3.2 Documentation du groupe : fiche `/docs/specifications/serveur-mcp.md` (Traçabilité de MCP-04), arc42 §8.1 — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : fiche `serveur-mcp` et arc42 §8.1 ; `node scripts/verifier-docs.mjs` : aucune erreur

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate prouver-isolation-entre-espaces --strict` réussit — preuve : `openspec validate prouver-isolation-entre-espaces --strict` réussit
- [x] 4.2 Non-régression : `mvn -B -f argos-server/pom.xml clean verify` en intégration continue (suite Docker), aucune fuite constatée ou chaque fuite consignée avec son changement correctif — vérification : exécution du workflow liée dans ce fichier — état (2026-12-01) : job « Serveur » vert sur le commit de fusion de la #101 ([exécution](https://github.com/FTurleque/argos-tech-platform/actions/runs/46600727743)) ; le job « Client desktop » de cette exécution est en échec pour la faille `cross-spawn` (GHSA-ghv9-86vm-4v8m), corrigée ensuite par la #104 ; les autres jobs sont verts

## Résultat des matrices

Aucune fuite constatée : aucun rôle ni compte étranger ne lit ni ne modifie un objet de l'espace E ou d'un compte.

Réponses sans fuite, hors de la convention 404 :

- `POST /api/v1/subscriptions` (abonnement `TEAM`) répond 404 à un non-membre, pour tout identifiant d'espace, connu ou non, comme la convention (ABO-09).
- Un administrateur de l'espace F qui désigne sous F une invitation ou un membre de E reçoit 409, comme pour un identifiant inconnu.

Limite de la preuve : un identifiant passé en texte libre (critère `PROJECT` d'un abonnement) n'est pas détecté par la règle de complétude et n'a pas de ligne.

## Matrice de traçabilité

| Constat / exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-SEC-37 / ACC-04 | ACC-04-S1 (API, refus sans effet) | design.md D1, D3, DC-1 | 2.1, 2.2 | matrice d'isolation (`api/comptes/`, `matrice-isolation.tsv`) | vérifiée en local |
| AUD-SEC-37 / RCH-04 | RCH-04-S2 | design.md D1, « Sécurité et isolation » | 2.1, 2.2 | matrice d'isolation, lignes `/api/v1/vues/{id}…` | vérifiée en local |
| AUD-SEC-37 / ABO-08 | ABO-08-S2 | design.md D1 | 2.1, 2.2 | matrice d'isolation, lignes `/api/v1/subscriptions/{id}…` | vérifiée en local |
| AUD-SEC-37 / MCP-04 | MCP-04-S1 | design.md D2, DC-1 | 3.1 | matrice des outils MCP (`mcp/`) | vérifiée en local |
| AUD-SEC-37 (complétude) | aucun | design.md D1, D2 | 2.3, 3.1 | règles de complétude | vérifiée en local |

## Workflow follow-up

- Après la fusion, signaler au coordinateur de l'audit le passage d'AUD-SEC-37 à « Corrigé » selon les preuves.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive prouver-isolation-entre-espaces`).
- Après archivage, remplacer dans la documentation les liens vers `/openspec/changes/prouver-isolation-entre-espaces/` par le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
