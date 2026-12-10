// Guide d'utilisation (APR-02), livré avec l'IHM : une rubrique par page de la navigation principale, dans l'ordre du
// menu, avec le sous-menu qui la contient (« Suivre » ou les paramètres). Texte seul, sans ressource extérieure ni mise
// en forme à interpréter. tests/vues/a-propos-desktop.spec.ts exige les mêmes pages que la navigation.

/** Public auquel une entrée de menu est réservée. */
export type Reserve = 'DESKTOP' | 'ADMINISTRATEUR'

export interface RubriqueGuide {
  /** Libellé de l'entrée de navigation. */
  readonly menu: string
  readonly adresse: string
  /** Libellé du sous-menu qui contient l'entrée, `null` pour une entrée de premier niveau. */
  readonly sousMenu: string | null
  readonly reserve: Reserve | null
  readonly paragraphes: readonly string[]
}

export const LIBELLES_RESERVE: Readonly<Record<Reserve, string>> = {
  DESKTOP: 'Application desktop seulement',
  ADMINISTRATEUR: 'Administrateur de la plateforme seulement',
}

export const INTRODUCTION_GUIDE =
  'Toutes les pages sauf « À propos » demandent une connexion (« Se connecter »). Elle se fait auprès du fournisseur ' +
  'd’identité : ARGOS ne vous demande jamais votre mot de passe lui-même. Les menus « Actualités » et « Suivre » et ' +
  'l’icône des paramètres s’ouvrent d’un clic ou de la touche Entrée ; Échap les referme. Le menu qui contient la ' +
  'page affichée est souligné.'

