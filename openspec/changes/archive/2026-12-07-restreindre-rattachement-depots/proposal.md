# Proposition : Restreindre les dépôts rattachables aux propriétaires admis par l'exploitant

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Tout compte authentifié peut créer un espace dont il devient administrateur, y créer un projet et lui rattacher n'importe quel dépôt GitHub ou GitLab dont l'identifiant a la bonne forme. L'import d'inventaire et la collecte d'activité lisent ensuite ce dépôt avec les jetons du serveur (`ARGOS_GITHUB_TOKEN`, `ARGOS_GITLAB_TOKEN`). Dès que ces jetons voient des dépôts privés, un utilisateur invité, ou tout inscrit sur un service ouvert, lit les manifestes, la SBOM, les jalons, les versions et les volumes d'activité de dépôts auxquels il n'a aucun droit, et sonde leur existence par les échecs d'import : c'est une délégation confuse du jeton du serveur [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-SEC-34, sévérité Élevée, preuves relues le 2026-11-29]. Le sprint 1 de l'audit pose le critère de sortie : un dépôt n'est rattaché que pour un propriétaire GitHub/GitLab inscrit sur une liste blanche réglée par l'administrateur, vérifié par un test qui tente un dépôt hors liste [PROPOSITION — `/docs/audit/2026-11-28/sprints.md`, « Sprint 1 »].

## What Changes — Changements

- Les propriétaires admis (compte ou organisation GitHub, groupe GitLab) sont réglés par l'exploitant, forge par forge, par une variable d'environnement lue au démarrage du serveur (`ARGOS_GITHUB_PROPRIETAIRES_ADMIS`, `ARGOS_GITLAB_PROPRIETAIRES_ADMIS`) [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1].
- La liste s'applique à une forge pour laquelle le serveur détient un jeton ; une forge sans jeton configuré, lue sans authentification, en est exemptée ; avec un jeton, une liste vide refuse tout dépôt de cette forge [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D4].
- Un dépôt ne peut être rattaché à un projet, à la création du projet ou ensuite, que si son propriétaire figure parmi les propriétaires admis de sa forge. Hors liste : 400 `DONNEE_INVALIDE`, attribut `depot`, rien n'est enregistré et la forge ne reçoit aucune requête (INV-15).
- Un dépôt déjà rattaché dont le propriétaire n'est pas admis reste rattaché mais n'est plus lu : l'import planifié ou relancé le marque `REJECTED`, motif « propriétaire non admis » visible dans les échecs d'import, sans requête vers la forge ; aucun détachement automatique [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D2] (INV-15).
- La collecte d'activité, planifiée ou immédiate, ne lit pas un dépôt dont le propriétaire n'est pas admis ; la collecte immédiate rend l'issue `NON_ADMIS` et conserve les indicateurs existants (PIN-07).
- La même liste s'applique aux demandes d'évolution de la veille réglementaire : l'état d'un ticket ou d'une demande de fusion n'est pas lu, et l'association est refusée, si le propriétaire de son dépôt n'est pas admis [DÉCISION — porteur du projet, 2026-11-29, Q-4 ; design.md, D5] (REG-10).
- **BREAKING** (exploitation) : après mise à jour, un déploiement doté d'un jeton de forge doit renseigner la liste des propriétaires admis de cette forge, faute de quoi aucun dépôt de cette forge n'est plus rattaché ni lu, et aucune demande d'évolution de cette forge n'est plus associée [DÉCISION — porteur du projet, 2026-11-29, Q-2].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable : les comportements complètent des capacités existantes.

### Modified Capabilities — Capacités modifiées

- `inventaire-sbom` : ajout d'INV-15, rattachement et lecture limités aux propriétaires admis.
- `activite-projets` : ajout de PIN-07, collecte d'activité limitée aux propriétaires admis.
- `veille-reglementaire` : ajout de REG-10, demande d'évolution lue et associée pour les seuls propriétaires admis.

## Périmètre

### Inclus

