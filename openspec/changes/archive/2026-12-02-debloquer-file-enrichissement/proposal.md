# Proposition : débloquer la file d'enrichissement, régler son débit sur NVD et sortir la corrélation du fil d'ingestion

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

La file d'enrichissement ne reporte pas un signal dont l'enrichissement échoue sur une erreur : il garde son échéance, reste en tête (tri par échéance, lot de 5 toutes les 30 s), sans tentative comptée, et cinq tels signaux bloquent tout l'enrichissement KEV/NVD (AUD-QUA-24). Son débit est fixé à 5 signaux par 30 s, signaux sans CVE compris, premier arrivé premier servi : un amorçage OSV met des jours à s'écouler avant que les avis du jour soient enrichis, et un lot de signaux à plusieurs CVE dépasse la limite NVD visée (AUD-PER-31). La corrélation reste exécutée signal par signal sur le fil de l'ingestion (AUD-PER-02, Partiel) [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-QUA-24, AUD-PER-31, AUD-PER-02 ; preuves relues le 2026-11-29]. Critère de sortie du sprint 3 : un signal en erreur persistante est reporté puis abandonné, testé ; la file ignore les signaux sans CVE, traite les avis récents avant l'arriéré (test d'ordre) et ne dépasse pas 5 requêtes NVD par 30 s sans clé (test du limiteur) ; la corrélation ne s'exécute plus dans le fil d'ingestion [EXIGENCE — `/docs/audit/2026-11-28/sprints.md`, « Sprint 3 »].

## What Changes — Changements

- Un signal dont l'enrichissement échoue sur une erreur (panne d'accès aux données ou erreur imprévue) compte une tentative et est reporté avec les réglages existants (`argos.enrichissement.tentatives-max=8`, `argos.enrichissement.delai-initial=PT5M` doublé à chaque tentative jusqu'à `argos.enrichissement.delai-max=PT6H`), puis abandonné à la huitième tentative ; aucun nouveau réglage ; les autres signaux du passage sont enrichis ; une erreur imprévue fait toujours terminer l'exécution en échec visible (COL-15) [PROPOSITION — action d'AUD-QUA-24 ; réglages : DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1].
- Un signal abandonné reste abandonné (état persistant, colonne `abandonne_le` de la migration V30) : ni le passage ni le rattrapage ne le reprennent ; seule la prochaine modification de l'avis le soumet de nouveau (COL-15-S3, COL-15-S4) [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D2].
- Le débit vers NVD est réglé par requête et non par signal : au plus 5 requêtes par fenêtre glissante de 30 s sans clé d'API, 50 avec clé ; une requête qui dépasserait la limite est différée, sans tentative comptée (COL-16) [PROPOSITION — action d'AUD-PER-31 ; limite publique de NVD].
- Une clé d'API NVD facultative est acceptée : secret de déploiement lu dans la variable d'environnement `ARGOS_NVD_API_KEY` (nom proposé), transmise par `compose.yaml`, déclarée sans valeur dans `.env.example`, contrôlée par `scripts/verifier-configuration.mjs`, jamais journalisée [DÉCISION — porteur du projet, 2026-11-29, Q-5 ; design.md, D7].
- Seuls les signaux porteurs d'un identifiant CVE entrent en file (même condition que le rattrapage) ; les signaux échus sont servis par date de dernière demande (enregistrement ou modification du signal) décroissante, sans part réservée à l'arriéré (COL-17) [PROPOSITION — action d'AUD-PER-31 ; critère « récent » : DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D3].
- La corrélation d'un signal enregistré ou modifié n'est plus exécutée sur le fil de la synchronisation : le signal est placé dans une file persistante de corrélation (table `correlation_attente`, migration V30), traitée toutes les 30 s par une tâche planifiée par lots de `argos.correlation.taille-lot` (500, réglage existant), et reprise après une panne ou un redémarrage (COR-14) [PROPOSITION — action d'AUD-PER-02 ; mécanisme, cadence et lot : DÉCISION — porteur du projet, 2026-11-29, Q-4 ; design.md, D6].
- La profondeur des files est exposée en métrique (`argos_enrichissement_file`, `argos_correlation_file`, étiquette `etat` bornée) [PROPOSITION — action d'AUD-PER-31].
- Migration `V30__files_enrichissement_et_correlation.sql` (nom proposé), utilisée par ce changement : colonne d'abandon `abandonne_le` de `enrichissement_attente` (Q-2) et table de corrélation en attente `correlation_attente` (Q-4) [DÉCISION — porteur du projet, 2026-11-29, Q-2 et Q-4 ; design.md, DC-4].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `collecte-avis-securite` : ajout de COL-15 (signal en erreur reporté puis abandonné), COL-16 (débit vers NVD borné par requête), COL-17 (file réservée aux signaux à CVE, récents d'abord). COL-04 inchangée.
- `correlation-impact` : ajout de COR-14 (corrélation hors du fil de synchronisation, reprise après panne). COR-07 et COR-13 inchangées.

## Périmètre

### Inclus

- `argos-server` : `vulnintel` (`TraitementEnrichissements`, `FileEnrichissement`, `Enricher`, `NvdSource`, `LimiteurNvd`), `impact` (`CorrelationEngine`, nouvelle tâche de corrélation), migration `V30`, configuration `argos.enrichissement.*`, `argos.correlation.*` et clé NVD facultative.
- Déploiement : `compose.yaml` (variable `ARGOS_NVD_API_KEY` transmise au service `argos`), `.env.example` (déclarée sans valeur), `scripts/verifier-configuration.mjs`, guide `/docs/deploiement/synology-et-pc.md`.
- Tests : `EnrichmentTest` (erreur imprévue, panne, abandon, ordre, signaux sans CVE, limiteur), tests de corrélation différée.
- Documentation : fiches `collecte-avis-securite` et `correlation-impact`, arc42 §5.3, §6, §8.4 (tâches), §8.5 (frontières), §8.6 (métriques), D-13 (modèle physique), ADR-0039 (Proposé).

### Exclu

- Application de KEV et CERT-FR (index en cache) à tous les signaux sans attendre NVD, et API EPSS par lot : propositions de l'audit non retenues dans ce changement, qui garde un enrichissement complet par signal ; possible changement ultérieur.
- Réglage du type d'erreur reconnu comme panne (`ErreurBase`) : changement `traduire-erreurs-jdbc-domaine`, prérequis.
- Rafraîchissement du traitement de synchronisation pendant les téléchargements (AUD-PER-32) : hors lot attribué.
- Analyse complémentaire IA de la corrélation : inchangée dans son contenu ; elle suit la corrélation, désormais hors du fil de synchronisation.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur de la veille sécurité | Voit l'exploitation avérée (KEV) et le score NVD d'un avis nouveau sans attendre l'écoulement de l'arriéré | [PROPOSITION] |
| Exploitant de la plateforme | Lit la profondeur des files ; voit un signal abandonné plutôt qu'une file bloquée | [PROPOSITION] |
| NVD (service externe) | Reçoit au plus 5 requêtes par 30 s sans clé, 50 avec clé | [EXIGENCE — limite publique de NVD] |
| Exploitant du déploiement | Renseigne facultativement la clé d'API NVD (`ARGOS_NVD_API_KEY`) comme secret de déploiement | [DÉCISION — porteur du projet, 2026-11-29, Q-5] |
| Porteur du projet | A tranché Q-1 à Q-5 le 2026-11-29 | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Signal en erreur sans report | [EXISTANT] | `vulnintel/TraitementEnrichissements.java:114-130` (`EN_ERREUR` sans `reporter()` ni `terminer()`) ; seul `:121` reporte |
| Tri par échéance, lot | [EXISTANT] | `vulnintel/FileEnrichissement.java:47-53` (`ORDER BY prochain_essai_le, signal_id LIMIT ?`) |
| Cadence, lot, tentatives, délais | [EXISTANT] | `argos-server/src/main/resources/application.properties` (`argos.enrichissement.cadence=30s`, `lot=5`, `tentatives-max=8`, `delai-initial=PT5M`, `delai-max=PT6H`, `rattrapage.cadence=6h`, `rattrapage.lot=500`) |
| Abandon = suppression de la ligne ; rattrapage des signaux à CVE sans enrichissement | [EXISTANT] | `TraitementEnrichissements.java:132-141` ; `FileEnrichissement.java:59-63`, `:78-89` |
| Colonnes `tentatives`, `prochain_essai_le`, `derniere_erreur` | [EXISTANT] | `db/migration/V25__file_enrichissement.sql` |
| Tout signal modifié mis en file, CVE ou non | [EXISTANT] | `vulnintel/Enricher.java:71-78` ; `:86-89` (signal sans CVE : aucun appel, mais une place du lot) |
| Une requête NVD par CVE | [EXISTANT] | `vulnintel/NvdSource.java:31` (`?cveId=`) |
| Limite NVD : 5 requêtes par fenêtre glissante de 30 s sans clé, 50 avec clé | [EXIGENCE] | documentation publique NVD, <https://nvd.nist.gov/developers/start-here> (non relue lors de la rédaction : extraction impossible le 2026-11-29 ; à revérifier, tâche 1.6) ; repris par le commentaire de `application.properties` (« 5 requêtes par 30 s ») et par AUD-PER-02 |
| Corrélation synchrone sur le fil de l'ingestion | [EXISTANT] | `impact/CorrelationEngine.java:82-88` (`@Observes(during = AFTER_SUCCESS) SignalChanged` → `correlate`) |
| Corrélation par lots en nombre fixe d'instructions | [PROPOSITION] | COR-13 (`/openspec/specs/correlation-impact/spec.md`) ; `CorrelationEngine.correlerLot` |
| File persistante pour le travail qui doit survivre au redémarrage ; débit NVD « sans limiteur par jeton » | [PROPOSITION] | ADR-0039 (Proposé), décision 2 et compromis |
| Ordre « récents d'abord » : date de dernière demande décroissante, sans part réservée | [DÉCISION] | porteur du projet, 2026-11-29, Q-3 ; critère de sortie du sprint 3 |
| Corrélation différée par file persistante, tâche toutes les 30 s, lots de `argos.correlation.taille-lot` | [DÉCISION] | porteur du projet, 2026-11-29, Q-4 |
| Réglages existants pour le report d'un signal en erreur ; abandon persistant ; clé NVD facultative | [DÉCISION] | porteur du projet, 2026-11-29, Q-1, Q-2, Q-5 |
| Lot de corrélation existant | [EXISTANT] | `application.properties:111` (`argos.correlation.taille-lot=500`) |

## Écarts constatés

- arc42 §8.5 déclare la frontière « file d'enrichissement » testée par `EnrichmentTest` ; ce test n'a aucun cas d'erreur imprévue ni d'`EN_ERREUR` (`argos-server/src/test/java/io/argos/chain/EnrichmentTest.java`, cinq tests : `col04S1…` à `col04S4…`, rattrapage).
- Le commentaire de `application.properties` présente le lot de 5 signaux par 30 s comme le débit NVD sans clé, alors qu'un signal porte une requête NVD par CVE.
- Un signal abandonné après huit tentatives est replacé en file par le rattrapage suivant s'il n'a aucun enrichissement (`FileEnrichissement.rattraper`) : l'abandon n'est pas définitif aujourd'hui, contrairement à COL-15-S3 [DÉCISION — porteur du projet, 2026-11-29, Q-2].
- ADR-0039 (Proposé) retient « le débit vers NVD est borné par la taille des lots et la cadence de la file, sans limiteur par jeton » : COL-16 le contredit ; l'ADR est à mettre à jour.
- Les preuves de l'audit tiennent (lignes identiques à ±2).

## Impact

- **Dépendance** : après `traduire-erreurs-jdbc-domaine` (la frontière de la file capture alors la panne par `ErreurBase`).
- **Composants** (arc42 §5) : vuln-intel, impact-engine, source-ingestion (ne déclenche plus la corrélation sur son fil), commun (aucun changement attendu).
- **Contrats d'interface** : aucune API ; l'événement `SignalChanged` garde sa forme ; ses observateurs ne font plus que des mises en file.
- **Données et persistance** : migration `V30__files_enrichissement_et_correlation.sql` (nom proposé) : colonne `abandonne_le` de `enrichissement_attente`, table `correlation_attente` [DÉCISION — porteur du projet, 2026-11-29, Q-2, Q-4] ; aucune donnée existante transformée.
- **Sécurité, confidentialité, droits** : tables techniques sans RLS ni donnée personnelle, comme `enrichissement_attente` ; droits d'`argos_technique` par les privilèges par défaut (V22) ; clé d'API NVD facultative traitée en secret de déploiement, jamais journalisée.
- **Exploitation et observabilité** : deux métriques de profondeur de file ; nouvelle tâche planifiée toutes les 30 s (santé `tache-<identité>`, EXP-15) ; impacts et alertes publiés au plus une cadence (30 s) après l'enregistrement, hors arriéré ; variable facultative `ARGOS_NVD_API_KEY`.
- **Documentation durable à mettre à jour** : `/docs/specifications/collecte-avis-securite.md` (COL-15 à COL-17, DF-COL-1), `/docs/specifications/correlation-impact.md` (COR-14, DF-COR-2), arc42 §5.3, §6, §8.4, §8.5, §8.6, §8.7, D-13, guide `/docs/deploiement/synology-et-pc.md` (`ARGOS_NVD_API_KEY`).
- **ADR** : ADR-0039 (Proposé) à mettre à jour (limiteur par requête, file de corrélation) ; la file persistante de corrélation est candidate à y entrer, sans être déclarée acceptée.

## Conception requise

complète — modèle de données (V30), nouveau traitement planifié, limiteur de débit vers un service externe, ordre de service et déplacement de la corrélation hors du fil d'ingestion.

## Questions ouvertes

Aucune : Q-1 à Q-5 sont tranchées par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Un signal en erreur reprend-il les tentatives et délais existants (8 tentatives, 5 min doublés jusqu'à 6 h) ou des valeurs propres ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] : réglages existants `argos.enrichissement.tentatives-max=8`, `argos.enrichissement.delai-initial=PT5M` doublé à chaque tentative jusqu'à `argos.enrichissement.delai-max=PT6H` ; aucun nouveau réglage (COL-15) | porteur du projet |
| Q-2 | Un signal abandonné reste-t-il abandonné (état persistant, V30, repris seulement à sa prochaine modification) ou le rattrapage le replace-t-il en file comme aujourd'hui ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D2] : état persistant (colonne `abandonne_le`, V30) ; repris seulement à la prochaine modification de l'avis ; le rattrapage ne le reprend plus. « Le rattrapage le reprend » écarté (COL-15-S3, COL-15-S4) | porteur du projet |
| Q-3 | « Récent » : date de la dernière demande (enregistrement ou modification du signal), date de publication de l'avis, ou signal porteur d'un impact ? Faut-il réserver une part de chaque passage à l'arriéré ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D3] : date de la dernière demande (enregistrement ou modification du signal), ordre décroissant, sans part réservée à l'arriéré. Écartés : date de publication de l'avis, part réservée (COL-17-S2) | porteur du projet |
| Q-4 | Mécanisme de corrélation différée : file persistante traitée par une tâche planifiée par lots (V30, reprise après redémarrage) ou observateur asynchrone sans persistance (ADR-0039 style 3, file pleine exécutée sur le fil émetteur) ? Cadence et taille de lot de la tâche ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-4 ; design.md, D6] : file persistante `correlation_attente` (V30, même migration que Q-2), traitée par une tâche planifiée toutes les 30 s, lots de `argos.correlation.taille-lot` (existant, 500), reprise après redémarrage. Observateur asynchrone sans persistance écarté (COR-14) | porteur du projet |
| Q-5 | Accepter une clé d'API NVD facultative (secret de déploiement, limite publique portée à 50 requêtes par 30 s) ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-5 ; design.md, D7] : oui ; variable d'environnement de déploiement facultative `ARGOS_NVD_API_KEY` (nom proposé), traitée en secret ; limite de 50 requêtes par 30 s avec clé, 5 sans clé (COL-16) ; `compose.yaml`, `.env.example` et `scripts/verifier-configuration.mjs` mis à jour (tâche 4.5) | porteur du projet |
