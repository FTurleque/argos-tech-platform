---
id: ARCH-0060
title: "Profils de veille cumulables, un seul affiché, catalogue de sujets"
domain: architecture
rules: false
---

# Profils de veille cumulables, un seul affiché, catalogue de sujets

- **Statut** : Accepté
- **Date** : 2026-12-19
- **Décideurs** : porteur du projet (consolidation validée le 2026-12-19, sens des décisions inchangé) ; décisions d'origine : ADR-0024 (acceptation du 2026-11-18, proposition du 2026-11-15), ADR-0044 (décisions D-1 à D-7 du 2026-11-29), ADR-0051 (proposition et acceptation du 2026-12-11, réponses Q-1 à Q-3)
- **Remplace** : [ADR-0024](archive/0024-profils-de-veille-extensibles.md), [ADR-0044](archive/0044-catalogue-de-sujets-suivables.md), [ADR-0051](archive/0051-un-profil-de-veille-affiche-a-la-fois.md)
- **Remplacé par** : —

## Context

ARGOS couvre deux publics : les **développeurs** (failles, versions, fins de support, rapprochés des projets par SBOM, [BE-0058](BE-0058-veille-des-vulnerabilites-modele-osv-sbom-correlation.md)) et les **experts métier** (textes réglementaires rattachés aux domaines et modules produits, avec validation, [ADR-0018](archive/0018-veille-reglementaire-mkp.md)). Le porteur du projet demande que chaque utilisateur puisse choisir **un ou plusieurs profils d'utilisation** et que d'autres publics puissent être servis ensuite. Chacun a ses sources, son vocabulaire, ses « objets suivis » et sa façon de juger qu'une information le concerne.

| Profil | Ce qu'il suit | Ce qui le concerne |
|---|---|---|
| Développeur | failles, versions, fins de support, écosystème IA | composants de ses projets (SBOM, PURL) |
| Expert métier | textes officiels, normes déclaratives | domaines et modules produits (dictionnaire métier) |
| Artiste | appels à projets, aides publiques, droit d'auteur, statut social | discipline, territoire, échéances de candidature |
| Comédien (exemple) | castings, convention collective, intermittence, formations | spécialités, région, agenda |
| Politique (exemple) | agenda des assemblées, textes déposés, Journal officiel, rapports publics | thèmes, commissions, territoires |

ARGOS est un produit ouvert à tous les publics, porté à titre personnel ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)) : ces profils sont dans la cible du produit.

Trois faits complètent le besoin :

- Les abonnements personnels suivent déjà des technologies, paquets ou sources hors des projets de l'équipe (ABO-04), mais chaque personne doit composer ses filtres. Le porteur demande des vignettes « Suivre » / « Ne plus suivre » pour des sujets comme OpenJDK, Java ou Python, avec des propositions dans plusieurs domaines (développement, cinéma, musique).
- Le porteur demande de passer d'un profil à l'autre par une liste déroulante à gauche de la barre, sans vue d'ensemble (2026-12-11) ; la liste est absente quand un seul profil est actif. Les abonnements personnels s'ajoutent à la veille de tous les profils (ABO-04) : sans rattachement, ils paraîtraient avec chacun.
- Le client desktop publié embarque l'IHM et lit l'union des profils sans en nommer : le contrat REST ne doit pas casser. Le calendrier des sorties ne relie une technologie à un produit endoflife.date que par le référentiel d'un espace ([`CalendrierSorties`](/argos-server/src/main/java/io/argos/releaseradar/CalendrierSorties.java)).

### Critères de décision

