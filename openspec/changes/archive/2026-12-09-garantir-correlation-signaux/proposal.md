# Proposition : garantir la corrélation de chaque signal enregistré ou modifié

## Why — Pourquoi

Un signal de sécurité enregistré ou modifié reste dans la file de corrélation tant qu'il n'a pas été corrélé : la mise en file s'inscrit dans la transaction de l'enregistrement, et un signal qui épuise ses huit tentatives garde sa ligne, marquée « corrélation abandonnée », avec un compteur et un message au niveau erreur [EXISTANT — `CorrelationEngine`, `FileCorrelation`, `TraitementCorrelations` ; `tasks.md`, tâche 5.2 ; AUD-QUA-31, `/docs/audit/2026-12-05/README.md`]. COR-14 exige que chaque signal soit gardé et corrélé « même après un échec ou un redémarrage » [PROPOSITION — `/openspec/specs/correlation-impact/spec.md`, COR-14]. Un avis dont la corrélation est abandonnée ne produit ni impact ni alerte tant qu'il n'est pas modifié ; l'exploitant le repère par la jauge et le compteur. Le porteur du projet a tranché le sort d'un tel signal le 2026-12-05 [DÉCISION — décision du porteur du projet, 2026-12-05].

## What Changes — Changements

- La mise en file de corrélation d'un signal est faite dans la transaction qui enregistre ou modifie le signal : l'un ne peut pas être validé sans l'autre (COR-14 modifiée, scénario S4) [DÉCISION — décision du porteur du projet, 2026-12-05].
- Un signal qui épuise ses tentatives n'est plus retiré de la file : il y reste marqué « corrélation abandonnée », hors des passages, compté et visible de l'exploitant (COR-16) [DÉCISION — décision du porteur du projet, 2026-12-05].
- Une nouvelle demande de corrélation (nouvelle modification du signal) reprend un signal abandonné ou en attente avec un compteur de tentatives remis à zéro (COR-16) [DÉCISION — décision du porteur du projet, 2026-12-05].
- Le report d'un signal en erreur ne s'applique plus à un signal demandé de nouveau pendant son traitement : il reste échu pour le passage suivant (COR-16), dans la file de corrélation et, à l'identique, dans la file d'enrichissement (report et report sans tentative) [DÉCISION — décision du porteur du projet, 2026-12-05 ; défaut voisin d'AUD-QUA-31].
- Métriques : la jauge de la file de corrélation gagne l'état `abandonnes` ; un compteur des abandons est ajouté.
- Migration Flyway additive `V36__correlation_abandonnee.sql` pour l'état « abandonnée » de `correlation_attente` (tâche 1.1, ADR-0032).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — le comportement complète la capacité `correlation-impact`.

### Modified Capabilities — Capacités modifiées

- `correlation-impact` : COR-14 modifiée (scénario S4 : enregistrement et mise en file indissociables) ; ajout de COR-16 (corrélation abandonnée signalée et reprise).

## Périmètre

### Inclus

- Observateur de `SignalChanged` côté `impact-engine` exécuté dans la transaction de l'enregistrement.
- État « corrélation abandonnée » dans `correlation_attente`, reprise à une nouvelle demande, remise à zéro des tentatives.
- Garde par date de demande du report, dans `correlation_attente` et `enrichissement_attente`.
- Compteur des abandons, état `abandonnes` de la jauge, journal ; tests ; fiche `correlation-impact`, arc42 §6 et §8, liste fermée des observateurs synchrones.

### Exclu

- Rattrapage périodique de la corrélation : l'option est écartée par la décision de mise en file transactionnelle [DÉCISION — décision du porteur du projet, 2026-12-05].
- Mise en file d'enrichissement (`Enricher`, observateur `AFTER_SUCCESS`) : elle dispose déjà d'un rattrapage (`vulnintel-rattrapage`) [EXISTANT — `argos-server/src/main/resources/application.properties:108`].
- Écran d'exploitation dédié aux signaux abandonnés, contrôle de santé dégradé et ligne sur la page « État » : les métriques (`/q/metrics`) et le journal suffisent [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].
- Remise à zéro des tentatives d'un signal non abandonné de la file d'enrichissement : la remise à zéro à une nouvelle demande ne concerne que la file de corrélation ; COL-15 est inchangée [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-2].
- Recorrélation d'un projet après import (`InventoryReplaced`) : elle n'emprunte pas la file (COR-13) [EXISTANT — `/docs/specifications/correlation-impact.md`].

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Exploitant de la plateforme (administrateur plateforme) | Voit le nombre de signaux à corrélation abandonnée et le compte des abandons (`/q/metrics`, réservé à l'administrateur plateforme) | [DÉCISION — porteur, 2026-12-05] |
| Membre d'un espace | Reçoit les impacts et alertes d'un avis dont la corrélation a d'abord échoué, dès que la panne cesse | [EXIGENCE — COR-14] |
| Source d'avis (synchronisation) | Voit l'enregistrement d'un avis échouer si la mise en file échoue, et le reprend selon ses règles de reprise | [PROPOSITION] |
| Porteur du projet | A tranché AUD-QUA-31, la visibilité par métriques et journal (Q-1) et la portée de la remise à zéro (Q-2) le 2026-12-05 | [DÉCISION — décision du porteur du projet, 2026-12-05] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Mise en file dans la transaction de l'enregistrement, sans capture de l'erreur | [EXISTANT] | `argos-server/src/main/java/io/argos/impact/CorrelationEngine.java` (`onSignalChanged`, `@Observes SignalChanged` synchrone) |
| Abandon à la huitième tentative : ligne gardée et marquée, journal au niveau erreur, compteur | [EXISTANT] | `argos-server/src/main/java/io/argos/impact/TraitementCorrelations.java` (`reporterErreur`, `abandonner`) |
| Jauge `argos_correlation_file` à trois états (`echus`, `reportes`, `abandonnes`) et compteur `argos_correlation_abandons_total` | [EXISTANT] | `TraitementCorrelations.java` (`JAUGE_FILE`, `COMPTEUR_ABANDONS`) ; `/docs/architecture/arc42/08-concepts-transverses.md` (tableau des métriques) |
| Nouvelle demande : tentatives et abandon remis à zéro | [EXISTANT] | `argos-server/src/main/java/io/argos/impact/FileCorrelation.java` (`demander`) |
| Report et abandon gardés par date de demande | [EXISTANT] | `argos-server/src/main/java/io/argos/signal/FileAttente.java` (`reporter`, `abandonner`) ; `argos-server/src/main/java/io/argos/vulnintel/FileEnrichissement.java` (`reporter`, `differer`) |
| Abandon marqué et repris, tentatives remises à zéro, dans la file d'enrichissement | [EXISTANT] | `FileEnrichissement.java` (`abandonner`, `demander`) ; COL-15-S4 (`/openspec/specs/collecte-avis-securite/spec.md`) |
| Table `correlation_attente` avec la colonne `abandonne_le` et un index partiel d'échéance des lignes non abandonnées | [EXISTANT] | `argos-server/src/main/resources/db/migration/V36__correlation_abandonnee.sql` |
| Signal gardé et corrélé même après un échec ou un redémarrage | [PROPOSITION] | COR-14 (`/openspec/specs/correlation-impact/spec.md`) ; invariant INV-5 de `/openspec/changes/archive/2026-12-02-debloquer-file-enrichissement/design.md` |
| Observateur synchrone : travail court et local dont l'émetteur a besoin, liste fermée vérifiée par un test | [EXIGENCE] | ADR-0039 (Accepté), décision 3 ; `argos-server/src/test/java/io/argos/architecture/ObservateursEvenementsTest.java` |
| Mise en file dans la transaction du signal ; abandon marqué « corrélation abandonnée », compté, visible de l'exploitant, repris à nouvelle demande ; report gardé par date de demande dans les deux files ; tentatives remises à zéro à une nouvelle demande | [DÉCISION] | décision du porteur du projet, 2026-12-05 |
| Un numéro de migration par changement, réservé avant développement | [EXIGENCE] | ADR-0032 (Accepté) |

## Écarts constatés

- Les preuves d'AUD-QUA-31 tiennent à HEAD 8ec6271, avec un décalage de lignes : l'abandon est à `TraitementCorrelations.java:156-159` (audit : 151-158) ; `FileCorrelation.java:33-44` et `:71-75` sont exacts à une ligne près.
- COR-14 promet une corrélation « même après un échec » ; le code abandonne au huitième échec et supprime la trace. La fiche `correlation-impact` décrit l'abandon « jusqu'à sa prochaine modification » sans le présenter comme un écart à COR-14 (`/docs/specifications/correlation-impact.md`, ligne de COR-14).
- Les deux files divergent : la file d'enrichissement garde un signal abandonné et le reprend à zéro tentative ; la file de corrélation le supprime et garde les tentatives d'un signal demandé de nouveau.
- La javadoc de `FileCorrelation` (« Un signal abandonné quitte la file ») et arc42 §8 (`SignalChanged` → `CorrelationEngine` en `AFTER_SUCCESS`) décrivent l'état actuel, à mettre à jour avec le code.

## Impact

- **Composants** (noms de arc42 §5) : impact-engine (observateur, file, traitement différé) ; vuln-intel (garde du report de la file d'enrichissement) ; signal inchangé (émet toujours `SignalChanged` dans sa transaction).
- **Contrats d'interface** : aucun changement REST, MCP ni OpenAPI ; métriques `argos_correlation_file{etat="abandonnes"}` et compteur des abandons ajoutés.
- **Données et persistance** : colonne d'abandon sur `correlation_attente`, migration additive V36 ; aucune donnée transformée.
- **Sécurité, confidentialité, droits** : aucune donnée nouvelle ; la table reste sans RLS ni donnée personnelle ; les métriques restent réservées à l'administrateur plateforme.
- **Exploitation et observabilité** : nouvel état de jauge, nouveau compteur, journal d'abandon au niveau erreur ; une panne de base pendant la mise en file fait échouer l'enregistrement de l'avis, que la synchronisation reprend.
- **Documentation durable à mettre à jour** : `/docs/specifications/correlation-impact.md` (COR-14, COR-16, diagramme de la corrélation différée) ; `/docs/specifications/collecte-avis-securite.md` (garde du report) ; arc42 §6 (corrélation différée), §8 (styles d'observateurs, métriques, inventaire des migrations, retour arrière) ; `/docs/specifications/README.md` (COR-16).
- **ADR** : ADR-0039 (Accepté) appliqué : l'observateur passe au style synchrone, entrée ajoutée à la liste fermée ; ADR-0032 (Accepté) pour la migration ; aucun nouvel ADR identifié.

## Conception requise

Complète — frontière transactionnelle déplacée entre deux modules, cycle de vie d'une unité de file modifié, migration et métriques.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | « Visible de l'exploitant » : les métriques (`/q/metrics`) et le journal suffisent-ils, ou faut-il aussi un contrôle de santé dégradé ou une ligne sur la page « État » quand des signaux sont abandonnés ? [DÉCISION — décision du porteur du projet, 2026-12-05] : les métriques et le journal suffisent ; ni contrôle de santé dégradé ni ligne sur la page « État ». | tranchée | — |
| Q-2 | La remise à zéro des tentatives à une nouvelle demande s'applique-t-elle aussi à un signal non abandonné de la file d'enrichissement (aujourd'hui seul un signal abandonné y repart à zéro, COL-15-S4) ? [DÉCISION — décision du porteur du projet, 2026-12-05] : non, elle ne concerne que la file de corrélation ; COL-15 est inchangée. | tranchée | — |
