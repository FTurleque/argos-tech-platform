# Le portail, page par page

<!-- Fichier produit par scripts/generer-guide-portail.mjs : modifier argos-ui/src/contenu/guide-rubriques.json. -->

Ce guide est aussi dans l’application, menu « À propos », « Guide utilisateur ». Les captures montrent des données fictives.

Toutes les pages sauf « ARGOS en bref » et ce guide demandent une connexion (« Se connecter »). Elle se fait auprès du fournisseur d’identité : ARGOS ne vous demande jamais votre mot de passe lui-même.

La barre de navigation reste en haut de la fenêtre pendant le défilement. Les menus « S’abonner » et « À propos » et l’icône de paramétrage, à droite, s’ouvrent d’un clic ou de la touche Entrée ; Tab parcourt leurs liens, Échap les referme. Le menu qui contient la page affichée est souligné.

## Ma veille

Ce qui peut demander une action : avis de sécurité, nouvelles versions, correctifs, fins de support et fiches réglementaires, venus du profil affiché et des abonnements personnels qui lui sont rattachés, chacun une seule fois, dans la limite de vos droits. Avec plusieurs profils actifs, la liste des profils, à gauche de la barre, choisit le profil affiché dans « Ma veille » et « Actualités » ; le choix est enregistré sur le serveur et vous suit dans le portail web et l’application desktop. En tête : vos profils actifs, le profil affiché et le nombre d’éléments ; le sommaire compte la veille par rubrique. Les éléments se rangent sur trois colonnes au plus, chacun sous la colonne la plus courte : « Par date », du plus récent au plus ancien ; « Par priorité », d’abord les avis qui touchent un de vos projets, du plus grave au moins grave, puis les fiches, puis le reste.

Chaque élément donne son type, sa gravité quand elle est connue, les projets concernés, le geste à faire quand il est connu et sa source. « À savoir » reprend les faits publiés par la source. « Sujets suivis » nomme les sujets pour lesquels l’élément figure : un élément retenu par deux sujets n’apparaît qu’une fois.

Avec le contenu « faits et résumé », un résumé en français produit par l’IA paraît sous les faits, avec la mention « produit par l’IA, à vérifier à la source ». Tant qu’il n’est pas produit, l’élément affiche « Résumé non disponible pour le moment ».

**Pas à pas**

1. Ouvrez « Ma veille » dans la barre de navigation.
2. Choisissez un autre profil dans la liste des profils, à gauche de la barre : la page se relit pour lui seul. La liste n’apparaît qu’avec plusieurs profils actifs.
3. Choisissez « Présentation de votre veille » : par date, ou par priorité.
4. Choisissez « Contenu de votre veille » : faits seuls, ou faits et résumé.
5. Dépliez un extrait trop long par « Lire la suite » ; les éléments placés dessous se décalent.
6. Ouvrez la page d’origine par le nom de la source : elle s’ouvre dans une nouvelle fenêtre.
7. Parcourez la veille par « Page précédente » et « Page suivante ».

![Page « Ma veille » : liste des profils dans la barre, profils actifs, choix de la présentation et du contenu, sommaire des rubriques, puis deux avis de sécurité fictifs sur deux colonnes.](../../argos-ui/src/assets/guide/ma-veille.webp)

*« Ma veille » en mise en page classique, sur le jeu de démonstration.*

## Actualités

Ce qui informe sur ce que vous suivez : articles des sources web, sorties de films et de séries, parutions musicales, baromètres de l’emploi. La page montre le profil choisi dans la liste des profils de la barre ; les sources web que vous ou vos espaces avez ajoutées paraissent avec chaque profil. Les actualités se lisent du plus récent au plus ancien, sur trois colonnes au plus ; une actualité reçue par plusieurs sources n’y paraît qu’une fois.

Le filtre en tête de page propose « Tous », puis chaque thème qui compte au moins une actualité, avec son nombre, et « Sans thème » pour les sources non rangées. Chaque actualité porte sa nature (« Article », « Page modifiée ») et une rubrique « À savoir » ; « Lire l’article » ouvre l’article dans une nouvelle fenêtre. Le thème « Cinéma et séries » range ses éléments en trois sections, « Musique » en deux, « Emploi » en une, avec la mention de leurs sources.

