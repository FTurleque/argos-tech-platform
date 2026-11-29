# Proposition : Réserver le détail de santé, chiffrer les sauvegardes et construire l'IHM sans scripts d'installation

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Trois constats d'exploitation restent ouverts au sprint 1 de l'audit du 2026-11-28 [EXISTANT — `/docs/audit/2026-11-28/findings.md`, preuves relues le 2026-11-29] :

- AUD-SEC-36 (Faible) : `/q/health` et `/q/health/*` sont publics sans session ; ils exposent l'état et la date de dernière synchronisation de chaque source, la file d'envoi des alertes, l'état et le nom du fournisseur IA, ainsi que la dernière exécution de chaque tâche planifiée : aide à la reconnaissance et au choix du moment d'une attaque, sans donnée personnelle.
- AUD-SEC-07 (Faible, Partiel) : les sauvegardes sont désormais en 0600 dans un dossier 0700 (EXP-03), mais restent en clair, comptes Keycloak compris ; le risque porte sur les copies hors NAS. Le chiffrement relève de la question Q-2 de `fiabiliser-sauvegarde-et-roles-base`, reprise par Q-1 de ce changement et tranchée le 2026-11-29.
- AUD-DEP-32 (Faible) : le `Dockerfile` installe les dépendances de l'IHM par `npm ci` sans `--ignore-scripts`, alors que la CI et la publication les désactivent ; l'image livrée exécute les scripts d'installation de toute la chaîne de build de l'IHM.

Le critère de sortie du sprint 1 : les contrôles de santé publics ne disent que UP/DOWN, le détail restant réservé à l'administrateur ; `npm ci` du `Dockerfile` tourne avec `--ignore-scripts` ; les sauvegardes sont chiffrées [PROPOSITION — `/docs/audit/2026-11-28/sprints.md`, « Sprint 1 »].

## What Changes — Changements

- Un appelant non authentifié ne reçoit des contrôles de santé que l'état global de vie et de disponibilité ; l'état, les dates et les compteurs des sources, des alertes, de l'IA et des tâches planifiées sont réservés à l'administrateur plateforme (EXP-19).
- **BREAKING** (exploitation) : le contrôle détaillé d'exploitation n'est plus lisible sans jeton ; il est servi sur le port publié à l'administrateur plateforme seul, comme `/q/metrics` [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D1] (EXP-15 modifiée).
- Les archives de sauvegarde sont chiffrées par le script de sauvegarde, avec l'outil age et une clé publique, avant d'être écrites ; la clé privée est gardée hors du NAS et ne sert qu'à restaurer ; la restauration s'arrête sans elle [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D2] (EXP-20).
- Les anciennes archives en clair ne sont pas chiffrées après coup : la rotation (`ARGOS_BACKUP_KEEP`, 14 par défaut) les retire, et la procédure documentée le signale [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D5].
- L'image construit l'IHM sans exécuter les scripts d'installation des paquets npm (outillage, sans exigence ; AUD-DEP-32).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable : les comportements complètent la capacité `exploitation-plateforme`.

### Modified Capabilities — Capacités modifiées

