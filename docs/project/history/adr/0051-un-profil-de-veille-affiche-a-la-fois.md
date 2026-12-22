---
id: ADR-0051
title: "Cumuler les profils de veille actifs, en afficher un à la fois"
domain: architecture
rules: false
---

# ADR-0051 — Cumuler les profils de veille actifs, en afficher un à la fois

> **Archivé le 2026-12-19** (consolidation du registre, changement `consolider-registre-adr`). Remplacé par [ARCH-0060](../../../architecture/adr/ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md). Ce document est conservé pour l'historique ; Archgate ne le lit plus.

- **Statut** : Remplacé par ARCH-0060
- **Date** : 2026-12-11 (proposition et acceptation)
- **Décideurs** : porteur du projet (décision et réponses Q-1 à Q-3 du 2026-12-11)
- **Remplace** : [ADR-0024](0024-profils-de-veille-extensibles.md), en partie (point 2 de la décision et critère 2 : la veille affichée est l'union des profils actifs)
- **Remplacé par** : [ARCH-0060](../../../architecture/adr/ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md)

## Contexte

- ADR-0024 laisse un utilisateur activer plusieurs profils de veille et lui restitue leur union, sans doublon.
- Le porteur du projet demande de passer d'un profil à l'autre par une liste déroulante à gauche de la barre, sans vue d'ensemble ([DÉCISION], 2026-12-11) ; la liste est absente quand un seul profil est actif.
- Les abonnements personnels s'ajoutent à la veille de tous les profils (ABO-04) : sans rattachement, ils paraîtraient avec chacun.
- Le client desktop publié embarque l'IHM et lit l'union sans nommer de profil : le contrat REST ne doit pas casser.

## Critères de décision

1. Un seul profil est affiché, dans « Ma veille » comme dans « Actualités ».
2. L'activation reste cumulable : alertes, digests et notifications portent sur tous les profils actifs.
3. Le profil affiché est le même sur le portail web et le desktop d'un compte.
4. Un profil n'accorde aucun droit (ADR-0016, PRF-05).
5. Les clients desktop déjà installés continuent de fonctionner.

## Options considérées

### Option A — Profil demandé par paramètre de lecture, abonnements personnels rattachés à un profil

- avantages : critères 1 à 5 ; le serveur filtre, donc les pages, les totaux et le sommaire restent exacts ; sans paramètre, l'union est inchangée ;
- inconvénients : une colonne de plus sur les abonnements et une reprise de l'existant ;
- risques : un abonnement rattaché à un profil désactivé disparaît de l'affichage, d'où son signalement dans « Mes abonnements » ;
- coûts/complexité : moyens (migration, contrat REST, IHM).

### Option B — Filtre dans l'IHM sur les profils que porte chaque élément

- avantages : aucun changement du serveur ;
- inconvénients : la veille est paginée par le serveur, donc les pages, le total et le sommaire deviennent faux ; un élément qu'un seul abonnement retient ne porte aucun profil ;
- risques : viole le critère 1 ;
- coûts/complexité : faibles.

### Option C — Un seul profil actif par utilisateur

- avantages : modèle le plus simple ;
- inconvénients : changer de profil couperait les alertes de l'autre ;
- risques : viole les critères 2 et 5 ;
- coûts/complexité : faibles.

## Décision

**Option A retenue.**

1. Un utilisateur active au moins un profil et peut en cumuler plusieurs. Ses profils actifs sont une préférence du module `workspace`.
2. « Ma veille » et « Actualités » affichent un seul profil à la fois. Le profil affiché est une préférence du compte ; sans choix valable, le premier profil actif dans l'ordre du catalogue s'applique.
3. `GET /api/v1/me/veille` et `GET /api/v1/me/actualites` acceptent un paramètre facultatif `profil`. Un profil inactif ou inconnu est refusé (400 `DONNEE_INVALIDE`). Sans paramètre, la lecture est l'union des profils actifs.
4. Chaque abonnement `PERSONAL` est rattaché à exactement un profil, que son propriétaire peut changer. Sans profil choisi, c'est celui de l'objet suivi, actif ou non (profil du sujet, `culture` pour une entité, `emploi` pour un baromètre), sinon `developpeur` s'il est actif, sinon le premier profil actif. Un abonnement `TEAM` n'en a aucun : socle commun, il paraît avec chaque profil dans « Actualités » et n'entre pas dans « Ma veille », hormis les versions et fins de support des sujets suivis par l'équipe, que le profil `developpeur` range dans ses rubriques (PRF-15-S4).
5. Un profil désactivé garde ses abonnements personnels. Ils restent masqués jusqu'à sa réactivation, et « Mes abonnements » le signale. Il en va de même d'un abonnement créé alors que son profil est inactif.
6. Alertes, digests, notifications du poste et outils MCP portent sur tous les profils actifs.

Les points 1 et 3 à 8 d'ADR-0024 restent en vigueur, ainsi que le cumul des profils actifs et les profils par défaut proposés par une équipe (point 2).

## Conséquences positives

- chaque profil a sa veille, sans mélange de domaines ;
- le filtre appliqué par le serveur garde exacts la pagination, le total et le sommaire ;
- une version du desktop qui ne nomme pas de profil garde l'union.

## Conséquences négatives

- aucun écran n'affiche d'un coup la veille de tous les profils ;
- chaque voie de création d'un abonnement personnel doit lui donner un profil.

## Conséquences neutres / compromis

- le profil demandé ne fait que restreindre une lecture déjà soumise à la RLS ;
- une source web, personnelle ou d'espace, n'est rattachée à aucun profil : ses actualités paraissent avec chacun. Une source du catalogue suit l'abonnement au sujet qui la désigne.

## Méthode de validation

- scénarios PRF-02-S1 à S7, PRF-22-S1 à S4 et ABO-14-S1 à S6 ;
- test de la migration sur une base remplie (reprise du profil des abonnements existants) ;
- nombre de lectures d'une page de « Ma veille » indépendant du nombre d'éléments, avec un profil demandé (PRF-17).

## Traçabilité

- **Exigences** : PRF-02, PRF-22 ([`profils-veille`](../../../specifications/profils-veille.md)), ABO-14 ([`abonnements-veille`](../../../specifications/abonnements-veille.md))
- **Scénarios qualité** : —
- **Diagrammes** : DC-1 à DC-3 du changement [`afficher-un-profil-a-la-fois`](../../../../openspec/changes/archive/2026-12-12-afficher-un-profil-a-la-fois/design.md)
- **Tickets/PR** : changement OpenSpec `afficher-un-profil-a-la-fois` (archivé le 2026-12-12), [FTurleque/argos-tech-platform#284](https://github.com/FTurleque/argos-tech-platform/pull/284)
- **Fichiers source** : [`V57__profil_des_abonnements_et_profil_affiche.sql`](../../../../argos-server/src/main/resources/db/migration/V57__profil_des_abonnements_et_profil_affiche.sql), `argos-server/src/main/java/io/argos/api/veille/PerimetreVeille.java`
