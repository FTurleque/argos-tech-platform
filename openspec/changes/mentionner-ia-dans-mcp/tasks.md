# Tâches : mentionner la source des fiches dans l'outil MCP get_regulatory_changes

## 1. Mention IA par MCP (AUD-QUA-39)

- [x] 1.1 Test d'IAG-05-S1 par MCP : résumé venu du modèle avec `mentionIa` et `sourcesResumeIa`, résumé de l'expert sans — preuve : `mcp/ReglementaireMcpTest#iag05S1ResumeIaParMcpPorteLaMentionEtSesSources`
- [x] 1.2 `OutilsReglementaires` : champs `mentionIa` et `sourcesResumeIa`, description de l'outil — preuve : test de 1.1 vert dans la CI de la pull request 151
- [x] 1.3 Fiches `passerelle-ia`, `profils-veille` et `serveur-mcp` : sortie de l'outil avec la mention IA — preuve : `node scripts/verifier-docs.mjs` sans erreur

## 2. Mention de la source par MCP

- [ ] 2.1 Écrire d'abord, dans `mcp/ReglementaireMcpTest`, le test : chaque fiche rendue porte `mentionSource` — couvre INV-1 — vérification : le test échoue sur le code actuel (champ absent)
- [ ] 2.2 `OutilsReglementaires` : champ `mentionSource` ajouté au record `FicheReglementaire`, recopié de `FichesReglementaires.Fiche` — vérification : test de 2.1 vert ; `mcp/ReglementaireMcpTest`, `mcp/ContratOutilsMcpTest` et `mcp/CouvertureOutilsMcpTest` passent
- [ ] 2.3 Faire répondre Q-1 (balisage MCP-05 du résumé) par le porteur du projet ; ajouter la tâche correspondante si la réponse l'exige — vérification : réponse datée dans proposal.md
- [ ] 2.4 Fiches `profils-veille` et `serveur-mcp` : sortie de l'outil avec `mentionSource` — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [ ] 3.1 Valider le changement — vérification : `openspec validate mentionner-ia-dans-mcp --strict` réussit
- [ ] 3.2 CI locale : `mvn -B -f argos-server/pom.xml clean verify`, `archgate check`, `node .claude/scripts/verifier-changements.mjs` ; parcours protocolaire MCP de `/docs/specifications/serveur-mcp.md` rejoué si les tests de contrat ne le couvrent pas — vérification : tout est vert

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| IAG-05 | IAG-05-S1 (MCP) | — | 1.1, 1.2 | `mcp/ReglementaireMcpTest#iag05S1ResumeIaParMcpPorteLaMentionEtSesSources` | vert en CI (pull request 151) |
| ADR-0030 (mention de la source) | — | D1, INV-1 | 2.1, 2.2 | `mcp/ReglementaireMcpTest` | à écrire |

## Workflow follow-up

- Basculer dans les fiches durables les statuts selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (openspec archive mentionner-ia-dans-mcp).
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/mentionner-ia-dans-mcp/ par le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs (il signale ces liens cassés).
