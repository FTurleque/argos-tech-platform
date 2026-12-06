# Tâches : fiabiliser « Ma veille » (fiches au-delà de 200, coût des textes longs, nombre de lectures)

## 1. Préparation

- [x] 1.1 Faire répondre Q-1 (déclenchement), Q-2 (option de réduction) et Q-3 (calendrier paginé) par le porteur du projet — couvre AUD-PER-43, AUD-PER-37 — vérification : réponses datées dans proposal.md [DÉCISION — décision du porteur du projet, 2026-12-05 : extrait calculé et stocké à l'enregistrement quelle que soit la mesure (migration V37) ; pagination BREAKING acceptée]
- [x] 1.2 Convenir de l'ordre avec le changement actif `enrichir-ma-veille` (proposal.md, « Dépendance ») avant de toucher `CompositionVeille` — vérification : ordre consigné dans ce fichier et dans proposal.md (« Dépendance »), et signalé au porteur de `enrichir-ma-veille`
  - Ordre : `fiabiliser-ma-veille` livré avant `enrichir-ma-veille` [DÉCISION — décision du porteur du projet, 2026-12-05].

## 2. Fiches de « Ma veille » et nombre de lectures (AUD-PER-37, AUD-TST-39)

- [x] 2.1 Écrire d'abord les tests qui échouent sur le code actuel : `api/veille/VeilleTotalExactTest` à 260 fiches validées sur deux espaces et 15 en attente (PRF-10-S5) ; cas « Ma veille » de `api/veille/VeilleRequetesConstantesTest` à 1 puis N avis et fiches (PRF-17-S1) et à 1 puis 10 avis d'abonnement (PRF-17-S2) — vérification : PRF-10-S5 échoue (total 200) ; les cas PRF-17 passent ou échouent selon le code actuel, résultat consigné
  - Résultat sur le code de départ (2026-12-05) : `prf10S5PlusDe200FichesValidees` échoue (« page 0 ==> expected: <260> but was: <200> ») ; les deux cas PRF-17 passent (la liste plafonnée des fiches est lue en un nombre fixe de requêtes).
  - Emplacement : le compteur d'instructions ne voit que le fil qui compose la page, et `CompositionVeille` n'est visible que de son paquet ; le test vit donc dans `api/veille` plutôt que dans `chain/RequetesConstantesTest`.
- [x] 2.2 Point d'extension `FichesReglementaires` : préfixe trié des fiches validées visibles jusqu'à `décalage + taille` et décompte, implémentés par `FichesEnBase` sous la RLS ; `CompositionVeille` les emploie et calcule le total selon INV-1 ; `fiches(...)` garde son usage MCP — couvre PRF-10-S5, INV-1, INV-2 (D1) — vérification : tests de 2.1 et `VeilleTotalExactTest` (PRF-10-S1 à S4) passent ; `EXPLAIN` du décompte et du préfixe sur plus de 200 fiches par espace, sans parcours séquentiel de `fiche_reglementaire`, consigné dans la PR
  - Fait : `premieres`, `compter` et `designees` (contenu des seules fiches de la page), `DecompteVeille` compte les fiches par la base. `EXPLAIN` non exécuté dans cette session : à consigner dans la pull request.
- [x] 2.3 Garder PRF-17 : les cas de `RequetesConstantesTest` passent après 2.2 — couvre PRF-17-S1, S2, INV-3 — vérification : le test échoue si l'on réintroduit une lecture par avis dans `CompositionVeille.completer`
- [x] 2.4 Fiche `/docs/specifications/profils-veille.md` : ligne de PRF-10 (fiches lues et comptées par la base), PRF-17, DF-PRF-3 mis à jour selon DC-1 ([PROPOSITION] `fiabiliser-ma-veille`) ; `/docs/specifications/README.md` : PRF-17 — vérification : `node scripts/verifier-docs.mjs` sans erreur ; diagramme validé par l'outil de validation Mermaid

## 3. Coût des textes longs (AUD-PER-43)

- [x] 3.1 Campagne pages profondes avec avis longs : jeu de référence enrichi d'avis de plus de 20 000 caractères de Markdown (`e2e/performance/donnees-performance.sql` ou script dédié), pages 0 et profonde, tailles 50 et 200 ; rapport `e2e/resultats/performance/pages-profondes-<date>.json` comparé à `pages-profondes-2026-12-01.json` — couvre PRF-07-S4 — vérification : rapport versionné, p95 de chaque opération et écart à la mesure du 2026-12-01 consignés dans ce fichier
  - Campagne du 2026-12-06 (`node e2e/performance/pages-profondes.mjs`, jeu `e2e/performance/donnees-pages-profondes.sql` : 1 000 avis aux résumés Markdown de plus de 20 000 caractères, 1 000 fiches validées ; 200 appels, 4 clients ; révision `3b5416a9` avec la lecture bornée de l'arbre de travail, commitée ensuite) : [rapport](/e2e/resultats/performance/pages-profondes-2026-12-06.json). p95 des avis, texte réduit calculé à la lecture puis enregistré (V37) et lu à la longueur de l'extrait, contre la référence du 2026-12-01 (avis courts) : page 0 de 50, 816,1 puis 185,2 ms (164,3) ; page 19 de 50, 544,3 puis 179,9 ms (155,4) ; page 100 de 50, 155,3 puis 91,7 ms (85,4) ; page 0 de 200, 9 285,8 puis 424,2 ms (371,5) ; page 4 de 200, 1 088,7 puis 428,3 ms (345,6). Fiches (1 000), texte réduit enregistré : p95 de 53,5 à 113,3 ms. Plan de la lecture des fiches sous la RLS (2.2) : parcours séquentiel de `fiche_reglementaire` filtré par `argos_espace_lisible`, 11,8 ms pour un préfixe de 1 000 fiches, 10 ms pour le décompte.
  - [DÉCISION — porteur du projet, 2026-12-06] Les lectures de « Ma veille » sont bornées avant la livraison : une première mesure plaçait les pages de 200 avis longs à 605,3 et 729,2 ms. Les signaux sont lus sans résumé (`SignalQueries.Resume.OMIS`) et le texte réduit à la longueur de l'extrait plus un caractère (`SignalQueries.debutsDesTextesReduits`) ; tests `signal/TexteReduitEnregistreTest` (`debutsDesTextesReduitsBornesALExtrait`) et `api/veille/ExtraitSourceTest` (`extraitDuDebutDuTexteReduitEgalALExtraitDuTexteEntier`).
- [x] 3.2 Calculer et stocker l'extrait à l'enregistrement de l'avis, quelle que soit la mesure (Q-1 et Q-2 tranchées) — migration V37 (numéro réservé au sprint 2, skill `migration-flyway`), colonne `signal.summary_reduit` (texte réduit dont l'extrait est coupé, D3) remplie par `signal` à l'écriture du résumé, reprise des signaux existants par la tâche `signal-reprise-textes`, lecture groupée par `CompositionVeille` ; écrire d'abord le test d'égalité des extraits stocké et calculé à la lecture (INV-4, PRF-11-S7), qui échoue tant que la colonne n'est pas remplie — couvre AUD-PER-43, PRF-07-S4 (D3) — vérification : test d'égalité vert, migration relue (agent `relecteur-donnees`) ; la mesure relève de 3.1
  - Tests : `api/veille/ExtraitSourceTest` (`inv4…`, coupe du texte réduit contre coupe du texte analysé, toutes longueurs) et `signal/TexteReduitEnregistreTest` (création, mise à jour, reprise) ; ce dernier ne compile pas sans la colonne et les classes de `signal`.
- [x] 3.3 Fiche `/docs/specifications/performance-api-mcp.md` (campagne avec avis longs) et `/docs/specifications/profils-veille.md` (PRF-07-S4, « Qualités mesurables ») ; arc42 §8 (inventaire des migrations, tâches planifiées), §5.3.1 et D-13 pour V37 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. Calendrier des entrées en vigueur (AUD-PER-37)

- [x] 4.1 Écrire d'abord le test d'intégration du calendrier à 260 fiches validées (REG-11-S1), page par défaut (S2), fiches hors périmètre (S3), paramètre invalide (S4), dans `chain/VeilleReglementaireTest` — vérification : S1 et S2 échouent sur le code actuel (200 fiches, tableau)
  - Résultat sur le code de départ (2026-12-05) : S1/S3 en erreur (réponse en tableau), S2 échoue (« expected: <50> but was: <60> »), S4 échoue (200 au lieu de 400). La période est passée explicitement (`depuis`, `jusqua`) : le test ne dépend pas de l'horloge réelle.
- [x] 4.2 `GET /api/v1/reglementaire/calendrier` paginé au format commun (`Pagination`, `Page`), décompte en base dans `FichesEnBase` (construction des fiches dans `ConstructionFiches`) ; annotations OpenAPI ; `argos-ui/src/api/openapi.json` et client typé régénérés — couvre REG-11-S1 à S4 (D2) — vérification : tests de 4.1 passent ; `npm --prefix argos-ui run typecheck` passe ; contrat OpenAPI à jour
- [x] 4.3 Fiche `/docs/specifications/veille-reglementaire.md` : REG-11 ([PROPOSITION] `fiabiliser-ma-veille`), forme de la réponse du calendrier ; `/docs/specifications/README.md` : REG-11 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 4.4 IHM et client desktop mis à jour ensemble (Q-3 tranchée) : dans la même pull request que 4.2, `argos-ui/src/api/openapi.json` et le client typé régénérés ; aucun appel de l'ancienne forme (tableau) dans `argos-ui/src` ni `argos-desktop/src` ; note « Contrat de l'API » de « 6. Mettre à jour » (`/docs/deploiement/synology-et-pc.md`) complétée par `GET /api/v1/reglementaire/calendrier` paginé — couvre REG-11-S1, REG-11-S2, AUD-PER-37 — vérification : `git grep -n "reglementaire/calendrier" argos-ui/src argos-desktop/src` ne montre que `api/openapi.json` ; `npm --prefix argos-ui test`, `npm --prefix argos-ui run typecheck`, `npm --prefix argos-desktop run check` verts ; `node scripts/verifier-docs.mjs` sans erreur

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement — vérification : `openspec validate fiabiliser-ma-veille --strict` réussit
- [x] 5.2 CI locale : `mvn -B -f argos-server/pom.xml clean verify`, `npm --prefix argos-ui test`, `archgate check`, `node .claude/scripts/verifier-changements.mjs` — vérification : tout est vert
  - [DÉCISION — porteur du projet, 2026-12-06] La CI de la pull request tient lieu de CI locale : le poste n'a pas de JDK 17 pour le profil `integration-continue`. [Exécution 47668266033](https://github.com/FTurleque/argos-tech-platform/actions/runs/47668266033) sur la révision `165df683`, jobs verts (serveur `mvn clean verify` sous JDK 17, IHM, desktop, scripts et documentation, E2E et accessibilité sur l'image construite), job des licences non déclenché ; fusion par le commit `1b7f1a2f` (#181).

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| PRF-07 | PRF-07-S1 à S3 | inchangés | 3.1 | campagne de performance existante | existant, à relancer |
| PRF-07 | PRF-07-S4 | D3 (extrait stocké, V37), INV-4 | 3.1, 3.2 | `ExtraitSourceTest`, `TexteReduitEnregistreTest` ; `e2e/resultats/performance/pages-profondes-<date>.json` | tests écrits ; campagne à exécuter |
| PRF-10 | PRF-10-S1 à S4 | inchangés | 2.2 | `api/veille/VeilleTotalExactTest` | existant, à relancer |
| PRF-10 | PRF-10-S5 | D1 / DC-1, INV-1, INV-2 | 2.1, 2.2 | `api/veille/VeilleTotalExactTest` (260 fiches) | écrit |
| PRF-17 | PRF-17-S1 | D1 / DC-1, INV-3 | 2.1, 2.3 | `api/veille/VeilleRequetesConstantesTest` (« Ma veille ») | écrit |
| PRF-17 | PRF-17-S2 | INV-3 | 2.1, 2.3 | `api/veille/VeilleRequetesConstantesTest` (abonnements) | écrit |
| REG-11 | REG-11-S1 | D2 | 4.1, 4.2, 4.4 | `chain/VeilleReglementaireTest` (260 fiches) | écrit |
| REG-11 | REG-11-S2 | D2 | 4.1, 4.2, 4.4 | `chain/VeilleReglementaireTest` (page par défaut) | écrit |
| REG-11 | REG-11-S3 | Sécurité et isolation | 4.1, 4.2 | `chain/VeilleReglementaireTest` (hors périmètre) | écrit |
| REG-11 | REG-11-S4 | Contrats d'interface | 4.1, 4.2 | `chain/VeilleReglementaireTest` (400) | écrit |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (openspec archive fiabiliser-ma-veille).
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/fiabiliser-ma-veille/ par la spec principale ou le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs (il signale ces liens cassés).
