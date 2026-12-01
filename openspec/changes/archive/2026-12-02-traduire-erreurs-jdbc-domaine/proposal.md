# Proposition : traduire les erreurs JDBC en erreurs du domaine et faire capturer cette hiérarchie aux frontières

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

L'utilitaire JDBC commun (ADR-0037, Accepté) n'est adopté que par les modules cœur : 153 `prepareStatement` dans 31 fichiers et 80 `catch (SQLException` restent hors du noyau, et quatre copies du convertisseur de date subsistent (AUD-QUA-06, Partiel). Ces traductions manuelles lèvent 65 fois une `IllegalStateException` brute contre 5 `ErreurBase`. Les frontières d'erreur reconnaissent donc la « panne d'accès aux données » au type JDK `IllegalStateException` (44 captures) : une erreur de programmation ou une incohérence de données de même type y est journalisée comme panne, comptée et absorbée, contrairement à la règle « une erreur imprévue n'est jamais absorbée » d'arc42 §8.5 (AUD-QUA-26) [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-QUA-06, AUD-QUA-26 ; preuves recomptées le 2026-11-29]. Le sprint 3 fixe le critère de sortie : le JDBC hors noyau est migré vers l'utilitaire commun, ses traductions lèvent une erreur de la hiérarchie du domaine (`ErreurBase`) et les frontières capturent cette hiérarchie et non `IllegalStateException` [EXIGENCE — `/docs/audit/2026-11-28/sprints.md`, « Sprint 3 »]. Ce changement précède `isoler-erreurs-taches-planifiees` (AUD-QUA-25 dépend d'AUD-QUA-26).

## What Changes — Changements

