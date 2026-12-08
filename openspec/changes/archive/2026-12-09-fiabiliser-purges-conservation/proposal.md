# Proposition : Indexer les clés étrangères des tables purgées et isoler chaque règle de purge

## Why — Pourquoi

Deux constats de l'audit du 2026-12-05 touchent la purge quotidienne de conservation (EXP-17, ADR-0041 Accepté) [EXISTANT — `/docs/audit/2026-12-05/README.md`, AUD-PER-39 et AUD-QUA-32] :

- AUD-PER-39 : la suppression d'un lot de versions d'avis fait vérifier par PostgreSQL la clé étrangère `signal.current_version_id`, qui n'est pas indexée ; chaque version supprimée peut donc parcourir `signal` en entier. La mesure existante donne 3 000 versions supprimées en 7,8 s (`e2e/resultats/performance/premiere-purge-2026-12-01.json`) ; le mécanisme n'est pas confirmé par un plan d'exécution.
- AUD-QUA-32 : une erreur imprévue dans une règle de purge arrête les règles suivantes, conformément à ADR-0041 (« Toute autre erreur remonte au planificateur »), mais contrairement à EXP-17 (« L'échec de la purge d'une table NE DOIT PAS empêcher celle des autres ») et à EXP-24 (unités suivantes traitées sur une erreur imprévue).

Le porteur du projet a tranché la divergence : les règles suivantes s'exécutent quand l'une échoue, chaque règle étant isolée, et un nouvel ADR-0049, accepté le 2026-12-05, remplace ce point d'ADR-0041 [DÉCISION — décision du porteur du projet, 2026-12-05]. Le sprint 2 de l'audit fixe le critère de sortie : « toute clé étrangère vers une table purgée est indexée ; les règles de purge et les frontières d'erreur suivent la règle décidée » [EXIGENCE — `/docs/audit/2026-12-05/sprints.md`, « Sprint 2 »].

## What Changes — Changements

