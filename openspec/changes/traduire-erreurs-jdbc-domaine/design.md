# Conception : traduire les erreurs JDBC en erreurs du domaine et faire capturer cette hiérarchie aux frontières

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] (légende : /docs/specifications/README.md#statuts-des-informations). -->

**Niveau de conception** : complète — refactoring transverse (onze modules et le noyau commun), choix de hiérarchie d'exceptions (D2) et nouvelles règles d'architecture (D4).

## Contexte technique

- [EXISTANT] `io.argos.commun.Jdbc` offre `lister`, `unique`, `modifier` (sur la source de données ou une connexion donnée) et traduit toute `SQLException` en `ErreurBase` (`Jdbc.traduire`, `argos-server/src/main/java/io/argos/commun/Jdbc.java:138`) ; `Conversions` porte `instant`, `utc`, `couper` ; `Jdbc.Tableau` lie un tableau SQL. Pas d'écriture par lot, pas de reconnaissance de SQLSTATE.
- [EXISTANT] `ErreurBase extends IllegalStateException` (`commun/ErreurBase.java:4`) : toute capture d'`IllegalStateException` capture aussi `ErreurBase`, ce qui a permis la migration progressive sans changer les frontières. Cible : `ErreurBase extends RuntimeException` [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; D2].
- [EXISTANT] 31 fichiers hors noyau gardent le squelette JDBC (`workspace/EspacesService.java` 17 `prepareStatement`, `inventory/InventoryStore.java` 14, `catalog/standard/ReferentielEspace.java` 11, `catalog/dictionnaire/DictionnaireMetier.java` 11, `projectintel/ActiviteStore.java` 10, `inventory/InventoryQueries.java` 10, puis 25 fichiers à 7 ou moins).
- [EXISTANT] 44 captures `catch (IllegalStateException`, dont 9 combinées avec `QuarkusTransactionException`, aux frontières (boucles, observateurs, tâches de fond) ; inventaire des frontières : arc42 §8.5.
- [DÉCISION] Règle « isoler puis relancer » (arc42 §8.5, porteur, 2026-11-24) ; modèle JTA unique et utilitaire interne sans dépendance (ADR-0037, Accepté).

Motivation : proposal.md.

## Exigences couvertes

Aucune exigence nouvelle ni modifiée (`skip_specs: true`). Non-régression : COL-11 (erreur d'une source isolée), EXP-13-S3 (erreur avec sa cause), EXP-15 (santé par tâche), ACC-04 et COR-08 (cloisonnement RLS, inchangé).

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| COL-11 (non-régression) | Gestion des erreurs et reprise | DC-1 |
| EXP-13-S3, EXP-15 (non-régression) | Observabilité | DC-1 |

## Objectifs et non-objectifs

**Objectifs :**
- Plus aucun `prepareStatement` ni `catch (SQLException` hors du noyau commun.
- Une panne d'accès aux données se reconnaît à un seul type (`ErreurBase`), une `IllegalStateException` étrangère à la base est une erreur imprévue.
- Les deux règles sont vérifiées par des tests d'architecture.

**Non-objectifs :**
- Ajouter la capture de l'erreur imprévue dans les six boucles « à aligner » (changement `isoler-erreurs-taches-planifiees`).
- Changer un SQL, une transaction, une politique RLS ou une réponse d'API.
- Liaison de paramètres par nom (ADR-0037, compromis assumé).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| commun | Porte le seul squelette JDBC, l'écriture par lot, la reconnaissance des violations de contrainte et l'unique traduction en `ErreurBase` | contenir une règle métier ou un nom de table (ADR-0037) | modifié |
| workspace, inventory, catalog, project-intel, reg-intel, release-radar, source-ingestion, ai-gateway, impact-engine, vuln-intel, `audit` | Emploient `Jdbc`/`Conversions` ; traduisent une violation de contrainte en erreur du domaine (`RegleViolee`, `Introuvable`…) par le résultat de l'utilitaire | appeler `prepareStatement` ; lever une `IllegalStateException` pour une `SQLException` | modifié |
| Frontières (boucles, observateurs, tâches de fond) de tous les modules | Reconnaissent la panne à `ErreurBase` (et `QuarkusTransactionException`) | capturer `IllegalStateException` | modifié |
| Tests d'architecture (`io.argos.architecture`) | Deux règles nouvelles (D4) | — | modifié |

## Modèle de domaine et invariants

### DC-1 — Hiérarchie des erreurs reconnues aux frontières (UML classes, cible [DÉCISION — porteur du projet, 2026-11-29, Q-1] ; exigences : non-régression COL-11, EXP-15)

Question : quelle erreur une frontière traite-t-elle comme prévue ?

```mermaid
classDiagram
    class RuntimeException
    class IllegalStateException
    class ErreurBase {
        +ErreurBase(message, cause)
    }
    class QuarkusTransactionException
    RuntimeException <|-- IllegalStateException
    RuntimeException <|-- ErreurBase
    RuntimeException <|-- QuarkusTransactionException
    note for ErreurBase "panne d'accès aux données : prévue, journalisée, comptée"
    note for IllegalStateException "hors base : imprévue, retenue puis relancée (règle 2)"
```

Explication : `ErreurBase` dérive de `RuntimeException` (D2) ; une frontière capture `ErreurBase | QuarkusTransactionException` comme panne, puis `RuntimeException` comme imprévue. Une capture d'`IllegalStateException` ne reconnaît plus la panne ; la règle d'architecture R2 (D4) empêche en plus qu'elle absorbe une erreur de programmation.

Invariants testables :
- INV-1 : aucune `SQLException` ne sort de `io.argos.commun.Jdbc` autrement qu'en `ErreurBase` portant la `SQLException` en cause (`JdbcTest`, `JdbcUnitaireTest`).
- INV-2 : aucun `Connection.prepareStatement` hors de `io.argos.commun` (règle D4-R1).
- INV-3 : aucune capture d'`IllegalStateException` dans `io.argos` hors liste fermée (règle D4-R2) ; `ErreurBase` n'est pas une `IllegalStateException` (D2).
- INV-4 : les réponses REST et MCP sont identiques avant et après (diff de `/q/openapi` vide ; suites existantes vertes).

## Traitements et interactions

Non applicable — aucun enchaînement nouveau : chaque site remplace son squelette par l'appel équivalent de l'utilitaire, dans la même transaction JTA.

## États et transitions

Non applicable — aucun cycle de vie modifié.

## Contrats d'interface

Non applicable — OpenAPI et MCP inchangés ; preuve : diff du document `/q/openapi` avant et après.

## Persistance et intégrité

Aucune migration (la dernière fusionnée reste `V28__recherche_bornee.sql`). Les violations de contrainte `23505` (unicité) et `23503` (clé étrangère) sont reconnues par une seule fonction du noyau (D3) ; chaque module garde sa traduction métier (code d'erreur API inchangé).

## Transactions, concurrence et idempotence

Inchangé : JTA unique (ADR-0037, `TransactionsJtaTest`). Les méthodes de l'utilitaire sur connexion donnée servent les sites qui enchaînent plusieurs instructions dans une même transaction (`ContexteBase.executer`).

## Sécurité et isolation

Inchangé : le contexte RLS reste posé par `ContexteBase` ; les tests de cloisonnement (`SubscriptionIsolationTest`, `SuiviIsolationTest`, `PreferencesIsolationTest`, ACC-04, COR-08) restent verts.

## Gestion des erreurs et reprise

- Après migration, une panne d'accès aux données lève `ErreurBase` (cause SQL conservée, SQL tronqué à 80 caractères dans le message, existant).
- Resserrement des 44 captures : `catch (IllegalStateException e)` devient `catch (ErreurBase e)` ; `catch (IllegalStateException | QuarkusTransactionException e)` devient `catch (ErreurBase | QuarkusTransactionException e)`. Dans une boucle déjà conforme (inventaire « frontières » d'arc42 §8.5), l'erreur non capturée tombe dans le `catch (RuntimeException …)` existant et suit la règle 2. Dans les six boucles « à aligner », elle interrompt le passage comme aujourd'hui une erreur imprévue, en échec visible ; leur alignement est l'objet du changement suivant.
- Les `IllegalStateException` levées hors base (`SignalRecorder.java:143`, `:246`, `SignalQueries.java:215`, `StockActualites.java:256`) ne changent pas de type : ce sont des incohérences ou des erreurs de programmation, désormais imprévues.
- Liste fermée D4-R2 : une capture d'`IllegalStateException` reste admise seulement là où une API tierce la lève pour un cas prévu ; chaque entrée porte sa raison dans le test. Liste établie à la tâche 4.1. Cas déjà repéré : `impact/CorrelationEngine.java` (méthode `rapport`) capture `IllegalStateException` pour « analyse complémentaire indisponible » ; à traiter par un type propre à la passerelle IA ou par une entrée justifiée de la liste.

## Observabilité

Inchangé dans la forme (`LOG.errorf(erreur, …)`, EXP-13-S3). Effet attendu : une tâche interrompue par une erreur de programmation de type `IllegalStateException` passe `en-echec` dans son contrôle `tache-<identité>` (EXP-15) au lieu de terminer « réussie » avec une panne comptée.

## Performance et stratégie de mesure

Pas de cible nouvelle. Méthode : campagne `npm --prefix e2e run test:performance` (cible d'arc42 §10.2 Q-05) avant et après, sous le verrou de la pile E2E ; l'écriture par lot de l'utilitaire garde un aller-retour par lot (pas de régression sur `ActiviteStore` ni `DictionnaireMetier`).

## Compatibilité, migration et retour arrière

Migration module par module, un commit par module, chacun laissant `mvn -B -f argos-server/pom.xml verify` vert. Ordre imposé par D2 :

1. Migration du JDBC hors noyau (tâches 2.1 à 2.4) : toute traduction lève `ErreurBase`, encore sous-type d'`IllegalStateException` ; les captures existantes la reconnaissent toujours.
2. Resserrement des captures (tâche 3.2), après la migration complète (sinon une traduction encore en `IllegalStateException` ne serait plus reconnue comme panne) : chaque capture qui reconnaît la panne passe à `ErreurBase` (ou `ErreurBase | QuarkusTransactionException`) tant qu'`ErreurBase` est encore une `IllegalStateException` ; le traitement de la panne est inchangé, seule l'`IllegalStateException` hors base devient imprévue.
3. Changement de parent (tâche 3.3) : `ErreurBase extends RuntimeException`, une fois `grep -rn "catch (IllegalStateException"` réduit à la liste fermée ; une capture restante qui reconnaît la panne est resserrée dans le même commit ; les tests qui attendent une `IllegalStateException` pour une panne d'accès aux données attendent `ErreurBase`.

Aucune étape ne laisse une panne d'accès aux données non reconnue par une frontière ; chaque étape garde la suite verte. Retour arrière : revert du commit concerné, dans l'ordre inverse (3, puis 2) ; aucune donnée touchée.

## Décisions, alternatives et compromis

### D1 — Migrer tous les fichiers restants vers l'utilitaire commun

- **Statut** : [PROPOSITION]
- **Choix** : migrer les 31 fichiers, par module, dans l'ordre du nombre de sites décroissant au sein du module.
- **Justification** : critère de sortie du sprint 3 ; ADR-0037 prévoit l'adoption progressive ; c'est la condition pour qu'aucune traduction ne lève autre chose qu'`ErreurBase`.
- **Alternatives écartées** : ne convertir que les `throw new IllegalStateException` des `catch (SQLException` en `throw new ErreurBase` — résout AUD-QUA-26 sans AUD-QUA-06, laisse le squelette recopié et la règle D4-R1 impossible ; Jdbi — écarté par ADR-0037.
- **Compromis** : diff volumineux mais mécanique ; revue par module.
- **ADR** : ADR-0037 (Accepté), application.

### D2 — Place d'`ErreurBase` dans la hiérarchie

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1]
- **Choix** : option B, `ErreurBase extends RuntimeException`, une fois les captures qui reconnaissent la panne resserrées sur `ErreurBase` (ou dans la même étape).
- **Justification** : la distinction prévue/imprévue devient structurelle ; une capture d'`IllegalStateException` oubliée ou ajoutée plus tard ne peut plus absorber une panne par accident ni masquer une erreur de programmation.
- **Alternatives écartées** : option A (garder `IllegalStateException` pour parent) — écartée [DÉCISION — porteur du projet, 2026-11-29, Q-1] : compatible et sans risque à la bascule, mais la distinction ne tient qu'à la règle D4-R2.
- **Compromis** : le resserrement précède le changement de parent ou l'accompagne dans le même commit (tâche 3.3 après 3.2, voir « Compatibilité, migration et retour arrière ») ; les tests qui attendent `IllegalStateException` pour une panne sont ajustés.
- **ADR** : non : convention consignée dans arc42 §8.5 (D5).

### D3 — Compléments de l'utilitaire

- **Statut** : [PROPOSITION]
- **Choix** : `modifierParLot(sql, lignes, liaison)` (une instruction préparée, `addBatch` par ligne, une traduction) ; une fonction qui dit si une `ErreurBase` provient d'une violation d'unicité ou de clé étrangère (SQLSTATE `23505`, `23503`), à la place des huit lectures de `getSQLState()`.
- **Justification** : ce sont les seuls besoins des sites restants sans équivalent dans l'utilitaire (relevé `grep addBatch`, `grep 23505|23503`).
- **Alternatives écartées** : garder ces sites en JDBC brut sous exception de la règle D4-R1 — une exception par cas, contraire au critère 2 d'ADR-0037.
- **Compromis** : l'utilitaire grossit de deux fonctions, testées unitairement.
- **ADR** : non : application d'ADR-0037.

### D4 — Règles d'architecture

- **Statut** : [PROPOSITION]
- **Choix** : R1 — aucun appel à `Connection.prepareStatement` (ni `prepareCall`) hors `io.argos.commun` ; R2 — aucune capture d'`IllegalStateException` dans `io.argos` hors liste fermée. Mise en œuvre : ArchUnit (`JavaCodeUnit.getTryCatchBlocks()` pour R2) ou, à défaut, test de source sur le modèle de `NoyauCommunSourceTest` ; un exemple de violation dans `io.argos.architecture.exemples` prouve que chaque règle détecte.
- **Justification** : action d'AUD-QUA-26 ; seule garde durable contre la dérive.
- **Alternatives écartées** : revue manuelle — c'est elle qui a laissé dériver.
- **Compromis** : R2 sur le code compilé dépend de la version d'ArchUnit (à vérifier à la tâche 4.1) ; le test de source reste le repli.
- **ADR** : non : règle outillée d'une décision existante (arc42 §8.5).

### D5 — Support documentaire de la convention de capture

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-2]
- **Choix** : la convention « la panne d'accès aux données se reconnaît à `ErreurBase` ; une `IllegalStateException` est une erreur imprévue » et la règle R2 sont consignées dans arc42 §8.5 seul.
- **Justification** : c'est l'application de décisions existantes (règle « isoler puis relancer » d'arc42 §8.5, utilitaire unique d'ADR-0037), pas une nouvelle décision d'architecture.
- **Alternatives écartées** : précision d'ADR-0037 (nouvelle acceptation requise) et nouvel ADR Proposé — écartés [DÉCISION — porteur du projet, 2026-11-29, Q-2].
- **Compromis** : la convention vit dans la documentation transverse, sans registre de décision dédié.
- **ADR** : non.

## Risques

- Un site traduit oublié lève encore `IllegalStateException` au moment du resserrement → il deviendrait « imprévu » ; atténuation : règle R1 verte avant la tâche 3.2.
- Une capture d'`IllegalStateException` restée en place au changement de parent ne reconnaîtrait plus la panne → atténuation : la tâche 3.3 exige que `grep -rn "catch (IllegalStateException"` ne renvoie que la liste fermée, sinon la capture est resserrée dans le même commit.
- Changement de comportement d'erreur perçu comme une régression (une tâche passe en échec visible) → c'est l'effet voulu de la règle 2 ; signalé dans l'Impact et vérifié par les tests de frontières existants.

## Écarts code / tests / specs / documentation

- arc42 §8.7 « les autres modules gardent leur JDBC brut » : devient faux ; tâche 2.5.
- arc42 §8.5 ne dit pas à quel type se reconnaît la panne : tâche 3.4.
- Comptes de l'audit (79, 64) légèrement dépassés (80, 65) au 2026-11-29 : proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| INV-1 | unitaire | `JdbcTest`, `JdbcUnitaireTest` complétés (lot, SQLSTATE) | à écrire |
| INV-2 (R1) | architecture | règle R1 + exemple de violation | à écrire |
| INV-3 (R2) | architecture | règle R2 + exemple de violation | à écrire |
| INV-4 | contrat, intégration | diff `/q/openapi` ; `mvn -B -f argos-server/pom.xml verify` | à exécuter |
| COL-11, EXP-15 (non-régression) | intégration | `FrontieresCollecteTest`, `ImportPlanifieTest`, `RadarStandardsTest`, `AlertesTest`, `EnrichmentTest` | à exécuter |

## Documentation durable impactée

- `/docs/architecture/arc42/08-concepts-transverses.md` §8.5 (type de la panne, règle R2) et §8.7 (adoption complète, règle R1).
- Aucun ADR créé ni modifié (D5).
- Aucune fiche de capacité ; DC-1 repris dans §8.5 pour illustrer la convention (tâche 3.4).

## Questions ouvertes

Aucune : Q-1 et Q-2 sont tranchées (proposal.md ; D2, D5).
