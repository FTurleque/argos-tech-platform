# Tâches : mentionner la source des fiches dans l'outil MCP get_regulatory_changes

## 1. Mention IA par MCP (AUD-QUA-39)

- [x] 1.1 Test d'IAG-05-S1 par MCP : résumé venu du modèle avec `mentionIa` et `sourcesResumeIa`, résumé de l'expert sans — preuve : `mcp/ReglementaireMcpTest#iag05S1ResumeIaParMcpPorteLaMentionEtSesSources`
- [x] 1.2 `OutilsReglementaires` : champs `mentionIa` et `sourcesResumeIa`, description de l'outil — preuve : test de 1.1 vert dans la CI de la pull request 151
- [x] 1.3 Fiches `passerelle-ia`, `profils-veille` et `serveur-mcp` : sortie de l'outil avec la mention IA — preuve : `node scripts/verifier-docs.mjs` sans erreur

## 2. Mention de la source par MCP

- [x] 2.1 Écrire d'abord, dans `mcp/ReglementaireMcpTest`, le test : chaque fiche rendue porte `mentionSource` — couvre INV-1 — vérification : le test échoue sur le code actuel (champ absent) — preuve : `ReglementaireMcpTest#chaqueFicheRenduePorteLaMentionDeSaSource` rouge sur le code d'origine, vert après 2.2
- [x] 2.2 `OutilsReglementaires` : champ `mentionSource` ajouté au record `FicheReglementaire`, recopié de `FichesReglementaires.Fiche` — vérification : test de 2.1 vert ; `mcp/ReglementaireMcpTest`, `mcp/ContratOutilsMcpTest` et `mcp/CouvertureOutilsMcpTest` passent
- [x] 2.3 Faire répondre Q-1 (balisage MCP-05 du résumé) par le porteur du projet ; ajouter la tâche correspondante si la réponse l'exige — vérification : décision du porteur du projet, 2026-12-05, consignée dans proposal.md et design.md (balisage et troncature du résumé du modèle) ; tâches 2.5 et 2.6 et delta `specs/serveur-mcp/spec.md` (MCP-05 modifiée) ajoutés
- [x] 2.4 Fiches `profils-veille` et `serveur-mcp` : sortie de l'outil avec `mentionSource` ; dans `serveur-mcp`, ligne de MCP-05 et liste des champs externes balisés complétées du résumé du modèle, MCP-05-S2 à la matrice ([PROPOSITION] `mentionner-ia-dans-mcp`) ; en-tête « Changements en cours » déjà inscrit — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 2.5 Écrire d'abord, dans `mcp/ReglementaireMcpTest`, le test de MCP-05-S2 : une fiche validée dont le résumé vient du modèle (`resume_origine = 'IA'`) et dépasse la longueur maximale de `BalisageExterne` est renvoyée avec ce résumé dans un champ `TexteExterne` (nature `CONTENU_EXTERNE_NON_FIABLE`, tronqué comme `titreOfficiel`), sans `resumeValide` ; une fiche dont le résumé est rédigé par l'expert garde son résumé dans `resumeValide` — constat AUD-QUA-39 ; décision du porteur du projet, 2026-12-05 (Q-1) — couvre MCP-05-S2, INV-2 — vérification : le test échoue sur le code actuel (résumé du modèle rendu en texte libre dans `resumeValide`) — preuve : `ReglementaireMcpTest#mcp05S2ResumeIaBaliseEtAbsentDuResumeValide` et `ResumeIaTronqueMcpTest` rouges sur le code d'origine. La troncature se prouve dans `ResumeIaTronqueMcpTest`, avec une longueur maximale abaissée par profil de test : la colonne `fiche_reglementaire.resume` (`varchar(2000)`) n'atteint pas la longueur d'exploitation
- [x] 2.6 `OutilsReglementaires.restituer` : résumé du modèle balisé par `BalisageExterne.baliser` avec la source de la fiche, dans le champ facultatif de D2 ; `resumeValide` réservé au résumé de l'expert ; description de l'outil complétée (résumé du modèle balisé comme contenu externe) — couvre MCP-05-S2, INV-2 (D2) — vérification : test de 2.5 vert ; `mcp/ReglementaireMcpTest`, `mcp/ContenuExterneMcpTest`, `mcp/ContratOutilsMcpTest` (schéma de sortie mis à jour) et `mcp/CouvertureOutilsMcpTest` passent

## 3. Vérifications d'intégration

- [x] 3.1 Valider le changement — vérification : `openspec validate mentionner-ia-dans-mcp --strict` réussit
- [x] 3.2 CI locale : `mvn -B -f argos-server/pom.xml clean verify`, `archgate check`, `node .claude/scripts/verifier-changements.mjs` ; parcours protocolaire MCP de `/docs/specifications/serveur-mcp.md` rejoué si les tests de contrat ne le couvrent pas — vérification : tout est vert — preuve (2026-12-07, `main` à 29008a7f) : `mvn clean verify` réussit (1 760 tests, 0 échec, 0 erreur, 1 ignoré ; PMD sans violation) ; `mcp/ReglementaireMcpTest` (10 tests, dont l'IAG-05-S1 par MCP) et `mcp/ResumeIaTronqueMcpTest` verts, ce dernier parcourant le protocole MCP ; `archgate check` sans violation

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| IAG-05 | IAG-05-S1 (MCP) | — | 1.1, 1.2 | `mcp/ReglementaireMcpTest#iag05S1ResumeIaParMcpPorteLaMentionEtSesSources` | vert en CI (pull request 151) |
| ADR-0030 (mention de la source) | — | D1, INV-1 | 2.1, 2.2 | `mcp/ReglementaireMcpTest#chaqueFicheRenduePorteLaMentionDeSaSource` | vert en local |
| MCP-05 | MCP-05-S1 | inchangé | — | `ContenuExterneMcpTest` | prouvée : verte (3.2, 2026-12-07) |
| MCP-05 | MCP-05-S2 | D2, INV-2 | 2.5, 2.6 | `mcp/ReglementaireMcpTest`, `mcp/ResumeIaTronqueMcpTest`, `chain/ParcoursReglementaireTest` | vert en local |

## Motif du maintien

Changement livré, maintenu actif jusqu'à la demande explicite d'archivage du porteur du projet (règle d'archivage d'OpenSpec) : toutes les tâches sont cochées et leurs preuves consignées sous les tâches 1.1 à 3.2 (`mcp/ReglementaireMcpTest`, `mcp/ResumeIaTronqueMcpTest`).

## Workflow follow-up

- Basculer dans les fiches durables les statuts selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (openspec archive mentionner-ia-dans-mcp).
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/mentionner-ia-dans-mcp/ par le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs (il signale ces liens cassés).
