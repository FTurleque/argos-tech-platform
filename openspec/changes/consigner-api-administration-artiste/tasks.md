# Tâches : consigner l'administration du profil artiste comme API seule

<!--
Audit du 2026-11-28, sprint 4 (/docs/audit/2026-11-28/sprints.md), constat AUD-ARC-15 (Partiel). Capacité profil-artiste,
exigences ART-05 et ART-07 inchangées ; skip_specs: true. Décision du porteur du 2026-11-29 (Q-1) : API seule, écart voulu.
Aucune migration, aucun code de production modifié.
-->

## 1. Décision préalable

- [x] 1.1 Faire trancher Q-1 par le porteur du projet (livrer l'IHM d'administration des sources, ou API seule consignée comme écart voulu) — tranchée le 2026-11-29 : API seule, écart voulu ; « livrer l'IHM (ART-09, ART-10) » écarté ; delta de spec retiré et `skip_specs: true` dans `.openspec.yaml` (design.md, D1) — couvre AUD-ARC-15 — vérification : réponse datée dans proposal.md

## 2. Consignation de l'écart et documentation d'appel

- [ ] 2.1 Consigner dans « Écarts constatés » de `/docs/specifications/profil-artiste.md` que la déclaration de source, l'enregistrement des conditions d'usage et la collecte à la demande sont réservés à l'exploitant par l'API, écart voulu, en [DÉCISION] du porteur du projet du 2026-11-29 ; faire renvoyer l'exclusion de « Périmètre et exclusions » (l. 38) à cette décision ; compléter « Traçabilité » (AUD-ARC-15) — couvre AUD-ARC-15 (D1) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 2.2 Documenter pour l'exploitant l'appel des trois points d'entrée dans la fiche (« Entrées, sorties et validations », paragraphe « Appel par l'exploitant ») : `POST /api/v1/profils/artiste/sources`, `PUT /api/v1/profils/artiste/sources/{id}/conditions-usage`, `POST /api/v1/profils/artiste/collectes`, jeton d'un compte administrateur plateforme, codes `201`, `400`, `403`, `404`, `409`, `429` (10 collectes par minute et par compte), renvoi à `/q/openapi` pour les corps — couvre AUD-ARC-15, ART-05 (D1) — vérification : `node scripts/verifier-docs.mjs` sans erreur ; chemins et codes conformes à `ProfilArtisteResource.java:269-315`
- [ ] 2.3 Si le test de contrat de l'IHM tient une liste « API seule » (`typer-contrat-ihm-openapi`, D3), y inscrire les trois opérations par chemin et méthode, avec renvoi à la décision Q-1 ; si la liste n'accepte que des préfixes, l'étendre aux opérations ; tâche sans objet si la liste n'existe pas à la fusion, à reprendre alors par `typer-contrat-ihm-openapi` (D2) — couvre AUD-ARC-15 — vérification : `npm --prefix argos-ui test` vert ; un appel fictif de l'une des trois opérations ajouté au client en local fait échouer le test

## 3. Vérifications d'intégration

- [ ] 3.1 Valider le changement — vérification : `openspec validate consigner-api-administration-artiste --strict` réussit et `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.2 Non-régression IHM si la tâche 2.3 a modifié le test : `npm --prefix argos-ui test` et job `ihm` de l'intégration continue verts — vérification : exécution du workflow liée dans ce fichier

## Matrice de traçabilité

| Constat / exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-ARC-15 (écart voulu) | aucun (`skip_specs`) | design.md D1 | 2.1 | fiche `profil-artiste.md`, « Écarts constatés » | non réalisée |
| AUD-ARC-15 / ART-05 (appel par l'exploitant) | aucun | design.md D1, « Contrats d'interface » | 2.2 | fiche, « Appel par l'exploitant » | non réalisée |
| AUD-ARC-15 (test de contrat) | aucun | design.md D2 | 2.3 | liste « API seule » du test de contrat de l'IHM | non réalisée |

## Workflow follow-up

- Après la fusion, signaler au coordinateur de l'audit le passage d'AUD-ARC-15 à « Corrigé » (écart voulu consigné) selon les preuves.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive consigner-api-administration-artiste`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/consigner-api-administration-artiste/` par le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
