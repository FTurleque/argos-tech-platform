# Tâches : ranger les règles dans les modules métier

<!--
Refactoring du sprint 4 (AUD-ARC-27, AUD-ARC-29), skip_specs: true. Aucune migration Flyway, aucun ADR.
À appliquer après garantir-correlation-signaux (file de corrélation) et après fiabiliser-ma-veille (AUD-PER-43).
Constats : /docs/audit/2026-12-05/findings.md.
-->

## 1. Signal en attente hors du socle technique (AUD-ARC-27)

- [x] 1.1 Écrire la règle d'architecture RM-1 (aucun module transverse autre que `commun` ne dépend de `java.sql`), dans `ModuleBoundariesTest` ou une classe voisine, prouvée contre une classe factice de `architecture/exemples` — couvre AUD-ARC-27, design.md RM-1 — vérification : la règle échoue sur le code actuel en citant `execution.SignalEnAttente`, et sur la classe factice
- [x] 1.2 Déplacer `SignalEnAttente` d'`io.argos.execution` vers `io.argos.signal` (design.md D1), mettre à jour `impact/FileCorrelation`, `impact/TraitementCorrelations`, `vulnintel/FileEnrichissement`, `vulnintel/TraitementEnrichissements` et les `package-info.java` d'`execution` et de `signal` (phrase « Dépendances autorisées » inchangée) ; reprendre tout champ ajouté entre-temps par `garantir-correlation-signaux` — couvre AUD-ARC-27 — vérification : RM-1 passe ; `ModuleBoundariesTest` (concordance des `package-info`) passe ; `grep -r "io.argos.commun" argos-server/src/main/java/io/argos/execution` vide ; tests des files de corrélation et d'enrichissement passent sans modification d'assertion
- [x] 1.3 arc42 §5.6 (`/docs/architecture/arc42/05-vue-blocs.md`, description d'`execution`) : retirer le « signal en attente » de la description d'`execution`, citer RM-1 parmi les contrôles de `ModuleBoundariesTest` — couvre AUD-ARC-27 — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 1.4 Déplacer avec `SignalEnAttente`, à comportement constant, les règles communes des files de signaux qu'`execution` porte (`execution/FileAttente` : marquage d'abandon, décompte par état, profondeur, `MOTIF_MAX` ; `execution/JaugesFile`), et mettre à jour leurs appelants d'`impact` et de `vulnintel` et le `package-info` d'`execution` [DÉCISION — décision du porteur du projet, 2026-12-05 : ces règles restent dans `execution` dans `garantir-correlation-signaux` et sont rangées ici] — couvre AUD-ARC-27 — vérification : RM-1 et `ModuleBoundariesTest` verts, aucune classe d'`execution` ne cite `signal_id`

## 2. Action de mise à jour dans `impact-engine` (AUD-ARC-29)