- `exploitation-plateforme` : ajout d'EXP-19 (santé publique sans détail) et d'EXP-20 (sauvegardes chiffrées) ; EXP-15 modifiée (contrôle détaillé réservé à l'administrateur plateforme).

## Périmètre

### Inclus

- Politique d'accès aux chemins de santé, séparation entre état global public et contrôle détaillé réservé.
- Chiffrement des archives par age dans `scripts/sauvegarder-base.sh`, déchiffrement dans `scripts/restaurer-base.sh`, contrôle d'intégrité et rotation adaptés (`scripts/sauvegarde-commun.sh`), exercice `scripts/essai-sauvegarde-restauration.sh`.
- Vérification de la licence de age (BSD-3-Clause, gratuit) et choix de son mode d'installation (image `postgres` ou conteneur dédié).
- `npm ci --ignore-scripts --no-audit --no-fund` dans le `Dockerfile`.

### Exclu

- Chiffrement par Hyper Backup (réglage de DSM) et chiffrement par GnuPG : écartés [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- Interface de gestion sur un port séparé : écartée [DÉCISION — porteur du projet, 2026-11-29, Q-2], en cohérence avec `/q/metrics`, servi sur le port publié à l'administrateur plateforme [DÉCISION — porteur du projet, 2026-11-24, Q-1 d'`instrumenter-observabilite`, fiche `exploitation-plateforme`] (design.md, D1).
- Chiffrement après coup des anciennes archives en clair : écarté [DÉCISION — porteur du projet, 2026-11-29, Q-3].
- Copie hors site et RPO/RTO : hors périmètre (fiche `exploitation-plateforme`, « Exclus »).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Moteur de conteneurs et reverse proxy | Interrogent l'état global de disponibilité sans jeton | [EXISTANT — `Dockerfile` (HEALTHCHECK `/q/health/ready`), `e2e/playwright.config.ts`] |
| Administrateur plateforme | Lit le contrôle détaillé d'exploitation sur le port publié | [PROPOSITION] |
| Exploitant de la plateforme | Configure la clé publique age sur le NAS, garde la clé privée hors du NAS, restaure | [PROPOSITION] |
| Porteur du projet | A tranché Q-1 à Q-3 le 2026-11-29 | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| `/q/health` et `/q/health/*` publics | [EXISTANT] | `argos-server/src/main/resources/application.properties:432` |
| Détail exposé : sources, alertes, IA, tâches | [EXISTANT] | `ingestion/SanteSources.java:70-76`, `alerting/SanteEnvoiAlertes.java:79-82`, `aigateway/SantePasserelleIa.java:30-35`, `observabilite/SanteTaches.java:80-82` |
| `/q/metrics` réservé à la politique `admin-plateforme` | [DÉCISION] | `application.properties:436-437` ; Q-1 d'`instrumenter-observabilite` (porteur, 2026-11-24) ; EXP-14 |
| `/q/health` présenté comme public | [EXISTANT] | `/docs/specifications/exploitation-plateforme.md:87` |
| Contrôle de santé du conteneur et de l'e2e sur `/q/health/ready` | [EXISTANT] | `Dockerfile:65` (HEALTHCHECK) ; `e2e/playwright.config.ts:27`, `:41` ; EXP-09 (changement `completer-configuration-conteneurs`) |
| Contrôle détaillé exigé dans le contrôle de disponibilité | [PROPOSITION] | EXP-15 (`/openspec/specs/exploitation-plateforme/spec.md`) |
| Permissions 0600/0700, archives gzip en clair | [EXISTANT] | `scripts/sauvegarder-base.sh:15`, `:45-46`, `:53-56` ; EXP-03 |
| Chiffrement à décider (Q-2 de `fiabiliser-sauvegarde-et-roles-base`), repris par Q-1 de ce changement | [EXISTANT] | `/docs/specifications/exploitation-plateforme.md:202` ; `openspec/changes/archive/2026-11-24-fiabiliser-sauvegarde-et-roles-base/proposal.md:108` |
| Rotation limitée aux archives `*.sql.gz` | [EXISTANT] | `scripts/sauvegarder-base.sh:71` |
| Chiffrement par le script avec une clé publique age, clé privée hors du NAS ; détail de santé sur le port publié réservé à l'administrateur plateforme ; anciennes archives en clair laissées à la rotation | [DÉCISION] | porteur du projet, 2026-11-29, Q-1 à Q-3 |
| `npm ci` sans `--ignore-scripts` dans l'image, avec dans la CI | [EXISTANT] | `Dockerfile:11` ; `.github/workflows/integration-continue.yml:24`, `:87`, `:112` |
| Build de l'IHM sans scripts réussi | [EXISTANT] | `/docs/audit/2026-11-28/findings.md`, AUD-DEP-32 (rejeu `npm ci --ignore-scripts && npm run build`, rc=0), non rejoué ici |
| Ne garder publics que live et ready sans données ; chiffrer par age, gpg ou Hyper Backup ; `--ignore-scripts` | [PROPOSITION] | AUD-SEC-36, AUD-SEC-07, AUD-DEP-32 (actions) |

## Écarts constatés

- La fiche `exploitation-plateforme` (ligne 87) dit « `/q/health` reste public » : à réviser avec EXP-19.
- EXP-15 place le détail dans « le contrôle de disponibilité » ; le réserver demande de la modifier (delta MODIFIED).
- L'audit cite `SantePasserelleIa.java:33-35` et ne cite pas `SanteTaches` ; ce dernier expose aussi la dernière exécution de chaque tâche et entre dans le périmètre.
- La rotation ne retient que les fichiers `*.sql.gz` (`scripts/sauvegarder-base.sh:71`) : sans adaptation, les archives chiffrées (`*.sql.gz.age`) ne seraient jamais tournées et les anciennes archives en clair, comptées seules, ne seraient jamais retirées ; la décision Q-3 exige une rotation qui compte les deux formats ensemble (design.md, D5).
- Les autres preuves tiennent.

## Impact

- **Composants** (arc42 §5) : API & Security (politique des chemins), observabilité (`observabilite`, `ingestion`, `alerting`, `aigateway` : contrôles de santé), scripts de sauvegarde, `Dockerfile`.
- **Contrats d'interface** : réponses anonymes de `/q/health/live` et `/q/health/ready` sans détail ; contrôle détaillé à une adresse réservée (design.md, Contrats d'interface).
- **Données et persistance** : aucune migration de base ; format des archives de sauvegarde changé (`<base>-<horodatage>.sql.gz.age`).
- **Sécurité, confidentialité, droits** : réduit la reconnaissance ; archives illisibles sans la clé ; surface de la chaîne d'approvisionnement réduite.
- **Exploitation et observabilité** : supervision détaillée authentifiée ; outil age à disposer là où le script chiffre ; clé publique sur le NAS, clé privée hors du NAS ; restauration modifiée.
- **Documentation durable à mettre à jour** : fiche `exploitation-plateforme`, arc42 §7, §8.6, §8.12, guide `/docs/deploiement/synology-et-pc.md`, `recette-poste.md`.
- **ADR** : ADR-0026 (Accepté), point 6 ; la décision Q-1 (chiffrement par age et garde de la clé hors du NAS) est candidate à un ADR, non rédigé ni accepté par ce changement (design.md, D2).

