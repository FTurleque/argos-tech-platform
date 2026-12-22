---
id: ARCH-0060
title: "Profils de veille cumulables, un seul affiché, catalogue de sujets"
domain: architecture
rules: false
---

# Profils de veille cumulables, un seul affiché, catalogue de sujets

## Context

ARGOS sert des publics différents : développeurs, experts métier, artistes, et d'autres ensuite. Chacun a ses sources, son vocabulaire, ses objets suivis et sa façon de juger qu'une information le concerne. Le porteur demande trois choses :

- choisir un ou plusieurs profils, et passer de l'un à l'autre par une liste, sans vue d'ensemble (2026-12-11) ;
- suivre un sujet comme OpenJDK ou Python d'un clic, sans composer de filtre ;
- pouvoir ajouter un public plus tard.

Le client desktop publié embarque l'IHM et lit l'union des profils : le contrat REST ne peut pas casser.

### Critères de décision

1. Un profil s'ajoute sans modifier le cœur ni les autres profils (critère décisif).
2. Le rapprochement est déterministe et explicable ; l'IA résume, elle ne décide pas.
3. Un profil, un sujet ou un suivi ne donne jamais de droit d'accès.
4. Un seul profil est affiché, mais les alertes et les résumés portent sur tous les profils actifs.
5. Les garde-fous d'un domaine s'appliquent partout.
6. Suivre un sujet ne demande aucun réglage, et sa correction profite à tous ses abonnés.
7. Les clients desktop installés continuent de fonctionner.

### Alternatives

- **Profils codés dans le produit** — chaque public modifie le cœur. Étudiée à l'époque (ADR-0024).
- **Une instance par public** — cumul impossible, exploitation multipliée. Étudiée à l'époque (ADR-0024).
- **Rapprochement confié à l'IA** — non déterministe, coûteux, difficile à auditer. Étudiée à l'époque (ADR-0024).
- **Filtre de profil dans l'IHM** — pages, total et sommaire faux, puisque le serveur pagine. Étudiée à l'époque (ADR-0051).
- **Un seul profil actif par compte** — changer de profil couperait les alertes de l'autre. Étudiée à l'époque (ADR-0051).
- **Sujets faits d'abonnements préremplis** — filtres recopiés, périmés à chaque correction. Étudiée à l'époque (ADR-0044).
- **Sujets modifiables dans l'IHM** — écran d'administration à construire, sources non vérifiées. Étudiée à l'époque (ADR-0044).

## Decision

**Statut : acceptée (2026-12-19).** Porteur du projet ; consolide ADR-0024 (2026-11-18), ADR-0044 (2026-11-29) et ADR-0051 (2026-12-11).

Un profil est un pack déclaratif, un sujet est une fiche déclarative, et tous deux sont livrés avec le serveur. C'est l'option qui ajoute un public sans toucher au cœur.

**Profils**

1. Le manifeste d'un profil, dans le module `catalog`, déclare ses sources, rubriques, objets suivis, stratégies de rapprochement, garde-fous et libellés. Les deux premiers sont `developpeur` et `expert-metier`.
2. Un compte active au moins un profil et peut en cumuler plusieurs. Une équipe peut proposer des profils par défaut à ses membres.
3. Les stratégies de rapprochement sont des composants Java derrière un contrat commun, déterministes, au niveau de confiance explicable. Le noyau commun d'un signal ne change pas quand un pack s'ajoute.
4. Les garde-fous d'un profil s'appliquent avant toute diffusion, dans chaque mise en page et par le MCP.
5. Un profil est un type de veille, pas un rôle : la visibilité reste décidée par [SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md). Il est indépendant de la mise en page ([ARCH-0023](ARCH-0023-mises-en-page-selectionnables.md)).

**Affichage**

6. « Ma veille » et « Actualités » affichent un seul profil, préférence du compte. Le serveur filtre par le paramètre facultatif `profil` ; sans lui, il rend l'union des profils actifs.
7. Un abonnement personnel appartient à exactement un profil. Un abonnement d'équipe n'en a aucun : c'est le socle commun.
8. Désactiver un profil masque ses abonnements sans les supprimer, et « Mes abonnements » le signale.
9. Alertes, résumés, notifications et outils MCP portent sur tous les profils actifs.

**Sujets**

10. Un sujet est une fiche JSON validée au démarrage, tenue par l'exploitant. Le suivre crée un abonnement personnel à son identifiant, résolu à chaque lecture selon la fiche courante.
11. Le nombre de personnes qui suivent un sujet est un agrégat calculé en base, restitué à partir de 5.
12. Un sujet n'emploie ni logo de marque ni image externe.

