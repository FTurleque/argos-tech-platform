# Proposition : compléter le paramétrage

## Why — Pourquoi

Le 2026-12-12, le porteur du projet constate qu'il manque des réglages sous l'icône de paramétrage [EXIGENCE]. Le serveur sait gérer les espaces et leurs membres, régler les rappels du radar, configurer la veille réglementaire et exploiter les sources officielles, mais `argos-ui` n'en propose aucun écran [EXISTANT] — `argos-ui/tests/contrat-api.test.mjs` (liste « API seule »), fiche [`comptes-acces`](/docs/specifications/comptes-acces.md). Un administrateur d'espace ne peut donc ni inviter ni retirer quelqu'un sans appeler l'API à la main.

## What Changes — Changements

- Entrée « Espaces » sous l'icône de paramétrage, avec le nombre d'invitations reçues : créer un espace, accepter une invitation, ouvrir un espace.
- Page d'un espace en quatre parties : Membres, Invitations, Radar, Réglementaire.
- Deux actions nouvelles du serveur : quitter un espace, renommer un espace. Une invitation reçue donne le nom de l'espace.
- Réglementaire : domaines, règles de rattachement, experts et rappels ; relecture, correction, validation, rejet et suivi des fiches ; calendrier.
- Entrée « Sources officielles » pour l'administrateur plateforme : état, avis écartés, événements et relance des sources d'avis ; état et rejeu d'un jour de la collecte du Journal officiel.
- **Fin de « API seule »** pour `/api/v1/invitations`, `/api/v1/ops/sources` et `/api/v1/reglementaire` : la décision du 2026-11-29 (Q-2 de `typer-contrat-ihm-openapi`) est remplacée pour ces trois préfixes.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `comptes-acces` : ACC-20 (quitter), ACC-21 (renommer), ACC-22 (nom de l'espace dans l'invitation reçue), ACC-23 (écran « Espaces »), ACC-24 (émission encadrée des invitations), ACC-25 (invitations reçues par pages).
- `veille-reglementaire` : REG-12 (écran des réglages), REG-13 (écran des fiches et du calendrier), REG-14 (lien d'un rappel vers la fiche).
- `radar-standards` : RAD-11 (réglage des rappels dans l'IHM).
- `collecte-avis-securite` : COL-18 (écran « Sources officielles »).
- `affichage-personnalise` : AFF-10 modifiée (entrées de l'icône de paramétrage).

## Périmètre

### Inclus

- Les écrans du portail web et du client desktop, qui embarque la même IHM ; une nouvelle version du client desktop après la fusion.

### Exclu

- L'e-mail d'invitation : la personne est prévenue par l'administrateur (réponse du porteur, 2026-12-12).
- La suppression d'un espace (réponse du porteur, 2026-12-12).
- La durée de conservation des invitations closes (Q-16 de la fiche `comptes-acces`, ouverte).
- L'administration des sources du profil artiste et le signalement « hors sujet », réservés à l'exploitant par l'API.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur | crée un espace, accepte une invitation, quitte un espace | [EXIGENCE] — porteur, 2026-12-12 |
| Administrateur d'espace | renomme, invite, change un rôle, retire un membre, règle radar et réglementaire | [EXIGENCE] — porteur, 2026-12-12 |
| Expert métier | relit, corrige, valide ou rejette les fiches de ses domaines | [EXISTANT] — REG-05 |
| Administrateur plateforme | surveille et relance les sources officielles | [EXISTANT] — COL-07, COL-12, REG-01 |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Écrans des espaces, du réglementaire et de l'exploitation des sources | [EXIGENCE] | porteur, 2026-12-12 |
| Une seule entrée « Espaces » ; radar et réglementaire sur la page de l'espace | [DÉCISION] | porteur, 2026-12-12 |
| Réglages et fiches réglementaires, pas les réglages seuls | [DÉCISION] | porteur, 2026-12-12 |
| Quitter et renommer ; ni e-mail d'invitation ni suppression d'espace | [DÉCISION] | porteur, 2026-12-12 |
| Collecte du Journal officiel dans « Sources officielles » | [DÉCISION] | porteur, 2026-12-12 |
| Une invitation en attente par adresse et par espace, membre refusé à l'émission, 50 invitations en attente par espace, invitations reçues par pages | [DÉCISION] | porteur, 2026-12-13 |
| Confirmation avant de baisser son propre rôle ; lien d'un rappel réglementaire vers la fiche | [DÉCISION] | porteur, 2026-12-13 |
| Le rejeu d'un jour du Journal officiel répond à la fin de la collecte | [DÉCISION] | porteur, 2026-12-13 |
| Droits et bornes des réglages | [EXISTANT] | `EspacesService`, `DictionnaireMetier`, `EcheancesReglementaires`, `RadarResource` |

## Écarts constatés

- Un destinataire d'invitation ne lit pas le nom de l'espace : la réponse ne porte que `espaceId`, et la politique `espace_lecture` réserve `espace` aux membres [EXISTANT] — `V2__comptes_et_acces.sql`. Corrigé par ACC-22.
- Les opérations réglementaires ne déclarent pas leur réponse 200 au contrat OpenAPI quand elles déclarent leurs refus [EXISTANT] — `argos-ui/src/api/openapi.json`. Corrigé par la tâche 3.1.

## Impact

- **Composants** (noms de arc42 §5) : Quarkus Backend : `workspace`, `api` ; Vue.js 3 SPA ; client desktop Electron (version publiée).
- **Contrats d'interface** : `POST /api/v1/espaces/{espaceId}/depart`, `PUT /api/v1/espaces/{espaceId}/nom`, champ `espaceNom` d'`Invitation` ; ajouts sans rupture. `GET /api/v1/invitations` rend une page au lieu d'un tableau : aucun client publié ne l'appelle (étiquettes `desktop-v0.1.0` à `desktop-v0.3.0`).
- **Données et persistance** : migration Flyway V59 (politique de départ, fonction de lecture du nom) ; aucune table ni colonne.
- **Sécurité, confidentialité, droits** : le nom d'un espace devient lisible du destinataire d'une invitation en attente, et de lui seul ; un membre peut supprimer sa propre appartenance.
- **Exploitation et observabilité** : aucune.
- **Documentation durable à mettre à jour** : fiches `comptes-acces`, `veille-reglementaire`, `radar-standards`, `collecte-avis-securite`, `affichage-personnalise` ; arc42 §8.1 et §8.7 ; guide intégré et ses captures.
- **ADR** : ADR-0016 et ADR-0030 (Acceptés) appliqués sans changement. Aucune décision candidate à un nouvel ADR.

## Conception requise

détaillée — droits en base modifiés, écritures concurrentes sur les appartenances, cinq capacités.

## Questions ouvertes

Aucune.
