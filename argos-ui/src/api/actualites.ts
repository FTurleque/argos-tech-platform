// Page « Actualités » (PRF-20) : `GET /api/v1/me/actualites` et `GET /api/v1/me/actualites/themes` par le point d'appel
// commun `appelerApi`. Aucune règle métier ici (arc42 §5.1) : la visibilité, le dédoublonnage, le thème et le tri sont
// ceux du serveur. Titre, extrait et lien viennent des sources : données externes, rendues comme texte.
import { appelerApi } from './client'
import type { FaitsElementVeille } from './veille'

/** Taille de page de la page « Actualités », dans les bornes du serveur (ADR-0040). */
export const TAILLE_PAGE_ACTUALITES = 20

/** Contenu cité d'une source, marqué non fiable (schéma `ContenuExterne`). */
export interface ContenuExterne {
  texte: string | null
  nature: string | null
  fiable: boolean
}

/** Source qui a cité une actualité (schéma `Citation`). */
export interface CitationActualite {
  sourceId: string
  libelle: string | null
  portee: string | null
  lien: string | null
}

/** Actualité d'une source web, restituée une seule fois avec toutes ses sources visibles (schéma `ActualiteAffichee`). */
export interface ActualiteWeb {
  id: string
  type: string
  titre: string | null
  lien: string | null
  publieLe: string | null
  recuLe: string | null
  contenu: ContenuExterne | null
  sources: CitationActualite[]
  /** Faits de la source (PRF-11) : l'extrait seulement ; absents d'un serveur antérieur. */
  faits?: FaitsElementVeille | null
}

/** Page des actualités de l'appelant (schéma `PageActualiteVue`), au format des listes paginées (ADR-0040). */
export interface PageActualites {
  items: ActualiteWeb[]
  /** Numéro de page, à partir de 0. */
  page: number
  /** Taille de page appliquée par le serveur. */
  size: number
  /** Nombre total d'actualités du thème demandé, ou de toutes. */
  total: number
}

/** Thème non vide et nombre de ses actualités visibles (schéma `ThemeActualites`). */
export interface ThemeActualitesLu {
  theme: string
  total: number
}

/** Page d'actualités ; `theme` nul : toutes les actualités. */
export function lireActualites(page: number, theme: string | null, signal?: AbortSignal): Promise<PageActualites> {
  const parametres = new URLSearchParams({ page: String(page), size: String(TAILLE_PAGE_ACTUALITES) })
  if (theme !== null) parametres.set('theme', theme)
  return appelerApi<PageActualites>(`/api/v1/me/actualites?${parametres}`, { signal })
}

/** Thèmes non vides, pour le sous-menu « Actualités ». */
export function lireThemesActualites(signal?: AbortSignal): Promise<ThemeActualitesLu[]> {
  return appelerApi<ThemeActualitesLu[]>('/api/v1/me/actualites/themes', { signal })
}