- Migrer les 31 fichiers à JDBC brut (`workspace`, `inventory`, `catalog`, `projectintel`, `regintel`, `releaseradar`, `ingestion`, `aigateway`, `audit`, `impact`, `vulnintel`) vers l'utilitaire commun `Jdbc` et les convertisseurs `Conversions` ; supprimer les copies de `instant(ResultSet …)`, `couper`/`cut`/`borner` et `utc` (AUD-QUA-06) [PROPOSITION — action d'AUD-QUA-06 ; ADR-0037 « adoption progressive »].
- Compléter l'utilitaire commun de ce qui manque aux sites restants : écriture par lot (`addBatch` dans `QuotasIa`, `DictionnaireMetier`, `ActiviteStore`) et reconnaissance unique des violations de contrainte par SQLSTATE (`23505`, `23503`), aujourd'hui recopiée en huit endroits (réserve d'AUD-QUA-06) [PROPOSITION].
- Toute traduction de `SQLException` lève `ErreurBase` (une seule traduction, dans le noyau commun) [EXIGENCE — ADR-0037, « une seule traduction de `SQLException` »].
- Aux frontières d'erreur (boucles, observateurs, tâches de fond), la panne d'accès aux données est reconnue à `ErreurBase` (et `QuarkusTransactionException`), plus à `IllegalStateException` : les 44 captures sont resserrées. Une `IllegalStateException` étrangère à la base (sérialisation JSON, signal « introuvable après insertion ») devient une erreur imprévue, traitée selon la règle 2 ou 3 d'arc42 §8.5 (AUD-QUA-26) [PROPOSITION — action d'AUD-QUA-26].
- Règles d'architecture outillées : aucun `prepareStatement` hors du noyau commun ; aucune capture d'`IllegalStateException` dans `io.argos` hors liste fermée justifiée [PROPOSITION — action d'AUD-QUA-26].
- `ErreurBase` dérive directement de `RuntimeException` et non plus d'`IllegalStateException` : une capture d'`IllegalStateException` ne reconnaît plus la panne d'accès aux données. Les captures qui reconnaissent la panne sont resserrées sur `ErreurBase` avant le changement de parent (ou dans la même étape), pour qu'aucune étape ne laisse passer une panne non reconnue [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D2].
- Convention de capture écrite dans arc42 §8.5 seul (« la panne d'accès aux données se reconnaît à `ErreurBase` »), sans nouvel ADR ni précision d'ADR-0037 [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D5] ; arc42 §8.7 (accès aux données) : plus de mention « les autres modules gardent leur JDBC brut ».
- Comportement contractuel inchangé : mêmes réponses REST et MCP, mêmes migrations, mêmes politiques RLS (**BREAKING** : aucun). Seule la classification interne d'une erreur change.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — refactoring sans comportement contractuel modifié (`skip_specs: true` dans `.openspec.yaml`). Les exigences d'isolation existantes (COL-11, EXP-13, EXP-15) et leurs tests doivent rester vertes ; le resserrement applique la règle 2 d'arc42 §8.5 déjà décidée.

## Périmètre

### Inclus

- `argos-server` : les 31 fichiers listés par AUD-QUA-06 (vérification du 2026-11-28), les 44 captures d'`IllegalStateException`, les 9 captures `IllegalStateException | QuarkusTransactionException`, l'utilitaire `io.argos.commun.Jdbc`, `Conversions`, `ErreurBase`.
- Tests d'architecture (nouvelles règles) et tests unitaires de l'utilitaire complété.
- arc42 §8.5, §8.7.

### Exclu

- Alignement des six boucles planifiées sur la règle « isoler puis relancer » (capture de l'erreur imprévue par unité, test de la règle 6) : changement `isoler-erreurs-taches-planifiees` (AUD-QUA-25). Ici, leurs captures passent seulement d'`IllegalStateException` à `ErreurBase`.
- Report d'un signal en erreur dans la file d'enrichissement : changement `debloquer-file-enrichissement` (AUD-QUA-24).
- Toute migration Flyway : aucune (le schéma ne change pas).
- Adoption d'une bibliothèque d'accès (Jdbi) : écartée par ADR-0037.
- Garder `IllegalStateException` pour parent d'`ErreurBase` (option A) : écarté [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- Nouvel ADR ou précision d'ADR-0037 pour la convention de capture : écartés [DÉCISION — porteur du projet, 2026-11-29, Q-2].

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Porteur du projet | A tranché Q-1 et Q-2 le 2026-11-29 | [DÉCISION] |
| Exploitant de la plateforme | Voit en échec visible (§8.6) une tâche qu'interrompt une erreur de programmation, au lieu d'un « échec de panne » absorbé | [PROPOSITION] |
| Développeur du serveur | N'écrit plus de squelette JDBC ; une règle d'architecture refuse un nouveau site | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| 153 `prepareStatement` hors noyau (31 fichiers), 80 `catch (SQLException` hors noyau | [EXISTANT] | `grep -rn prepareStatement argos-server/src/main/java` (157, dont 4 dans `io/argos/commun`) ; `grep -rn "catch (SQLException"` (87, dont 7 dans le noyau), relancés le 2026-11-29 |
| 65 traductions en `IllegalStateException`, 5 en `ErreurBase` | [EXISTANT] | `grep -rn -A1 "catch (SQLException" … \| grep "throw new"`, relancé le 2026-11-29 |
| 44 `catch (IllegalStateException`, dont 9 avec `QuarkusTransactionException` ; 2 `catch (ErreurBase` | [EXISTANT] | `grep -rn` le 2026-11-29 ; `signal/opportunite/SourcesProfil.java:96`, `signal/web/SourcesWeb.java:132` |
| `ErreurBase extends IllegalStateException` (avant ce changement) | [EXISTANT] | `argos-server/src/main/java/io/argos/commun/ErreurBase.java:4` |
| `IllegalStateException` étrangères à la base traitées en panne | [EXISTANT] | `signal/SignalRecorder.java:246` (sérialisation), `:143` (signal introuvable), `signal/SignalQueries.java:215`, `signal/web/StockActualites.java:256` |
| Copies du convertisseur de date | [EXISTANT] | `catalog/standard/ReferentielEspace.java:369`, `ingestion/SyncStore.java:301`, `inventory/InventoryQueries.java:585`, `releaseradar/CyclesDeVie.java:170` |
| SQLSTATE recopié | [EXISTANT] | `catalog/standard/ReferentielEspace.java:274`, `inventory/ProjectDirectory.java:77,167,170`, `signal/opportunite/SourcesProfil.java:58`, `signal/web/SourcesWeb.java:58`, `workspace/subscription/SubscriptionService.java:98`, `workspace/vue/VuesEnregistrees.java:118` |
| Écriture par lot hors utilitaire | [EXISTANT] | `aigateway/QuotasIa.java:136`, `catalog/dictionnaire/DictionnaireMetier.java:183,224`, `projectintel/ActiviteStore.java:76,98` |
| Une seule traduction de `SQLException`, SQL explicite, adoption progressive | [EXIGENCE] | ADR-0037 (Accepté), « Décision », critère 4 |
| « Une erreur imprévue n'est jamais absorbée » ; règle 6 | [DÉCISION] | `/docs/architecture/arc42/08-concepts-transverses.md` §8.5, décision du porteur du 2026-11-24 |
| Migration et capture d'`ErreurBase` | [PROPOSITION] | actions d'AUD-QUA-06 et AUD-QUA-26 |
| `ErreurBase` dérivée de `RuntimeException` ; convention consignée dans arc42 §8.5 seul | [DÉCISION] | porteur du projet, 2026-11-29, Q-1 et Q-2 |

## Écarts constatés

- Comptes légèrement différents de l'audit (80 et non 79 `catch (SQLException` hors noyau ; 65 et non 64 traductions en `IllegalStateException`) : un site ajouté depuis `01fea6d`. La capture `catch (ErreurBase` de `SourcesProfil` est à la ligne 96 (audit : 118). Les autres preuves tiennent.
- arc42 §8.7 annonce que « les autres modules gardent leur JDBC brut jusqu'à leurs changements propres » : ce changement est ce changement propre ; la phrase devient fausse après lui.
- arc42 §8.5 règle 1 parle de « panne d'accès aux données journalisée » sans dire à quel type elle se reconnaît.

## Impact

- **Composants** (arc42 §5) : commun (utilitaire complété), workspace, inventory, catalog, project-intel, reg-intel, release-radar, source-ingestion, ai-gateway, impact-engine, vuln-intel, alerting, signal ; module technique `audit`.
- **Contrats d'interface** : aucun (OpenAPI et MCP inchangés, vérifiés par diff de `/q/openapi`).
- **Données et persistance** : aucune migration ; SQL inchangé.
- **Sécurité, confidentialité, droits** : aucun changement ; le contexte RLS reste appliqué par `ContexteBase`.
- **Exploitation et observabilité** : une erreur de programmation de type `IllegalStateException` fait désormais échouer visiblement la tâche (`tache-<identité>` en échec, EXP-15) au lieu d'être comptée comme panne.
- **Documentation durable à mettre à jour** : arc42 §8.5 (convention de capture, règle outillée), §8.7 (adoption complète de l'utilitaire) ; aucune fiche de capacité (pas de comportement contractuel).
- **ADR** : ADR-0037 (Accepté) appliqué, non modifié ; la convention « frontière = `ErreurBase` » est consignée dans arc42 §8.5 seul, sans nouvel ADR [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D5].

## Conception requise

complète — changement transverse (onze modules, noyau commun, règles d'architecture) avec un changement de hiérarchie d'exceptions (D2).

## Questions ouvertes

Aucune : Q-1 et Q-2 sont tranchées par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | `ErreurBase` garde-t-elle `IllegalStateException` pour parent (option A, compatible) ou dérive-t-elle directement de `RuntimeException` (option B, une capture d'`IllegalStateException` oubliée ne reconnaît plus la panne) ? design.md, D2. | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D2] : option B, `ErreurBase extends RuntimeException` ; option A écartée. Les captures d'`IllegalStateException` qui reconnaissent la panne sont resserrées sur `ErreurBase` avant le changement de parent ou dans la même étape ; chaque étape garde la suite verte (tâches 3.2 puis 3.3) | porteur du projet |
| Q-2 | Où consigner la convention « la panne d'accès aux données se reconnaît à `ErreurBase` » : arc42 §8.5 seul, précision d'ADR-0037 (Accepté, nouvelle acceptation requise) ou nouvel ADR Proposé ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D5] : arc42 §8.5 seul ; nouvel ADR et précision d'ADR-0037 écartés (tâche 3.4) | porteur du projet |