- Migration `V35__index_cles_etrangeres_purgees.sql` : index sur `signal (current_version_id)` et sur toute autre clé étrangère sans index qui référence une table purgée, révélée par le test ci-dessous (EXP-17-S8) [PROPOSITION — action d'AUD-PER-39].
- Test d'architecture : toute clé étrangère dont la table référencée est purgée par une règle de conservation (ou par cascade d'une règle) a un index dont les premières colonnes sont celles de la clé (EXP-17-S8) [PROPOSITION — action d'AUD-PER-39].
- Nouvelle mesure en instruction SQL, sur le même jeu que `premiere-purge-2026-12-01.json`, versée dans `e2e/resultats/performance/cles-etrangeres-purge-2026-12-05.json` ; la purge complète par l'application n'est pas rejouée [PROPOSITION — action d'AUD-PER-39] [DÉCISION — décision du porteur du projet, 2026-12-07, confirmée le 2026-12-08].
- La purge isole chaque règle : une erreur imprévue d'une règle est journalisée une fois avec sa pile, comptée dans la métrique des purges en échec, les règles suivantes s'exécutent, puis l'exécution finit en échec visible (EXP-17 modifiée, scénario S7 ; EXP-24, EXP-25 inchangées) [DÉCISION — décision du porteur du projet, 2026-12-05].
- Rédaction de l'ADR-0049 qui remplace le point « Toute autre erreur remonte au planificateur » d'ADR-0041 ; arc42 §8.5 inscrit la purge dans l'inventaire des frontières d'erreur [DÉCISION — décision du porteur du projet, 2026-12-05].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — les deux comportements complètent la conservation bornée existante.

### Modified Capabilities — Capacités modifiées

- `exploitation-plateforme` : EXP-17 modifiée (scénario S7 : erreur imprévue d'une règle isolée ; scénario S8 : suppression d'un lot sans parcourir les tables qui référencent la table purgée).

## Périmètre

### Inclus

- Migration V35 (index seulement), test d'architecture des index de clés étrangères, nouvelle mesure de la purge.
- Isolation de chaque règle dans la tâche `argos-purge-conservation`, son test de panne, la journalisation unique de la pile (EXP-25).
- Rédaction d'ADR-0049, mise à jour d'ADR-0041 (lien de remplacement partiel), d'arc42 §8.5 (paragraphe conservation et inventaire des frontières), §8.7 (migration V35), §9 (index des décisions), de la fiche `exploitation-plateforme`.

### Exclu

- Acceptation d'ADR-0049 : réservée au porteur, faite le 2026-12-05 [DÉCISION — décision du porteur du projet, 2026-12-05].
- Index de colonnes filtrées par les purges : déjà couverts par V31 et `PlansDesPurgesTest` (EXP-17-S6) [EXISTANT — `argos-server/src/main/resources/db/migration/V31__index_purges_conservation.sql`].
- Cible chiffrée de durée d'un lot de purge : aucune ; la mesure est consignée sans seuil et une cible se fixera sur les premières mesures réelles [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1].
- Autres boucles dont la frontière d'erreur est écrite à la main : changement `unifier-frontieres-erreur`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Exploitant de la plateforme | Voit chaque règle purgée même quand une autre échoue, l'échec compté par règle et la tâche en échec dans son contrôle de santé (EXP-15) | [PROPOSITION] |
| Porteur du projet | A tranché la divergence ADR-0041 / EXP-17 et l'absence de durée cible (Q-1) le 2026-12-05 ; a accepté ADR-0049 le 2026-12-05 | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Clé étrangère `signal_current_version_fk` sans index | [EXISTANT] | `argos-server/src/main/resources/db/migration/V3__collecte_avis_securite.sql:105-106` ; aucun `CREATE INDEX` sur `signal (current_version_id)` dans `db/migration/` (recherche du 2026-12-05) |
| Suppression par lots des versions d'avis | [EXISTANT] | `argos-server/src/main/java/io/argos/signal/ConservationVersionsAvis.java:23-35` |
| `PlansDesPurgesTest` n'explique que la sous-requête de sélection, pas les vérifications de clés étrangères | [EXISTANT] | `argos-server/src/test/java/io/argos/conservation/PlansDesPurgesTest.java` (javadoc, en-tête) |
| Durée mesurée de `versions-avis` : 3 000 lignes en 7,8 s | [EXISTANT] | `e2e/resultats/performance/premiere-purge-2026-12-01.json` (règle `versions-avis`) |
| Liste des tables purgées et de leurs règles | [EXISTANT] | `argos-server/src/test/java/io/argos/architecture/ConservationCompleteTest.java:31-54` |
| Seule `ErreurBase` capturée par règle ; javadoc « Toute autre erreur remonte au planificateur » | [EXISTANT] | `argos-server/src/main/java/io/argos/conservation/PurgesConservation.java:34`, `:93`, `:111` |
| L'échec d'une table n'empêche pas les autres | [EXIGENCE] | EXP-17 (`/openspec/specs/exploitation-plateforme/spec.md`) |
| Unités suivantes traitées sur une erreur imprévue, puis échec visible | [EXIGENCE] | EXP-24, EXP-24-S4 (`/openspec/specs/exploitation-plateforme/spec.md`) |
| Erreur imprévue remontée au planificateur | [EXIGENCE] | ADR-0041 (Accepté), « Décision », 4ᵉ puce |
| Règles suivantes exécutées, ADR-0049 (accepté le 2026-12-05) remplace ce point | [DÉCISION] | décision du porteur du projet, 2026-12-05 |
| Critère de sortie du sprint 2 | [EXIGENCE] | `/docs/audit/2026-12-05/sprints.md`, « Sprint 2 » |

## Écarts constatés

- ADR-0041 (Accepté) et EXP-17 / EXP-24 se contredisent sur l'erreur imprévue d'une règle ; le code suit l'ADR. La décision du porteur du 2026-12-05 donne raison à la spécification ; ADR-0049 portera la révision, ADR-0041 restant inchangé hormis son lien de remplacement.
- arc42 §8.5 (`/docs/architecture/arc42/08-concepts-transverses.md`, paragraphe « Conservation des données journalisées ») reprend la règle d'ADR-0041 et l'inventaire des frontières d'erreur ne cite pas la purge.
- Preuves de l'audit revérifiées au HEAD 8ec6271 : lignes inchangées pour `V3__collecte_avis_securite.sql:105-106`, `ConservationVersionsAvis.java:23-35` et `PurgesConservation.java:34`, `:93`, `:111`.

## Impact

- **Composants** (noms de arc42 §5) : `conservation` (tâche `argos-purge-conservation`), signal (table `signal`, index), observabilité (journalisation unique, `ErreursImprevues`).
- **Contrats d'interface** : aucun.
- **Données et persistance** : migration V35, index seulement ; aucune donnée, aucun droit, aucune politique RLS modifiés.
- **Sécurité, confidentialité, droits** : aucun effet.
- **Exploitation et observabilité** : une règle en erreur imprévue est comptée dans `argos_purges_echecs_total{regle}` ; la tâche finit en échec visible dans son contrôle de santé (EXP-15) au lieu d'arrêter les règles suivantes.
- **Documentation durable à mettre à jour** : `/docs/specifications/exploitation-plateforme.md` ; arc42 §8.5 et §8.7 ; `/docs/architecture/arc42/09-decisions.md` ; `/docs/architecture/adr/README.md` ; modèle physique `/docs/architecture/diagrams/d-13-modele-physique.md` si les index y figurent.
- **ADR** : ADR-0041 (Accepté), point d'erreur remplacé ; ADR-0049 accepté le 2026-12-05 [DÉCISION — décision du porteur du projet, 2026-12-05].

## Conception requise

Allégée — une migration d'index, un test d'architecture et une boucle déjà dotée d'un modèle (`ErreursImprevues`) ; la décision structurante est déjà tranchée par le porteur.

## Questions ouvertes

Aucune : Q-1 est tranchée par le porteur du projet le 2026-12-05.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Faut-il une durée cible d'un lot de purge des versions d'avis (ou de la purge entière) pour juger la nouvelle mesure ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05 ; design.md, « Performance et stratégie de mesure »] : aucune durée cible ; la mesure de la tâche 1.4 est consignée sans seuil ; une cible se fixera sur les premières mesures réelles, hors de ce changement | porteur du projet |
