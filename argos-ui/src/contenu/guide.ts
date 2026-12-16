// Guide utilisateur (APR-02), livré avec l'IHM : une rubrique par page de la navigation, dans l'ordre de la barre, avec
// le menu qui la contient, son rôle, ses actions pas à pas et une capture légendée ; les rubriques qui ne décrivent pas
// une page (« S'abonner », échec de chargement d'une page) sont ici. Le texte des rubriques est une
// donnée, `guide-rubriques.json`, décrite par `RubriqueGuide` : texte seul, sans mise en forme à interpréter. Chaque
// capture est une image WebP de `src/assets/guide/`, produite par `e2e/captures/guide.spec.ts` sur le jeu de
// démonstration des tests de bout en bout (données fictives seulement). tests/guide.test.mjs exige une capture par
// rubrique, une rubrique par capture et des champs conformes à `RubriqueGuide` ; tests/vues/a-propos-desktop.spec.ts
// exige les mêmes pages que la navigation.

import rubriques from './guide-rubriques.json' with { type: 'json' }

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

/** Rubrique du message que la vue affiche à la place d'une page dont le fichier ne se charge pas (`App.vue`). */
export const CHARGEMENT_GUIDE: { readonly paragraphes: readonly string[]; readonly etapes: readonly string[] } = {
  paragraphes: [
    'Sur le portail web, si le serveur est mis à jour pendant que la page reste ouverte, ou si le réseau est coupé, une ' +
      'page peut laisser place au message « Cette page n’a pas pu se charger : ARGOS a peut-être été mis à jour. Après ' +
      'rechargement, vous devrez vous reconnecter. », avec un bouton « Recharger ». ARGOS ne recharge jamais la page de ' +
      'lui-même.',
    'Recharger ferme votre session, que l’application ne garde qu’en mémoire. Tant que vous ne rechargez pas, une page ' +
      'déjà chargée, comme « Ma veille », s’ouvre par la barre et votre session reste ouverte.',
  ],
  etapes: [
    'Vérifiez que le réseau répond : un rechargement sans réseau n’affiche plus ARGOS.',
    'Choisissez « Recharger » : ARGOS se recharge à jour. « ARGOS en bref » et ce guide s’ouvrent directement ; pour les ' +
      'autres pages, l’écran « Connexion » s’affiche.',
    'Sur cet écran, choisissez le bouton « Se connecter », et non le lien de la barre : la page demandée s’ouvre.',
  ],
}

/** Rubriques du guide, dans l'ordre de la barre de navigation. */
export const RUBRIQUES_GUIDE: readonly RubriqueGuide[] = rubriques as readonly RubriqueGuide[]
