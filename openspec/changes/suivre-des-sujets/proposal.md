# Proposition : suivre des sujets depuis un catalogue en vignettes

## Why — Pourquoi

Pour suivre une technologie hors des projets de son équipe, une personne doit aujourd'hui composer elle-même un abonnement personnel et ses filtres ([`abonnements-veille`](/docs/specifications/abonnements-veille.md), ABO-04) [EXISTANT]. Le porteur du projet demande, le 2026-11-29, de proposer des sujets à suivre (OpenJDK, Java, Python…) sous forme de vignettes munies d'un bouton « Suivre » / « Ne plus suivre », sur le modèle de la place de marché des extensions JetBrains, avec des propositions par domaine : développement, cinéma, musique [EXIGENCE]. L'étude du 2026-11-29 retient un catalogue de sujets tenu par l'exploitant, dont chaque suivi crée un abonnement personnel ; ses six questions ont été tranchées le même jour (décisions D-1 à D-6 ci-dessous, complétées par D-7) [DÉCISION]. Le même jour, le porteur fournit un catalogue de 122 sujets en 13 rubriques, six modèles personnalisables et des règles de sélection par famille de sources ; il demande de les intégrer au lot 1 et de les verser au dépôt comme réserve [EXIGENCE]. Ce changement couvre le lot 1 de l'étude : catalogue, page « Découvrir » et sujets de la catégorie Développement.

## What Changes — Changements

- Un catalogue de sujets, décrit par des fiches versionnées dans le dépôt (`catalog/sujets/*.json`) et validé au démarrage, à la manière des profils de veille.
- Une page « Découvrir » dans le portail et le client desktop : onglets par catégorie, recherche, filtre « Suivis », vignettes à deux colonnes avec icône neutre, nom, deux lignes d'information et un bouton à trois états (« Suivre », « Suivi », « Inclus »).
- « Suivre » crée un abonnement personnel portant le nouveau filtre `SUJET` et active le profil du sujet s'il ne l'est pas ; « Ne plus suivre » supprime cet abonnement.
- Le filtre `SUJET` est déplié, à chaque restitution, selon la fiche courante du sujet : technologies, paquets et sources pour les signaux ; produits endoflife.date pour les versions et fins de support.
- « Ma veille » restitue enfin les rubriques « Nouvelles versions » et « Fins de support » déclarées par le profil `developpeur`, pour les produits des sujets suivis.
- Chaque vignette affiche l'activité du sujet sur 30 jours et, à partir de 5 personnes, le nombre de personnes qui le suivent.
- Dix sujets de départ dans la catégorie Développement, aux identifiants du catalogue fourni : `openjdk`, `java`, `python`, `node-js`, `kotlin`, `spring-boot`, `quarkus`, `vue-js`, `postgresql`, `docker`. `java` suit l'évolution du langage et de la JVM (propositions JEP) ; `openjdk` suit le support de chaque distribution du JDK séparément. Aucune source JEP n'est collectée : la fiche `java` suit le produit `openjdk-builds-from-oracle` en attendant la réponse à Q-18.
- Une fiche dont la source est partagée avec d'autres sujets (journal des changements commun, blog multi-produits) déclare une règle de sélection testée sur des publications pertinentes et hors sujet.
- Un élément retenu par plusieurs sujets suivis n'apparaît qu'une fois, avec la liste de ses motifs.
- Le catalogue complet (122 sujets, six modèles, règles de sélection) est versé comme réserve à qualifier : [catalogue-reserve.md](catalogue-reserve.md).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

- `catalogue-sujets` (préfixe `SUJ`) : fiches de sujets, catalogue consultable, suivi et fin de suivi, indicateurs des vignettes, règles de sélection, élément unique avec ses motifs.

### Modified Capabilities — Capacités modifiées

- `abonnements-veille` : ajout d'ABO-10 (filtre `SUJET`).
- `profils-veille` : ajout de PRF-15 (versions et fins de support des sujets suivis dans « Ma veille »).

## Périmètre

### Inclus

- Fiches et validateur du catalogue, dix sujets Développement.
- Filtre `SUJET` dans les abonnements et leur restitution.
- Synchronisation endoflife.date étendue aux produits des sujets du catalogue ; lecture de leurs échéances sans passer par le référentiel d'un espace.
- API `GET /api/v1/sujets`, `POST` et `DELETE /api/v1/sujets/{id}/suivi`.
- Page « Découvrir », vignette dans les quatre mises en page, entrée de navigation.

### Exclu

