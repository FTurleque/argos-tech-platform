# Fiche capacité : `entites-suivies`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `ENT` |
| Spec de référence | [`/openspec/specs/entites-suivies/spec.md`](/openspec/specs/entites-suivies/spec.md) (ENT-01 à ENT-22) |
| Changements archivés du 2026-12-18 | [`mutualiser-clients-sources-externes`](/openspec/changes/archive/2026-12-18-mutualiser-clients-sources-externes/proposal.md) (ENT-19, ENT-20) ; [`filtrer-recherche-entites-en-base`](/openspec/changes/archive/2026-12-18-filtrer-recherche-entites-en-base/proposal.md) (ENT-21, ENT-22) |
| Changements archivés du 2026-12-12 | [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/proposal.md) (ENT-10 et ENT-18 modifiées : page « Gérer l'actualité », renvoi à PRF-23) |
| Changements archivés | [`2026-12-10-suivre-des-entites-musique`](/openspec/changes/archive/2026-12-10-suivre-des-entites-musique/proposal.md) (ENT-12 à ENT-18, décrits dans la section « Musique ») |
| Changement archivé du 2026-12-10 | [`suivre-des-entites-cinema`](/openspec/changes/archive/2026-12-10-suivre-des-entites-cinema/proposal.md) (ENT-01 à ENT-11, ABO-11, PRF-16) |
| Changement archivé du 2026-12-27 | [`lever-contradictions-des-entites-suivies`](/openspec/changes/archive/2026-12-27-lever-contradictions-des-entites-suivies/proposal.md) (ENT-01, ENT-02, ENT-03, ENT-08, ENT-11, ENT-12, ENT-14, ENT-15, ENT-17 et ENT-22 modifiées, ENT-23 à ENT-26) |
| Statut de la capacité | livrée : socle, connecteur TMDB, collecte des sorties et des disponibilités, univers, profil `culture`, page « Gérer l'actualité » et mentions existent et sont prouvés par des tests contre des réponses enregistrées ; un média de départ est publié (Critikat, tâche 4.1), le parcours E2E `e2e/tests/entites.spec.ts` réussit en intégration continue (tâche 5.3), et aucun appel à l'API réelle de TMDB n'a été fait ; musique : connecteur MusicBrainz, artistes et labels suivis, collecte planifiée, thème « Musique » et options propres existent et sont prouvés contre des réponses enregistrées, un média musical est publié (Consequence, tâche 3.1) et aucun appel à l'API réelle de MusicBrainz n'a été fait |
| Composants (arc42 §5) | `entites`, `catalog` (univers, médias), `ingestion` (`ClientTmdb`, flux des médias), `workspace` (abonnements), `api` (`EntitesResource`, `SignauxAbonnements`, `ActualitesResource`), IHM `argos-ui` (couches contenu et mise en page), client desktop (même page) ; détail en [§5.4.5](../architecture/arc42/05-vue-blocs.md#545-entités-suivies-adr-0045--accepté) |

Les exigences ENT-01 à ENT-26 portent le statut [EXIGENCE]. Chaque ligne ci-dessous porte en plus son classement de l'existant ([EXISTANT]) et sa preuve. [DÉCISION] du porteur du projet (2026-11-29) : DE-1 à DE-6 de l'[étude « Entités suivies »](/openspec/changes/archive/2026-12-10-suivre-des-entites-cinema/proposal.md#sources-et-preuves) ; (2026-12-08) : Q-2 (bande-annonce en simple lien), Q-3 (trois sections du thème « Cinéma et séries ») ; (2026-12-09) : Q-1, B-Q1 et E-Q35 (Critikat seul pour le cinéma), Q-1 musique (médias musicaux activés si leurs conditions le permettent), F-Q60 (articles d'un média musical sous « Musique ») ; (2026-12-11) : D-Q25 (logo de TMDB affiché avec sa mention, conditions de l'API TMDB § 3 et page « Logos & Attribution » lues le 2026-12-11), mention complète et logo partout où une donnée de TMDB s'affiche, « Toutes les actualités » comprise. [ADR-0045](../project/history/adr/0045-entites-suivies-par-identifiant-externe.md) est `Accepté`.

## Objectif

[EXIGENCE — `suivre-des-entites-cinema` (archivé), ENT-01 à ENT-11, ABO-11, PRF-16] Permettre à une personne de suivre, en un clic, une personne, un film, une collection, une série, une société, une plateforme, un univers (Marvel, Star Wars…) ou un média spécialisé du cinéma et des séries, avec des options (types d'événements, territoire, fonctions d'une personne). Suivre crée un abonnement personnel au filtre `ENTITE` (ABO-11) et active le profil `culture` (PRF-16) ; les actualités, les sorties datées et les disponibilités paraissent dans « Actualités », thème « Cinéma et séries ». Source : catalogue étendu fourni par le porteur du projet, 2026-11-29 ; D-6 de l'étude des vignettes.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur connecté | cherche, suit et ne suit plus des entités ; choisit les options | [EXISTANT] — `argos-server/src/main/java/io/argos/api/EntitesResource.java` (`@Authenticated`) ; `EntitesResourceTest` ; IHM `argos-ui/src/views/RechercheEntites.vue` ; exigence [EXIGENCE] (ENT-02, ENT-03) |
| Exploitant | tient les fiches d'univers et de médias ; signale un rattachement hors sujet | [EXISTANT] — fiches dans `argos-server/src/main/resources/catalog/univers/` (sept fiches) ; `POST /api/v1/entites/signalements` réservé au rôle d'exploitation (`EntitesResourceTest`) ; deux fiches de média livrées dans `argos-server/src/main/resources/catalog/medias/` (`critikat`, `consequence`) |
| TMDB | source des identifiants, crédits, dates de sortie, offres de visionnage et vidéos | [EXISTANT] — `argos-server/src/main/java/io/argos/ingestion/tmdb/ClientTmdb.java`, `entites.SourceTmdb` ; testé contre des réponses enregistrées (`ClientTmdbTest`, `SourceTmdbTest`), jamais contre l'API réelle ; clé `ARGOS_ENTITES_TMDB_CLE` à fournir par le porteur |
| JustWatch | fournisseur des offres de visionnage relayées par TMDB, à citer | [EXISTANT] — attribution en texte dans « Actualités » et « Gérer l'actualité » (`ActualitesParThemeTest`, `argos-ui/tests/vues/entites.spec.ts`) |
| Média spécialisé | publie un flux RSS ou Atom lu par la collecte | [EXISTANT] — `CollecteEntitesTest` ; Critikat (cinéma) et Consequence (musique) publiés, conditions de réutilisation lues le 2026-12-09 (`CatalogueMediasTest`) ; exigence [EXIGENCE] (ENT-08) |

## Périmètre et exclusions

- **Inclus** : fiche locale et identifiant `<source>:<identifiant>`, recherche, suivi avec options, filtre `ENTITE`, univers, événements de sortie par pays et type avec historique, disponibilités « repéré le », crédits filtrés par fonction, presse par flux RSS, rattachement des articles et motifs, signalement par l'exploitant, profil `culture`, mentions de TMDB et de JustWatch, conservation.
- **Inclus (musique)** : artistes et labels de MusicBrainz suivis par MBID, nouveaux groupes de parutions, éditions par format et rééditions, participations et crédits, sous-labels, cache de 30 jours, thème « Musique » de « Actualités » (section « Parutions »), mention de MusicBrainz en texte.
- **Exclu** : écoute et extraits audio, troupes et compagnies sans enregistrement (lot E3), agendas (identifiés par `openagenda:<identifiant>` [PROPOSITION], sans exigence tant que le changement n'existe pas), salles, festivals et concerts (lot E3), moissonnage de pages sans flux (DE-3), images (affiches, photos, logos de plateforme), hormis le logo de TMDB dessiné sur place (ENT-10), signalement par les utilisateurs (DE-6), bandes-annonces hébergées : seul le lien est restitué (Q-2).

## Préconditions et déclencheurs

- Utilisateur authentifié (401 sans jeton) ; aucun rôle d'espace n'est requis, un rôle d'exploitation pour les signalements seulement.
- Sans clé TMDB, aucune requête externe ne part : la recherche rend les fiches locales avec « Recherche externe indisponible » et la collecte des sorties est inactive.
- Sans contact d'exploitant (`ARGOS_ENTITES_MUSICBRAINZ_CONTACT`), aucune requête ne part vers MusicBrainz : la recherche d'artistes et de labels ne rend que les fiches locales et la collecte des parutions est inactive.
- Déclencheurs : ouverture de « Gérer l'actualité » (`#/abonner/actualite`, menu « S'abonner ») puis bouton « Entités du cinéma et des séries » ; clic sur « Suivre », « Options » ou « Ne plus suivre » ; tâche `entites-collecte-sorties` (toutes les 6 heures) ; tâche `entites-collecte-medias` (toutes les heures) ; tâche `entites-collecte-musique` (toutes les 6 heures) ; tâche `entites-reprise-noms` (toutes les heures) ; règle de conservation quotidienne.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Identifiant d'entité | `<source>:<identifiant>` ; sources ouvertes `tmdb-personne`, `tmdb-film`, `tmdb-collection`, `tmdb-serie`, `tmdb-societe`, `tmdb-fournisseur`, `mb-artiste`, `mb-label` ; fiches locales `univers`, `media` (ENT-01-S3) | identifiant TMDB de dix chiffres au plus ; partie locale en minuscules et tirets ; un identifiant mal formé désigne une entité inconnue (404, ENT-03-S6) ; deux homonymes ont deux identifiants (ENT-01) | [EXISTANT] — `IdentifiantEntite`, `IdentifiantEntiteTest`, `RegistreEntitesTest` |
| Copie locale | nom, type, identifiants externes, alias, date de mise à jour ; nom et alias normalisés pour la recherche ([EXIGENCE — `filtrer-recherche-entites-en-base` (archivé)], V60) | aucune autre donnée personnelle ; créée à la première résolution (ENT-01-S2) | [EXISTANT] — `RegistreEntites`, `SchemaEntitesTest` ; table `entite` (V43) |
| Fiche d'univers `catalog/univers/<identifiant>.json` | `formatFiche` (1), `identifiant`, `libelle`, `alias`, `membres` (`source`, `id`, `libelle`) | validée au démarrage par `ValidateurUnivers` : au moins un membre TMDB (film, collection, série, société), identifiants lisibles et sans doublon ; une fiche invalide empêche le démarrage en nommant fichier et champ (ENT-04-S2) | [EXISTANT] — `ValidateurUniversTest`, `CatalogueUniversTest`, `UniversEntitesTest` ; composition des sept univers à confirmer (D-Q27) |
| Fiche de média `catalog/medias/<identifiant>.json` | `formatFiche` (1), `identifiant`, `libelle`, `famille` (`cinema` ou `musique`), `flux`, `conditions`, `regleSelection` facultative | flux et famille obligatoires, adresses http ou https lisibles, règle de sélection rejouée sur ses exemples ; une fiche sans flux, sans famille ou d'une famille inconnue empêche le démarrage (ENT-08-S1) ; la famille range les articles d'un média suivi dans le thème « Cinéma et séries » ou « Musique » (F-Q60), y compris ceux d'un média retiré | [EXISTANT] — `ValidateurMediasTest`, `CatalogueMediasTest`, `ActualitesMediasMusicauxTest` ; fiches `critikat` et `consequence` publiées |
| Recherche `GET /api/v1/entites?q=&type=&page=&size=` | page `{items, page, size, total}` ; item `EntiteVue` : `id`, `type`, `nom`, `indice`, `etatSuivi`, `comptes`, `externeIndisponible`, `localesIncompletes` (vrai si plus de 200 copies locales correspondent, [EXIGENCE — `filtrer-recherche-entites-en-base` (archivé), ENT-21]) | `q` de 2 à 100 caractères, espaces de bord non comptés, sans caractère de contrôle (ENT-02, ENT-23), dont 2 au moins hors accents (ENT-22) ; `type` facultatif, lu sans casse parmi les dix types d'entité (ENT-24) ; 400 `DONNEE_INVALIDE`, 401, 429 au-delà de 60 requêtes par minute et par compte ; fiches locales et TMDB fusionnées, triées par nom (ENT-02) | [EXISTANT] — `RechercheEntitesResourceTest`, `EntitesResourceTest`, `LimiteDebitEntitesTest`, `RechercheEntites` |
| Détail `GET /api/v1/entites/{id}` | `EntiteDetail` : alias, options disponibles par type, options choisies si suivie | 404 identifiant mal formé ou entité inconnue, avec la même réponse (ENT-03-S6) | [EXISTANT] — `EntitesResourceTest` |
| Suivre `POST /api/v1/entites/{id}/suivi` | `{evenements, territoire, fonctions}` facultatifs ; sortie : `EntiteDetail` | 201 à la création, 200 si déjà suivie (options inchangées), 400 option inconnue nommée, 404 entité inconnue ou identifiant mal formé (ENT-03-S5, S6), 401 ; par défaut, territoire `FR` et types d'événements cochés par défaut du type d'entité (ENT-03-S4, S8) ; crée un abonnement `PERSONAL` au seul filtre `ENTITE` et active le profil `culture` (ENT-03) | [EXISTANT] — `EntitesResourceTest` (`ent03S1SuiviAvecLesOptionsParDefaut`, `ent03S2NePlusSuivre`), `SubscriptionTest` |
| Ne plus suivre `DELETE /api/v1/entites/{id}/suivi` | sans corps | 204, y compris sans suivi ; le suivi d'un autre compte reste en place (ENT-03-S7) ; le profil reste actif | [EXISTANT] — `EntitesResourceTest` |
| Modifier les options d'un suivi | — | le contrat n'a aucune route : l'IHM supprime puis recrée le suivi, et rétablit l'ancien si le nouveau est refusé | [QUESTION] — E-Q36 ; `argos-ui/tests/vues/entites.spec.ts` |
| Signalement `POST /api/v1/entites/signalements` | `{element, entite, motif}` | 201 ; 403 sans rôle d'exploitation, vérifié avant la lecture du corps ; complète les exemples hors sujet de la règle du média (ENT-09-S3, S4) | [EXISTANT] — `EntitesResourceTest` ; aucune commande dans l'IHM |
| Éléments dans « Actualités » | `GET /api/v1/me/actualites` : motifs, attribution `TMDB` ou `JustWatch`, `rapportePar` | trois sections du thème « Cinéma et séries » (PRF-16) ; aucun de ces éléments dans « Ma veille » (PRF-21) | [EXISTANT] — `ActualitesParThemeTest`, `argos-ui/tests/vues/actualites.spec.ts` |
| Panneau d'options de l'IHM | cases des types d'événements, liste de territoires (France en tête puis neuf autres pays), cases des fonctions pour une personne | au moins un type coché ; options proposées par le serveur pour le type | [EXISTANT] — `argos-ui/src/contenu/PanneauOptionsEntite.vue`, `argos-ui/tests/vues/entites.spec.ts` ; liste de territoires provisoire (E-Q38) |

## Règles métier

Les énoncés normatifs sont ceux de la [spec du changement](/openspec/specs/entites-suivies/spec.md) ; la colonne « Statut » dit ce que le code fait aujourd'hui.

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Identifiant unique `<source>:<identifiant>`, copie locale minimale | ENT-01 | DE-1 ; ADR-0045 (Accepté) | [EXISTANT] — `RegistreEntitesTest`, `SchemaEntitesTest` ; exigence [EXIGENCE] |
| Copies locales filtrées en base sur leurs nom et alias normalisés par le serveur (`TexteComparable.normaliser`, colonnes `nom_normalise` et `alias_normalises` de V60, sans extension PostgreSQL) ; 200 copies au plus, les premières par nom normalisé, avec `localesIncompletes` et le message « Plus de 200 fiches locales correspondent : précisez votre recherche. » au-delà ; copie non encore reprise par la tâche `entites-reprise-noms` comparée par le serveur ; fiches publiées des médias et des univers hors de la borne | ENT-21 | AUD-PER-45 ; [DÉCISION] du porteur du projet, 2026-12-15 (Q-1 à Q-3 de `filtrer-recherche-entites-en-base`) | [EXIGENCE — `filtrer-recherche-entites-en-base` (archivé)] ; [EXISTANT] — `RechercheEntitesTest`, `NomsNormalisesEntitesTest`, `RepriseNomsEntitesTest`, `MigrationV60Test`, `EntitesResourceTest`, `argos-ui/tests/vues/entites.spec.ts` |
| Texte cherché compté sans accents : au moins 2 caractères, sinon 400 ; les signes combinants non latins (thaï, devanagari) sont retirés comme des accents, si bien qu'un texte fait seulement de tels signes compte 0 caractère et que « का » compte 1 caractère : l'un et l'autre reçoivent un 400 ; la colonne normalisée ne change pas | ENT-22 | décision du porteur, 2026-12-16 (refus) et 2026-12-18 (limite gardée et documentée) | [EXISTANT] — `TexteChercheMinimalTest`, `EntitesResourceTest` ; exigence [EXIGENCE] |
| Texte cherché de 100 caractères au plus, espaces de début et de fin non comptés, sans caractère de contrôle ; un texte absent, trop long ou qui porte un tel caractère reçoit un 400 `DONNEE_INVALIDE` qui nomme `q` | ENT-23 | décision du porteur, 2026-12-24 | [EXISTANT] — `RechercheEntitesResourceTest` ; exigence [EXIGENCE] |
| Filtre facultatif par type, lu sans casse parmi les dix types d'entité ; un autre type reçoit un 400 `DONNEE_INVALIDE` qui nomme `type` ; la description OpenAPI du paramètre nomme les dix types | ENT-24 | ENT-12 ; revue du 2026-12-24 | [EXISTANT] — `RechercheEntitesResourceTest`, `DescriptionTypeEntiteTest` ; exigence [EXIGENCE] |
| Recherche locale et externe, indice de désambiguïsation, mention d'indisponibilité de la source externe | ENT-02 | ARCH-0059 (Accepté) | [EXISTANT] — `EntitesResourceTest`, `SourceTmdbTest`, `argos-ui/tests/vues/entites.spec.ts` ; la mention manque à une recherche sans aucun résultat (E-Q37) ; exigence [EXIGENCE] |
| Suivi avec options, profil `culture` activé, fin de suivi | ENT-03 | catalogue du 2026-11-29 ; D-4 et D-6 | [EXISTANT] — `EntitesResourceTest`, `argos-ui/tests/mises-en-page-entites.test.mjs` (quatre mises en page), `argos-ui/tests/vues/entites.spec.ts` ; exigence [EXIGENCE] |
| Univers tenus par l'exploitant, sept de départ | ENT-04 | DE-2 | [EXISTANT] — `ValidateurUniversTest`, `CatalogueUniversTest`, `UniversEntitesTest` ; identifiants TMDB provisoires (D-Q27) |
| Sorties par pays et type TMDB, report conservé dans l'historique, sortie numérique jamais comptée en salle | ENT-05 | documentation TMDB (dates de sortie) | [EXISTANT] — `CollecteSortiesTest`, `EvenementsEntitesTest` ; collecte jamais exécutée contre TMDB réel |
| Disponibilité « repéré le », attribution JustWatch | ENT-06 | DE-4 ; conditions de TMDB | [EXISTANT] — `CollecteSortiesTest`, `ActualitesParThemeTest` |
| Crédits filtrés par fonction cochée | ENT-07 | catalogue du 2026-11-29 | [EXISTANT] — `EvenementsEntitesTest`, `UniversEntitesTest` |
| Presse par flux seulement, extrait limité aux 300 premiers caractères du texte brut, « rapporté par » | ENT-08 | DE-3 ; WEB-04 | [EXISTANT] — `ValidateurMediasTest`, `CollecteEntitesTest` ; Critikat et Consequence branchés, flux réels relus par `LecteurFlux` le 2026-12-09 (tâche 4.1, tâche 3.1 de la musique) |
| Rattachement d'un article par deux indices, motifs, signalement par l'exploitant | ENT-09 | DE-6 ; SUJ-10 | [EXISTANT] — `RattachementArticlesTest`, `EntitesResourceTest` ; pour une personne, le nom ou un alias est obligatoire (écart à ENT-09, B-Q3) |
| Collecte une fois par entité, mentions de TMDB et de JustWatch, aucune image externe | ENT-10 | conditions de TMDB ; CSP `img-src 'self' data:` | [EXISTANT] — `CollecteSortiesTest.ent10S1DeuxAbonnesUneSeuleRequeteDeDetail`, `argos-ui/tests/vues/entites.spec.ts` (aucune image, aucune requête hors du serveur) ; logo officiel de TMDB (« Primary short ») dessiné sur place à côté de la mention, dans « Découvrir », dans le thème « Cinéma et séries » d'« Actualités » et dans toute autre liste d'« Actualités » (« Toutes les actualités » comprise) dès qu'un élément lu vient de TMDB ou de JustWatch, dans les quatre mises en page (`argos-ui/src/contenu/LogoTmdb.vue`, `porteDonneesTmdb` ; tests `ENT-10 : …` de `argos-ui/tests/vues/entites.spec.ts` et `argos-ui/tests/vues/attribution-tmdb.spec.ts`) ; l'attribution « Données : TMDB » de chaque élément reste en texte ; la règle « aucun logo de marque » d'ARCH-0060 ne vise que les icônes des sujets ; parcours E2E `e2e/tests/entites.spec.ts` réussi en intégration continue ([run 48633885623](https://github.com/FTurleque/argos-tech-platform/actions/runs/48633885623), 2026-12-10) |
| Suivis `PERSONAL`, nombre de personnes seulement pour un univers ou un média, à partir de 5 | ENT-11 | D-3 de l'étude des vignettes ; ABO-01 | [EXISTANT] — `EntitesResourceTest`, `EntitesSuivieesTest`, `SchemaEntitesTest`, `PlansDesPurgesTest` ; nombre exact au-dessus du seuil (C-Q21) |
| Conservation : entités non suivies depuis 90 jours et articles de médias purgés | ENT-10, ENT-11 | DATA-0056 (Accepté) | [EXISTANT] — `ConservationEntitesTest`, `ConservationCompleteTest` ; durée provisoire (C-Q11) |

## Droits d'accès et restrictions

- Toute personne connectée cherche, suit et ne suit plus pour son compte ; un suivi n'accorde aucun droit (ABO-05) et ne peut pas être un abonnement d'équipe (ABO-11-S2).
- Les abonnements `PERSONAL` sont sous RLS ; les tables d'entités, d'événements et d'articles ne contiennent aucune donnée de compte et sont hors RLS ; le module les lit sous le rôle technique et ne lit les abonnements que par des fonctions `SECURITY DEFINER` de V43.
- Le signalement est réservé à l'exploitant ; aucune interface ne l'offre.
- [EXISTANT] Limite de débit par compte : 60 requêtes par minute (`argos.entites.debit.requetes-par-minute`).

## Effets de bord observables

- Suivre active le profil `culture`, dont la page « Actualités » montre le thème « Cinéma et séries » ; ne plus suivre le laisse actif.
- Un appel sortant vers TMDB par entité suivie et par passage ; une entité suivie par plusieurs comptes n'est lue qu'une fois (ENT-10-S1).
- Les articles des médias publiés sont collectés toutes les heures et conservés avec leurs rattachements.
- [EXIGENCE — `mutualiser-clients-sources-externes` (archivé), ENT-19] Une adresse de TMDB ou de MusicBrainz en http vers un hôte distant, ou sans schéma web, empêche le serveur de démarrer, avec un message qui nomme la propriété ; [EXISTANT] — `AdresseSource`, `AdresseTmdbTest`, `ParametresMusicBrainzTest`, `AdressesControleesAuDemarrageTest`.

## Qualités mesurables

- [EXISTANT] Débit local vers TMDB : 20 requêtes par seconde, valeur provisoire (D-Q23) ; TMDB annonce environ 40 sans garantie.
- [EXISTANT] Plans des lectures mesurés sur tables remplies : `PlansEntitesTest`, `PlansSortiesEntitesTest`, `PlansDesPurgesTest`.
- [QUESTION] Aucune cible de latence de la recherche externe n'est fixée par une source : la recherche interroge TMDB en direct.
- [DÉCISION] du porteur du projet, 2026-12-15 (Q-3 de `filtrer-recherche-entites-en-base`) : la recherche locale, sans source externe, vise un p95 de 500 ms avec 5 000 copies locales, la cible de PERF-01 ; mesures « avant » et « après » dans `e2e/resultats/performance/` (`recherche-entites-2026-12-15-avant.json`, campagne `e2e/performance/recherche-entites.mjs`).
- [EXIGENCE — `mutualiser-clients-sources-externes` (archivé), ENT-20] Un passage de collecte MusicBrainz ne commence plus d'entité après une heure (`argos.entites.musicbrainz.duree-max-passage=PT1H`, [DÉCISION] du porteur du projet, 2026-12-15) ; la jauge `argos_musicbrainz_collecte_restantes` compte les artistes et les labels suivis que le dernier passage n'a pas commencés, 0 quand il va au bout (Q-1 du changement) ; [EXISTANT] — `CollecteMusiqueCreditsEtPassagesTest` (ENT-20-S1 à S4).

## Diagrammes

### DF-ENT-1 — Suivre une entité avec ses options

- **Question** : que se passe-t-il quand une personne suit une entité, avec ou sans options ?
- **Type** : UML séquence
- **Portée** : existant vérifié (serveur et IHM)
- **Exigences** : ENT-02, ENT-03, ABO-11

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor U as Utilisateur
    participant IHM as RechercheEntites
    participant API as EntitesResource
    participant REG as RegistreEntites
    participant SUB as SubscriptionService
    U->>IHM: texte de deux caractères au moins
    IHM->>API: GET /api/v1/entites?q=
    API-->>IHM: page d'entités, type, indice, externeIndisponible
    U->>IHM: Suivre, ou Options puis Suivre avec ces options
    opt options choisies
        IHM->>API: GET /api/v1/entites/{id}
        API-->>IHM: options disponibles et options choisies
    end
    IHM->>API: POST /api/v1/entites/{id}/suivi
    API->>REG: résoudre l'identifiant
    REG-->>API: entité, copie locale créée au besoin
    API->>SUB: abonnement PERSONAL au filtre ENTITE et ses options
    API->>API: activer le profil culture
    API-->>IHM: 201, ou 200 si déjà suivie, options inchangées
```

Le suivi sans option envoie un corps vide : le serveur complète par le territoire `FR`, les types d'événements cochés par défaut du type d'entité (tous pour le cinéma et les séries, `ACTUALITES` et `PARUTIONS` sans aucun format pour un artiste ou un label, ENT-03-S8) et, pour une personne, toutes les fonctions. Une entité que ni une copie locale ni une source ne connaît, comme un identifiant mal formé, reçoit un 404 et aucun abonnement n'est créé (ENT-03-S5, S6). Modifier les options d'une entité déjà suivie passe par `DELETE` puis `POST` (E-Q36).

### DF-ENT-2 — État d'un événement de sortie

- **Question** : comment évolue un événement de sortie ?
- **Type** : UML états
- **Portée** : existant vérifié (`CollecteSortiesTest`)
- **Exigences** : ENT-05

```mermaid
stateDiagram-v2
    [*] --> Annonce : date à venir
    [*] --> Passe : date déjà dépassée
    Annonce --> Reporte : nouvelle date
    Reporte --> Reporte : nouvelle date
    Annonce --> Passe : date dépassée
    Reporte --> Passe : date dépassée
    Passe --> Reporte : nouvelle date à venir
    Annonce --> Retire : disparaît de la source
    Reporte --> Retire : disparaît de la source
    Passe --> Retire : disparaît de la source
    Retire --> Annonce : réapparaît
```

Un report garde l'ancienne date dans l'historique ; une date avancée est aussi étiquetée « reportée » (D-Q32). Une sortie est « passée » quand sa date précède le jour de la collecte ; le jour même, elle reste annoncée ou reportée. Une sortie retirée qui réapparaît reprend le statut que donne sa date : annoncée à date inchangée, reportée si la date a changé, passée si elle est dépassée. [EXISTANT] — `argos-server/src/main/java/io/argos/entites/StockOeuvres.java` (`ecrireSortie`).

### DF-ENT-3 — Un article est-il rattaché à une entité suivie ?

- **Question** : dans quels cas un article d'un média est-il restitué pour une entité ?
- **Type** : organigramme
- **Portée** : existant vérifié (`RattachementArticlesTest`)
- **Exigences** : ENT-08, ENT-09

```mermaid
flowchart TD
    A["article d'un média collecté"] --> B{"le média est-il suivi ?"}
    B -->|oui| C["restitué, motif : le nom du média"]
    B -->|non| D{"deux indices au moins parmi nom ou alias, œuvre, fonction ?"}
    D -->|non| E["non rattaché"]
    D -->|oui| F{"entité de type personne ?"}
    F -->|oui| G{"nom ou alias cité ?"}
    F -->|non| H["rattaché, motif : les indices cités"]
    G -->|non| E
    G -->|oui| H
    H --> I{"signalé hors sujet par l'exploitant ?"}
    I -->|oui| E
    I -->|non| J["restitué une fois, avec tous ses motifs"]
```

Les œuvres d'une entité viennent du port `ReferentielOeuvres` ; tant qu'il n'a pas d'implémentation de production, l'indice « œuvre » ne joue que pour les univers (B-Q8).

### DF-ENT-4 — Identifiant d'une entité et options de son suivi

- **Question** : de quoi sont faits l'identifiant d'une entité et les options d'un suivi, et quelles combinaisons sont refusées ?
- **Type** : UML classes (modèle conceptuel, pas un schéma de base)
- **Portée** : [EXISTANT] — `argos-server/src/main/java/io/argos/entites/IdentifiantEntite.java`, `argos-server/src/main/java/io/argos/entites/SourceEntite.java`, `argos-server/src/main/java/io/argos/entites/OptionsSuivi.java`, `argos-server/src/main/java/io/argos/entites/FamilleEvenement.java` ; `IdentifiantEntiteTest`, `OptionsSuiviTest`
- **Exigences** : ENT-01, ENT-03, ENT-07, ENT-12, ENT-14, ENT-15

```mermaid
classDiagram
    class Entite {
        nom
        alias
        identifiantsExternes
        misAJourLe
    }
    class IdentifiantEntite {
        valeur
        texte()
    }
    class SourceEntite {
        <<enumeration>>
        code
        locale()
        musicale()
    }
    class TypeEntite {
        <<enumeration>>
        musical()
    }
    class OptionsSuivi {
        territoire
    }
    class FamilleEvenement {
        <<enumeration>>
        proposees(type)
        parDefaut(type)
    }
    class FonctionPersonne {
        <<enumeration>>
    }
    class FormatEdition {
        <<enumeration>>
    }

    Entite "1" *-- "1" IdentifiantEntite : désignée par
    IdentifiantEntite "0..*" --> "1" SourceEntite : source
    SourceEntite "1..*" --> "1" TypeEntite : type
    OptionsSuivi "0..*" o-- "1..*" FamilleEvenement : types d'événements
    OptionsSuivi "0..*" o-- "0..5" FonctionPersonne : fonctions
    OptionsSuivi "0..*" o-- "0..4" FormatEdition : formats
    FamilleEvenement ..> TypeEntite : proposée selon le type
```

| Élément | Valeurs et invariants |
|---|---|
| `SourceEntite` | `tmdb-personne`, `tmdb-film`, `tmdb-collection`, `tmdb-serie`, `tmdb-societe`, `tmdb-fournisseur`, `mb-artiste`, `mb-label`, `univers`, `media` ; chaque source donne un seul type, et seul `tmdb-fournisseur` porte un type d'un autre nom, `PLATEFORME` |
| `IdentifiantEntite` | texte `<source>:<valeur>` ; valeur de dix chiffres au plus sans zéro en tête pour TMDB, MBID en minuscules pour MusicBrainz, minuscules, chiffres et tirets pour une fiche locale ; 36 caractères au plus ; un texte mal formé ne désigne aucune entité (404) |
| `FamilleEvenement` | cinéma et séries : `ACTUALITES`, `BANDES_ANNONCES`, `SORTIES`, toutes par défaut ; artiste : `ACTUALITES`, `PARUTIONS`, `REEDITIONS`, `PARTICIPATIONS` ; label : les mêmes sans `PARTICIPATIONS` ; musique par défaut : `ACTUALITES` et `PARUTIONS` (ENT-03-S8) |
| `FonctionPersonne` | `INTERPRETATION`, `REALISATION`, `SCENARIO`, `COMPOSITION`, `DOUBLAGE` ; toutes par défaut pour une personne, aucune pour un autre type |
| `FormatEdition` | `VINYLE`, `CD`, `CASSETTE`, `NUMERIQUE` ; aucun par défaut |
| `territoire` | code de pays ISO 3166-1, `FR` par défaut |

`OptionsSuivi.lire` refuse par `OptionInvalideException`, rendue en 400 avec le nom de l'option (ENT-03-S3) : un type d'événement inconnu ou non proposé pour le type d'entité, une liste d'événements ou de fonctions vide, des fonctions pour une entité qui n'est pas une personne, des formats pour une entité qui n'est ni un artiste ni un label, un territoire inconnu. Les options vivent dans le filtre `ENTITE` de l'abonnement personnel (ABO-11) : la table `entite` ne porte aucune donnée de compte.

### DF-ENT-5 — Recherche d'entités

- **Question** : d'où viennent les résultats d'une recherche, et quand est-elle refusée ou dégradée ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `argos-server/src/main/java/io/argos/api/EntitesResource.java` (`rechercher`), `argos-server/src/main/java/io/argos/api/SuiviDesEntites.java`, `argos-server/src/main/java/io/argos/entites/RechercheEntites.java` (`chercher`, `copiesLocales`, `ajouterExternes`) ; `RechercheEntitesResourceTest`, `EntitesResourceTest`, `LimiteDebitEntitesTest`, `RechercheEntitesTest`, `TexteChercheMinimalTest`
- **Exigences** : ENT-02, ENT-11, ENT-12, ENT-21, ENT-22, ENT-23, ENT-24

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor U as Utilisateur
    participant API as EntitesResource
    participant SUI as SuiviDesEntites
    participant REC as RechercheEntites
    participant DB as PostgreSQL
    participant CAT as catalog
    participant EXT as RechercheExterne
    U->>API: GET /api/v1/entites?q=&type=
    API->>API: authentifié, requête comptée pour le compte
    alt débit du compte dépassé
        API-->>U: 429, en-tête Retry-After
    else texte hors de 2 à 100 caractères, type inconnu ou page invalide
        API-->>U: 400 DONNEE_INVALIDE
    else demande recevable
        API->>SUI: rechercher
        SUI->>REC: chercher(texte, type)
        alt moins de 2 caractères une fois sans accents
            REC-->>U: 400 DONNEE_INVALIDE (q), aucune lecture
        else texte comparable
            REC->>DB: copies locales, nom ou alias normalisé contenant le texte
            REC->>CAT: fiches publiées des médias et des univers
            REC->>EXT: candidats du type demandé
            Note over REC,EXT: aucune source ne répond, externeIndisponible vrai
            REC-->>SUI: résultats triés par nom, deux indicateurs
            SUI->>DB: suivis de l'appelant, nombre de suiveurs
            SUI-->>U: 200, page {items, page, size, total}
        end
    end
```

| Étape | Détail | Preuve |
|---|---|---|
| Débit | 60 requêtes par minute et par compte (`argos.entites.debit.requetes-par-minute`), comptées avant la lecture des paramètres | `RessourceLimiteeParCompte.appelant` |
| Paramètres | texte débarrassé de ses espaces de bord, de 2 à 100 caractères, sans caractère de contrôle (ENT-02, ENT-23) ; type absent, vide ou lu sans casse parmi les dix types (ENT-24) | `EntitesResource.DemandeEntites` |
| Copies locales | filtre en base sur `nom_normalise` et `alias_normalises`, 200 copies rendues au plus, les premières par nom normalisé ; au-delà, `localesIncompletes` vaut vrai (ENT-21) ; une copie non reprise par `entites-reprise-noms` est comparée par le serveur | `RechercheEntites.copiesLocales` |
| Fiches publiées | `CatalogueMedias` et `CatalogueUnivers`, hors de la borne des copies | `RechercheEntites.chercher` |
| Sources externes | `SourceTmdb` et `SourceMusicBrainz`, interrogées si elles cherchent le type demandé, 200 candidats au plus chacune ; `externeIndisponible` vaut vrai quand aucune source interrogée n'a répondu (F-Q61) | `RechercheEntites.ajouterExternes` |
| Suiveurs | nombre rendu par la fonction `argos_suiveurs_entites`, pour un univers ou un média et à partir de 5 comptes (ENT-11) | `RegistreEntites.nombreDeSuiveurs` |

La recherche ne crée ni ne modifie aucune donnée (ENT-21-S1). Les deux indicateurs, `externeIndisponible` et `localesIncompletes`, sont portés par chaque résultat de la page (E-Q37).

### DF-ENT-6 — Passage de collecte des parutions MusicBrainz

- **Question** : comment un passage planifié lit-il les artistes et les labels suivis, et qu'est-ce qui l'arrête ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `argos-server/src/main/java/io/argos/entites/CollecteMusique.java` (`collecterAvecBilan`, `suivies`, `signaler`), `argos-server/src/main/java/io/argos/entites/PassageCollecte.java` (`parcourir`), `argos-server/src/main/java/io/argos/ingestion/musicbrainz/ClientMusicBrainz.java` (`envoyerAvecReprises`) ; `CollecteMusiqueCreditsEtPassagesTest`, `ClientMusicBrainzTest`
- **Exigences** : ENT-10, ENT-13, ENT-17, ENT-20, ENT-25, ENT-26

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant T as tâche entites-collecte-musique
    participant COL as CollecteMusique
    participant DB as PostgreSQL
    participant CLI as ClientMusicBrainz
    participant MB as MusicBrainz
    participant STO as StockMusique
    T->>COL: passage, toutes les 6 heures
    alt aucun contact d'exploitant configuré
        COL-->>T: rapport CONTACT_ABSENT, aucune requête
    else contact configuré
        COL->>DB: artistes et labels suivis, jamais lus d'abord
        loop chaque entité, tant que le passage n'est pas arrêté
            COL->>COL: échéance atteinte ? arrêt DUREE_MAX_PASSAGE
            COL->>CLI: identité, groupes de parutions, éditions, crédits
            CLI->>MB: une requête par seconde, User-Agent avec contact
            alt réponse 503 ou 429
                CLI->>CLI: recule puis reprend la même requête
                CLI-->>COL: LIMITEE après la dernière reprise, passage arrêté
            else réponse lue
                MB-->>CLI: données de l'entité
                COL->>STO: enregistrer l'entité et ses lignes
                STO->>DB: entite, entite_evenement
            end
        end
        COL->>COL: jauge des entités non commencées
        COL-->>T: rapport journalisé
    end
```

| Élément | Règle | Preuve |
|---|---|---|
| Liste du passage | chaque artiste ou label désigné par au moins un abonnement actif, une seule fois (ENT-10, ENT-26), dans l'ordre de `parutions_collectees_le`, jamais lus d'abord | `CollecteMusique.suivies`, fonction `argos_entites_a_collecter` |
| Échéance | relue avant chaque entité : passé `argos.entites.musicbrainz.duree-max-passage` (`PT1H`), aucune entité n'est commencée ; celle en cours va au bout (ENT-20) | `PassageCollecte.parcourir` |
| Débit | une requête par `argos.entites.musicbrainz.intervalle` (`PT1S`) pour toute l'instance, par une file commune à la collecte et aux recherches | `ClientMusicBrainz` |
| Arrêt du passage | motifs `LIMITEE`, `REFUSEE`, `CONTACT_ABSENT` ; une entité introuvable, un délai ou une panne réseau comptent un échec et le passage continue (F-Q56) | `CollecteMusique.signaler` |
| Jauge | `argos_musicbrainz_collecte_restantes` : entités de la liste non commencées, 0 quand le passage va au bout | `CollecteMusique.enregistrerJauge` |
| Cache | l'identité d'une entité et le groupe d'une édition sont relus du cache `cache_musicbrainz` pendant 30 jours ; les pages de groupes, d'éditions, de crédits et de sous-labels sont demandées à chaque passage (ENT-25) ; la durée reste à trancher (F-Q53) | `ClientMusicBrainz.lireDuCacheOuDeLaSource` |

Une entité dont la lecture est interrompue n'est pas enregistrée : sa date `parutions_collectees_le` ne change pas et elle passe parmi les premières au passage suivant, si bien qu'aucune n'est sautée (ENT-17-S2). La collecte des sorties de TMDB (`CollecteSorties`, tâche `entites-collecte-sorties`) suit le même parcours par `PassageCollecte`, sans échéance.

## Musique (`2026-12-10-suivre-des-entites-musique`, archivé)

[EXIGENCE — `suivre-des-entites-musique` (archivé), ENT-12 à ENT-18] Les exigences ENT-12 à ENT-18 sont celles de la [spec de référence](/openspec/specs/entites-suivies/spec.md) ; la colonne « Statut » dit ce que le code fait. Le changement réutilise le socle des entités : table `entite`, filtre `ENTITE`, profil `culture`, rattachement des articles.

### Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Identifiant d'entité musicale | `mb-artiste:<MBID>` ou `mb-label:<MBID>` | MBID en UUID de 36 caractères en minuscules ; un identifiant mal formé désigne une entité inconnue (404) ; deux homonymes ont deux MBID (ENT-12) | [EXISTANT] — `IdentifiantEntite`, `IdentifiantEntiteTest` |
| Recherche `GET /api/v1/entites?q=&type=` | types `ARTISTE` et `LABEL` en plus de ceux du cinéma ; indice : type, pays, années et mention de désambiguïsation | sans type, une requête par source ; le texte est échappé ; sans contact d'exploitant, fiches locales seules et `externeIndisponible` (ENT-12, ENT-17) | [EXISTANT] — `SourceMusicBrainzTest`, `EntitesResourceTest` |
| Suivre `POST /api/v1/entites/{id}/suivi` | `evenements` parmi `ACTUALITES`, `PARUTIONS`, `REEDITIONS`, `PARTICIPATIONS` (artiste), sans `PARTICIPATIONS` (label) ; `formats` parmi `VINYLE`, `CD`, `CASSETTE`, `NUMERIQUE` ; `territoire` | par défaut `ACTUALITES` et `PARUTIONS` seulement, aucun format ; 400 option inconnue ou hors du type, nommée ; 404 MBID mal formé, sans requête à MusicBrainz (ENT-03-S8, ENT-12, ENT-14, ENT-15) | [EXISTANT] — `OptionsSuiviTest`, `EntitesResourceTest` |
| Détail `GET /api/v1/entites/{id}` | `options` : `evenements`, `evenementsParDefaut`, `formats`, `territoireParDefaut` ; `optionsChoisies` : `formats` | contrat régénéré (`argos-ui/src/api/openapi.json`) | [EXISTANT] — `EntitesResourceTest`, `ContratClientIhmTest` |
| Parution restituée | élément d'« Actualités » de type `PARUTION`, section `PARUTIONS`, attribution `MusicBrainz`, texte : nature, entité, date à sa précision (jour, mois ou année), statut, format et label d'une édition, rôle d'une participation | citation non fiable ; aucun lien, aucune image ; aucun élément dans « Ma veille » (PRF-21) | [EXISTANT] — `ActualitesParThemeTest`, `argos-ui/tests/vues/actualites.spec.ts` ; format et label dans le texte seulement (F-Q55) |
| Événement de parution | ligne d'`entite_evenement` : `type_evenement` `PARUTION`, `EDITION` ou `PARTICIPATION`, `reference` (MBID), `titre`, `format`, `label`, `role`, `precision_date`, `restitue` | unicité par entité, type, référence, rôle, pays et type de sortie ; contraintes de valeurs (V44) | [EXISTANT] — `SchemaEntitesTest`, `EvenementsEntitesTest` |
| Cache `cache_musicbrainz` | réponse par MBID et ressource : identité d'un artiste ou d'un label, groupe de parutions d'une édition (ENT-25) | servie pendant 30 jours, puis relue à la source et remplacée ; purgée à 30 jours (`argos.conservation.cache-musicbrainz`) | [EXISTANT] — `CacheMusicBrainzTest`, `ConservationCompleteTest` |

### Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Artistes et labels de MusicBrainz trouvés et suivis par MBID ; un label suivi active le profil `culture` | ENT-12 | catalogue du 2026-11-29 ; DE-1 | [EXISTANT] — `EntitesResourceTest`, `SourceMusicBrainzTest` |
| Nouveau groupe de parutions d'un artiste principal : un événement, restitué avec l'option « parutions » ; première collecte d'une entité enregistrée sans restitution ; date partielle complétée au premier jour avec sa précision ; date absente : jour d'observation | ENT-13, INV-5 | documentation MusicBrainz ; F-Q49, F-Q51 | [EXISTANT] — `CollecteMusiqueParutionsTest`, `DatesMusiqueTest`, `EvenementsEntitesTest` |
| Édition d'un groupe connu : restituée avec « rééditions » ou pour un format coché, dans le territoire choisi ou dans le monde (`XW`) | ENT-14, INV-6 | F-Q50 | [EXISTANT] — `CollecteMusiqueParutionsTest`, `EvenementsEntitesTest` |
| Participation ou crédit avec son rôle (invité, production, composition, arrangement) ; autres relations non suivies | ENT-15 | catalogue du 2026-11-29 | [EXISTANT] — `CollecteMusiqueCreditsEtPassagesTest` |
| Label : parutions dont une édition porte son MBID ; sous-label seulement par relation datée couvrant la date de l'édition ; date de la parution : la plus ancienne édition sous le label | ENT-16 | F-Q52 | [EXISTANT] — `CollecteMusiqueCreditsEtPassagesTest` |
| Une requête par seconde pour toute l'instance, `User-Agent` avec contact, reprise sur 503 et 429, un passage borné (10 pages de 100, 50 éditions créditées, 5 sous-labels) | ENT-17, INV-7 | limite de MusicBrainz ; F-Q48 | [EXISTANT] — `ClientMusicBrainzTest`, `CollecteMusiqueCreditsEtPassagesTest` ; jamais exécuté contre MusicBrainz réel ; exigence [EXIGENCE] |
| Cache par MBID des seules réponses qui ne changent pas, l'identité d'un artiste ou d'un label et le groupe de parutions d'une édition ; pages de groupes et d'éditions, crédits et sous-labels relus à chaque passage | ENT-25 | décision du porteur, 2026-12-24 | [EXISTANT] — `ClientMusicBrainzTest`, `CacheMusicBrainzTest` ; durée de 30 jours ouverte (F-Q53) ; exigence [EXIGENCE] |
| Un artiste ou un label collecté une seule fois par passage, quel que soit le nombre de comptes qui le suivent ; sans abonnement, aucune requête | ENT-26 | décision du porteur, 2026-12-24 ; ENT-10 | [EXISTANT] — `CollecteMusiqueCreditsEtPassagesTest` ; exigence [EXIGENCE] |
| Un passage ne commence plus d'artiste ni de label une heure après son début ; l'entité en cours va au bout, les restantes passent les premières au passage suivant ; une jauge compte les entités non commencées | ENT-20, ENT-17 | AUD-PER-44 ; [DÉCISION] du porteur du projet, 2026-12-15 (`PT1H`, jauge) | [EXIGENCE — `mutualiser-clients-sources-externes` (archivé)] ; [EXISTANT] — `PassageCollecte`, `CollecteMusique`, `CollecteMusiqueCreditsEtPassagesTest` |
| Adresse de MusicBrainz, comme celle de TMDB, en https, http admis vers la machine locale seulement, contrôlée au démarrage | ENT-19 | AUD-SEC-44 ; E-Q43, F-Q53 | [EXIGENCE — `mutualiser-clients-sources-externes` (archivé)] ; [EXISTANT] — `ParametresMusicBrainzTest`, `AdresseTmdbTest` |
| Rubrique « Parutions » du profil `culture`, thème « Musique » de « Actualités » avec la mention de MusicBrainz en texte | ENT-18, PRF-16, PRF-21 | DE-3 ; décision du 2026-12-07 | [EXISTANT] — `ManifesteCultureTest`, `ActualitesParThemeTest`, `argos-ui/tests/vues/actualites.spec.ts` |
| Médias musicaux lus par flux RSS seulement, articles d'un média musical suivi rangés sous « Musique » | ENT-18, ENT-08 | DE-3 ; F-Q60 | [EXISTANT] — fiche `consequence` (famille `musique`), `CatalogueMediasTest`, `ActualitesMediasMusicauxTest` |

### Médias musicaux (Q-1, tâche 3.1)

[DÉCISION] du porteur du projet (2026-12-09) : activer les cinq médias proposés si leurs conditions de réutilisation permettent de reprendre le titre, le lien et un court extrait, sans image. Conditions lues le 2026-12-09 ; une source dont les conditions sont introuvables, ambiguës ou contraires reste inactive.

| Média | Flux | Conditions lues | Verdict |
|---|---|---|---|
| Consequence | `https://consequence.net/feed/` | https://consequence.net/copyright-information/ : copie et diffusion du contenu permises avec un lien visible vers la page d'origine, sans modification ni usage commercial ; aucune licence au niveau du flux | **publié** (fiche `consequence`, famille `musique`, règle de sélection : le flux mêle musique, cinéma, séries et bons plans) |
| Stereogum | `https://www.stereogum.com/feed/` | aucune condition d'utilisation trouvée : le site ne lie qu'une politique de confidentialité ; `https://stereogum.com/terms-of-service` et `https://stereogum.com/legal` répondent 404 | non publié (conditions introuvables) |
| The Quietus | `https://thequietus.com/feed` | aucune condition d'utilisation trouvée : politique de confidentialité et page « À propos » seulement ; `/terms/`, `/terms-and-conditions/`, `/terms-of-use/` répondent 404 | non publié (conditions introuvables) |
| BrooklynVegan | `https://www.brooklynvegan.com/feed/` | pages du site refusées aux lectures automatiques (HTTP 403), flux joignable ; aucune condition lue | non publié (conditions introuvables) |
| Mowno | `https://www.mowno.com/feed/` | https://www.mowno.com/mentions-legales/ : reproduction et diffusion de tout élément original du site soumises à l'autorisation préalable et expresse de Mowno, sans exception pour le flux | non publié (conditions contraires) |

Essayés et non retenus avant la décision : Pitchfork et Les Inrocks (lecture refusée à l'outil de vérification, flux non vérifié), NME (HTTP 403), Rolling Stone (redirigé vers un service de contrôle d'accès des robots).

## Critères d'acceptation

ENT-12-S1 à S3, ENT-13-S1, S2, ENT-14-S1, ENT-15-S1, ENT-16-S1, ENT-17-S1, S2, ENT-18-S1, S2 : scénarios de la [spec de référence](/openspec/specs/entites-suivies/spec.md) ; preuves et état dans la matrice de [`tasks.md`](/openspec/changes/archive/2026-12-10-suivre-des-entites-musique/tasks.md#matrice-de-traçabilité).

ENT-01-S3, ENT-02-S4 à S6, ENT-03-S4 à S8, ENT-08-S4, S5, ENT-11-S3 à S5, ENT-12-S4, ENT-14-S2, S3, ENT-15-S2, ENT-22-S2, ENT-23-S1 à S5, ENT-24-S1 à S4, ENT-25-S1 à S3, ENT-26-S1, S2 : scénarios du [changement `lever-contradictions-des-entites-suivies`](/openspec/changes/archive/2026-12-27-lever-contradictions-des-entites-suivies/specs/entites-suivies/spec.md) ; preuves dans la matrice de son [`tasks.md`](/openspec/changes/archive/2026-12-27-lever-contradictions-des-entites-suivies/tasks.md#matrice-de-traçabilité).

ENT-21-S1 à S8, ENT-22-S1, S2 : scénarios du [changement `filtrer-recherche-entites-en-base`](/openspec/changes/archive/2026-12-18-filtrer-recherche-entites-en-base/specs/entites-suivies/spec.md) ; preuves dans la matrice de son [`tasks.md`](/openspec/changes/archive/2026-12-18-filtrer-recherche-entites-en-base/tasks.md#matrice-de-traçabilité).

ENT-19-S1 à S5, ENT-20-S1 à S4 : scénarios du [changement `mutualiser-clients-sources-externes`](/openspec/changes/archive/2026-12-18-mutualiser-clients-sources-externes/specs/entites-suivies/spec.md) ; preuves dans la matrice de son [`tasks.md`](/openspec/changes/archive/2026-12-18-mutualiser-clients-sources-externes/tasks.md#matrice-de-traçabilité).

ENT-01-S1 à S3, ENT-02-S1 à S3, ENT-03-S1 à S4, ENT-04-S1 à S3, ENT-05-S1 à S3, ENT-06-S1, ENT-07-S1, ENT-08-S1 à S3, ENT-09-S1 à S4, ENT-10-S1, S2, ENT-11-S1, S2, ABO-11-S1 à S3, PRF-16-S1 à S5 : scénarios des specs de référence [`entites-suivies`](/openspec/specs/entites-suivies/spec.md), [`abonnements-veille`](/openspec/specs/abonnements-veille/spec.md) et [`profils-veille`](/openspec/specs/profils-veille/spec.md). Preuves et état de chaque exigence : matrice de [`tasks.md`](/openspec/changes/archive/2026-12-10-suivre-des-entites-cinema/tasks.md#matrice-de-traçabilité).

## Interprétations introduites par un changement

[PROPOSITION — `suivre-des-entites-cinema` (archivé)] Comportements ajoutés pour compléter une règle, absents des sources, à faire valider :

- Pour une personne, le nom ou un alias doit être cité, en plus d'un second indice (B-Q3).
- Un univers est rattaché sur deux indices : son nom et une œuvre observée (D-Q28).
- Un signalement masque le rattachement signalé ; le titre signalé survit à la purge de l'entité (B-Q6, C-Q11, C-Q12).
- Les sorties numériques, physiques, télévisées et les avant-premières d'un film sont stockées mais non restituées (D-Q26).
- Plafonds : 100 œuvres lues et 500 liens par entité suivie (D-Q29).

## Écarts constatés

- Musique : l'élément de « Actualités » ne porte pas de champs `format` et `label` : ils figurent dans son texte (conception du changement, « Contrats d'interface » ; F-Q55).
- Musique : un MBID de l'abonnement disparu ou introuvable chez MusicBrainz n'est pas signalé « entité indisponible » : l'entité est relue à chaque passage et compte comme échec du passage (conception, « Gestion des erreurs » ; F-Q56).
- Musique : la cadence de la collecte est de 6 heures, la conception estimait un passage par jour (F-Q57).
- Le contrat ne permet pas de modifier les options d'un suivi (E-Q36).
- Le contrat porte `externeIndisponible` sur chaque résultat : une recherche externe indisponible sans aucun résultat local n'affiche pas la mention (E-Q37).
- L'audit d'accessibilité navigateur (`e2e/tests/accessibilite-ecrans.spec.ts`) couvre « Gérer ma veille », la page des sujets, et non « Gérer l'actualité », celle des entités (E-Q39) ; les contrastes de la famille des entités sont contrôlés sur les feuilles de style (`argos-ui/tests/contrastes.test.mjs`).

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-1 | titres de presse de départ | répondue le 2026-12-09 : Critikat seul (B-Q1), fiche `critikat` publiée (tâche 4.1) | porteur du projet |
| E-Q35 | conditions de réutilisation des flux de la liste proposée | répondue le 2026-12-09 : Critikat seul activé, ses conditions (https://www.critikat.com/legal/) dispensent d'autorisation la reprise des titres et résumés avec source et lien et la diffusion automatisée par le flux ; les quinze autres médias de la liste restent inactifs | porteur du projet |
| E-Q36 | modifier les options d'un suivi : garder la suppression suivie d'une recréation (actuel), ou ajouter `PUT /api/v1/entites/{id}/suivi` (recommandé) | une coupure entre les deux appels est rattrapée par le rétablissement de l'ancien suivi, mais non atomique ; si le rétablissement échoue aussi, l'IHM dit que le suivi est supprimé | porteur du projet |
| E-Q37 | porter `externeIndisponible` au niveau de la page plutôt que de chaque résultat | la mention d'une recherche externe indisponible sans résultat local n'est pas affichée | porteur du projet |
| E-Q38 | liste des territoires du panneau : France, Belgique, Suisse, Canada, Luxembourg, États-Unis, Royaume-Uni, Allemagne, Espagne, Italie | valeur de présentation provisoire ; le serveur accepte tout code ISO 3166-1 | porteur du projet |
| E-Q39 | étendre l'audit d'accessibilité navigateur aux vignettes d'entités dans les quatre mises en page | non exécutable hors de l'intégration continue | porteur du projet |
| E-Q40 | le sous-menu « Actualités » écarte un thème dont le total est 0 (`argos-ui/src/contenu/navigation.ts`), alors que le serveur ajoute « Cinéma et séries » avec un total de 0 pour le profil `culture` (PRF-16-S2) : garder les thèmes vides pour ce thème (recommandé) ou amender PRF-16-S2 | une personne qui ne suit rien ne trouve pas la page d'invitation depuis le menu, seulement par l'adresse | porteur du projet |
| E-Q41 | le thème « Cinéma et séries » est réservé par le serveur mais le thème d'une source web est un texte libre : réserver le nom à la création d'une source, ou comparer sans casse et fusionner | deux entrées de même nom dans le menu, et les articles web de ce thème disparaissent de ses sections | porteur du projet |
| E-Q42 | `POST /api/v1/subscriptions` n'a ni plafond de filtres, ni limite de débit par compte, et résout chaque filtre `ENTITE` auprès de TMDB : plafonner (recommandé : quelques dizaines de filtres et de suivis par compte), appliquer la limite des entités, ne pas résoudre à la création | un compte seul peut saturer le débit local vers TMDB, la collecte de 6 heures et le dépliage de « Actualités » (relecture de sécurité, moyenne) | porteur du projet |
| E-Q43 | ClientTmdb : borner la durée totale de lecture d'un corps, écarter un lien de disponibilité qui contient un espace (la contrainte SQL le refuserait et bloquerait l'œuvre) ; l'adresse de base en https est traitée par ENT-19 ([EXIGENCE — `mutualiser-clients-sources-externes` (archivé)]) | deux durcissements faibles, sans fuite prouvée | porteur du projet |
| E-Q44 | l'activation du profil `culture` ajoute trois rubriques toujours à 0 au sommaire de « Ma veille » (`DecompteVeille`) : les taire (recommandé) ou les garder | bruit dans « Ma veille » ; non vérifié à l'écran | porteur du projet |
| E-Q45 | l'IHM manque encore : le nombre de personnes d'un univers après l'enregistrement des options, le message d'une recherche 404, une page au-delà de la dernière, la préférence de mise en page si l'on bascule vers les entités avant sa lecture, la conservation de la recherche au changement de famille, l'état du panneau après un changement de page pendant un enregistrement, l'association du message de saisie trop courte au champ | défauts mineurs relevés par la relecture, sans perte de données | porteur du projet |
| E-Q46 | `GET /api/v1/entites/{id}` résout l'identifiant et peut créer la copie locale d'une entité non suivie (ENT-01-S2 la lie au premier suivi) ; la recherche locale rend les copies existantes | suspicion de relecture, non vérifiée ; la présence d'une copie n'identifie aucun compte | porteur du projet |
| D-Q23, D-Q24 | débit local de 20 requêtes par seconde ; conditions d'usage de TMDB (non commercial, données gardées six mois au plus) | non tranché | porteur du projet |
| D-Q27 | composition des sept univers et identifiants TMDB provisoires | `ValidateurUniversTest` ne prouve pas l'exactitude des identifiants | porteur du projet |
| C-Q16 | `PUT` des options d'un suivi | voir E-Q36 | porteur du projet |
| C-Q21 | nombre exact de comptes au-dessus de 5 (attaque par différence de 4 à 5) : arrondir par palier | à soumettre à ENT-11 | porteur du projet |
| Q-1 (musique) | médias musicaux de départ | répondue le 2026-12-09 : activer les cinq si leurs conditions le permettent ; Consequence publié, Stereogum, The Quietus et BrooklynVegan non publiés (conditions introuvables), Mowno non publié (conditions contraires) ; détail dans la section « Médias musicaux » | porteur du projet |
| F-Q47 | options par défaut d'un artiste ou d'un label | répondue le 2026-12-24 : défauts par type, actualités et nouvelles parutions cochées, rééditions, formats et participations décochés (ENT-03-S4, ENT-03-S8) | porteur du projet |
| F-Q48 | plafonds d'un passage : 10 pages de 100 groupes de parutions (`argos.entites.musicbrainz.pages-max`), 50 éditions créditées, 5 sous-labels : garder, ajustables par configuration (recommandé) | un artiste très prolifique est lu en partie ; chaque requête coûte une seconde | porteur du projet |
| F-Q49 | date de MusicBrainz absente : jour d'observation à l'insertion, conservé ensuite ; date partielle complétée au premier jour avec sa précision (mois ou année) : conserver (recommandé) | une parution sans date paraît datée du jour où elle est vue ; une date en 2026 seul paraît au 1er janvier avec la mention « en 2026 » | porteur du projet |
| F-Q50 | territoire d'une édition : celui choisi ou le monde (`XW`), la zone Europe (`XE`) non incluse ; un groupe de parutions porte `XW` : conserver, ajouter `XE` sur demande (recommandé) | une édition sortie pour l'Europe seule n'est pas restituée à un territoire d'Europe | porteur du projet |
| F-Q51 | première collecte d'une entité enregistrée sans restitution (D5) : conserver (recommandé) | un nouvel abonné ne voit rien du passé de l'artiste dans « Actualités » | porteur du projet |
| F-Q52 | date d'une parution de label : la plus ancienne édition sous ce label : conserver (recommandé) | une réédition tardive ne fait pas remonter la parution | porteur du projet |
| F-Q53 | durée du cache de MusicBrainz, 30 jours dans le code, sans exigence (ENT-25 fixe les réponses gardées, pas leur durée) ; adresse de base de MusicBrainz en https, traitée par ENT-19 ([EXIGENCE — `mutualiser-clients-sources-externes` (archivé)]) ; contact du `User-Agent` à fournir par l'exploitant (Q-2) ; conditions de réutilisation des flux musicaux à lire : conserver le cache, laisser le porteur fournir le contact (recommandé) | sans contact aucune requête ne part ; un contact absent est signalé par la santé de la source | porteur du projet, exploitant |
| F-Q54 | recherche sans type : deux requêtes à MusicBrainz, environ une seconde d'attente en plus (recherche d'artiste puis de label) : accepter (recommandé), ou imposer un type | latence de la recherche d'entités quand MusicBrainz est sollicité | porteur du projet |
| F-Q55 | élément de « Actualités » d'une parution : `format` et `label` dans le texte (actuel), ou deux champs du contrat comme le prévoit la conception (recommandé si l'IHM doit les mettre en forme) | changement d'API additif si les champs sont ajoutés | porteur du projet |
| F-Q56 | passage de collecte : il s'arrête sur une limite de débit, un refus ou un contact absent, et continue sur une entité introuvable, un délai ou une panne réseau ; une entité introuvable est relue à chaque passage (pas de signalement « entité indisponible ») ; une édition d'un groupe inconnu n'est jamais restituée : conserver, ajouter le signalement sur demande (recommandé) | une entité supprimée chez MusicBrainz coûte une requête par passage tant que l'abonnement existe | porteur du projet |
| F-Q57 | cadence de la collecte musicale : 6 heures (`argos.entites.musicbrainz.cadence`), la conception estimait un passage par jour : garder 6 heures, la lecture la moins récente d'abord (recommandé) | environ une seconde par requête : un passage de 500 artistes dure plusieurs minutes | porteur du projet |
| F-Q58 | libellé de la famille « Entités du cinéma et des séries » de la page « Gérer l'actualité » et son introduction (`GererActualiteView.vue`), qui mènent aussi à la recherche d'artistes et de labels : renommer en « Entités (cinéma, séries, musique) » (recommandé) ou ajouter une famille « Musique » ; le libellé est une valeur absente des sources | l'entrée vers les artistes et les labels ne cite pas la musique | porteur du projet |
| F-Q59 | thème « Musique » réservé : le thème d'une source web est un texte libre ; une source web déjà rangée sous « Musique » (comme sous « Cinéma et séries ») voit `GET /actualites?theme=Musique` rendre les éléments des entités suivies et « Musique » apparaître deux fois dans `/themes` : refuser ces noms à la création et au changement de thème d'une source avec reprise des thèmes existants (recommandé), ou fusionner les deux contenus sous un même thème | une source web portant ce nom perd ses articles dans la page des actualités | porteur du projet |
| F-Q60 | thème des articles d'un média musical suivi (entité `media:`) | répondue le 2026-12-09 : rangés sous « Musique » selon la famille de la fiche du média (`famille`), `ActualitesMediasMusicauxTest` | porteur du projet |
| F-Q61 | recherche d'entités sans type : si TMDB échoue et que MusicBrainz répond, la mention « Recherche externe indisponible » (ENT-02-S2) disparaît alors que les résultats du cinéma sont dégradés : conserver la mention dès qu'une des deux sources échoue (recommandé) | résultats du cinéma incomplets sans avertissement | porteur du projet |
| F-Q62 | parcours borné (`pages-max`) d'un label ou d'un artiste de plus de 1 000 éditions : si l'ordre de la navigation de MusicBrainz n'est pas stable d'un passage à l'autre, une édition ancienne entrée dans la fenêtre peut être restituée comme nouveauté ; ne restituer que les éditions dont la date suit la première collecte, ou marquer le passage « tronqué » (recommandé) ; la stabilité de l'ordre n'est pas vérifiée | fausse nouveauté pour les gros catalogues | porteur du projet |
| F-Q63 | parution sans date : datée du jour d'observation avec le statut `ANNONCE` puis `PASSE` le lendemain (F-Q49) ; ne pas déduire `PASSE` d'une date fabriquée (recommandé) | « sortie le jour de collecte, parue » pour une sortie sans date | porteur du projet |
| F-Q64 | identification d'une ligne d'événement par (entité, nature, référence, rôle, pays, genre) : une correction chez MusicBrainz du genre d'un groupe ou du pays d'une édition insère une seconde ligne restituée au lieu de mettre la première à jour ; identifier par (entité, nature, référence, rôle) et mettre à jour pays et genre (recommandé) | doublon d'alerte après une correction de MusicBrainz | porteur du projet |
| F-Q65 | écriture de la collecte : une instruction par ligne, lignes inchangées réécrites à chaque passage ; écrire par lots et seulement ce qui change (recommandé) ; index partiel `(entite, date_sortie DESC, id) WHERE restitue` si la lecture des parutions, non mesurée (`EXPLAIN` non exécuté), dépasse quelques dizaines de millisecondes | volume d'écritures et tri des parutions pour les très gros catalogues | porteur du projet |
| F-Q66 | un `Retry-After` de MusicBrainz plafonné à 5 minutes (`RetryPolicy`) dort sous le verrou de la file et suspend les recherches des utilisateurs ; plafond propre à MusicBrainz et sommeil hors verrou ; un compte peut occuper la file par des recherches sans type (60 par minute) : petit cache des recherches ou débit par compte (recommandé) | recherche externe indisponible pour les autres comptes pendant ces périodes | porteur du projet |
| — | `ARGOS_ENTITES_TMDB_CLE` (jeton de lecture de TMDB) et `ARGOS_ENTITES_MUSICBRAINZ_CONTACT` (contact de l'exploitant) à renseigner dans le `.env` de l'instance | sans jeton, la collecte des sorties est inactive ; sans contact, celle des parutions l'est aussi | porteur du projet |

Les autres questions du lot (A-Q1 à A-Q3, B-Q1 à B-Q10, C-Q11 à C-Q21, D-Q22 à D-Q34) sont consignées dans le compte rendu de la session ; celles qui changent un comportement décrit ci-dessus sont citées par leur identifiant.

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| ENT-01 | S1 à S3 | DC-2, DF-ENT-4 | 1.2, 1.3 | `RegistreEntitesTest`, `SchemaEntitesTest`, `IdentifiantEntiteTest` |
| ENT-02 | S1 à S6 | DC-1, DF-ENT-1, DF-ENT-5 | 1.11, 3.1, 5.1 | `EntitesResourceTest`, `RechercheEntitesResourceTest` (S4 à S6), `ClientTmdbTest`, `SourceTmdbTest`, `argos-ui/tests/vues/entites.spec.ts` |
| ENT-03 | S1 à S8 | DC-3, DF-ENT-1 | 1.11, 2.3, 5.2 | `EntitesResourceTest`, `OptionsSuiviTest`, `argos-ui/tests/mises-en-page-entites.test.mjs`, `argos-ui/tests/vues/entites.spec.ts` |
| ENT-04 | S1 à S3 | DC-2 | 4.2, 1.5 | `ValidateurUniversTest`, `CatalogueUniversTest`, `UniversEntitesTest` |
| ENT-05 | S1 à S3 | DC-4, DF-ENT-2 | 3.2 | `CollecteSortiesTest`, `EvenementsEntitesTest` |
| ENT-06 | S1 | DC-1 | 3.3 | `CollecteSortiesTest`, `ActualitesParThemeTest` |
| ENT-07 | S1 | — | 3.4 | `EvenementsEntitesTest` |
| ENT-08 | S1 à S5 | DC-1 | 1.6, 1.7, 4.1 | `ValidateurMediasTest`, `CollecteEntitesTest` |
| ENT-09 | S1 à S4 | DC-1, DF-ENT-3 | 1.5, 1.8, 1.9 | `RattachementArticlesTest`, `EntitesResourceTest` |
| ENT-10 | S1, S2 | DC-1 | 1.10, 3.2, 5.3 | `CollecteSortiesTest`, `argos-ui/tests/vues/entites.spec.ts`, `e2e/tests/entites.spec.ts` (réussi en intégration continue le 2026-12-10) |
| ENT-11 | S1 à S5 | — | 1.10 | `EntitesResourceTest`, `EntitesSuivieesTest`, `SchemaEntitesTest` |
| ENT-12 | S1 à S4 | DC-5 | 1.3 | `EntitesResourceTest`, `SourceMusicBrainzTest` |
| ENT-13 | S1, S2 | DC-5, DC-6 | 2.2 | `CollecteMusiqueParutionsTest`, `DatesMusiqueTest` |
| ENT-14 | S1 à S3 | DC-6 | 2.3, 3.3 | `CollecteMusiqueParutionsTest`, `EntitesResourceTest` (S2, S3), `EvenementsEntitesTest`, `argos-ui/tests/vues/entites.spec.ts` |
| ENT-15 | S1, S2 | DC-6 | 2.4, 3.3 | `CollecteMusiqueCreditsEtPassagesTest`, `EntitesResourceTest` (S2), `argos-ui/tests/vues/entites.spec.ts` |
| ENT-16 | S1 | — | 2.5 | `CollecteMusiqueCreditsEtPassagesTest` |
| ENT-17 | S1, S2 | DC-6, DF-ENT-6 | 1.1, 1.2, 2.2 | `ClientMusicBrainzTest`, `CollecteMusiqueCreditsEtPassagesTest` |
| ENT-18 | S1, S2 | — | 3.1, 3.2 | `ManifesteCultureTest`, `ActualitesParThemeTest`, `argos-ui/tests/vues/actualites.spec.ts` |
| ENT-19 | S1 à S5 | D3, DC-1 (`mutualiser-clients-sources-externes`) | 2.1 à 2.3 | `AdresseSourceTest`, `AdresseTmdbTest`, `ParametresMusicBrainzTest`, `AdressesControleesAuDemarrageTest` |
| ENT-20 | S1 à S4 | D4, DC-3 (`mutualiser-clients-sources-externes`) | 3.1, 4.1 à 4.3 | `CollecteMusiqueCreditsEtPassagesTest` |
| ENT-21 [EXIGENCE — `filtrer-recherche-entites-en-base` (archivé)] | S1 à S8 | D1 à D5, DC-1 à DC-3 (`filtrer-recherche-entites-en-base`) | 1.1 à 3.6 | `RechercheEntitesTest`, `NomsNormalisesEntitesTest`, `RepriseNomsEntitesTest`, `MigrationV60Test`, `EntitesResourceTest`, `argos-ui/tests/vues/entites.spec.ts`, `e2e/performance/recherche-entites.mjs` |
| ENT-22 [EXIGENCE — `filtrer-recherche-entites-en-base` (archivé)] | S1, S2 | — | 3.7, 3.8 | `TexteChercheMinimalTest`, `EntitesResourceTest` |
| ENT-23 | S1 à S5 | D2, DF-ENT-5 (`lever-contradictions-des-entites-suivies`) | 1.3 à 1.6 | `RechercheEntitesResourceTest` |
| ENT-24 | S1 à S4 | D3, DF-ENT-5 (`lever-contradictions-des-entites-suivies`) | 1.7 à 1.10, 5.1 | `RechercheEntitesResourceTest`, `DescriptionTypeEntiteTest` |
| ENT-25 | S1 à S3 | D4, DF-ENT-6 (`lever-contradictions-des-entites-suivies`) | 2.10, 2.11 | `ClientMusicBrainzTest`, `CacheMusicBrainzTest` |
| ENT-26 | S1, S2 | D4, DF-ENT-6 (`lever-contradictions-des-entites-suivies`) | 2.12 | `CollecteMusiqueCreditsEtPassagesTest` |