Périmètre : `catalog`, préférences de `workspace`, `impact-engine`, `/api/v1/me/*`, MCP et IHM. Hors périmètre : le contenu de chaque profil, porté par son propre changement OpenSpec avec la revue de ses sources.

## Do's and Don'ts

### Do
- Ajouter un public par un pack, et une stratégie de rapprochement si aucune ne convient.
- Donner un profil à l'abonnement personnel dans toute voie de création.
- Prouver la règle de sélection d'un sujet sur des exemples pertinents et hors sujet.
- Revoir avec le DPO un profil qui concerne des personnes.

### Don't
- Ne pas coder un profil en dur dans le cœur.
- Ne pas tirer une autorisation d'un profil, d'un sujet ou d'un suivi.
- Ne pas filtrer dans l'IHM une liste paginée par le serveur.
- Ne pas recopier les filtres d'un sujet dans un abonnement.

## Consequences

### Positive
- La veille technique et la veille réglementaire deviennent deux usages d'une même plateforme.
- Une personne peut être développeur et expert métier sans mélanger ses veilles.
- La pagination reste exacte, et un ancien client desktop garde l'union.

### Negative
- Aucun écran ne montre d'un coup la veille de tous les profils.
- Un nouveau profil demande souvent de nouveaux connecteurs ; un nouveau sujet demande une version d'ARGOS.
- Un sujet retiré laisse des abonnements inertes, signalés à leurs propriétaires.
- Le calendrier des sorties a deux chemins de lecture : les fiches de sujets et le référentiel d'un espace.

### Risks
- Un abonnement oublié dans un profil désactivé disparaît de l'affichage : « Mes abonnements » le montre.
- Une source web ajoutée par une personne ou un espace n'a pas de profil et paraît avec chacun.
- Un public extérieur à une entreprise changerait l'hébergement, la sécurité et le cadre juridique : ces questions restent ouvertes ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)).

### Réversibilité
Un pack ou une fiche se retire du catalogue sans migration. Revenir à une vue de tous les profils ne demande que l'IHM : le serveur rend déjà l'union.

## Écarts constatés

Au 2026-12-19, une équipe ne peut pas proposer de profils par défaut à ses membres (point 2). Seuls existent ceux de la plateforme (`argos.preferences.profils-par-defaut`).

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/catalog/profil/CatalogueProfilsTest.java` : format des manifestes, ajout d'un profil sans effet sur les autres, stratégie non déterministe refusée.
- `argos-server/src/test/java/io/argos/architecture/FichesCatalogueLivreesTest.java`, `PreferencesIsolationTest.java` (même dossier) : fiches livrées, préférences sans effet sur les droits.
- `argos-server/src/test/java/io/argos/catalog/sujet/` : validation des sujets, règles de sélection, seuil de 5.
- `argos-server/src/test/java/io/argos/api/veille/` : filtre d'un profil (`VeilleParProfilTest`), union et garde-fous (`VeilleProfilsTest`).
- `argos-ui/tests/veille-affichee.test.mjs`, `argos-ui/tests/veille-profils.test.mjs` : présentation dans l'IHM.

### Manual Enforcement
- La revue vérifie qu'un profil est un pack, que ses stratégies sont déterministes et que ses garde-fous sont relus par les personnes du domaine.
- La revue vérifie que chaque voie de création d'un abonnement personnel lui donne un profil.

## References

- Changement OpenSpec : [`suivre-des-sujets`](/openspec/changes/archive/2026-12-11-suivre-des-sujets/proposal.md), [`afficher-un-profil-a-la-fois`](/openspec/changes/archive/2026-12-12-afficher-un-profil-a-la-fois/design.md) ; fiches [`profils-veille`](../../specifications/profils-veille.md), [`catalogue-sujets`](../../specifications/catalogue-sujets.md), [`abonnements-veille`](../../specifications/abonnements-veille.md)
- Vues arc42 : [§5.4 Personnalisation](../arc42/05-vue-blocs.md#54-personnalisation), [§8.14 Taxonomie des signaux](../arc42/08-concepts-transverses.md#814-profils-de-veille-et-taxonomie-extensible-des-signaux)
- Étude ou PR : [FTurleque/argos-tech-platform#284](https://github.com/FTurleque/argos-tech-platform/pull/284) ; [exploitation des fiches de sujets](../../user/deploiement/fiches-de-sujets.md)
- Remplace : [ADR-0024](../../project/history/adr/0024-profils-de-veille-extensibles.md), [ADR-0044](../../project/history/adr/0044-catalogue-de-sujets-suivables.md), [ADR-0051](../../project/history/adr/0051-un-profil-de-veille-affiche-a-la-fois.md) · Remplacé par : —
