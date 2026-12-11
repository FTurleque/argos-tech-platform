// Guide utilisateur (APR-02), livré avec l'IHM : une rubrique par page de la navigation, dans l'ordre de la barre, avec
// le menu qui la contient, son rôle, ses actions pas à pas et une capture légendée. Texte seul, sans mise en forme à
// interpréter. Chaque capture est une image WebP de `src/assets/guide/`, produite par `e2e/captures/guide.spec.ts`
// sur le jeu de démonstration des tests de bout en bout (données fictives seulement). tests/guide.test.mjs exige une
// capture par rubrique et une rubrique par capture ; tests/vues/a-propos-desktop.spec.ts exige les mêmes pages que la
// navigation.

/** Public auquel une entrée de menu est réservée. */
export type Reserve = 'DESKTOP' | 'ADMINISTRATEUR'

/** Capture d'écran d'une rubrique. */
export interface CaptureGuide {
  /** Nom du fichier WebP dans `src/assets/guide/`. */
  readonly fichier: string
  /** Texte alternatif : ce que montre l'image. */
  readonly alternative: string
  /** Légende affichée sous l'image. */
  readonly legende: string
}

export interface RubriqueGuide {
  /** Identifiant de l'ancre de la rubrique. */
  readonly id: string
  /** Libellé de l'entrée de navigation. */
  readonly menu: string
  readonly adresse: string
  /** Libellé du menu qui contient l'entrée, `null` pour une entrée de premier niveau. */
  readonly sousMenu: string | null
  readonly reserve: Reserve | null
  /** Rôle de la page et ce qu'elle montre. */
  readonly paragraphes: readonly string[]
  /** Actions pas à pas. */
  readonly etapes: readonly string[]
  readonly capture: CaptureGuide
}

export const LIBELLES_RESERVE: Readonly<Record<Reserve, string>> = {
  DESKTOP: 'Application desktop seulement',
  ADMINISTRATEUR: 'Administrateur de la plateforme seulement',
}

export const INTRODUCTION_GUIDE: readonly string[] = [
  'Toutes les pages sauf « ARGOS en bref » et ce guide demandent une connexion (« Se connecter »). Elle se fait auprès ' +
    'du fournisseur d’identité : ARGOS ne vous demande jamais votre mot de passe lui-même.',
  'La barre de navigation reste en haut de la fenêtre pendant le défilement. Les menus « S’abonner » et « À propos » et ' +
    'l’icône de paramétrage, à droite, s’ouvrent d’un clic ou de la touche Entrée ; Tab parcourt leurs liens, Échap ' +
    'les referme. Le menu qui contient la page affichée est souligné.',
]

/** Rubrique « S'abonner » : la répartition entre « Ma veille » et « Actualités » (APR-02-S3). */
export const REPARTITION_GUIDE: readonly string[] = [
  '« S’abonner » regroupe tout ce qui règle le contenu de « Ma veille » et d’« Actualités ». « Ma veille » reçoit ce ' +
    'qui peut demander une action : avis de sécurité, nouvelles versions, correctifs, fins de support et fiches ' +
    'réglementaires. « Actualités » reçoit ce qui informe : les articles des sources web, les sorties de films et de ' +
    'séries, les parutions musicales et les baromètres de l’emploi.',
  'Un élément paraît dans l’une des deux pages, jamais dans les deux : l’avis de sécurité reste dans « Ma veille », ' +
    'l’article qui en parle est dans « Actualités ».',
  '« Gérer ma veille » règle « Ma veille » : on y suit les sujets du catalogue, dont le suivi apporte aussi les ' +
    'articles de leurs sources éditoriales dans « Actualités ». « Gérer l’actualité » règle « Actualités » seule : ' +
    'thèmes des sources web, cinéma et séries, musique, emploi. « Mes abonnements » liste tout ce que vous suivez, ' +
    '« Sources » range vos sources web par thème et « Recherche » retrouve un sujet ou un élément.',
]

