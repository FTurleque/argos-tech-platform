# Tâches : recetter le déploiement sur le NAS et depuis un second poste

<!--
skip_specs: true. Aucune migration, aucun ADR, aucun code.
Recettes regroupées sur décision du porteur du projet (2026-12-09) ; elles attendent le NAS et un second poste (Q-1).
Les tâches 2.2 et 2.3 suivent `corriger-dependance-livree-desktop` (AUD-DEP-40) : elles portent sur la version finale du client.
Procédures : /docs/project/validation/recette-poste.md ; guide : /docs/user/deploiement/synology-et-pc.md.
-->

## 1. NAS

- [ ] 1.1 Recette R-8 sur le NAS vierge, en suivant le seul guide : pile complète avec les profils `ia` et `idp-local`, services `healthy`, connexion OIDC, e-mail d'alerte reçu par le relais SMTP, relevés `docker compose ps`, `docker stats` et `docker inspect` (`ReadonlyRootfs`, `CapDrop`, `SecurityOpt`), durée de démarrage de Keycloak — couvre EXP-07 à EXP-12, EXP-16 — vérification : constat daté consigné dans R-8 et sous « Preuves »
- [ ] 1.2 Isolement du modèle d'IA local sur le NAS : `docker network inspect` du réseau `ia` (`Internal: true`, seuls `argos` et `ollama` reliés), requête sortante depuis le conteneur `ollama` qui échoue, téléchargement réel d'un modèle par le service `ollama-telechargement` sur le réseau `telechargement`, appel du modèle par Argos qui aboutit — couvre EXP-29-S1, EXP-29-S2, EXP-29-S5 — vérification : constat daté consigné dans R-8 et sous « Preuves »
- [ ] 1.3 Recette R-6b sur l'installation complète du NAS : restauration sans clé (code non nul, base intacte), avec une autre clé (code non nul, base intacte), avec la clé (compte et espace retrouvés), puis d'une ancienne archive en clair — couvre EXP-20-S3, EXP-20-S4, EXP-20-S5 — vérification : constat daté consigné dans R-6b et sous « Preuves »
- [ ] 1.4 Recette R-6 sur l'installation complète du NAS : sauvegarde, volume de la base supprimé, restauration sur une instance vierge, démarrage de Keycloak puis d'Argos ; l'utilisateur se connecte avec son mot de passe, sous le même compte Argos, et retrouve son espace — couvre EXP-04-S1, AUD-DEP-38 — vérification : constat daté consigné dans R-6 et sous « Preuves »

## 2. Second poste

- [ ] 2.1 Recette R-7 depuis un second poste du réseau (puis par le VPN si disponible) : connexion au portail en HTTPS aboutie, certificat reconnu, vue « Ma veille » affichée ; puis page HTTP ouverte depuis ce poste : message d'adresse non sécurisée, aucune requête vers Keycloak (onglet réseau) — couvre ACC-11-S2, ACC-16-S1, AUD-QUA-38 — vérification : constat daté (poste, navigateur, adresses) consigné dans R-7 et sous « Preuves »
- [ ] 2.2 Recette R-8, client desktop : client emballé avec les adresses HTTPS du NAS, installé sur le second poste, connexion par le navigateur du système, vue « Ma veille » ; poste emballé pour une autre adresse mis à jour par l'utilisateur sans perdre son serveur — couvre ACC-10-S1, NOT-07-S3 — vérification : constat daté consigné dans R-8 et sous « Preuves »
- [ ] 2.3 Annonce d'une nouvelle version sur un poste installé en version antérieure : nouvelle version annoncée sans téléchargement ni installation, lien de la release ouvert dans le navigateur du système, installeur vérifié par `gh attestation verify` — couvre NOT-08-S1, NOT-08-S2 — vérification : constat daté (versions, poste) sous « Preuves »
- [ ] 2.4 Recette de HEIMDALL sur l'installation du porteur : passerelle réelle et modèle réel, ARGOS en conteneur par `host.docker.internal` puis `http://heimdall:8085`, et collecte avec HEIMDALL arrêté ; point à vérifier : sur un hôte Linux (Synology), `host.docker.internal` demande un alias dans `compose.yaml`, et une passerelle qui n'écoute que sur la boucle locale de l'hôte peut rester injoignable depuis le conteneur (essai H-10 fait sous Windows et Compose, pas sur le NAS) — couvre IAG-10 à IAG-14 — vérification : constat daté sous « Preuves »
- [ ] 2.5 Annonce des fiches réglementaires restantes sur un client desktop : un espace de plus de 200 fiches l'affiche — couvre REG-22-S1 — vérification : constat daté sous « Preuves »

