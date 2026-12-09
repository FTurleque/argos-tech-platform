// Requête du catalogue des sujets (SUJ-02) : critères de la page « Découvrir » et chemin de `GET /api/v1/sujets`.
// Module pur, sans import : testé directement par `node --test`.

/** Taille de page de la page « Découvrir » : six lignes de deux vignettes, dans les bornes du serveur (ADR-0040). */
export const TAILLE_PAGE_SUJETS = 12

/** Ce que l'utilisateur a choisi dans la page : catégorie, texte cherché, filtre « Suivis » et page. */
export interface CriteresSujets {
  readonly categorie: string
  readonly texte: string
  readonly suivis: boolean
  /** Numéro de page, à partir de 0. */
  readonly page: number
}

/** Chemin et requête du catalogue : le texte vide et le filtre « Suivis » éteint ne sont pas envoyés. */
export function requeteSujets(criteres: CriteresSujets): string {
  const parametres = new URLSearchParams({ categorie: criteres.categorie })
  const texte = criteres.texte.trim()
  if (texte !== '') parametres.set('q', texte)
  if (criteres.suivis) parametres.set('suivis', 'true')
  parametres.set('page', String(criteres.page))
  parametres.set('size', String(TAILLE_PAGE_SUJETS))
  return `/api/v1/sujets?${parametres}`
}
