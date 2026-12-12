// Entrées de la navigation principale (AFF-10) : liste construite selon le client (portail web ou desktop) et le rôle
// de la personne, puis repère de la page courante. Les entrées principales se rangent à gauche de la barre ; l'icône
// de paramétrage, à droite, précède le nom de la personne et « Se déconnecter ». Module pur, sans import : testé
// directement par `node --test`. Aucune règle de droits ici : « Intégrité » n'est montrée qu'à l'administrateur
// plateforme que le serveur a désigné, et le serveur refuse l'accès à toute autre personne.

/** Lien vers une page. */
export interface LienNavigation {
  readonly libelle: string
  /** Adresse de la page, requête comprise (`#/actualites?theme=Java`). */
  readonly adresse: string
  /** Nombre affiché entre parenthèses après le libellé ; `null` quand l'entrée n'en a pas. */
  readonly compteur: number | null
}

/** Entrée de premier niveau qui ouvre une liste de liens. */
export interface GroupeNavigation {
  readonly id: string
  readonly libelle: string
  /** Vrai : l'entrée est une icône, son libellé est son nom accessible. */
  readonly icone: boolean
  readonly liens: readonly LienNavigation[]
}

/** Entrée de premier niveau : un lien, ou un groupe qui ouvre une liste de liens. */
export type EntreeNavigation = (LienNavigation & { readonly liens?: undefined }) | (GroupeNavigation & { readonly adresse?: undefined })

/** Ce dont dépend la liste : le client, le rôle, les compteurs d'alertes et d'invitations. */
export interface ContexteNavigation {
  readonly desktop: boolean
  readonly adminPlateforme: boolean
  readonly alertesOuvertes: number
  /** Invitations à rejoindre un espace, reçues et en attente. */
  readonly invitationsRecues: number
}

/** Barre de navigation : entrées principales à gauche, icône de paramétrage à droite. */
export interface Navigation {
  readonly principales: readonly EntreeNavigation[]
  readonly parametres: GroupeNavigation
}

/** Position de la page affichée : chemin et requête de la route. */
export interface PositionNavigation {
  readonly path: string
  readonly query: Readonly<Record<string, unknown>>
}

/** Adresses des pages de « S'abonner » et d'« À propos » (design, DC-1). */
export const ADRESSES = {
  gererVeille: '/abonner/veille',
  gererActualite: '/abonner/actualite',
  argosEnBref: '/a-propos',
  guide: '/a-propos/guide',
} as const

function lien(libelle: string, adresse: string, compteur: number | null = null): LienNavigation {
  return { libelle, adresse, compteur }
}

/** Nombre affiché : rien à zéro. */
function compteurPositif(nombre: number): number | null {
  return nombre > 0 ? nombre : null
}

function groupe(id: string, libelle: string, liens: readonly LienNavigation[], icone = false): GroupeNavigation {
  return { id, libelle, icone, liens }
}

function liensParametres(contexte: ContexteNavigation): LienNavigation[] {
  return [
    lien('Profils', '/profil'),
    lien('Mise en page', '/affichage'),
    lien('Espaces', '/espaces', compteurPositif(contexte.invitationsRecues)),
    ...(contexte.desktop ? [lien('Poste', '/poste')] : []),
    ...(contexte.adminPlateforme
      ? [lien('Sources officielles', '/exploitation/sources'), lien('Intégrité', '/exploitation/integrite')]
      : []),
  ]
}

/**
 * Entrées de la barre, dans l'ordre : Ma veille, Actualités, S'abonner (Recherche, Gérer l'actualité, Gérer ma veille,
 * Mes abonnements, Sources), Inventaire, Alertes sur le client desktop, À propos (ARGOS en bref, Guide utilisateur),
 * puis, à droite, l'icône de paramétrage (AFF-10).
 */
export function construireNavigation(contexte: ContexteNavigation): Navigation {
  return {
    principales: [
      lien('Ma veille', '/veille'),
      lien('Actualités', '/actualites'),
      groupe('abonner', 'S’abonner', [
        lien('Recherche', '/recherche'),
        lien('Gérer l’actualité', ADRESSES.gererActualite),
        lien('Gérer ma veille', ADRESSES.gererVeille),
        lien('Mes abonnements', '/abonnements'),
        lien('Sources', '/sources'),
      ]),
      lien('Inventaire', '/inventaire'),
      ...(contexte.desktop ? [lien('Alertes', '/alertes', compteurPositif(contexte.alertesOuvertes))] : []),
      groupe('a-propos', 'À propos', [lien('ARGOS en bref', ADRESSES.argosEnBref), lien('Guide utilisateur', ADRESSES.guide)]),
    ],
    parametres: groupe('parametres', 'Paramètres', liensParametres(contexte), true),
  }
}

function cheminDe(adresse: string): string {
  return adresse.split('?', 2)[0]
}

/** Vrai quand le lien est la page affichée : même chemin, quelle que soit la requête (`?theme=`). */
export function estCourant(entree: LienNavigation, position: PositionNavigation): boolean {
  return cheminDe(entree.adresse) === position.path
}

/**
 * Vrai quand la page affichée est la page d'un lien du groupe ou une page enfant de l'une d'elles
 * (`/recherche/vues/:id`).
 */
export function groupeCourant(entree: GroupeNavigation, position: PositionNavigation): boolean {
  return entree.liens.some((suivant) => {
    const chemin = cheminDe(suivant.adresse)
    return position.path === chemin || position.path.startsWith(`${chemin}/`)
  })
}
