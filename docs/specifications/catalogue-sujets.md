# Fiche capacité : `catalogue-sujets`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `SUJ` |
| Spec de référence | [`/openspec/specs/catalogue-sujets/spec.md`](/openspec/specs/catalogue-sujets/spec.md) (SUJ-01 à SUJ-16) |
| Changement archivé du 2026-12-18 | [`filtrer-recherche-entites-en-base`](/openspec/changes/archive/2026-12-18-filtrer-recherche-entites-en-base/specs/catalogue-sujets/spec.md) (SUJ-14 : texte cherché compté sans accents) |
| Changements archivés du 2026-12-12 | [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/proposal.md) (SUJ-02, SUJ-05 et SUJ-07 modifiées : page « Gérer ma veille » ; SUJ-13) |
| Changement archivé du 2026-12-11 | [`suivre-des-sujets`](/openspec/changes/archive/2026-12-11-suivre-des-sujets/proposal.md) (SUJ-01 à SUJ-12, ABO-10, PRF-15) |
| Lots suivants | étude du 2026-11-29 (propositions « Pour vous », profil `culture`) : aucun changement ouvert |
| Changement archivé du 2026-12-27 | [`aligner-motifs-et-refus-du-catalogue-de-sujets`](/openspec/changes/archive/2026-12-27-aligner-motifs-et-refus-du-catalogue-de-sujets/proposal.md) (SUJ-01 à SUJ-06, SUJ-10 et SUJ-14 modifiées, SUJ-15, SUJ-16) |
| Statut de la capacité | livrée : serveur, page « Gérer ma veille » (`#/abonner/veille`), dix fiches de la catégorie Développement et affichage dans l'IHM des sujets suivis, des échéances de produits et des sujets retirés existent ; l'E2E prouve suivre et ne plus suivre depuis « Gérer ma veille », sans image externe (SUJ-03-S1, SUJ-04-S1, SUJ-07-S1, tâche 7.4) ; la qualification des sources (tâche 2.2) est prouvée par la recette du 2026-12-11 sur l'installation du porteur : les dix produits des sujets sont `A_JOUR` après leur première synchronisation |
| Composants (arc42 §5) | `catalog`, `workspace` (abonnements), `release-radar`, `impact-engine`, `API & Security`, IHM `argos-ui` (couches contenu et mise en page), client desktop (même page) ; détail en [§5.4.4](../architecture/arc42/05-vue-blocs.md#544-sujets-suivables-arch-0060--accepté) |

Les exigences SUJ-01 à SUJ-16 portent le statut [EXIGENCE] dans la spec de référence. Chaque ligne ci-dessous porte en plus son classement de l'existant ([EXISTANT]) et sa preuve. [DÉCISION] du porteur du projet (2026-11-29) : D-1 à D-7 de la [proposition](/openspec/changes/archive/2026-12-11-suivre-des-sujets/proposal.md#sources-et-preuves). ARCH-0060 est `Accepté`.

## Objectif

[EXIGENCE — `suivre-des-sujets` (archivé), SUJ-01 à SUJ-12, ABO-10, PRF-15] Permettre à une personne de suivre une technologie en un clic, sans composer elle-même un abonnement personnel (ABO-04), à partir d'un catalogue de sujets que tient l'exploitant. Chaque sujet est une vignette avec un bouton « Suivre » ; suivre crée un abonnement personnel au filtre `SUJET` (ABO-10) et active le profil de veille du sujet, ne plus suivre le supprime (SUJ-03, SUJ-04). Source : demande du porteur du projet, 2026-11-29, sur le modèle de la place de marché des extensions JetBrains.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur connecté | parcourt le catalogue, suit et ne suit plus des sujets | [EXISTANT] — `argos-server/src/main/java/io/argos/api/SujetsResource.java` (`@Authenticated`) ; `SujetsResourceTest` ; exigence [EXIGENCE] (SUJ-02 à SUJ-04) |
| Exploitant | rédige, vérifie et publie les fiches (D-1) | [EXISTANT] — fiches versionnées dans `argos-server/src/main/resources/catalog/sujets/`, liste publiée par `argos.catalogue.sujets.fiches` (`argos-server/src/main/resources/application.properties:444`) ; procédure : [guide d'exploitation](../user/deploiement/fiches-de-sujets.md) |
| Administrateur d'espace | ses abonnements d'équipe au filtre `SUJET` rendent le sujet « Inclus » pour les membres | [EXISTANT] — `SujetsResourceTest#suj05S1SujetInclusParLEquipe` ; ABO-03, ABO-06 |

## Périmètre et exclusions

- **Inclus** : fiches et validateur, dix sujets de la catégorie Développement, catalogue paginé, suivi et fin de suivi, état « Inclus », indicateurs de vignette (éléments sur 30 jours, nombre de personnes à partir de 5), règle de sélection d'une source partagée, élément unique avec ses motifs, échéances par produit, page « Gérer ma veille » dans les quatre mises en page, répartition des vignettes entre « Gérer ma veille » et « Gérer l'actualité » (SUJ-13), sujets à suivre dans « Recherche » (RCH-08, fiche [`recherche-veille`](recherche-veille.md)).
- **Exclu** : propositions « Pour vous » (lot 2), profil `culture` et sources cinéma et musique (lot 3), saisie ou proposition de sujets par les utilisateurs (D-1), outil MCP du catalogue, logos de marques et images externes. Les 112 autres vignettes de la [réserve](/openspec/changes/archive/2026-12-11-suivre-des-sujets/catalogue-reserve.md) ne sont pas publiées.
- Les entités suivies par identifiant externe (ADR-0045, Accepté) et le profil emploi (ARCH-0046, Accepté) relèvent d'autres changements.
- Les articles des sources éditoriales ne comptent pas dans l'activité sur 30 jours d'un sujet (SUJ-06), qui reste celle des signaux et des échéances [DÉCISION — ADR-0050, 2026-12-11].

## Préconditions et déclencheurs

- Utilisateur authentifié (401 sans jeton) ; aucun rôle d'espace n'est requis.
- Déclencheurs : ouverture de « Gérer ma veille » (`#/abonner/veille`, menu « S'abonner » ; `#/decouvrir` y redirige), ou recherche dans « Recherche » (section « Sujets à suivre », RCH-08) ; clic sur « Suivre » ou « Ne plus suivre » ; démarrage du serveur (chargement des fiches) ; tâche quotidienne `argos-statistiques-sujets` (05:30) ; tâche quotidienne du radar (synchronisation des produits des fiches).

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Fiche de sujet `catalog/sujets/<identifiant>.json` | `formatFiche` (1), `identifiant`, `libelle`, `description`, `categorie`, `profil`, `icone`, `motsCles`, `criteres` (`technologies`, `paquets`, `sources`, `produitsCalendrier`, `sourcesEditoriales`), `regleSelection` facultative | validée au démarrage par `ValidateurSujets` : identifiant unique, en minuscules et tirets, égal au nom du fichier ; textes présents ; profil publié au catalogue des profils ; icône du jeu connu ; au moins un critère ; paquet en PURL lisible ; une source partagée entre deux fiches impose une règle de sélection à chacune ; message nommant fichier et champ ; une fiche invalide empêche le démarrage (SUJ-01) | [EXISTANT] — `argos-server/src/main/java/io/argos/catalog/sujet/ValidateurSujets.java`, `CatalogueSujets` ; `ValidateurSujetsTest`, `CatalogueSujetsTest` |
| Catalogue des sources éditoriales `catalog/sources-editoriales.json` | `identifiant`, `libelle` (éditeur et licence, cité avec chaque article), `adresse` du flux, `active` | validé au démarrage par `ValidateurSourcesEditoriales` : identifiant unique en minuscules et tirets ; adresse `https` sans identifiants ni fragment, unique (schéma et hôte comparés sans casse, chemin et requête tels qu'écrits) ; une fiche ne désigne qu'une source connue, une source n'est désignée que par une fiche ; seule une source active désignée par une fiche publiée est collectée (SUJ-12-S7, S8) | [EXISTANT] — `ValidateurSourcesEditorialesTest`, `CatalogueSujetsTest` |
| Règle de sélection `regleSelection` | `rubriquesSource`, `termesInclus`, `termesExclus`, `exemplesPertinents`, `exemplesHorsSujet` (rubrique et titre) | au moins deux exemples de chaque sorte ; chaque exemple est rejoué à chaque chargement : un pertinent écarté ou un hors sujet retenu échoue en nommant fiche et exemple ; comparaison sans casse ni accents, sur des mots entiers (SUJ-09) | [EXISTANT] — `argos-server/src/main/java/io/argos/catalog/sujet/RegleSelection.java` ; `ReglesSelectionSujetsTest`, `ValidateurSujetsTest#suj09S2UnExempleHorsSujetRetenuEstRefuse`. Aucune des dix fiches publiées n'en déclare : leurs `sources` sont vides |
| Jeu d'icônes | `langage`, `framework`, `base-de-donnees`, `outil`, `film`, `musique` : liste partagée par le validateur et l'IHM | une fiche ne désigne qu'un nom du jeu ; l'IHM dessine un tracé SVG local et retombe sur `outil` pour un nom inconnu (SUJ-07) | [EXISTANT] — `argos-server/src/main/resources/catalog/icones-sujets.json:1`, `argos-ui/src/mises-en-page/icones-sujets.ts`, `argos-ui/tests/icones-sujets.test.mjs` (égalité des deux listes) |
| Publication | `argos.catalogue.sujets.fiches` (identifiants, un fichier chacun), `argos.catalogue.sujets.retires` (identifiants à ne plus publier) | identifiant listé sans fichier : démarrage refusé ; sujet retiré : ni listé, ni suivable, ni restitué | [EXISTANT] — `CatalogueSujetsTest#unSujetRetireNEstPlusPublie`, `#uneFicheAbsenteOuDeNomDifferentEmpecheLeChargement` |
| Catalogue `GET /api/v1/sujets?categorie=&q=&suivis=&page=&size=` | page `{items, page, size, total}` ; item `SujetVue` : `id`, `libelle`, `description`, `categorie`, `icone`, `etatSuivi` (`SUIVI`, `INCLUS`, `NON_SUIVI`), `elements30j`, `comptes` | triée par libellé (ordre français) puis identifiant ; `q` cherche sans casse ni accents dans libellé, description et mots-clés, 100 caractères au plus, un texte non vide sans caractère hors accents refusé en 400, un texte blanc sans effet (SUJ-14) ; `suivis=true` garde les sujets suivis ou inclus, vide ou absent vaut `false` ; `q` de plus de 100 caractères (espaces de bord non comptés) ou `suivis` d'une autre valeur : 400 `DONNEE_INVALIDE`, paramètre nommé dans `attribut` (SUJ-15) ; 401 sans jeton (SUJ-02-S6) ; 429 `LIMITE_DEBIT` avec `Retry-After` au-delà de 60 requêtes par minute et par compte (SUJ-16) ; `elements30j` absent avant le premier recalcul, `comptes` absent sous 5 (SUJ-02, SUJ-06) | [EXISTANT] — `SujetsResource`, `SuiviDesSujets` ; `SujetsResourceTest` (`suj02S1OngletDeveloppement`, `suj02S2Recherche`, `suj02S4SujetsSuivisSeulement`, `suj02S6AppelantNonAuthentifie`, `suj14S1UnTexteVideUneFoisSansAccentsEstRefuse`, `suj14S2TexteDUnCaractere`, `suj14S3TexteBlanc`, `suj15S1TexteDe100Caracteres`, `suj15S2TexteDe101Caracteres`, `suj15S3ValeurDeSuivisInconnue`, `suj15S4SuivisVide`, `paginationAuFormatCommun`, `parametresInvalides`) ; `LimiteDebitSujetsTest`, `LimiteDebitSujetsValeurTest` ; contrat dans `argos-ui/src/api/openapi.json` (`ContratClientIhmTest`) |
| Suivre `POST /api/v1/sujets/{id}/suivi` | sans corps ; sortie : `SujetVue` | 201 à la création, 200 si déjà suivi (un abonnement suspendu est réactivé), 404 sujet inconnu ou retiré, 409 `SUJET_INCLUS` si l'équipe inclut le sujet (SUJ-05), 401, 429 (SUJ-16) ; crée un abonnement `PERSONAL` actif au seul filtre `SUJET`, canal `in_app`, fréquence `daily`, et ajoute le profil du sujet aux profils actifs sans retirer les autres (SUJ-03) | [EXISTANT] — `SujetsResourceTest#suj03S1PremierSuivi`, `#suj03S2SuiviRepete`, `#suj03S4SuiviSuspenduReactive`, `#suj03S3SujetInconnuEtSansJeton`, `#suj05S2SuiviDUnSujetInclusRefuse` ; `LimiteDebitSujetsValeurTest` ; `UniciteSuiviSujetTest` (INV-2) |
| Ne plus suivre `DELETE /api/v1/sujets/{id}/suivi` | sans corps | 204, y compris sans suivi existant ; supprime l'abonnement personnel de l'appelant au seul filtre `SUJET=<id>` ; le profil reste actif, les abonnements d'équipe et d'un autre compte sont intacts ; le suivi d'un sujet retiré se supprime aussi (204) ; 404 pour un sujet absent du catalogue que l'appelant ne suit pas, au même corps que l'identifiant ait été publié ou non ; 401, 429 (SUJ-04, SUJ-08, SUJ-16 ; [DÉCISION — porteur du projet, 2026-12-24]) | [EXISTANT] — `SujetsResourceTest#suj04S1FinDuSuivi`, `#suj04S2SujetNonSuivi`, `#suj04S3SujetInconnu`, `#suj04S4SuiviDUnAutreCompte`, `#suj04S5SujetRetireDuCatalogue` |
| Filtre `SUJET` d'un abonnement `POST /api/v1/subscriptions` | `{"type":"SUJET","value":"<id>"}` ; `GET /api/v1/subscriptions` ajoute `sujetsRetires` à chaque abonnement | 400 pour un sujet absent du catalogue (ABO-10-S2) ; `sujetsRetires` liste les sujets de ses filtres que le catalogue ne publie plus (SUJ-08) | [EXISTANT] — `argos-server/src/main/java/io/argos/workspace/subscription/SubscriptionService.java` (`verifierSujets`), `SubscriptionTest#abo10S2FiltreSujetAccepteSiLeSujetEstConnu`, `SujetsResourceTest#suj08S1SujetRetire` ; fiche [`abonnements-veille`](abonnements-veille.md) |
| Statistiques `sujet_statistique` | `sujet`, `elements_30j`, `comptes`, `calcule_le` | `comptes` vaut 0 sous 5, jamais 1 à 4 (fonction et contrainte en base) ; remplacée à chaque recalcul ; écrite par la seule fonction `argos_recalculer_statistiques_sujets` (`SECURITY DEFINER`, exécutable par `argos_technique`) ; `argos_app` lit seulement (SUJ-06) | [EXISTANT] — `argos-server/src/main/resources/db/migration/V42__statistiques_des_sujets.sql:46`, `StatistiquesSujetsTest` (11 scénarios dont `suj06S1SeuilAtteint`, `suj06S2SeuilNonAtteint`), `CalculStatistiquesSujetsTest` |
| Vignette de l'IHM | icône, libellé, description, état, une phrase d'activité sur 30 jours, « N personnes suivent » si `comptes` est présent, bouton à trois états | bouton « Suivre », « Suivi » devenant « Ne plus suivre » au survol et au clavier, aucun bouton pour « Inclus » ; mêmes informations dans `classique`, `journal`, `fantaisie` et `gazette` ; aucune image externe ; trois vignettes par ligne au plus, puis deux et une quand la largeur diminue (SUJ-02, SUJ-05, SUJ-07, AFF-08-S4) | [EXISTANT] — `argos-ui/src/views/GererVeilleView.vue`, `argos-ui/src/contenu/sujets.ts`, `argos-ui/src/mises-en-page/ListeSujets.vue` ; `argos-ui/tests/vues/gerer-veille.spec.ts`, `argos-ui/tests/mises-en-page-sujets.test.mjs`, `argos-ui/tests/sujets.test.mjs`, E2E `e2e/tests/sujets.spec.ts` (AFF-08-S4) |
| Page « Gérer ma veille » (`#/abonner/veille`) | titre « Gérer ma veille », phrase de répartition (le suivi d'un sujet apporte ses avis, versions et fins de support dans « Ma veille » et les articles de ses sources éditoriales dans « Actualités » ; films, séries, musique et thèmes de sources web dans « Gérer l'actualité », lien), onglets des catégories, recherche, filtre « Suivis », vignettes des sujets, pagination | aucune vignette d'entité, de baromètre ni de thème de source (SUJ-13-S2) | [EXIGENCE — [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/proposal.md) (archivé), SUJ-02, SUJ-13 ; implémentée] — `argos-ui/src/views/GererVeilleView.vue`, `argos-ui/tests/vues/gerer-veille.spec.ts` |
| Page « Gérer l'actualité » (`#/abonner/actualite`) | titre « Gérer l'actualité », phrase de répartition (lien vers « Gérer ma veille ») ; section « Thèmes de vos sources web » : une vignette par thème rangé, avec son nombre de sources, qui mène à « Sources » restreinte à ce thème (`#/sources?theme=`), trois par ligne au plus ; puis « Films, séries, musique et emploi » : recherche des entités (`RechercheEntites.vue`) ou suivi du marché du travail (`SuiviMarche.vue`), au choix de deux boutons | thèmes calculés par l'IHM sur la liste des sources visibles (`GET /api/v1/veille-web/sources`, `themesDesSources` de `argos-ui/src/contenu/sources-web.ts`), sans source sans thème ; deux thèmes qui ne diffèrent que par la casse donnent une seule vignette, sous la plus petite écriture des sources visibles, règle du filtre d'« Actualités » (WEB-08) ; aucune source rangée : invitation et lien vers « Sources » ; échec de lecture : message et « Réessayer » ; aucune vignette de sujet (SUJ-13-S2) | [EXIGENCE — `refondre-navigation-et-pages` (archivé), SUJ-13 ; implémentée] — `argos-ui/src/views/GererActualiteView.vue`, `argos-ui/tests/vues/gerer-actualite.spec.ts` (S3), `argos-ui/tests/sources-web.test.mjs` (S3), `argos-ui/tests/vues/entites.spec.ts` (S2) |

## Règles métier

Les énoncés normatifs sont ceux de la [spec de référence](/openspec/specs/catalogue-sujets/spec.md) ; la colonne « Statut » dit ce que le code fait aujourd'hui.

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Fiches chargées et validées au démarrage, démarrage refusé sur une fiche invalide | SUJ-01 | D-1, D-7 ; ARCH-0060 (Accepté) | [EXISTANT] — `ValidateurSujetsTest` (S1 à S6), `CatalogueSujetsTest` ; exigence [EXIGENCE] |
| Catalogue paginé, filtrable, état de suivi de l'appelant ; vignette identique dans les quatre mises en page, dans « Gérer ma veille » | SUJ-02 | demande du 2026-11-29 et 2026-12-11 ; ARCH-0059 (Accepté) ; AFF-02 | [EXISTANT] — `SujetsResourceTest`, `SujetsRequetesConstantesTest` (nombre d'instructions SQL indépendant du nombre de sujets), `gerer-veille.spec.ts`, `mises-en-page-sujets.test.mjs` ; exigence [EXIGENCE], modifiée par `2026-12-12-refondre-navigation-et-pages` (archivé) |
| Vignettes réparties selon ce qu'apporte leur suivi : catalogue des sujets dans « Gérer ma veille », thèmes des sources web, entités et baromètres dans « Gérer l'actualité » ; aucune vignette dans les deux pages | SUJ-13 | porteur, 2026-12-11 ; PRF-21 ; SUJ-12 | [EXIGENCE] — `2026-12-12-refondre-navigation-et-pages` (archivé) (`GererVeilleView.vue`, `GererActualiteView.vue` ; `gerer-veille.spec.ts` S1, S2, `gerer-actualite.spec.ts` S3) ; SUJ-13-S1 : mention au niveau de la page, non de la vignette (voir « Écarts constatés ») |
| Suivre crée un abonnement personnel unique par compte et par sujet, canal `in_app` et fréquence `daily`, active le profil ; un suivi suspendu est réactivé | SUJ-03 | demande du 2026-11-29 ; porteur, 2026-12-25 ; ABO-04 ; PRF-01 | [EXISTANT] — `SujetsResourceTest`, `UniciteSuiviSujetTest` (verrou consultatif de transaction sur le couple compte et sujet, sans index partiel) ; exigence [EXIGENCE] |
| Ne plus suivre supprime l'abonnement, même d'un sujet retiré du catalogue, garde le profil et les abonnements des autres comptes ; un sujet absent du catalogue et non suivi est refusé (404) | SUJ-04 | D-4 ; ABO-08 ; porteur, 2026-12-24 | [EXISTANT] — `SujetsResourceTest` (S1 à S5) ; exigence [EXIGENCE] |
| Un sujet couvert par un abonnement d'équipe actif est « Inclus », sans bouton ; le suivre est refusé (409) ; il ne l'est ni après un renoncement, ni pour un compte d'un autre espace | SUJ-05 | ABO-03, ABO-06 | [EXISTANT] — `SujetsResourceTest` (S1 à S4), `gerer-veille.spec.ts` ; exigence [EXIGENCE] |
| Éléments sur 30 jours et nombre de comptes à partir de 5, recalculés chaque jour, aucun compte nommé ; un sujet jamais recalculé n'affiche aucune valeur chiffrée et indique que l'activité n'est pas encore calculée | SUJ-06 | D-3 | [EXISTANT] — `StatistiquesSujetsTest`, `CalculStatistiquesSujetsTest`, `SujetsResourceTest` (S2 à S5), `sujets.test.mjs`, tâche `argos-statistiques-sujets` ; exigence [EXIGENCE] |
| Icônes servies par Argos, aucune image externe | SUJ-07 | étude du 2026-11-29 ; CSP du portail (`img-src 'self' data:`) | [EXISTANT] — icônes locales (`icones-sujets.test.mjs`) ; aucune requête d'image externe sur la pile réelle (`e2e/tests/sujets.spec.ts`, intégration continue de `main` du 2026-12-10, exécution 48655144843) ; exigence [EXIGENCE] |
| Sujet retiré : abonnement conservé, listé comme sujet retiré, aucun élément tiré | SUJ-08 | étude du 2026-11-29 | [EXISTANT] (`SujetsResourceTest#suj08S1SujetRetire`, `VeilleAbonnementsPersonnelsTest#abo10S4SujetRetireNeRetientRien` ; IHM : phrase sous l'abonnement, `argos-ui/tests/vues/abonnements.spec.ts`, `argos-ui/tests/abonnements.test.mjs`) ; exigence [EXIGENCE] |
| Source partagée : règle de sélection testée sur des exemples | SUJ-09 | D-7 | [EXISTANT] — `ReglesSelectionSujetsTest`, `ValidateurSujetsTest` ; la règle s'applique à la source du signal prise comme rubrique (Q-5) ; exigence [EXIGENCE] |
| Un élément retenu par plusieurs sujets ou abonnements paraît une fois, avec ses motifs | SUJ-10 | D-7 | [EXISTANT] (`VeilleProfilsTest#suj10S1UneSeulePublicationPourDeuxSujets`, `VeilleProfilsTest#suj10S1UneSeuleEcheancePourDeuxSujets`, `VeilleAbonnementsPersonnelsTest#suj10UnAvisPlusieursMotifs` ; IHM : mention « Sujets suivis » dans les quatre mises en page, `argos-ui/tests/veille-affichee.test.mjs`, `argos-ui/tests/mises-en-page.test.mjs`, `argos-ui/tests/vues/veille.spec.ts`) ; les abonnements restent nommés par la mention « Origine » ; le fil des abonnements n'a pas de client dans l'IHM ; exigence [EXIGENCE] |
| Échéances d'un sujet à plusieurs produits restituées produit par produit | SUJ-11 | D-7 | [EXISTANT] (`VeilleProfilsTest#suj11S1FinDeSupportDUneDistribution`, `argos-server/src/main/java/io/argos/api/veille/EcheancesDesSujets.java` ; IHM : titre « produit version », `argos-ui/tests/veille-affichee.test.mjs`) ; exigence [EXIGENCE] |
| Articles des sources éditoriales actives d'un sujet dans « Actualités », pour les seuls comptes qu'un abonnement actif fait suivre ce sujet, cités avec éditeur et licence et rangés sous le thème du libellé du sujet (WEB-11, [EXIGENCE] — `2026-12-12-ranger-les-sources-automatiquement` (archivé)) ; source collectée une fois pour l'instance, jamais gérée par un utilisateur | SUJ-12 | Q-3 (porteur du projet, 2026-12-10) ; PRF-21 ; ADR-0050 (Accepté) | [EXISTANT] (`SourcesEditorialesDesSujetsTest`, `IsolationObjetsTest`, `MigrationV55Test`, `argos-server/src/main/java/io/argos/signal/web/SourcesDuCatalogue.java`, `argos-server/src/main/resources/db/migration/V55__sources_editoriales_des_sujets.sql`) ; exigence [EXIGENCE] |
| Texte cherché compté sans accents : un caractère suffit, un texte blanc ne restreint pas | SUJ-14 | porteur, 2026-12-18 | [EXISTANT] — `SujetsResourceTest` (S1 à S3), `CatalogueSujetsTest` ; exigence [EXIGENCE] |
| Texte de plus de 100 caractères ou valeur de `suivis` inconnue refusés (400), paramètre nommé | SUJ-15 | porteur, 2026-12-24 | [EXISTANT] — `SujetsResourceTest` (S1 à S4) ; exigence [EXIGENCE] |
| Au plus 60 requêtes par minute et par compte sur le catalogue et le suivi, requêtes invalides comprises ; au-delà, 429 journalisé | SUJ-16 | porteur, 2026-12-24 | [EXISTANT] — `LimiteDebitSujetsValeurTest` (S1, S2), `LimiteDebitSujetsTest` (S3, S4), `LimiteurDebitTest#fenetreGlissante` (S5) ; exigence [EXIGENCE] |

## Droits d'accès et restrictions

- Suivre un sujet n'accorde aucun droit (ABO-05) : les signaux restitués restent publics, les impacts restent sous la RLS de l'espace ; les articles des sources éditoriales sont des contenus publics externes que le suivi sélectionne (SUJ-12), sans rendre lisible aucune donnée d'un espace ni d'un compte. [EXISTANT] — `SujetsResource` ne lit aucun rôle d'espace ; `argos-server/src/test/resources/securite/matrice-roles.tsv` (trois opérations de `/api/v1/sujets` : 401 sans jeton, 200 ou 404 pour tout rôle) ; `argos-server/src/test/resources/securite/matrice-isolation.tsv` (suivi d'un sujet, « catalogue public ») ; `MatriceRolesTest`, `IsolationObjetsTest`.
- Le nombre de personnes est un agrégat calculé en base par une fonction `SECURITY DEFINER` qui applique elle-même le seuil de 5 ; l'application ne peut pas compter les abonnements d'autres comptes autrement (SEC-0055). [EXISTANT] — `StatistiquesSujetsTest#leRoleApplicatifNeFaitQueLire`, `#leRoleTechniqueNEcritQueParLaFonction`.
- Une fiche est un contenu de confiance (dépôt, exploitant) ; les éléments restitués restent du contenu externe non fiable (WEB-04) et sont rendus comme du texte. [EXISTANT] — `argos-ui/src/views/GererVeilleView.vue` et `argos-ui/src/views/RechercheView.vue` (texte échappé, aucune image).
- « Gérer l'actualité » ne montre que les thèmes des sources que le serveur restitue à l'appelant ; un thème n'accorde aucun droit (WEB-08). [EXISTANT] — `argos-ui/src/views/GererActualiteView.vue`.

## Effets de bord observables

- Suivre, depuis « Gérer ma veille » ou « Recherche » : un abonnement `PERSONAL` apparaît dans « Mes abonnements » (`#/abonnements`) ; le profil du sujet s'ajoute aux profils actifs ; « Ma veille » restitue les signaux et les échéances du sujet (ABO-10, PRF-15).
- Ne plus suivre : l'abonnement disparaît ; les éléments qu'il seul retenait quittent « Ma veille ».
- Un abonnement `TEAM` créé ou supprimé change l'état « Inclus » des membres à leur prochaine lecture.
- Un sujet retiré de `argos.catalogue.sujets.fiches` ou ajouté à `argos.catalogue.sujets.retires` (après redémarrage) laisse les abonnements inertes, signalés par `sujetsRetires` ; chacun peut mettre fin au sien par « Ne plus suivre » (`DELETE /api/v1/sujets/{id}/suivi`).
- Les produits des fiches (`produitsCalendrier`) rejoignent la synchronisation quotidienne d'endoflife.date et son état de fraîcheur. [EXISTANT] — `argos-server/src/main/java/io/argos/impact/RadarProjets.java` (`produitsASynchroniser`), `SynchronisationProduitsDesSujetsTest`, `RadarProjetsEnErreurTest`.

## Qualités mesurables

- [EXISTANT] `GET /api/v1/sujets` exécute un nombre fixe d'instructions SQL, que l'appelant suive 0 ou plusieurs sujets : `SujetsRequetesConstantesTest#suj02LeNombreDInstructionsNeDependPasDesSujetsSuivis`. Aucune cible de latence n'est écrite dans une source : [QUESTION] Q-14.
- [EXISTANT] « Ma veille » lit les échéances et leur fraîcheur en deux requêtes au plus, quel que soit le nombre de sujets suivis (`EcheancesDesSujets`, `VeilleRequetesConstantesTest`) ; la cible PRF-07 (p95 < 500 ms) n'a pas été remesurée avec ce changement.
- [DÉCISION] D-3 : indicateurs recalculés au moins une fois par jour, donc en retard d'un jour au plus.

## Diagrammes

### DF-SUJ-1 — État d'un sujet pour l'appelant et effet du bouton

- **Question** : comment l'état d'une vignette est-il décidé, et que fait chaque action ?
- **Type** : organigramme
- **Portée** : existant vérifié (`SuiviDesSujets` ; `SujetsResourceTest`)
- **Exigences** : SUJ-03, SUJ-04, SUJ-05

```mermaid
flowchart TD
    A{"Sujet publié au catalogue ?"}
    A -- non --> G["Aucune vignette"]
    G --> G1["POST suivi : 404"]
    G --> G2["DELETE suivi : 204 si l'appelant le suit encore, abonnement supprimé, sinon 404"]
    A -- oui --> B{"Abonnement TEAM actif de l'appelant\navec un filtre SUJET pour ce sujet ?"}
    B -- oui --> C["INCLUS : aucun bouton"]
    C --> C1["POST suivi : 409 SUJET_INCLUS"]
    C --> C2["DELETE suivi : supprime seulement l'abonnement personnel s'il existe"]
    B -- non --> D{"Abonnement PERSONAL actif de l'appelant\ndont l'unique filtre est SUJET pour ce sujet ?"}
    D -- oui --> E["SUIVI : bouton Suivi, Ne plus suivre au survol et au clavier"]
    E --> E1["POST suivi : 200, aucun second abonnement"]
    E --> E2["DELETE suivi : 204, abonnement supprimé, profil conservé"]
    D -- non --> F["NON_SUIVI : bouton Suivre"]
    F --> F1["POST suivi : 201, abonnement créé, profil du sujet activé"]
    F --> F2["POST suivi sur un abonnement suspendu : 200, abonnement réactivé"]
    F --> F3["DELETE suivi : 204 sans effet"]
```

L'inclusion l'emporte sur le suivi personnel (`SuiviDesSujets`, classe interne `Etats`). Un abonnement suspendu n'est pas « actif » : le sujet paraît `NON_SUIVI` jusqu'à ce que « Suivre » réactive l'abonnement existant (`SujetsResourceTest#suj03S4SuiviSuspenduReactive`). Un sujet inconnu ou retiré ne se suit pas (404) ; seul le suivi restant d'un sujet retiré se supprime (DF-SUJ-5).

### DF-SUJ-2 — Du filtre `SUJET` aux éléments de « Ma veille »

- **Question** : que devient un abonnement `SUJET=<id>` à chaque restitution ?
- **Type** : organigramme
- **Portée** : existant vérifié (`SignauxAbonnements`, `EcheancesDesSujets` ; `VeilleAbonnementsPersonnelsTest`, `VeilleProfilsTest`)
- **Exigences** : ABO-10, PRF-15, SUJ-08, SUJ-09, SUJ-10, SUJ-11

```mermaid
flowchart TD
    A["Abonnement actif au filtre SUJET=id"] --> B{"Fiche publiée pour id ?"}
    B -- non --> Z["Aucun élément (SUJ-08), abonnement conservé, sujetsRetires le signale"]
    B -- oui --> C["Fiche courante lue au catalogue"]
    C --> D{"Fiche avec règle de sélection ?"}
    D -- non --> E["Technologies, paquets et sources de la fiche : une recherche de signaux publics"]
    D -- oui --> F["Technologies et paquets : signaux gardés tels quels"]
    D -- oui --> G["Sources : seuls les signaux que la règle retient, la source du signal tenant lieu de rubrique"]
    C --> H["Produits du calendrier de la fiche : échéances sur 30 jours avant et après la date du jour"]
    E --> I["Union des profils, un élément une seule fois"]
    F --> I
    G --> I
    H --> J["Rubriques versions ou fins-de-support, produit nommé, rattachées aux seuls sujets dont la fiche contient ce produit"]
    J --> I
    I --> K["Motifs : sujets et abonnements qui ont retenu l'élément"]
```

La fiche est relue à chaque restitution : une fiche corrigée s'applique à tous ses abonnés sans migration (ABO-10-S1). Les critères des signaux se comportent comme les filtres `TECHNOLOGY`, `PACKAGE` et `SOURCE` (ABO-10-S3), dans la limite de 100 signaux par recherche, la règle de sélection s'appliquant après cette limite (Q-9).

### DF-SUJ-3 — Suivre un sujet, de la vignette à la base

- **Question** : que traverse le clic sur « Suivre », et à quelle étape chaque refus est-il rendu ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] vérifié (`argos-ui/src/views/GererVeilleView.vue`, `argos-ui/src/api/sujets.ts`, `io.argos.api.SujetsResource`, `SuiviDesSujets` et `SuivisPersonnels`, `io.argos.catalog.sujet.CatalogueSujets`, `io.argos.workspace.subscription.SubscriptionService` et `SuivisUniques`, `io.argos.workspace.preference.PreferencesService` ; `api/SujetsResourceTest`, `api/LimiteDebitSujetsTest`, `argos-ui/tests/vues/gerer-veille.spec.ts`)
- **Exigences** : SUJ-03, SUJ-05, PRF-01, ABO-14

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant V as GererVeilleView
    participant R as SujetsResource
    participant S as SuiviDesSujets
    participant C as CatalogueSujets
    participant P as SuivisPersonnels
    participant A as SubscriptionService
    participant F as PreferencesService
    participant DB as PostgreSQL

    V->>R: POST /api/v1/sujets/{id}/suivi
    R->>R: compter la requête du compte
    alt limite du compte atteinte
        R-->>V: 429 avec Retry-After
    else sous la limite
        R->>S: suivre(appelant, id)
        S->>C: trouver(id)
        alt sujet absent du catalogue ou retiré
            S-->>V: 404 (SUJ-03-S3)
        else fiche publiée
            S->>A: activeFor(compte, espaces de l'appelant)
            A->>DB: lire les abonnements actifs visibles
            alt un abonnement TEAM actif porte SUJET=id
                S-->>V: 409 SUJET_INCLUS
            else non inclus
                S->>P: suivre(filtre SUJET=id, profil de la fiche)
                P->>A: suivreSujet(demande PERSONAL)
                A->>DB: verrou consultatif, lecture de l'existant, création s'il manque
                opt abonnement existant suspendu
                    P->>A: reactivate(abonnement)
                end
                P->>F: activerProfil(compte, profil de l'abonnement)
                F->>DB: verrouiller la ligne du compte, ajouter le profil s'il manque
                S-->>R: Suivi(sujet, cree)
                R-->>V: 201 si créé, 200 si déjà suivi (SUJ-03-S1, S2)
            end
        end
    end
```

| Étape | Précision |
|---|---|
| Limite de débit | `RessourceLimiteeParCompte.appelant()` compte la requête avant toute validation ; `argos.sujets.debit.requetes-par-minute`, 60 par défaut. Sans jeton, la ressource `@Authenticated` répond 401 avant ce décompte. |
| Inclusion | `Etats.etatDe` : l'inclusion par un abonnement `TEAM` actif, non quitté, l'emporte sur le suivi personnel (SUJ-05, DF-SUJ-1). |
| Abonnement créé | Table `subscription` : portée `PERSONAL`, unique filtre `SUJET`, canal `in_app`, fréquence `daily`, non obligatoire, colonne `profil` égale au profil de la fiche (ABO-14). |
| Unicité | `SuivisUniques.suivreSeul` lit l'existant sous `pg_advisory_xact_lock` du triplet propriétaire, type et valeur : deux demandes simultanées ne créent qu'un abonnement (SUJ-03-S2). |
| Profil | `PreferencesRepository.activerProfil` verrouille la ligne de `workspace_preference_utilisateur` (`FOR UPDATE`) et n'écrit `profils_actifs` que si le profil manque ; aucun profil n'est retiré. Le profil activé est celui de l'abonnement, qui peut différer de celui de la fiche pour un abonnement ancien. |
| Réponse | `SujetVue` à l'état `SUIVI`, avec les indicateurs lus dans `sujet_statistique`. L'IHM met la vignette à jour sans relire la page et annonce « Vous suivez … ». |

La séquence de « Ne plus suivre » est DF-SUJ-5.

### DF-SUJ-4 — Composition d'une fiche de sujet

- **Question** : de quoi une fiche de sujet est-elle faite, et quelles règles le démarrage refuse-t-il de voir enfreintes ?
- **Type** : UML classes (records Java du module `catalog`)
- **Portée** : [EXISTANT] vérifié (`io.argos.catalog.sujet.FicheSujet`, `CriteresSujet`, `RegleSelection`, `ExempleSelection`, `SourceEditoriale`, `CatalogueSujets`, `ValidateurSujets`, `ValidateurSourcesEditoriales`, `io.argos.catalog.ControleExemples`, `io.argos.catalog.profil.ManifesteProfil` ; `catalog/sujet/ValidateurSujetsTest`, `catalog/sujet/ValidateurSourcesEditorialesTest`, `catalog/sujet/ReglesSelectionSujetsTest`)
- **Exigences** : SUJ-01, SUJ-09, SUJ-12

```mermaid
classDiagram
    class CatalogueSujets {
        publies()
        trouver(identifiant)
        rechercher(categorie, texte)
    }
    class FicheSujet {
        formatFiche
        identifiant
        libelle
        description
        categorie
        icone
        motsCles
    }
    class CriteresSujet {
        technologies
        paquets
        sources
        produitsCalendrier
    }
    class RegleSelection {
        rubriquesSource
        termesInclus
        termesExclus
        retient(rubrique, titre)
    }
    class ExempleSelection {
        rubrique
        titre
    }
    class SourceEditoriale {
        identifiant
        libelle
        adresse
        active
    }
    class ManifesteProfil {
        identifiant
    }

    CatalogueSujets "1" o-- "0..*" FicheSujet : publie
    FicheSujet "1" *-- "1" CriteresSujet : criteres
    FicheSujet "1" *-- "0..1" RegleSelection : regleSelection
    RegleSelection "1" *-- "2..*" ExempleSelection : exemplesPertinents
    RegleSelection "1" *-- "2..*" ExempleSelection : exemplesHorsSujet
    CriteresSujet "0..1" --> "0..*" SourceEditoriale : sourcesEditoriales
    FicheSujet "0..*" --> "1" ManifesteProfil : profil
```

Le catalogue est lu une fois, au démarrage, dans les ressources `catalog/sujets/` et `catalog/sources-editoriales.json` ; une seule erreur arrête le démarrage, le message nommant le fichier et le champ (SUJ-01). Une fiche listée dans `argos.catalogue.sujets.retires` reste déclarée mais n'est plus publiée (SUJ-08).

| Invariant | Contrôle | Scénario |
|---|---|---|
| Identifiant unique et bien formé, libellé et description présents, catégorie bien formée, format courant | `ValidateurSujets.erreursEntete` | SUJ-01-S1 |
| Profil publié au catalogue des profils, icône du jeu embarqué | `ValidateurSujets.erreursEntete` | SUJ-01-S3 |
| Au moins un critère parmi technologies, paquets, sources, produits du calendrier et sources éditoriales ; chaque paquet est un PURL lisible | `ValidateurSujets.erreursCriteres` | SUJ-01-S2, SUJ-01-S4 |
| Une source de signaux déclarée par deux fiches impose une règle de sélection à chacune | `ValidateurSujets.erreursSourcesPartagees` | SUJ-01-S5, SUJ-09-S3 |
| Une règle porte au moins une rubrique, un terme à inclure, deux exemples pertinents et deux hors sujet | `ValidateurSujets.erreursRegle`, `ControleExemples.EXEMPLES_MINIMUM` | SUJ-09-S4 |
| La règle retient chaque exemple pertinent et écarte chaque exemple hors sujet | `ControleExemples.controler` | SUJ-09-S2, SUJ-09-S5 |
| Une source éditoriale désignée existe au catalogue des sources, a une adresse `https`, et n'est désignée que par une fiche | `ValidateurSourcesEditoriales` | SUJ-12-S7 |

`RegleSelection.retient` compare la rubrique et le titre sans casse ni accent : la rubrique est l'une de `rubriquesSource`, le titre contient un terme de `termesInclus` et aucun de `termesExclus`. Une source éditoriale dont `active` est faux n'est ni tenue en base ni collectée (SUJ-12-S8). La fiche ne porte aucun droit : `ManifesteProfil` désigne seulement le profil qui restitue le sujet.

### DF-SUJ-5 — Fin de suivi d'un sujet publié, retiré ou inconnu

- **Question** : que répond le serveur à une fin de suivi, selon que le sujet est publié, retiré ou inconnu ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] vérifié (`io.argos.api.SujetsResource`, `SuiviDesSujets` et `SuivisPersonnels`, `io.argos.catalog.sujet.CatalogueSujets` ; `api/SujetsResourceTest`, `api/LimiteDebitSujetsTest`)
- **Exigences** : SUJ-04, SUJ-08, SUJ-16

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 160, "actorMargin": 24}}}%%
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant R as SujetsResource
    participant S as SuiviDesSujets
    participant P as SuivisPersonnels
    participant C as CatalogueSujets
    U->>R: DELETE /api/v1/sujets/{id}/suivi
    alt limite de débit du compte atteinte
        R-->>U: 429 LIMITE_DEBIT, Retry-After
    else requête admise
        R->>S: nePlusSuivre(appelant, id)
        S->>P: nePlusSuivre(appelant, SUJET, id)
        alt abonnement personnel supprimé
            P-->>S: vrai
            R-->>U: 204
        else aucun abonnement de l'appelant
            P-->>S: faux
            S->>C: trouver(id)
            alt sujet publié
                C-->>S: fiche
                R-->>U: 204, sans effet
            else sujet retiré ou inconnu
                C-->>S: vide
                R-->>U: 404
            end
        end
    end
```

L'abonnement se supprime avant toute lecture du catalogue : le suivi d'un sujet retiré, conservé par SUJ-08, prend fin comme celui d'un sujet publié. Une seconde demande sur ce sujet répond 404, au même corps que pour un identifiant jamais publié, même si un autre compte le suit encore. `SuivisPersonnels.nePlusSuivre` n'atteint que les abonnements personnels de l'appelant dont ce sujet est l'unique filtre : le profil, les abonnements d'équipe et ceux des autres comptes ne changent pas. Le diagramme ne montre ni l'authentification (401), ni l'écriture en base.

## Critères d'acceptation

- Scénarios `SUJ-01-S1` à `SUJ-12-S8` de la [spec du changement](/openspec/specs/catalogue-sujets/spec.md), prouvés par les tests de la traçabilité ci-dessous, dont SUJ-03-S1, SUJ-04-S1 et SUJ-07-S1 de bout en bout par l'E2E `e2e/tests/sujets.spec.ts` (tâche 7.4).
- Scénarios ABO-10-S1 à S4 et PRF-15-S1 à S4, décrits dans les fiches [`abonnements-veille`](abonnements-veille.md) et [`profils-veille`](profils-veille.md).
- SUJ-14-S1 du [delta de `filtrer-recherche-entites-en-base`](/openspec/changes/archive/2026-12-18-filtrer-recherche-entites-en-base/specs/catalogue-sujets/spec.md), prouvé par `CatalogueSujetsTest` et `SujetsResourceTest`.
- Refus et bornes : SUJ-02-S6 (401), SUJ-04-S3 (404), SUJ-05-S2 (409), SUJ-14-S2 et S3, SUJ-15-S1 à S4 (400) et SUJ-16-S1 à S5 (429), prouvés par `SujetsResourceTest`, `LimiteDebitSujetsTest`, `LimiteDebitSujetsValeurTest` et `LimiteurDebitTest`.
- SUJ-02-S1 à S5 (page « Gérer ma veille ») et SUJ-13-S1 à S3 de la spec de référence ; [delta de `refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/specs/catalogue-sujets/spec.md).

## Interprétations introduites par un changement

À faire valider par le porteur ; elles complètent une règle que les sources ne précisent pas (`suivre-des-sujets`, [PROPOSITION]).

- La fenêtre des échéances restituées par « Ma veille » est celle du calendrier du radar, 30 jours avant et après la date du jour (Q-7).
- Le libellé du motif d'un abonnement énumère ses filtres autres que `SUJET`, sous la forme `TYPE=valeur` (Q-6).
- La règle de sélection prend la source du signal pour rubrique (Q-5).
- [PROPOSITION — `refondre-navigation-et-pages` (archivé)] Les vignettes des thèmes de sources de « Gérer l'actualité » sont rendues par la vue (couche contenu), et non par les quatre mises en page : elles portent un lien, et une mise en page ne porte aucune commande.
- [PROPOSITION — `refondre-navigation-et-pages` (archivé)] « Gérer l'actualité » n'a pas de section propre à la musique ni aux baromètres : la recherche des entités couvre le cinéma, les séries et la musique, et « Suivre le marché » les baromètres de l'emploi.

## Écarts constatés

- **Fil des abonnements** : `GET /api/v1/me/watch` restitue ses motifs (SUJ-10) mais n'a pas de client dans l'IHM (`API_SEULE` de `argos-ui/tests/contrat-api.test.mjs`) : ils ne s'affichent que dans « Ma veille ».
- **Sources éditoriales** : `quarkus` désigne la seule source active, le blog Quarkus (CC BY 3.0) ; la source de `python` (blog Python Insider, CC BY-NC-SA 3.0, non permissive) est déclarée inactive, et le porteur du projet ne l'active pas (Q-23, 2026-12-11) ; `node-js` et les autres fiches n'en ont pas (Q-2, [réserve](/openspec/changes/archive/2026-12-11-suivre-des-sujets/catalogue-reserve.md#sources-éditoriales-candidates-q-2)). `openjdk`, `java`, `python` et `node-js` ne retiennent aucun signal : leurs seuls critères sont des produits du calendrier ([DÉCISION] du porteur du projet, 2026-12-10, Q-4 : un critère `technologies` désignerait tout l'écosystème `maven`, `pypi` ou `npm`) ; `java` suit le produit `openjdk-builds-from-oracle`, qu'il partage avec `openjdk` (`CatalogueSujetsTest`) : ses fins de support sont celles d'une seule distribution, ce que D-7 sépare (Q-18). La première synchronisation réelle contre endoflife.date n'a pas été exécutée (tâche 2.2).
- **Limite de débit** : `SujetsResource` porte son propre limiteur (60 requêtes par minute et par compte, `argos.sujets.debit.requetes-par-minute`, `argos-server/src/main/resources/application.properties:339`) alors que la conception ([`design.md`](/openspec/changes/archive/2026-12-11-suivre-des-sujets/design.md)) parle de la limite existante ; `%test.argos.sujets.debit.requetes-par-minute` est relevé à 100000 ; `LimiteDebitSujetsValeurTest` rétablit la valeur d'`application.properties` et vérifie le 429 à la soixante-et-unième requête, `LimiteDebitSujetsTest` abaisse la limite à 3 (SUJ-16).
- **Indicateurs** : `elements30j` vient d'une lecture bornée à 100 signaux par recherche et peut être sous-estimé ; la règle de sélection d'une fiche s'applique après cette borne, et les signaux conformes au-delà des 100 plus récents de la source sont perdus (latent, aucune fiche ne déclare de règle) (Q-9) ; la date d'un signal est celle de sa publication, à défaut de sa modification (Q-17) ; le nombre exact de comptes est restitué au-delà de 5, ce qui laisse un compte déduire les variations des autres (Q-10).
- **Retrait d'une fiche** : `compose.yaml` ne transmet pas `argos.catalogue.sujets.retires` au conteneur ; la propriété se règle dans `application.properties`, donc dans l'image (Q-13).
- **Motifs d'abonnement** : la mention « Sujets suivis » ne porte que les motifs de type `SUJET` ; les abonnements qui ont retenu un élément restent nommés par « Origine », d'après le champ `abonnements` conservé pour les clients installés (Q-12). Le libellé d'un motif d'abonnement du serveur (`TYPE=valeur`, Q-6) n'est pas affiché.

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-1 | Distributions du JDK de `openjdk` au-delà de `eclipse-temurin` et `openjdk-builds-from-oracle` | répondue le 2026-12-10 : aucune autre ; la fiche garde ces deux produits [DÉCISION] | porteur du projet |
| Q-2 | Conditions de réutilisation et mode de collecte de chaque source éditoriale candidate | répondue le 2026-12-09 ([réserve](/openspec/changes/archive/2026-12-11-suivre-des-sujets/catalogue-reserve.md)) ; seule la source de `quarkus` est active (SUJ-12, Q-23) | exploitant |
| Q-3 | Comment une source de catalogue (blog, flux) est-elle collectée et identifiée dans `criteres.sources` ? | répondue le 2026-12-10 : les sources éditoriales d'un sujet sont tenues dans un catalogue à part et collectées une fois pour l'instance (SUJ-12, [ADR-0050](../project/history/adr/0050-sources-editoriales-des-sujets.md)) [DÉCISION] | porteur du projet |
| Q-4 | Portée des critères `technologies` de `java`, `python`, `node-js` (écosystème entier) | répondue le 2026-12-10 : les trois fiches ne déclarent aucun critère `technologies`, seulement des produits du calendrier et des paquets précis [DÉCISION] | porteur du projet |
| Q-5 | Rubrique d'un signal pour la règle de sélection : aujourd'hui sa source | à confirmer à la collecte des sources partagées | porteur du projet |
| Q-6 | Libellé du motif d'un abonnement | `TYPE=valeur` en attendant | porteur du projet |
| Q-7 | Fenêtre des échéances restituées par « Ma veille » | 30 jours avant et après en attendant | porteur du projet |
| Q-8 | Canal et fréquence de l'abonnement créé par un suivi | répondue le 2026-12-25 : `in_app` et `daily` (changement `aligner-motifs-et-refus-du-catalogue-de-sujets`) | porteur du projet |
| Q-9 | Plafond de 100 signaux pour `elements30j` et pour la règle de sélection d'une fiche | nombre sous-estimé ; signaux conformes à la règle perdus au-delà de 100 | porteur du projet |
| Q-10 | Arrondi du nombre de comptes (« 10+ ») | déduction possible des variations | porteur du projet |
| Q-13 | Retirer un sujet sans reconstruire l'image : exposer `argos.catalogue.sujets.retires` par une variable de `compose.yaml` et de `.env.example` ? | procédure d'exploitation | porteur du projet |
| Q-14 | Valeur de la limite de débit de `/api/v1/sujets` et cible de latence du catalogue | limite répondue le 2026-12-24 : 60 requêtes par minute et par compte (SUJ-16) [DÉCISION] ; cible de latence ouverte, aucune source ne la fixe | porteur du projet |
| Q-15 | Libellés et ordre des onglets des catégories à venir (cinéma, musique, autres) | seul « Développement » existe | porteur du projet |
| Q-16 | Écran tactile et lecteur d'écran : « Suivi » ne montre jamais « Ne plus suivre » et l'appui supprime l'abonnement sans avertissement ; libellé permanent, `aria-pressed` ou « Annuler » (SUJ-02-S5) | suppression sans avertissement | porteur du projet |
| Q-17 | Date retenue pour compter un élément sur 30 jours (SUJ-06) : publication, à défaut modification | un avis publié il y a 60 jours et modifié il y a 2 jours n'est pas compté | porteur du projet |
| Q-18 | Produit du calendrier de `java` : `openjdk-builds-from-oracle` (partagé avec `openjdk`), retrait de `java`, ou autre produit | les fins de support d'une seule distribution sont attribuées au sujet `java`, contre D-7 | porteur du projet |
| Q-24 | SUJ-13-S1 : mention des sources éditoriales sur chaque vignette concernée ou mention commune en tête de « Gérer ma veille » | répondue le 2026-12-11 : mention commune, une fois pour la page ; SUJ-13-S1 l'exige ainsi [DÉCISION] | porteur du projet |
| Q-25 | Borne de 100 caractères du texte cherché | répondue le 2026-12-24 : validée à sa valeur (SUJ-15) [DÉCISION] | porteur du projet |
| Q-26 | Ne plus suivre un sujet retiré du catalogue | répondue le 2026-12-24 : la demande supprime l'abonnement personnel (204) ; un identifiant absent du catalogue et non suivi reste refusé en 404 (SUJ-04-S3, SUJ-04-S5) [DÉCISION] | porteur du projet |
| Q-27 | Motif d'un article de source éditoriale dans « Actualités » | répondue le 2026-12-24 : l'article n'en porte pas, PRF-23 se limitant à l'existant [DÉCISION] | porteur du projet |

Q-11 est tranchée ([DÉCISION] du porteur, 2026-12-24) : SUJ-10 porte sur « Ma veille » et le fil des abonnements, et les motifs d'« Actualités » relèvent de PRF-23 (fiche [`profils-veille`](profils-veille.md)), limitée à l'existant : affichés quand une entité suivie retient l'élément, absents d'une actualité de source web, article d'une source éditoriale compris. Q-12 est tranchée ([DÉCISION] de la tranche IHM du 2026-12-08, à confirmer par le porteur, tâche 7.5 de `suivre-des-sujets`) : « Ma veille » affiche les sujets suivis et nomme chaque échéance de produit par sa nature, son produit, sa version, sa date et sa source ; la page « Mes abonnements » signale un sujet retiré.

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| SUJ-01 | SUJ-01-S1 à S5 | D1, DC-3 ; DF-SUJ-2 | 1.1, 1.2, 1.3, 2.1 | `ValidateurSujetsTest`, `CatalogueSujetsTest` |
| SUJ-02 | SUJ-02-S1 à S5 | DC-1 ; DF-SUJ-1 | 4.1, 4.3, 7.1 à 7.3 | `SujetsResourceTest`, `SujetsRequetesConstantesTest`, `gerer-veille.spec.ts`, `mises-en-page-sujets.test.mjs`, `sujets.test.mjs` |
| SUJ-02 (modifiée) | SUJ-02-S1 à S5 | [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/design.md) « Arborescence et adresses », DC-1 | 3.1 | `argos-ui/tests/vues/gerer-veille.spec.ts` (S1 à S5), `argos-ui/tests/mises-en-page-sujets.test.mjs` (S3), `argos-ui/tests/sujets.test.mjs` (S1, S5) ; E2E `e2e/tests/sujets.spec.ts` (S1) — écrits, exécution non consignée |
| SUJ-13 | SUJ-13-S1 à S3 | `refondre-navigation-et-pages` « Arborescence et adresses », DC-1 | 3.1 | `argos-ui/tests/vues/gerer-veille.spec.ts` (S1 au niveau de la page, S2), `argos-ui/tests/vues/entites.spec.ts` (S2), `argos-ui/tests/vues/gerer-actualite.spec.ts` (S3), `argos-ui/tests/vues/sources-web.spec.ts` (S3), `argos-ui/tests/sources-web.test.mjs` (S3) — écrits, exécution non consignée |
| SUJ-14 [EXIGENCE — `filtrer-recherche-entites-en-base` (archivé)] | SUJ-14-S1 | — | 3.9 (`filtrer-recherche-entites-en-base`) | `CatalogueSujetsTest`, `SujetsResourceTest`, `TexteChercheTest` |
| SUJ-03 | SUJ-03-S1 à S3 | DC-2 ; DF-SUJ-1 | 3.3, 4.2, 7.4 | `SujetsResourceTest`, `UniciteSuiviSujetTest`, E2E `sujets.spec.ts` |
| SUJ-04 | SUJ-04-S1, S2 | DC-2 ; DF-SUJ-1 | 4.2, 7.4 | `SujetsResourceTest`, E2E `sujets.spec.ts` |
| SUJ-05 | SUJ-05-S1 | DC-2 ; DF-SUJ-1 | 4.1, 7.3 | `SujetsResourceTest`, `gerer-veille.spec.ts` |
| SUJ-06 | SUJ-06-S1, S2 | D4, DC-1 | 5.1, 5.2 | `StatistiquesSujetsTest`, `CalculStatistiquesSujetsTest`, `SujetsResourceTest` |
| SUJ-01 (modifiée) | SUJ-01-S2, S6 | [`aligner-motifs-et-refus-du-catalogue-de-sujets`](/openspec/changes/archive/2026-12-27-aligner-motifs-et-refus-du-catalogue-de-sujets/design.md) D2 ; DF-SUJ-4 | 1.1 | `ValidateurSujetsTest` |
| SUJ-02 (modifiée) | SUJ-02-S1, S6 | même changement | 1.2 | `SujetsResourceTest` |
| SUJ-03 (modifiée) | SUJ-03-S4 | même changement, D3 ; DF-SUJ-3 | 1.3 | `SujetsResourceTest` |
| SUJ-04 (modifiée) | SUJ-04-S3 à S5 | même changement, D5 ; DF-SUJ-5 | 1.4, 3.1 | `SujetsResourceTest`, `ContratClientIhmTest` |
| SUJ-05 (modifiée) | SUJ-05-S2 à S4 | même changement, D3 ; DF-SUJ-1, DF-SUJ-3 | 1.5 | `SujetsResourceTest` |
| SUJ-06 (modifiée) | SUJ-06-S2 à S6 | même changement | 1.6 à 1.8, 1.11 | `SujetsResourceTest` (S2 à S5), `CalculStatistiquesSujetsTest` (S6), `sujets.test.mjs` (S2, S3, S5), `gerer-veille.spec.ts` (S5) |
| SUJ-14 (modifiée) | SUJ-14-S2, S3 | même changement | 1.9 | `SujetsResourceTest` |
| SUJ-15 | SUJ-15-S1 à S4 | même changement, D4 | 1.10 | `SujetsResourceTest` |
| SUJ-16 | SUJ-16-S1 à S5 | même changement, D6 ; DF-SUJ-3, DF-SUJ-5 | 1.13, 1.14 | `LimiteDebitSujetsValeurTest` (S1, S2), `LimiteDebitSujetsTest` (S3, S4), `LimiteurDebitTest` (S5) |
| SUJ-07 | SUJ-07-S1 | Sécurité et isolation | 1.3, 7.4 | `icones-sujets.test.mjs`, E2E `sujets.spec.ts` |
| SUJ-08 | SUJ-08-S1 | Gestion des erreurs ; DF-SUJ-2 | 3.2, 4.2, 7.5 | `SujetsResourceTest`, `VeilleAbonnementsPersonnelsTest`, `abonnements.spec.ts`, `abonnements.test.mjs` |
| SUJ-09 | SUJ-09-S1 à S5 | D5, DC-3 ; DF-SUJ-2 | 1.4 | `ReglesSelectionSujetsTest`, `ValidateurSujetsTest` |
| SUJ-10 | SUJ-10-S1 | DF-SUJ-2 | 3.4, 7.5 | `VeilleProfilsTest`, `VeilleAbonnementsPersonnelsTest`, `veille-affichee.test.mjs`, `mises-en-page.test.mjs`, `veille.spec.ts` |
| SUJ-11 | SUJ-11-S1 | D3 ; DF-SUJ-2 | 6.1, 7.5 | `VeilleProfilsTest`, `veille-affichee.test.mjs` |
| SUJ-12 | SUJ-12-S1 à S8 | D6, DC-4 | 10.1 à 10.5 | `SourcesEditorialesDesSujetsTest`, `ValidateurSourcesEditorialesTest`, `CatalogueSujetsTest`, `MigrationV55Test` |

Matrice complète, avec les états de preuve : [`tasks.md`](/openspec/changes/archive/2026-12-11-suivre-des-sujets/tasks.md#matrice-de-traçabilité). Décision d'architecture : [ARCH-0060](../architecture/adr/ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md) (Accepté).
