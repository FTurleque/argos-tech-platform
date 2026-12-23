# Proposition : recetter le déploiement sur le NAS et depuis un second poste

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Plusieurs changements livrés n'attendent plus que des preuves d'exploitation qui exigent un NAS installé ou un second poste du réseau : recettes R-6, R-6b, R-7 et R-8 de [`recette-poste.md`](/docs/project/validation/recette-poste.md). Ce matériel n'est pas disponible avant quelque temps. Le porteur du projet regroupe ces recettes dans ce changement, pour que les changements d'origine puissent être clos [DÉCISION — décision du porteur du projet, 2026-12-09]. Le constat AUD-DEP-38 de l'[audit du 2026-12-14](/docs/project/audits/2026-12-14/findings.md) demande les mêmes preuves, R-6 comprise : il est traité ici [DÉCISION — porteur du projet, 2026-12-15] ; l'[audit du 2026-12-22](/docs/project/audits/2026-12-22/findings.md) le laisse ouvert.

## What Changes — Changements

- Recettes sur le NAS : installation complète en suivant le seul guide (R-8), isolement du modèle d'IA local et téléchargement réel d'un modèle (EXP-29), restauration sur une instance vierge (R-6, EXP-04) et d'une sauvegarde chiffrée (R-6b, EXP-20).
- Recettes depuis un second poste : portail en HTTPS et refus de la page HTTP (R-7), client desktop emballé et installé (R-8), annonce d'une nouvelle version sur un poste installé.
- Constats datés consignés dans `recette-poste.md` et dans les fiches durables.
- Aucun code, aucun contrat REST, MCP ou IPC, aucune migration.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune exigence nouvelle : les scénarios recettés existent déjà.

### Modified Capabilities — Capacités modifiées

Non applicable — `skip_specs: true` ; aucun comportement contractuel ne change.

## Périmètre

### Inclus

| Recette | Scénarios | Changement d'origine |
|---|---|---|
| R-8 sur le NAS, installation complète | EXP-07 à EXP-12, EXP-16 | `completer-configuration-conteneurs` 5.1, `durcir-conteneurs-de-service` 5.2 (archivés) |
| R-8 sur le NAS, isolement du modèle d'IA local | EXP-29-S1, EXP-29-S2, EXP-29-S5 | [`durcir-ia-invitations-et-liens-desktop`](/openspec/changes/archive/2026-12-09-durcir-ia-invitations-et-liens-desktop/tasks.md) 1.4 |
| R-6 sur l'installation complète du NAS | EXP-04-S1 ; AUD-DEP-38 | `fiabiliser-sauvegarde-et-roles-base` 2.4, 3.4 et 5.1 (archivé) |
| R-6b sur l'installation complète du NAS | EXP-20-S3 à EXP-20-S5 | [`durcir-sante-et-sauvegardes`](/openspec/changes/archive/2026-12-09-durcir-sante-et-sauvegardes/tasks.md) 3.4 |
| R-7 depuis un second poste | ACC-11-S2, ACC-16-S1 ; AUD-QUA-38 | [`exiger-https-portail-distant`](/openspec/changes/archive/2026-12-09-exiger-https-portail-distant/tasks.md) 4.2 |
| R-8 depuis un second poste, client desktop | ACC-10-S1, NOT-07-S3 | [`securiser-publication-desktop`](/openspec/changes/archive/2026-12-10-securiser-publication-desktop/tasks.md) 6.2 |
| Annonce d'une nouvelle version sur un poste installé | NOT-08-S1, NOT-08-S2 | [`securiser-publication-desktop`](/openspec/changes/archive/2026-12-10-securiser-publication-desktop/tasks.md) 6.2 |

### Exclu

- La preuve des gardes de publication par un test du desktop cassé (NOT-09-S2, tâche 4.3 de `securiser-publication-desktop`) : elle se joue sur une copie du dépôt, sans NAS ni second poste.
- La recette sur l'installation du poste du porteur (`enrichir-ma-veille` 6.2) : elle se joue sur le poste actuel.
- Toute correction de code : un écart constaté pendant une recette ouvre un changement de correction.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Porteur du projet | Installe le NAS et le second poste, joue les recettes, consigne les constats | [DÉCISION] |
| Administratrice plateforme | Rôle tenu pendant les recettes (sauvegarde, restauration, profils Compose) | [EXIGENCE] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Procédures R-6b, R-7, R-8 | [EXISTANT] | `/docs/project/validation/recette-poste.md` |
| Guide d'installation suivi seul | [EXISTANT] | `/docs/user/deploiement/synology-et-pc.md` |
| Recettes déjà jouées sur le PC du porteur (pile isolée) | [EXISTANT] | colonne « Résultat » de `recette-poste.md` (R-6b le 2026-12-09, R-7 le 2026-11-25, R-8 le 2026-11-27) ; « Preuves » de `durcir-ia-invitations-et-liens-desktop` (1.2, projet jetable, 2026-12-09) |

## Écarts constatés

Aucun écart constaté entre les procédures de `recette-poste.md` et les tâches transférées (comparaison des colonnes « Source » et « Résultat » de R-6b, R-7 et R-8 avec les tâches 3.4, 4.2, 6.2 et 1.4 des changements d'origine).

## Impact

- **Composants** (arc42 §5) : aucun changement ; recette de la pile Compose, du portail, du client desktop et de Keycloak.
- **Contrats d'interface** : aucun.
- **Données et persistance** : la restauration R-6b se joue sur l'installation du NAS ; les volumes de la pile installée sur le PC du porteur (profil `idp-local`, port 8088) restent hors recette.
- **Sécurité, confidentialité, droits** : constats de HTTPS, d'isolement réseau et de refus de la page HTTP ; aucune clé ni aucun secret consigné.
- **Exploitation et observabilité** : relevés `docker compose ps`, `docker stats`, `docker inspect`, `docker network inspect`.
- **Documentation durable à mettre à jour** : `/docs/project/validation/recette-poste.md` (résultats datés), fiches `exploitation-plateforme`, `comptes-acces` et `notifications-poste` (statuts selon les preuves).
- **ADR** : aucun.
- **Dépendances entre changements** : les recettes du client desktop (tâches 2.2 et 2.3) suivent [`corriger-dependance-livree-desktop`](/openspec/changes/archive/2026-12-23-corriger-dependance-livree-desktop/proposal.md) (AUD-DEP-40), pour porter sur la version finale du client.

## Conception requise

Non applicable — changement de recette, sans comportement nouveau ni code.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Date de disponibilité du NAS et du second poste | non : les recettes attendent ce matériel | Porteur du projet |