1. Ajouter un profil sans modifier le cœur ni les profils existants.
2. Un seul profil est affiché, dans « Ma veille » comme dans « Actualités ».
3. L'activation reste cumulable : alertes, digests et notifications portent sur tous les profils actifs.
4. Le profil affiché est le même sur le portail web et le desktop d'un compte.
5. Le rapprochement reste déterministe et explicable pour chaque profil ; l'IA résume, elle ne décide pas.
6. Un profil ne donne jamais de droit d'accès ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md), exigences `ABO-05` et `PRF-05`).
7. Les garde-fous propres à un domaine (validation par un expert, neutralité, absence d'avis juridique) sont portés par le profil et appliqués partout.
8. Les clients desktop déjà installés continuent de fonctionner.
9. Suivre un sujet sans aucun réglage ; une correction de sujet s'applique à tous ses abonnés sans migration.
10. Aucune information sur les autres comptes au-delà d'un agrégat.
11. Réutiliser les abonnements, les profils et le calendrier existants plutôt qu'un mécanisme parallèle.

### Alternatives

- **Profils codés en dur dans le produit** — chaque nouveau public modifie le cœur et les conditions se dispersent dans le code ; viole le critère 1.
- **Une instance d'ARGOS par public** — isolation forte, mais cumul de deux profils impossible et exploitation multipliée.
- **Profils décrits en langage naturel, rapprochement confié à l'IA** — création rapide, mais rapprochement non déterministe, coûteux et difficile à auditer ; viole le critère 5.
- **Filtre de profil dans l'IHM** — la veille est paginée par le serveur : les pages, le total et le sommaire deviennent faux, et un élément qu'un seul abonnement retient ne porte aucun profil ; viole le critère 2.
- **Un seul profil actif par utilisateur** — changer de profil couperait les alertes de l'autre ; viole les critères 3 et 8.
- **Sujets = abonnements d'équipe préremplis** — liés à un espace, inadaptés à un suivi personnel ; filtres recopiés, donc périmés à chaque correction ; critère 9 non tenu.
- **Table de sujets éditable dans l'IHM** — nouveaux sujets sans nouvelle version, mais écran d'administration et validation à construire, sources non vérifiées, contraire au catalogue tenu par l'exploitant (D-1).

## Decision

### Profils de veille

1. Un **profil de veille** est un pack déclaratif versionné, enregistré dans le module `catalog`. Son manifeste donne : identifiant, libellés, catégories de sources et connecteurs utilisés, rubriques et types de signaux, types d'objets suivis, stratégies de rapprochement, garde-fous, libellés par mise en page. Le catalogue liste les profils disponibles.
2. Un utilisateur active **au moins un** profil et peut en cumuler plusieurs. Ses profils actifs sont une préférence du module `workspace`. Une équipe peut proposer des profils par défaut à ses membres.
3. Les packs initiaux sont `developpeur` et `expert-metier` ; ils reprennent sans changement les comportements de [BE-0058](BE-0058-veille-des-vulnerabilites-modele-osv-sbom-correlation.md) et d'[ADR-0018](archive/0018-veille-reglementaire-mkp.md). Le profil `artiste` est publié au catalogue (`argos.catalogue.profils.manifestes`, `catalog/profils/artiste.json`). `comedien` et `politique` sont des exemples de packs futurs, non engagés : chacun demandera son changement OpenSpec, une revue de ses sources (licences, conditions d'usage) et, s'il concerne des personnes, une analyse avec le DPO.
4. Les signaux gardent un noyau commun (identifiant, source, dates, provenance, gravité, empreinte, [BE-0058](BE-0058-veille-des-vulnerabilites-modele-osv-sbom-correlation.md)) ; un pack ajoute ses rubriques et ses attributs propres sans modifier le noyau.
5. `impact-engine` exécute les stratégies de rapprochement déclarées par les profils actifs, composants Java derrière un contrat commun. Chaque stratégie est déterministe et produit un niveau de confiance explicable.
6. Un profil ne modifie jamais les autorisations : la visibilité des données internes reste décidée par RBAC + RLS. Le mot « profil » désigne un type de veille, non un rôle d'autorisation.
7. Les garde-fous d'un profil s'appliquent avant toute diffusion, dans toutes les mises en page et via MCP. Exemples : validation obligatoire par un expert (`expert-metier`) ; pour un futur profil politique, sources institutionnelles, pluralité des sources et aucune recommandation ni classement partisan produit par l'IA.
8. Les profils et les mises en page ([ARCH-0023](ARCH-0023-mises-en-page-selectionnables.md)) sont indépendants : tout profil s'affiche dans toute mise en page.

