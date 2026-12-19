// Requêtes de « Suivre le marché » (EMP-02, EMP-03) : critères de la recherche de métiers et de la lecture des baromètres suivis,
// chemins de `GET /api/v1/emploi/metiers` et `GET /api/v1/emploi/barometres`.
// Module pur, sans import : testé directement par `node --test`.

/** Taille de page de la recherche de métiers : quatre lignes de trois vignettes, dans les bornes du serveur (ARCH-0059). */
export const TAILLE_PAGE_METIERS = 12

/** Taille de page de la lecture des baromètres suivis : la plus large que le serveur accepte (1 à 200). */
export const TAILLE_LECTURE_BAROMETRES = 200

/** Longueur minimale du texte cherché, comme le serveur (EMP-02). */
export const TEXTE_MIN_METIERS = 2

/** Longueur maximale du texte cherché, comme le serveur (EMP-02). */
export const TEXTE_MAX_METIERS = 100

/** Ce que l'utilisateur a choisi : texte cherché et page. */
export interface CriteresMetiers {
  readonly texte: string
  /** Numéro de page, à partir de 0. */
  readonly page: number
}

/** Vrai quand le texte, rogné, compte assez de caractères, et pas trop, pour interroger le serveur. */
export function texteRecherchable(texte: string): boolean {
  const longueur = texte.trim().length
  return longueur >= TEXTE_MIN_METIERS && longueur <= TEXTE_MAX_METIERS
}

/** Chemin et requête de la recherche de métiers par intitulé ou appellation. */
export function requeteMetiers(criteres: CriteresMetiers): string {
  const parametres = new URLSearchParams({ q: criteres.texte.trim() })
  parametres.set('page', String(criteres.page))
  parametres.set('size', String(TAILLE_PAGE_METIERS))
  return `/api/v1/emploi/metiers?${parametres}`
}

/** Chemin et requête d'une page des baromètres que l'appelant suit. */
export function requeteBarometres(page: number): string {
  return `/api/v1/emploi/barometres?page=${page}&size=${TAILLE_LECTURE_BAROMETRES}`
}