export const RUBRIQUES_GUIDE: readonly RubriqueGuide[] = [
  {
    id: 'guide-ma-veille',
    menu: 'Ma veille',
    adresse: '/veille',
    sousMenu: null,
    reserve: null,
    paragraphes: [
      'Ce qui peut demander une action : avis de sécurité, nouvelles versions, correctifs, fins de support et fiches ' +
        'réglementaires, venus de vos profils actifs et de vos abonnements personnels, chacun une seule fois, dans la ' +
        'limite de vos droits. En tête : vos profils actifs et le nombre d’éléments ; le sommaire compte la veille par ' +
        'rubrique. Les éléments se rangent sur trois colonnes au plus, du plus récent au plus ancien, chacun sous la ' +
        'colonne la plus courte.',
      'Chaque élément donne son type, sa gravité quand elle est connue, les projets concernés, le geste à faire quand ' +
        'il est connu et sa source. « À savoir » reprend les faits publiés par la source. « Sujets suivis » nomme les ' +
        'sujets pour lesquels l’élément figure : un élément retenu par deux sujets n’apparaît qu’une fois.',
      'Avec le contenu « faits et résumé », un résumé en français produit par l’IA paraît sous les faits, avec la ' +
        'mention « produit par l’IA, à vérifier à la source ». Tant qu’il n’est pas produit, l’élément affiche « Résumé ' +
        'non disponible pour le moment ».',
    ],
    etapes: [
      'Ouvrez « Ma veille » dans la barre de navigation.',
      'Choisissez « Contenu de votre veille » : faits seuls, ou faits et résumé.',
      'Dépliez un extrait trop long par « Lire la suite » ; les éléments placés dessous se décalent.',
      'Ouvrez la page d’origine par le nom de la source : elle s’ouvre dans une nouvelle fenêtre.',
      'Parcourez la veille par « Page précédente » et « Page suivante ».',
    ],
    capture: {
      fichier: 'ma-veille.webp',
      alternative: 'Page « Ma veille » : profils actifs et choix de présentation, en-tête du fil, sommaire des rubriques, puis avis de sécurité et fiches réglementaires fictifs sur deux colonnes.',
      legende: '« Ma veille » en mise en page classique, sur le jeu de démonstration.',
    },
  },
  {
    id: 'guide-actualites',
    menu: 'Actualités',
    adresse: '/actualites',
    sousMenu: null,
    reserve: null,
    paragraphes: [
      'Ce qui informe sur ce que vous suivez : articles des sources web, sorties de films et de séries, parutions ' +
        'musicales, baromètres de l’emploi. Les actualités se lisent du plus récent au plus ancien, sur trois colonnes ' +
        'au plus ; une actualité reçue par plusieurs sources n’y paraît qu’une fois.',
      'Le filtre en tête de page propose « Tous », puis chaque thème qui compte au moins une actualité, avec son ' +
        'nombre, et « Sans thème » pour les sources non rangées. Chaque actualité porte sa nature (« Article », « Page ' +
        'modifiée ») et une rubrique « À savoir » ; « Lire l’article » ouvre l’article dans une nouvelle fenêtre. Le thème ' +
        '« Cinéma et séries » range ses éléments en trois sections, « Musique » en deux, « Emploi » en une, avec la ' +
        'mention de leurs sources.',
    ],
    etapes: [
      'Ouvrez « Actualités » dans la barre de navigation.',
      'Choisissez un thème dans le filtre : la page n’affiche plus que ses actualités ; « Tous » les affiche toutes.',
      'Gardez un thème en favori : son adresse le rouvre directement.',
      'Sans actualité, suivez le lien vers « Gérer l’actualité » pour choisir quoi suivre.',
    ],
    capture: {
      fichier: 'actualites.webp',
      alternative: 'Page « Actualités » d’un compte qui ne suit encore aucune source : filtre réduit à « Tous » et invitation à ouvrir « Gérer l’actualité ».',
      legende: '« Actualités », filtre « Tous », avant tout suivi.',
    },
  },
  {
    id: 'guide-recherche',
    menu: 'Recherche',
    adresse: '/recherche',
    sousMenu: 'S’abonner',
    reserve: null,
    paragraphes: [
      'Un seul champ cherche à la fois les sujets du catalogue et les éléments de votre veille. La section « Sujets à ' +
        'suivre » vient d’abord, avec le bouton de suivi de chaque sujet, puis la section « Éléments de veille », la ' +
        'plus pertinente en premier. Chaque section annonce son nombre de résultats ; une section vide le dit sans ' +
        'masquer l’autre.',
      'Les filtres des éléments : période, gravité minimale, technologies, type de contenu et projets. Les mots ' +
        'acceptent une "expression exacte", or et -exclusion.',
    ],
    etapes: [
      'Saisissez vos mots dans « Mots recherchés », puis choisissez « Rechercher ».',
      'Choisissez « Suivre » sur un sujet trouvé : il devient « Suivi » sans relancer la recherche.',
      'Affinez les éléments par les filtres, puis relancez.',
      'Choisissez « Enregistrer la recherche » pour garder mots et filtres sous un nom dans « Mes vues » ; rappelez-la ' +
        'ou supprimez-la depuis cette liste.',
      '« Effacer les filtres » vide le formulaire.',
    ],
    capture: {
      fichier: 'recherche.webp',
      alternative: 'Page « Recherche » : champ de recherche, section « Sujets à suivre » puis section « Éléments de veille ».',
      legende: '« Recherche » : sujets à suivre et éléments de veille d’un même champ.',
    },
  },
  {
    id: 'guide-gerer-actualite',
    menu: 'Gérer l’actualité',
    adresse: '/abonner/actualite',
    sousMenu: 'S’abonner',
    reserve: null,
    paragraphes: [
      'Ce qui n’alimente qu’« Actualités ». D’abord une vignette par thème de vos sources web, avec son nombre de ' +
        'sources : elle mène à « Sources », restreinte à ce thème. Puis deux familles, ouvertes par leur bouton.',
      '« Entités du cinéma et des séries » cherche une personne, un film, une collection, une série, une société, une ' +
        'plateforme, un univers, un média, un artiste ou un label : deux caractères au moins, et un type au choix. ' +
        'Chaque résultat porte son type et un indice qui distingue les homonymes. Les données viennent de TMDB, les ' +
        'disponibilités de JustWatch et les parutions de MusicBrainz.',
      '« Suivre le marché » cherche un métier par son intitulé ou une appellation, sur la France entière, une région ' +
        'ou un département. Chaque métier trouvé s’affiche comme son baromètre ; « Mes baromètres » reprend ceux que ' +
        'vous suivez, 50 au plus. Leur source est France Travail.',
    ],
    etapes: [
      'Ouvrez « S’abonner », puis « Gérer l’actualité ».',
      'Choisissez la vignette d’un thème pour voir et ranger ses sources.',
      'Choisissez « Entités du cinéma et des séries », saisissez un nom, puis « Suivre » sur le bon résultat ; ' +
        '« Options » choisit les types, le territoire, les fonctions d’une personne ou les formats d’un artiste.',
      'Choisissez « Suivre le marché », saisissez un métier et un territoire, puis « Suivre » sur son baromètre.',
    ],
    capture: {
      fichier: 'gerer-actualite.webp',
      alternative: 'Page « Gérer l’actualité » : présentation, section « Thèmes de vos sources web » encore vide, boutons « Entités du cinéma et des séries » et « Suivre le marché », puis recherche d’entités.',
      legende: '« Gérer l’actualité » : thèmes des sources web, cinéma et séries, marché du travail.',
    },
  },
  {
    id: 'guide-gerer-veille',
    menu: 'Gérer ma veille',
    adresse: '/abonner/veille',
    sousMenu: 'S’abonner',
    reserve: null,
    paragraphes: [
      'Le catalogue des sujets, en vignettes, trois par ligne au plus, avec un onglet par catégorie. Chaque vignette ' +
        'donne l’icône du sujet, son nom, une phrase, le nombre d’éléments des 30 derniers jours et, à partir de ' +
        '5 personnes, le nombre de personnes qui le suivent. Suivre un sujet alimente « Ma veille », et « Actualités » ' +
        'avec les articles de ses sources éditoriales.',
      '« Suivi » signale un sujet suivi ; il devient « Ne plus suivre » quand vous le survolez ou que le clavier ' +
        'l’atteint. « Inclus » signale un sujet que l’abonnement de votre équipe couvre déjà : il n’a pas de bouton.',
    ],
    etapes: [
      'Ouvrez « S’abonner », puis « Gérer ma veille ».',
      'Choisissez un onglet de catégorie ; les flèches du clavier passent d’un onglet à l’autre.',
      'Filtrez par « Rechercher un sujet » ou cochez « Suivis » pour ne garder que vos sujets.',
      'Choisissez « Suivre » sur une vignette : le sujet rejoint vos abonnements et son profil de veille s’active.',
    ],
    capture: {
      fichier: 'gerer-veille.webp',
      alternative: 'Page « Gérer ma veille » : onglet « Développement » et vignettes de sujets, trois par ligne.',
      legende: '« Gérer ma veille » : le catalogue des sujets.',
    },
  },
  {
    id: 'guide-abonnements',
    menu: 'Mes abonnements',
    adresse: '/abonnements',
    sousMenu: 'S’abonner',
    reserve: null,
    paragraphes: [
      'La liste de vos abonnements, avec leurs critères et leur état : actif ou suspendu. Un abonnement à un sujet que ' +
        'le catalogue ne contient plus est signalé : il est conservé, mais ne retient plus aucun élément. Un abonnement ' +
        'd’équipe s’affiche sans action.',
    ],
    etapes: [
      'Ouvrez « S’abonner », puis « Mes abonnements ».',
      'Choisissez « Suspendre » pour arrêter les notifications en gardant les critères, « Réactiver » pour les reprendre.',
      'Choisissez « Supprimer », puis confirmez dans la page : la suppression est définitive.',
      'Pour suivre un nouveau sujet, passez par « Gérer ma veille ».',
    ],
    capture: {
      fichier: 'abonnements.webp',
      alternative: 'Page « Mes abonnements » : liste d’abonnements fictifs avec leur état et leurs actions.',
      legende: '« Mes abonnements ».',
    },
  },
  {
    id: 'guide-sources',
    menu: 'Sources',
    adresse: '/sources',
    sousMenu: 'S’abonner',
    reserve: null,
    paragraphes: [
      'Les sources web que vous voyez, les vôtres et celles de vos espaces, avec leur portée, leur état (active ou en ' +
        'erreur) et leur thème. Le thème d’une source se choisit parmi les thèmes existants, ou se crée sous un nouveau ' +
        'nom : « Actualités » regroupe alors ses articles. « Sans thème » est réservé aux sources non rangées ; ' +
        '« Emploi », réservé aux baromètres, est refusé. Dans un espace, seul un administrateur range ses sources.',
    ],
    etapes: [
      'Ouvrez « S’abonner », puis « Sources », ou la vignette d’un thème dans « Gérer l’actualité ».',
      'Dans le champ « Thème » d’une source, choisissez un thème proposé ou saisissez un nouveau nom, puis « Enregistrer ».',
      'Videz le champ et enregistrez pour retirer la source de son thème.',
      '« Toutes les sources » retire la restriction à un thème.',
    ],
    capture: {
      fichier: 'sources.webp',
      alternative: 'Page « Sources » d’un compte sans source web visible : explication du thème d’une source.',
      legende: '« Sources », avant toute source web visible.',
    },
  },
  {
    id: 'guide-inventaire',
    menu: 'Inventaire',
    adresse: '/inventaire',
    sousMenu: null,
    reserve: null,
    paragraphes: [
      'Ce qu’utilise un projet : inventaire de référence, dépôts et dernier import de chacun, composants inventoriés, ' +
        'et composants écartés faute d’identifiant de paquet.',
      '« Radar des espaces » ouvre, pour chacun de vos espaces, ses échéances, ses dettes de version, son référentiel ' +
        'des standards et les suggestions en attente.',
    ],
    etapes: [
      'Ouvrez « Inventaire », puis un projet.',
      'Selon vos droits : créez un projet, rattachez ou détachez un dépôt.',
      'Importez un inventaire (SBOM CycloneDX ou manifestes de dépendances), relancez l’import et suivez l’activité.',
    ],
    capture: {
      fichier: 'inventaire.webp',
      alternative: 'Page « Inventaire d’un projet » : choix du projet fictif « Inventaire E2E », inventaire de référence importé d’une SBOM, puis tableau des composants inventoriés.',
      legende: '« Inventaire ».',
    },
  },
  {
    id: 'guide-alertes',
    menu: 'Alertes',
    adresse: '/alertes',
    sousMenu: null,
    reserve: 'DESKTOP',
    paragraphes: [
      'Les alertes reçues par ce poste ; le menu indique entre parenthèses le nombre d’alertes ouvertes. Une alerte ' +
        'donne les projets concernés, les sources et, le cas échéant, un résumé marqué comme produit par l’IA, à ' +
        'vérifier sur les sources. Sous chaque signal : l’état de traitement des impacts et leur historique.',
    ],
    etapes: [
      'Choisissez une notification du poste, ou ouvrez « Alertes » dans la barre de navigation.',
      'Changez l’état de traitement d’un impact quand vos droits le permettent.',
      'Après une déconnexion, le clic sur une notification mène à la connexion.',
    ],
    capture: {
      fichier: 'alertes.webp',
      alternative: 'Page « Alertes » : liste des alertes du poste.',
      legende: '« Alertes », propre à l’application desktop.',
    },
  },
  {
    id: 'guide-argos-en-bref',
    menu: 'ARGOS en bref',
    adresse: '/a-propos',
    sousMenu: 'À propos',
    reserve: null,
    paragraphes: [
      'Un encadré donne l’état de la connexion au serveur (« Connecté » ou « Hors ligne »), la version du serveur et ' +
        'de l’API et, dans l’application desktop, la version installée. Suit la présentation d’ARGOS et sa licence. La ' +
        'page se lit sans être connecté.',
    ],
    etapes: [
      'Ouvrez « À propos », puis « ARGOS en bref ».',
      'Hors ligne, choisissez « Réessayer » après avoir vérifié votre connexion réseau.',
      '« Tester une notification » vérifie que votre appareil affiche les notifications.',
    ],
    capture: {
      fichier: 'argos-en-bref.webp',
      alternative: 'Page « ARGOS en bref » : encadré de l’état et des versions, puis présentation d’ARGOS.',
      legende: '« ARGOS en bref ».',
    },
  },
  {
    id: 'guide-guide',
    menu: 'Guide utilisateur',
    adresse: '/a-propos/guide',
    sousMenu: 'À propos',
    reserve: null,
    paragraphes: [
      'Ce guide : une rubrique par page, avec son menu, ses actions et une capture. Il se lit sans être connecté, et ' +
        'dans l’application desktop même sans accès au serveur.',
    ],
    etapes: [
      'Ouvrez « À propos », puis « Guide utilisateur ».',
      'Choisissez une rubrique dans le sommaire ; « Retour au sommaire » y ramène.',
    ],
    capture: {
      fichier: 'guide.webp',
      alternative: 'Page « Guide utilisateur » : sommaire des rubriques.',
      legende: '« Guide utilisateur ».',
    },
  },
  {
    id: 'guide-profils',
    menu: 'Profils',
    adresse: '/profil',
    sousMenu: 'Paramètres',
    reserve: null,
    paragraphes: [
      'Vos profils de veille : ils décident de ce qu’ARGOS surveille pour vous, sans changer vos droits. Le choix est ' +
        'enregistré sur le serveur. Quand le profil artiste est actif, la page propose aussi vos disciplines et ' +
        'territoires suivis, puis les opportunités rapprochées ; ARGOS ne se prononce pas sur votre éligibilité.',
    ],
    etapes: [
      'Ouvrez l’icône de paramétrage, à droite de la barre, puis « Profils ».',
      'Choisissez un profil pour l’activer ou le désactiver : chaque choix est enregistré aussitôt ; un profil au moins ' +
        'reste actif.',
    ],
    capture: {
      fichier: 'profils.webp',
      alternative: 'Page « Profils » : choix des profils de veille.',
      legende: '« Profils ».',
    },
  },
  {
    id: 'guide-mise-en-page',
    menu: 'Mise en page',
    adresse: '/affichage',
    sousMenu: 'Paramètres',
    reserve: null,
    paragraphes: [
      'La présentation de votre veille, avec un aperçu sur des données d’exemple : classique, journal, fantaisie ou ' +
        'gazette. La présentation change, jamais le contenu ; le choix vaut pour le portail web comme pour ' +
        'l’application desktop.',
    ],
    etapes: [
      'Ouvrez l’icône de paramétrage, puis « Mise en page ».',
      'Choisissez une présentation : l’aperçu la montre aussitôt, et elle est enregistrée.',
    ],
    capture: {
      fichier: 'mise-en-page.webp',
      alternative: 'Page « Mise en page » : choix de la présentation et aperçu.',
      legende: '« Mise en page ».',
    },
  },
  {
    id: 'guide-poste',
    menu: 'Poste',
    adresse: '/poste',
    sousMenu: 'Paramètres',
    reserve: 'DESKTOP',
    paragraphes: [
      'Les réglages de ce poste : notifications et démarrage avec la session (indisponible sous Linux). Fermer la ' +
        'fenêtre ne quitte pas ARGOS : l’application reste dans la zone de notification pour recevoir les alertes.',
    ],
    etapes: [
      'Ouvrez l’icône de paramétrage, puis « Poste ».',
      'Activez ou coupez les notifications et le démarrage avec la session.',
      'Pour quitter ARGOS, choisissez « Quitter ARGOS » dans le menu de la zone de notification.',
    ],
    capture: {
      fichier: 'poste.webp',
      alternative: 'Page « Réglages du poste » ouverte sur le portail web : elle indique que ces réglages n’existent que dans l’application desktop.',
      legende: '« Poste » sur le portail web ; ses réglages sont dans l’application desktop.',
    },
  },
  {
    id: 'guide-integrite',
    menu: 'Intégrité',
    adresse: '/exploitation/integrite',
    sousMenu: 'Paramètres',
    reserve: 'ADMINISTRATEUR',
    paragraphes: [
      'Contrôle que chaque impact a un avis, un projet, un composant tant qu’il est actif, une méthode et une ' +
        'provenance. Le contrôle s’exécute à l’ouverture de la page.',
    ],
    etapes: ['Ouvrez l’icône de paramétrage, puis « Intégrité ».', 'Choisissez « Relancer le contrôle » pour le refaire.'],
    capture: {
      fichier: 'integrite.webp',
      alternative: 'Page « Intégrité » : résultat du contrôle des impacts.',
      legende: '« Intégrité », réservée à l’administrateur de la plateforme.',
    },
  },
]