### Affichage d'un profil à la fois

9. « Ma veille » et « Actualités » affichent un seul profil à la fois. Le profil affiché est une préférence du compte ; sans choix valable, le premier profil actif dans l'ordre du catalogue s'applique.
10. `GET /api/v1/me/veille` et `GET /api/v1/me/actualites` acceptent un paramètre facultatif `profil`. Un profil inactif ou inconnu est refusé (400 `DONNEE_INVALIDE`). Sans paramètre, la lecture est l'union des profils actifs, sans doublon.
11. Chaque abonnement `PERSONAL` est rattaché à exactement un profil, que son propriétaire peut changer. Sans profil choisi, c'est celui de l'objet suivi, actif ou non (profil du sujet, `culture` pour une entité, `emploi` pour un baromètre), sinon `developpeur` s'il est actif, sinon le premier profil actif. Un abonnement `TEAM` n'en a aucun : socle commun, il paraît avec chaque profil dans « Actualités » et n'entre pas dans « Ma veille », hormis les versions et fins de support des sujets suivis par l'équipe, que le profil `developpeur` range dans ses rubriques (PRF-15-S4).
12. Un profil désactivé garde ses abonnements personnels. Ils restent masqués jusqu'à sa réactivation, et « Mes abonnements » le signale. Il en va de même d'un abonnement créé alors que son profil est inactif.
13. Alertes, digests, notifications du poste et outils MCP portent sur tous les profils actifs.

### Catalogue de sujets suivables

14. Un sujet est une fiche JSON du catalogue (`catalog/sujets/*.json`), validée au démarrage : identifiant stable, libellé, description, catégorie, profil de veille, icône neutre d'ARGOS, critères (technologies, paquets, sources, produits du calendrier) et, pour une source partagée, une règle de sélection vérifiée sur des exemples pertinents et hors sujet. Le catalogue est tenu par l'exploitant.
15. Suivre un sujet crée un abonnement personnel au filtre `SUJET=<identifiant>`, résolu à chaque restitution selon la fiche courante, et active le profil du sujet. Ne plus le suivre supprime cet abonnement.
16. Un élément retenu par plusieurs sujets est restitué une fois avec tous ses motifs ; les échéances d'un sujet à plusieurs produits nomment leur produit.
17. Le calendrier des sorties fournit les échéances des produits désignés par les fiches sans passer par le référentiel d'un espace ; cette règle reste celle du radar et de la dette de version.
18. Le nombre de personnes qui suivent un sujet est un agrégat calculé en base, restitué à partir de 5.
19. Les sujets n'accordent aucun droit et ne remplacent pas le socle d'équipe ; un sujet couvert par l'équipe est affiché « Inclus ». Les icônes sont des pictogrammes neutres embarqués, sans logo de marque.

Périmètre : modules `catalog`, `workspace` (préférences), `impact-engine`, API `/api/v1/me/*`, MCP, IHM. Hors périmètre : les propositions « Pour vous » et le profil `culture` (sources cinéma et musique), traités par des changements propres.

## Do's and Don'ts

### Do

- Ajouter un public par un nouveau pack de profil et, si besoin, une nouvelle stratégie de rapprochement.
- Déclarer des stratégies de rapprochement déterministes, à confiance explicable.
- Filtrer par profil côté serveur, pour que les pages, le total et le sommaire restent exacts.
- Rattacher chaque abonnement `PERSONAL` à exactement un profil, quelle que soit la voie de création.
- Faire porter les alertes, digests, notifications et outils MCP sur tous les profils actifs.
- Déclarer chaque sujet par une fiche JSON de `catalog/sujets/` et chaque fiche déclarée dans `argos.catalogue.<catalogue>.fiches` par un fichier de `src/main/resources/catalog/<catalogue>/`.
- Calculer le nombre de personnes qui suivent un sujet en base et ne le restituer qu'à partir de 5.

