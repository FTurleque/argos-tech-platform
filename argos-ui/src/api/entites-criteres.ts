// Requête de la recherche d'entités (ENT-02) : critères de la page « Gérer l’actualité » et chemin de `GET /api/v1/entites`.
// Module pur, sans import : testé directement par `node --test`.

/** Taille de page de la recherche d'entités : quatre lignes de trois vignettes, dans les bornes du serveur (ARCH-0059). */
export const TAILLE_PAGE_ENTITES = 12

/** Longueur minimale du texte cherché, comme le serveur (ENT-02). */
export const TEXTE_MIN_ENTITES = 2

/** Ce que l'utilisateur a choisi : texte cherché, type d'entité (vide pour tous) et page. */
export interface CriteresEntites {
  readonly texte: string
  readonly type: string
  /** Numéro de page, à partir de 0. */
  readonly page: number
}

/** Vrai quand le texte, rogné, compte assez de caractères pour interroger le serveur. */
export function texteRecherchable(texte: string): boolean {
  return texte.trim().length >= TEXTE_MIN_ENTITES
}

/** Chemin et requête de la recherche : un type vide n'est pas envoyé. */
export function requeteEntites(criteres: CriteresEntites): string {
  const parametres = new URLSearchParams({ q: criteres.texte.trim() })
  if (criteres.type !== '') parametres.set('type', criteres.type)
  parametres.set('page', String(criteres.page))
  parametres.set('size', String(TAILLE_PAGE_ENTITES))
  return `/api/v1/entites?${parametres}`
}
