// Fabriques des tests de « Actualités » : adresse de lecture, élément d'actualité d'une source web et page reçue.

/** Lecture des actualités de l'appelant. */
export const CHEMIN = '/api/v1/me/actualites'

/** Article d'une source web ; `extra` remplace ou ajoute des champs. */
export function actualite(rang: number, extra: Record<string, unknown> = {}) {
  return {
    id: `00000000-0000-0000-0000-${String(rang).padStart(12, '0')}`,
    type: 'ARTICLE',
    titre: `Article ${rang}`,
    lien: `https://exemple.test/article-${rang}`,
    publieLe: '2026-11-20T10:00:00Z',
    recuLe: '2026-11-20T11:00:00Z',
    contenu: { texte: `Extrait ${rang}`, nature: 'CITATION_EXTERNE', fiable: false },
    faits: { extrait: `Extrait ${rang}`, paquets: [], autresPaquets: 0, action: null },
    sources: [{ sourceId: 'source-1', libelle: 'Blog Java', portee: 'PERSONNELLE', lien: `https://exemple.test/article-${rang}` }],
    ...extra,
  }
}

/** Page reçue, au format ARCH-0059. */
export function page(items: unknown[], total = items.length, numero = 0) {
  return { corps: { items, page: numero, size: 20, total } }
}