### Don't

- Ne pas coder un profil en dur dans le cœur.
- Ne pas confier le rapprochement d'un profil à l'IA.
- Ne pas tirer une autorisation d'un profil, d'un sujet ou d'un suivi.
- Ne pas filtrer par profil dans l'IHM une veille paginée par le serveur.
- Ne pas casser le contrat REST sans paramètre `profil` : il restitue l'union.
- Ne pas rattacher un abonnement `TEAM` à un profil.
- Ne pas recopier les filtres d'un sujet dans les abonnements.
- Ne pas utiliser de logo de marque ni d'image externe pour un sujet.

## Consequences

### Positive

- ARGOS est une plateforme de veille générique, dont la veille technique et la veille réglementaire sont les deux premiers usages.
- Un même utilisateur peut être à la fois développeur et expert métier ; chaque profil a sa veille, sans mélange de domaines.
- Les garde-fous propres à chaque domaine sont explicites et testables.
- Le filtre appliqué par le serveur garde exacts la pagination, le total et le sommaire ; une version du desktop qui ne nomme pas de profil garde l'union.
- Un clic suffit pour suivre une technologie ; les rubriques « Nouvelles versions » et « Fins de support » du profil `developpeur` sont alimentées pour les sujets suivis ; de nouveaux sujets et sources s'ajoutent sans changer le mécanisme.

### Negative

- La taxonomie des signaux (dossier v2.4 §8.2) doit être extensible ; les profils futurs exigent de nouveaux connecteurs et parfois de nouvelles stratégies.
- Aucun écran n'affiche d'un coup la veille de tous les profils.
- Chaque voie de création d'un abonnement personnel doit lui donner un profil.
- Un nouveau sujet demande une nouvelle version d'ARGOS ; un sujet retiré laisse des abonnements inertes, signalés à leurs propriétaires.
- Le calendrier des sorties a un second chemin de lecture, à distinguer du radar ; la statistique entre comptes se calcule par une fonction privilégiée.

### Risks

- Un public hors entreprise changerait l'hébergement, la sécurité et le cadre juridique du produit.
- Un abonnement rattaché à un profil désactivé disparaît de l'affichage ; « Mes abonnements » le signale.
- Une source web, personnelle ou d'espace, n'est rattachée à aucun profil : ses actualités paraissent avec chacun. Une source du catalogue suit l'abonnement au sujet qui la désigne.
- Le profil demandé ne fait que restreindre une lecture déjà soumise à la RLS.

## Écarts constatés

- Les profils par défaut proposés par une équipe à ses membres (point 2) ne sont pas implémentés ; seuls les profils par défaut de la plateforme existent (`argos.preferences.profils-par-defaut`).

## Compliance and Enforcement

### Automated Enforcement