- [x] 2.1 Créer le contrat d'action d'`io.argos.impact` (design.md D2 a, « Contrats d'interface ») et y déplacer, à comportement constant, l'atteinte et la rédaction de la consigne de `api/veille/FaitsSource` ; `FaitsSource` garde les relevés, les bornes et l'extrait ; répartir `FaitsSourceTest` entre `api` (présentation) et un test du contrat dans `impact` — couvre AUD-ARC-29, PRF-11-S8, S10, S11 (inchangés) — vérification : `api/veille/FaitsSourceTest`, le nouveau test d'`impact` et `api/veille/VeilleFaitsTest` passent sans modification d'assertion sur les consignes
- [x] 2.2 Écrire la règle d'architecture RM-2 (aucune classe d'`api` n'appelle une méthode de `impact.MatchRules`, le type `MatchRules.Level` restant lisible), prouvée contre une classe factice — couvre AUD-ARC-29, design.md RM-2 — vérification : la règle échoue avant 2.1 (sur `FaitsSource`) et passe après
- [x] 2.3 Écrire d'abord les tests de cohérence RM-3 : un cas par niveau (`EXACT`, `PROBABLE`, `A_VERIFIER` à plage non concluante, `A_VERIFIER` à PURL non déclaré dans la plage) et un test d'intégration où l'avis est modifié sans que la corrélation ne soit exécutée ; puis dériver l'atteinte des impacts visibles du paquet (design.md D2 b), la consigne suivant l'impact enregistré (Q-1, décision du porteur du projet, 2026-12-05) — couvre AUD-ARC-29, design.md RM-3 — vérification : le test d'intégration échoue avant la dérivation (consigne absente alors que le niveau affiché est `EXACT`) et passe après ; tests par niveau verts
- [x] 2.4 Fiche `/docs/specifications/profils-veille.md` (DF-PRF-3, « Composition d'une page de « Ma veille » ») : classe qui porte la règle, source de l'atteinte (impacts visibles, D2) et règle du cas transitoire (la consigne suit l'impact enregistré, décision du porteur du projet, 2026-12-05) ; arc42 §5.3 (ligne `impact-engine` : action de mise à jour d'un avis lue par `api`) et §5.6 (RM-2, liste des paquets : `impact` porte l'action de « Ma veille ») ; `package-info.java` d'`impact` — couvre AUD-ARC-29 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Coordination avec les changements voisins

- [x] 3.1 Avant 1.2 : vérifier que `garantir-correlation-signaux` est fusionné, ou rebaser sur sa branche, et relire ses ajouts à `FileCorrelation`, `TraitementCorrelations` et à l'enregistrement du signal en attente — couvre AUD-ARC-27 — vérification : `git log` montre sa fusion avant ce changement, ou conflit résolu consigné sous « Preuves »
- [x] 3.2 Avant 2.1 : vérifier que `fiabiliser-ma-veille` (AUD-PER-43) et les tâches d'`enrichir-ma-veille` qui touchent `CompositionVeille` sont fusionnés ou rebasés — couvre AUD-ARC-29 — vérification : mention sous « Preuves »
- [x] 3.3 Signaler dans le `design.md` d'`enrichir-ma-veille`, s'il est encore actif, le complément de la règle de PRF-11 dans le cas transitoire (la consigne suit l'impact enregistré, décision du porteur du projet, 2026-12-05 ; Q-1) sans réécrire son exigence — constat AUD-ARC-29 — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate ranger-regles-dans-modules-metier --strict` réussit
- [x] 4.2 CI locale serveur (`mvn -B -f argos-server/pom.xml clean verify`) et `archgate check` — vérification : tout est vert, PMD et seuils JaCoCo tenus

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-ARC-27 (règle) | aucune (`skip_specs`) | design.md RM-1, DC-1 | 1.1 | règle ArchUnit RM-1 et classe factice | réalisée (2026-12-07) |
| AUD-ARC-27 (déplacement) | aucune | design.md D1, DC-1 | 1.2, 1.4, 3.1 | RM-1, `ModuleBoundariesTest`, tests des files existants | réalisée : tests des files relancés, verts (2026-12-07) |
| AUD-ARC-27 (documentation) | aucune | design.md « Documentation durable impactée » | 1.3 | `node scripts/verifier-docs.mjs` | réalisée (2026-12-07) |
| AUD-ARC-29 (déplacement) | PRF-11-S8, S10, S11 (inchangés, `enrichir-ma-veille`) | design.md D2 a, DC-2 | 2.1, 3.2 | `api/veille/FaitsSourceTest`, `api/veille/VeilleFaitsTest`, test du contrat d'`impact` | réalisée : verts sans modification d'assertion sur les consignes |
| AUD-ARC-29 (règle) | aucune | design.md RM-2 | 2.2 | règle ArchUnit RM-2 | réalisée |
| AUD-ARC-29 (cohérence consigne/niveau) | aucune | design.md D2 b, RM-3 | 2.3 | test du contrat (par niveau), test d'intégration avis modifié non recorrélé | réalisée |
| AUD-ARC-29 (documentation) | aucune | design.md « Documentation durable impactée » | 2.4, 3.3 | `node scripts/verifier-docs.mjs` | réalisée (2026-12-07) |

## Preuves

- 3.1 : `garantir-correlation-signaux` est fusionné (PR #167) avant ce changement ; aucun conflit sur `FileCorrelation` ni `TraitementCorrelations`.
- 3.2 : `fiabiliser-ma-veille` est archivé (PR #191) ; la branche part d'`origin/main` du 2026-12-07.
- 4.2 (2026-12-07) : `mvn -B -f argos-server/pom.xml clean verify` : BUILD SUCCESS, PMD sans violation, seuils JaCoCo tenus. `archgate check` sans erreur. `node scripts/verifier-docs.mjs` et `node scripts/verifier-nommage.mjs` sans erreur.

## Motif du maintien

Changement livré, maintenu actif jusqu'à la demande explicite d'archivage du porteur du projet (règle d'archivage d'OpenSpec) : toutes les tâches sont cochées et leurs preuves consignées ci-dessus (règles RM-1 et RM-2 de `architecture/ModuleBoundariesTest`, `SignalEnAttente` dans `io.argos.signal`).

## Workflow follow-up

- Mettre à jour le statut d'AUD-ARC-27 et d'AUD-ARC-29 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive ranger-regles-dans-modules-metier`).
