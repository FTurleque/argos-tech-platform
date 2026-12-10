// Synthèse « N éléments » affichée au-dessus d'une liste : une seule règle d'accord pour les écrans de recherche.

/**
 * « 1 entité », « 1 234 entités » : nombre au format français suivi du nom accordé. Chaîne vide pour un total nul,
 * la liste vide ayant son propre message.
 */
export function syntheseListe(total: number, singulier: string, pluriel: string): string {
  if (total === 0) return ''
  const nom = total > 1 ? pluriel : singulier
  return `${total.toLocaleString('fr-FR')} ${nom}`
}
