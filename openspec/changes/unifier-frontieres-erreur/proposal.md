# Proposition : Classer les pannes aux frontières écrites à la main et journaliser chaque pile une seule fois hors du planificateur

## Why — Pourquoi

L'audit du 2026-12-05 relève deux défauts de la règle des frontières d'erreur (arc42 §8.5) [EXISTANT — `/docs/audit/2026-12-05/README.md`, AUD-QUA-33 et AUD-QUA-34] :

- AUD-QUA-33 : trois boucles écrivent leur frontière à la main (`catch (RuntimeException)` puis `retenir`) sans capture préalable de la panne d'accès aux données ; une panne de base y est journalisée « erreur imprévue » et relancée au planificateur, contrairement à EXP-24-S4 (« Panne d'accès aux données inchangée »).
- AUD-QUA-34 : deux chemins sans appelant journalisent une seconde fois une pile déjà journalisée (synchronisation lancée par l'exploitant, observateur asynchrone), et le chargement du catalogue des profils perd la cause d'une erreur de lecture.

EXP-25 n'exige la journalisation unique que pour une exécution planifiée ; les traitements de fond et les observateurs asynchrones n'ont pas d'exigence équivalente, alors que le sprint 2 de l'audit demande que « les frontières d'erreur suivent la règle décidée » [EXIGENCE — `/docs/audit/2026-12-05/sprints.md`, « Sprint 2 »].

## What Changes — Changements

- La collecte réglementaire (jour collecté), la collecte de la veille web (source) et la collecte du profil artiste (source) traitent la panne d'accès aux données comme une panne prévue : journalisée avec sa cause, unité comptée en échec, unités suivantes traitées, exécution sans échec si aucune erreur imprévue n'est survenue (EXP-24-S4, inchangé) [PROPOSITION — action d'AUD-QUA-33].
- La synchronisation lancée par l'exploitant et les observateurs asynchrones journalisent chaque pile une seule fois, erreurs supprimées comprises ; l'échec porte alors le traitement ou l'événement et le type de l'erreur, sans pile (ajout d'EXP-28) [PROPOSITION — action d'AUD-QUA-34].
- Le refus d'un manifeste de profil illisible au démarrage garde l'erreur de lecture comme cause [PROPOSITION — action d'AUD-QUA-34 ; règle « pile et causes » d'arc42 §8.5].
- Un test de panne par boucle citée, un test de journalisation unique par chemin sans appelant [PROPOSITION — actions d'AUD-QUA-33 et AUD-QUA-34].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — les comportements complètent la capacité d'exploitation existante.

### Modified Capabilities — Capacités modifiées

- `exploitation-plateforme` : ajout d'EXP-28 (erreur d'un traitement de fond ou d'un observateur asynchrone journalisée une seule fois avec sa pile). EXP-24 et EXP-25 inchangées : AUD-QUA-33 est un écart du code à EXP-24-S4.

## Périmètre

### Inclus

- `CollecteReglementaire.collecterJourIsole`, `CollecteWeb.collecterOuReporter`, `CollecteOpportunites.collecterOuMarquer` : frontière par `ErreursImprevues.isoler…`, test de panne pour chacune.
- `LancementSynchronisation.poursuivre` et `PublicationAsynchrone.publier` : journalisation unique, exceptions supprimées et `CompletionException` comprises ; test sur le modèle de `JournauxJsonTest#exp25S2ErreurSansFrontiereJournaliseeUneSeuleFois`.
- `CatalogueProfils` : `IOException` gardée en cause de `ManifesteInvalideException`, test.
- Mise à jour d'arc42 §8.5 et §8.6, de la fiche `exploitation-plateforme`.

### Exclu

- Boucles manuelles qui classent déjà correctement grâce à une capture préalable de la panne (`alerting/EnvoiAlertes`, `impact/SuggestionsRadar`, `projectintel/CollecteActivite`, `CollecteReglementaire.preparerFiches`, `inventory/ImportPlanifie`, `signal/SynchronisationPlanifiee`) : leur passage à `isoler…` ne change aucun comportement ; refactoring séparé (skill `refactorer`), pour ne pas mêler refactoring et changement de comportement [EXISTANT — constat AUD-QUA-33, « autres catch + retenir manuels relus »].
- `PreparationFiches:122` et `CyclesDeVie:71`, non relus par l'audit : à relire dans la tâche 1.1 ; s'ils classent mal la panne, ils entrent dans ce changement, sinon dans le refactoring.
- Purge de conservation : changement `fiabiliser-purges-conservation`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Exploitant de la plateforme | Lit une panne de base comme une panne, sans tâche en échec ; ne voit chaque pile qu'une fois | [PROPOSITION] |
| Mainteneur | Diagnostique un manifeste illisible par sa cause | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Frontière manuelle sans capture de la panne, collecte réglementaire | [EXISTANT] | `argos-server/src/main/java/io/argos/regintel/CollecteReglementaire.java:209-217` ; `collecterJour` ne capture que `SourceException` (`:241`) |
| Idem, veille web | [EXISTANT] | `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java:146-156` (audit : `:128-136`) |
| Idem, profil artiste | [EXISTANT] | `argos-server/src/main/java/io/argos/signal/opportunite/CollecteOpportunites.java:136-144` (audit : `:127-135`) |
| Panne d'accès aux données : unité en échec, suivantes traitées, exécution sans échec | [EXIGENCE] | EXP-24-S4 (`/openspec/specs/exploitation-plateforme/spec.md`) |
| Pile journalisée par `SourceSynchronizer` puis de nouveau par `LancementSynchronisation` | [EXISTANT] | `argos-server/src/main/java/io/argos/ingestion/SourceSynchronizer.java:134-135` ; `ingestion/LancementSynchronisation.java:47-49` |
| Pile journalisée par la frontière d'`EnvoiAlertes`, relancée via `RappelsRadar`, puis de nouveau par `PublicationAsynchrone` | [EXISTANT] | `alerting/EnvoiAlertes.java:154-156`, `:138` ; `alerting/RappelsRadar.java:184` ; `execution/PublicationAsynchrone.java:39-42` |
| `relancer` attache les erreurs suivantes en erreurs supprimées et marque la première journalisée | [EXISTANT] | `observabilite/ErreursImprevues.java:133-141` |
| `IOException` réduite à son message | [EXISTANT] | `catalog/profil/CatalogueProfils.java:96-97` ; `catalog/profil/ManifesteInvalideException.java:12-15` (aucun constructeur avec cause) |
| Journalisation unique pour une exécution planifiée | [EXIGENCE] | EXP-25 (`/openspec/specs/exploitation-plateforme/spec.md`) |
| Observateur asynchrone et tâche de fond : erreur journalisée avec sa cause et comptée | [EXIGENCE] | arc42 §8.5, « Frontières d'erreur », règle 3 |
| Critère de sortie du sprint 2 | [EXIGENCE] | `/docs/audit/2026-12-05/sprints.md`, « Sprint 2 » |

## Écarts constatés

- Code contre EXP-24-S4 sur les trois boucles citées (AUD-QUA-33) ; la spécification est conservée, le code corrigé.
- Preuves de l'audit déplacées au HEAD 8ec6271 : `CollecteWeb.java` (frontière aux lignes 146-156, citée 128-136) et `CollecteOpportunites.java` (136-144, citée 127-135) ; les autres lignes citées sont inchangées. Dans `CollecteWeb`, la frontière capture déjà `AnalysesOccupees` avant `RuntimeException`.
- EXP-25 ne couvre pas les chemins sans planificateur alors qu'arc42 §8.5 règle 3 les traite ; EXP-28 comble ce manque sans modifier EXP-25.

## Impact

- **Composants** (noms de arc42 §5) : regulatory-intelligence (`regintel`), signal (`signal.web`, `signal.opportunite`), source-ingestion, `execution`, observabilité, catalogue des profils (`catalog`).
- **Contrats d'interface** : aucun ; les événements CDI et leur ordre ne changent pas.
- **Données et persistance** : aucune ; l'état d'une source ou d'un jour en panne reste celui écrit aujourd'hui.
- **Sécurité, confidentialité, droits** : aucun effet.
- **Exploitation et observabilité** : une panne de base ne fait plus échouer l'exécution planifiée de ces trois tâches ; un seul événement de pile par erreur sur les chemins sans appelant ; métriques `argos_traitements_fond_echecs_total` et `argos_evenements_asynchrones_echecs_total` inchangées.
- **Documentation durable à mettre à jour** : `/docs/specifications/exploitation-plateforme.md` ; arc42 §8.5 (méthodes de frontière, inventaire) et §8.6 (journaux).
- **ADR** : aucun ; la règle est déjà décidée (arc42 §8.5, [DÉCISION] du porteur du projet, 2026-11-24 et 2026-11-29).

## Conception requise

Allégée — application d'une règle existante à des frontières identifiées, sans nouveau composant.

## Questions ouvertes

Aucune : la règle de classement et de journalisation est décidée (arc42 §8.5) ; aucune valeur nouvelle n'est introduite.
