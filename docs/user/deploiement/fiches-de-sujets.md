# Rédiger, vérifier et publier une fiche de sujet

Guide de l'exploitant pour le catalogue des sujets suivables ([fiche `catalogue-sujets`](../../specifications/catalogue-sujets.md), exigences SUJ-01, SUJ-08 et SUJ-09, changement `suivre-des-sujets` archivé le 2026-12-11, [ARCH-0060](../../architecture/adr/ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md) `Accepté`). Le catalogue est tenu par l'exploitant seul (décision D-1 du porteur du projet) : aucune interface ne crée un sujet, une fiche est un fichier du dépôt.

## Ce que fait une fiche

- Une fiche décrit un sujet : un nom, une phrase, une catégorie, un profil de veille, une icône et des critères. Elle vit dans `argos-server/src/main/resources/catalog/sujets/<identifiant>.json`, dont le nom de fichier est l'identifiant du sujet.
- Elle est publiée par son identifiant dans `argos.catalogue.sujets.fiches` (`argos-server/src/main/resources/application.properties`, ligne des dix sujets de départ). Un fichier absent de cette liste n'est pas publié.
- Le serveur lit et valide toutes les fiches au démarrage (`CatalogueSujets`, `ValidateurSujets`) : une fiche invalide empêche le démarrage, avec un message qui nomme le fichier et le champ. Les fiches sont dans l'image : publier ou corriger une fiche demande une nouvelle image, donc un redémarrage ([mettre à jour](synology-et-pc.md#6-mettre-à-jour)).
- Un abonné ne stocke que l'identifiant du sujet : une fiche corrigée s'applique à tous ses abonnés, sans migration (ABO-10-S1).

## Rédiger la fiche