**Pas à pas**

1. Ouvrez « Actualités » dans la barre de navigation.
2. Choisissez un thème dans le filtre : la page n’affiche plus que ses actualités ; « Tous » les affiche toutes.
3. Gardez un thème en favori : son adresse le rouvre directement.
4. Sans actualité, suivez le lien vers « Gérer l’actualité » pour choisir quoi suivre.

![Page « Actualités » : filtre « Tous », « Développement », « Sécurité » et « Sans thème » avec leurs nombres d’actualités, puis les articles des sources web, du plus récent au plus ancien.](../../argos-ui/src/assets/guide/actualites.webp)

*« Actualités », filtre « Tous » et thèmes des sources web.*

## S’abonner : ce qui va où

« S’abonner » regroupe tout ce qui règle le contenu de « Ma veille » et d’« Actualités ». « Ma veille » reçoit ce qui peut demander une action : avis de sécurité, nouvelles versions, correctifs, fins de support et fiches réglementaires. « Actualités » reçoit ce qui informe : les articles des sources web, les sorties de films et de séries, les parutions musicales et les baromètres de l’emploi.

Un élément paraît dans l’une des deux pages, jamais dans les deux : l’avis de sécurité reste dans « Ma veille », l’article qui en parle est dans « Actualités ».

« Gérer ma veille » règle « Ma veille » : on y suit les sujets du catalogue, dont le suivi apporte aussi les articles de leurs sources éditoriales dans « Actualités ». « Gérer l’actualité » règle « Actualités » seule : thèmes des sources web, cinéma et séries, musique, emploi. « Mes abonnements » liste tout ce que vous suivez, « Sources » range vos sources web par thème et « Recherche » retrouve un sujet ou un élément.

## Recherche

*Menu « S’abonner »*

Un seul champ cherche à la fois les sujets du catalogue et les éléments de votre veille. La section « Sujets à suivre » vient d’abord, avec le bouton de suivi de chaque sujet, puis la section « Éléments de veille », la plus pertinente en premier. Chaque section annonce son nombre de résultats ; une section vide le dit sans masquer l’autre.

Les filtres des éléments : période, gravité minimale, technologies, type de contenu et projets. Les mots acceptent une "expression exacte", or et -exclusion.

**Pas à pas**

1. Saisissez vos mots dans « Mots recherchés », puis choisissez « Rechercher ».
2. Choisissez « Suivre » sur un sujet trouvé : il devient « Suivi » sans relancer la recherche.
3. Affinez les éléments par les filtres, puis relancez.
4. Choisissez « Enregistrer la recherche » pour garder mots et filtres sous un nom dans « Mes vues » ; rappelez-la ou supprimez-la depuis cette liste.
5. « Effacer les filtres » vide le formulaire.

![Page « Recherche » : champ de recherche, section « Sujets à suivre » puis section « Éléments de veille ».](../../argos-ui/src/assets/guide/recherche.webp)

*« Recherche » : sujets à suivre et éléments de veille d’un même champ.*

## Gérer l’actualité

*Menu « S’abonner »*

Ce qui n’alimente qu’« Actualités ». D’abord une vignette par thème de vos sources web, avec son nombre de sources : elle mène à « Sources », restreinte à ce thème. Puis deux familles, ouvertes par leur bouton.

« Entités du cinéma et des séries » cherche une personne, un film, une collection, une série, une société, une plateforme, un univers, un média, un artiste ou un label : deux caractères au moins, et un type au choix. Chaque résultat porte son type et un indice qui distingue les homonymes. Les données viennent de TMDB, les disponibilités de JustWatch et les parutions de MusicBrainz. Quand plus de 200 fiches locales correspondent, seules les 200 premières par nom sont proposées et un message invite à préciser la recherche.

« Suivre le marché » cherche un métier par son intitulé ou une appellation, sur la France entière, une région ou un département. Chaque métier trouvé s’affiche comme son baromètre ; « Mes baromètres » reprend ceux que vous suivez, 50 au plus. Leur source est France Travail.

**Pas à pas**

