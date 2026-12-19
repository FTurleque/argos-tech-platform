---
id: ADR-0045
title: "Suivre des entités culturelles par leur identifiant dans une source ouverte"
domain: architecture
rules: false
---

# ADR-0045 — Suivre des entités culturelles par leur identifiant dans une source ouverte

> **Archivé le 2026-12-19** (consolidation du registre, changement `consolider-registre-adr`). Reclassé : les exigences de `openspec/specs/entites-suivies/spec.md` portent la décision. Ce document est conservé pour l'historique ; Archgate ne le lit plus.

- **Statut** : Accepté
- **Date** : 2026-11-29
- **Décideurs** : porteur du projet (décisions DE-1 à DE-6 du 2026-11-29 ; acceptation de l'ADR à venir)
- **Précise** : [ADR-0044](../0044-catalogue-de-sujets-suivables.md) (catalogue de sujets suivables)
- **Remplace** : —
- **Remplacé par** : —

## Contexte

- ADR-0044 propose des sujets fixes, rédigés par l'exploitant. Le catalogue étendu du 2026-11-29 demande de suivre des personnes, œuvres, univers, studios, artistes, labels, plateformes et médias : des milliers d'entités qu'aucun exploitant ne peut rédiger à la main, parmi lesquelles de nombreux homonymes.
- Des sources ouvertes tiennent des identifiants pérennes : TMDB pour le cinéma et la télévision (usage non commercial, attribution, disponibilités fournies par JustWatch), MusicBrainz pour la musique (données de base CC0, une requête par seconde, User-Agent obligatoire).
- Le porteur du projet décide le 2026-11-29 : profil `culture` distinct et TMDB tant qu'Argos reste non commercial (D-6 de l'étude des vignettes) ; lots cinéma et musique en parallèle (DE-1) ; univers de départ (DE-2) ; presse par flux RSS seulement (DE-3) ; disponibilité observée affichée (DE-4) ; signalement réservé à l'exploitant (DE-6).

## Critères de décision

1. Ne jamais confondre deux homonymes.
2. Pas de saisie manuelle d'entités en masse par l'exploitant.
3. Respect des conditions de chaque source (usage, attribution, débit).
4. Aucune donnée personnelle sur les personnes suivies au-delà du nécessaire.

## Options considérées

### Option A — Identifiant externe, copie locale minimale, listes éditoriales pour les univers

- avantages : critères 1 à 4 ; recherche immédiate de toute entité connue des sources ;
- inconvénients : dépendance aux sources et à leurs conditions ;
- risques : changement de conditions de TMDB ;
- coûts/complexité : moyens (connecteurs, module d'entités).

### Option B — Référentiel d'entités tenu par l'exploitant

- avantages : indépendance vis-à-vis des sources ;
- inconvénients : critère 2 non tenu ; homonymes à départager à la main ;
- risques : catalogue pauvre ;
- coûts/complexité : élevés et continus.

### Option C — Recherche plein texte par nom dans les articles

- avantages : aucun connecteur ;
- inconvénients : critère 1 non tenu ; aucune date de sortie fiable ;
- risques : bruit ;
- coûts/complexité : faibles, résultat insuffisant.

## Décision

**Option A proposée.** Une entité est désignée par `<source>:<identifiant>` (TMDB, MusicBrainz, puis OpenAgenda pour les agendas) ou par une fiche locale de l'exploitant pour ce qu'aucune source n'identifie de façon fiable : univers (listes éditoriales d'œuvres, collections, séries et sociétés) et médias (fiche avec flux RSS obligatoire). Argos ne garde de chaque entité suivie qu'une copie minimale (nom, type, identifiants externes, alias, date de mise à jour) et la collecte une seule fois pour l'instance. Le suivi est un abonnement personnel au filtre `ENTITE` avec options, jamais un abonnement d'équipe. TMDB est utilisé tant qu'Argos reste non commercial, avec mention de TMDB et, pour les disponibilités, de JustWatch ; MusicBrainz est interrogé au plus une fois par seconde avec un User-Agent descriptif. La presse n'est lue que par flux. Aucune image externe n'est chargée.

## Conséquences positives

- toute personne, œuvre ou artiste connu des sources peut être suivi sans travail de l'exploitant ;
- les homonymes sont distingués par construction ;
- la charge sur les sources ne croît pas avec le nombre d'abonnés.

## Conséquences négatives

- un passage à un usage commercial impose de renégocier l'accès à TMDB ;
- les univers et médias restent à tenir à la main ;
- le rattachement d'un article à une entité reste faillible, d'où les motifs affichés et les signalements de l'exploitant.

## Conséquences neutres / compromis

- Les entités ne sont pas des sujets : elles partagent la page « Découvrir », l'élément unique avec ses motifs et la règle de sélection des sources partagées.

## Méthode de validation

- tests : registre et collecte des entités, filtres, rattachement des articles, seuils de comptage, débit MusicBrainz, absence d'image externe ;
- revue sécurité : abonnements sous RLS, fonction privilégiée des entités à collecter, secret de la clé TMDB ;
- critères d'acceptation : scénarios ENT et ABO-11 des changements [`suivre-des-entites-cinema`](/openspec/changes/archive/2026-12-10-suivre-des-entites-cinema/proposal.md) et [`suivre-des-entites-musique`](/openspec/changes/archive/2026-12-10-suivre-des-entites-musique/proposal.md).

## Traçabilité

- **Exigences** : ENT-01 à ENT-18 ([spec de référence `entites-suivies`](/openspec/specs/entites-suivies/spec.md)), ABO-11 ([`abonnements-veille`](/openspec/specs/abonnements-veille/spec.md)), PRF-16 ([`profils-veille`](/openspec/specs/profils-veille/spec.md)) ; changements archivés `2026-12-10-suivre-des-entites-cinema` et `2026-12-10-suivre-des-entites-musique`
- **Scénarios qualité** : PRF-07 (latence de « Ma veille ») inchangé
- **Diagrammes** : DC-1 à DC-4 ([conception du changement cinéma](/openspec/changes/archive/2026-12-10-suivre-des-entites-cinema/design.md))
- **Tickets/PR** : Non déterminé
- **Fichiers source** : à créer (module `entites`, connecteurs TMDB et MusicBrainz)

## Notes

Les agendas, salles, festivals et concerts à proximité (lot E3, rayon par défaut agrandissable selon DE-5) relèvent d'un changement ultérieur, sur la base de cette décision.