- Contrôle du propriétaire au rattachement (`POST /api/v1/projects`, `POST /api/v1/projects/{projectId}/repositories`), à l'import planifié, à la relance d'import, à la collecte d'activité planifiée ou immédiate et à l'association d'une demande d'évolution (`POST /api/v1/reglementaire/fiches/{id}/demande-evolution`, `scm/DemandesEvolution`).
- Réglage des propriétaires admis par forge, sa documentation dans `.env.example`, `compose.yaml` et le guide de déploiement, et son contrôle de parité par `scripts/verifier-configuration.mjs`.

### Exclu

- La création d'espace par tout compte (`EspacesResource.creer`) : comportement voulu par l'ouverture à tous les publics [DÉCISION — ADR-0025, cité par `openspec/config.yaml`]. Le risque vient du jeton, pas de l'espace.
- Les plafonds du nombre de projets et de dépôts par espace : écartés pour l'instant [DÉCISION — porteur du projet, 2026-11-29, Q-5 de `borner-imports-inventaire`].
- Une liste gérée par l'administrateur plateforme dans l'IHM, et le rattachement réservé à l'administrateur plateforme : options écartées [DÉCISION — porteur du projet, 2026-11-29, Q-1]. Aucune migration : le numéro `V29` réservé pour ce changement est rendu.
- Le détachement automatique des dépôts déjà rattachés hors liste : écarté [DÉCISION — porteur du projet, 2026-11-29, Q-3].

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Exploitant de la plateforme | Règle les propriétaires admis pour chaque forge dont il fournit un jeton | [PROPOSITION] |
| Administrateur d'un espace | Rattache un dépôt ; reçoit un refus explicite hors liste | [PROPOSITION] |
| Utilisateur invité ou inscrit | Ne peut plus lire par le serveur un dépôt privé auquel il n'a pas droit | [PROPOSITION] |
| Expert d'une fiche réglementaire | Associe une demande d'évolution ; reçoit un refus explicite hors liste | [PROPOSITION] |
| Porteur du projet | A tranché Q-1 à Q-4 le 2026-11-29 | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Tout compte crée un espace dont il devient administrateur | [EXISTANT] | `argos-server/src/main/java/io/argos/api/EspacesResource.java:71-72` |
| Création de projet et rattachement réservés au seul administrateur de l'espace | [EXISTANT] | `api/ProjectResource.java:108-109` (`creer`) et `:128-129` (`rattacher`) ; INV-12 |
| Seule la forme de l'identifiant est validée, aucune liste de propriétaires | [EXISTANT] | `api/SaisieProjet.java:77-93`, `scm/RepositoryRef.java:15-20` |
| Jeton du serveur envoyé pour lire fichiers et SBOM | [EXISTANT] | `scm/RepositoryFiles.java:110-121` ; `application.properties:108-109` |
| Jeton du serveur envoyé pour lire l'activité | [EXISTANT] | `scm/RepositoryActivity.java:35-49` (mêmes forges et jetons) ; `api/ActiviteResource.java:123-130` |
| Import planifié de tous les dépôts rattachés | [EXISTANT] | `compose.yaml:219` (`ARGOS_INVENTORY_IMPORT_CRON`) ; INV-07 |
| Accès commun aux forges, point unique du choix du jeton | [EXISTANT] | `scm/AccesForges.java`, `scm/ParametresForges.java` |
| Jeton en lecture seule exigé | [EXIGENCE] | PIN-05 (`/openspec/specs/activite-projets/spec.md`) |
| Restreindre par liste blanche configurée, ou rattachement réservé à l'administrateur plateforme, ou jeton réservé aux dépôts déclarés par l'exploitant | [PROPOSITION] | `/docs/audit/2026-11-28/findings.md`, AUD-SEC-34 (action) |
| Demande d'évolution : forge interrogée avec le jeton du serveur (`githubToken`, `gitlabToken`) après les contrôles de REG-09 | [EXISTANT] | `scm/DemandesEvolution.java` (`etat`) ; `regintel/ExpertiseFiches.java` (`associerDemande`, `controlerAvantForge`) ; REG-09 |
| Liste réglée par configuration de l'exploitant ; forge sans jeton exemptée, liste vide avec jeton refusant tout ; dépôts hors liste conservés non lus ; liste appliquée aux demandes d'évolution | [DÉCISION] | porteur du projet, 2026-11-29, Q-1 à Q-4 |