1. Ouvrez « S’abonner », puis « Gérer l’actualité ».
2. Choisissez la vignette d’un thème pour voir et ranger ses sources.
3. Choisissez « Entités du cinéma et des séries », saisissez un nom, puis « Suivre » sur le bon résultat ; « Options » choisit les types, le territoire, les fonctions d’une personne ou les formats d’un artiste.
4. Choisissez « Suivre le marché », saisissez un métier et un territoire, puis « Suivre » sur son baromètre.

![Page « Gérer l’actualité » : présentation, vignettes des thèmes « Développement » et « Sécurité » avec leur nombre de sources, boutons « Entités du cinéma et des séries » et « Suivre le marché », puis recherche d’entités.](../../argos-ui/src/assets/guide/gerer-actualite.webp)

*« Gérer l’actualité » : thèmes des sources web, cinéma et séries, marché du travail.*

## Gérer ma veille

*Menu « S’abonner »*

Le catalogue des sujets, en vignettes, trois par ligne au plus, avec un onglet par catégorie. Chaque vignette donne l’icône du sujet, son nom, une phrase, le nombre d’éléments des 30 derniers jours et, à partir de 5 personnes, le nombre de personnes qui le suivent. Suivre un sujet alimente « Ma veille », et « Actualités » avec les articles de ses sources éditoriales.

« Suivi » signale un sujet suivi ; il devient « Ne plus suivre » quand vous le survolez ou que le clavier l’atteint. « Inclus » signale un sujet que l’abonnement de votre équipe couvre déjà : il n’a pas de bouton.

**Pas à pas**

1. Ouvrez « S’abonner », puis « Gérer ma veille ».
2. Choisissez un onglet de catégorie ; les flèches du clavier passent d’un onglet à l’autre.
3. Filtrez par « Rechercher un sujet » ou cochez « Suivis » pour ne garder que vos sujets.
4. Choisissez « Suivre » sur une vignette : le sujet rejoint vos abonnements et son profil de veille s’active.

![Page « Gérer ma veille » : onglet « Développement » et vignettes de sujets, trois par ligne.](../../argos-ui/src/assets/guide/gerer-veille.webp)

*« Gérer ma veille » : le catalogue des sujets.*

## Mes abonnements

*Menu « S’abonner »*

La liste de vos abonnements, avec leurs critères et leur état : actif ou suspendu. Un abonnement à un sujet que le catalogue ne contient plus est signalé : il est conservé, mais ne retient plus aucun élément. Un abonnement personnel est rattaché à un profil et paraît avec lui ; si ce profil n’est plus actif, l’abonnement est conservé et signalé « Masqué », sans alerte ni résumé, jusqu’à sa réactivation. Un abonnement d’équipe s’affiche sans action.

**Pas à pas**

1. Ouvrez « S’abonner », puis « Mes abonnements ».
2. Choisissez un autre profil dans la liste « Profil » d’un abonnement : il est rattaché aussitôt à ce profil.
3. Choisissez « Suspendre » pour arrêter les notifications en gardant les critères, « Réactiver » pour les reprendre.
4. Choisissez « Supprimer », puis confirmez dans la page : la suppression est définitive.
5. Pour suivre un nouveau sujet, passez par « Gérer ma veille ».

![Page « Mes abonnements » : un abonnement personnel fictif avec son état, la liste « Profil » qui le rattache et les boutons « Suspendre » et « Supprimer ».](../../argos-ui/src/assets/guide/abonnements.webp)

*« Mes abonnements ».*

## Sources

*Menu « S’abonner »*

Les sources web que vous voyez, les vôtres et celles de vos espaces, avec leur portée, leur état (active ou en erreur) et leur thème. Le thème d’une source se choisit parmi les thèmes existants, ou se crée sous un nouveau nom : « Actualités » regroupe alors ses articles. « Sans thème » est réservé aux sources non rangées ; « Emploi », réservé aux baromètres, est refusé. Dans un espace, seul un administrateur range ses sources.

Une source ajoutée se range d’elle-même : dans le sujet du catalogue dont elle est une source éditoriale, sinon dans la catégorie que son flux déclare. Un tel thème porte la mention « Thème automatique », un thème rangé à la main « Thème choisi ». Une source déjà présente sans thème est rangée de la même façon, une seule fois, au plus tard à sa collecte suivante. Un thème que vous enregistrez, même sans le changer, ou que vous retirez n’est jamais recalculé.

