# Tâches : traduire les erreurs JDBC en erreurs du domaine et faire capturer cette hiérarchie aux frontières

<!--
Refactoring du sprint 3 (AUD-QUA-06, AUD-QUA-26), skip_specs: true.
Ordre interne du sprint : AUD-QUA-06 → AUD-QUA-26 → AUD-QUA-25 (/docs/audit/2026-11-28/sprints.md).
Ce changement précède isoler-erreurs-taches-planifiees (AUD-QUA-25) et debloquer-file-enrichissement (AUD-QUA-24).
Règles : comportement contractuel inchangé (REST, MCP, RLS, SQL) ; aucune migration ; chaque tâche laisse
mvn -B -f argos-server/pom.xml verify vert ; aucune dépendance nouvelle (ADR-0037).
-->

## 1. Décisions préalables

- [x] 1.1 Faire trancher Q-1 par le porteur (place d'`ErreurBase` dans la hiérarchie) — tranchée le 2026-11-29 : option B, `ErreurBase extends RuntimeException`, option A écartée ; resserrement des captures avant le changement de parent ou dans la même étape (design.md, D2 ; « Compatibilité, migration et retour arrière ») — couvre AUD-QUA-26 — vérification : réponse datée dans proposal.md et sous « Décisions du porteur »
- [x] 1.2 Faire trancher Q-2 par le porteur (support de la convention) — tranchée le 2026-11-29 : arc42 §8.5 seul, nouvel ADR et précision d'ADR-0037 écartés (design.md, D5) — couvre AUD-QUA-26 — vérification : réponse datée dans proposal.md et sous « Décisions du porteur »

## 2. Utilitaire commun et migration du JDBC hors noyau (AUD-QUA-06)

- [x] 2.1 Compléter `io.argos.commun.Jdbc` : écriture par lot (une instruction préparée, une traduction) et reconnaissance des violations d'unicité (`23505`) et de clé étrangère (`23503`) sur une `ErreurBase` (design.md D3) — couvre AUD-QUA-06 (réserve), INV-1 — vérification : `JdbcTest` et `JdbcUnitaireTest` couvrent un lot, une violation d'unicité, une violation de clé étrangère et la cause SQL conservée ; `argos-server/pom.xml` sans dépendance ajoutée — vérifié le 2026-11-30 : `JdbcTest` (13) et `JdbcUnitaireTest` (3) verts ; `pom.xml` inchangé
- [x] 2.2 Migrer `workspace` (`EspacesService`, `ComptesService`, `vue/VuesEnregistrees`, `suivi/SuivisProfil`, `subscription/SubscriptionService`, `preference/PreferencesRepository`), `inventory` (`InventoryStore`, `InventoryQueries`, `ProjectDirectory`, `EcritureComposants`) et `catalog` (`standard/ReferentielEspace`, `standard/ReferentielStandardsEnBase`, `dictionnaire/DictionnaireMetier`) vers `Jdbc`/`Conversions`, un commit par module ; supprimer les copies d'`instant(ResultSet …)` et `cut` ; traduire les violations de contrainte par la fonction de 2.1 avec les mêmes codes d'erreur API — couvre AUD-QUA-06, INV-4 — vérification : `grep -rn "prepareStatement\|catch (SQLException" argos-server/src/main/java/io/argos/{workspace,inventory,catalog}` vide ; tests existants des trois modules (dont `SubscriptionIsolationTest`, `SuiviIsolationTest`, `PreferencesIsolationTest`) verts — vérifié le 2026-11-30 : grep sans résultat sur les trois modules ; un commit par module ; suite complète 1310 tests, 0 échec (`SubscriptionIsolationTest`, `SuiviIsolationTest`, `PreferencesIsolationTest` compris)
- [x] 2.3 Migrer `projectintel` (`ActiviteStore`, `ActiviteQueries`), `regintel` (`CollecteReglementaire`, `FichesEnBase`, `PreparationFiches`, `ExpertiseFiches`, `TextesOfficiels`, `EcheancesReglementaires`), `releaseradar` (`CyclesDeVie`, `CalendrierEndoflife`), `ingestion` (`SyncStore`), `aigateway` (`QuotasIa`, `RegistrePrompts`), `audit` (`JournalRefus`, `JournalAppelsMcp`, `JournalAppelsIa`), `impact` (`TraitementImpacts`) et `vulnintel` (`Enricher.forSignal`), un commit par module ; supprimer `couper`/`borner`/`utc`/`instant` recopiés (`LecteurDataCulture`, `LecteurFlux`, `LecteurJorf`, `SyncStore`, `CyclesDeVie`) au profit de `Conversions` — couvre AUD-QUA-06, INV-4 — vérification : `grep -rn "prepareStatement" argos-server/src/main/java | grep -v io/argos/commun` vide ; `grep -rn "private static Instant instant(ResultSet" argos-server/src/main/java` vide ; tests des modules verts (`ActiviteProjetsTest`, `VeilleReglementaireTest`, `RadarStandardsTest`, `ResilienceTest`, `EnrichmentTest`) — vérifié le 2026-11-30 : greps sans résultat hors du noyau ; suite complète 1310 tests, 0 échec, avant le resserrement des captures
- [x] 2.4 Règle d'architecture R1 : aucun `Connection.prepareStatement` ni `prepareCall` hors `io.argos.commun` (design.md D4), avec un exemple de violation dans `io.argos.architecture.exemples` — couvre AUD-QUA-06, INV-2 — vérification : règle verte sur le code de production ; l'exemple est détecté — vérifié le 2026-11-30 : `architecture/AccesJdbcCommunTest` : production conforme, exemple `exemples/PreparationDirecte` détecté (`prepareStatement` et `prepareCall`)
- [x] 2.5 Documentation du groupe : arc42 §8.7, accès aux données — utilitaire adopté par tous les modules, écriture par lot, reconnaissance des contraintes, règle R1 ; retirer « les autres modules gardent leur JDBC brut » — vérification : `node scripts/verifier-docs.mjs` sans erreur — vérifié le 2026-11-30 : arc42 §8.7 à jour ; `node scripts/verifier-docs.mjs` sans erreur

## 3. Panne d'accès aux données reconnue à `ErreurBase` (AUD-QUA-26)

- [x] 3.1 Établir l'inventaire des captures `catch (IllegalStateException` (44 au 2026-11-29, dont 9 avec `QuarkusTransactionException`) et, pour chacune, l'origine des `IllegalStateException` qui peuvent l'atteindre (base, ou incohérence comme `SignalRecorder.java:143`, `:246`, `SignalQueries.java:215`, `StockActualites.java:256`) — couvre AUD-QUA-26 — vérification : inventaire joint à la PR ; aucune traduction de `SQLException` hors `Jdbc` (`grep -rn -A1 "catch (SQLException" argos-server/src/main/java | grep -v io/argos/commun` vide) — vérifié le 2026-11-30 : 44 captures relevées avec leurs origines : accès aux données partout, sauf `CorrelationEngine.rapport` (indisponibilité de l'analyse, portée par `impact/AnalyseIndisponible`) et `LecteurFlux.lire` (Rome, liste fermée) ; aucune traduction de `SQLException` hors du noyau (grep vide)
- [x] 3.2 Tant qu'`ErreurBase` est encore une `IllegalStateException`, remplacer chaque capture qui reconnaît la panne par `catch (ErreurBase …)` ou `catch (ErreurBase | QuarkusTransactionException …)` sans changer le traitement de la panne ; dans les frontières déjà conformes, l'erreur non capturée suit la règle 2 existante ; les six boucles « à aligner » sont seulement resserrées (leur isolation relève de `isoler-erreurs-taches-planifiees`) — couvre AUD-QUA-26, non-régression COL-11, EXP-15 — vérification : `grep -rn "catch (IllegalStateException" argos-server/src/main/java` ne renvoie que la liste fermée de 4.1 ; `FrontieresCollecteTest`, `ImportPlanifieTest`, `RadarStandardsTest`, `AlertesTest`, `ActiviteProjetsTest`, `VeilleReglementaireTest`, `EnrichmentTest` verts ; un test unitaire montre qu'une `IllegalStateException` hors base levée dans `ImportPlanifie` est retenue et relancée (règle 2) — vérifié le 2026-11-30 : seule `ingestion/web/LecteurFlux` reste ; 164 tests ciblés verts avec `ErreurBase` encore sous-type d'`IllegalStateException`, dont `CheminsEchecInventaireTest.erreurDEtatHorsBaseRetenueEtRelancee`
- [x] 3.3 Faire dériver `ErreurBase` de `RuntimeException` (design.md D2, DC-1), seulement après 3.2 ; une capture d'`IllegalStateException` hors liste fermée qui reconnaît encore la panne est resserrée dans le même commit ; ajuster les tests qui attendent une `IllegalStateException` pour une panne d'accès aux données (`assertThrows(IllegalStateException.class`, `isInstanceOf(IllegalStateException.class)`) — couvre AUD-QUA-26, INV-3 — vérification : avant le commit, `grep -rn "catch (IllegalStateException" argos-server/src/main/java` ne renvoie que la liste fermée ; `commun/ErreurBase.java` déclare `extends RuntimeException` ; compilation et suite `mvn -B -f argos-server/pom.xml verify` vertes — vérifié le 2026-11-30 : `ErreurBase extends RuntimeException` ; seule `ingestion/web/LecteurFlux` capture `IllegalStateException` ; `mvn -B clean verify` vert (1351 tests, 0 échec, 1 ignoré ; 4 tests d'intégration)
- [x] 3.4 Documentation du groupe : arc42 §8.5, seul support de la convention (design.md D5) — règle 1 complétée (« la panne d'accès aux données est une `ErreurBase`, qui dérive de `RuntimeException` ; une `IllegalStateException` est une erreur imprévue »), règle R2 citée, DC-1 repris — couvre AUD-QUA-26 — vérification : `node scripts/verifier-docs.mjs` sans erreur ; aucun ADR créé ni modifié — vérifié le 2026-11-30 : arc42 §8.5 (type de la panne, règle outillée, D-23) et inventaire des diagrammes ; D-23 validé par l'outil de validation Mermaid ; `verifier-docs.mjs` sans erreur ; aucun ADR créé ni modifié

## 4. Règle de capture outillée

- [x] 4.1 Règle d'architecture R2 : aucune capture d'`IllegalStateException` dans `io.argos` hors liste fermée, chaque entrée avec sa raison ; ArchUnit sur les blocs try/catch si la version du projet le permet, sinon test de source sur le modèle de `NoyauCommunSourceTest` ; exemple de violation dans `io.argos.architecture.exemples` (design.md D4) — couvre AUD-QUA-26, INV-3 — vérification : règle verte ; l'exemple est détecté — vérifié le 2026-11-30 : `architecture/CapturesEtatIllegalTest` (blocs try/catch ArchUnit 1.5.1) : production conforme, exemple détecté (capture directe et dans une lambda)

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement — vérification : `openspec validate traduire-erreurs-jdbc-domaine --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur — vérifié le 2026-11-30 : `openspec validate --strict` réussi ; `verifier-docs.mjs` sans erreur
- [x] 5.2 Contrat inchangé (INV-4) — vérification : document `/q/openapi` identique avant et après (diff vide) ; suite `mvn -B -f argos-server/pom.xml verify` complète verte — vérifié le 2026-11-30 : document OpenAPI construit sur `origin/main` et sur la branche identique octet pour octet ; `mvn -B clean verify` vert
- [ ] 5.3 Performance non dégradée — vérification : `npm --prefix e2e run test:performance` sous le verrou de la pile E2E, toutes les opérations dans la cible d'arc42 §10.2 Q-05

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| aucune (`skip_specs`) — AUD-QUA-06 | — | D1, D3, D4-R1, INV-1, INV-2 | 2.1, 2.2, 2.3, 2.4, 2.5 | `JdbcTest`, `JdbcUnitaireTest`, règle R1, `grep prepareStatement` | passe (2026-11-30) |
| aucune (`skip_specs`) — AUD-QUA-26 | — | D2, D4-R2, D5, DC-1, INV-3 | 1.1, 1.2, 3.1, 3.2, 3.3, 3.4, 4.1 | règle R2 ; test de retenue d'une `IllegalStateException` hors base | passe (2026-11-30) ; décisions Q-1, Q-2 obtenues |
| COL-11 (non-régression) | COL-11-S1, COL-11-S2, COL-11-S3 | Gestion des erreurs et reprise | 3.2 | `FrontieresCollecteTest`, `ResilienceTest` | passe (2026-11-30) |
| EXP-13 (non-régression) | EXP-13-S3 | Observabilité | 3.2 | tests de journalisation existants | passe (2026-11-30) |
| EXP-15 (non-régression) | EXP-15-S2 | Observabilité | 3.2 | `TachesObserveesTest` et tests de santé existants | passe (2026-11-30) |
| Contrat et performance inchangés (INV-4) | — | Contrats d'interface, Performance | 5.2, 5.3 | diff `/q/openapi` ; campagne de performance | contrat : passe (2026-11-30) ; campagne de performance non exécutée |

## Décisions du porteur

- Q-1 — place d'`ErreurBase` dans la hiérarchie : `ErreurBase extends RuntimeException`, option A écartée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D2].
- Q-2 — support documentaire de la convention : arc42 §8.5 seul, nouvel ADR et précision d'ADR-0037 écartés [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D5].

## Workflow follow-up

- Mettre à jour le statut d'AUD-QUA-06 et AUD-QUA-26 dans l'état de l'audit suivant ; signaler à `isoler-erreurs-taches-planifiees` que les captures des six boucles sont resserrées.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive traduire-erreurs-jdbc-domaine`).
