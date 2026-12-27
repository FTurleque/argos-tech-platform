# Fiche capacité : `veille-rss-web`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `WEB` |
| Spec de référence | [`/openspec/specs/veille-rss-web/spec.md`](/openspec/specs/veille-rss-web/spec.md) |
| Changements archivés du 2026-12-18 | [`borner-contenus-web-en-attente`](/openspec/changes/archive/2026-12-18-borner-contenus-web-en-attente/proposal.md) (WEB-12) ; [`reserver-place-collecte-planifiee`](/openspec/changes/archive/2026-12-18-reserver-place-collecte-planifiee/proposal.md) (WEB-13 ; scénarios de WEB-12) |
| Changements archivés du 2026-12-12 | [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/proposal.md) (sans delta sur WEB : page « Sources » de l'IHM, tâche 3.4, WEB-08) |
| Changements archivés | [`2026-11-16-collecter-veille-rss-web`](/openspec/changes/archive/2026-11-16-collecter-veille-rss-web/proposal.md) ; [`2026-11-25-epingler-adresse-veille-web`](/openspec/changes/archive/2026-11-25-epingler-adresse-veille-web/proposal.md) (WEB-07) ; [`2026-12-07-partager-analyse-veille-web`](/openspec/changes/archive/2026-12-07-partager-analyse-veille-web/proposal.md) (WEB-09, WEB-10) |
| Changement archivé du 2026-12-11 | [`enrichir-ma-veille`](/openspec/changes/archive/2026-12-11-enrichir-ma-veille/proposal.md) (WEB-08) |
| Changement archivé du 2026-12-12 | [`ranger-les-sources-automatiquement`](/openspec/changes/archive/2026-12-12-ranger-les-sources-automatiquement/proposal.md) (WEB-11) |
| Changement archivé du 2026-12-27 | [`inscrire-limites-et-refus-de-la-veille-web`](/openspec/changes/archive/2026-12-27-inscrire-limites-et-refus-de-la-veille-web/proposal.md) (WEB-01 à WEB-08, WEB-10 et WEB-12 modifiées, WEB-14 à WEB-21) |
| Statut de la capacité | livrée ; code et tests dans `argos-server` |
| Composants (arc42 §5) | `source-ingestion`, `signal`, `impact-engine` |
| Décision | [BE-0028](../architecture/adr/BE-0028-collecteur-veille-web-integre.md) (Accepté) : collecteur intégré au serveur |

## Objectif

[EXIGENCE — `collecter-veille-rss-web` (archivé), WEB-03, WEB-04] Suivre blogs, notes de version et pages choisis par chacun, sans exposer Argos aux adresses et contenus malveillants.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur | ajoute, collecte et supprime ses sources personnelles ; consulte les actualités de ses sources et de celles de ses espaces | [EXISTANT] — `VeilleWebResource` |
| Administrateur d'espace | ajoute, collecte et supprime les sources de l'espace | [EXISTANT] — `VeilleWebResource` |
| Membre d'un espace | consulte les sources et les actualités de l'espace | [EXISTANT] — RLS de la migration V10 |
| Sites et flux externes | publient le contenu | [EXISTANT] — simulés par un serveur HTTP local dans les tests |

## Périmètre et exclusions

Inclus :

- ajout de flux RSS/Atom et de pages surveillées, au niveau d'un espace ou à titre personnel ;
- collecte planifiée, déduplication et restitution des actualités avec leurs sources ;
- rapprochement par nom de technologie, au niveau « à vérifier ».

Exclus :

- moteur de recherche web, contournement de murs payants ;
- rendu JavaScript des pages surveillées ;
- résumé produit par une IA : il relève de la capacité [`passerelle-ia`](passerelle-ia.md), qui le sert à la demande.

[DÉCISION — porteur du projet, 2026-11-29, Q-2 de [`typer-contrat-ihm-openapi`](/openspec/changes/archive/2026-12-02-typer-contrat-ihm-openapi/design.md)] `/api/v1/veille-web` est une API seule, sans client de l'IHM ; le préfixe figure dans la liste « API seule » du test de contrat [`argos-ui/tests/contrat-api.test.mjs`](/argos-ui/tests/contrat-api.test.mjs), qui échoue si l'IHM l'appelle.

## Préconditions et déclencheurs

Utilisateur authentifié (SEC-0057). Collecte déclenchée à l'ajout de la source, par le planificateur (sources échues, toutes les `argos.veille-web.cadence`) ou à la demande du propriétaire ou d'un administrateur de l'espace.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Demande de source | portée (`ESPACE` ou `PERSONNELLE`), espace, type (`FLUX` ou `PAGE`), adresse, libellé facultatif | adresse `http(s)` publique sur un port autorisé, enregistrée sous sa forme canonique ; contenu qui est un flux RSS/Atom ou une page HTML (WEB-01, WEB-03) | [EXISTANT] |
| Source | état `ACTIVE` ou `EN_ERREUR`, échecs consécutifs, motif du dernier échec, prochaine collecte | — | [EXISTANT] |
| Thème d'une source (`PATCH /sources/{id}`) | corps `{theme}` : nom libre, ou `null` pour retirer le thème ; la réponse est la source avec son thème (`theme`, nul sans thème) et sa provenance (`themeAutomatique`) | clé `theme` obligatoire (un corps vide ou sans elle : 400 `DONNEE_INVALIDE`, le thème est inchangé) ; nom de 1 à 40 caractères une fois les blancs de bord retirés (espaces, espaces insécables, caractères de largeur nulle), sans caractère de contrôle, qui ne se confond pas avec « Sans thème » (casse, accent décomposé, blancs ou caractères de largeur nulle entre les mots ; nom réservé à l'entrée du filtre d'« Actualités », PRF-13-S5), sinon 400 `DONNEE_INVALIDE` ; source inconnue ou d'un autre compte : 404 ; source d'espace et appelant non administrateur : 403 (WEB-08) | [EXISTANT] |
| Provenance du thème (`themeAutomatique`, vue d'une source) | vrai quand le thème a été attribué par la règle automatique ; faux pour un thème choisi à la main et pour une source sans thème | calculé par le serveur, jamais reçu d'un client (WEB-11) | [EXIGENCE] — `2026-12-12-ranger-les-sources-automatiquement` (archivé) |
| Actualité | type (`ARTICLE` ou `CHANGEMENT_PAGE`), titre, lien, date, contenu, sources citées | contenu en texte brut, marqué `CITATION_EXTERNE` et `fiable = false` (WEB-04) ; titre et texte peuvent contenir des caractères de balisage en clair (`<script>` issu d'entités doublement encodées) : l'IHM les affiche comme du texte, échappé, jamais comme du HTML | [EXISTANT] |
| Détail d'une actualité | actualité, résumé extractif (`EXTRAIT_V1`), rapprochements | — | [EXISTANT] |
| Résumé IA d'une actualité (`POST /actualites/{id}/resume-ia`) | `etat`, `methode` (`IA_V<version>` ou `EXTRAIT_V1`), `texte`, `mention` (« produit par l'IA », absente pour l'extrait), `sources` | actualité visible de l'appelant (404 sinon) ; limite de débit du compte (429), la même de 10 par minute que l'ajout d'une source et la collecte à la demande ; sans résultat IA, extrait déterministe sans mention ; contrat de la passerelle dans [`passerelle-ia`](passerelle-ia.md) | [EXISTANT] — `ResumesIaActualites`, `chain/ParcoursIaTest` |

Erreurs : 400 avec le code du motif (`ADRESSE_INVALIDE`, `ADRESSE_INTERDITE`, `REDIRECTION_INTERDITE`, `TROP_DE_REDIRECTIONS`, `DELAI_DEPASSE`, `CONTENU_TROP_VOLUMINEUX`, `REPONSE_HTTP`, `ERREUR_RESEAU`, `FLUX_INVALIDE`, `FLUX_TROP_LONG`, `FLUX_TROP_PROFOND`, `PAGE_INVALIDE`) et un message propre au motif, sans hôte ni adresse IP ; 503 `ANALYSES_OCCUPEES` avec `Retry-After` quand aucune place d'analyse ne se libère à temps une fois le contenu reçu, ou, sans requête vers l'adresse, quand les deux places de contenu web ouvertes aux demandes sont prises (WEB-12, WEB-13) ; 409 `LIMITE_SOURCES`, `SOURCE_EXISTANTE`, `COLLECTE_EN_COURS`, `ANALYSE_EN_COURS` (sans `Retry-After`) ; 429 `LIMITE_DEBIT` avec `Retry-After: 60`.

API : `POST|GET /api/v1/veille-web/sources`, `PATCH|DELETE /api/v1/veille-web/sources/{id}`, `POST /api/v1/veille-web/sources/{id}/collectes`, `GET /api/v1/veille-web/actualites`, `GET /api/v1/veille-web/actualites/{id}`, `POST /api/v1/veille-web/actualites/{id}/resume-ia` ([`passerelle-ia`](passerelle-ia.md)).

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Une adresse est enregistrée seulement si elle renvoie un flux valide (type `FLUX`) ou une page HTML (type `PAGE`) ; sinon refus `FLUX_INVALIDE` ou `PAGE_INVALIDE`, aucune source créée | WEB-01 | BE-0028 (Accepté) | [EXISTANT] |
| La première collecte suit l'ajout ; chaque source est ensuite collectée toutes les heures (`argos.veille-web.frequence`) | WEB-01 | Q-2 | [EXISTANT] |
| Une page surveillée garde un instantané (texte par blocs, empreinte SHA-256) ; un contenu différent crée une actualité datée dont le texte est l'aperçu des blocs ajoutés, à défaut retirés | WEB-02 | BE-0028 (Accepté) | [EXISTANT] |
| Adresse refusée (`ADRESSE_INTERDITE`) si son port n'est pas autorisé (80 et 443 par défaut, `argos.veille-web.ports-autorises`), si son hôte est introuvable ou si une adresse IP de l'hôte, après résolution DNS, appartient à une plage refusée (liste en arc42 §8.3, IPv4 embarquées dans IPv6 comprises) ; contrôle refait à chaque collecte et à chaque redirection (5 au plus) ; 10 s et 8 Mio de contenu décompressé par récupération (`argos.veille-web.taille-max-octets`), lecture du contenu comprise (un serveur qui se tait après ses en-têtes est coupé à l'échéance) | WEB-03 | [DÉCISION — porteur du projet, 2026-12-03] pour la taille ; risque R-12 ; arc42 §8.3 | [EXISTANT] |
| Les en-têtes d'une réponse, cumulés, en-têtes de fin compris, tiennent dans 32 Kio (`argos.veille-web.en-tetes-max-octets`) ; au-delà, refus `ERREUR_RESEAU` | WEB-03 | [DÉCISION — porteur du projet, 2026-12-03] ; risque R-12 ; arc42 §8.3 | [EXISTANT] |
| Une adresse de redirection, résolue par rapport à l'adresse courante, compte au plus 2 000 caractères, comme une adresse saisie ; au-delà, refus `REDIRECTION_INTERDITE` | WEB-03 | [DÉCISION — porteur du projet, 2026-12-03] ; risque R-12 ; arc42 §8.3 | [EXISTANT] |
| Une requête accepte au plus 5 réponses informatives `100` et `103` avant sa réponse ; au-delà, refus `ERREUR_RESEAU` ; tout autre statut 1xx tient lieu de réponse et est refusé `REPONSE_HTTP` | WEB-03 | [DÉCISION — porteur du projet, 2026-12-03] ; risque R-12 ; arc42 §8.3 | [EXISTANT] |
| Au journal, ce qu'un message d'erreur reprend du serveur distant (réponse HTTP, hôte d'une redirection, flux illisible) est tronqué à 200 caractères | WEB-03 | [DÉCISION — porteur du projet, 2026-12-03] ; risque R-12 ; arc42 §8.3 | [EXISTANT] |
| Le message d'un refus et le motif enregistré pour une source en erreur sont propres au motif : ni hôte, ni adresse IP, ni statut HTTP, ni destination de redirection ; le détail est écrit dans le journal applicatif | WEB-03 | constat de relecture ; arc42 §8.3 | [EXISTANT] |
| La connexion de chaque récupération, et de chaque redirection, vise une adresse IP de la résolution contrôlée, sans nouvelle résolution du nom ; si l'hôte a plusieurs adresses autorisées, les suivantes ne sont essayées qu'après un échec de connexion, dans le délai de la récupération ; en HTTPS, le nom d'hôte d'origine porte l'indication SNI et l'en-tête `Host`, et le certificat est vérifié pour ce nom | WEB-07 | AUD-SEC-01 ; risque R-12 ; arc42 §8.3 ; `ingestion/web/TransportEpingle`, `ingestion/web/RecuperateurWebTest`, `ingestion/web/TransportEpingleTest` | [EXISTANT] |
| Une collecte en échec fait passer la source `EN_ERREUR` avec son motif ; la tentative suivante attend fréquence × 2^(échecs − 1), au plus × 8 ; un échec de la première collecte, après l'enregistrement de la source, laisse la source `EN_ERREUR` | WEB-03 | conception, gestion des erreurs | [EXISTANT] |
| Un passage du planificateur collecte au plus 200 sources échues (`argos.veille-web.sources-par-passage`) et n'en commence plus après 4 minutes (`argos.veille-web.duree-max-passage`) ; la collecte d'une source est sérialisée : une collecte à la demande d'une source dont une collecte est en cours, de sa récupération à son enregistrement, reçoit 409 `COLLECTE_EN_COURS` | WEB-19, WEB-20 | [DÉCISION — porteur du projet, 2026-12-24] pour les valeurs ; constat de relecture pour la sérialisation | [EXIGENCE] ; sérialisation : [EXISTANT] — `signal/web/CollecteWebTest` |
| Un seul contenu web à la fois est analysé, c'est-à-dire lu comme flux ou comme page (`argos.veille-web.analyses-simultanees-max`), à l'ajout d'une source, à la collecte à la demande, au passage planifié et à la collecte des sources d'un profil ; la récupération du contenu (résolution, connexion, redirections, corps) se fait hors de la place, et l'enregistrement sous le verrou de la source ; une demande attend sa place au plus 20 s (`argos.veille-web.analyses-attente-max`) une fois le contenu reçu, puis n'est pas continuée : 503 `ANALYSES_OCCUPEES` avec `Retry-After` à la demande, le contenu reçu abandonné et la prochaine collecte de la source rétablie ; au passage planifié, la source reste échue, sans passer `EN_ERREUR` | — | [DÉCISION — porteur du projet, 2026-12-04 et 2026-12-05] ; risque R-19 ; arc42 §8.3 | [EXISTANT] |
| Au plus trois contenus web reçus sont tenus en mémoire à la fois (`argos.veille-web.contenus-en-memoire-max`), tous comptes et passages confondus : à l'ajout d'une source, à la collecte à la demande, au passage planifié, à la collecte des sources d'un profil et à celle des flux des médias ; un contenu tient une place de sa réception à la fin de sa lecture, attente d'une place d'analyse comprise. La place se prend avant la requête vers l'adresse, sans attente : sans place libre, la récupération n'est pas commencée, la source n'est pas modifiée ; à la demande, 503 `ANALYSES_OCCUPEES` avec `Retry-After` ; au passage planifié de la veille web, la source reste échue ; à la collecte d'un profil ou des médias, rapport au motif `ANALYSES_OCCUPEES`, état inchangé. Le serveur refuse de démarrer si la borne est inférieure à 2 ou au nombre de places d'analyse | WEB-12 | AUD-SEC-43 ; [DÉCISION — porteur du projet, 2026-12-15] ; risque R-19 | [EXIGENCE — [`borner-contenus-web-en-attente`](/openspec/changes/archive/2026-12-18-borner-contenus-web-en-attente/proposal.md) (archivé)] — `signal/analyse/ContenusEnMemoireTest`, `signal/web/ContenusEnMemoireVeilleWebTest` |
| L'une des trois places de contenu web est réservée au passage planifié de la veille web : aucune autre récupération ne l'occupe, même libre, et le passage planifié ne prend qu'elle. Les deux autres sont communes à l'ajout d'une source, à la collecte à la demande, à la collecte des sources d'un profil (planifiée ou demandée par l'opérateur) et à celle des flux des médias | WEB-13 | [DÉCISION — porteur du projet, 2026-12-16] ; risque R-19 | [EXIGENCE — [`reserver-place-collecte-planifiee`](/openspec/changes/archive/2026-12-18-reserver-place-collecte-planifiee/proposal.md) (archivé)] — `signal/analyse/ContenusEnMemoireTest`, `signal/web/ContenusEnMemoireVeilleWebTest` |
| Un compte a au plus une demande d'ajout de source ou de collecte à la demande admise et non terminée : une seconde demande du même compte est refusée aussitôt par un 409 `ANALYSE_EN_COURS`, sans `Retry-After`, sans requête vers l'adresse ni écriture ; les demandes des autres comptes et le passage planifié ne sont pas touchés ; la borne vaut pour un processus du serveur | WEB-09 | AUD-SEC-41 ; [DÉCISION — porteur du projet, 2026-12-05] ; `signal/web/CapaciteAnalyseParCompteTest`, `signal/analyse/DemandesParCompteTest` | [EXISTANT] |
| Un contenu dont le corps transmis dépasse la taille maximale (`argos.veille-web.taille-max-octets`, 8 Mio), compressé ou non, est refusé `CONTENU_TROP_VOLUMINEUX` avant tout décodage, comme un contenu dont la forme décompressée la dépasse ; une connexion coupée sous la borne reste `ERREUR_RESEAU` | WEB-10 | AUD-QUA-41 ; WEB-03 ; `ingestion/web/ContenuVolumineuxTest` | [EXISTANT] |
| Un flux de plus de 10 000 éléments `item` ou `entry` (`argos.veille-web.elements-analyses-max`) est refusé `FLUX_TROP_LONG` avant la construction de son arbre, à l'ajout comme à la collecte | WEB-17 | [DÉCISION — porteur du projet, 2026-12-04] ; valeur reprise d'INV-16 ; risque R-19 | [EXIGENCE] — `ingestion/web/LecteursTest`, `signal/web/CollecteWebTest` |
| Un flux dont le balisage est imbriqué sur plus de 512 niveaux, la racine au niveau 1 (`argos.veille-web.profondeur-flux-max`), est refusé `FLUX_TROP_PROFOND` au premier niveau de trop, avant la construction de son arbre, à l'ajout comme à la collecte | WEB-18 | [DÉCISION — porteur du projet, 2026-12-04] ; valeur reprise de la borne de l'analyseur HTML ; risque R-19 | [EXIGENCE] — `ingestion/web/LecteursTest`, `signal/web/CollecteWebTest` |
| Seuls les 100 premiers éléments d'un flux, dans son ordre, sont enregistrés à l'ajout et à chaque collecte (`argos.veille-web.elements-max`) ; un flux plus long, dans la limite de WEB-17, est accepté, et les éléments suivants ne sont pas retenus | WEB-21 | [DÉCISION — porteur du projet, 2026-12-24] | [EXIGENCE] — `signal/web/CollecteWebTest` |
| Les éléments `category` d'un flux sont retirés avec leur contenu avant la construction de son arbre, et le flux n'est pas refusé pour eux ; seule la première catégorie déclarée au niveau du flux (RSS `channel/category`, Atom `feed/category@term`, dans l'espace de noms du flux) est relevée, sur 200 caractères au plus ; les catégories des articles ne sont pas lues | WEB-11 | [DÉCISION — porteur du projet, 2026-12-04] ; risque R-19 ; WEB-11 pour la catégorie du flux | [EXISTANT] ; relevé de la catégorie du flux : [EXIGENCE] — `2026-12-12-ranger-les-sources-automatiquement` (archivé) |
| À l'ajout d'une source, son thème est le libellé du sujet publié dont une source éditoriale, active ou non, a la même adresse canonique (premier libellé dans l'ordre alphabétique s'il y en a plusieurs), sinon la catégorie de son flux si elle est admise par WEB-08 une fois nettoyée (blancs réduits à une espace, caractères invisibles retirés, jamais tronquée) et distincte des thèmes des entités suivies (« Cinéma et séries », « Musique »), dont le filtre d'« Actualités » ne rend aucun article de source web, sinon aucun ; une catégorie refusée ne fait pas échouer l'ajout | WEB-11 | [DÉCISION — porteur du projet, 2026-12-11] | [EXIGENCE] — `2026-12-12-ranger-les-sources-automatiquement` (archivé) — `signal/web/Rangement.java`, `signal/web/RangementAutomatique.java` |
| La règle s'applique une fois à une source existante sans thème ni choix manuel : au démarrage du serveur, sans requête, pour une source de sujet ou une page ; à la collecte réussie suivante pour un autre flux, dont la catégorie est alors lue ; une source dont la règle n'a rien donné reste sans thème et n'est plus évaluée | WEB-11 | [DÉCISION — porteur du projet, 2026-12-11] ; conception du changement | [EXIGENCE] — `2026-12-12-ranger-les-sources-automatiquement` (archivé) — `signal/web/RepriseDesThemes.java`, `signal/web/CollecteWeb.java` |
| Un thème choisi ou retiré à la main n'est jamais recalculé ; enregistrer le thème attribué tel quel le rend choisi | WEB-11 | [DÉCISION — porteur du projet, 2026-12-11] | [EXIGENCE] — `2026-12-12-ranger-les-sources-automatiquement` (archivé) — `signal/web/SourcesWeb.java` (`changerTheme`) |
| Une source éditoriale du catalogue porte le libellé de son premier sujet, réécrit à chaque démarrage ; ses articles relèvent donc de ce thème dans le filtre d'« Actualités » | WEB-11, SUJ-12 | [DÉCISION — porteur du projet, 2026-12-11] ; ADR-0050 | [EXIGENCE] — `2026-12-12-ranger-les-sources-automatiquement` (archivé) — `signal/web/SourcesDuCatalogue.java` |
| La prochaine collecte d'une source est avancée d'une fréquence avant sa récupération : une source dont la collecte arrête le processus n'est pas reprise au redémarrage, et son état reste celui d'avant la collecte ; à la demande, une erreur imprévue laisse de même la source reportée et son état inchangé | — | [DÉCISION — porteur du projet, 2026-12-04] ; risque R-19 | [EXISTANT] |
| Une source se range dans un thème nommé librement, qu'on change ou qu'on retire ; le thème d'une actualité est celui de la première source visible qui l'a citée (réception la plus ancienne, puis identifiant de source), donc celui des actualités anciennes comme nouvelles ; deux thèmes qui ne diffèrent que par la casse forment un seul thème du filtre d'« Actualités », affiché sous l'écriture la plus petite dans l'ordre des codes de caractères (majuscules avant minuscules) ; les actualités des sources sans thème forment l'entrée « Sans thème » du filtre dès qu'une source a un thème (PRF-13-S5) ; un thème n'accorde aucun droit | WEB-08, PRF-13 | [DÉCISION — porteur du projet, 2026-12-03] : un thème par source, nommé par l'utilisateur ; [DÉCISION — porteur du projet, 2026-12-08] : 40 caractères, dans l'énoncé de WEB-08 ; [DÉCISION — porteur du projet, 2026-12-09] : entrée « Sans thème », nom réservé ; PRF-13-S3 : premier thème reçu ; le regroupement sans égard à la casse est une interprétation à faire valider | [EXISTANT] — `signal/web/SourcesWeb.java` (`changerTheme`), `signal/web/ActualitesWeb.java` (`THEMES_DES_ACTUALITES`) |
| Le contenu collecté est réduit à du texte brut et restitué comme citation non fiable ; le résumé est un extrait déterministe ; aucun lien collecté n'est récupéré | WEB-04 | risque R-11 | [EXISTANT] |
| Le texte brut n'est pas échappé : des entités doublement encodées (`&amp;lt;script&amp;gt;`) donnent `<script>` en clair dans le titre ou le texte stocké ; l'IHM doit échapper ces champs à l'affichage | WEB-04 | constat de relecture | [EXISTANT] |
| Un article reçu par plusieurs sources a une seule empreinte (lien normalisé, à défaut identifiant, à défaut titre et texte) et est restitué une fois avec toutes ses sources visibles | WEB-05 | arc42 §8.3 | [EXISTANT] |
| La déduplication se fait dans le périmètre de la source : le propriétaire pour une source personnelle, l'espace pour une source d'espace ; une source ne fixe ni ne révèle le contenu vu dans un autre périmètre ; un article présent dans plusieurs périmètres visibles est restitué une fois (ligne d'un espace de préférence, puis la plus ancienne) avec les citations de tous ces périmètres | WEB-05 | constat de relecture ; SEC-0055 | [EXISTANT] |
| Une actualité citée par une source d'espace est rapprochée des projets de cet espace dont un composant porte le nom de technologie mentionné ; niveau `A_VERIFIER` seulement, aucun impact projet, aucune alerte | WEB-06 | BE-0058 ; ALR-02 | [EXISTANT] |
| Une source personnelle ne produit aucun rapprochement | WEB-06 | interprétation de `collecter-veille-rss-web`, à faire valider : rien de la veille personnelle n'est révélé aux autres membres | [EXISTANT] — `chain/VeilleWebTest#sourcePersonnelleNeRapprocheAucunProjet`, `sourcePersonnelleNInjecteRienDansUnEspace` |
| 50 sources personnelles par utilisateur au plus (`argos.veille-web.sources-personnelles-max`) ; au-delà, 409 `LIMITE_SOURCES`, sans requête vers l'adresse ; les sources d'espace ne sont pas comptées | WEB-14 | Q-3 ; [DÉCISION — porteur du projet, 2026-12-24] | [EXIGENCE] — `chain/VeilleWebTest` |
| Une adresse n'est suivie qu'une fois par propriétaire ou par espace, comparée sous sa forme canonique (schéma et hôte en minuscules, port par défaut et fragment retirés) ; sinon 409 `SOURCE_EXISTANTE` | WEB-15 | constat de relecture ; revue du 2026-12-24 | [EXIGENCE] — `chain/VeilleWebTest`, `signal/web/CollecteWebTest`, `signal/web/DeduplicationTest` |
| Ajout d'une source (réussi ou refusé), collecte à la demande et demande de résumé IA d'une actualité (`POST /actualites/{id}/resume-ia`) limités ensemble à 10 requêtes par minute et par compte (`argos.veille-web.debit.requetes-par-minute`) ; au-delà, 429 `LIMITE_DEBIT`, refus inscrit au journal des refus | WEB-16 | [DÉCISION — porteur du projet, 2026-12-24] ; arc42 §8.3 ; [`passerelle-ia`](passerelle-ia.md) | [EXIGENCE] — `argos-server/src/main/java/io/argos/api/VeilleWebResource.java` (`limiter`, appelée par l'ajout, la collecte et `resumeIa`), `chain/LimiteDebitVeilleWebTest`, `commun/securite/LimiteurDebitTest` |
| Les sources et actualités personnelles sont supprimées avec le compte de leur propriétaire, comme les préférences et les alertes | — | constat de relecture | [EXISTANT] |

## Droits d'accès et restrictions

[EXISTANT] Une source personnelle n'est visible, collectée, rangée dans un thème et supprimée que par son propriétaire. Une source d'espace est visible des membres de l'espace, créée, collectée, rangée dans un thème et supprimée par ses administrateurs : un membre d'un autre rôle reçoit 403, un non-membre 404 ; chaque refus est journalisé (ACC-06). Une actualité n'est visible que dans son périmètre (son propriétaire ou les membres de son espace) et si une source visible la cite ; seules les sources visibles sont citées ; un rapprochement n'est visible que des membres de son espace. Ces règles sont appliquées par `VeilleWebResource` puis, sous le rôle `argos_app`, par les politiques RLS de la migration V10 et, pour le thème, de la migration V41 (`source_web_modification`). Le rangement automatique s'exécute hors contexte utilisateur et n'écrit que le thème et sa provenance ; la provenance est enregistrée avec le thème sous les mêmes droits que lui (WEB-11, migration V58).

## Effets de bord observables

Sources, actualités, citations et rapprochements enregistrés ; état et motif d'erreur de chaque source ; thème attribué et sa provenance (WEB-11), avec une ligne de journal qui ne donne que des nombres de sources ; aucune alerte, aucun impact projet.

## Qualités mesurables

[QUESTION] Aucune cible chiffrée de performance dans les sources. Bornes de sécurité : 10 s et 8 Mio de contenu par récupération, 32 Kio d'en-têtes par réponse, 5 réponses `100` ou `103` par requête, 5 redirections, ports 80 et 443, 10 requêtes par minute et par compte (récupération externe et résumé IA, même limite), 200 sources et 4 minutes par passage du planificateur, 100 éléments enregistrés par flux et par collecte.

[DÉCISION — porteur du projet, 2026-12-04 et 2026-12-05] Bornes de mémoire ([R-19](/docs/architecture/risks/register.md)) : un contenu web analysé à la fois, 20 s d'attente d'une place au plus, trois contenus web reçus tenus en mémoire au plus (WEB-12, [DÉCISION — porteur du projet, 2026-12-15]), dont une place réservée à la collecte planifiée de la veille web (WEB-13, [DÉCISION — porteur du projet, 2026-12-16]), 10 000 éléments et 512 niveaux d'imbrication par flux, catégories des articles non lues, une seule catégorie relevée par flux (200 caractères au plus).

[EXISTANT] Mémoire d'une récupération de 8 Mio (AUD-PER-42), mesurée le 2026-12-07 par `ingestion/web/MemoireRecuperationTest` ([`memoire-recuperation-web-2026-12-07.json`](/e2e/resultats/performance/memoire-recuperation-web-2026-12-07.json)) : le corps reçu reste dans le tampon du transport, rendu en flux sans copie ; le récupérateur en fait une seule copie, un tableau de la taille du contenu (8 097 520 octets alloués pour un flux de 8 085 850 octets) ; un corps compressé grandit par doublement avant d'être copié à sa taille exacte (25 434 936 octets alloués pour le même flux en gzip). L'analyse du flux de 8 Mio par `LecteurFlux` alloue environ 1,1 Gio en tout (1 183 380 568 octets pour le flux non compressé).

## Diagrammes

### DF-WEB-1 — Acceptation d'une adresse

- **Question** : quand une adresse proposée est-elle acceptée ?
- **Type** : organigramme
- **Portée** : existant
- **Exigences** : WEB-01, WEB-03, WEB-14, WEB-15, WEB-17, WEB-18

```mermaid
flowchart TD
    A["Adresse proposée"] --> B{"http(s), sans identifiants,<br/>port autorisé,<br/>toutes les IP publiques ?"}
    B -- "non" --> R["Refusée<br/>aucune requête émise"]
    B -- "oui" --> C{"Récupération bornée<br/>redirections revérifiées"}
    C -- "échec" --> R
    C -- "contenu reçu" --> D{"Flux RSS/Atom<br/>ou page HTML ?"}
    D -- "non" --> R
    D -- "oui" --> E["Source créée<br/>première collecte intégrée"]
```

Une adresse n'est acceptée que si elle mène à un serveur public et renvoie un contenu exploitable. Deux refus encadrent cette décision : `LIMITE_SOURCES` tombe avant le premier contrôle de l'adresse, quand le compte a déjà 50 sources personnelles (WEB-14), et `SOURCE_EXISTANTE` à l'enregistrement, après la récupération, quand l'adresse est déjà suivie par le même compte ou le même espace (WEB-15).

### DF-WEB-2 — Ordre d'une collecte à la demande

- **Question** : dans quel ordre une collecte à la demande prend-elle la borne du compte, la source, la place de contenu, la place d'analyse et l'enregistrement ?
- **Type** : diagramme de séquence
- **Portée** : existant ; places de contenu : [EXIGENCE — [`borner-contenus-web-en-attente`](/openspec/changes/archive/2026-12-18-borner-contenus-web-en-attente/design.md), DC-1 ; [`reserver-place-collecte-planifiee`](/openspec/changes/archive/2026-12-18-reserver-place-collecte-planifiee/design.md), DC-1]
- **Exigences** : WEB-09, WEB-12, WEB-13, WEB-16

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Utilisateur
    participant Api as VeilleWebResource
    participant Collecte as CollecteWeb
    participant Contenus as ContenusEnMemoire
    participant Recup as RecuperateurWeb
    participant Places as PlacesAnalyse
    participant Stock as StockActualites
    Utilisateur->>Api: POST collectes
    Api->>Api: limite de débit du compte
    Api->>Collecte: collecter(source, compte)
    alt une demande du compte est déjà admise
        Collecte-->>Api: 409 ANALYSE_EN_COURS, sans requête
    else source déjà réservée ou verrouillée
        Collecte-->>Api: 409 COLLECTE_EN_COURS
    else demande admise
        Collecte->>Contenus: place ouverte aux demandes, sans attente
        alt les deux places ouvertes sont prises
            Contenus-->>Api: 503 ANALYSES_OCCUPEES, sans requête ni écriture
        else place obtenue
            Collecte->>Stock: prochaine collecte avancée d'une fréquence
            Collecte->>Recup: récupérer (10 s, 8 Mio), hors place, sans connexion tenue
            Recup-->>Collecte: contenu reçu ou refus typé
            Collecte->>Places: occuper(lecture du contenu)
            alt aucune place en 20 s
                Places-->>Api: 503 ANALYSES_OCCUPEES, prochaine collecte rétablie, place de contenu rendue
            else place obtenue
                Places-->>Collecte: contenu lu, place rendue
                Contenus-->>Collecte: place de contenu rendue, octets reçus abandonnés
                Collecte->>Stock: verrou de la source, enregistrement, verrou rendu
            end
            Collecte-->>Api: rapport
        end
    end
    Note over Collecte: la borne du compte est rendue en fin de demande, quelle que soit l'issue
```

La borne du compte est prise après la limite de débit, qui compte donc aussi un refus par compte, et rendue en fin de demande. La place de contenu se prend après la borne du compte et la réservation de la source, pour qu'une demande déjà refusée n'en consomme pas, et avant le report de la source, pour qu'un refus ne la modifie pas ; elle couvre la réception, l'attente de la place d'analyse et la lecture, et elle est rendue avant l'enregistrement. La récupération ne tient ni place d'analyse ni connexion du pool ; la place d'analyse ne couvre que la lecture du contenu. L'ajout d'une source suit le même ordre, sans report ni verrou de source avant l'insertion. Le passage planifié, la collecte des sources d'un profil et celle des flux des médias suivent le même ordre sans borne de compte ; le passage planifié de la veille web prend la place réservée (WEB-13), les autres récupérations une place ouverte aux demandes.

### DF-WEB-3 — État d'une source web

- **Question** : quand une source passe-t-elle `EN_ERREUR`, comment en sort-elle, et quelles issues d'une collecte ne changent pas son état ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : [EXISTANT] — `source_web.etat` (migration `V10__veille_rss_web.sql`), `StockActualites` (`succes`, `echec`, `reporter`, `retablir`), `CollecteWeb` (`collecterSource`, `consignerEchecs`, `premiereCollecte`, `collecterSiEchueOuLaisser`) ; `signal/web/CollecteWebTest`, `signal/web/ContenusEnMemoireVeilleWebTest`, `signal/web/CollecteSimultaneeTest`
- **Exigences** : WEB-01, WEB-03, WEB-09, WEB-10, WEB-12, WEB-17 à WEB-20

```mermaid
stateDiagram-v2
    state "ACTIVE" as Active
    state "EN_ERREUR" as EnErreur

    [*] --> Active: adresse acceptée, source créée
    Active --> Active: collecte réussie
    Active --> EnErreur: collecte en échec
    EnErreur --> EnErreur: collecte en échec, attente doublée
    EnErreur --> Active: collecte réussie
    Active --> Active: collecte non commencée ou non lue
    EnErreur --> EnErreur: collecte non commencée ou non lue
    Active --> [*]: source supprimée
    EnErreur --> [*]: source supprimée
```

Une adresse refusée à l'ajout ne crée aucune source (DF-WEB-1) : une source naît `ACTIVE`, et seule une collecte la fait changer d'état. Un échec est un refus de récupération ou de lecture, une panne d'accès aux données ou une erreur imprévue ; la source garde alors le motif générique du refus, sans hôte ni adresse.

| Issue de la collecte | État | Échecs consécutifs | Prochaine collecte |
|---|---|---|---|
| Contenu lu et enregistré | `ACTIVE`, motif effacé | remis à zéro | une fréquence plus tard (`argos.veille-web.frequence`) |
| Récupération ou lecture refusée, panne, erreur imprévue | `EN_ERREUR` avec son motif | augmentés de un | fréquence × 2^(échecs − 1), au plus × 8 |
| Aucune place de contenu web libre (WEB-12, WEB-13) | inchangé | inchangés | inchangée, source non modifiée |
| Aucune place d'analyse en 20 s, contenu reçu | inchangé | inchangés | rétablie à sa valeur d'avant le report |
| Collecte de la même source en cours (`COLLECTE_EN_COURS`), ou seconde demande du compte (`ANALYSE_EN_COURS`, WEB-09) | inchangé | inchangés | inchangée |

La première collecte suit l'ajout avec le contenu déjà lu pour valider l'adresse : son échec, après l'enregistrement de la source, la laisse `EN_ERREUR`.

### DF-WEB-4 — Sources, actualités, citations et rapprochements

- **Question** : comment une actualité se rattache-t-elle à ses sources et à son périmètre, et qu'est-ce qui empêche un doublon ?
- **Type** : UML classes (modèle conceptuel, pas un schéma de base)
- **Portée** : [EXISTANT] — tables `source_web`, `actualite`, `actualite_source` et `actualite_impact` (migrations `V10__veille_rss_web.sql`, `V41__theme_source_web.sql`, `V55__sources_editoriales_des_sujets.sql`, `V58__provenance_du_theme_des_sources.sql`) ; record `SourceWeb`, `StockActualites` (`integrerFlux`, `integrerPage`), `Deduplication` ; `signal/web/DeduplicationTest`, `chain/VeilleWebTest#web01S5SourcePersonnelleInvisibleDUnAutreCompte`
- **Exigences** : WEB-01, WEB-02, WEB-05, WEB-06, WEB-08, WEB-11, WEB-15

```mermaid
classDiagram
    class SourceWeb {
        portee : ESPACE, PERSONNELLE ou CATALOGUE
        type : FLUX ou PAGE
        adresse canonique
        etat
        theme
        themeAutomatique
    }
    class Actualite {
        type : ARTICLE ou CHANGEMENT_PAGE
        empreinte
        titre
        lien
        contenu : citation non fiable
    }
    class Citation {
        lien
        recuLe
    }
    class Rapprochement {
        technologie
        niveau : A_VERIFIER
    }
    class Espace
    class Compte
    class Projet

    Espace "0..1" o-- "0..*" SourceWeb : source d'espace
    Compte "0..1" o-- "0..*" SourceWeb : source personnelle
    SourceWeb "1" -- "0..*" Citation
    Actualite "1" *-- "1..*" Citation : une par source
    Actualite "0..*" --> "0..1" Espace : périmètre
    Actualite "1" *-- "0..*" Rapprochement
    Rapprochement "0..*" --> "1" Projet : même espace
```

`Citation` et `Rapprochement` sont les termes de la fiche pour les tables `actualite_source` et `actualite_impact`. Une source a exactement un périmètre : un espace, un compte ou, pour une source éditoriale tenue par le serveur, le catalogue (SUJ-12) ; une actualité naît dans le périmètre de la source qui la reçoit et n'en change pas. Le thème est porté par la source, pas par l'actualité (WEB-08, WEB-11).

| Élément | Invariant | Preuve |
|---|---|---|
| `SourceWeb.adresse` | une adresse canonique par espace ou par propriétaire (`source_web_adresse_uk`), sinon 409 `SOURCE_EXISTANTE` | migration V10, `chain/VeilleWebTest#web15S4MemeAdresseATitrePersonnelEtDansUnEspace` |
| `SourceWeb.portee` | `ESPACE` avec un espace, `PERSONNELLE` avec un propriétaire, `CATALOGUE` sans l'un ni l'autre (`source_web_portee_ck`) | migration V55 |
| `Actualite.empreinte` | une actualité par empreinte et par périmètre (trois index uniques : espace, propriétaire, catalogue) ; le contenu d'une actualité existante n'est jamais modifié | migrations V10 et V55, `StockActualites` (`actualite`) |
| `Citation` | une par couple actualité et source : un article reçu par deux sources d'un périmètre est une actualité à deux citations (WEB-05-S1) | clé primaire de `actualite_source` |
| `Rapprochement` | niveau `A_VERIFIER` seulement (contrainte de la base), pour une actualité d'espace et un projet de cet espace ; une source personnelle n'en produit aucun | migration V10, `chain/VeilleWebTest#sourcePersonnelleNeRapprocheAucunProjet` |
| Page surveillée | l'empreinte du dernier instantané est portée par la source (`page_empreinte`) ; un contenu différent crée une actualité `CHANGEMENT_PAGE` (WEB-02) | `StockActualites` (`integrerPage`) |

## Critères d'acceptation

Scénarios WEB-01-S1 à WEB-06-S1 du changement, couverts par `argos-server/src/test/java/io/argos/chain/VeilleWebTest.java` et `chain/ParcoursVeilleWebTest`, `io/argos/ingestion/web/RecuperateurWebTest.java` (WEB-03-S1 et S2) et `io/argos/signal/web/DeduplicationTest.java` (empreinte identique d'un même article dans deux flux, première étape de WEB-05-S1) ; constats de relecture couverts par `chain/VeilleWebTest`, `chain/LimiteDebitVeilleWebTest`, `io/argos/signal/web/CollecteWebTest.java`, `signal/web/CollecteSimultaneeTest`, `io/argos/signal/analyse/PlacesAnalyseTest.java`, `io/argos/signal/analyse/DemandesParCompteTest.java`, `io/argos/signal/web/CapaciteAnalyseParCompteTest.java` et les tests unitaires de `io/argos/ingestion/web/`. Scénarios WEB-07-S1 à WEB-07-S5 de la [spec de référence](/openspec/specs/veille-rss-web/spec.md), couverts par `ingestion/web/RecuperateurWebTest` et `ingestion/web/TransportEpingleTest`. Scénarios WEB-12-S1 à WEB-12-S7 du changement [`borner-contenus-web-en-attente`](/openspec/changes/archive/2026-12-18-borner-contenus-web-en-attente/specs/veille-rss-web/spec.md), couverts par `signal/analyse/ContenusEnMemoireTest`, `signal/web/ContenusEnMemoireVeilleWebTest`, `entites/CollecteEntitesTest`, `chain/ProfilArtisteTest` et la mesure à la demande `signal/web/MesureMemoireContenusWebTest` (critère : au plus trois contenus tenus à tout instant, aucun `OutOfMemoryError`, pic du tas consigné). Scénarios WEB-13-S1 à WEB-13-S3, et scénarios de WEB-12 modifiés, du changement [`reserver-place-collecte-planifiee`](/openspec/changes/archive/2026-12-18-reserver-place-collecte-planifiee/specs/veille-rss-web/spec.md), couverts par `signal/analyse/ContenusEnMemoireTest` et `signal/web/ContenusEnMemoireVeilleWebTest`. Scénarios WEB-14-S1 à WEB-21-S3 et scénarios ajoutés à WEB-01 à WEB-03, WEB-05 à WEB-08, WEB-10 et WEB-12 par [`inscrire-limites-et-refus-de-la-veille-web`](/openspec/changes/archive/2026-12-27-inscrire-limites-et-refus-de-la-veille-web/specs/veille-rss-web/spec.md) : chacun a son test dans « Traçabilité ».

## Interprétations introduites par un changement

- Aperçu de la modification d'une page (WEB-02) : blocs de texte ajoutés (« Ajouté : … »), à défaut retirés, 500 caractères au plus [EXISTANT — `argos-server/src/main/java/io/argos/ingestion/web/LecteurPage.java` (`apercu`, `APERCU_MAX`), `chain/VeilleWebTest#pageSurveilleeModifieeCreeUnElementDateAvecApercu`].
- Résumé d'un article (WEB-04) : extrait déterministe des premières phrases, 280 caractères au plus, sans IA [EXISTANT — `argos-server/src/main/java/io/argos/signal/web/ActualitesWeb.java` (`extrait`, `RESUME_MAX`, méthode `EXTRAIT_V1`)].
- Nom de technologie (WEB-06) : portée d'un paquet npm à portée (`@angular/core` → `angular`), sinon nom du paquet, 3 caractères au moins, recherché comme mot entier [EXISTANT — `argos-server/src/main/java/io/argos/impact/RapprochementActualites.java` (`terme`, `TERME_MIN`, `mentionne`)].
- Sources d'espace sans limite de nombre ; leur création est réservée aux administrateurs [EXISTANT — `argos-server/src/main/java/io/argos/signal/web/SourcesWeb.java`, `chain/VeilleWebTest#web01S4AjoutSansEtreAdministrateur`, `chain/VeilleWebTest#web14S3SourceDEspaceNonComptee`].
- Les refus d'une demande de source réutilisent les erreurs communes du domaine : `DonneeInvalide` (HTTP 400, code du motif de refus ou `DONNEE_INVALIDE`, attribut en cause) et `RegleViolee` (HTTP 409, `LIMITE_SOURCES`, `SOURCE_EXISTANTE`, `COLLECTE_EN_COURS`) ; l'absence de place d'analyse est `AnalysesOccupees` (HTTP 503, `ANALYSES_OCCUPEES`) ; la seconde demande d'un compte est `RegleViolee` `ANALYSE_EN_COURS` (HTTP 409, non inscrite au journal des refus d'accès, journalisée au journal applicatif) ; la RLS est appliquée par `ContexteBase` du noyau commun (`io.argos.commun`), seul point d'application du contexte de cloisonnement [EXISTANT — `SourcesWeb`, `CollecteWeb`, `argos-server/src/main/java/io/argos/api/GestionErreurs.java` (`AnalysesOccupees`), `signal/web/CapaciteAnalyseParCompteTest`, `chain/VeilleWebTest#web01S5SourcePersonnelleInvisibleDUnAutreCompte`].
- Limite de débit : 10 requêtes par minute et par compte, commune à l'ajout, à la collecte à la demande et à la demande de résumé IA d'une actualité, par le limiteur à fenêtre glissante `io.argos.commun.securite.LimiteurDebit` partagé avec le serveur MCP [EXISTANT — `argos-server/src/main/java/io/argos/api/VeilleWebResource.java` (`limiter`), `argos-server/src/main/java/io/argos/commun/securite/LimiteurDebit.java`, `chain/LimiteDebitVeilleWebTest`].
- Un hôte introuvable est refusé comme un hôte interdit (`ADRESSE_INTERDITE`) ; Teredo, 100::/64 et 64:ff9b::/32 hors du préfixe NAT64 bien connu sont refusés quelle que soit l'IPv4 embarquée [EXISTANT — `argos-server/src/main/java/io/argos/ingestion/web/GardeAdresses.java`, `ingestion/web/GardeAdressesTest#hoteIntrouvableIndiscernableDUnHoteInterdit`, `ingestion/web/PlagesAdressesTest`].
- Places de contenu (WEB-12, WEB-13) : deux sémaphores, l'un de deux places communes à l'ajout d'une source, à la collecte à la demande, aux sources d'un profil et aux flux des médias, l'autre d'une place pour le passage planifié de la veille web ; chacune est prise sans attente avant la requête et rendue à la fin de la lecture ; son refus reprend le code, le message et le délai conseillé (20 s) de l'attente d'une place dépassée, sans rien révéler des autres comptes ; il est journalisé au niveau INFO avec la source ou le compte, sans adresse [EXISTANT — `borner-contenus-web-en-attente` (archivé), design.md D1, D2 et D4 ; `reserver-place-collecte-planifiee`, design.md D1 à D4 ; `argos-server/src/main/java/io/argos/signal/analyse/ContenusEnMemoire.java`].
- Dans un passage du planificateur, aucune source n'est commencée après 4 minutes, durée inférieure à la cadence de 5 minutes [EXISTANT — `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java` (`argos.veille-web.duree-max-passage`, `PT4M`), `signal/web/CollecteWebTest#web20S1EtS2DureeDUnPassage`].

## Écarts constatés

- Le scénario WEB-04-S1 est vérifié sur le résumé extractif (`chain/VeilleWebTest#web04S1ArticlePiegeCiteSansEffetSurLesImpacts`). Sur le résumé de la passerelle IA ([`passerelle-ia`](passerelle-ia.md)), l'article piégé est rejoué avec un fournisseur simulé (`chain/ParcoursIaTest#iag05S1ResumeIaDUneActualiteWebAvecMentionEtSources`, le piège partant au modèle comme donnée balisée) ; ce test ne contrôle pas les impacts, et le comportement d'un modèle réel face à la consigne n'est pas vérifié.
- Le filtrage de sortie des plages privées reste hors du code d'Argos ; c'est le risque résiduel qu'BE-0028 retient (note du 2026-11-24, WEB-07).
- [EXISTANT] Ordre des refus à l'ajout : `LIMITE_SOURCES` est vérifié avant toute requête, puis de nouveau à l'insertion, sous un verrou du compte ; `SOURCE_EXISTANTE` vient de l'index unique, à l'insertion, donc après la récupération de l'adresse. WEB-14 exige l'absence de requête sortante, WEB-15 ne l'exige pas (`argos-server/src/main/java/io/argos/signal/web/SourcesWeb.java`, `creerAdmise` et `inserer`).
- [EXISTANT — `enrichir-ma-veille`, tâche 3.3] La page « Sources » (`#/sources`, menu « S'abonner » ; `argos-ui/src/views/SourcesWebView.vue`) liste les sources visibles avec leur portée, leur état et leur thème, et range chacune dans un thème (`PATCH /api/v1/veille-web/sources/{id}`, thème vide : retrait) ; le serveur décide des droits et valide le thème, la page affiche sa réponse ou son refus. L'ajout, la collecte à la demande et la suppression d'une source restent à l'API ; les actualités web figurent dans les résultats de l'écran Recherche (types « Article » et « Changement de page surveillée », [recherche-veille](recherche-veille.md)).
- [EXIGENCE — [`refondre-navigation-et-pages`](/openspec/changes/archive/2026-12-12-refondre-navigation-et-pages/proposal.md) (archivé), tâche 3.4 ; implémentée] Sur la page « Sources », le thème de chaque source est une valeur modifiable : un champ libellé « Thème », prérempli du thème rangé (« Sans thème » en indication quand il est vide), qui propose les thèmes existants des sources visibles (`datalist`) ou accepte un nouveau nom, et le bouton « Enregistrer » ; vider le champ retire la source de son thème. La requête `?theme=` restreint la liste aux sources d'un thème, sans égard à la casse (titre « Sources : <thème> », lien « Toutes les sources ») : la vignette d'un thème de « Gérer l'actualité » y mène (SUJ-13-S3, fiche [`catalogue-sujets`](catalogue-sujets.md)). À côté de chaque thème, la mention « Thème automatique » ou « Thème choisi » donne sa provenance (WEB-11). Preuves : `argos-ui/tests/vues/sources-web.spec.ts` (WEB-08, WEB-08-S1, liste des thèmes existants, SUJ-13-S3), `argos-ui/tests/sources-web.test.mjs` — écrits, exécution non consignée.
- La page « Sources » et « Gérer l'actualité » lisent `GET /api/v1/veille-web/sources` (`argos-ui/src/api/sources-web.ts`), et « Sources » appelle `PATCH /api/v1/veille-web/sources/{id}` : le préfixe `/api/v1/veille-web` ne figure pas dans la liste `API_SEULE` de `argos-ui/tests/contrat-api.test.mjs`, contrairement à ce que dit la décision Q-2 de `typer-contrat-ihm-openapi` citée dans « Périmètre et exclusions ».

- [EXISTANT] Un thème retiré à la main avant la migration V58 ne se distingue pas d'un thème jamais posé : la reprise peut ranger cette source, que son propriétaire corrige ensuite (WEB-11-S4 vaut pour tout retrait fait depuis V58).

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-1 | Utiliser FreshRSS et changedetection.io en services séparés (AGPL pour FreshRSS) ou un collecteur intégré ? | répondue le 2026-11-16 : collecteur intégré au serveur, à bibliothèques sous licence permissive ; ni FreshRSS (AGPL) ni changedetection.io [DÉCISION] ; BE-0028 | porteur du projet |
| Q-2 | À quelle fréquence collecter ? | répondue le 2026-11-16 : toutes les heures, paramétrable [DÉCISION] | Product Owner |
| Q-3 | Combien de sources personnelles par utilisateur au maximum ? | répondue le 2026-11-16 : 50 sources personnelles par utilisateur, paramétrable [DÉCISION] | porteur du projet |
| Q-4 | Valider comme exigence les 10 demandes de veille web par minute et par compte ? | répondue le 2026-12-24 : oui [DÉCISION] ; WEB-16 | porteur du projet |
| Q-5 | Valider comme exigences les 200 sources et les 4 minutes d'un passage planifié ? | répondue le 2026-12-24 : oui, à leur valeur [DÉCISION] ; WEB-19, WEB-20 | porteur du projet |
| Q-6 | Scinder WEB-03 pour inscrire dans une exigence les bornes d'une récupération (10 s, 5 redirections, ports 80 et 443, 32 Kio d'en-têtes) ? | répondue le 2026-12-24 : oui, dans un autre changement, après vérification du comportement à 32 768 octets d'en-têtes exacts [DÉCISION] | porteur du projet |
| Q-7 | Écrire « 40 caractères au plus » dans l'énoncé de WEB-08 ? | répondue le 2026-12-24 : oui [DÉCISION] | porteur du projet |
| Q-8 | Retirer de WEB-12-S7 le rapport versionné, artefact de test ? | répondue le 2026-12-24 : oui ; le scénario garde « au plus trois contenus, pas d'arrêt du serveur » [DÉCISION] | porteur du projet |
| Q-9 | Reformuler WEB-04 en comportements observables ? | répondue le 2026-12-24 : oui [DÉCISION] | porteur du projet |
| Q-10 | Inscrire comme exigence les 100 éléments enregistrés par flux et par collecte ? | répondue le 2026-12-24 : oui [DÉCISION] ; WEB-21 | porteur du projet |

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| WEB-01 | WEB-01-S1 à WEB-01-S5 | DC-1, DF-WEB-1 | 1.1, 2.1, 2.2, 3.1 | `chain/VeilleWebTest#fluxAtomValideCreeLaSourceEtSesArticlesApparaissent` (WEB-01-S1), `chain/VeilleWebTest#refusSansIndiceReseau` (WEB-01-S2), `chain/VeilleWebTest#web01S3AjoutDansLEspaceDUnAutre`, `chain/VeilleWebTest#web01S4AjoutSansEtreAdministrateur`, `chain/VeilleWebTest#web01S5SourcePersonnelleInvisibleDUnAutreCompte` |
| WEB-08 | WEB-08-S1 à WEB-08-S6 | design.md « Sécurité » (`enrichir-ma-veille`) | 3.1 | `api/veille/ThemeSourceWebTest` : `web08S1RangerUneSource` (S1), `web08S2RoleInsuffisant` (S2), `web08S3SourceHorsDePortee` (S3), `web08S4NomVideRefuse` (S4), `web08S5NomDeQuaranteCaracteres` (S5), `web08S6NomDeQuaranteEtUnCaracteres` (S4, S6), `prf13S5NomSansThemeReserveRefuse` (nom réservé) ; `api/veille/ActualitesThemesTest#web08S1ActualitesAnciennesEtNouvellesSuiventLeTheme` ; `chain/MigrationV41Test` ; matrices `matrice-roles.tsv` et `matrice-isolation.tsv` ; IHM, thème modifiable et restriction `?theme=` (`2026-12-12-refondre-navigation-et-pages`, archivé, tâche 3.4) : `argos-ui/tests/vues/sources-web.spec.ts`, `argos-ui/tests/sources-web.test.mjs` — écrits, exécution non consignée |
| WEB-11 | WEB-11-S1 à WEB-11-S5 | « Règle d'attribution », DC-1 ([`ranger-les-sources-automatiquement`](/openspec/changes/archive/2026-12-12-ranger-les-sources-automatiquement/design.md)) | 1.1 à 1.4, 2.1 | `signal/web/RangementTest` ; `signal/web/RangementAutomatiqueTest` : `web11S1RepriseDUneSourceDeSujet` (S1), `web11S2CategorieDuFluxAjoute` (S2), `web11S3CategorieRefuseeAjoutReussi` (S3), `web11S4ChoixManuelConserve` (S4), `web11S5Correction` (S5) ; `ingestion/web/LecteursTest` (catégorie RSS, Atom et hostile) ; `signal/web/NomsDeThemeTest` ; `chain/MigrationV58Test` ; IHM : `argos-ui/tests/vues/sources-web.spec.ts`, `argos-ui/tests/sources-web.test.mjs` |
| WEB-02 | WEB-02-S1 à WEB-02-S4 | DC-1 | 1.1, 3.1 | `chain/VeilleWebTest#pageSurveilleeModifieeCreeUnElementDateAvecApercu`, `chain/VeilleWebTest#web02S2PremiereLectureSansElement`, `chain/VeilleWebTest#web02S3PageInchangeeSansElement`, `chain/VeilleWebTest#web02S4CollecteDemandeeParUnAutreCompte` |
| WEB-03 | WEB-03-S1 à WEB-03-S6 | DC-1, DF-WEB-1 | 2.1 | `ingestion/web/GardeAdressesTest#web03S3PortsLimitesAuxPortsAutorises` et `chain/VeilleWebTest#web03S3PortNonAutoriseRefuseALAjout` (S3) ; `ingestion/web/RecuperateurWebTest` : `web03S4CinqRedirectionsSuivies` (S4), `web03S5SixiemeRedirectionRefusee` (S5), `web03S6DelaiLivreDeDixSecondes`, `delaiEtTailleBornes` et `corpsMuetInterrompuALEcheance` (S6) ; `signal/web/CollecteWebTest` : `web03S5SixiemeRedirectionALaCollecte` (S5), `web03S6ServeurMuetALaCollecte` (S6) ; `ingestion/web/GardeAdressesTest`, `ingestion/web/RecuperateurWebTest#adressePriveeRefuseeSansAucuneRequete`, `ingestion/web/RecuperateurWebTest#redirectionVersLaBoucleLocaleInterrompue`, `chain/VeilleWebTest#refusSansIndiceReseau` ; `chain/LimiteDebitVeilleWebTest` ; `signal/web/CollecteWebTest` ; `ingestion/web/TransportEpingleTest` : `enTetesVolumineuxLus`, `enTetesAuDelaDeLaBorneRefuses` ; `ingestion/web/RecuperateurWebTest` : `borneDesEnTetesConfiguree`, `borneLivreeAccepteUnFluxVolumineux`, `borneDeContenuLivreeDeHuitMebioctets`, `redirectionPlusLongueQueLaBorneInterrompue`, `longueurDUneRedirectionRelativeBorneeSurLAdresseResolue` ; `hoteDUneRedirectionTronqueDansLeRefus` ; `ingestion/web/LecteursTest` : `erreurDAnalyseDUnFluxTronquee`, `pageABlocsImbriquesLueSansCopierLeTexteAChaqueNiveau` ; `ingestion/web/DefensesReponseTest` ; `ingestion/web/TransportEpingleReponsesHostilesTest` |
| R-19 | — | DC-1 | — | `signal/analyse/PlacesAnalyseTest` ; `signal/web/CollecteSimultaneeTest` ; `ingestion/web/LecteursTest` : `web17S1EtS2DixMilleElementsLusDixMilleUnRefuses`, `fluxGeantRefuseSansConstruireSonArbre`, `web18S1EtS2CinqCentDouzeNiveauxLusCinqCentTreizeRefuses`, `fluxTropProfondRefuseSansLireLaSuite`, `categoriesEnCollisionIgnoreesALaLecture`, `fluxACategoriesLuAvecSesAutresChamps`, `espacesDeNomsDUneCategorieEcarteeNonReportes` ; `chain/ProfilArtisteTest` : `r19CollecteDOpportunitesRecupereSansPlaceEtNeLitPasTantQueLaPlaceEstTenue`, `r19SourceSansPlaceNonCollecteeEtEtatInchange` |
| WEB-09 | WEB-09-S1 à WEB-09-S4 | DC-1 (`2026-12-07-partager-analyse-veille-web`), DF-WEB-2 | 2.1 à 2.4 | `signal/web/CapaciteAnalyseParCompteTest` : `unCompteAuxSourcesLentesNePriveJamaisUnAutreCompteDeLaCapaciteDAnalyse` (S1), `secondeDemandeDuMemeCompteRefusee409SansRequeteNiEcriture` (S2), `demandeAdmiseUneFoisLaPrecedenteTerminee` (S3), `unPassagePlanifieNEstPasPriveDeLaCapaciteParUneRecuperationLente` (S4) ; `signal/analyse/DemandesParCompteTest` ; `signal/web/CollecteSimultaneeTest` |
| WEB-12 | WEB-12-S1 à WEB-12-S9 | D1 à D4, DC-1, DC-2 (`borner-contenus-web-en-attente`), DF-WEB-2 | 1.1, 1.2, 2.1 à 2.6 | `signal/analyse/ContenusEnMemoireTest` ; `signal/web/ContenusEnMemoireVeilleWebTest` : `ajoutRefuseQuandLesPlacesOuvertesSontPrisesSansRequeteNiSource` (S1), `collecteALaDemandeRefuseeSansToucherLaSource` (S2), `passageSansPlaceReserveeLibreLaisseLesSourcesEchues` (S3), `web12S4ContenuRenduApresUnSucces` (S4), `uneRecuperationLenteNEmpechePasUnSecondAjout` (S6), `web12S7AuPlusTroisRecuperationsSimultanees` (S7), `web12S8ContenuRenduApresUnRefusDeRecuperation` (S8), `web12S9ContenuRenduFauteDePlaceDAnalyse` (S9) ; `entites/CollecteEntitesTest#sansContenuWebLibreLeFluxNEstPasRecupere`, `chain/ProfilArtisteTest#web12SourceNonRecupereeSansContenuWebLibre` (S5) ; `signal/web/MesureMemoireContenusWebTest` (S7, vingt comptes et contenus de 8 Mio, à la demande) |
| WEB-13 | WEB-13-S1 à WEB-13-S3 | D1 à D4, DC-1 (`reserver-place-collecte-planifiee`), DF-WEB-2 | 1.1, 1.2 | `signal/analyse/ContenusEnMemoireTest` ; `signal/web/ContenusEnMemoireVeilleWebTest` : `ajoutRefuseQuandLesPlacesOuvertesSontPrisesSansRequeteNiSource` (S1), `passagePlanifieCollecteQuandLesPlacesOuvertesSontPrises` (S2), `passagePlanifieNePrendAucunePlaceOuverte` (S3) |
| WEB-10 | WEB-10-S1 à WEB-10-S5 | DC-2 (`2026-12-07-partager-analyse-veille-web`) | 3.1, 3.2 | `ingestion/web/ContenuVolumineuxTest` : `gzipCompresseTropVolumineuxRefuse`, `gzipIncompressibleDontLaFormeCompresseeDepasseLaBorneRefuse`, `contenuTransmisTropVolumineuxRefuse`, `transportMarqueUnCorpsCoupe`, `transportNeMarquePasUnCorpsComplet`, `gzipCoupeParLeReseauSousLaBorneEstUneErreurReseau` (S3) ; `signal/web/CollecteWebTest` : `collecteDUnContenuGzipTropVolumineuxLaissePasserLaSourceEnErreurDeTaille` (S1), `ajoutDUnContenuGzipTropVolumineuxRefuseSansCreerDeSource` (S2) ; `ingestion/web/MemoireRecuperationTest` (critère mémoire du sprint 3) ; `ingestion/web/RecuperateurWebTest` : `web10S4ContenuDeHuitMebioctetsExactsAccepte` (S4), `web10S5ContenuDeHuitMebioctetsEtUnOctetRefuse` (S5) ; `ingestion/web/ContenuVolumineuxTest#web10S4EtS5BorneExacteParLeTransportDeProduction` (S4 et S5 par le transport de production, borne réduite) |
| WEB-07 | WEB-07-S1 à WEB-07-S5 | design.md D1 à D3, DC-1 (`epingler-adresse-veille-web`) | 2.1 à 2.4 | `ingestion/web/RecuperateurWebTest` : `rebindingVersLaBoucleLocaleSansEffet`, `rebindingApresRedirectionSansEffet`, `redirectionResolueVersUneAdressePriveeInterrompue`, `aucuneSecondeResolutionDuNom` ; `ingestion/web/TransportEpingleTest` (serveurs HTTP et HTTPS locaux) : `web07S4CertificatValidePourLeNomDHote` (S4), `web07S5CertificatDUnAutreNomRefuse` (S5) |
| WEB-04 | WEB-04-S1 | DC-1 | 3.3 | `chain/VeilleWebTest#web04S1ArticlePiegeCiteSansEffetSurLesImpacts` ; `ingestion/web/LecteursTest#entitesDecodeesConserveesEnTexteBrutAEchapperALAffichage` |
| WEB-05 | WEB-05-S1, WEB-05-S2 | DC-1 | 3.2 | `signal/web/DeduplicationTest#memeArticleDansDeuxFluxAMemeEmpreinte`, `chain/ParcoursVeilleWebTest#parcoursVeilleWeb` (un article, ses deux sources), `chain/VeilleWebTest#web05S2MemeArticleDansLesSourcesDeDeuxComptes` (S2) |
| WEB-06 | WEB-06-S1 à WEB-06-S3 | DC-1 | 3.4 | `chain/VeilleWebTest` : `articleSurUneTechnologieUtiliseeRapprocheAVerifierSansAlerte` (S1), `web06S2ArticleSansTechnologieUtilisee` (S2), `web06S3RapprochementInvisibleHorsDeLEspace` (S3), `sourcePersonnelleNInjecteRienDansUnEspace` |
| WEB-14 | WEB-14-S1 à WEB-14-S5 | D1, DF-WEB-1 | 1.1 à 1.4 | `chain/VeilleWebTest` : `web14S1EtS2CinquantiemeAdmiseCinquanteEtUniemeRefusee` (S1, S2), `web14S3SourceDEspaceNonComptee` (S3), `web14S4LimitePropreAChaqueCompte` (S4), `web14S5AjoutAdmisApresUneSuppression` (S5) |
| WEB-15 | WEB-15-S1 à WEB-15-S4 | D2, DF-WEB-1, DF-WEB-4 | 1.5 à 1.8 | `chain/VeilleWebTest` : `web15S1MemeAdresseAjouteeDeuxFois` (S1), `web15S3MemeAdresseSuivieParUnAutreCompte` (S3), `web15S4MemeAdresseATitrePersonnelEtDansUnEspace` (S4) ; `signal/web/CollecteWebTest#web15S2MemeAdresseEcriteAutrement` et `signal/web/DeduplicationTest#web15S2PortParDefautRetireDeLaFormeCanonique` (S2) |
| WEB-16 | WEB-16-S1 à WEB-16-S7 | D3, DF-WEB-2 | 1.9 à 1.12 | `commun/securite/LimiteurDebitTest` : `web16S1EtS2DixiemeAdmiseOnziemeRefuseeALaValeurLivree` (S1, S2), `web16S7DemandeAdmiseUneMinutePlusTard` (S7) ; `chain/LimiteDebitVeilleWebTest`, limite de 3 : `web16S2S3S5S6LimiteParCompteEtLecturesLibres` (S2, S3, S5, S6), `web16S4ResumeIaCompteAvecLesAutresDemandes` (S4) |
| WEB-17 | WEB-17-S1 à WEB-17-S3 | DF-WEB-1, DF-WEB-3 | 2.1, 2.2 | `ingestion/web/LecteursTest#web17S1EtS2DixMilleElementsLusDixMilleUnRefuses` (S1, S2) ; `signal/web/CollecteWebTest` : `web17S2FluxTropLongRefuseALAjout` (S1, S2), `web17S3FluxTropLongALaCollecte` (S3) |
| WEB-18 | WEB-18-S1 à WEB-18-S3 | DF-WEB-1, DF-WEB-3 | 2.3 | `ingestion/web/LecteursTest#web18S1EtS2CinqCentDouzeNiveauxLusCinqCentTreizeRefuses` (S1, S2) ; `signal/web/CollecteWebTest` : `web18S2FluxTropProfondRefuseALAjout` (S1, S2), `web18S3FluxTropProfondALaCollecte` (S3) |
| WEB-19 | WEB-19-S1, WEB-19-S2 | D4, DF-WEB-3 | 2.4 | `signal/web/CollecteWebTest#web19S1EtS2NombreDeSourcesDUnPassage` (borne réduite à deux sources), `signal/web/SourcesWebTest#bornesLivreesDUnPassageEtDUnFlux` (valeur livrée) |
| WEB-20 | WEB-20-S1, WEB-20-S2 | D4, DF-WEB-3 | 2.5 | `signal/web/CollecteWebTest#web20S1EtS2DureeDUnPassage` |
| WEB-21 | WEB-21-S1 à WEB-21-S3 | D6 | 2.13, 2.14 | `signal/web/CollecteWebTest` : `web21S1FluxDeCentElementsTousEnregistres` (S1), `web21S2FluxDeCentUnElementsCentEnregistres` (S2), `web21S3FluxDeCentUnElementsALaCollecte` (S3), `lectureDUnFluxNeGardeQueSesPremiersElements` |
