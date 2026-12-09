---
id: ADR-0046
title: "Profil emploi : indicateurs officiels du marché du travail, suivis en toute discrétion"
domain: architecture
rules: false
---

# ADR-0046 — Profil emploi : indicateurs officiels du marché du travail, suivis en toute discrétion

- **Statut** : Accepté
- **Date** : 2026-11-29
- **Décideurs** : porteur du projet (décisions DM-1 à DM-6 du 2026-11-29 ; acceptation de l'ADR à venir)
- **Précise** : [ADR-0024](0024-profils-de-veille-extensibles.md) (profils de veille) et [ADR-0044](0044-catalogue-de-sujets-suivables.md) (catalogue de sujets suivables)
- **Remplace** : —
- **Remplacé par** : —

## Contexte

- Le catalogue étendu du 2026-11-29 propose de « Suivre les offres » et de « Suivre le marché » pour chaque domaine professionnel.
- Le 2026-11-29, la fiche data.gouv.fr de l'API Offres d'emploi de France Travail indique un accès restreint et une exposition suspendue sur francetravail.io ; celle de l'API Marché du travail indique un accès ouvert sur demande, sept indicateurs, une mise à jour trimestrielle et une limite de 10 appels par seconde.
- Suivre des offres ou un marché révèle qu'une personne envisage de changer d'emploi, parfois à l'insu de son employeur, alors qu'Argos est aussi utilisé en équipe.
- Le porteur décide : commencer par les baromètres (DM-1), France entière seulement (DM-2), attendre la réouverture publique de l'API Offres (DM-3), nombre de personnes affiché sur les baromètres (DM-4), restitution uniquement dans l'application (DM-5), événements emploi plus tard (DM-6).

## Critères de décision

1. Aucun chiffre trompeur : périmètre, période et source toujours visibles.
2. Aucune trace d'une recherche d'emploi visible d'un tiers (administrateur d'espace, journal, courriel).
3. Sources utilisées dans leurs conditions.
4. Réutiliser profils, abonnements et page « Découvrir ».

## Options considérées

### Option A — Baromètres officiels d'abord, profil discret

- avantages : critères 1 à 4 avec les seules données ouvertes aujourd'hui ;
- inconvénients : pas d'offres au premier lot ;
- risques : restriction future de l'API Marché du travail ;
- coûts/complexité : moyens.

### Option B — Offres collectées sur des sites d'emploi

- avantages : offres disponibles tout de suite ;
- inconvénients : conditions des sites, critère 3 non tenu ; statistiques d'échantillon présentées comme marché, critère 1 menacé ;
- risques : blocage, contentieux ;
- coûts/complexité : élevés.

### Option C — Demander un accès dérogatoire à l'API Offres

- avantages : offres officielles ;
- inconvénients : délai et issue incertains ; écarté par DM-3 ;
- risques : dépendance à un accès révocable ;
- coûts/complexité : faibles à moyens.

## Décision

**Option A proposée.** Un profil `emploi` restitue des baromètres : un métier du ROME et un territoire de France, suivis par un abonnement personnel au filtre `BAROMETRE`. Argos ne restitue que les indicateurs publiés par France Travail, avec leur période, leur territoire, leur unité et la période précédente comparable ; il ne calcule aucune statistique propre. Les suivis sont toujours personnels, absents des vues d'administration, jamais journalisés avec le compte ; leurs éléments ne sortent pas de « Ma veille » (ni courriel, ni digest, ni notification du poste). Le nombre de personnes qui suivent un baromètre est un agrégat calculé en base, affiché à partir de 5. Aucune donnée de demandeur d'emploi n'est demandée. Les offres (lots M2 et M3) attendent la réouverture publique de l'API Offres d'emploi.

## Conséquences positives

- veille du marché fiable et sourcée sans dépendre d'un accès restreint ;
- discrétion vis-à-vis de l'employeur et des collègues.

## Conséquences négatives

- pas d'offres au premier lot ;
- une partie de la veille est invisible des digests, ce que l'utilisateur doit comprendre (mention dans la page).

## Conséquences neutres / compromis

- Le territoire est limité à la France ; l'ouverture à l'étranger demandera d'autres sources.

## Méthode de validation

- tests : référentiel, collecte, comparaison des périodes, exclusion des digests, absence de journalisation, seuil de comptage ;
- revue sécurité : RLS, fonctions privilégiées, secrets de l'API ;
- critères d'acceptation : scénarios EMP-01 à EMP-09 et ABO-12 du [changement `barometres-emploi`](/openspec/changes/barometres-emploi/proposal.md).

## Traçabilité

- **Exigences** : EMP-01 à EMP-09, ABO-12 ([changement `barometres-emploi`](/openspec/changes/barometres-emploi/specs/profil-emploi/spec.md))
- **Scénarios qualité** : PRF-07 (latence de « Ma veille ») inchangé
- **Diagrammes** : DC-7, DC-8 ([conception du changement](/openspec/changes/barometres-emploi/design.md))
- **Tickets/PR** : Non déterminé
- **Fichiers source** : à créer (module `emploi`, connecteur Marché du travail)

## Notes

Si France Travail rouvre publiquement l'API Offres d'emploi, les lots M2 (offres publiques, recherches enregistrées) et M3 (employeurs) seront ouverts sur la base de cette décision et de l'étude « Profil emploi ».