| Champ | Contenu | Contrôle du démarrage |
|---|---|---|
| `formatFiche` | `1` | seule version acceptée |
| `identifiant` | minuscules, chiffres et tirets (`node-js`), identique au nom du fichier | unique dans le catalogue ; jamais réutilisé ni renommé après publication (un renommage change le libellé, pas l'identifiant) |
| `libelle`, `description` | nom affiché, une phrase affichée sur la vignette | présents |
| `categorie` | `developpement` ; une autre catégorie n'a pas d'onglet dans l'IHM (Q-15) | minuscules et tirets |
| `profil` | profil de veille qui restitue le sujet, par exemple `developpeur` | publié au catalogue des profils (`argos.catalogue.profils.manifestes`) |
| `icone` | `langage`, `framework`, `base-de-donnees`, `outil`, `film` ou `musique` | nom de `argos-server/src/main/resources/catalog/icones-sujets.json` |
| `motsCles` | mots cherchés par la recherche de « Gérer ma veille » et la section « Sujets à suivre » de « Recherche », facultatif | — |
| `criteres` | `technologies`, `paquets`, `sources`, `produitsCalendrier`, `sourcesEditoriales` : au moins une valeur au total | voir ci-dessous |
| `regleSelection` | facultative, obligatoire pour une source partagée | voir « Source partagée » |

Les dix fiches publiées (`openjdk`, `java`, `python`, `node-js`, `kotlin`, `spring-boot`, `quarkus`, `vue-js`, `postgresql`, `docker`) servent de modèles ; `argos-server/src/main/resources/catalog/sujets/python.json` est la plus simple.

### Critères

- `technologies` : valeur de la technologie, comme le filtre `TECHNOLOGY` d'un abonnement. Une technologie qui correspond à un écosystème de paquets (`java`, `python`, `node`) désigne les avis de l'écosystème entier, non ceux du seul produit : `java`, `python` et `node-js` ne la déclarent pas et s'en tiennent à leurs produits du calendrier et à des paquets précis ([DÉCISION] du porteur du projet, 2026-12-10).
- `paquets` : PURL sans version (`pkg:maven/io.quarkus/quarkus-core`), comme le filtre `PACKAGE` ; une PURL illisible est refusée.
- `sources` : identifiants de connecteurs de signaux, comme le filtre `SOURCE` (par exemple `OSV`) ; les dix fiches laissent `sources` vide.
- `sourcesEditoriales` : identifiants de sources du catalogue des sources éditoriales, `argos-server/src/main/resources/catalog/sources-editoriales.json` (SUJ-12, ADR-0050). Chaque source y déclare son `identifiant`, son `libelle` (éditeur et licence, cité avec chaque article dans « Actualités »), l'`adresse` `https` de son flux RSS ou Atom et `active`. Une source n'est active que sous une licence permissive, ou avec l'accord du porteur du projet ; ses conditions de réutilisation sont lues avant de l'écrire (Q-2). Au démarrage, Argos collecte chaque source active désignée par une fiche publiée, une fois pour l'instance, et retire les autres ; ses articles ne paraissent qu'aux comptes qui suivent le sujet. Une source n'est désignée que par une fiche ; le démarrage échoue sur une source inconnue ou une adresse qui n'est pas `https`. `quarkus` désigne `quarkus-blog` (active) ; `python` désigne `python-insider`, inactive : le porteur du projet ne l'active pas (Q-23). La propriété `argos.catalogue.sources-editoriales.synchronisation-active=false` suspend la synchronisation au démarrage, sans supprimer les sources en place ; `compose.yaml` ne la transmet pas, comme `argos.catalogue.sujets.retires` (Q-13). Une source éditoriale n'est déclarée `active` que sous une licence permissive ou admise par le porteur du projet ; sinon `active` vaut `false` et son libellé porte l'éditeur et la licence.
- `produitsCalendrier` : identifiants de produits d'endoflife.date, dont les sorties, correctifs et fins de support alimentent les rubriques « Nouvelles versions » et « Fins de support » de « Ma veille » (PRF-15). Chaque produit est une valeur contrôlée contre `https://endoflife.date/api/v1/products` avant d'écrire la fiche (liste des cycles non vide) ; une valeur inventée ou erronée n'est pas détectée au démarrage, le produit passe `EN_ERREUR` à la première synchronisation. Un sujet qui regroupe plusieurs distributions liste chacune : `openjdk` porte `eclipse-temurin` et `openjdk-builds-from-oracle`, et eux seuls ([DÉCISION] du porteur du projet, 2026-12-10) ; chaque échéance nomme sa distribution (SUJ-11). Deux fiches peuvent partager un produit : `java` suit `openjdk-builds-from-oracle` (Q-18), et une échéance retenue par les deux sujets paraît une fois, avec tous les sujets suivis qui l'ont retenue (SUJ-10, `VeilleProfilsTest#suj10S1UneSeuleEcheancePourDeuxSujets`).
- Une valeur que les sources du dépôt ne donnent pas (flux, identifiant de produit, licence) n'est pas devinée : elle devient une question ouverte, comme celles du [catalogue de réserve](/openspec/changes/archive/2026-12-11-suivre-des-sujets/catalogue-reserve.md).

### Source partagée

Une source qu'au moins deux fiches déclarent dans `criteres.sources` impose à chacune une `regleSelection` (SUJ-01-S5, SUJ-09) : sans elle, le démarrage échoue. La règle contient :

- `rubriquesSource` : rubriques que le sujet lit. Un signal ne porte pas de rubrique propre : la règle compare la source du signal (Q-5) ;
- `termesInclus` : un terme au moins figure dans le titre d'une publication retenue ;
- `termesExclus` : un terme présent dans le titre écarte la publication ;
- `exemplesPertinents` et `exemplesHorsSujet` : au moins deux de chaque, chacun avec `rubrique` et `titre`, relevés sur des publications réelles. Par exemple, dans `ReglesSelectionSujetsTest`, une annonce Copilot qui mentionne GitHub appartient à `github-copilot` et est écartée de `github-actions`.

La comparaison ignore la casse et les accents et porte sur des mots entiers. Chaque exemple est rejoué à chaque démarrage : un exemple pertinent écarté ou un exemple hors sujet retenu échoue en nommant la fiche et l'exemple (SUJ-09-S2, S5). Une source propre à un seul sujet peut se dispenser de règle (SUJ-09-S3).

### Icône

Une icône est un nom commun au serveur et à l'IHM. Ajouter une icône demande de l'inscrire dans `argos-server/src/main/resources/catalog/icones-sujets.json` et de dessiner son tracé dans `argos-ui/src/mises-en-page/icones-sujets.ts` ; `argos-ui/tests/icones-sujets.test.mjs` échoue si les deux listes diffèrent. Les icônes sont des pictogrammes neutres : aucun logo de marque, aucune image externe (SUJ-07).

## Vérifier

1. Valider les fiches et rejouer les règles de sélection, sans Docker :
   `mvn -B -f argos-server/pom.xml -P sans-docker clean test -Dtest=ValidateurSujetsTest,CatalogueSujetsTest,ReglesSelectionSujetsTest`.
   `CatalogueSujetsTest` charge les fiches réelles listées par `argos.catalogue.sujets.fiches` et rejoue leurs exemples ; `ValidateurSujetsTest` fixe les refus (SUJ-01-S2, S3, S5, SUJ-09-S2, S4, S5).
2. Mettre à jour les tests qui nomment les dix sujets de départ quand l'ensemble change : `SUJETS_DE_DEPART` de `CatalogueSujetsTest`, `SujetsResourceTest` (`suj02S1OngletDeveloppement`, `suj02S2Recherche`, `paginationAuFormatCommun`) et `e2e/tests/sujets.spec.ts`.
3. Si une icône est ajoutée : `npm --prefix argos-ui test`.
4. Vérifier le démarrage et l'API avec Docker : `mvn -B -f argos-server/pom.xml clean test -Dtest=SujetsResourceTest`.
5. Lancer les contrôles de documentation si ce guide ou une fiche de capacité change : `node scripts/verifier-docs.mjs`.

Le profil `integration-continue` de Maven ne passe pas en local sans JDK 17 : la suite complète est celle de la CI.

## Publier

1. Ajouter le fichier `catalog/sujets/<identifiant>.json` et son identifiant à `argos.catalogue.sujets.fiches`, dans une pull request.
2. Faire passer la CI, E2E compris, puis fusionner.
3. Mettre à jour l'instance ([mettre à jour](synology-et-pc.md#6-mettre-à-jour)) : au redémarrage, le sujet figure dans l'onglet de sa catégorie de « Gérer ma veille » (`#/abonner/veille`, menu « S'abonner ») pour tout utilisateur connecté.
4. Contrôler les journaux au démarrage : la ligne « Catalogue des sujets : N sujet(s) publié(s) » donne le nombre de sujets ([lire les journaux](synology-et-pc.md#lire-les-journaux-et-les-métriques)). Un message `catalog/sujets/<identifiant>.json : champ « … »` désigne la fiche à corriger.

Délais après la publication :

- Les indicateurs de la vignette (éléments des 30 derniers jours, nombre de personnes à partir de 5) sont absents jusqu'au prochain recalcul de la tâche `argos-statistiques-sujets`, à 05:30 par défaut (`ARGOS_SUJETS_STATISTIQUES_CRON`, `off` la désactive). Un recalcul en échec garde les valeurs précédentes et se retente au passage suivant.
- Les produits de `produitsCalendrier` rejoignent la synchronisation de la tâche quotidienne du radar (`argos-radar-quotidien`, 06:00 par défaut) ; leurs échéances n'apparaissent dans « Ma veille » des personnes qui suivent le sujet qu'après cette synchronisation. L'état de fraîcheur de chaque produit (`A_JOUR` ou `EN_ERREUR`, avec son motif) est restitué dans le champ `calendrier` de `GET /api/v1/me/veille` pour les produits des sujets suivis ; un produit `EN_ERREUR` garde ses échéances connues.

## Corriger une fiche

Corriger les critères, la description ou la règle suit les mêmes étapes que la publication. L'effet est immédiat à chaque restitution pour tous les abonnés, sans migration : aucun abonnement n'est modifié (ABO-10-S1). Un identifiant ne change jamais.

## Retirer une fiche (SUJ-08)

1. Retirer l'identifiant de `argos.catalogue.sujets.fiches`, ou l'ajouter à `argos.catalogue.sujets.retires` (ligne commentée sous `fiches`, identifiants séparés par des virgules) ; le fichier peut rester dans le dépôt.
2. Mettre à jour l'instance. `compose.yaml` ne transmet pas `argos.catalogue.sujets.retires` au conteneur : le retrait passe par une nouvelle image (Q-13).
3. Effet : le sujet n'est plus listé, ne se suit plus (404) et ne retient plus aucun élément. Les abonnements des personnes qui le suivaient sont conservés, inertes : `GET /api/v1/subscriptions` les signale par `sujetsRetires`. La page « Mes abonnements » nomme le sujet retiré sur la ligne de l'abonnement ; les personnes concernées le suppriment depuis cette page.
4. Les indicateurs d'un sujet retiré disparaissent au recalcul suivant. Un sujet retiré peut être publié de nouveau par la même fiche : les abonnements inertes reprennent effet.

Retirer un sujet ne supprime aucune donnée de la base : les abonnements sont ceux des utilisateurs et ne sont jamais purgés par une publication.

## Quotas et sources externes

- [EXISTANT] Le catalogue ne collecte rien : une fiche ne branche aucune source nouvelle. Le seul appel sortant lié aux fiches est la synchronisation d'endoflife.date, déjà employée par le radar ([`radar-standards`](../../specifications/radar-standards.md)).
- [EXISTANT] `GET /api/v1/sujets` et les routes de suivi sont limitées par compte (`argos.sujets.debit.requetes-par-minute`, 60 par minute dans `application.properties`) ; la valeur n'est pas fixée par une source du changement et `compose.yaml` ne l'expose pas (Q-14).
- [QUESTION] Aucun quota de suivi par compte n'existe : une personne peut suivre tous les sujets publiés.