export const RUBRIQUES_GUIDE: readonly RubriqueGuide[] = [
  {
    menu: 'Ma veille',
    adresse: '/veille',
    sousMenu: null,
    reserve: null,
    paragraphes: [
      'Ce qui peut demander une action : avis de sécurité, nouvelles versions, correctifs, fins de support et fiches ' +
        'réglementaires. Les éléments de vos profils actifs et de vos abonnements personnels, chacun une seule fois, dans la limite de ' +
        'vos droits. En tête : vos profils actifs et le nombre d’éléments. Le sommaire compte toute la veille par ' +
        'rubrique. Un avis retenu seulement par un abonnement n’a pas de rubrique : il compte dans le total, pas dans ' +
        'le sommaire.',
      'Chaque élément donne son type, sa gravité quand elle est connue, les projets concernés, le geste à faire quand ' +
        'il est connu et sa source. « À savoir » reprend les faits publiés par la source ; « Lire la suite » affiche ' +
        'l’extrait en entier. « Sujets suivis » nomme les sujets pour lesquels l’élément figure : un élément retenu par ' +
        'deux sujets n’apparaît qu’une fois, avec les deux.',
      'Une sortie, un correctif ou une fin de support d’un produit de vos sujets suivis porte pour type sa nature ' +
        '(« Sortie », « Correctif », « Fin de support »), pour titre le produit et sa version, pour date celle de ' +
        'l’échéance, et sa source.',
      '« Contenu de votre veille » choisit les faits seuls, par défaut, ou les faits et un résumé en français produit ' +
        'par l’IA : le résumé paraît sous les faits, avec la mention « produit par l’IA, à vérifier à la source » et la ' +
        'source de l’élément. Tant qu’il n’est pas produit, l’élément montre ses faits et « Résumé non disponible pour ' +
        'le moment » : le résumé paraît à une consultation suivante, jamais en retardant la page.',
      'Quand la source donne une adresse, son nom ouvre la page d’origine dans une nouvelle fenêtre. « Page ' +
        'précédente » et « Page suivante » parcourent la veille.',
    ],
  },
  {
    menu: 'Actualités',
    adresse: '/actualites',
    sousMenu: null,
    reserve: null,
    paragraphes: [
      'Ce qui informe sur les sujets que vous suivez : les articles des sources web, et plus tard les sorties de films ' +
        'et de séries, les parutions musicales et les baromètres de l’emploi. Un élément paraît dans « Ma veille » ou ' +
        'dans « Actualités », jamais dans les deux : un avis de sécurité, une nouvelle version ou une fin de support ' +
        'restent dans « Ma veille », l’article qui en parle est dans « Actualités ».',
      'Le menu « Actualités » propose « Toutes les actualités », puis chaque thème qui compte au moins une actualité, ' +
        'avec son nombre, « Sans thème » pour les actualités des sources sans thème, dès qu’une source a un thème ' +
        'et qu’il y en a au moins une, et « Gérer mes sujets ». Chaque page est lue du plus récent au plus ancien ; chaque ' +
        'actualité porte l’intertitre de sa nature (« Article », « Page modifiée ») et une rubrique « À savoir » : l’extrait de ' +
        'la source, ou la mention que la source ne donne que le titre. Le lien « Lire l’article » ouvre l’article dans une ' +
        'nouvelle fenêtre.',
    ],
  },
  {
    menu: 'Découvrir',
    adresse: '/decouvrir',
    sousMenu: 'Suivre',
    reserve: null,
    paragraphes: [
      'Le catalogue des sujets que vous pouvez suivre, en vignettes, avec un onglet par catégorie (pour l’instant ' +
        '« Développement »). « Rechercher » filtre par mot, « Suivis » ne garde que les sujets que vous suivez ou que ' +
        'votre équipe inclut. Chaque vignette donne l’icône du sujet, son nom, une phrase, le nombre d’éléments des ' +
        '30 derniers jours et, à partir de 5 personnes, le nombre de personnes qui le suivent.',
      '« Suivre » ajoute le sujet à vos abonnements personnels et active le profil de veille qui lui correspond ; ' +
        '« Suivi » signale un sujet suivi, et il devient « Ne plus suivre » quand vous le survolez ou que le clavier ' +
        'l’atteint. Ne plus suivre un sujet garde votre profil actif. « Inclus » signale un sujet que l’abonnement ' +
        'de votre équipe couvre déjà : il n’a pas de bouton.',
      'Le bouton « Entités du cinéma et des séries » ouvre la recherche d’une personne, d’un film, d’une collection, ' +
        'd’une série, d’une société, d’une plateforme, d’un univers (Marvel, Star Wars…), d’un média, d’un artiste ou ' +
        'd’un label : deux caractères au moins, et un type au choix. Chaque résultat porte son type et un indice qui ' +
        'distingue les homonymes. « Suivre » suit l’entité avec les options par défaut (pour le cinéma : actualités, ' +
        'bandes-annonces, sorties, France ; pour un artiste ou un label : actualités et nouvelles parutions) ; ' +
        '« Options » ouvre le choix des types, du territoire, des fonctions d’une personne et, pour un artiste ou un ' +
        'label, des formats d’édition (vinyle, CD, cassette, numérique), des rééditions et des participations. Changer ' +
        'les options d’une entité suivie remplace son suivi. Les éléments paraissent dans « Actualités », thème ' +
        '« Cinéma et séries » ou « Musique » (parutions et articles de la presse musicale). Quand la recherche externe ' +
        'ne répond pas, seules les fiches locales sont proposées, avec la mention. Les données viennent de TMDB, les ' +
        'disponibilités de JustWatch et les parutions de MusicBrainz.',
      'Le bouton « Suivre le marché » ouvre la recherche d’un métier par son intitulé ou par une appellation (deux ' +
        'caractères au moins) et le choix d’un territoire de France : la France entière, une région ou un département. ' +
        'Chaque métier trouvé s’affiche comme le baromètre de ce métier sur le territoire choisi ; « Suivre » l’ajoute à ' +
        'vos abonnements personnels, que ni votre équipe ni ses administrateurs ne voient, et « Ne plus suivre » le ' +
        'retire. La liste « Mes baromètres » reprend ceux que vous suivez ; à partir de 5 personnes, la vignette dit ' +
        'combien le suivent, sinon aucun nombre n’est écrit. Un baromètre dont vous avez suspendu le suivi dans ' +
        '« Abonnements » y reste, avec la mention « Suivi suspendu » : il ne donne rien dans « Actualités », et ' +
        '« Reprendre le suivi » le réactive. Vous suivez au plus 50 baromètres, suspendus compris : au-delà, ne plus en ' +
        'suivre un avant d’en ajouter. Les indicateurs paraissent dans « Actualités », thème « Emploi » ; leur source ' +
        'est France Travail.',
    ],
  },
  {
    menu: 'Abonnements',
    adresse: '/abonnements',
    sousMenu: 'Suivre',
    reserve: null,
    paragraphes: [
      'La liste de vos abonnements, avec leurs critères et leur état : actif ou suspendu. Un abonnement à un sujet ' +
        'que le catalogue ne contient plus est signalé : il est conservé, mais ne retient plus aucun élément ; vous ' +
        'pouvez le supprimer.',
      '« Suspendre » arrête les notifications en gardant les critères, « Réactiver » les reprend. « Supprimer » est ' +
        'définitif et se confirme dans la page. Un abonnement d’équipe s’affiche sans action. Pour suivre un ' +
        'sujet, utilisez « Découvrir ».',
    ],
  },
  {
    menu: 'Sources',
    adresse: '/sources',
    sousMenu: 'Suivre',
    reserve: null,
    paragraphes: [
      'Les sources web que vous voyez, les vôtres et celles de vos espaces, avec leur état : active ou en erreur. ' +
        'Saisissez un thème pour une source et choisissez « Ranger » : « Actualités » propose ce thème dans son menu et ' +
        'regroupe les articles de ses sources. Un thème vide retire la source de son thème ; « Sans thème » est réservé ' +
        'aux sources non rangées. Le thème « Emploi », réservé aux baromètres de l’emploi, est refusé : choisissez un ' +
        'autre nom. Dans un espace, seul un ' +
        'administrateur range ses sources.',
    ],
  },
  {
    menu: 'Recherche',
    adresse: '/recherche',
    sousMenu: 'Suivre',
    reserve: null,
    paragraphes: [
      'Cherche dans votre veille par mots ("expression exacte", or, -exclusion), période, gravité minimale, ' +
        'technologies, type de contenu et projets.',
      '« Enregistrer la recherche » garde les mots et les filtres sous un nom dans « Mes vues », pour les rappeler ou ' +
        'les supprimer. « Effacer les filtres » vide le formulaire.',
    ],
  },
  {
    menu: 'Inventaire',
    adresse: '/inventaire',
    sousMenu: null,
    reserve: null,
    paragraphes: [
      'Ce qu’utilise un projet : inventaire de référence, dépôts et dernier import de chacun, composants inventoriés, ' +
        'et composants écartés faute d’identifiant de paquet.',
      'Selon vos droits : créer un projet, rattacher ou détacher un dépôt, importer un inventaire (SBOM CycloneDX ou ' +
        'manifestes de dépendances), relancer l’import et suivre l’activité du projet.',
      '« Radar des espaces » ouvre, pour chacun de vos espaces, ses échéances, ses dettes de version, son référentiel ' +
        'des standards et les suggestions en attente.',
    ],
  },
  {
    menu: 'Alertes',
    adresse: '/alertes',
    sousMenu: null,
    reserve: 'DESKTOP',
    paragraphes: [
      'Les alertes reçues par ce poste. Un clic sur une notification ouvre l’alerte : projets concernés, sources et, ' +
        'le cas échéant, un résumé marqué comme produit par l’IA, à vérifier sur les sources. Après une déconnexion, ' +
        'ce clic mène à la connexion.',
      'Sous chaque signal : l’état de traitement des impacts, leur historique et les changements d’état que vos droits ' +
        'permettent.',
    ],
  },
  {
    menu: 'Profil',
    adresse: '/profil',
    sousMenu: 'Paramètres',
    reserve: null,
    paragraphes: [
      'Choisissez vos profils de veille : ils décident de ce qu’ARGOS surveille pour vous, sans changer vos droits. ' +
        'Le choix est enregistré sur le serveur.',
      'Quand le profil artiste est actif, la page propose aussi vos disciplines et territoires suivis, puis les ' +
        'opportunités rapprochées avec leur résumé et leur texte officiel. ARGOS ne se prononce pas sur votre ' +
        'éligibilité.',
    ],
  },
  {
    menu: 'Mise en page',
    adresse: '/affichage',
    sousMenu: 'Paramètres',
    reserve: null,
    paragraphes: [
      'Choisissez la présentation de votre veille, avec un aperçu sur des données d’exemple : classique, journal, ' +
        'fantaisie ou gazette. La présentation change, jamais le contenu.',
      'Le choix vaut pour le portail web comme pour l’application desktop.',
    ],
  },
  {
    menu: 'Poste',
    adresse: '/poste',
    sousMenu: 'Paramètres',
    reserve: 'DESKTOP',
    paragraphes: [
      'Les réglages de ce poste : notifications et démarrage avec la session (indisponible sous Linux).',
      'Fermer la fenêtre ne quitte pas ARGOS : l’application reste dans la zone de notification pour recevoir les ' +
        'alertes. Pour la quitter, choisissez « Quitter ARGOS » dans le menu de la zone de notification.',
    ],
  },
  {
    menu: 'Intégrité',
    adresse: '/exploitation/integrite',
    sousMenu: 'Paramètres',
    reserve: 'ADMINISTRATEUR',
    paragraphes: [
      'Contrôle que chaque impact a un avis, un projet, un composant tant qu’il est actif, une méthode et une ' +
        'provenance. Le contrôle s’exécute à l’ouverture et avec « Relancer le contrôle ».',
    ],
  },
  {
    menu: 'À propos',
    adresse: '/a-propos',
    sousMenu: 'Paramètres',
    reserve: null,
    paragraphes: [
      'L’état de la connexion au serveur, les versions installées, ce guide et la présentation d’ARGOS. La page se lit ' +
        'sans être connecté.',
      '« Tester une notification » vérifie que votre appareil affiche les notifications.',
    ],
  },
]
