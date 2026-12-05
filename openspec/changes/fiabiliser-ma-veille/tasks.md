# Tâches : fiabiliser « Ma veille » (fiches au-delà de 200, coût des textes longs, nombre de lectures)

## 1. Préparation

- [ ] 1.1 Faire répondre Q-1 (seuil de déclenchement), Q-2 (option et valeur de réduction) et Q-3 (calendrier paginé) par le porteur du projet — couvre AUD-PER-43, AUD-PER-37 — vérification : réponses datées dans proposal.md
- [ ] 1.2 Convenir de l'ordre avec le changement actif `enrichir-ma-veille` (proposal.md, « Dépendance ») avant de toucher `CompositionVeille` — vérification : ordre consigné dans ce fichier et dans proposal.md (« Dépendance »), et signalé au porteur de `enrichir-ma-veille`

## 2. Fiches de « Ma veille » et nombre de lectures (AUD-PER-37, AUD-TST-39)

- [ ] 2.1 Écrire d'abord les tests qui échouent sur le code actuel : `api/veille/VeilleTotalExactTest` à 260 fiches validées sur deux espaces et 15 en attente (PRF-10-S5) ; cas « Ma veille » de `chain/RequetesConstantesTest` à 1 puis N avis et fiches (PRF-17-S1) et à 1 puis 10 avis d'abonnement (PRF-17-S2) — vérification : PRF-10-S5 échoue (total 200) ; les cas PRF-17 passent ou échouent selon le code actuel, résultat consigné
- [ ] 2.2 Point d'extension `FichesReglementaires` : préfixe trié des fiches validées visibles jusqu'à `décalage + taille` et décompte, implémentés par `FichesEnBase` sous la RLS ; `CompositionVeille` les emploie et calcule le total selon INV-1 ; `fiches(...)` garde son usage MCP — couvre PRF-10-S5, INV-1, INV-2 (D1) — vérification : tests de 2.1 et `VeilleTotalExactTest` (PRF-10-S1 à S4) passent ; `EXPLAIN` du décompte et du préfixe sur plus de 200 fiches par espace, sans parcours séquentiel de `fiche_reglementaire`, consigné dans la PR
- [ ] 2.3 Garder PRF-17 : les cas de `RequetesConstantesTest` passent après 2.2 — couvre PRF-17-S1, S2, INV-3 — vérification : le test échoue si l'on réintroduit une lecture par avis dans `CompositionVeille.completer`
- [ ] 2.4 Fiche `/docs/specifications/profils-veille.md` : ligne de PRF-10 (fiches lues et comptées par la base), PRF-17, DF-PRF-3 mis à jour selon DC-1 ([PROPOSITION] `fiabiliser-ma-veille`) ; `/docs/specifications/README.md` : PRF-17 — vérification : `node scripts/verifier-docs.mjs` sans erreur ; diagramme validé par l'outil de validation Mermaid

## 3. Coût des textes longs (AUD-PER-43)

- [ ] 3.1 Campagne pages profondes avec avis longs : jeu de référence enrichi d'avis de plus de 20 000 caractères de Markdown (`e2e/performance/donnees-performance.sql` ou script dédié), pages 0 et profonde, tailles 50 et 200 ; rapport `e2e/resultats/performance/pages-profondes-<date>.json` comparé à `pages-profondes-2026-12-01.json` — couvre PRF-07-S4 — vérification : rapport versionné, p95 de chaque opération et écart à la mesure du 2026-12-01 consignés dans ce fichier
- [ ] 3.2 Si le p95 dépasse 500 ms ou le seuil de Q-1 : appliquer l'option de Q-2 (extrait calculé à l'enregistrement de la version, migration au numéro réservé dans toutes les branches selon ADR-0032 avant développement ; ou préfixe analysé réduit à la valeur de Q-2), avec un test d'égalité des extraits avant et après (INV-4, PRF-11-S7), puis rejouer 3.1 ; sinon, consigner « aucune réduction requise » avec la mesure — couvre PRF-07-S4 (D3) — vérification : seconde campagne dans la cible, ou décision consignée
- [ ] 3.3 Fiche `/docs/specifications/performance-api-mcp.md` (campagne avec avis longs) et `/docs/specifications/profils-veille.md` (PRF-07-S4, « Qualités mesurables ») ; arc42 §8 (inventaire des migrations) si 3.2 ajoute une migration — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. Calendrier des entrées en vigueur (AUD-PER-37)

- [ ] 4.1 Écrire d'abord le test d'intégration du calendrier à 260 fiches validées (REG-11-S1), page par défaut (S2), fiches hors périmètre (S3), paramètre invalide (S4), dans `chain/VeilleReglementaireTest` — vérification : S1 et S2 échouent sur le code actuel (200 fiches, tableau)
- [ ] 4.2 `GET /api/v1/reglementaire/calendrier` paginé au format commun (`Pagination`, `Page`), décompte en base dans `FichesEnBase` ; annotations OpenAPI ; `argos-ui/src/api/openapi.json` et client typé régénérés — couvre REG-11-S1 à S4 (D2) — vérification : tests de 4.1 passent ; `npm --prefix argos-ui run typecheck` passe ; contrat OpenAPI à jour
- [ ] 4.3 Fiche `/docs/specifications/veille-reglementaire.md` : REG-11 ([PROPOSITION] `fiabiliser-ma-veille`), forme de la réponse du calendrier ; `/docs/specifications/README.md` : REG-11 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 5. Vérifications d'intégration

- [ ] 5.1 Valider le changement — vérification : `openspec validate fiabiliser-ma-veille --strict` réussit
- [ ] 5.2 CI locale : `mvn -B -f argos-server/pom.xml clean verify`, `npm --prefix argos-ui test`, `archgate check`, `node .claude/scripts/verifier-changements.mjs` — vérification : tout est vert

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| PRF-07 | PRF-07-S1 à S3 | inchangés | 3.1 | campagne de performance existante | existant, à relancer |
| PRF-07 | PRF-07-S4 | D3, INV-4 | 3.1, 3.2 | `e2e/resultats/performance/pages-profondes-<date>.json` | à exécuter |
| PRF-10 | PRF-10-S1 à S4 | inchangés | 2.2 | `api/veille/VeilleTotalExactTest` | existant, à relancer |
| PRF-10 | PRF-10-S5 | D1 / DC-1, INV-1, INV-2 | 2.1, 2.2 | `api/veille/VeilleTotalExactTest` (260 fiches) | à écrire |
| PRF-17 | PRF-17-S1 | D1 / DC-1, INV-3 | 2.1, 2.3 | `chain/RequetesConstantesTest` (« Ma veille ») | à écrire |
| PRF-17 | PRF-17-S2 | INV-3 | 2.1, 2.3 | `chain/RequetesConstantesTest` (abonnements) | à écrire |
| REG-11 | REG-11-S1 | D2 | 4.1, 4.2 | `chain/VeilleReglementaireTest` (260 fiches) | à écrire |
| REG-11 | REG-11-S2 | D2 | 4.1, 4.2 | `chain/VeilleReglementaireTest` (page par défaut) | à écrire |
| REG-11 | REG-11-S3 | Sécurité et isolation | 4.1, 4.2 | `chain/VeilleReglementaireTest` (hors périmètre) | à écrire |
| REG-11 | REG-11-S4 | Contrats d'interface | 4.1, 4.2 | `chain/VeilleReglementaireTest` (400) | à écrire |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (openspec archive fiabiliser-ma-veille).
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/fiabiliser-ma-veille/ par la spec principale ou le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs (il signale ces liens cassés).
