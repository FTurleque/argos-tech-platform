# Univers et médias du cinéma et des séries

Guide de l'exploitant pour les entités suivies du cinéma et des séries ([fiche `entites-suivies`](../../specifications/entites-suivies.md), exigences ENT-04 et ENT-08, changement `2026-12-10-suivre-des-entites-cinema` archivé, [ADR-0045](../../project/history/adr/0045-entites-suivies-par-identifiant-externe.md) `Accepté`). Les univers et les médias sont tenus par l'exploitant seul : aucune interface n'en crée, une fiche est un fichier du dépôt. Les films, séries, personnes, sociétés et plateformes viennent de TMDB et n'ont pas de fiche.

## Fournir la clé de TMDB

1. Obtenir un jeton de lecture de l'API v3 de TMDB sur le compte du porteur du projet (compte gratuit ; conditions d'usage de TMDB à valider avec le porteur, question D-Q24 de la fiche).
2. Écrire `ARGOS_ENTITES_TMDB_CLE=<jeton>` dans `.env` puis redémarrer le serveur ([mettre à jour](synology-et-pc.md#6-mettre-à-jour)). La variable est transmise par `compose.yaml`.
3. Sans clé, aucune requête ne part vers TMDB : la recherche des entités de « Gérer l'actualité » (`#/abonner/actualite`) rend les fiches locales avec la mention « Recherche externe indisponible » et la collecte des sorties ne fait rien. Aucune valeur par défaut ne tient lieu de clé.

Réglages sans variable dans `compose.yaml` (modifiables dans `argos-server/src/main/resources/application.properties`, donc par une nouvelle image) : `argos.entites.tmdb.cadence` (collecte des sorties, 6 h), `argos.entites.medias.cadence` (collecte des flux, 1 h), `argos.entites.reprise-noms.cadence` (reprise des noms normalisés des copies d'entités, 1 h), `argos.entites.tmdb.debit-par-seconde` (20, valeur provisoire, question D-Q23) et `argos.entites.debit.requetes-par-minute` (60 par compte). La valeur `off` d'une cadence désactive la tâche.

## Rédiger une fiche d'univers

Une fiche vit dans `argos-server/src/main/resources/catalog/univers/<identifiant>.json` et est publiée par son identifiant dans `argos.catalogue.univers.fiches` (`application.properties`). `argos-server/src/main/resources/catalog/univers/star-wars.json` sert de modèle.

| Champ | Contenu | Contrôle du démarrage |
|---|---|---|
| `formatFiche` | `1` | seule version acceptée |
| `identifiant` | minuscules, chiffres et tirets, identique au nom du fichier | unique ; jamais réutilisé ni renommé après publication |
| `libelle`, `alias` | nom affiché, autres noms cherchés par la recherche | `libelle` présent, alias non vides |
| `membres` | liste de `{source, id, libelle}` : `tmdb-film`, `tmdb-collection`, `tmdb-serie` ou `tmdb-societe`, et l'identifiant TMDB | au moins un membre ; identifiant TMDB entier positif ; pas de doublon |

- Un identifiant TMDB se lit dans l'adresse de la page de l'œuvre sur le site de TMDB (`/movie/<id>`, `/collection/<id>`, `/tv/<id>`, `/company/<id>`). Il n'est pas deviné : une valeur erronée n'est pas détectée au démarrage, l'univers ne retient alors rien ou le mauvais contenu. Contrôler chaque identifiant sur TMDB avant d'écrire la fiche.
- Les sept univers livrés (`marvel-mcu`, `marvel-adaptations`, `dc`, `star-wars`, `star-trek`, `alien`, `le-seigneur-des-anneaux`) ont une composition provisoire à confirmer par le porteur (question D-Q27).
- Un univers retiré se déclare dans `argos.catalogue.univers.retires` (ligne commentée sous `fiches`) ; il n'est plus publié par le catalogue. [QUESTION] Le sort des abonnements qui le suivent n'est pas prouvé par un test : à vérifier avant un premier retrait.

## Ajouter un média spécialisé

Deux fiches sont livrées et publiées dans `argos.catalogue.medias.fiches` : `argos-server/src/main/resources/catalog/medias/critikat.json` (cinéma) et `argos-server/src/main/resources/catalog/medias/consequence.json` (musique). Un média ne s'ajoute qu'avec l'accord du porteur du projet et des conditions de réutilisation qui permettent de reprendre le titre, le lien et un court extrait (questions Q-1 et E-Q35 de la [fiche](../../specifications/entites-suivies.md)).

1. Vérifier que le média publie un flux RSS ou Atom ; une page sans flux n'est pas collectée (DE-3). Relever l'adresse du flux et celle des conditions de réutilisation du site ; des conditions introuvables, ambiguës ou contraires excluent le média.
2. Écrire `argos-server/src/main/resources/catalog/medias/<identifiant>.json` selon `argos-server/src/test/resources/catalog/medias/media-factice-complet.json` : `formatFiche` (1), `identifiant`, `libelle`, `famille` (`cinema` ou `musique` : thème de « Actualités » où paraissent les articles d'un média suivi), `flux` et `conditions` (adresses http ou https, sans identifiants), et une `regleSelection` si le flux mélange plusieurs sujets (`termesInclus`, `termesExclus`, au moins deux `exemplesPertinents` et deux `exemplesHorsSujet`, rejoués au démarrage).
3. Publier l'identifiant dans `argos.catalogue.medias.fiches`, valider (`mvn -B -f argos-server/pom.xml -P sans-docker clean test -Dtest=ValidateurMediasTest,CatalogueMediasTest`), puis passer par une pull request comme pour une [fiche de sujet](fiches-de-sujets.md#publier).
4. Après la mise à jour, les articles du flux sont collectés à la cadence horaire, résumés à 300 caractères au plus avec la mention « rapporté par », rattachés aux entités suivies sur deux indices au moins et conservés 90 jours (`argos.conservation.articles-medias`). Un flux en erreur laisse les articles déjà collectés.
5. Un rattachement hors sujet se signale par `POST /api/v1/entites/signalements` (rôle d'exploitation) ; le titre signalé complète les exemples hors sujet de la règle du média, à reporter dans la fiche.


## Vérifier

1. `mvn -B -f argos-server/pom.xml -P sans-docker clean test -Dtest=ValidateurUniversTest,ValidateurMediasTest,CatalogueUniversTest`.
2. Au démarrage, les journaux nomment la fiche invalide avec le champ en cause ; un message `catalog/univers/<identifiant>.json : champ « … »` désigne la fiche à corriger ([lire les journaux](synology-et-pc.md#lire-les-journaux-et-les-métriques)).
3. `node scripts/verifier-docs.mjs` si ce guide ou la fiche change.

## Sources externes

- [EXISTANT] TMDB est interrogé une fois par entité suivie et par passage, quel que soit le nombre de comptes qui la suivent (ENT-10), avec un débit local borné.
- [EXISTANT] Les mentions de TMDB et de JustWatch sont des textes, accompagnés du logo de TMDB dessiné en SVG embarqué ; aucune image n'est chargée depuis l'extérieur (CSP `img-src 'self' data:`).
- [QUESTION] Les conditions d'usage de TMDB (usage non commercial, données conservées six mois au plus) ne sont pas tranchées (D-Q24). Le logo exigé est affiché avec la mention (ENT-10).