**Pas à pas**

1. Ouvrez « S’abonner », puis « Sources », ou la vignette d’un thème dans « Gérer l’actualité ».
2. Dans le champ « Thème » d’une source, choisissez un thème proposé ou saisissez un nouveau nom, puis « Enregistrer ».
3. Videz le champ et enregistrez pour retirer la source de son thème.
4. « Toutes les sources » retire la restriction à un thème.

![Page « Sources » : explication du thème d’une source, puis chaque source web avec sa portée, son état (active ou en erreur), la provenance de son thème (automatique ou choisi) et le champ pour le changer.](../../argos-ui/src/assets/guide/sources.webp)

*« Sources » : portée, état, thème de chaque source web et provenance du thème.*

## Inventaire

Ce qu’utilise un projet : inventaire de référence, dépôts et dernier import de chacun, composants inventoriés, et composants écartés faute d’identifiant de paquet.

« Radar des espaces » ouvre, pour chacun de vos espaces, ses échéances, ses dettes de version, son référentiel des standards et les suggestions en attente.

**Pas à pas**

1. Ouvrez « Inventaire », puis un projet.
2. Selon vos droits : créez un projet, rattachez ou détachez un dépôt.
3. Importez un inventaire (SBOM CycloneDX ou manifestes de dépendances), relancez l’import et suivez l’activité.

![Page « Inventaire d’un projet » : choix du projet fictif « Inventaire E2E », inventaire de référence importé d’une SBOM, puis tableau des composants inventoriés.](../../argos-ui/src/assets/guide/inventaire.webp)

*« Inventaire ».*

## Alertes

*Application desktop seulement*

Les alertes reçues par ce poste ; le menu indique entre parenthèses le nombre d’alertes ouvertes. Une alerte donne les projets concernés, les sources et, le cas échéant, un résumé marqué comme produit par l’IA, à vérifier sur les sources. Sous chaque signal : l’état de traitement des impacts et leur historique.

**Pas à pas**

1. Choisissez une notification du poste, ou ouvrez « Alertes » dans la barre de navigation.
2. Changez l’état de traitement d’un impact quand vos droits le permettent.
3. Après une déconnexion, le clic sur une notification mène à la connexion.

![Page « Alertes » : liste des alertes du poste.](../../argos-ui/src/assets/guide/alertes.webp)

*« Alertes », propre à l’application desktop.*

## ARGOS en bref

*Menu « À propos »*

Un encadré donne l’état de la connexion au serveur (« Connecté » ou « Hors ligne »), la version du serveur et de l’API et, dans l’application desktop, la version installée. Suit la présentation d’ARGOS et sa licence. La page se lit sans être connecté.

**Pas à pas**

1. Ouvrez « À propos », puis « ARGOS en bref ».
2. Hors ligne, choisissez « Réessayer » après avoir vérifié votre connexion réseau.
3. « Tester une notification » vérifie que votre appareil affiche les notifications.

![Page « ARGOS en bref » : encadré de l’état et des versions, puis présentation d’ARGOS.](../../argos-ui/src/assets/guide/argos-en-bref.webp)

*« ARGOS en bref ».*

## Guide utilisateur

*Menu « À propos »*

Ce guide : une rubrique par page, avec son menu, ses actions et une capture. Il se lit sans être connecté, et dans l’application desktop même sans accès au serveur.

**Pas à pas**

1. Ouvrez « À propos », puis « Guide utilisateur ».
2. Choisissez une rubrique dans le sommaire ; « Retour au sommaire » y ramène.

![Page « Guide utilisateur » : sommaire des rubriques.](../../argos-ui/src/assets/guide/guide.webp)

*« Guide utilisateur ».*

## Profils

*Menu « Paramètres »*

Vos profils de veille : ils décident de ce qu’ARGOS surveille pour vous, sans changer vos droits. Le choix est enregistré sur le serveur. Quand le profil artiste est actif, la page propose aussi vos disciplines et territoires suivis, puis les opportunités rapprochées ; ARGOS ne se prononce pas sur votre éligibilité.

**Pas à pas**

