// Entrées de la navigation principale (AFF-10, PRF-20) : liste construite selon le client (portail web ou desktop),
// le rôle de la personne et les thèmes d'« Actualités » qu'elle voit, puis repère de la page courante. Module pur,
// sans import à l'exécution (un seul import de type) : testé directement par `node --test`. Aucune règle de droits
// ici : « Intégrité » n'est montrée qu'à l'administrateur plateforme que le serveur a désigné, et le serveur refuse
// l'accès à toute autre personne.

import type { ThemeActualitesLu } from '../api/actualites'

/** Lien vers une page. */
export interface LienNavigation {
  readonly libelle: string
  /** Adresse de la page, requête comprise (`#/actualites?theme=Java`). */
  readonly adresse: string
  /** Nombre affiché entre parenthèses après le libellé ; `null` quand l'entrée n'en a pas. */
  readonly compteur: number | null
  /** Faux pour un lien d'action qui mène à la page d'une autre entrée : il ne porte jamais le repère de page. */
  readonly repere: boolean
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

/** Ce dont dépend la liste : le client, le rôle, le compteur d'alertes et les thèmes lus sur le serveur. */
export interface ContexteNavigation {
  readonly desktop: boolean
  readonly adminPlateforme: boolean
  readonly alertesOuvertes: number
  readonly themesActualites: readonly ThemeActualitesLu[]
}

/** Position de la page affichée : chemin et requête de la route. */
export interface PositionNavigation {
  readonly path: string
  readonly query: Readonly<Record<string, unknown>>
}

const PAGE_ACTUALITES = '/actualites'
const PAGE_DECOUVRIR = '/decouvrir'
const PAGE_ABONNEMENTS = '/abonnements'
const PAGE_SOURCES = '/sources'

function lien(libelle: string, adresse: string, compteur: number | null = null, repere = true): LienNavigation {
  return { libelle, adresse, compteur, repere }
}

function groupe(id: string, libelle: string, liens: readonly LienNavigation[], icone = false): GroupeNavigation {
  return { id, libelle, icone, liens }
}

function liensActualites(themes: readonly ThemeActualitesLu[]): LienNavigation[] {
  const parThemes = themes
    .filter((entree) => entree.total > 0)
    .map((entree) => lien(entree.theme, `${PAGE_ACTUALITES}?theme=${encodeURIComponent(entree.theme)}`, entree.total))
  // « Gérer mes sujets » mène à « Découvrir » (AFF-10).
  return [lien('Toutes les actualités', PAGE_ACTUALITES), ...parThemes, lien('Gérer mes sujets', PAGE_DECOUVRIR, null, false)]
}

function liensParametres(contexte: ContexteNavigation): LienNavigation[] {
  return [
    lien('Profil', '/profil'),
    lien('Mise en page', '/affichage'),
    ...(contexte.desktop ? [lien('Poste', '/poste')] : []),
    ...(contexte.adminPlateforme ? [lien('Intégrité', '/exploitation/integrite')] : []),
    lien('À propos', '/a-propos'),
  ]
}

/**
 * Entrées de premier niveau, dans l'ordre de la navigation : Ma veille, Actualités, Suivre (Découvrir, Abonnements,
 * Sources, Recherche), Inventaire, Alertes sur le client desktop, puis l'icône de paramètres (AFF-10).
 */
export function construireNavigation(contexte: ContexteNavigation): EntreeNavigation[] {
  return [
    lien('Ma veille', '/veille'),
    groupe('actualites', 'Actualités', liensActualites(contexte.themesActualites)),
    groupe('suivre', 'Suivre', [
      lien('Découvrir', PAGE_DECOUVRIR),
      lien('Abonnements', PAGE_ABONNEMENTS),
      lien('Sources', PAGE_SOURCES),
      lien('Recherche', '/recherche'),
    ]),
    lien('Inventaire', '/inventaire'),
    ...(contexte.desktop ? [lien('Alertes', '/alertes', contexte.alertesOuvertes > 0 ? contexte.alertesOuvertes : null)] : []),
    groupe('parametres', 'Paramètres', liensParametres(contexte), true),
  ]
}

function separer(adresse: string): { chemin: string; theme: string | null } {
  const [chemin, requete = ''] = adresse.split('?', 2)
  return { chemin, theme: new URLSearchParams(requete).get('theme') }
}

function themeDeLaRoute(position: PositionNavigation): string | null {
  const theme = position.query.theme
  return typeof theme === 'string' ? theme : null
}

/** Vrai quand le lien est la page affichée : même chemin et, pour « Actualités », même thème. */
export function estCourant(entree: LienNavigation, position: PositionNavigation): boolean {
  if (!entree.repere) return false
  const { chemin, theme } = separer(entree.adresse)
  return chemin === position.path && theme === themeDeLaRoute(position)
}

/**
 * Vrai quand la page affichée est la page d'un lien du groupe, quel que soit son thème, ou une page enfant de l'une
 * d'elles (`/recherche/vues/:id`).
 */
export function groupeCourant(entree: GroupeNavigation, position: PositionNavigation): boolean {
  return entree.liens
    .filter((suivant) => suivant.repere)
    .map((suivant) => separer(suivant.adresse).chemin)
    .some((chemin) => position.path === chemin || position.path.startsWith(`${chemin}/`))
}
