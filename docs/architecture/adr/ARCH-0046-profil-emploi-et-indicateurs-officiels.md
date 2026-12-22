---
id: ARCH-0046
title: "Profil emploi : indicateurs officiels du marché du travail, suivis en toute discrétion"
domain: architecture
rules: false
---

# Profil emploi : indicateurs officiels du marché du travail, suivis en toute discrétion

## Context

Le catalogue étendu du 2026-11-29 propose de suivre les offres et le marché de chaque domaine professionnel. Suivre un marché révèle qu'une personne envisage peut-être de changer d'emploi, alors qu'ARGOS sert aussi en équipe.

État des sources au 2026-11-29, d'après data.gouv.fr :

- l'API Offres d'emploi de France Travail est d'accès restreint et son exposition publique est suspendue ;
- l'API Marché du travail est ouverte sur demande : sept indicateurs, mise à jour trimestrielle, 10 appels par seconde au plus.

### Critères de décision

1. Aucune trace d'une recherche d'emploi visible d'un tiers : administrateur d'espace, journal, courriel (critère décisif).
2. Aucun chiffre trompeur : périmètre, période et source toujours visibles.
3. Sources employées dans leurs conditions d'usage.
4. Réutilisation des profils, des abonnements et de la page « Découvrir ».

### Alternatives

- **Collecter les offres sur des sites d'emploi** — disponibles tout de suite, mais conditions des sites non respectées, échantillon présenté comme un marché, blocage et contentieux possibles. Étudiée à l'époque (2026-11-29).
- **Demander un accès dérogatoire à l'API Offres** — délai et issue incertains, accès révocable. Étudiée à l'époque (2026-11-29).

## Decision

**Statut : acceptée (2026-12-09).** Porteur du projet (décisions DM-1 à DM-6 du 2026-11-29).

Un profil `emploi` restitue d'abord les baromètres officiels de France Travail : ce sont les seules données ouvertes, et leur suivi reste strictement personnel.

1. Un baromètre est un métier du ROME et un territoire de France, suivi par un abonnement personnel au filtre `BAROMETRE`.
2. ARGOS restitue les indicateurs tels que publiés, avec leur période, leur territoire, leur unité et la période précédente comparable. Il ne calcule aucune statistique propre.
3. Un suivi est absent des vues d'administration et n'est jamais journalisé avec le compte. Ses éléments ne sortent pas de « Ma veille » : ni courriel, ni résumé, ni notification du poste.
4. Le nombre de personnes qui suivent un baromètre est un agrégat calculé en base, affiché à partir de 5.
5. Aucune donnée de demandeur d'emploi n'est demandée.
6. Les offres et les employeurs attendent la réouverture publique de l'API Offres d'emploi.

Périmètre : module `emploi` et connecteur Marché du travail, pour la France. Hors périmètre : l'étranger, qui demanderait d'autres sources, et les événements liés à l'emploi.

## Do's and Don'ts

### Do
- Exclure les baromètres de tout nouveau chemin de restitution : courriel, résumé, notification, vue d'administration, journal.
- Dire dans la page que les baromètres n'apparaissent pas dans les résumés.

### Don't
- Ne pas journaliser le code d'un métier ou d'un territoire suivi.
- Ne pas afficher un nombre de personnes inférieur à 5.
- Ne pas collecter d'offres sur un site d'emploi.

## Consequences

### Positive
- Une veille du marché sourcée, sans dépendre d'un accès restreint.
- Un suivi discret vis-à-vis de l'employeur et des collègues.

### Negative
- Aucune offre d'emploi au premier lot.
- Une partie de la veille est invisible des résumés, ce que l'utilisateur doit comprendre.
- Le territoire est limité à la France.

### Risks
- L'accès à l'API Marché du travail peut être restreint à son tour.
- La réouverture publique de l'API Offres d'emploi ouvre les lots M2 (offres, recherches enregistrées) et M3 (employeurs), sur la base de cette décision.

### Réversibilité
Le profil et son module se retirent sans toucher aux autres profils ; les abonnements au filtre `BAROMETRE` deviennent alors inertes.

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/api/BarometresResourceTest.java` : suivi, territoires de France, RLS et seuil de 5.
- `argos-server/src/test/java/io/argos/alerting/BarometresHorsDigestsTest.java`, `argos-server/src/test/java/io/argos/api/BarometresHorsSignauxTest.java` : aucun baromètre dans un résumé, une alerte ou un signal.
- `argos-server/src/test/java/io/argos/api/BarometresJournauxTest.java` : aucun métier ni territoire dans un journal.
- `argos-server/src/test/java/io/argos/emploi/` : collecte, indicateurs, référentiel des métiers et schéma.
- `argos-ui/tests/marche.test.mjs`, `argos-ui/tests/mises-en-page-barometres.test.mjs` : restitution dans l'IHM.

### Manual Enforcement
- La revue vérifie que tout nouveau chemin de restitution exclut les baromètres.
- La revue de sécurité contrôle la RLS, les fonctions privilégiées et les secrets de l'API.

## References

- Changement OpenSpec : [`barometres-emploi`](/openspec/changes/barometres-emploi/proposal.md) ; exigences EMP-01 à EMP-09, ABO-12
- Vues arc42 : [§5.4 Personnalisation](../arc42/05-vue-blocs.md#54-personnalisation)
- Étude ou PR : précise [ARCH-0060](ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md)
- Remplace : — · Remplacé par : —
