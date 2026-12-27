# Fiche capacité : `profils-veille`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `PRF` |
| Spec de référence | [`/openspec/specs/profils-veille/spec.md`](/openspec/specs/profils-veille/spec.md) |
| Changements archivés du 2026-12-12 | [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/proposal.md) (PRF-23, qui remplace l'exigence du sous-menu des thèmes ; PRF-12, PRF-13 et PRF-16 modifiées : filtre par thème dans la page, renvoi à PRF-23, « Gérer l'actualité ») |
| Changements archivés | [`2026-11-19-personnaliser-profils-et-affichage`](/openspec/changes/archive/2026-11-19-personnaliser-profils-et-affichage/proposal.md) |
| Changements archivés, suite | [`2026-11-20-optimiser-ma-veille`](/openspec/changes/archive/2026-11-20-optimiser-ma-veille/proposal.md) — PRF-07 (latence de « Ma veille ») ; [`2026-11-25-durcir-autorisations-et-debits`](/openspec/changes/archive/2026-11-25-durcir-autorisations-et-debits/proposal.md) — PRF-08 (limite de débit) |
| Changement du sprint 10 | [`2026-11-27-accelerer-requetes-chaudes`](/openspec/changes/archive/2026-11-27-accelerer-requetes-chaudes/proposal.md) (PRF-07 modifiée, PRF-09 ajoutée) — archivé |
| Changement archivé du 2026-12-01 | [`paginer-listes-restantes`](/openspec/changes/archive/2026-12-01-paginer-listes-restantes/proposal.md) (PRF-10) |
| Changement archivé du 2026-12-06 | [`fiabiliser-ma-veille`](/openspec/changes/archive/2026-12-06-fiabiliser-ma-veille/proposal.md) (PRF-07 et PRF-10 modifiées, PRF-17) |
| Changement archivé du 2026-12-07 | [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) (PRF-18, PRF-19) |
| Changement archivé du 2026-12-08 | [`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/proposal.md) (PRF-21, et l'exigence du sous-menu des thèmes, remplacée par PRF-23 ; PRF-21-S1 sans test qui lise les deux pages) |
| Changement archivé du 2026-12-10 | [`suivre-des-entites-cinema`](/openspec/changes/archive/2026-12-10-suivre-des-entites-cinema/proposal.md) (PRF-16 ; voir la fiche [`entites-suivies`](entites-suivies.md)) |
| Changements archivés du 2026-12-11 | [`enrichir-ma-veille`](/openspec/changes/archive/2026-12-11-enrichir-ma-veille/proposal.md) (PRF-11 à PRF-14) ; [`suivre-des-sujets`](/openspec/changes/archive/2026-12-11-suivre-des-sujets/proposal.md) (PRF-15 ; voir la fiche [`catalogue-sujets`](catalogue-sujets.md)) |
| Changement archivé du 2026-12-12 | [`afficher-un-profil-a-la-fois`](/openspec/changes/archive/2026-12-12-afficher-un-profil-a-la-fois/proposal.md) (PRF-02 modifiée, PRF-22) |
| Changement archivé du 2026-12-27 | [`nommer-profils-la-page-des-profils`](/openspec/changes/archive/2026-12-27-nommer-profils-la-page-des-profils/proposal.md) (PRF-19 modifiée) |
| Changement archivé du 2026-12-27 | [`limiter-motifs-des-actualites-a-l-existant`](/openspec/changes/archive/2026-12-27-limiter-motifs-des-actualites-a-l-existant/proposal.md) (PRF-23 modifiée) |
| Statut de la capacité | livrée ; la veille réglementaire ([`veille-reglementaire`](veille-reglementaire.md), livrée) sert le profil `expert-metier` : rappels d'échéance aux membres de l'espace dont le profil est actif (`argos-server/src/main/java/io/argos/alerting/RappelsReglementaires.java`, PRF-06), fiches validées restituées par le serveur MCP |
| Composants (arc42 §5) | `catalog`, `workspace`, `impact-engine`, `signal`, `API & Security`, `mcp-server` |

## Objectif

[EXIGENCE — ARCH-0060 (Accepté)] Permettre à chaque utilisateur de choisir un ou plusieurs **profils de veille**. Un profil décide de ce qu'Argos surveille pour lui et de la façon dont une information est jugée le concerner. Les deux premiers profils sont ceux du dossier v2.4 ; d'autres publics pourront être servis plus tard (demande du porteur, 2026-11-15).

Un profil n'est pas un rôle : il ne donne aucun droit (SEC-0055, PRF-05).

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur | active un ou plusieurs profils | [EXISTANT] — `#/profil`, `api/preference/PreferencesResourceTest`, E2E `e2e/tests/veille.spec.ts` |
| Administrateur d'espace | propose des profils par défaut à son équipe | [DÉCISION] — ARCH-0060 (Accepté), point 2 ; non réalisé : seuls les profils par défaut de la plateforme existent (`argos.preferences.profils-par-defaut`) |
| Administrateur plateforme | publie un profil au catalogue | [EXISTANT] — par configuration (`argos.catalogue.profils.manifestes`), `api/catalogue/ProfilDemonstrationTest` |
| Expert métier | valide les éléments soumis à garde-fou | [EXISTANT] — BE-0030 (remplace ADR-0018) ; `api/veille/VeilleProfilsTest#prf06S2FicheValidee` |
| DPO | revoit tout profil concernant des personnes | [DÉCISION] — ARCH-0060 (Accepté), « Do » : revoir avec le DPO un profil qui concerne des personnes |

## Périmètre et exclusions

Inclus : catalogue, profils actifs, veille du profil demandé ou union des veilles, profil affiché, deux profils initiaux, ajout d'un profil, garde-fous. Exclus : la réalisation des profils futurs, chacun relevant de son propre changement.

### Profils initiaux

| Profil | Sources | Objets suivis | Rapprochement | Garde-fous | Statut |
|---|---|---|---|---|---|
| `developpeur` | OSV, NVD, KEV, EPSS, CERT-FR, éditeurs, endoflife.date | projets, composants (SBOM, PURL) | PURL + plage de versions, déterministe | IA sans décision d'impact | [EXISTANT] au catalogue (`argos-server/src/main/resources/catalog/profils/developpeur.json`, `catalog/profil/CatalogueProfilsTest`) — BE-0058 (Acceptés) ; ADR-0012 (Rejeté) |
| `expert-metier` | Légifrance, net-entreprises, BOSS, DGCL, DGAFP, caisses de retraite | domaines métier, modules produits | nature, NOR, codes modifiés, dictionnaire métier | validation par l'expert avant diffusion ; aucun avis juridique | [EXISTANT] au catalogue (`argos-server/src/main/resources/catalog/profils/expert-metier.json`, `catalog/profil/CatalogueProfilsTest`), rapprochement mis en œuvre par `regintel` (`argos-server/src/main/java/io/argos/regintel/Qualification.java`) — BE-0030 (Accepté), qui remplace ADR-0018 |

### Manifeste de profil

[EXISTANT — `argos-server/src/main/java/io/argos/catalog/profil/`] Un profil est décrit par un manifeste JSON `catalog/profils/<identifiant>.json`, au format 1 :

| Champ | Contenu | Contrôle au démarrage |
|---|---|---|
| `formatManifeste` | version du format | vaut 1 |
| `identifiant` | minuscules, chiffres et tirets | égal au nom du fichier, unique |
| `version`, `libelle`, `description` | version du pack, textes affichés | renseignés |
| `categoriesSources`, `connecteurs` | sources surveillées et connecteurs de collecte | non vides |
| `rubriques` | `identifiant`, `libelle` et, facultatif, `categories` : catégories de sources que la rubrique range | au moins une, sans doublon ; chaque catégorie déclarée dans `categoriesSources` |
| `typesObjetsSuivis` | objets auxquels les signaux sont rapprochés | non vide |
| `strategies` | `identifiant` et `deterministe` | au moins une, toutes déterministes (BE-0058) |
| `gardeFous` | `type` et `description` | type parmi `VALIDATION_HUMAINE`, `IA_SANS_DECISION`, `AUCUN_AVIS_JURIDIQUE`, `AUCUN_AVIS_ELIGIBILITE`, `SOURCES_VERIFIEES` |
| `listes` (facultatif) | listes fermées des valeurs suivies : `typeObjet` et `valeurs` (`identifiant`, `libelle`) | type déclaré dans `typesObjetsSuivis`, une liste par type, non vide, valeurs sans doublon |

Les manifestes publiés sont listés par `argos.catalogue.profils.manifestes` ; un profil listé dans `argos.catalogue.profils.retires` n'est plus publié. Un manifeste invalide empêche le serveur de démarrer. Un test confronte au moteur d'impact les stratégies de `developpeur` (`catalog/profil/CatalogueProfilsTest#lesStrategiesDuProfilDeveloppeurSontImplementeesParLeMoteurDImpact`, `MatchRules.IMPLEMENTED_STRATEGIES`, tâche 3.3 cochée de `personnaliser-profils-et-affichage`). Le rapprochement d'`expert-metier` est mis en œuvre par `Qualification` (`argos-server/src/main/java/io/argos/regintel/Qualification.java`, nature, ministère, préfixe NOR, code modifié, mot-clé du titre ; `regintel/QualificationEtDatesTest`) : aucun code ni test ne cite l'identifiant `domaine-metier-nor` du manifeste, et aucun test ne confronte au code les connecteurs ni les stratégies d'`expert-metier` et d'`artiste`.

### Exemples de profils futurs (non engagés)

| Profil | Sources possibles | Objets suivis | Rapprochement pressenti | Garde-fous pressentis |
|---|---|---|---|---|
| `comedien` | annonces de casting, convention collective et règles de l'intermittence, festivals, offres de formation | spécialités, région, agenda | spécialité + région + date | sources publiques ; aucune donnée personnelle de tiers |
| `politique` | agenda et textes des assemblées, Journal officiel, rapports publics, consultations | thèmes, commissions, territoires | thème + institution + étape de procédure | sources institutionnelles, pluralité, aucune recommandation ni classement partisan par l'IA |

Le profil `artiste` est publié au catalogue (fiche [`profil-artiste`](profil-artiste.md), note du 2026-12-05 d'[ARCH-0060](../architecture/adr/ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md)) : il n'est pas un exemple. Ces exemples servent à vérifier que le modèle tient ; ils ne sont pas des exigences. Argos étant un produit ouvert à tous les publics ([DÉCISION] — GEN-0062, 2026-11-16), ils sont dans la cible ; leur réalisation suppose encore une revue des sources (licences, conditions d'usage) et des données personnelles.

## Préconditions et déclencheurs

Utilisateur authentifié ; profil publié au catalogue.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Activation / désactivation | `PUT /api/v1/preferences/profils` `{"profilsActifs": [...]}` : remplace l'ensemble | publié au catalogue, sinon refus 400 `PROFIL_INCONNU` ; ensemble vide refusé, 400 `AU_MOINS_UN_PROFIL` (PRF-01) | [EXISTANT] — `PreferencesResource`, `api/preference/PreferencesResourceTest` |
| Profil affiché | `PUT /api/v1/preferences/profil-affiche` `{"profilAffiche": "<profil>"}` ; champ `profilAffiche` de `GET /api/v1/preferences` : profil choisi s'il est actif, sinon le premier profil actif dans l'ordre du catalogue | profil parmi les profils actifs du compte, sinon 400 `DONNEE_INVALIDE` ; le choix est conservé quand le profil est désactivé et s'applique de nouveau à sa réactivation (PRF-22) | [EXIGENCE] — `2026-12-12-afficher-un-profil-a-la-fois` (archivé) — `PreferencesResource`, `api/preference/PreferencesResourceUnitaireTest`, `api/preference/PreferencesResourceTest` |
| Liste des profils de la barre | liste déroulante après « ARGOS », sans libellé visible, nommée « Profil affiché » pour les aides techniques et par son info-bulle, des profils actifs dans l'ordre du catalogue ; absente sans session, avec un seul profil actif ou quand le serveur ne rend pas `profilAffiche` ; un choix s'enregistre aussitôt, s'annonce et fait relire « Ma veille » et « Actualités » pour ce profil ; l'en-tête de « Ma veille » nomme le profil affiché | un choix refusé laisse le profil affiché et le dit ; les préférences sont relues à chaque changement de page (PRF-22) | [EXIGENCE] — `2026-12-12-afficher-un-profil-a-la-fois` (archivé) — `argos-ui/src/contenu/ChoixProfilAffiche.vue`, `argos-ui/tests/vues/profil-affiche.spec.ts`, `e2e/accessibilite/barre.spec.ts` |
| Profil demandé | paramètre facultatif `profil` de `GET /api/v1/me/veille`, `GET /api/v1/me/actualites` et `GET /api/v1/me/actualites/themes` : la réponse ne porte que sur ce profil et sur les abonnements `PERSONAL` qui lui sont rattachés (ABO-14) ; absent ou blanc : l'union des profils actifs, lue par les clients desktop antérieurs | profil actif de l'appelant, sinon 400 `DONNEE_INVALIDE` (PRF-02-S6) ; `profilsActifs` garde tous les profils actifs, `sommaire` ne porte que les rubriques du profil demandé | [EXIGENCE] — `2026-12-12-afficher-un-profil-a-la-fois` (archivé) — `io.argos.api.veille.PerimetreVeille`, `api/veille/VeilleParProfilTest` |
| Catalogue | `GET /api/v1/catalogue/profils` : identifiant, nom, description, version, rubriques, garde-fous | seuls les profils publiés | [EXISTANT] — `api/catalogue/CatalogueResourceTest` |
| Veille restituée | `GET /api/v1/me/veille?page=&size=` : page `{items, page, size, total, profilsActifs, sommaire}` (50 éléments par défaut, de 1 à 200 ; PRF-09) d'éléments (type, titre, date, profils, rubriques, garde-fous, mention de validation, projets visibles concernés, abonnements `PERSONAL` qui ont retenu l'élément, faits de la source) | union sans doublon des profils actifs et des abonnements `PERSONAL`, rubriques de chaque profil (PRF-02, décision Q-3) ; garde-fous des profils actifs appliqués (PRF-06) ; lectures sous la RLS, limitées aux espaces de l'appelant (PRF-05) | [EXISTANT] — `io.argos.api.veille.VeilleProfilsResource`, `UnionProfils`, `io.argos.api.SignauxAbonnements`, `api/veille/VeilleProfilsTest`, `api/veille/VeilleAbonnementsPersonnelsTest`, `api/veille/UnionProfilsTest` ; affichée par la vue « Ma veille » d'`argos-ui` (`#/veille`) |
| Actualités restituées | `GET /api/v1/me/actualites?page=&size=&theme=` : page `{items, page, size, total}` (schéma `PageActualiteVue`, éléments `ActualiteAffichee` : les champs de l'`Actualite` publiée par `GET /api/v1/veille-web/actualites` et `faits`, PRF-11-S3), triée par date décroissante, au format commun des listes (ARCH-0059 ; l'IHM demande 20 éléments par page, `TAILLE_PAGE_ACTUALITES`) ; `theme` filtre sur le thème de la source (WEB-08), « Sans thème » sur les sources sans thème (PRF-13-S5), reconnu sans égard à la casse, à la forme Unicode (accent décomposé), aux caractères de largeur nulle ni aux blancs entre les mots, comme le refus de ce nom à une source, un thème blanc ne filtre pas, un thème de plus de 40 caractères est refusé (400 `DONNEE_INVALIDE` ; décision du porteur du 2026-12-08, Q-3 de `enrichir-ma-veille`) | mêmes règles de visibilité que « Ma veille » : sources personnelles et sources des espaces dont l'appelant est membre, un article reçu par plusieurs sources paraît une fois ; sans jeton, 401 ; ajout sans rupture, `GET /api/v1/me/veille` et `GET /api/v1/veille-web/actualites` sont inchangés (PRF-21, PRF-23) | [EXISTANT] — `argos-server/src/main/java/io/argos/api/veille/ActualitesResource.java`, `io.argos.signal.web.ActualitesWeb` (`page`), `argos-server/src/test/java/io/argos/api/veille/ActualitesParThemeTest.java`, `api/veille/ActualitesFaitsTest` |
| Échéances des sujets suivis dans « Ma veille » | éléments `ECHEANCE_PRODUIT` de `GET /api/v1/me/veille` : produit, branche et nature (sortie, correctif, fin de support) dans le champ `echeance`, catégorie de source `versions` ou `fins-de-support` ; champ `calendrier` : état de fraîcheur de chaque produit (`A_JOUR` ou `EN_ERREUR`, dernière synchronisation, motif) ; champ `motifs` : sujets et abonnements qui ont retenu l'élément | sujets suivis = filtres `SUJET` des abonnements actifs de l'appelant, personnels et d'équipe, fiche courante ; fenêtre de 30 jours avant et après la date du jour (Q-7 de `suivre-des-sujets`) ; chaque échéance nomme son produit et n'est rattachée qu'aux sujets dont la fiche le contient ; un produit en échec garde ses échéances connues (PRF-15, SUJ-10, SUJ-11) | [EXISTANT] côté serveur — `argos-server/src/main/java/io/argos/api/veille/EcheancesDesSujets.java`, `VeilleProfilsResource` (`EcheanceVue`, `calendrier`), `VeilleProfilsTest#prf15S1FinDeSupportDUnProduitSuivi` à `#prf15S4CorrectifDUnSujetSuiviParLEquipe`, `#suj11S1FinDeSupportDUneDistribution`, `VeilleRequetesConstantesTest` ; IHM : le type de l'élément est la nature de l'échéance (« Sortie », « Correctif », « Fin de support »), le titre son produit puis sa version, la date et la source figurent dans les mentions et les sujets dans « Sujets suivis » (`argos-ui/src/contenu/veille-affichee.ts`, `argos-ui/tests/veille-affichee.test.mjs`, `argos-ui/tests/mises-en-page.test.mjs`, `argos-ui/tests/vues/veille.spec.ts`, Q-12 de la fiche [`catalogue-sujets`](catalogue-sujets.md#questions-ouvertes), tranchée) ; exigence [EXIGENCE] (`suivre-des-sujets`, archivé) |
| Thèmes d'actualités | `GET /api/v1/me/actualites/themes` : liste de `ThemeActualites` `{theme, total}`, un thème par entrée non vide, triée sans égard à la casse | le thème d'une actualité est celui de la première source visible qui l'a citée (réception la plus ancienne, PRF-13-S3), choisi par `PATCH /api/v1/veille-web/sources/{id}` ([`veille-rss-web`](veille-rss-web.md), WEB-08) ou attribué par la règle automatique (WEB-11, [EXIGENCE] — `2026-12-12-ranger-les-sources-automatiquement` (archivé)), libellé du sujet pour une source du catalogue ; deux thèmes qui ne diffèrent que par la casse sont un seul thème ; les actualités sans thème forment l'entrée « Sans thème », en dernier, après les thèmes des sources et ceux des entités suivies, dès qu'un thème nommé existe et qu'elle compte une actualité (PRF-13-S5) ; un thème présent en base qui se confond avec ce nom (même comparaison : casse, forme Unicode, caractères de largeur nulle, blancs entre les mots), que `PATCH` refuse, vaut l'absence de thème, dans la liste des thèmes comme dans la lecture filtrée, sans migration qui le vide ([DÉCISION] porteur du projet, 2026-12-09) ; liste vide tant qu'aucune source n'a de thème | [EXISTANT] — `ActualitesResource`, `ActualitesWeb` (`themes`), `api/veille/ActualitesThemesTest` (`prf13S5SansThemeDansLeMenuEtFiltre`, `prf13S5SansThemeAbsentDuMenuSansThemeNomme`, `prf13S2SansThemeVide`, `prf13S5ThemeRangeSousLeNomReserveValantSansTheme`, `prf13S5ThemeConfonduAvecLeNomReserveValantSansTheme`), `signal/web/NomsDeThemeTest`, `api/veille/ActualitesParThemeTest#prf20S1AucunThemeTantQueLesSourcesNEnOntPas` |
| Page « Actualités » | `#/actualites` d'`argos-ui`, ouverte par le lien simple « Actualités » de la barre : en tête, un filtre (navigation « Thèmes des actualités ») qui propose « Tous » puis les seuls thèmes non vides de `GET /api/v1/me/actualites/themes` avec leur nombre, relus avec chaque page ; le thème choisi est celui de la requête `?theme=`, son lien porte `aria-current="page"` ; liste de cartes (intertitre de la nature, source, date, lien, motifs sous « Suivi pour : » quand une entité suivie retient l'élément (un baromètre de l'emploi n'affiche pas le sien, son titre nomme déjà le métier et le territoire), rubrique « À savoir » qui porte l'extrait) rangée en maçonnerie (AFF-08), pagination ARCH-0059, états de chargement, d'erreur (« Réessayer ») et de page vide (invitation à choisir des sujets et lien « Gérer l'actualité » vers `#/abonner/actualite` ; « Sans thème » vide : aucune actualité des sources sans thème, sous ce nom quelle que soit l'écriture de l'adresse) ; hors des quatre mises en page de veille, qu'ARCH-0023 ne demande que pour « Ma veille » | texte de source rendu comme du texte, lien non web non cliquable ; le titre reçoit le focus à l'ouverture et au changement de page ; une panne de la lecture des thèmes laisse « Tous » et les thèmes déjà lus | [EXIGENCE — [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/proposal.md) (archivé), PRF-23 ; implémentée] — `argos-ui/src/views/ActualitesView.vue`, `argos-ui/src/api/actualites.ts`, `argos-ui/tests/vues/actualites.spec.ts` ; E2E `e2e/tests/actualites.spec.ts` |
| Choix des profils dans l'IHM | page « Profils » (`#/profil`, entrée « Profils » de l'icône de paramétrage) d'`argos-ui` : profils du catalogue, bascule d'un profil par l'ensemble complet envoyé à `PUT /api/v1/preferences/profils` | aucun contrôle dans l'IHM : le refus du serveur (`AU_MOINS_UN_PROFIL`, `PROFIL_INCONNU`) est affiché tel quel | [EXISTANT] — `argos-ui/src/views/profil/ChoixProfils.vue`, `argos-ui/tests/veille-profils.test.mjs` ; E2E `e2e/tests/veille.spec.ts` « 3.4, 3.9 » (activation d'`expert-metier` en plus de `developpeur`) |
| Fiche réglementaire par MCP | `get_regulatory_changes` : fiches validées seulement, avec `mentionValidation` et `mentionSource` ; un résumé venu du modèle porte `mentionIa` et `sourcesResumeIa` et sort balisé comme contenu externe dans `resumeIa` ([EXISTANT] [`mentionner-ia-dans-mcp`](/openspec/changes/archive/2026-12-09-mentionner-ia-dans-mcp/proposal.md), archivé le 2026-12-09) | aucune fiche en attente ou rejetée, même pour l'expert qui la voit dans la file de relecture (PRF-06) | [EXISTANT] — `OutilsReglementaires`, `mcp/ReglementaireMcpTest`, `api/veille/VeilleProfilsTest` |
| Manifeste de profil | sources, rubriques, objets suivis, stratégies, garde-fous | format 1 validé au démarrage (voir « Manifeste de profil ») ; les stratégies de `developpeur` sont confrontées au moteur d'impact par un test, celle d'`expert-metier` (`domaine-metier-nor`) est mise en œuvre par `regintel` (`Qualification`) sans test qui confronte l'identifiant du manifeste au code | [EXISTANT] partiel — `ValidateurManifeste`, `catalog/profil/CatalogueProfilsTest` |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Au moins un profil actif, cumul possible | PRF-01 | ARCH-0060 | [EXIGENCE] — `2026-11-19-personnaliser-profils-et-affichage` (archivé) ; service, contrainte en base et tests PRF-01-S1 à S3 (`api/preference/PreferencesResourceTest`) |
| Union des profils actifs, sans doublon | PRF-02 | ARCH-0060 | [EXIGENCE] — `2026-11-19-personnaliser-profils-et-affichage` (archivé) ; `api/veille/UnionProfilsTest`, `api/veille/VeilleProfilsTest` : un élément relève d'un profil actif quand une rubrique du profil range l'une de ses catégories de sources ; il est restitué une fois, avec les rubriques de chacun de ces profils |
| Sources des abonnements `PERSONAL` ajoutées à l'union, dans la limite des droits | PRF-02 (S3, S4), ABO-04, ABO-05 | décision Q-3 (2026-11-16) | [EXIGENCE] — `2026-11-19-personnaliser-profils-et-affichage` (archivé) ; les avis de sécurité retenus par les abonnements `PERSONAL` actifs de l'appelant s'ajoutent à l'union ; un même avis est restitué une fois ; ses projets concernés restent limités aux espaces de l'appelant (`api/veille/VeilleAbonnementsPersonnelsTest`) |
| Avec un profil demandé, ses seuls éléments : catégories de ses rubriques, avis des abonnements `PERSONAL` rattachés au profil, thème « Cinéma et séries » ou « Musique » pour `culture`, « Emploi » pour `emploi`, sources du catalogue des sujets que désignent les abonnements du profil et les abonnements `TEAM`. Les sources web personnelles et d'espace ne sont rattachées à aucun profil et paraissent avec chacun. Les abonnements `TEAM` n'entrent pas dans « Ma veille », hormis les versions et fins de support des sujets suivis par l'équipe, que le profil `developpeur` range dans ses rubriques (PRF-15-S4). Le garde-fou d'un profil actif s'applique aussi quand un autre profil est affiché (PRF-06) | PRF-02 (S5 à S7), ABO-14 | porteur, 2026-12-11 et 2026-12-12 ; [ARCH-0060](../architecture/adr/ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md) | [EXIGENCE] — `2026-12-12-afficher-un-profil-a-la-fois` (archivé) ; `api/veille/VeilleParProfilTest`, `api/veille/SourcesEditorialesDesSujetsTest#prf02S5ActualitesDuProfilDemande`, `api/veille/UnionProfilsTest#prf06GardeFouDUnProfilActifNonAffiche` |
| Avec un profil demandé, « Actualités » joint le socle commun : sources des sujets suivis en `TEAM`, sources web personnelles et d'espace | PRF-24 | porteur, 2026-12-11 et 2026-12-12 ; [ARCH-0060](../architecture/adr/ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md) | [EXIGENCE] — `2026-12-12-afficher-un-profil-a-la-fois` (archivé) ; `api/veille/SourcesEditorialesDesSujetsTest`, `api/veille/ActualitesParThemeTest` |
| Profils initiaux `developpeur` et `expert-metier` | PRF-03 | ARCH-0060 ; BE-0058 ; BE-0030 (remplace ADR-0018) | [EXIGENCE] — `2026-11-19-personnaliser-profils-et-affichage` (archivé) ; au catalogue (PRF-03-S1, `catalog/profil/CatalogueProfilsTest`) ; rapprochement de `developpeur` par la règle PURL + plage de versions du moteur d'impact, sans IA (PRF-03-S2) ; `expert-metier` reçoit les rappels d'échéance réglementaires de son espace (`RappelsReglementaires`, `chain/ParcoursReglementaireTest`) et les fiches validées par MCP (`OutilsReglementaires`) |
| Ajout d'un profil sans effet sur les autres | PRF-04 | ARCH-0060 | [EXIGENCE] — `2026-11-19-personnaliser-profils-et-affichage` (archivé) ; la veille ne dépend que des profils actifs : un profil publié n'ajoute ni rubrique, ni élément, ni mention à qui ne l'active pas (`api/catalogue/ProfilDemonstrationTest`) |
| Aucun droit accordé | PRF-05 | ARCH-0060 ; SEC-0055 ; ABO-05 | [EXIGENCE] — `2026-11-19-personnaliser-profils-et-affichage` (archivé) ; tests inter-espaces avec RLS (`chain/ProfilsDeVeilleTest`) et règle ArchUnit `architecture/PreferencesIsolationTest` |
| Garde-fous appliqués avant diffusion, partout | PRF-06 | ARCH-0060 ; BE-0030 (remplace ADR-0018) | [EXIGENCE] — `2026-11-19-personnaliser-profils-et-affichage` (archivé) ; `api/veille/VeilleProfilsTest`, `mcp/ReglementaireMcpTest` ; par le serveur : veille (`/api/v1/me/veille`) et serveur MCP (`get_regulatory_changes`) ; une fiche réglementaire non validée n'est jamais candidate, et le garde-fou `VALIDATION_HUMAINE` d'un profil actif écarte tout élément non validé qu'il range |
| Limite de débit par compte de 60 requêtes par minute sur `GET /api/v1/me/veille` (`argos.veille.debit.requetes-par-minute`), compteur distinct de celui de la recherche ; au-delà, 429 avec `Retry-After`, refus journalisé `LIMITE_DEBIT`, aucune donnée de veille lue | PRF-08 | AUD-SEC-09 ; décision du porteur, 2026-11-24 | [EXIGENCE] — `durcir-autorisations-et-debits` (archivé) ; `api/recherche/LimiteDebitRechercheVeilleTest` |
| « Ma veille » est restituée par pages au format commun des listes (ARCH-0059), triée par date décroissante (sans date en dernier), puis type et identifiant ; l'IHM affiche le total, la position et les boutons de page | PRF-09 | AUD-PER-06 ; ADR-0040 ; décisions du porteur, 2026-11-27 | [EXIGENCE] — `2026-11-27-accelerer-requetes-chaudes` (archivé) ; `api/veille/VeillePagineeTest`, `argos-ui/tests/vues/veille.spec.ts` |
| `total` est le nombre exact d'éléments de l'union et chaque élément est atteignable par pagination, sans nombre maximal d'impacts ou de fiches lus ni profondeur de page maximale : les avis impactant un projet et les fiches réglementaires validées sont lus jusqu'à la fin de la page demandée et comptés par la base, leur contenu n'est lu que pour la page (DF-PRF-3) | PRF-10 | AUD-PER-37 ; absence de profondeur maximale : décision du porteur, 2026-11-29 | [EXIGENCE] — `paginer-listes-restantes`, [`fiabiliser-ma-veille`](/openspec/changes/archive/2026-12-06-fiabiliser-ma-veille/proposal.md) (archivés) ; `api/veille/VeilleTotalExactTest` (PRF-10-S5) |
| Une page de « Ma veille » est composée en un nombre de requêtes qui ne dépend ni du nombre d'avis ni du nombre de fiches de la page, ni des impacts, paquets et projets de chacun, ni du nombre d'avis que retiennent les abonnements | PRF-17 | AUD-TST-39 | [EXIGENCE] — [`fiabiliser-ma-veille`](/openspec/changes/archive/2026-12-06-fiabiliser-ma-veille/proposal.md) (archivé) ; `api/veille/VeilleRequetesConstantesTest` |
| `sommaire` donne chaque rubrique des profils actifs, dans l'ordre des profils puis de chaque manifeste, avec le nombre d'éléments de toute la veille qui en relèvent, quelle que soit la page ; un élément que seuls des abonnements `PERSONAL` retiennent ne relève d'aucune. Les avis impactants et leur total sont comptés par la base en une même requête | PRF-09, PRF-10 | décision du porteur, 2026-12-05 | [EXISTANT] — `api/veille/VeilleTotalExactTest`, `api/veille/VeilleProfilsTest`, `impact/AvisImpactantsTest` |
| Les avis impactants de « Ma veille » sont lus espace par espace sur l'index partiel des impacts actifs (V34), un impact par avis : un petit espace ne parcourt ni les impacts des autres espaces ni les impacts résolus, et le coût suit le nombre d'avis impactants, non celui des impacts ; les signaux des abonnements sont cherchés par une sous-requête indexée par critère | PRF-07 | AUD-PER-06, AUD-PER-26 | [EXISTANT] — `argos-server/src/main/resources/db/migration/V34__index_avis_impactants.sql`, `argos-server/src/main/java/io/argos/impact/AvisImpactants.java` (lecture par sauts sur `project_impact_actifs_avis`), `impact/AvisImpactantsTest` ; la cible de latence qui en découle est [EXIGENCE] (PRF-07-S3, changements `2026-11-27-accelerer-requetes-chaudes` et `paginer-listes-restantes` archivés) |
| Page « Actualités », ouverte par un lien simple : éléments informatifs que l'utilisateur peut voir, paginés par date décroissante ; filtre dans la page avec « Tous » et les thèmes non vides et leur nombre, adresse `#/actualites?theme=` ; un élément reçu par plusieurs sources paraît une fois ; un élément retenu par une entité suivie porte ses motifs, une actualité de source web n'en porte aucun ; rien à lire : invitation et lien vers « Gérer l'actualité » | PRF-23 | porteur, 2026-12-07, 2026-12-11 et 2026-12-24 ; PRF-12, PRF-13, SUJ-10 | [EXIGENCE] — `2026-12-12-refondre-navigation-et-pages` (archivé) : `argos-ui/src/views/ActualitesView.vue`, `argos-ui/tests/vues/actualites.spec.ts` (PRF-23-S1 à S5), `argos-ui/tests/vues/navigation.spec.ts` et `argos-ui/tests/navigation-entrees.test.mjs` (lien simple, repère sur un thème filtré, adresse), `api/veille/ActualitesParThemeTest` (lecture par thème côté serveur ; motifs : `prf16S3S4ContenuDesSections`, `prf23S5ActualiteDUneSourceWebSansMotif`), E2E `e2e/tests/actualites.spec.ts` ; sans thème de source (WEB-08), le filtre ne propose que « Tous » et un thème demandé donne une page vide |
| Répartition : « Ma veille » ce qui peut demander une action (avis de sécurité, nouvelles versions, correctifs, fins de support dont ceux des sujets suivis, fiches réglementaires), « Actualités » ce qui informe (articles des sources web, sorties et disponibilités d'œuvres, parutions musicales, baromètres de l'emploi) ; aucun élément dans les deux pages | PRF-21 | porteur, 2026-12-07 | [EXISTANT] partiel — sur le code actuel, `GET /api/v1/me/veille` ne restitue que des avis de sécurité, des fiches réglementaires et les échéances des sujets suivis, `GET /api/v1/me/actualites` que des articles de sources web (`api/veille/ActualitesParThemeTest#prf21S2UnElementNeParaitPasDansLesDeuxPages`) ; les échéances de PRF-15 paraissent dans « Ma veille » seulement (`GET /api/v1/me/veille`, type `ECHEANCE_PRODUIT`) ; les autres natures (sorties, parutions, baromètres) arrivent avec leurs changements et respectent la règle ; l'exigence est [EXIGENCE] ([`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/proposal.md), archivé le 2026-12-08) |
| Les rubriques `versions` et `fins-de-support` du profil `developpeur` sont remplies, pour les produits des sujets suivis, par les sorties, correctifs et fins de support de la copie locale d'endoflife.date ; les produits des fiches rejoignent la synchronisation quotidienne ; une échéance cite sa source, son produit et ses sujets | PRF-15 | demande du porteur du projet, 2026-11-29 ; manifeste `developpeur` ; ABO-10 ; SUJ-10, SUJ-11 ; D-7 | [EXISTANT] côté serveur — `argos-server/src/main/java/io/argos/api/veille/EcheancesDesSujets.java`, `argos-server/src/main/java/io/argos/releaseradar/CalendrierSorties.java` (`echeancesProduits`), `argos-server/src/main/java/io/argos/impact/RadarProjets.java` (`produitsASynchroniser`) ; `VeilleProfilsTest` (S1 à S4), `SynchronisationProduitsDesSujetsTest` (S3), `CalendrierCyclesDeVieTest#echeancesDeProduitsDesignesSansReferentielDEspace` ; première synchronisation réelle contre endoflife.date constatée sur l'installation du porteur le 2026-12-11 (dix produits `A_JOUR`, tâche 2.2 de `suivre-des-sujets`) ; exigence [EXIGENCE] ([spec de référence](/openspec/specs/profils-veille/spec.md), `suivre-des-sujets` archivé) |

## Droits d'accès et restrictions

Les droits (RBAC + RLS) s'appliquent avant les profils. Un profil peut seulement restreindre ce qui est restitué, jamais l'élargir.

## Effets de bord observables

Modification des profils actifs de l'utilisateur ; la veille restituée change en conséquence.

## Qualités mesurables

[QUESTION] Aucune cible propre de restitution métier ; voir la cible de restitution du dossier v2.4 §10.

[EXIGENCE] Latence de `GET /api/v1/me/veille` (PRF-07, changement `optimiser-ma-veille`, archivé) : p95 < 500 ms avec le jeu de référence de la campagne de performance (décisions K2 et K3 du porteur du projet, 2026-11-19 ; cible de PERF-01), contenu restitué inchangé. Dernière mesure : [rapport de la campagne](../architecture/quality/mesure-performance-api-mcp.md). [EXIGENCE — [`fiabiliser-ma-veille`](/openspec/changes/archive/2026-12-06-fiabiliser-ma-veille/proposal.md) (archivé), PRF-07-S4] Même cible avec des avis dont le texte de source dépasse 20 000 caractères, en page 0 et en page profonde, de taille 50 et 200 ; le texte de la source est analysé une fois, à l'enregistrement de l'avis (décision du porteur, 2026-12-05). Mesure du 2026-12-06 ([rapport JSON](/e2e/resultats/performance/pages-profondes-2026-12-06.json)) : p95 de 91,7 à 185,2 ms pour les pages de 50 avis, 424,2 et 428,3 ms pour les pages de 200 avis, toutes dans la cible.

## Diagrammes

### DF-PRF-1 — Ce que décrit un profil

- **Question** : de quoi un profil de veille est-il composé, et qu'est-ce qu'il ne contient pas ?
- **Type** : UML classes
- **Portée** : implémentation de `personnaliser-profils-et-affichage`
- **Exigences** : PRF-01, PRF-03, PRF-04, PRF-05

```mermaid
classDiagram
    class ProfilVeille {
        identifiant
        libelle
        version
    }
    class CategorieSource
    class Rubrique
    class TypeObjetSuivi
    class StrategieRapprochement {
        deterministe
    }
    class GardeFou
    class Role
    ProfilVeille "1" --> "1..*" CategorieSource : surveille
    ProfilVeille "1" *-- "1..*" Rubrique : classe en
    ProfilVeille "1" --> "1..*" TypeObjetSuivi : rapproche de
    ProfilVeille "1" --> "1..*" StrategieRapprochement : utilise
    ProfilVeille "1" *-- "0..*" GardeFou : impose
    note for Role "Aucun lien avec ProfilVeille :\nles droits restent décidés par les rôles"
```

Un profil assemble des briques existantes (connecteurs, stratégies). `Role` est représenté pour montrer l'absence de lien : activer un profil ne donne aucun droit.

### DF-PRF-2 — Veille d'un utilisateur à plusieurs profils

- **Question** : comment se compose la veille d'un utilisateur qui cumule deux profils ?
- **Type** : organigramme
- **Portée** : implémentation de `personnaliser-profils-et-affichage`
- **Exigences** : PRF-02, PRF-05, PRF-06

```mermaid
flowchart LR
    S["Signaux collectés<br/>(communs à tous)"] --> D["Filtre des droits<br/>RBAC + RLS"]
    D --> P1["Profil developpeur<br/>rapprochement SBOM"]
    D --> P2["Profil expert-metier<br/>rapprochement domaines"]
    P1 --> G["Garde-fous des profils<br/>(validation, neutralité)"]
    P2 --> G
    G --> U["Union sans doublon<br/>avec rubriques"]
    U --> V["Veille de l'utilisateur<br/>dans sa mise en page"]
```

Les signaux sont collectés une seule fois pour tous. Les droits passent en premier ; chaque profil actif ajoute les éléments qui le concernent ; les garde-fous retirent ce qui n'est pas encore diffusable ; l'union élimine les doublons.

### DF-PRF-3 — Composition d'une page de « Ma veille »

- **Question** : comment produire une page, un total et un sommaire sans lire tous les impacts ?
- **Type** : UML séquence
- **Portée** : implémentation de `paginer-listes-restantes` et de [`fiabiliser-ma-veille`](/openspec/changes/archive/2026-12-06-fiabiliser-ma-veille/proposal.md), changements archivés
- **Exigences** : PRF-09, PRF-10, PRF-17

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant R as VeilleProfilsResource
    participant C as CompositionVeille
    participant Q as AvisImpactants
    participant A as SignauxAbonnements
    participant F as FichesReglementaires
    participant D as DecompteVeille
    R->>C: page demandée, profils actifs
    C->>Q: premiers avis impactants, jusqu'à la fin de la page
    Q-->>C: identifiants et dates
    C->>F: premières fiches validées visibles, jusqu'à la fin de la page
    F-->>C: identifiants, espaces et dates
    C->>A: signaux des abonnements PERSONAL, bornés par abonnement
    A-->>C: avis des abonnements
    C->>C: union, garde-fous, tri, tranche de la page
    C->>D: union triée, premiers avis impactants et fiches, avis des abonnements
    opt les profils actifs retiennent les avis impactants
        D->>Q: nombres d'avis impactants, tous et hors abonnements
        Q-->>D: deux décomptes
    end
    opt les profils actifs retiennent les fiches
        D->>F: nombre de fiches validées visibles
        F-->>D: décompte
    end
    D-->>C: total et sommaire
    C->>C: signaux, textes réduits et projets des seuls avis de la page
    C->>F: contenu des seules fiches de la page
    C-->>R: page, total et sommaire
```

Les deux lectures d'`AvisImpactants` parcourent par sauts l'index `project_impact_actifs_avis` (V34) : un impact lu par couple (espace, avis), la politique RLS de `project_impact` n'étant évaluée que sur ces lignes.

Chaque source est lue triée selon l'ordre de la veille : la page demandée est contenue dans la fusion de leurs préfixes. Quand les profils actifs retiennent les avis impactants, la base les compte en une requête : tous, et hors abonnements ; quand ils retiennent les fiches, la base compte les fiches validées visibles. Le total additionne le nombre d'avis impactants hors abonnements, les avis des abonnements retenus et le nombre de fiches : un avis présent dans deux sources est compté une fois. Le sommaire attribue chaque décompte aux rubriques de sa source, les mêmes pour tous ses éléments. Le nombre de requêtes d'une page ne dépend que des sources lues (PRF-17).

### DF-PRF-4 — Choix des profils actifs

- **Question** : que traverse le choix des profils actifs, de la page « Profils » à la base, et qu'est-ce qui le refuse ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] vérifié (`argos-ui/src/views/profil/ChoixProfils.vue`, `argos-ui/src/contenu/profil-affiche.ts`, `argos-ui/src/api/veille.ts`, `io.argos.api.preference.PreferencesResource` et `ResolutionPreferences`, `io.argos.catalog.profil.CatalogueProfils`, `io.argos.workspace.preference.PreferencesService` et `PreferencesRepository`, migration `V7__preferences_utilisateur.sql` ; `api/preference/PreferencesResourceUnitaireTest`, `argos-ui/tests/vues/profils-veille.spec.ts`)
- **Exigences** : PRF-01, PRF-19, PRF-22

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor U as Utilisateur
    participant V as ChoixProfils
    participant R as PreferencesResource
    participant C as CatalogueProfils
    participant S as PreferencesService
    participant DB as PostgreSQL
    participant X as ResolutionPreferences

    U->>V: coche ou décoche un profil
    V->>R: PUT /api/v1/preferences/profils, ensemble entier
    loop chaque profil demandé
        R->>C: estPublie(profil)
    end
    alt un profil n'est pas publié
        R-->>V: 400 PROFIL_INCONNU (PRF-01-S3)
        V-->>U: message du refus, profils inchangés
    else tous publiés
        R->>S: remplacerProfils(compte, ensemble)
        alt ensemble vide
            S-->>R: AucunProfilActifException
            R-->>V: 400 AU_MOINS_UN_PROFIL (PRF-01-S2)
            V-->>U: message du refus, profils inchangés
        else au moins un profil
            S->>DB: écrire profils_actifs pour le compte
            S->>DB: relire les préférences du compte
            R->>X: resoudre(préférences enregistrées)
            X-->>R: profils actifs et profil affiché
            R-->>V: 200 PreferencesEffectives
            V-->>U: profils à jour, sections artiste selon le profil (PRF-19-S2)
        end
    end
```

| Étape | Précision |
|---|---|
| Entrée | `activerProfils` de `argos-ui/src/contenu/profil-affiche.ts` envoie l'ensemble des profils actifs après bascule, jamais un seul profil ; corps `ChoixProfils`. |
| Sans session | 401 de la ressource `@Authenticated`, avant tout contrôle. |
| Écriture | Table `workspace_preference_utilisateur`, colonne `profils_actifs`, triée, sous le contexte du compte. La contrainte de la table refuse aussi un tableau vide (`cardinality(profils_actifs) >= 1`). |
| Résolution | `ResolutionPreferences.resoudre` ne garde que les profils publiés, signale les autres dans `profilsIndisponibles`, et applique `argos.preferences.profils-par-defaut` quand aucun profil enregistré n'est publié. |
| Profil affiché | Un profil affiché qui n'est plus actif laisse place au premier profil actif dans l'ordre du catalogue (PRF-22-S3). Son choix passe par `PUT /api/v1/preferences/profil-affiche`, refusé en 400 `DONNEE_INVALIDE` pour un profil inactif ou inconnu. |
| Retour à l'IHM | `retenir` pose les profils reçus dans l'état partagé : la liste de la barre et les vues ouvertes se relisent sans rechargement. |

### DF-PRF-5 — État d'un profil pour un compte

- **Question** : par quels états un profil du catalogue passe-t-il pour un compte, et quelles transitions sont refusées ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : [EXISTANT] vérifié (`io.argos.workspace.preference.PreferencesService` et `PreferencesRepository`, `io.argos.api.preference.ResolutionPreferences`, `ActivationProfilParDefaut`, `io.argos.api.SuivisPersonnels` ; `api/preference/PreferencesResourceUnitaireTest`, `workspace/ActivationProfilAtomiqueTest`, `api/SujetsResourceTest#suj03S1PremierSuivi`)
- **Exigences** : PRF-01, PRF-04, PRF-22, SUJ-03, SUJ-04

```mermaid
stateDiagram-v2
    state "inactif" as Inactif
    state "actif" as Actif
    state "indisponible" as Indisponible

    [*] --> Actif: compte créé, profil par défaut
    [*] --> Inactif: autre profil publié
    Inactif --> Actif: choix dans « Profils »
    Inactif --> Actif: suivi d'un objet de ce profil
    Actif --> Inactif: choix dans « Profils », un autre profil reste actif
    Actif --> Actif: retrait du dernier profil refusé (400)
    Actif --> Indisponible: profil retiré du catalogue
    Indisponible --> Actif: profil publié de nouveau
    Indisponible --> [*]: nouveau choix enregistré sans lui
```

| Transition | Mécanisme | Preuve |
|---|---|---|
| Compte créé | `ActivationProfilParDefaut` observe `CompteCree` et appelle `activerSiAucun` : sans effet si le compte a déjà des profils enregistrés | `api/comptes/PremiereConnexionTest`, `workspace/PreferencesServiceTest` |
| Choix dans « Profils » | `PUT /api/v1/preferences/profils` remplace l'ensemble (DF-PRF-4) | `PreferencesResourceUnitaireTest#prf01S1CumulDeDeuxProfils` |
| Suivi d'un objet | Suivre un sujet, une entité ou un baromètre ajoute le profil de l'abonnement, sous verrou de la ligne du compte ; ne plus suivre ne désactive rien (SUJ-04) | `workspace/ActivationProfilAtomiqueTest` |
| Retrait du dernier profil | 400 `AU_MOINS_UN_PROFIL`, ensemble inchangé | `PreferencesResourceUnitaireTest#prf01S2DesactivationDuDernierProfil` |
| Profil absent du catalogue | 400 `PROFIL_INCONNU` : un profil non publié n'entre jamais dans l'ensemble enregistré | `PreferencesResourceUnitaireTest#prf01S3ProfilAbsentDuCatalogue` |
| Indisponible | Le profil reste enregistré mais `ResolutionPreferences` l'ignore et le rend dans `profilsIndisponibles` ; si aucun profil enregistré n'est publié, les profils par défaut de la plateforme s'appliquent | `io.argos.api.preference.ResolutionPreferences` |

Aucun état ne laisse un compte sans profil actif : l'ensemble enregistré n'est jamais vide, et la résolution retombe sur les profils par défaut, eux-mêmes publiés (le démarrage échoue sinon). L'état d'un profil ne donne et ne retire aucun droit (PRF-05).

### Présentation par priorité (PRF-14)

[EXISTANT — [`enrichir-ma-veille`](/openspec/changes/archive/2026-12-11-enrichir-ma-veille/proposal.md), tâche 3.2, côté serveur] `GET /api/v1/me/veille` accepte `ordre` : `DATE` (par défaut, ordre ci-dessus) ou `PRIORITE` ; toute autre valeur est refusée (400, `DONNEE_INVALIDE`, attribut `ordre`). Par priorité, la page range d'abord les avis impactants (impact ouvert ou confirmé sur un projet visible), du plus grave au moins grave (`LOW` 1, `MODERATE` et `MEDIUM` 2, `HIGH` 3, `CRITICAL` 4, gravité absente ou non graduée 0), puis les fiches réglementaires, puis tout le reste ; à rang égal, la date la plus récente d'abord, puis le type et l'identifiant (`io.argos.api.veille.OrdreVeille`). La base lit les avis impactants dans cet ordre (`AvisImpactants.premiers` avec `Tri.GRAVITE`, rang `gravite_rang` de `signal_public`, migration V46) : la page demandée est contenue dans le préfixe lu, sans lecture de toute la veille. La présentation est une préférence du compte, partagée entre web et desktop (PRF-14-S3, tâche 3.3) : `PUT /api/v1/preferences/presentation` avec `{presentation}` (`DATE` ou `PRIORITE`, casse indifférente ; autre valeur : 400 `PRESENTATION_INCONNUE`, sans effet sur le choix enregistré) l'enregistre (colonne `presentation_veille`, migration V47) et `GET /api/v1/preferences` la restitue (`presentation` appliquée, `DATE` par défaut ; `presentationChoisie`, nulle si jamais choisie). Sans `ordre`, `GET /api/v1/me/veille` applique la présentation enregistrée, pour tout client ; `ordre` la remplace pour une lecture. « Ma veille » propose le choix « Par date » / « Par priorité » (`VeilleView.vue`), l'enregistre puis relit la veille depuis sa première page.

### Faits de la source (PRF-11)

[EXISTANT — [`enrichir-ma-veille`](/openspec/changes/archive/2026-12-11-enrichir-ma-veille/proposal.md), tâches 1.1, 1.2, 1.4 et 2.1] Chaque élément porte `faits` : `extrait`, `paquets`, `autresPaquets`, `action` (`io.argos.api.veille.FaitsSource` et `ExtraitSource` pour la présentation ; `io.argos.impact.ActionMiseAJour` pour l'action ; `io.argos.signal.TexteSource`, `TexteSansBalisage`).

- **Extrait** : texte brut de 400 caractères au plus (`argos.veille.faits.extrait-max`), coupé entre deux mots, pris sur les 20 000 premiers caractères. Avis : texte de la source d'avis, lu comme du Markdown CommonMark : titres, emphase, listes à puces et liens web deviennent du texte ; le code et le HTML restent écrits tels quels, jamais interprétés. La source est recopiée quand un signe peut porter du sens (lien dont la cible n'est pas une adresse web, renvoi numéroté, emphase par soulignés ou au milieu d'un mot, comparaison de versions en tête de ligne, numéros de liste). Fiche réglementaire : début du texte officiel, déjà brut, où rien n'est interprété. L'IHM le présente comme « Extrait de la source ». [EXIGENCE — [`fiabiliser-ma-veille`](/openspec/changes/archive/2026-12-06-fiabiliser-ma-veille/proposal.md) (archivé), D3, PRF-07-S4 ; `api/veille/ExtraitSourceTest`, `signal/TexteReduitEnregistreTest`] Le texte d'un avis est analysé une fois, à l'enregistrement du signal : son texte réduit (`signal.summary_reduit`, migration `V37__texte_reduit_des_avis.sql`), suivi d'une suspension quand seul son début a été lu, est lu en une requête pour les avis de la page, qui n'en coupe que le début ; un signal enregistré avant V37 est repris par la tâche `signal-reprise-textes` (`argos-server/src/main/java/io/argos/signal/RepriseTextesAvis.java`), et analysé à la lecture tant qu'il ne l'est pas ([EXISTANT]).
- **Paquets d'un avis** : ceux qu'utilisent les projets des espaces de l'appelant d'après les impacts actifs, à défaut tous ceux de l'avis ; 5 au plus (`argos.veille.faits.paquets-max`), `autresPaquets` compte les paquets de l'avis non détaillés.
- **Versions** : `plages` (intervalles), `versions` (énumérées par la source sans intervalle), `corrigees` et `sansCorrectif` (intervalles sans version corrigée), chacune réduite à ses 10 derniers éléments (`argos.veille.faits.versions-max`), les autres comptés ; les intervalles de révisions (`GIT`) ne sont pas des versions et sont ignorés. L'IHM dit pour quoi aucune version corrigée n'est connue.
- **Action** : pour chaque paquet détaillé, utilisé par un projet visible, dont la source donne une version corrigée pour tout ce qu'elle déclare touché : « Mettre … à la version … » quand l'impact enregistré d'une version utilisée est `EXACT` ou `PROBABLE`, ou quand, tous les impacts étant `A_VERIFIER`, la règle de corrélation (`MatchRules.versionAffected`, appliquée par `ActionMiseAJour` de `impact`) établit qu'une version utilisée est touchée, à défaut « Vérifier la version de … : corrigée en … » quand la règle ne peut pas conclure pour une version utilisée (inconnue, illisible, plage non interprétable) ; aucune action sinon, ni quand une version corrigée n'a pas la forme d'un numéro de version. Un paquet dont le nom donné par la source contient des blancs, ou désigne un autre paquet que celui rapproché, est nommé par sa clé.

- **Actualités** (PRF-11-S3) : `GET /api/v1/me/actualites` ajoute `faits` à chaque actualité, de la même forme : l'extrait du texte de la source (déjà réduit en texte brut à la collecte, borné à 400 caractères comme celui d'un avis, `argos.veille.faits.extrait-max`), jamais de paquet ni d'action. Quand la source ne donne que le titre, `extrait` est absent et l'IHM l'écrit (« La source ne donne que le titre. ») ; aucun extrait n'est fabriqué. Le champ `contenu` reste inchangé. Une actualité ne figure jamais dans `GET /api/v1/me/veille` (PRF-21). Son intertitre nomme sa nature (« Article », « Page modifiée », à défaut « Actualité »), sans décor d'avis de recherche, de signalement ni d'alerte (AFF-06-S1, décision du porteur du 2026-12-08, Q-11) : `argos-ui/src/contenu/actualite-affichee.ts`.

Bornes et conditions de l'action : [DÉCISION] porteur du projet, 2026-12-04. Consigne et niveau affiché viennent du même verdict : tant qu'un avis modifié attend sa recorrélation, la consigne suit l'impact enregistré et non l'avis courant, puis redevient conforme à l'avis à la recorrélation [DÉCISION] porteur du projet, 2026-12-05.

## Critères d'acceptation

Scénarios PRF-01-S1 à PRF-10-S5 et PRF-17-S1 à PRF-19-S4 de la [spec de référence](/openspec/specs/profils-veille/spec.md) (PRF-07-S1 et S2 : [delta de `optimiser-ma-veille`](/openspec/changes/archive/2026-11-20-optimiser-ma-veille/specs/profils-veille/spec.md) ; PRF-09-S1 à S4 : [delta de `2026-11-27-accelerer-requetes-chaudes`](/openspec/changes/archive/2026-11-27-accelerer-requetes-chaudes/specs/profils-veille/spec.md)) ; PRF-11-S1 à S11 et PRF-12-S1 à PRF-14-S3 (changement `enrichir-ma-veille`, archivé) ; PRF-21-S1 à S3 du [delta du changement `regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/specs/profils-veille/spec.md) ; PRF-15-S1 à S4 (changement `suivre-des-sujets`, archivé) ; PRF-02-S5 à S7, PRF-24-S1 et PRF-22-S1 à S4 (changement `afficher-un-profil-a-la-fois`, archivé) ; PRF-23-S1 à S3 du [delta de `refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/specs/profils-veille/spec.md) ; PRF-23-S4 et S5 du [delta de `limiter-motifs-des-actualites-a-l-existant`](/openspec/changes/archive/2026-12-27-limiter-motifs-des-actualites-a-l-existant/specs/profils-veille/spec.md).

## Interprétations introduites par un changement

- « Au moins un profil actif » (PRF-01, décision D3) : non exprimé par la demande, à faire valider.
- Profils proposés par l'équipe : repris de la logique du socle d'équipe (ABO-03) ; désactivables tant qu'un profil reste actif (Q-2, décidé le 2026-11-16). Non implémentés : ils supposent les équipes du module `workspace`.
- Profils appliqués à un utilisateur qui n'a jamais choisi, ou dont tous les profils ont été retirés : profils par défaut de la plateforme (`argos.preferences.profils-par-defaut`, valeur `developpeur`). Non exprimé par la demande, à faire valider. Les profils proposés par l'équipe n'existent pas ; ces profils par défaut en tiennent lieu.
- Profil activé à la création d'un compte (Q-3 de `comptes-acces`) : l'événement `CompteCree` enregistre `developpeur` dans les préférences du compte s'il n'a encore aucun profil (`io.argos.api.preference.ActivationProfilParDefaut`).
- Clé des préférences : identifiant du compte Argos (table `compte`), relié au sujet OIDC du jeton ; jamais le nom du principal, qui peut changer ou être réattribué. Sous le rôle applicatif `argos_app`, la RLS n'expose à un compte que ses propres préférences.
- [EXISTANT] « Élément qui relève d'un profil » (PRF-02) : une rubrique du profil range l'une des catégories de sources de l'élément (champ `categories` des rubriques). `developpeur` range `avis-securite` en `securite` ; `expert-metier` range `textes-officiels` en `reglementation` (`argos-server/src/main/resources/catalog/profils/developpeur.json` et `expert-metier.json`, `argos-server/src/main/java/io/argos/api/veille/UnionProfils.java`, `api/veille/UnionProfilsTest#elementHorsDesCategoriesActives`). Non exprimé par la demande : interprétation à faire valider par le porteur.
- [EXISTANT] — `VeilleProfilsResource` (`CATEGORIE_AVIS`, `CATEGORIE_TEXTES`), `api/veille/VeilleProfilsTest`. Catégories restituées par `GET /api/v1/me/veille` au titre des profils : avis de sécurité qui impactent un projet des espaces de l'appelant (`avis-securite`) et fiches réglementaires validées de ses espaces (`textes-officiels`). Les nouvelles versions, fins de support, normes déclaratives, actualités web et opportunités du profil `artiste` n'y figurent pas encore.
- [EXISTANT] — `UnionProfils` (`ManifesteProfil#diffusable`), `api/veille/UnionProfilsTest#prf06S1ElementNonValideDUnProfilAGardeFou`. Portée des garde-fous (PRF-06) : un élément non validé qui relève d'un profil actif imposant `VALIDATION_HUMAINE` n'est pas restitué, même s'il relève aussi d'un autre profil actif. Les garde-fous d'un profil que l'utilisateur n'active pas ne changent pas sa veille (PRF-04) ; la règle propre aux fiches réglementaires (aucune fiche non validée diffusée, BE-0030) s'applique avant, quel que soit le profil.
- [EXISTANT] — `OutilsReglementaires`, `mcp/ReglementaireMcpTest` ; aucune lecture des profils actifs dans `argos-server/src/main/java/io/argos/mcp/`. Serveur MCP : les outils répondent à une question explicite sur le périmètre autorisé et ne sont pas filtrés par les profils actifs ; les garde-fous s'y appliquent (`get_regulatory_changes` ne renvoie que des fiches validées, avec leur mention de validation ; MCP-07, [EXIGENCE]).
- [EXISTANT] — `CompositionVeille`, `SignauxAbonnements`, `api/veille/VeilleAbonnementsPersonnelsTest#q3SeulsLesAbonnementsPersonnelsActifs` ; l'union avec les abonnements `PERSONAL` est une [DÉCISION] du porteur (Q-3, 2026-11-16). Décision Q-3 dans `GET /api/v1/me/veille` : seuls les abonnements `PERSONAL` actifs de l'appelant s'ajoutent à l'union des profils ; le socle `TEAM` reste restitué par `GET /api/v1/me/watch`, qui reste la restitution complète des abonnements. Les critères interprétés sont ceux de `GET /api/v1/me/watch` (`TECHNOLOGY`, `PACKAGE`, `SOURCE` sur les avis de sécurité publics ; `PROJECT` seulement pour un projet des espaces de l'appelant) ; `VENDOR`, `THEME`, `DOMAIN` et `SEVERITY` ne retiennent rien, et aucun abonnement ne retient de fiche réglementaire.
- [EXISTANT] — `api/veille/UnionProfilsTest#q3LesGardeFousDesProfilsActifsSAppliquentAuxAbonnements`, `api/veille/VeilleAbonnementsPersonnelsTest#q3UnionSansDoublonProfilEtAbonnements`. Un élément que seuls des abonnements `PERSONAL` retiennent n'a ni profil ni rubrique (aucun profil ne l'a sélectionné) ; le champ `abonnements` nomme son origine. Les garde-fous des profils actifs qui rangent l'une de ses catégories s'appliquent quand même : leurs textes l'accompagnent, et un élément qu'un tel profil ne peut pas diffuser n'est restitué par aucune voie. Un avis retenu à la fois par un profil et par un abonnement garde la rubrique du profil et porte les abonnements.
- [PROPOSITION] (preuve partielle : `argos-ui/src/mises-en-page/` ne groupe pas les éléments par première rubrique et n'a pas de groupe « Abonnements personnels » ; chacune des quatre mises en page (classique, fantaisie, gazette, journal) liste les éléments à plat (`veille.elements`), avec un sommaire des rubriques et, pour chaque élément, ses rubriques ; chaque élément affiche son origine : `MentionsObligatoires.vue` rend `mentions.origines`, que `originesElement` de `argos-ui/src/contenu/veille-profils.ts` alimente, `veille-affichee.test.mjs`, `mises-en-page.test.mjs`) Vue « Ma veille » d'`argos-ui` : les éléments sont groupés par leur première rubrique, chacun une seule fois ; ceux sans rubrique forment le groupe « Abonnements personnels ». L'origine (profils, abonnements personnels nommés par leurs critères) est affichée pour chaque élément. La vue est rendue dans la mise en page choisie par l'utilisateur (tâche 2.4).
- [EXIGENCE] — [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) (archivé ; `argos-ui/tests/vues/veille.spec.ts`) : l'en-tête de « Ma veille » montre les profils actifs et le nombre d'éléments, avec les messages de chargement, d'échec, de veille vide et de mise en page indisponible ; le titre reste annoncé aux aides techniques sans être visible (PRF-18). Les abonnements se gèrent dans la page « Mes abonnements » (`#/abonnements`, menu « S'abonner » ; ABO-13).
- [EXIGENCE] — [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) (archivé ; `argos-ui/tests/vues/profil-artiste.spec.ts`) : la page « Profils » (`#/profil`) porte le choix des profils ; les sections du profil artiste n'y paraissent que lorsque ce profil est actif ou qu'une adresse d'opportunité est ouverte, et `#/veille/profils` comme `#/profils/artiste` y mènent (PRF-19). Le titre de l'opportunité ouverte reçoit le focus ; le lien « Toutes les opportunités » ne paraît que si le profil artiste est actif.

## Écarts constatés

- La taxonomie des signaux du dossier v2.4 §8.2 est une liste fermée (hors dépôt) ; [DÉCISION] ARCH-0060 (Accepté) la veut extensible par profil, et [arc42 §8.14](../architecture/arc42/08-concepts-transverses.md#814-profils-de-veille-et-taxonomie-extensible-des-signaux) la décrit (changement archivé [`personnaliser-profils-et-affichage`](/openspec/changes/archive/2026-11-19-personnaliser-profils-et-affichage/proposal.md)).
- La restitution par abonnements (`GET /api/v1/me/watch`) ne dépend pas des profils actifs ; la veille par profils (`GET /api/v1/me/veille`) intègre les abonnements `PERSONAL`, pas le socle `TEAM`. `argos-ui` affiche `GET /api/v1/me/veille` (`#/veille`) dans la mise en page choisie par l'utilisateur, après transposition vers le modèle commun des mises en page (`argos-ui/src/contenu/veille-affichee.ts`, conversion de forme seulement) ; parcours E2E `e2e/tests/veille.spec.ts` (2026-11-17).
- `GET /api/v1/me/veille` restitue, pour une fiche réglementaire, la mention « produit par l'IA » (`mentionIa`) quand le résumé vient du modèle et la mention de paternité de la source (`mentionSource` : DILA, Licence Ouverte, date de mise à jour des données). L'outil MCP `get_regulatory_changes` restitue la mention d'un résumé venu du modèle (`mentionIa`), ses sources (`sourcesResumeIa`) et la mention de paternité de la source (`mentionSource`) ([EXISTANT] [`mentionner-ia-dans-mcp`](/openspec/changes/archive/2026-12-09-mentionner-ia-dans-mcp/proposal.md), archivé le 2026-12-09).
- Aucun élément réel ne relève à la fois de `developpeur` et d'`expert-metier` : `GET /api/v1/me/veille` donne à chaque élément une seule catégorie de sources selon son type (`avis-securite` ou `textes-officiels`), et les manifestes publiés ne partagent aucune catégorie. [DÉCISION] (porteur du projet, 2026-11-19) : la preuve actuelle est acceptée, sans élément réel commun ni changement de la règle de rattachement ; cette décision révise D8 du 2026-11-18 et répond à Q-6 du changement `personnaliser-profils-et-affichage` (distincte de la Q-6 de `formaliser-chaine-securite-poc`). PRF-02-S1 est prouvé avec ces deux manifestes sur un élément de deux catégories (`api/veille/UnionProfilsTest`), et de bout en bout avec `developpeur` et le profil de test `demonstration`, qui rangent tous deux les avis de sécurité (`api/catalogue/ProfilDemonstrationTest`), et dans l'IHM par l'union sans doublon de deux profils et d'un abonnement (E2E `e2e/tests/veille.spec.ts` « 3.4, 3.9 ») ; tests d'intégration relancés le 2026-11-19 (25 tests, 0 échec).
- La publication d'un profil passe par la configuration (`argos.catalogue.profils.manifestes`), donc par un redémarrage : PRF-04-S1 compare la veille restituée, catalogue enrichi, à celle que définissent les seuls profils actifs.
- Restitution de « Ma veille » : les signaux des avis de la page sont lus en une requête (`SignalQueries.findAll`), jamais un par un (`api/veille/VeilleLectureGroupeeTest`, `architecture/LectureGroupeeSignauxTest`). Les fiches réglementaires validées sont lues par la base jusqu'à la fin de la page et comptées par la base (`FichesReglementaires.premieres`, `compter`), leur contenu lu pour la seule page (`designees`) [EXISTANT — `argos-server/src/main/java/io/argos/regintel/FichesReglementaires.java`, `api/veille/VeilleTotalExactTest#prf10S5PlusDe200FichesValidees`, `fiabiliser-ma-veille` archivé, PRF-10-S5].
- `architecture/PreferencesIsolationTest` prouve l'isolement des préférences vis-à-vis du reste de `workspace` ; `api` peut les lire. PRF-05 est prouvé par les tests inter-espaces, pas par cette seule règle.
- Actualités (PRF-21, PRF-23 et PRF-13 modifiée : [EXIGENCE — `refondre-navigation-et-pages` (archivé)]) : le thème d'une actualité est celui de sa source (WEB-08, [`veille-rss-web`](veille-rss-web.md)) ; une actualité sans thème figure sous « Tous » et, dès qu'une source visible a un thème, sous l'entrée « Sans thème » du filtre ([DÉCISION] porteur du projet, 2026-12-09, PRF-13-S5 : nom réservé, refusé à une source, pour qu'aucun thème libre ne se confonde avec l'entrée). `GET /api/v1/me/actualites/themes` est prouvé côté serveur par `api/veille/ActualitesThemesTest` ; le filtre par thème l'est dans l'IHM avec des réponses simulées (`argos-ui/tests/vues/actualites.spec.ts`, PRF-23-S1, S2). PRF-21-S1 (fin de support d'un sujet suivi) n'a pas de test qui lise les deux pages : PRF-15 est livré côté serveur (`VeilleProfilsTest#prf15S1FinDeSupportDUnProduitSuivi` la montre dans « Ma veille »), et `GET /api/v1/me/actualites` ne lit que des articles de sources web. PRF-21-S3 (baromètre de l'emploi) est prouvé côté serveur par `api/veille/ActualitesEmploiTest` : `unElementParBarometreEtParPublication` (une nouvelle publication d'un baromètre suivi paraît dans le thème « Emploi » de `GET /api/v1/me/actualites`) et `lesBarometresSontCeuxDeLAppelantEtAbsentsDeMaVeille` (ni dans « Ma veille », ni dans toutes les actualités, ni chez un autre compte) ; dans l'IHM, avec des réponses simulées, par `argos-ui/tests/vues/actualites.spec.ts` (thème « Emploi ») ; tous deux exécutés le 2026-12-10. Les indicateurs n'ont pas été lus sur l'API réelle de France Travail : son accès est la tâche 1.1, ouverte, du changement `barometres-emploi`. Quand il n'y a rien à lire, la page mène à « Gérer l'actualité » (`#/abonner/actualite`, fiche [`catalogue-sujets`](catalogue-sujets.md), SUJ-13). [DÉCISION] Porteur du projet, 2026-12-08 et 2026-12-11 : la page « Actualités » présente ses cartes en maçonnerie, trois colonnes au plus, l'ordre du document restant l'ordre par date (AFF-08, fiche [`affichage-personnalise`](affichage-personnalise.md)), sans les quatre décors de « Ma veille » ; ce décor se décide avec `enrichir-ma-veille` (Q-11 et Q-12).

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-1 | Argos reste-t-il interne ou s'ouvre-t-il à d'autres publics ? | répondue le 2026-11-16 : produit ouvert (GEN-0062) | porteur du projet |
| Q-2 | Un profil proposé par l'équipe peut-il être désactivé ? | répondue le 2026-11-16 : oui, tant qu'un profil reste actif (PRF-01) [DÉCISION] | Product Owner |
| Q-3 | Un abonnement `PERSONAL` peut-il viser une source hors de ses profils ? | répondue le 2026-11-16 : oui, dans la limite de ses droits ; la source s'ajoute à l'union des profils actifs [DÉCISION] | Product Owner |
| Q-5 | Qui publie un profil au catalogue, après quelle revue ? | PRF-04 | Product Owner / architecte |
| Q-6 | Quelle règle rend un élément réel commun à `developpeur` et `expert-metier` : fiche réglementaire validée et avis de sécurité qu'elle cite fusionnés en un élément, preuve actuelle acceptée, ou attente d'une source commune ? | répondue le 2026-11-19 : preuve actuelle acceptée (`api/veille/UnionProfilsTest`, `api/catalogue/ProfilDemonstrationTest`, E2E « 3.4, 3.9 »), décision D8 révisée, tâche 3.4 cochée [DÉCISION] | porteur du projet |

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| PRF-01 | PRF-01-S1 à PRF-01-S3 | DC-1, DF-PRF-1 | 3.2 | `argos-server/src/test/java/io/argos/api/preference/PreferencesResourceTest.java` — passe |
| PRF-02 | PRF-02-S1 à PRF-02-S4 | DC-2, DF-PRF-2 | 3.4, 3.9 | `argos-server/src/test/java/io/argos/api/veille/VeilleProfilsTest.java` (`prf02UnionDesDeuxProfilsSansDoublon`, `prf02S2ElementDUnProfilInactif`), `api/veille/UnionProfilsTest`, `api/catalogue/ProfilDemonstrationTest#prf02S1ElementCommunADeuxProfilsActifs` ; S3, S4 : `argos-server/src/test/java/io/argos/api/veille/VeilleAbonnementsPersonnelsTest.java` — passent (2026-11-19) ; E2E `e2e/tests/veille.spec.ts` « 3.4, 3.9 » et « 3.9, AFF-02-S2 (PRF-02-S4) » (2026-11-17) |
| PRF-02 modifiée | PRF-02-S5 à S7 | [`afficher-un-profil-a-la-fois`](/openspec/changes/archive/2026-12-12-afficher-un-profil-a-la-fois/design.md) DC-2 | 2.3, 3.3 | `api/veille/VeilleParProfilTest` (S5 à S7), `api/veille/SourcesEditorialesDesSujetsTest` et `api/veille/ActualitesParThemeTest` (S5, S7), `api/veille/ActualitesEmploiTest` (S5), E2E `e2e/tests/veille.spec.ts` (S5) |
| PRF-24 | PRF-24-S1 | [`afficher-un-profil-a-la-fois`](/openspec/changes/archive/2026-12-12-afficher-un-profil-a-la-fois/design.md) DC-2 | 2.3, 3.3 | `api/veille/SourcesEditorialesDesSujetsTest#prf02S5ActualitesDuProfilDemande` (source d'espace) ; `api/veille/ActualitesParThemeTest#prf02S7LaSourcePersonnelleParaitAvecChaqueProfil` |
| PRF-22 | PRF-22-S1 à S4 | [`afficher-un-profil-a-la-fois`](/openspec/changes/archive/2026-12-12-afficher-un-profil-a-la-fois/design.md) DC-1 | 2.4, 3.1, 3.3 | `api/preference/PreferencesResourceUnitaireTest` (S1, S3), `argos-ui/tests/vues/profil-affiche.spec.ts` (S1 à S4), E2E `e2e/tests/veille.spec.ts` (S1 à S4), `e2e/desktop/affichage.spec.ts` (S1) |
| PRF-03 | PRF-03-S1, PRF-03-S2 | DC-1, DF-PRF-1 | 3.1, 3.3 | S1 : `api/catalogue/CatalogueResourceTest`, `catalog/profil/CatalogueProfilsTest` — passent ; S2 : `argos-server/src/test/java/io/argos/chain/ProfilsDeVeilleTest.java`, `chain/MatchRulesTest` — passent |
| PRF-04 | PRF-04-S1 | DF-PRF-1 | 3.5 | `api/catalogue/ProfilDemonstrationTest` (catalogue, profils actifs et `prf04S1LaVeilleDesAutresUtilisateursEstInchangee`), `api/veille/UnionProfilsTest#prf04SeulsLesProfilsActifsComptent` — passent |
| PRF-05 | PRF-05-S1 | DC-1, DF-PRF-1, DF-PRF-2 | 3.6 | `chain/ProfilsDeVeilleTest#prf05S1ActivationDUnProfilSansDroitSurLesProjets`, règle ArchUnit `architecture/PreferencesIsolationTest` — passent |
| PRF-06 | PRF-06-S1, PRF-06-S2 | DC-2, DF-PRF-2 | 3.7 | `api/veille/VeilleProfilsTest` (`prf06S1FicheNonValideeNiVeilleNiMcp`, `prf06S2FicheValidee`, `contratMcpMentionDeValidation`), `argos-server/src/test/java/io/argos/mcp/ReglementaireMcpTest.java`, `api/veille/UnionProfilsTest` — passent |
| PRF-07 | PRF-07-S1, PRF-07-S2 | [`optimiser-ma-veille`](/openspec/changes/archive/2026-11-20-optimiser-ma-veille/design.md) D1, D2, DC-1 | 2.1 à 2.3, 4.2 (`optimiser-ma-veille`) | S1 : `argos-server/src/test/java/io/argos/architecture/LectureGroupeeSignauxTest.java` — passe (2026-11-20) ; mesure de diagnostic du 2026-11-20 (p95 = 60,1 à 82,7 ms) ; campagne `npm --prefix e2e run test:performance` du 2026-11-20 : p95 = 85 ms ([rapport JSON](/e2e/resultats/performance/rapport-2026-11-20.json)) ; S2 : `argos-server/src/test/java/io/argos/api/veille/VeilleLectureGroupeeTest.java` — passe (2026-11-20) |
| PRF-08 | PRF-08-S1 à PRF-08-S3 | `durcir-autorisations-et-debits` D3 | 3.2, 3.3, 3.4 | `api/recherche/LimiteDebitRechercheVeilleTest` ; campagne de performance (limite relevée par configuration, `e2e/playwright.config.ts`) |
| PRF-07 (modifiée) | PRF-07-S1 à S3 | `2026-11-27-accelerer-requetes-chaudes` D6, D7, D10 | 4.1, 4.2, 7.1 | `api/veille/VeilleLectureGroupeeTest` (S2) ; campagne `npm --prefix e2e run test:performance` du 2026-11-27 (révision `496add9`, veille paginée, 520 150 impacts dont 500 000 résolus ou écartés) : p95 = 185,5 ms pour le membre du grand espace avec deux abonnements (S1), 67,8 ms pour le membre du petit espace (S3) ([rapport JSON](/e2e/resultats/performance/rapport-2026-11-27.json)) |
| PRF-09 | PRF-09-S1 à S4 | `2026-11-27-accelerer-requetes-chaudes` D11 | 4.5, 4.6 | `api/veille/VeillePagineeTest` (S1 à S3) ; `argos-ui/tests/vues/veille.spec.ts` et `tests/veille-affichee.test.mjs` (S4) |
| PRF-10 | PRF-10-S1 à S4 | `paginer-listes-restantes` D5, DF-PRF-3 | 4.1, 4.2 | `api/veille/VeilleTotalExactTest` (`total`, `sommaire`) ; latence (PRF-07) mesurée sur la composition de `paginer-listes-restantes` (tâche 4.3) : pages profondes du 2026-12-01 (révision `0928340`, [rapport JSON](/e2e/resultats/performance/pages-profondes-2026-12-01.json)), p95 de 85,4 à 164,3 ms pour les pages de 50 éléments et 345,6 et 371,5 ms pour celles de 200, et campagne du 2026-12-01 (révision `0143ea8`, [rapport](../architecture/quality/mesure-performance-api-mcp.md)), p95 = 172,3 ms ; le sommaire comptant toute la veille (décision du 2026-12-05) vient après ces mesures, la composition courante est mesurée le 2026-12-06 (ligne PRF-07, PRF-07-S4) |
| PRF-10 (modifiée) | PRF-10-S5 | `fiabiliser-ma-veille` D1, DF-PRF-3 | 2.1, 2.2 | `api/veille/VeilleTotalExactTest.prf10S5PlusDe200FichesValidees` |
| PRF-17 | PRF-17-S1, S2 | `fiabiliser-ma-veille` D1, DF-PRF-3 | 2.1, 2.3 | `api/veille/VeilleRequetesConstantesTest` (`CompteurInstructions`) |
| PRF-07 (modifiée) | PRF-07-S4 | `fiabiliser-ma-veille` D3 | 3.1, 3.2 | `api/veille/ExtraitSourceTest` (INV-4, extrait du début du texte réduit), `signal/TexteReduitEnregistreTest` ; campagne des pages profondes du 2026-12-06 ([rapport JSON](/e2e/resultats/performance/pages-profondes-2026-12-06.json)) : p95 de 91,7 à 428,3 ms, pages de 50 et de 200 avis longs, toutes dans la cible |
| PRF-11 | PRF-11-S1 à S11 | `enrichir-ma-veille` D3, D4 | 1.1, 1.2, 1.4, 2.1 | `api/veille/VeilleFaitsTest` (S1, S2, S4, S5, S11, fiche, cohérence consigne et niveau d'un avis modifié), `api/veille/FaitsSourceTest` (S1, S2, S5, S6, S8 à S10), `impact/ActionMiseAJourTest` (S8, S11, un cas par niveau), `api/veille/ExtraitSourceTest` (S4, S7) ; `argos-ui/tests/veille-affichee.test.mjs`, `mises-en-page.test.mjs` ; S3 : `api/veille/ActualitesFaitsTest` et `argos-ui/tests/vues/actualites.spec.ts` ; la campagne des pages profondes du 2026-12-06 (révision `3b5416a9`, qui contient déjà les faits : `FaitsSource` ajoutée par `1b8e8c3e`) couvre la latence avec les faits ; la mesure propre à `enrichir-ma-veille` (tâche 3.4) n'est pas faite |
| PRF-18 | PRF-18-S1, -S2 | `revoir-navigation-et-veille`, D3 | 2.1 | `argos-ui/tests/vues/veille.spec.ts` |
| PRF-19 | PRF-19-S1 à -S4 | `revoir-navigation-et-veille`, D3, DC-1 | 2.3 | `argos-ui/tests/vues/profil-artiste.spec.ts` |
| PRF-23 | PRF-23-S1 à S3 | [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/design.md) « Arborescence et adresses », DC-1 | 3.2 | `api/veille/ActualitesParThemeTest` (côté serveur : S2, S3, visibilité, pagination), `argos-ui/tests/vues/actualites.spec.ts` (S1, S2, S3), `argos-ui/tests/vues/navigation.spec.ts` (S2, lien simple), `argos-ui/tests/navigation-entrees.test.mjs` ; E2E `e2e/tests/actualites.spec.ts` (S3) — écrits, exécution non consignée |
| PRF-23 modifiée | PRF-23-S4, PRF-23-S5 | [`limiter-motifs-des-actualites-a-l-existant`](/openspec/changes/archive/2026-12-27-limiter-motifs-des-actualites-a-l-existant/design.md) D1 | 1.2 | `api/veille/ActualitesParThemeTest` (S4 : `prf16S3S4ContenuDesSections`, S5 : `prf23S5ActualiteDUneSourceWebSansMotif`), `argos-ui/tests/vues/actualites.spec.ts` (affichage : S4, S5), exécutés le 2026-12-27 |
| PRF-21 | PRF-21-S2, PRF-21-S3 (S1 sans preuve) | [`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/design.md) D4 | 2.3 | S2 : `api/veille/ActualitesParThemeTest#prf21S2UnElementNeParaitPasDansLesDeuxPages` ; S1 : PRF-15 livré côté serveur, aucun test ne lit les deux pages ; S3 : `api/veille/ActualitesEmploiTest` (`unElementParBarometreEtParPublication`, `lesBarometresSontCeuxDeLAppelantEtAbsentsDeMaVeille`), `argos-ui/tests/vues/actualites.spec.ts` (thème « Emploi »), exécutés le 2026-12-10, sans lecture de l'API réelle de France Travail |
| PRF-15 | PRF-15-S1 à S4 | [`suivre-des-sujets`](/openspec/changes/archive/2026-12-11-suivre-des-sujets/design.md) D3, DC-1 ; fiche [`catalogue-sujets`](catalogue-sujets.md) DF-SUJ-2 | 2.3, 2.4, 6.1, 7.5 | `api/veille/VeilleProfilsTest` (S1 à S4, SUJ-11-S1), `impact/SynchronisationProduitsDesSujetsTest` (S3), `releaseradar/CalendrierCyclesDeVieTest` ; IHM : `veille-affichee.test.mjs`, `mises-en-page.test.mjs`, `vues/veille.spec.ts` (S1, S4) |
| PRF-16 | PRF-16-S1 à S5 | [`suivre-des-entites-cinema`](/openspec/changes/archive/2026-12-10-suivre-des-entites-cinema/design.md) ; fiche [`entites-suivies`](entites-suivies.md) | 2.1, 2.3 | `catalog/profil/ManifesteCultureTest#prf16EtEnt18LeProfilCultureEstPublieAvecSesQuatreRubriques`, `api/veille/ActualitesParThemeTest` (S1 : `prf16S1LeThemeCinemaEstProposeAuPremierSuivi`, S2 : `prf16S2AucuneEntiteSuivie`, S3 et S4 : `prf16S3S4ContenuDesSections`, S5 : `prf21AucunElementDansMaVeilleNiDansToutesLesActualites`) ; exigence [EXIGENCE] |