1. Ouvrez l’icône de paramétrage, à droite de la barre, puis « Profils ».
2. Choisissez un profil pour l’activer ou le désactiver : chaque choix est enregistré aussitôt ; un profil au moins reste actif. Désactiver un profil arrête aussi les alertes et les résumés de ses abonnements personnels, conservés jusqu’à sa réactivation. Avec plusieurs profils actifs, la liste des profils de la barre choisit celui qui s’affiche.

![Page « Profils » : choix des profils de veille.](../../argos-ui/src/assets/guide/profils.webp)

*« Profils ».*

## Mise en page

*Menu « Paramètres »*

La présentation de votre veille, avec un aperçu sur des données d’exemple : classique, journal, fantaisie ou gazette. La présentation change, jamais le contenu ; le choix vaut pour le portail web comme pour l’application desktop.

Le thème, « Système », « Clair » ou « Sombre », se choisit sur la même page ou par le bouton de thème de la barre, à gauche de l’icône de paramétrage. « Système » suit le réglage clair ou sombre du poste. Le nom du bouton dit le thème appliqué ; Entrée ou Espace l’ouvre, Échap le referme. Le thème est enregistré sur votre compte, pour le portail web comme pour l’application desktop.

**Pas à pas**

1. Ouvrez l’icône de paramétrage, puis « Mise en page ».
2. Choisissez une présentation : l’aperçu la montre aussitôt, et elle est enregistrée.
3. Choisissez un thème dans la même page, ou par le bouton de thème de la barre : il s’applique aussitôt, sans rechargement.

![Page « Mise en page » : choix entre quatre mises en page, choix du thème « Système », « Clair » ou « Sombre », puis aperçu sur des données d’exemple.](../../argos-ui/src/assets/guide/mise-en-page.webp)

*« Mise en page ».*

## Espaces

*Menu « Paramètres »*

Vos espaces, votre rôle dans chacun et les invitations que vous avez reçues ; leur nombre s’affiche à côté de « Espaces » dans le menu. Un espace réunit des membres autour de projets, d’un radar et d’abonnements d’équipe. Un lecteur consulte, un contributeur traite aussi les impacts, un administrateur gère en plus les membres, les projets et les réglages.

La page d’un espace montre ses membres et les rappels de son radar. Son administrateur y change les rôles, retire un membre, émet et révoque les invitations, règle les rappels et renomme l’espace. ARGOS n’envoie aucun e-mail d’invitation : prévenez vous-même la personne. Un membre de l’espace ne s’invite pas ; une adresse ne reçoit qu’une invitation à la fois par espace, et un espace en garde 50 en attente au plus : révoquez-en une pour la remplacer.

« Réglementaire » rassemble les textes du Journal officiel qui touchent les domaines de l’espace. L’administrateur crée les domaines, leurs règles et leurs experts. Un expert relit chaque fiche, la corrige, puis la valide ou la rejette ; les autres membres ne voient que les fiches validées et le calendrier des entrées en vigueur. Une fiche informe : elle ne constitue pas un avis juridique.

Les fiches paraissent à partir de la collecte suivante : un domaine ou une règle ne s’applique pas aux textes déjà collectés. Les experts d’un texte et les membres dont le profil « Expert métier » est actif reçoivent des rappels avant son entrée en vigueur, aux jours que l’administrateur règle ; le lien du rappel ouvre la fiche.

**Pas à pas**

1. Ouvrez l’icône de paramétrage, puis « Espaces ».
2. Pour accepter une invitation, choisissez « Rejoindre » ; pour créer un espace, saisissez son nom puis « Créer l’espace » : vous en êtes l’administrateur.
3. Choisissez un espace, puis « Membres », « Invitations », « Radar » ou « Réglementaire ». Baisser votre propre rôle demande une confirmation : vous ne pourrez plus gérer l’espace.
4. Pour suivre des textes officiels, créez un domaine dans « Réglementaire », ajoutez ses règles (par exemple un mot-clé du titre), puis désignez ses experts.
5. Pour relire une fiche, ouvrez-la, enregistrez votre correction, puis choisissez « Valider la fiche » ou « Rejeter la fiche » : la décision est définitive.
6. Après la validation, un expert fait avancer le suivi : « sans impact » ou « impact produit », puis « spécifié » et « livré ». Associez une demande GitHub ou GitLab avant de passer à « spécifié ».
7. Pour partir, choisissez « Quitter l’espace », puis confirmez. Le seul administrateur d’un espace nomme d’abord un autre administrateur.

