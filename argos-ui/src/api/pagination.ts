// Nombre de pages d'une liste paginée (ADR-0040) : une seule règle pour tous les écrans de l'IHM (RP-1).

/**
 * Nombre de pages d'une liste de `total` éléments à `taille` éléments par page : au moins 1, même pour une liste
 * vide. Un écran qui affiche « aucun résultat » le décide sur le total, pas sur le nombre de pages. Une taille
 * nulle, négative ou non numérique compte comme 1 ; un total négatif ou non numérique compte comme 0.
 */
export function nombrePages(total: number, taille: number): number {
  const elements = total > 0 ? total : 0
  return Math.max(1, Math.ceil(elements / (taille >= 1 ? taille : 1)))
}