## 3. Documentation durable

- [ ] 3.1 Reporter les résultats datés dans la colonne « Résultat » de R-6, R-6b, R-7 et R-8, et basculer dans les fiches `exploitation-plateforme`, `comptes-acces` et `notifications-poste` les statuts des scénarios prouvés — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate recetter-deploiement-nas-et-postes --strict` réussit

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| EXP-07 à EXP-12, EXP-16 | — | D1, D2 | 1.1 | recette R-8 sur le NAS | non réalisée |
| EXP-29 | EXP-29-S1 | D1, D2 | 1.2 | requête sortante depuis `ollama` sur le NAS | non réalisée sur le NAS (réalisée sur un projet jetable du PC, 2026-12-09) |
| EXP-29 | EXP-29-S2 | D1, D2 | 1.2 | `docker network inspect` sur le NAS | non réalisée sur le NAS (réalisée sur un projet jetable du PC, 2026-12-09) |
| EXP-29 | EXP-29-S5 | D1, D2 | 1.2 | téléchargement réel par `ollama-telechargement` sur le NAS | non réalisée |
| EXP-04 | EXP-04-S1 | D1, D2 | 1.4 | recette R-6 sur le NAS (AUD-DEP-38) | non réalisée sur le NAS (réussie sur un PC Windows, pile isolée, 2026-11-24) |
| EXP-20 | EXP-20-S3 | D1, D2 | 1.3 | recette R-6b sur le NAS | non réalisée sur le NAS (réussie sur bases d'essai, 2026-12-09) |
| EXP-20 | EXP-20-S4 | D1, D2 | 1.3 | recette R-6b sur le NAS | non réalisée sur le NAS (réussie sur bases d'essai, 2026-12-09) |
| EXP-20 | EXP-20-S5 | D1, D2 | 1.3 | recette R-6b sur le NAS | non réalisée sur le NAS (réussie sur bases d'essai, 2026-12-09) |
| ACC-11 | ACC-11-S2 | D1, D2 | 2.1 | recette R-7 depuis un second poste | non réalisée |
| ACC-16 | ACC-16-S1 | D1, D2 | 2.1 | recette R-7 (page HTTP) depuis un second poste | non réalisée (test `argos-ui/tests/session.test.mjs` existant) |
| ACC-10 | ACC-10-S1 | D1, D2 | 2.2 | recette R-8, client desktop sur le second poste | non réalisée |
| NOT-07 | NOT-07-S3 | D1, D2 | 2.2 | recette R-8, poste emballé pour une autre adresse | non réalisée (tests `reglages-emballes`, `preferences`, `main` existants) |
| NOT-08 | NOT-08-S1 | D1 | 2.3 | constat sur un poste installé | non réalisée (test `mise-a-jour.test.js` existant) |
| NOT-08 | NOT-08-S2 | D1 | 2.3 | constat sur un poste installé ; `gh attestation verify` | non réalisée sur un poste (attestations de la 0.1.0 vérifiées, 2026-11-29) |

## Preuves

Aucune à ce jour.

## Workflow follow-up

- Un écart constaté pendant une recette ouvre un changement de correction ; ce changement reste actif jusqu'au constat corrigé.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive recetter-deploiement-nas-et-postes`).
