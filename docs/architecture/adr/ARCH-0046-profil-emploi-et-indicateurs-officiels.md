---
id: ARCH-0046
title: "Profil emploi : indicateurs officiels du marché du travail, suivis en toute discrétion"
domain: architecture
rules: false
---

# Profil emploi : indicateurs officiels du marché du travail, suivis en toute discrétion

- **Statut** : Accepté
- **Date** : 2026-11-29
- **Décideurs** : porteur du projet (décisions DM-1 à DM-6 du 2026-11-29 ; acceptation de l'ADR à venir)
- **Précise** : [ARCH-0060](ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md) (profils de veille et catalogue de sujets suivables)
- **Remplace** : —
- **Remplacé par** : —

## Context

- Le catalogue étendu du 2026-11-29 propose de « Suivre les offres » et de « Suivre le marché » pour chaque domaine professionnel.
- Le 2026-11-29, la fiche data.gouv.fr de l'API Offres d'emploi de France Travail indique un accès restreint et une exposition suspendue sur francetravail.io ; celle de l'API Marché du travail indique un accès ouvert sur demande, sept indicateurs, une mise à jour trimestrielle et une limite de 10 appels par seconde.
- Suivre des offres ou un marché révèle qu'une personne envisage de changer d'emploi, parfois à l'insu de son employeur, alors qu'Argos est aussi utilisé en équipe.
- Le porteur décide : commencer par les baromètres (DM-1), France entière seulement (DM-2), attendre la réouverture publique de l'API Offres (DM-3), nombre de personnes affiché sur les baromètres (DM-4), restitution uniquement dans l'application (DM-5), événements emploi plus tard (DM-6).

### Critères de décision

1. Aucun chiffre trompeur : périmètre, période et source toujours visibles.
2. Aucune trace d'une recherche d'emploi visible d'un tiers (administrateur d'espace, journal, courriel).
3. Sources utilisées dans leurs conditions.
4. Réutiliser profils, abonnements et page « Découvrir ».

### Alternatives

- **Option A — Baromètres officiels d'abord, profil discret** (retenue) : critères 1 à 4 tenus avec les seules données ouvertes aujourd'hui. Inconvénients : pas d'offres au premier lot. Risque : restriction future de l'API Marché du travail. Coût et complexité moyens.
- **Option B — Offres collectées sur des sites d'emploi** — écartée : offres disponibles tout de suite, mais conditions des sites non respectées (critère 3) et statistiques d'échantillon présentées comme marché (critère 1 menacé) ; risques de blocage et de contentieux ; coût et complexité élevés.
- **Option C — Demander un accès dérogatoire à l'API Offres** — écartée par DM-3 : offres officielles, mais délai et issue incertains et dépendance à un accès révocable ; coût et complexité faibles à moyens.

## Decision

**Option A retenue.**

1. Un profil `emploi` restitue des baromètres : un métier du ROME et un territoire de France, suivis par un abonnement personnel au filtre `BAROMETRE`.
2. Argos ne restitue que les indicateurs publiés par France Travail, avec leur période, leur territoire, leur unité et la période précédente comparable ; il ne calcule aucune statistique propre.
3. Les suivis sont toujours personnels, absents des vues d'administration, jamais journalisés avec le compte ; leurs éléments ne sortent pas de « Ma veille » (ni courriel, ni digest, ni notification du poste).
4. Le nombre de personnes qui suivent un baromètre est un agrégat calculé en base, affiché à partir de 5.
5. Aucune donnée de demandeur d'emploi n'est demandée.
6. Les offres (lots M2 et M3) attendent la réouverture publique de l'API Offres d'emploi. Si France Travail la rouvre, les lots M2 (offres publiques, recherches enregistrées) et M3 (employeurs) seront ouverts sur la base de cette décision et de l'étude « Profil emploi ».

Périmètre : module `emploi` et connecteur Marché du travail ; territoire limité à la France. L'ouverture à l'étranger demandera d'autres sources.