## Écarts constatés

- Les numéros de ligne cités par l'audit ont glissé de quelques lignes (`SaisieProjet.java:85-90` → `:77-93`) ; le comportement décrit tient.
- La fiche `/docs/specifications/inventaire-sbom.md` et INV-12 ne disent rien de la portée des jetons ; le design du changement archivé `2026-11-26-alimenter-inventaire-et-completer-ihm` ne la traite pas (`design.md:142-147`, cité par l'audit).
- Un identifiant GitLab peut être numérique (`scm/RepositoryRef.java`, javadoc) : son propriétaire ne se lit pas dans l'identifiant. Traité par design.md, D3.
- La fiche `/docs/specifications/veille-reglementaire.md` ne dit rien de la portée du jeton qui lit l'état d'une demande d'évolution (lignes 54, 68) ; AUD-SEC-34 ne cite pas ce chemin, qui envoie pourtant le même jeton.

## Impact

- **Composants** (arc42 §5) : scm-connector (contrôle avant toute requête), inventory, project-intel, reg-intel (demandes d'évolution), API & Security.
- **Contrats d'interface** : `POST /api/v1/projects` et `POST /api/v1/projects/{projectId}/repositories` peuvent rendre 400 `DONNEE_INVALIDE` pour un propriétaire non admis ; `POST /api/v1/projects/{projectId}/activite/collecte` ajoute l'issue `NON_ADMIS` ; l'issue d'un dépôt dans la relance d'import ajoute le motif « propriétaire non admis » ; `POST /api/v1/reglementaire/fiches/{id}/demande-evolution` peut rendre 400 `DEMANDE_NON_ADMISE`, attribut `adresse`.
- **Données et persistance** : aucune migration ; le numéro `V29` réservé est rendu [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- **Sécurité, confidentialité, droits** : supprime la délégation confuse du jeton du serveur.
- **Exploitation et observabilité** : une variable par forge, lue au démarrage ; avertissement au démarrage pour une forge dotée d'un jeton sans propriétaire admis ; refus journalisés sans le jeton.
- **Documentation durable à mettre à jour** : fiches `inventaire-sbom`, `activite-projets` et `veille-reglementaire`, arc42 §5 (scm-connector), §8.3, guide `/docs/deploiement/synology-et-pc.md`, `.env.example`, `compose.yaml`.
- **ADR** : décision candidate à un ADR (portée des jetons de forge du serveur), au statut Proposé seulement si le porteur le demande (design.md, D1).

## Conception requise

Complète : sécurité, choix entre options de l'audit, comportement sur les dépôts déjà rattachés et sur les demandes d'évolution.

## Questions ouvertes

Aucune : Q-1 à Q-4 sont tranchées par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | La liste des propriétaires admis est-elle réglée par configuration de l'exploitant, gérée par l'administrateur plateforme dans l'IHM (table, migration V29), ou le rattachement est-il réservé à l'administrateur plateforme ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] : configuration de l'exploitant, une variable d'environnement par forge lue au démarrage, ajoutée à `compose.yaml` et `.env.example` et contrôlée par `scripts/verifier-configuration.mjs` ; aucune migration, `V29` rendue ; table gérée dans l'IHM et rattachement réservé à l'administrateur plateforme écartés | porteur du projet |
| Q-2 | Une forge sans jeton configuré est-elle exemptée de la liste, et une liste vide avec un jeton refuse-t-elle tout dépôt de cette forge ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D4] : oui pour les deux ; rupture d'exploitation (**BREAKING**) confirmée | porteur du projet |
| Q-3 | Un dépôt déjà rattaché hors liste reste-t-il rattaché mais non lu, ou est-il détaché automatiquement ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D2] : il reste rattaché et n'est plus lu, état `REJECTED` avec motif visible ; pas de détachement automatique | porteur du projet |
| Q-4 | La même liste s'applique-t-elle aux demandes d'évolution de la veille réglementaire, qui lisent l'état d'un ticket avec le jeton du serveur ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-4 ; design.md, D5] : oui, dans ce changement (REG-10) | porteur du projet |
