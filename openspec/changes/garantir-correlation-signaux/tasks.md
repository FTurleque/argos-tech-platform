# Tâches : garantir la corrélation de chaque signal enregistré ou modifié

## 1. Préparation

- [x] 1.1 Réserver un numéro de migration libre dans toutes les branches avant développement (ADR-0032) : `node .claude/scripts/numeros-libres.mjs`, puis inscrire le numéro retenu dans ce fichier et dans design.md (« Persistance et intégrité ») — couvre AUD-QUA-31, COR-16 — vérification : numéro retenu **V36** (réservé pour ce changement dans le plan du sprint 2 ; V35 à `fiabiliser-purges-conservation`, V37 à `fiabiliser-ma-veille`) ; fusion après V35 pour garder l'ordre Flyway
- [x] 1.2 Faire répondre Q-1 (visibilité au-delà des métriques et du journal) et Q-2 (remise à zéro dans la file d'enrichissement) par le porteur du projet ; ajouter la tâche correspondante si la réponse étend le périmètre — vérification : décision du porteur du projet, 2026-12-05, consignée dans proposal.md et design.md : métriques et journal suffisent, remise à zéro limitée à la file de corrélation (COL-15 inchangée) ; aucune tâche ajoutée

## 2. File de corrélation (AUD-QUA-31)

- [x] 2.1 Écrire d'abord les tests qui échouent sur le code actuel, dans `chain/CorrelationDiffereeTest` : insertion refusée dans `correlation_attente` pendant l'enregistrement (COR-14-S4) ; huit échecs (COR-16-S1) ; passages sans demande (COR-16-S2) ; modification après abandon (COR-16-S3) ; modification à sept tentatives (COR-16-S4) ; modification pendant un passage en échec (COR-16-S5) — vérification : chaque test échoue avant 2.2 à 2.4, pour la raison décrite par son scénario
- [x] 2.2 Migration `V36__correlation_abandonnee.sql` : colonne `abandonne_le`, index partiel d'échéance des lignes non abandonnées à la place de `correlation_attente_echeance`, en-tête citant le changement, COR-16 et AUD-QUA-31 — couvre COR-16 (D2) — vérification : démarrage Flyway des tests ; `architecture/ConservationCompleteTest` et `architecture/ProprieteTablesTest` passent
- [x] 2.3 `CorrelationEngine.onSignalChanged` en observateur synchrone, mise en file dans la transaction de `SignalRecorder.record`, sans capture de l'erreur ; entrée ajoutée à la liste fermée de `architecture/ObservateursEvenementsTest` — couvre COR-14-S4, INV-1 (D1) — vérification : le test COR-14-S4 de 2.1 et `ObservateursEvenementsTest` passent ; `CorrelationDiffereeTest` COR-14-S1 à S3 passe toujours
- [x] 2.4 `FileCorrelation` : `demander` remet tentatives et abandon à zéro et rend la ligne échue ; `echus` et `profondeur` ignorent ou comptent à part les lignes abandonnées ; `reporter` gardé par `demande_le` ; nouvelle méthode `abandonner` gardée par `demande_le`. `TraitementCorrelations.reporterErreur` abandonne au lieu de terminer, journalise au niveau erreur, incrémente `argos_correlation_abandons_total` ; jauge `argos_correlation_file` à trois états — couvre COR-16-S1 à S5, INV-2 à INV-4 (D2, D3, D4) — vérification : tests COR-16 de 2.1 passent ; test de la jauge et du compteur sur `/q/metrics`
- [x] 2.5 Mettre à jour les javadocs de `FileCorrelation`, `TraitementCorrelations` et `CorrelationEngine` (abandon gardé, mise en file transactionnelle) — vérification : relecture ; `mvn -B -f argos-server/pom.xml clean verify` passe
- [x] 2.6 Fiche `/docs/specifications/correlation-impact.md` : ligne de COR-14 (mise en file avec l'enregistrement), COR-16 ([PROPOSITION] `garantir-correlation-signaux`), diagramme de la corrélation différée (branche abandon, sans « ; » dans les messages) ; `/docs/specifications/README.md` : COR-16 dans la ligne `correlation-impact` — vérification : `node scripts/verifier-docs.mjs` sans erreur ; diagramme validé par l'outil de validation Mermaid

## 3. File d'enrichissement (défaut voisin d'AUD-QUA-31)

- [x] 3.1 Écrire d'abord, dans `chain/EnrichmentTest`, le test d'un signal modifié pendant un passage dont l'enrichissement échoue, puis d'un signal modifié pendant un passage différé (débit NVD) : il reste échu, sans délai de report — couvre COR-16-S5 par analogie, COL-15, COL-17 — vérification : le test échoue sur le code actuel
- [x] 3.2 `FileEnrichissement.reporter` et `differer` gardés par `demande_le` (signature à `SignalEnAttente`, appelants de `TraitementEnrichissements` et `Enricher` adaptés), sans remettre à zéro les tentatives d'un signal non abandonné (Q-2, décision du porteur du projet, 2026-12-05) — couvre D4, INV-4, COL-15 inchangée — vérification : test de 3.1 et `EnrichmentTest` passent, dont COL-15-S4
- [x] 3.3 Fiche `/docs/specifications/collecte-avis-securite.md` : un signal demandé de nouveau pendant un passage en échec n'est pas reporté — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. Documentation d'architecture

- [x] 4.1 arc42 §8 : `SignalChanged` → `CorrelationEngine` déplacé dans la ligne `@Observes` synchrone du tableau des styles ; `argos_correlation_file` à trois états et `argos_correlation_abandons_total` au tableau des métriques ; migration de 2.2 à l'inventaire des migrations et au paragraphe de retour arrière (design.md, « Compatibilité ») — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 4.2 arc42 §6 : scénario de la corrélation différée (mise en file transactionnelle, abandon marqué) ; inventaire `/docs/architecture/diagrams/README.md` si un diagramme y change — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement — vérification : `openspec validate garantir-correlation-signaux --strict` réussit
- [x] 5.2 CI locale : `mvn -B -f argos-server/pom.xml clean verify`, `archgate check`, `node .claude/scripts/verifier-changements.mjs` — vérification : tout est vert — preuve (2026-12-07, `main` à 29008a7f) : `mvn clean verify` réussit (1 760 tests, 0 échec, 0 erreur, 1 ignoré ; 4 tests d'intégration ; PMD sans violation) ; `chain/CorrelationDiffereeTest` (11 tests, dont `cor14S4MiseEnFileImpossible` et COR-16-S1 à S5) et `chain/EnrichmentTest` (15 tests) verts ; `archgate check` sans violation ; aucun fichier de code modifié par la branche de preuve, donc aucun contrôle de `verifier-changements` à lancer

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| COR-14 | COR-14-S1 à S3 | inchangés | 2.3 | `chain/CorrelationDiffereeTest` | prouvée : verte (5.2, 2026-12-07) |
| COR-14 | COR-14-S4 | D1 / DC-1, INV-1 | 2.1, 2.3 | `chain/CorrelationDiffereeTest` (insertion refusée) ; `architecture/ObservateursEvenementsTest` | prouvée (5.2, 2026-12-07) |
| COR-16 | COR-16-S1 | D2 / DC-1, DC-2, INV-2 | 2.1, 2.4 | `chain/CorrelationDiffereeTest` (huit échecs, compteur, jauge) | prouvée (5.2, 2026-12-07) |
| COR-16 | COR-16-S2 | D2 / DC-2, INV-3 | 2.1, 2.4 | `chain/CorrelationDiffereeTest` (passages sans demande) | prouvée (5.2, 2026-12-07) |
| COR-16 | COR-16-S3 | D3 / DC-2, INV-3 | 2.1, 2.4 | `chain/CorrelationDiffereeTest` (modification après abandon) | prouvée (5.2, 2026-12-07) |
| COR-16 | COR-16-S4 | D3 / DC-2 | 2.1, 2.4 | `chain/CorrelationDiffereeTest` (modification à sept tentatives) | prouvée (5.2, 2026-12-07) |
| COR-16 | COR-16-S5 | D4, INV-4 | 2.1, 2.4, 3.1, 3.2 | `chain/CorrelationDiffereeTest`, `chain/EnrichmentTest` (demande pendant un passage en échec) | prouvée (5.2, 2026-12-07) |

## Motif du maintien

Changement livré, maintenu actif jusqu'à la demande explicite d'archivage du porteur du projet (règle d'archivage d'OpenSpec) : toutes les tâches sont cochées et leurs preuves consignées sous la tâche 5.2 (migration V36, `chain/CorrelationDiffereeTest` et `chain/EnrichmentTest` verts).

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (openspec archive garantir-correlation-signaux).
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/garantir-correlation-signaux/ par la spec principale ou le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs (il signale ces liens cassés).
