# Proposition : afficher un profil de veille à la fois

## Why — Pourquoi

« Ma veille » restitue l'union des profils actifs (PRF-02, ADR-0024 point 2) [EXIGENCE]. Le 2026-12-11, le porteur du projet a demandé une liste déroulante, à gauche de la barre, pour passer d'un profil à l'autre, absente quand un seul profil est actif [EXIGENCE]. Il a choisi le même jour d'afficher un seul profil à la fois, sans vue d'ensemble, et de rattacher chaque abonnement personnel à un profil [DÉCISION]. Ce changement modifie la restitution et le modèle des abonnements ; il contredit le point 2 d'ADR-0024 (Accepté), qu'ADR-0051 remplace.

## What Changes — Changements

- Une liste déroulante « Profil » à gauche de la barre, après « ARGOS », qui liste les profils actifs ; absente quand un seul profil est actif.
- « Ma veille » et « Actualités » restituent les éléments du seul profil affiché et des abonnements personnels rattachés à ce profil.
- Le profil affiché est une préférence du compte, partagée entre le portail web et le desktop.
- Chaque abonnement personnel est rattaché à exactement un profil : celui du sujet pour un sujet suivi, sinon un profil choisi à la création, modifiable ensuite dans « Mes abonnements ».
- Reprise des abonnements existants : profil du sujet, sinon `developpeur` s'il est actif, sinon le premier profil actif.
- La lecture de `GET /api/v1/me/veille` et `GET /api/v1/me/actualites` accepte un paramètre `profil` ; sans lui, la réponse reste l'union, pour le client desktop déjà publié.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `profils-veille` : PRF-02 modifiée ; PRF-22 ajoutée (profil affiché).
- `abonnements-veille` : ABO-14 ajoutée (abonnement rattaché à un profil).

## Périmètre

### Inclus

- Préférence du profil affiché, paramètre `profil` des lectures, rattachement des abonnements, reprise des données, liste déroulante.

### Exclu

- Alertes, digests et notifications du poste : ils restent calculés sur tous les profils actifs.
- Activation et désactivation des profils (PRF-01, page « Profils ») : inchangées.
- Serveur MCP : ses outils gardent l'union.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur à plusieurs profils actifs | choisit le profil affiché, range ses abonnements | [EXIGENCE] — porteur, 2026-12-11 |
| Utilisateur à un seul profil actif | ne voit pas la liste | [EXIGENCE] — porteur, 2026-12-11 |
| Client desktop publié | lit l'union sans paramètre `profil` | [EXISTANT] — étiquettes `desktop-v*` |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Liste déroulante des profils, absente avec un seul profil | [EXIGENCE] | capture annotée « À propos », 2026-12-11 |
| Un seul profil à la fois | [DÉCISION] | réponse du porteur, 2026-12-11 |
| Abonnements personnels rattachés à un profil | [DÉCISION] | réponse du porteur, 2026-12-11 |
| Reprise : profil du sujet, sinon `developpeur`, sinon premier profil actif | [DÉCISION] | réponse du porteur, 2026-12-11 |
| Veille = union des profils actifs | [EXIGENCE] | PRF-02 ; ADR-0024 point 2 (Accepté) |
| Préférences du compte | [EXISTANT] | `argos-server/src/main/resources/db/migration/V7__preferences_utilisateur.sql`, `GET /api/v1/preferences` |
| Abonnements | [EXISTANT] | `argos-server/src/main/resources/db/migration/V6__abonnements_veille.sql` |

## Écarts constatés

- ADR-0024 point 2 (Accepté) fait de la veille l'union des profils ; la décision du 2026-12-11 la restreint au profil affiché. ADR-0051 (Accepté) le remplace sur ce point : l'activation reste cumulable, l'affichage porte sur un profil.

## Impact

- **Composants** (noms de arc42 §5) : Quarkus Backend : `workspace` (préférence, rattachement des abonnements), `api` (paramètre `profil`) ; Vue.js 3 SPA (liste déroulante, « Mes abonnements »).
- **Contrats d'interface** : paramètre facultatif `profil` sur `GET /api/v1/me/veille` et `GET /api/v1/me/actualites` ; champ `profil` des abonnements, obligatoire à la création d'un abonnement `PERSONAL` par un nouveau client, déduit pour un ancien ; préférence `profilAffiche` dans `GET /api/v1/preferences` et une route pour la choisir. Aucune rupture pour le desktop publié.
- **Données et persistance** : migration Flyway V57 (colonne de profil des abonnements personnels, reprise des données, préférence du profil affiché).
- **Sécurité, confidentialité, droits** : un profil n'accorde aucun droit (PRF-05) ; le filtre ne fait que restreindre une lecture déjà soumise à la RLS.
- **Exploitation et observabilité** : aucune.
- **Documentation durable à mettre à jour** : fiches `profils-veille`, `abonnements-veille` ; arc42 §8.7 (migration) ; ADR-0051, `adr/README.md`, arc42 §9.
- **ADR** : ADR-0024 (Accepté), point 2, remplacé par ADR-0051 (Accepté).

## Conception requise

complète — modèle des abonnements, migration avec reprise, contrat REST et ADR.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | ADR-0051, qui remplace ADR-0024 sur le point 2, est-il accepté ? | répondue le 2026-12-11 : oui, ADR-0051 accepté | porteur du projet |
| Q-2 | Les abonnements d'équipe (`TEAM`) paraissent-ils avec chaque profil ? Recommandation : oui, comme socle commun | répondue le 2026-12-11 : oui, socle commun à tous les profils | porteur du projet |
| Q-3 | Un profil désactivé garde-t-il ses abonnements ? Recommandation : oui, masqués jusqu'à sa réactivation, signalés dans « Mes abonnements » | répondue le 2026-12-11 : oui, masqués jusqu'à la réactivation et signalés dans « Mes abonnements » | porteur du projet |
| Q-4 | À quel profil va un abonnement créé ou repris sans profil, quand il suit une entité ou un baromètre ? | répondue le 2026-12-12 : `culture` pour une entité, `emploi` pour un baromètre ; les autres suivent la règle posée (profil du sujet, sinon `developpeur` s'il est actif, sinon premier profil actif) | porteur du projet |
| Q-5 | Avec quel profil paraissent les actualités des sources web personnelles et d'espace ? | répondue le 2026-12-12 : avec chaque profil, ces sources ne sont rattachées à aucun | porteur du projet |
| Q-6 | Les abonnements `TEAM` entrent-ils dans « Ma veille » ? | répondue le 2026-12-12 : par PRF-15 seulement, qui est gardée : versions, correctifs et fins de support des sujets de l'équipe, avec `developpeur` et jamais avec un autre profil affiché ; le reste du socle commun de Q-2 vaut pour « Actualités » | porteur du projet |
