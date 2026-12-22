---
id: ADR-0044
title: "Proposer des sujets à suivre depuis un catalogue tenu par l'exploitant"
domain: architecture
rules: false
---

# ADR-0044 — Proposer des sujets à suivre depuis un catalogue tenu par l'exploitant

> **Archivé le 2026-12-19** (consolidation du registre, changement `consolider-registre-adr`). Remplacé par [ARCH-0060](../../../architecture/adr/ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md). Ce document est conservé pour l'historique ; Archgate ne le lit plus.

- **Statut** : Remplacé par ARCH-0060
- **Date** : 2026-11-29
- **Décideurs** : porteur du projet (décisions D-1 à D-7 du 2026-11-29 ; acceptation de l'ADR à venir)
- **Précise** : [ADR-0024](0024-profils-de-veille-extensibles.md) (profils de veille extensibles et cumulables)
- **Remplace** : —
- **Remplacé par** : [ARCH-0060](../../../architecture/adr/ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md)

## Contexte

- Les abonnements personnels permettent déjà de suivre des technologies, paquets ou sources hors des projets de son équipe (ABO-04), mais chaque personne doit composer ses filtres.
- ADR-0024 organise la veille en profils publiés au catalogue (manifestes versionnés, validés au démarrage), activés par chaque utilisateur.
- Le 2026-11-29, le porteur du projet demande des vignettes « Suivre » / « Ne plus suivre » pour des sujets comme OpenJDK, Java ou Python, avec des propositions dans plusieurs domaines (développement, cinéma, musique). Il décide le même jour : catalogue tenu par l'exploitant (D-1), sujets de départ (D-2), nombre de personnes affiché à partir de 5 (D-3), « Ne plus suivre » qui supprime (D-4), propositions par règles simples (D-5), profil `culture` distinct pour le cinéma et la musique (D-6).
- Le calendrier des sorties ne relie aujourd'hui une technologie à un produit endoflife.date que par le référentiel d'un espace ([`CalendrierSorties`](../../../../argos-server/src/main/java/io/argos/releaseradar/CalendrierSorties.java)).

## Critères de décision

1. Suivre un sujet sans aucun réglage.
2. Une correction de sujet s'applique à tous ses abonnés sans migration.
3. Aucun droit tiré d'un suivi (ABO-05) ; aucune information sur les autres comptes au-delà d'un agrégat.
4. Réutiliser les abonnements, les profils et le calendrier existants plutôt qu'un mécanisme parallèle.

## Options considérées

### Option A — Fiches de sujets au catalogue, suivies par un abonnement au filtre `SUJET`

- avantages : critères 1 à 4 ; même gouvernance que les profils ; aucune interface d'administration ;
- inconvénients : un nouveau sujet demande une nouvelle version d'Argos ;
- risques : abonnements inertes si un sujet est retiré, à signaler ;
- coûts/complexité : moyens (catalogue, filtre, API, page).

### Option B — Sujets = abonnements d'équipe préremplis

- avantages : aucun concept nouveau ;
- inconvénients : liés à un espace, inadaptés à un suivi personnel ; filtres recopiés, donc périmés à chaque correction ;
- risques : confusion avec le socle d'équipe ;
- coûts/complexité : faibles, mais critère 2 non tenu.

### Option C — Table de sujets éditable dans l'IHM

- avantages : nouveaux sujets sans nouvelle version ;
- inconvénients : écran d'administration et validation à construire ; contraire à D-1 ;
- risques : sources non vérifiées ;
- coûts/complexité : élevés.

## Décision

**Option A proposée.** Un sujet est une fiche JSON du catalogue (`catalog/sujets/*.json`), validée au démarrage : identifiant stable, libellé, description, catégorie, profil de veille, icône neutre d'Argos, critères (technologies, paquets, sources, produits du calendrier) et, pour une source partagée, une règle de sélection vérifiée sur des exemples pertinents et hors sujet. Un élément retenu par plusieurs sujets est restitué une fois avec tous ses motifs ; les échéances d'un sujet à plusieurs produits nomment leur produit. Suivre un sujet crée un abonnement personnel au filtre `SUJET=<identifiant>`, résolu à chaque restitution selon la fiche courante, et active le profil du sujet ; ne plus le suivre supprime cet abonnement. Le calendrier des sorties fournit les échéances des produits désignés par les fiches sans passer par le référentiel d'un espace, cette règle restant celle du radar et de la dette de version. Le nombre de personnes qui suivent un sujet est un agrégat calculé en base, restitué à partir de 5.

## Conséquences positives

- un clic suffit pour suivre une technologie ;
- les rubriques « Nouvelles versions » et « Fins de support » du profil `developpeur` sont alimentées pour les sujets suivis ;
- les lots suivants (propositions, profil `culture`) ajoutent des fiches et des sources sans changer le mécanisme.

## Conséquences négatives

- second chemin de lecture du calendrier, à distinguer du radar ;
- un sujet retiré laisse des abonnements inertes, signalés à leurs propriétaires ;
- statistique entre comptes à calculer par une fonction privilégiée.

## Conséquences neutres / compromis

- Les sujets n'accordent aucun droit et ne remplacent pas le socle d'équipe ; un sujet couvert par l'équipe est affiché « Inclus ».
- Les logos de marques ne sont pas utilisés ; les icônes sont des pictogrammes neutres embarqués.

## Méthode de validation

- tests : validateur des fiches, API du catalogue et du suivi, dépliage du filtre, seuil appliqué en base, « Ma veille », parcours E2E ;
- revue sécurité : statistique sous RLS, absence d'image externe ;
- critères d'acceptation : scénarios SUJ-01 à SUJ-11, ABO-10 et PRF-15 du [changement `suivre-des-sujets`](../../../../openspec/changes/archive/2026-12-11-suivre-des-sujets/proposal.md).

## Traçabilité

- **Exigences** : SUJ-01 à SUJ-11, ABO-10, PRF-15 ([spec `catalogue-sujets`](../../../../openspec/specs/catalogue-sujets/spec.md))
- **Scénarios qualité** : PRF-07 (latence de « Ma veille ») inchangé
- **Diagrammes** : DC-1 à DC-3 ([conception du changement](../../../../openspec/changes/archive/2026-12-11-suivre-des-sujets/design.md))
- **Fiche et guide** : fiche [`catalogue-sujets`](../../../specifications/catalogue-sujets.md), [guide d'exploitation des fiches](../../../user/deploiement/fiches-de-sujets.md) ; arc42 [§5.4.4](../../../architecture/arc42/05-vue-blocs.md#544-sujets-suivables-arch-0060--accepté)
- **Tickets/PR** : Non déterminé
- **Fichiers source** : `argos-server/src/main/resources/catalog/`, `argos-server/src/main/java/io/argos/api/SignauxAbonnements.java`, `argos-server/src/main/java/io/argos/releaseradar/CalendrierSorties.java`

## Notes

Les propositions « Pour vous » et le profil `culture` (sources cinéma et musique) relèvent de changements ultérieurs, sur la base de cette décision.

Mise en œuvre du lot 1 au 2026-12-08 : le code existe (catalogue, suivi, statistiques, échéances, page « Découvrir ») et la fiche `catalogue-sujets` en donne les preuves. Écarts connus de cette décision : le fil des abonnements n'a pas de client dans l'IHM, et la bascule de l'ADR en `Accepté` attend l'accord du porteur du projet.