## Conception requise

Complète : sécurité, format des sauvegardes et procédure de restauration, choix entre options.

## Questions ouvertes

Aucune : Q-1 à Q-3 sont tranchées par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Les sauvegardes sont-elles chiffrées par le script ou par Hyper Backup ? Quel outil, et où la clé est-elle gardée ? (reprend Q-2 de `fiabiliser-sauvegarde-et-roles-base`) | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D2] : chiffrement par le script de sauvegarde avec une clé publique age (licence BSD-3-Clause, gratuit) ; clé privée gardée hors du NAS, utilisée seulement pour restaurer ; restauration qui s'arrête sans clé ; GnuPG et Hyper Backup écartés | porteur du projet |
| Q-2 | Le contrôle détaillé d'exploitation est-il servi à l'administrateur plateforme sur le port publié, ou seulement depuis le conteneur ou le NAS (interface de gestion non publiée) ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D1] : sur le port publié, réservé à l'administrateur plateforme comme `/q/metrics` ; port de gestion séparé écarté | porteur du projet |
| Q-3 | Les anciennes archives en clair sont-elles chiffrées après coup, ou laissées à la rotation (`ARGOS_BACKUP_KEEP`, 14 par défaut) ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D5] : laissées à la rotation ; la procédure documentée le signale | porteur du projet |