- Propositions « Pour vous » (lot 2 de l'étude).
- Profil `culture`, sources cinéma et musique, TMDB et MusicBrainz (lot 3 de l'étude).
- Saisie ou proposition de sujets par les utilisateurs (décision D-1).
- Outil MCP de consultation du catalogue.
- Logos de marques et images externes.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur | parcourt le catalogue, suit et ne suit plus des sujets | [EXIGENCE] — demande du 2026-11-29 |
| Exploitant | rédige et publie les fiches de sujets | [DÉCISION] — D-1 |
| Administrateur d'espace | ses abonnements d'équipe rendent un sujet « Inclus » pour les membres | [EXISTANT] — ABO-03, ABO-06 |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Vignettes avec bouton Suivre / Ne plus suivre, propositions par domaine | [EXIGENCE] | demande du porteur du projet, 2026-11-29 (capture de la place de marché JetBrains) |
| D-1 : catalogue tenu par l'exploitant seul | [DÉCISION] | porteur du projet, 2026-11-29 (question Q1 de l'étude) |
| D-2 : sujets de départ Développement : OpenJDK, Java, Python, Node.js, Kotlin, Spring Boot, Quarkus, Vue.js, PostgreSQL, Docker | [DÉCISION] | porteur du projet, 2026-11-29 (Q2) |
| D-3 : nombre de personnes affiché à partir de 5 | [DÉCISION] | porteur du projet, 2026-11-29 (Q3) |
| D-4 : « Ne plus suivre » supprime l'abonnement | [DÉCISION] | porteur du projet, 2026-11-29 (Q4) |
| D-5 : propositions par règles simples, sans IA | [DÉCISION] | porteur du projet, 2026-11-29 (Q5) ; lot 2 |
| D-6 : profil `culture` distinct, TMDB tant qu'Argos reste non commercial | [DÉCISION] | porteur du projet, 2026-11-29 (Q6) ; lot 3 |
| D-7 : identifiants des sujets, séparation `java` (JEP) / `openjdk` (support par distribution), règle de sélection par vignette pour une source partagée, élément unique avec ses motifs | [DÉCISION] | catalogues fournis par le porteur du projet le 2026-11-29 et demande d'intégration au lot 1 du même jour |
| Q-1 : `openjdk` suit `eclipse-temurin` et `openjdk-builds-from-oracle`, sans autre distribution | [DÉCISION] | porteur du projet, 2026-12-10 |
| Q-4 : `java`, `python` et `node-js` ne déclarent aucun critère `technologies` ; ils gardent leurs produits du calendrier et des paquets précis  | [DÉCISION] | porteur du projet, 2026-12-10 |
| Q-3 : les sources éditoriales des sujets sont collectées et branchées, comme sources web de portée `CATALOGUE` visibles des seuls comptes qui suivent leur sujet (SUJ-12, conception D6) | [DÉCISION] | porteur du projet, 2026-12-10 ; ADR-0050 (Proposé) |
| `quarkus` collecte le blog Quarkus (CC BY 3.0) ; la source de `python` (CC BY-NC-SA 3.0, non permissive) est déclarée inactive ; `node-js` n'a pas de source | [QUESTION] Q-23 | décision recommandée de l'implémentation, réversible par le catalogue des sources éditoriales ; ADR-0021, ADR-0025 |
| `java`, sans autre critère que le validateur admette vide, suit le produit `openjdk-builds-from-oracle` | [QUESTION] Q-18 | décision recommandée de l'implémentation, réversible par la fiche ; en tension avec D-7 |
| Abonnement personnel libre, suppression distincte de la suspension | [EXISTANT] | ABO-04, ABO-08 ; `argos-server/src/main/java/io/argos/api/SubscriptionResource.java` |
| Filtres interprétés : `TECHNOLOGY`, `PACKAGE`, `SOURCE`, `PROJECT` ; `VENDOR`, `THEME`, `DOMAIN`, `SEVERITY` ignorés | [EXISTANT] | `argos-server/src/main/java/io/argos/api/SignauxAbonnements.java` |
| « Ma veille » ne restitue que les catégories `avis-securite` et `textes-officiels` | [EXISTANT] | `argos-server/src/main/java/io/argos/api/veille/VeilleProfilsResource.java` |
| Rubriques `versions` et `fins-de-support` déclarées par le profil `developpeur` | [EXISTANT] | `argos-server/src/main/resources/catalog/profils/developpeur.json` |
| Une technologie n'a d'échéances que par le référentiel d'un espace demandé | [EXISTANT] | `argos-server/src/main/java/io/argos/releaseradar/CalendrierSorties.java` |
| CSP du portail : images d'Argos seulement | [EXISTANT] | en-tête `Content-Security-Policy` servi par Argos (`img-src 'self' data:`) |

## Écarts constatés

- Le profil `developpeur` déclare des rubriques « Nouvelles versions » et « Fins de support » que « Ma veille » ne remplit pas : ce changement les remplit pour les sujets suivis (PRF-15). Pour les composants des projets, l'écart reste ouvert, hors périmètre.

## Impact

- **Composants** (noms de arc42 §5) : Vue.js 3 SPA (page « Découvrir », vignette) ; Client desktop Electron (même page, sans code propre) ; Quarkus Backend : `catalog` (fiches de sujets), `workspace` (abonnements), `release-radar` (synchronisation et lecture par produit), `api` (catalogue, suivi, « Ma veille » pour les versions et fins de support de PRF-15).
- **Contrats d'interface** : trois opérations REST nouvelles ; type de filtre `SUJET` accepté par `POST /api/v1/subscriptions`.
- **Données et persistance** : aucune table pour les fiches (fichiers du dépôt) ; une table de statistiques des sujets (activité, nombre de personnes), recalculée par une tâche planifiée ; une migration Flyway.
- **Sécurité, confidentialité, droits** : suivre n'accorde aucun droit (ABO-05) ; le nombre de personnes est un agrégat sur l'instance, masqué sous 5 ; aucune image externe ; contenu des sources toujours non fiable (WEB-04).
- **Exploitation et observabilité** : dix produits de plus dans la synchronisation quotidienne d'endoflife.date ; fraîcheur visible avec celle des autres produits.
- **Documentation durable à mettre à jour** : nouvelle fiche [`catalogue-sujets.md`](/docs/specifications/catalogue-sujets.md) et registre des capacités ; fiches `abonnements-veille` et `profils-veille` ; arc42 §5 ; inventaire des diagrammes ; guide d'exploitation (rédiger une fiche de sujet).
- **ADR** : [ADR-0044](/docs/architecture/adr/0044-catalogue-de-sujets-suivables.md) (Accepté), qui précise ADR-0024 (profils de veille) ; [ADR-0050](/docs/architecture/adr/0050-sources-editoriales-des-sujets.md) (Proposé), sources éditoriales des sujets.

## Conception requise

complète — nouvelle capacité, nouveau filtre interprété dans la restitution existante, nouvelle lecture du calendrier hors référentiel d'espace, statistique agrégée entre comptes sous RLS.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Distributions retenues pour `openjdk` et identifiants endoflife.date des autres sujets (par exemple `eclipse-temurin`, `openjdk-builds-from-oracle`) : à confirmer à l'implémentation contre `https://endoflife.date/api/v1/products` | répondue le 2026-12-10 : `eclipse-temurin` et `openjdk-builds-from-oracle` seulement [DÉCISION] ; identifiants vérifiés ([réserve](catalogue-reserve.md#identifiants-endoflifedate)) | exploitant |
| Q-2 | Mode de collecte de chaque source candidate du catalogue (flux RSS ou Atom, page surveillée, API) et conditions de réutilisation : à qualifier avant d'activer la vignette | répondue le 2026-12-09 : conditions lues ; `quarkus` (CC BY 3.0) active, `python` (CC BY-NC-SA 3.0) inactive en attente de Q-23, `node-js` et les autres écartées ([réserve](catalogue-reserve.md#sources-éditoriales-candidates-q-2)) | exploitant |
| Q-3 | Identification d'une source de catalogue dans `criteres.sources` : `SignalQueries` compare ce champ aux identifiants de connecteurs de signaux, qu'un blog ou un flux de sujet n'a pas (détail dans [catalogue-reserve.md](catalogue-reserve.md)) | répondue le 2026-12-10 : collecter et brancher les sources éditoriales [DÉCISION] ; critère `sourcesEditoriales` distinct de `sources`, SUJ-12, ADR-0050 (Proposé) | porteur du projet |
| Q-4 | Portée des critères `technologies` de `java`, `python` et `node-js` (écosystème entier d'après `SignalQueries`) | répondue le 2026-12-10 : les trois fiches ne déclarent aucun critère `technologies`, seulement des produits du calendrier et des paquets précis [DÉCISION] ; produit de `java` : Q-18 | porteur du projet |
| Q-18 | Produit du calendrier de `java` : `openjdk-builds-from-oracle`, partagé avec `openjdk`, attribue au sujet `java` les fins de support d'une seule distribution, ce que D-7 sépare (`java` pour les JEP, `openjdk` pour le support par distribution). Confirmer ce produit (et amender D-7), retirer `java` du catalogue tant qu'aucune source JEP n'existe, ou choisir un autre produit ou des paquets précis | non : `java` suit `openjdk-builds-from-oracle` en attendant (décision recommandée, réversible par la fiche) | porteur du projet |
| Q-23 | Source éditoriale de `python` : le blog Python Insider est sous CC BY-NC-SA 3.0, licence non commerciale à partage à l'identique, hors des licences permissives admises sans décision ; la source est déclarée inactive | non : l'activer, ou la retirer du catalogue | porteur du projet |