## Do's and Don'ts

### Do
- Restituer les indicateurs tels que France Travail les publie, avec période, territoire, unité et période précédente comparable.
- Suivre un baromètre par un abonnement personnel au filtre `BAROMETRE` (un métier du ROME, un territoire de France).
- Calculer en base le nombre de personnes qui suivent un baromètre et ne l'afficher qu'à partir de 5.
- Mentionner dans la page qu'une partie de la veille est invisible des digests.

### Don't
- Ne calculer aucune statistique propre.
- Ne pas montrer un suivi dans les vues d'administration, ne pas le journaliser avec le compte.
- Ne pas faire sortir un élément de baromètre de « Ma veille » : ni courriel, ni digest, ni notification du poste.
- Ne demander aucune donnée de demandeur d'emploi.
- Ne pas collecter d'offres sur des sites d'emploi ni attendre un accès dérogatoire à l'API Offres.

## Consequences

### Positive
- Veille du marché fiable et sourcée sans dépendre d'un accès restreint.
- Discrétion vis-à-vis de l'employeur et des collègues.

### Negative
- Pas d'offres au premier lot.
- Une partie de la veille est invisible des digests, ce que l'utilisateur doit comprendre (mention dans la page).
- Le territoire est limité à la France (compromis).

### Risks
- Restriction future de l'API Marché du travail.

## Mise en œuvre

Le module `argos-server/src/main/java/io/argos/emploi/` porte la collecte des indicateurs, le référentiel des métiers et les suiveurs de baromètre.

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/api/BarometresResourceTest.java` : recherche de métier, territoires de France seulement, suivi d'un baromètre (EMP-02, EMP-03, EMP-07), abonnements sous la RLS du rôle `argos_app`, nombre de personnes calculé en base avec son seuil de 5.
- `argos-server/src/test/java/io/argos/alerting/BarometresHorsDigestsTest.java` : le digest ne contient aucun élément du profil `emploi` et aucune alerte ni ligne de résumé n'est créée pour un baromètre (EMP-08).
- `argos-server/src/test/java/io/argos/api/BarometresHorsSignauxTest.java` : un baromètre ne retient aucun signal ni élément d'entité (EMP-08).
- `argos-server/src/test/java/io/argos/api/BarometresJournauxTest.java` : aucune ligne de journal ne porte le code d'un métier suivi ni celui d'un territoire (EMP-09-S2).
- `argos-server/src/test/java/io/argos/emploi/CollecteIndicateursTest.java`, `IndicateursMarcheTest.java`, `ReferentielMetiersTest.java`, `ImportReferentielMetiersTest.java`, `IdentifiantBarometreTest.java` et `SchemaEmploiTest.java` : collecte, indicateurs, référentiel et schéma du module `emploi`.
- `argos-ui/tests/mises-en-page-barometres.test.mjs` et `argos-ui/tests/marche.test.mjs` : restitution des baromètres dans l'IHM.

### Manual Enforcement
- Revue sécurité : RLS, fonctions privilégiées, secrets de l'API.
- La revue vérifie que tout nouveau chemin de restitution (courriel, digest, notification, vue d'administration, journal) exclut les suivis de baromètre, et que la page mentionne l'invisibilité des baromètres dans les digests.
- Critères d'acceptation : scénarios EMP-01 à EMP-09 et ABO-12 du [changement `barometres-emploi`](/openspec/changes/barometres-emploi/proposal.md).

## References

- Exigences : EMP-01 à EMP-09, ABO-12 ([changement `barometres-emploi`](/openspec/changes/barometres-emploi/specs/profil-emploi/spec.md))
- Scénarios qualité : PRF-07 (latence de « Ma veille ») inchangé
- Diagrammes : DC-7, DC-8 ([conception du changement](/openspec/changes/barometres-emploi/design.md))
- Précise : [ARCH-0060](ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md)
