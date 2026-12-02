# Proposition : isoler les erreurs imprévues des tâches planifiées, les journaliser une fois et garder leur cause

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Six boucles planifiées restent « à aligner » sur la règle des frontières d'erreur d'arc42 §8.5 : elles ne capturent que la panne d'accès aux données, si bien qu'une erreur imprévue sur une unité interrompt tout le passage. Pour la collecte web, la source fautive garde son échéance et repasse en tête à chaque passage, bloquant les suivantes (AUD-QUA-25). Une erreur imprévue déjà journalisée avec sa pile à la frontière l'est une seconde fois par l'intercepteur des tâches (AUD-QUA-28). Deux traductions d'`IOException` perdent la cause de l'erreur d'analyse (AUD-QUA-29) [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-QUA-25, AUD-QUA-28, AUD-QUA-29 ; preuves relues le 2026-11-29]. Critère de sortie du sprint 3 : chaque boucle planifiée a un test d'erreur imprévue (règle 6 d'arc42 §8.5) ; une erreur n'est journalisée qu'une fois avec sa pile et aucune traduction ne perd sa cause [EXIGENCE — `/docs/audit/2026-11-28/sprints.md`, « Sprint 3 »].

## What Changes — Changements

- Les six boucles `RappelsReglementaires`, `RappelsOpportunites`, `ResumesPeriodiques`, `CollecteOpportunites`, `CollecteWeb`, `CollecteReglementaire` appliquent « isoler puis relancer » : l'unité en erreur imprévue est journalisée avec sa cause et comptée en échec, les unités suivantes sont traitées, puis l'exécution se termine en échec visible (EXP-24) [DÉCISION — règle d'arc42 §8.5, porteur, 2026-11-24 ; mise en œuvre PROPOSITION, action d'AUD-QUA-25].
- Une source de veille web en erreur imprévue est marquée en erreur et reportée comme une collecte en échec, au lieu de garder son échéance (EXP-24-S1, EXP-24-S3) [PROPOSITION — action d'AUD-QUA-25].
- Une source du profil artiste en erreur imprévue passe `EN_ERREUR` avec le motif générique « ERREUR_INTERNE : la collecte a été interrompue. », comme une panne d'accès aux données ; elle est reprise à la collecte quotidienne suivante comme après une panne (EXP-24-S5) [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1].
- Une erreur imprévue d'une exécution planifiée est journalisée une seule fois avec sa pile ; l'échec de l'exécution est journalisé avec l'identité de la tâche et le type de l'erreur, sans répéter la pile (EXP-25) [PROPOSITION — action d'AUD-QUA-28].
- Les réponses illisibles d'une forge (`RepositoryActivity`) et d'endoflife.date (`ClientEndoflife`) gardent l'`IOException` pour cause (EXP-13-S3, exigence existante) [PROPOSITION — action d'AUD-QUA-29].
- arc42 §8.5 : les six boucles entrent dans l'inventaire des frontières avec leur test ; la ligne « Frontières à aligner » est retirée ; §8.6 documente la journalisation unique.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `exploitation-plateforme` : ajout d'EXP-24 (erreur imprévue d'une unité isolée dans une tâche planifiée) et d'EXP-25 (erreur d'une exécution planifiée journalisée une seule fois avec sa pile). EXP-13 et EXP-15 sont inchangées : AUD-QUA-29 met le code en conformité avec EXP-13-S3, EXP-15 continue de signaler l'exécution en échec.

## Périmètre

### Inclus

- `argos-server` : les six boucles ci-dessus, `observabilite.IntercepteurTaches`, `observabilite.ErreursImprevues`, `scm.RepositoryActivity`, `releaseradar.ClientEndoflife`.
- Un test d'erreur imprévue par boucle (règle 6), un test de journalisation unique, deux tests de cause conservée.
- arc42 §8.5, §8.6 ; fiche `/docs/specifications/exploitation-plateforme.md`.

### Exclu

- Le type qui reconnaît la panne d'accès aux données (`ErreurBase` au lieu d'`IllegalStateException`) et la migration du JDBC : changement `traduire-erreurs-jdbc-domaine`, prérequis.
- La file d'enrichissement (`TraitementEnrichissements`), déjà frontière conforme, dont le report d'un signal en erreur relève de `debloquer-file-enrichissement`.
- Les cadences et délais de report des sources web et du profil artiste : inchangés (`StockActualites.echec`, `argos.veille-web.*`).
- Toute migration Flyway : aucune.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Exploitant de la plateforme | Voit une exécution en échec (EXP-15) et une seule pile par erreur dans les journaux | [PROPOSITION] |
| Utilisateur de la veille web, du profil artiste, de la veille réglementaire, destinataire des résumés | Continue de recevoir collectes, rappels et résumés quand une autre unité échoue | [PROPOSITION] |
| Porteur du projet | A tranché Q-1 le 2026-11-29 | [DÉCISION] |
| Développeur du serveur | Vérifie V-1 (troisième trace du planificateur Quarkus) en tâche 3.1 | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Six frontières « à aligner » | [EXISTANT] | `/docs/architecture/arc42/08-concepts-transverses.md` §8.5 (ligne « Frontières à aligner ») |
| Captures limitées à la panne | [EXISTANT] | `alerting/RappelsReglementaires.java:94,107` ; `alerting/RappelsOpportunites.java:107,120` ; `alerting/ResumesPeriodiques.java:111` ; `signal/opportunite/CollecteOpportunites.java:141` ; `regintel/CollecteReglementaire.java:260` ; `signal/web/CollecteWeb.java:156-162` |
| Source web fautive gardant son échéance | [EXISTANT] | `signal/web/CollecteWeb.java:103-118` (boucle sur `stock.echues`) ; `signal/web/StockActualites.java:164` (`ORDER BY prochaine_collecte_le, id LIMIT ?`) ; report seulement par `stock.echec` (`CollecteWeb.java:187-198`) |
| Double journalisation | [EXISTANT] | `observabilite/IntercepteurTaches.java:46-48` ; ex. `inventory/ImportPlanifie.java:92-95` |
| Causes perdues | [EXISTANT] | `scm/RepositoryActivity.java:398-399` (`ScmException(…, null)`) ; `releaseradar/ClientEndoflife.java:119-120` |
| Règle « isoler puis relancer », règle 6 | [DÉCISION] | arc42 §8.5, décision du porteur du 2026-11-24 |
| Erreur journalisée avec type, message, pile et causes | [PROPOSITION] | EXP-13-S3 (`/openspec/specs/exploitation-plateforme/spec.md`) |
| Exécution en échec visible par tâche | [PROPOSITION] | EXP-15 ; arc42 §8.6 (« Santé ») |
| Motif `ErreursImprevues`, bilan relancé | [EXISTANT] | `observabilite/ErreursImprevues.java` ; `vulnintel/TraitementEnrichissements.java:83` |
| Source du profil artiste en panne : `EN_ERREUR`, motif « ERREUR_INTERNE : la collecte a été interrompue. » ; toutes les sources du profil collectées chaque jour, sans échéance par source | [EXISTANT] | `signal/opportunite/CollecteOpportunites.java:141-145` ; `SourcesProfil.lister` (`SourcesProfil.java:180-181`) |
| Source du profil artiste en erreur imprévue traitée comme une panne (`EN_ERREUR`, motif générique) | [DÉCISION] | porteur du projet, 2026-11-29, Q-1 |

## Écarts constatés

- AUD-QUA-29 indiquait que `SourceIndisponible(String message)` était le seul constructeur : `ClientEndoflife.java:59` offre désormais `SourceIndisponible(String, Throwable)` (employé ligne 104), mais la ligne 120 ne s'en sert pas ; la cause reste perdue. Les autres preuves tiennent (lignes décalées de 1 à 3 au plus).
- arc42 §8.5 règle 6 (« chaque frontière a un test ») contredit la ligne « Frontières à aligner » du même paragraphe.
- La troisième trace éventuelle du planificateur Quarkus n'est pas vérifiée (AUD-QUA-28, « non vérifié ici ») : point à vérifier V-1, tâche 3.1.
- Les sources du profil artiste n'ont pas d'échéance propre (collecte quotidienne de toutes les sources, `SourcesProfil.java:180-181`) : « reporter » ne s'applique qu'aux sources de veille web ; une source du profil en erreur est reprise le lendemain, comme après une panne.

## Impact

- **Dépendance** : après `traduire-erreurs-jdbc-domaine` (AUD-QUA-25 dépend d'AUD-QUA-26) — les six boucles capturent alors la panne par `ErreurBase` et l'erreur imprévue par `RuntimeException`.
- **Composants** (arc42 §5) : alerting, signal (`signal.web`, `signal.opportunite`), reg-intel, scm-connector, release-radar ; module technique `observabilite`.
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune migration ; une source web ou du profil artiste en erreur imprévue passe `EN_ERREUR` avec le motif générique « ERREUR_INTERNE : la collecte a été interrompue. », comme pour une panne [profil artiste : DÉCISION — porteur du projet, 2026-11-29, Q-1].
- **Sécurité, confidentialité, droits** : le motif enregistré reste générique (« ERREUR_INTERNE »), sans message interne.
- **Exploitation et observabilité** : une pile par erreur ; événement d'échec de tâche sans pile ; contrôles `tache-<identité>` en échec quand une unité échoue.
- **Documentation durable à mettre à jour** : `/docs/specifications/exploitation-plateforme.md` (EXP-24, EXP-25), arc42 §8.5 (inventaire, ligne retirée), §8.6 (journalisation unique).
- **ADR** : aucun nouveau ; applique la décision d'arc42 §8.5 et ADR-0036 (Accepté, pile d'observabilité).

## Conception requise

allégée — six alignements sur un motif existant et un réglage de l'intercepteur ; une seule décision locale (D2, repérage d'une erreur déjà journalisée).

## Questions ouvertes

Aucune : Q-1 est tranchée par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Une source du profil artiste en erreur imprévue doit-elle aussi passer `EN_ERREUR` (comme pour une panne, `CollecteOpportunites.java:141-145`), ou seulement être comptée ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] : `EN_ERREUR` avec le motif générique « ERREUR_INTERNE : la collecte a été interrompue. », comme une panne ; « seulement comptée » écarté (EXP-24-S5, tâche 2.5) | porteur du projet |

Point à vérifier (vérification technique du développeur, pas une question au porteur) :

| ID | Point | Traitement | Responsable |
|---|---|---|---|
| V-1 | Le planificateur Quarkus journalise-t-il à son tour l'erreur relancée par la méthode planifiée (troisième trace) ? | vérifié par un test en tâche 3.1 ; s'il journalise, la parade de design.md (« Observabilité ») est appliquée pour que EXP-25-S1 tienne (une seule pile) | développeur |
