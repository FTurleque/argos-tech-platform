# Tâches : Classer les pannes aux frontières écrites à la main et journaliser chaque pile une seule fois hors du planificateur

## 0. Inscription du changement

- [x] 0.1 Inscrire le changement dès sa création dans l'en-tête de `/docs/specifications/exploitation-plateforme.md` (« Changements en cours »), dans la ligne de la capacité `exploitation-plateforme` et dans la liste « Changements actifs » de `/docs/specifications/README.md` — vérification : `node scripts/verifier-docs.mjs` ne signale plus `unifier-frontieres-erreur`.

## 1. Panne d'accès aux données classée aux trois frontières manuelles (AUD-QUA-33)

- [x] 1.1 Relire `regintel/PreparationFiches.java:122` et `releaseradar/CyclesDeVie.java:71` (non relus par l'audit) : s'ils classent une panne en erreur imprévue, les ajouter aux tâches 1.2 à 1.4 ; sinon les laisser au refactoring séparé — couvre EXP-24-S4 — vérification : conclusion consignée dans la pull request. Conclusion : les deux valident leur propre transaction (`QuarkusTransaction.requiringNew`) et ne capturent que `ErreurBase` ; une panne de transaction y est retenue comme erreur imprévue. Ajoutés aux tâches 1.2 à 1.4 (`isolerAvecRepli`, design.md D1).
- [x] 1.2 Écrire d'abord un test de panne par boucle : panne d'accès aux données sur la première unité, unité suivante traitée, bilan sans erreur retenue, exécution sans échec — `chain/VeilleReglementaireTest` (jour), `signal/web/CollecteWebTest` (source web), `chain/ProfilArtisteTest` (source du profil), plus `chain/VeilleReglementaireTest` (texte, panne de transaction) et `releaseradar/CalendrierCyclesDeVieTest` (produit, panne de transaction) au titre de 1.1 — couvre EXP-24-S4 — vérification : les tests échouent sur le code actuel (erreur retenue).
- [x] 1.3 Faire passer `CollecteReglementaire.collecterJourIsole`, `CollecteWeb.collecterOuReporter` (capture d'`AnalysesOccupees` dans l'action isolée) et `CollecteOpportunites.collecterOuMarquer` par `ErreursImprevues.isolerHorsTransactionAvecRepli` (aucune des trois unités ne valide de transaction ; `PreparationFiches` et `CyclesDeVie`, qui en valident une, par `isolerAvecRepli`), repli inchangé (design.md, D1) — couvre EXP-24-S1, S4, S5 — vérification : tests de 1.2 et tests existants d'EXP-24 (`CollecteWebTest`, `ProfilArtisteTest`, `VeilleReglementaireTest`) passent ; `CapturesEtatIllegalTest` passe.
- [x] 1.4 Mettre à jour arc42 §8.5 (« Méthodes de frontière » et colonne « Test » de l'inventaire pour ces trois frontières) — vérification : `node scripts/verifier-docs.mjs` sans erreur.

## 2. Pile journalisée une seule fois hors du planificateur (AUD-QUA-34)

- [x] 2.1 Écrire d'abord les tests de journalisation sur le modèle de `JournauxJsonTest#exp25S2ErreurSansFrontiereJournaliseeUneSeuleFois` : synchronisation de fond en erreur imprévue (une pile), observateur asynchrone à deux unités en erreur (chaque pile une fois, erreurs supprimées comprises), observateur sans frontière (une pile) — couvre EXP-28-S1, S2, S3 — vérification : S1 et S2 échouent sur le code actuel (pile écrite deux fois).
- [x] 2.2 `LancementSynchronisation.poursuivre` journalise par `ErreursImprevues.journaliser` (design.md, D2) — couvre EXP-28-S1 — vérification : test de 2.1 (S1) et `chain/LancementSynchronisationTest` passent.
- [x] 2.3 `PublicationAsynchrone.publier` journalise la cause déballée par `ErreursImprevues.journaliser`, surcharge pour un `Throwable`, sans réimprimer une erreur supprimée déjà journalisée (design.md, D3) — couvre EXP-28-S2, S3 — vérification : tests de 2.1 (S2, S3) passent ; métrique `argos_evenements_asynchrones_echecs_total` comptée une fois par événement.
- [x] 2.4 Garder l'`IOException` en cause : constructeur avec cause de `ManifesteInvalideException`, utilisé par `CatalogueProfils` ; test d'abord dans `catalog/profil/CatalogueProfilsTest` (`getCause()` est l'erreur de lecture) — couvre arc42 §8.5 « pile et causes » (design.md, D4) — vérification : le test échoue avant la correction, passe après.
- [x] 2.5 Mettre à jour arc42 §8.5 (règle 3 : journalisation unique, erreurs supprimées) et §8.6 (« Journaux ») — vérification : `node scripts/verifier-docs.mjs` sans erreur.

## 3. Fiche durable

- [x] 3.1 Mettre à jour `/docs/specifications/exploitation-plateforme.md` : règle EXP-28, ligne du changement en cours, matrice de traçabilité (EXP-28-S1 à S3 ; EXP-24-S4 prouvé pour les trois boucles) — statut [PROPOSITION — `unifier-frontieres-erreur`] — vérification : `node scripts/verifier-docs.mjs` sans erreur.

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate unifier-frontieres-erreur --strict` réussit. — preuve (2026-12-07) : « Change 'unifier-frontieres-erreur' is valid »
- [x] 4.2 Contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` et `mvn -B -f argos-server/pom.xml clean verify` réussissent ; relecture par l'agent `relecteur-serveur`. — preuve (2026-12-07, `main` à 29008a7f) : `mvn clean verify` réussit (1 760 tests, 0 échec, 0 erreur, 1 ignoré ; PMD sans violation) ; `chain/VeilleReglementaireTest` (18), `signal/web/CollecteWebTest` (8), `chain/ProfilArtisteTest` (16), `chain/LancementSynchronisationTest` (3), `observabilite/JournauxJsonTest` (11) et `catalog/profil/CatalogueProfilsTest` (14) verts ; `archgate check` sans violation. Relecture : le changement est livré sur `main` avec sa relecture ; la branche de preuve ne modifie aucun code.

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| EXP-24 | EXP-24-S4 (collecte réglementaire) | design.md D1, DC-1 | 1.2, 1.3 | `chain/VeilleReglementaireTest` (cas de panne) | écrit, exécuté localement |
| EXP-24 | EXP-24-S4 (veille web) | design.md D1, DC-1 | 1.2, 1.3 | `signal/web/CollecteWebTest` (cas de panne) | écrit, exécuté localement |
| EXP-24 | EXP-24-S4 (profil artiste) | design.md D1, DC-1 | 1.2, 1.3 | `chain/ProfilArtisteTest` (cas de panne) | écrit, exécuté localement |
| EXP-24 | EXP-24-S4 (préparation des fiches, cycles de vie) | design.md D1 | 1.1 à 1.3 | `chain/VeilleReglementaireTest` (panne de transaction), `releaseradar/CalendrierCyclesDeVieTest` | écrit, exécuté localement |
| EXP-28 | EXP-28-S1 | design.md D2 | 2.1, 2.2 | `observabilite/JournauxJsonTest` ou `chain/LancementSynchronisationTest` | écrit, exécuté localement |
| EXP-28 | EXP-28-S2 | design.md D3 | 2.1, 2.3 | `observabilite/JournauxJsonTest` | écrit, exécuté localement |
| EXP-28 | EXP-28-S3 | design.md D3 | 2.1, 2.3 | `observabilite/JournauxJsonTest` | écrit, exécuté localement |
| — (arc42 §8.5) | cause gardée | design.md D4 | 2.4 | `catalog/profil/CatalogueProfilsTest` | écrit, exécuté localement |

## Motif du maintien

Changement livré, maintenu actif jusqu'à la demande explicite d'archivage du porteur du projet (règle d'archivage d'OpenSpec) : toutes les tâches sont cochées et leurs preuves consignées sous les tâches 4.1 et 4.2 (tests de panne des frontières et de journalisation unique verts).

## Workflow follow-up

- Basculer dans la fiche `exploitation-plateforme` les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Proposer un changement de refactoring (skill `refactorer`) pour les boucles manuelles qui classent déjà correctement (proposal.md, « Exclu »).
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive unifier-frontieres-erreur`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/unifier-frontieres-erreur/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