- `argos-server/src/test/java/io/argos/catalog/profil/CatalogueProfilsTest.java` : format du manifeste, catalogue publié, ajout d'un profil sans modifier les autres, stratégie non déterministe refusée. `ManifesteArtisteTest`, `ManifesteCultureTest` et `ManifesteEmploiTest` (même dossier) contrôlent les manifestes livrés.
- `argos-server/src/test/java/io/argos/architecture/FichesCatalogueLivreesTest.java` : aucune fiche de catalogue n'est déclarée sous un profil Quarkus et chaque fiche déclarée dans `argos.catalogue.<catalogue>.fiches` existe dans `src/main/resources/catalog/<catalogue>/`.
- `argos-server/src/test/java/io/argos/architecture/PreferencesIsolationTest.java` : les préférences (profils actifs) ne servent jamais à décider d'une autorisation.
- `argos-server/src/test/java/io/argos/catalog/sujet/ValidateurSujetsTest.java`, `CatalogueSujetsTest.java`, `ReglesSelectionSujetsTest.java` : validation des fiches de sujets et des règles de sélection rejouées sur leurs exemples.
- `argos-server/src/test/java/io/argos/catalog/sujet/StatistiquesSujetsTest.java` : nombre de suiveurs calculé et plafonné par la base (seuil de 5), aucun nombre sous le seuil lisible sous le rôle applicatif.
- `argos-server/src/test/java/io/argos/api/veille/VeilleParProfilTest.java` : veille d'un seul profil, profil inactif ou inconnu refusé (PRF-02-S5 à S7).
- `argos-server/src/test/java/io/argos/api/veille/VeilleProfilsTest.java` : union des profils actifs, garde-fous appliqués dans l'API et le serveur MCP.
- `argos-server/src/test/java/io/argos/chain/MigrationV57Test.java` : reprise du profil des abonnements existants sur une base peuplée.
- `argos-server/src/test/java/io/argos/api/OpenApiContractTest.java` : les opérations des préférences et du catalogue sont publiées et la veille par profils expose ses champs.
- `argos-ui/tests/veille-affichee.test.mjs` et `argos-ui/tests/veille-profils.test.mjs` : transposition de « Ma veille » vers les mises en page et présentation par profil dans l'IHM.

### Manual Enforcement

- La revue vérifie qu'un nouveau profil est un pack déclaratif, qu'il ne modifie ni le cœur ni les profils existants et que ses stratégies sont déterministes.
- La revue vérifie que chaque voie de création d'un abonnement personnel lui donne un profil.
- La revue vérifie qu'un nouveau sujet a sa fiche, ses exemples de sélection pour une source partagée et aucune image externe.
- La revue des garde-fous par domaine associe les parties prenantes concernées (MKP, DPO).

## References

- Exigences : PRF-01 à PRF-06, PRF-15, PRF-22 ([`profils-veille`](../../specifications/profils-veille.md)) ; SUJ-01 à SUJ-11 ([spec `catalogue-sujets`](/openspec/specs/catalogue-sujets/spec.md)) ; ABO-04, ABO-05, ABO-10, ABO-14 ([`abonnements-veille`](../../specifications/abonnements-veille.md))
- Changements OpenSpec : `personnaliser-profils-et-affichage` ; [`suivre-des-sujets`](/openspec/changes/archive/2026-12-11-suivre-des-sujets/proposal.md) ; [`afficher-un-profil-a-la-fois`](/openspec/changes/archive/2026-12-12-afficher-un-profil-a-la-fois/design.md) (DC-1 à DC-3) ; `ajouter-profil-artiste`
- Fiches : [`profils-veille`](../../specifications/profils-veille.md) (DF-PRF-1, DF-PRF-2), [`catalogue-sujets`](../../specifications/catalogue-sujets.md) ; [guide d'exploitation des fiches](../../deploiement/fiches-de-sujets.md) ; arc42 [§5.4.4](../arc42/05-vue-blocs.md#544-sujets-suivables-arch-0060--accepté)
- Fichiers source : `argos-server/src/main/java/io/argos/catalog/profil/`, `argos-server/src/main/resources/catalog/profils/`, `argos-server/src/main/resources/catalog/sujets/`, `argos-server/src/main/java/io/argos/api/SignauxAbonnements.java`, `argos-server/src/main/java/io/argos/api/veille/PerimetreVeille.java`, `argos-server/src/main/java/io/argos/releaseradar/CalendrierSorties.java`, [`V57__profil_des_abonnements_et_profil_affiche.sql`](/argos-server/src/main/resources/db/migration/V57__profil_des_abonnements_et_profil_affiche.sql)
- PR : [FTurleque/argos-tech-platform#284](https://github.com/FTurleque/argos-tech-platform/pull/284)
- Remplace : [ADR-0024](archive/0024-profils-de-veille-extensibles.md), [ADR-0044](archive/0044-catalogue-de-sujets-suivables.md), [ADR-0051](archive/0051-un-profil-de-veille-affiche-a-la-fois.md)
