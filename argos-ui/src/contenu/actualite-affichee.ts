// Présentation d'une actualité de la page « Actualités » : intertitre de sa nature (AFF-06) et faits de sa source
// (PRF-11). Les textes viennent de sources externes : ils restent du texte, rendu échappé par les composants.
import type { ActualiteWeb } from '../api/actualites'
import type { FaitsElement } from '../mises-en-page/modele'

const NATURES: Readonly<Record<string, string>> = {
  ARTICLE: 'Article',
  CHANGEMENT_PAGE: 'Page modifiée',
}

/** Précision donnée quand la source ne fournit aucun texte : aucun extrait n'est fabriqué (PRF-11-S3). */
export const SOURCE_SANS_TEXTE = 'La source ne donne que le titre.'

/** Intertitre de la nature d'une actualité ; une nature inconnue s'appelle « Actualité ». */
export function natureActualite(type: string): string {
  return Object.hasOwn(NATURES, type) ? NATURES[type] : 'Actualité'
}

/**
 * Faits de la source d'une actualité, en rubrique « À savoir » : l'extrait borné par le serveur, ou la précision que la
 * source ne donne que le titre. Un serveur antérieur n'envoie pas les faits : le texte cité en tient lieu.
 */
export function faitsActualite(actualite: ActualiteWeb): FaitsElement {
  const texteSource = actualite.faits ? actualite.faits.extrait : actualite.contenu?.texte
  const extrait = texteSource?.trim() || null
  return { extrait, paquets: [], precision: extrait === null ? SOURCE_SANS_TEXTE : null }
}
