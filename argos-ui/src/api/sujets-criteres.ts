// Requête du catalogue des sujets (SUJ-02) : critères de la page « Gérer ma veille » et chemin de `GET /api/v1/sujets`.
// Module pur, sans import : testé directement par `node --test`.

/** Taille de page de la page « Gérer ma veille » : quatre lignes de trois vignettes, dans les bornes du serveur (ARCH-0059). */
export const TAILLE_PAGE_SUJETS = 12

/** Nombre de sujets proposés par la page « Recherche » dans sa section « Sujets à suivre » (RCH-08). */
export const TAILLE_SUJETS_RECHERCHE = 6

/** Ce que l'utilisateur a choisi dans la page : catégorie, texte cherché, filtre « Suivis » et page. */
export interface CriteresSujets {
  readonly categorie: string
  readonly texte: string
  readonly suivis: boolean
  /** Numéro de page, à partir de 0. */
  readonly page: number
  /** Taille de la page ; celle de « Gérer ma veille » par défaut. */
  readonly taille?: number
}

/** Chemin et requête du catalogue : le texte vide et le filtre « Suivis » éteint ne sont pas envoyés. */
export function requeteSujets(criteres: CriteresSujets): string {
  const parametres = new URLSearchParams({ categorie: criteres.categorie })
  const texte = criteres.texte.trim()
  if (texte !== '') parametres.set('q', texte)
  if (criteres.suivis) parametres.set('suivis', 'true')
  parametres.set('page', String(criteres.page))
  parametres.set('size', String(criteres.taille ?? TAILLE_PAGE_SUJETS))
  return `/api/v1/sujets?${parametres}`
}
