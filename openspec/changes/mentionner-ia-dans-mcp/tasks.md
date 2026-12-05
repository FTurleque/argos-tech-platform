# Tâches : mentionner le contenu produit par l'IA dans l'outil MCP get_regulatory_changes

## 1. Mention IA par MCP (AUD-QUA-39)

- [ ] 1.1 Écrire d'abord, dans `mcp/ReglementaireMcpTest`, le test de `mentionSource` par MCP : une fiche validée est renvoyée avec `mentionSource` (DILA, Licence Ouverte, date de mise à jour), que son résumé vienne du modèle ou de l'expert ; la mention IA et `sourcesResumeIa` sont livrées par la PR #151 et couvertes par `mcp/ReglementaireMcpTest#iag05S1ResumeIaParMcpPorteLaMentionEtSesSources` — couvre IAG-05-S1, INV-2 — vérification : le test échoue sur le code actuel (champ `mentionSource` absent)
- [ ] 1.2 `OutilsReglementaires` : champ `mentionSource` ajouté au record `FicheReglementaire`, recopié de la fiche ; description de l'outil complétée — couvre IAG-05-S1 (D1) — vérification : test de 1.1 passe ; `mcp/ReglementaireMcpTest`, `mcp/ContratOutilsMcpTest` (schéma de sortie mis à jour) et `mcp/CouvertureOutilsMcpTest` passent
- [x] 1.3 Faire répondre Q-1 (balisage MCP-05 du résumé) par le porteur du projet ; ajouter la tâche correspondante si la réponse l'exige — vérification : décision du porteur du projet, 2026-12-05, consignée dans proposal.md et design.md (balisage et troncature du résumé du modèle) ; tâches 1.4 et 1.5 et delta `specs/serveur-mcp/spec.md` (MCP-05 modifiée) ajoutés
- [ ] 1.4 Écrire d'abord, dans `mcp/ReglementaireMcpTest`, le test de MCP-05-S2 : une fiche validée dont le résumé vient du modèle (`resume_origine = 'IA'`) et dépasse la longueur maximale de `BalisageExterne` est renvoyée avec ce résumé dans un champ `TexteExterne` (nature `CONTENU_EXTERNE_NON_FIABLE`, tronqué comme `titreOfficiel`), sans `resumeValide` ; une fiche dont le résumé est rédigé par l'expert garde son résumé dans `resumeValide` — constat AUD-QUA-39 ; décision du porteur du projet, 2026-12-05 (Q-1) — couvre MCP-05-S2, INV-3 — vérification : le test échoue sur le code actuel (résumé du modèle rendu en texte libre dans `resumeValide`)
- [ ] 1.5 `OutilsReglementaires.restituer` : résumé du modèle balisé par `BalisageExterne.baliser` avec la source de la fiche, dans le champ facultatif de D2 ; `resumeValide` réservé au résumé de l'expert ; description de l'outil complétée (résumé du modèle balisé comme contenu externe) — couvre MCP-05-S2, INV-3 (D2) — vérification : test de 1.4 passe ; `mcp/ReglementaireMcpTest`, `mcp/ContenuExterneMcpTest`, `mcp/ContratOutilsMcpTest` (schéma de sortie mis à jour) et `mcp/CouvertureOutilsMcpTest` passent ; parcours protocolaire `e2e/mcp/parcours-mcp.spec.ts` rejoué si `get_regulatory_changes` y figure

## 2. Fiches qui décrivent la mention MCP (partie « mention » d'AUD-DOC-47)

- [ ] 2.1 `/docs/specifications/passerelle-ia.md` : la ligne MCP d'IAG-05 (ligne 120, `mentionIa` et `sourcesResumeIa`, livrée par la PR #151) est complétée de `mentionSource` et du balisage du résumé du modèle (MCP-05-S2) — vérification : `node scripts/verifier-docs.mjs` sans erreur ; relecture : plus aucune affirmation contraire au code
- [ ] 2.2 `/docs/specifications/profils-veille.md` : ligne « Fiche réglementaire par MCP » (ligne 82) complétée de `mentionIa`, `sourcesResumeIa` et `mentionSource` — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 2.3 `/docs/specifications/serveur-mcp.md` : sortie de `get_regulatory_changes` (ligne de MCP-07, rubrique « Entrées, sorties et validations ») avec `mentionIa` et `mentionSource` ; ligne de MCP-05 et liste des champs externes balisés complétées du résumé du modèle ; MCP-05-S2 à la matrice de la fiche ([PROPOSITION] `mentionner-ia-dans-mcp`) — couvre MCP-05-S2 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 2.4 Inscrire le changement dans l'en-tête de `/docs/specifications/serveur-mcp.md` (« Changements en cours », MCP-05 modifiée) ; la ligne `serveur-mcp` et la liste « Changements actifs » de `/docs/specifications/README.md` sont à mettre à jour (capacité `serveur-mcp` au lieu de « sans delta de spec ») — couvre MCP-05 — vérification : `node scripts/verifier-docs.mjs` ne signale plus `mentionner-ia-dans-mcp` une fois le registre mis à jour

## 3. Vérifications d'intégration

- [ ] 3.1 Valider le changement — vérification : `openspec validate mentionner-ia-dans-mcp --strict` réussit
- [ ] 3.2 CI locale : `mvn -B -f argos-server/pom.xml clean verify`, `archgate check`, `node .claude/scripts/verifier-changements.mjs` ; parcours protocolaire MCP de `/docs/specifications/serveur-mcp.md` rejoué si les tests de contrat ne le couvrent pas — vérification : tout est vert

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| IAG-05 | IAG-05-S1 (MCP, résumé du modèle) | D1, INV-1, INV-2 | 1.1, 1.2 | `mcp/ReglementaireMcpTest` | à écrire |
| IAG-05 | IAG-05-S1 (MCP, résumé de l'expert) | INV-1 | 1.1, 1.2 | `mcp/ReglementaireMcpTest` | à écrire |
| IAG-05 | IAG-05-S1 (IHM, API) | inchangé | — | `ParcoursIaTest`, `argos-ui/tests/resume-ia.test.mjs` | existant, à relancer |
| MCP-05 | MCP-05-S1 | inchangé | — | `ContenuExterneMcpTest` | existant, à relancer |
| MCP-05 | MCP-05-S2 | D2, INV-3 | 1.4, 1.5 | `mcp/ReglementaireMcpTest` (résumé du modèle balisé et tronqué) | à écrire |

## Workflow follow-up

- Basculer dans les fiches durables les statuts selon les preuves obtenues (IAG-05 [EXISTANT] par MCP une fois 1.1 et 1.2 vérifiées ; MCP-05-S2 une fois 1.4 et 1.5 vérifiées).
- Archiver le changement uniquement sur demande explicite, après revue (openspec archive mentionner-ia-dans-mcp).
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/mentionner-ia-dans-mcp/ par le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs (il signale ces liens cassés).
