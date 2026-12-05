# Tâches : mentionner le contenu produit par l'IA dans l'outil MCP get_regulatory_changes

## 1. Mention IA par MCP (AUD-QUA-39)

- [ ] 1.1 Écrire d'abord, dans `mcp/ReglementaireMcpTest`, le test d'IAG-05-S1 par MCP : une fiche validée dont le résumé vient du modèle (`resume_origine = 'IA'`) est renvoyée avec `mentionIa` « produit par l'IA » et `mentionSource` ; une fiche dont le résumé est rédigé par l'expert est renvoyée sans `mentionIa`, avec `mentionSource` — couvre IAG-05-S1, INV-1, INV-2 — vérification : le test échoue sur le code actuel (champs absents)
- [ ] 1.2 `OutilsReglementaires` : champs `mentionIa` et `mentionSource` ajoutés au record `FicheReglementaire`, recopiés de `FichesReglementaires.Fiche` (`mentionIa` seulement si un résumé existe) ; description de l'outil complétée — couvre IAG-05-S1 (D1) — vérification : test de 1.1 passe ; `mcp/ReglementaireMcpTest`, `mcp/ContratOutilsMcpTest` (schéma de sortie mis à jour) et `mcp/CouvertureOutilsMcpTest` passent
- [ ] 1.3 Faire répondre Q-1 (balisage MCP-05 du résumé) par le porteur du projet ; ajouter la tâche correspondante si la réponse l'exige — vérification : réponse datée dans proposal.md

## 2. Fiches qui décrivent la mention MCP (partie « mention » d'AUD-DOC-47)

- [ ] 2.1 `/docs/specifications/passerelle-ia.md` : retirer l'écart « Aucun outil MCP ne restitue de contenu produit par l'IA » (ligne 120) ; dire que `get_regulatory_changes` restitue le résumé de fiche avec `mentionIa` et `mentionSource` ; preuve de la ligne IAG-05 complétée par `mcp/ReglementaireMcpTest` — vérification : `node scripts/verifier-docs.mjs` sans erreur ; relecture : plus aucune affirmation contraire au code
- [ ] 2.2 `/docs/specifications/profils-veille.md` : remplacer « L'outil MCP `get_regulatory_changes` ne restitue pas ces deux mentions » (ligne 235) par l'état livré ; ligne « Fiche réglementaire par MCP » (ligne 82) complétée des deux mentions — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 2.3 `/docs/specifications/serveur-mcp.md` : sortie de `get_regulatory_changes` (ligne de MCP-07, rubrique « Entrées, sorties et validations ») avec `mentionIa` et `mentionSource` — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [ ] 3.1 Valider le changement — vérification : `openspec validate mentionner-ia-dans-mcp --strict` réussit
- [ ] 3.2 CI locale : `mvn -B -f argos-server/pom.xml clean verify`, `archgate check`, `node .claude/scripts/verifier-changements.mjs` ; parcours protocolaire MCP de `/docs/specifications/serveur-mcp.md` rejoué si les tests de contrat ne le couvrent pas — vérification : tout est vert

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| IAG-05 | IAG-05-S1 (MCP, résumé du modèle) | D1, INV-1, INV-2 | 1.1, 1.2 | `mcp/ReglementaireMcpTest` | à écrire |
| IAG-05 | IAG-05-S1 (MCP, résumé de l'expert) | INV-1 | 1.1, 1.2 | `mcp/ReglementaireMcpTest` | à écrire |
| IAG-05 | IAG-05-S1 (IHM, API) | inchangé | — | `ParcoursIaTest`, `argos-ui/tests/resume-ia.test.mjs` | existant, à relancer |

## Workflow follow-up

- Basculer dans les fiches durables les statuts selon les preuves obtenues (IAG-05 [EXISTANT] par MCP une fois 1.1 et 1.2 vérifiées).
- Archiver le changement uniquement sur demande explicite, après revue (openspec archive mentionner-ia-dans-mcp).
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/mentionner-ia-dans-mcp/ par le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs (il signale ces liens cassés).