![Page « Espaces » : liste des espaces avec le rôle de la personne, puis création d’un espace.](../../argos-ui/src/assets/guide/espaces.webp)

*« Espaces ».*

## Poste

*Menu « Paramètres » · Application desktop seulement*

Les réglages de ce poste : notifications et démarrage avec la session (indisponible sous Linux). Fermer la fenêtre ne quitte pas ARGOS : l’application reste dans la zone de notification pour recevoir les alertes.

**Pas à pas**

1. Ouvrez l’icône de paramétrage, puis « Poste ».
2. Activez ou coupez les notifications et le démarrage avec la session.
3. Pour quitter ARGOS, choisissez « Quitter ARGOS » dans le menu de la zone de notification.

![Page « Réglages du poste » ouverte sur le portail web : elle indique que ces réglages n’existent que dans l’application desktop.](../../argos-ui/src/assets/guide/poste.webp)

*« Poste » sur le portail web ; ses réglages sont dans l’application desktop.*

## Sources officielles

*Menu « Paramètres » · Administrateur de la plateforme seulement*

L’état des sources communes à tous les espaces : les avis de sécurité et le Journal officiel. Chaque source indique sa dernière réussite, son dernier échec et sa dernière erreur.

« Avis écartés » liste les avis que la source a envoyés et qu’ARGOS n’a pas pu lire, avec leur motif ; « Événements » liste ses pannes et ses rétablissements.

**Pas à pas**

1. Ouvrez l’icône de paramétrage, puis « Sources officielles ».
2. Pour une source d’avis, choisissez « Relancer la synchronisation » : elle se poursuit sur le serveur. Choisissez « Actualiser l’état des sources d’avis » pour voir son résultat.
3. Pour le Journal officiel, choisissez « Rejouer » à côté d’un jour non collecté, ou saisissez un jour de l’année écoulée puis « Rejouer ce jour ». Le résultat s’affiche quand la collecte est finie ; si elle dure plus de deux minutes, elle se poursuit sur le serveur : choisissez plus tard « Actualiser l’état du Journal officiel ».

![Page « Sources officielles » : état des sources d’avis de sécurité, puis du Journal officiel.](../../argos-ui/src/assets/guide/sources-officielles.webp)

*« Sources officielles », réservée à l’administrateur de la plateforme.*

## Intégrité

*Menu « Paramètres » · Administrateur de la plateforme seulement*

Contrôle que chaque impact a un avis, un projet, un composant tant qu’il est actif, une méthode et une provenance. Le contrôle s’exécute à l’ouverture de la page.

**Pas à pas**

1. Ouvrez l’icône de paramétrage, puis « Intégrité ».
2. Choisissez « Relancer le contrôle » pour le refaire.

![Page « Intégrité » : résultat du contrôle des impacts.](../../argos-ui/src/assets/guide/integrite.webp)

*« Intégrité », réservée à l’administrateur de la plateforme.*

## Quand une page ne se charge pas

Sur le portail web, si le serveur est mis à jour pendant que la page reste ouverte, ou si le réseau est coupé, une page peut laisser place au message « Cette page n’a pas pu se charger : ARGOS a peut-être été mis à jour. Après rechargement, vous devrez vous reconnecter. », avec un bouton « Recharger ». ARGOS ne recharge jamais la page de lui-même.

Recharger ferme votre session, que l’application ne garde qu’en mémoire. Tant que vous ne rechargez pas, une page déjà chargée, comme « Ma veille », s’ouvre par la barre et votre session reste ouverte.

**Pas à pas**

1. Vérifiez que le réseau répond : un rechargement sans réseau n’affiche plus ARGOS.
2. Choisissez « Recharger » : ARGOS se recharge à jour. « ARGOS en bref » et ce guide s’ouvrent directement ; pour les autres pages, l’écran « Connexion » s’affiche.
3. Sur cet écran, choisissez le bouton « Se connecter », et non le lien de la barre : la page demandée s’ouvre.
