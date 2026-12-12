// Nombre de personnes qui suivent un sujet, une entité ou un baromètre. Module pur, sans import : testé par `node --test`.

/**
 * Phrase du nombre de personnes : le serveur ne le restitue qu'à partir de 5 (SUJ-06, ENT-11, EMP-07), et pour les entités
 * d'un univers ou d'un média seulement. Absent, aucune phrase, jamais « 0 ».
 */
export function phraseSuiveurs(comptes: number | undefined): string | null {
  return comptes === undefined ? null : `${comptes.toLocaleString('fr-FR')} personnes suivent`
}
