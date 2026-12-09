// Présentation d'une actualité de la page « Actualités » : intertitre de sa nature (AFF-06) et faits de sa source
// (PRF-11). Les textes viennent de sources externes : ils restent du texte, rendu échappé par les composants.
import type { ActualiteWeb } from '../api/actualites'
import type { FaitsElement } from '../mises-en-page/modele'

const NATURES: Readonly<Record<string, string>> = {
  ARTICLE: 'Article',
  SORTIE: 'Sortie',
  DISPONIBILITE: 'Disponibilité',
  BANDE_ANNONCE: 'Bande-annonce',
  PARUTION: 'Parution',
  CHANGEMENT_PAGE: 'Page modifiée',
}

/** Sections du thème « Cinéma et séries », dans l'ordre de la page (rubriques du profil culture, PRF-16). */
export const SECTIONS_CINEMA: readonly { code: string; titre: string }[] = [
  { code: 'ACTUALITES', titre: 'Actualités' },
  { code: 'SORTIES', titre: 'Sorties' },
  { code: 'DISPONIBILITES', titre: 'Disponibilités' },
]

/** Mentions que les données de TMDB et de JustWatch imposent, en texte (ENT-10). */
export const ATTRIBUTIONS_CINEMA =
  'Ce produit utilise l’API de TMDB mais n’est ni approuvé ni certifié par TMDB. Les disponibilités sont fournies par JustWatch.'

/** Sections du thème « Musique » : les articles de la presse musicale, puis les parutions (rubriques du profil culture, ENT-18). */
export const SECTIONS_MUSIQUE: readonly { code: string; titre: string }[] = [
  { code: 'ACTUALITES', titre: 'Actualités' },
  { code: 'PARUTIONS', titre: 'Parutions' },
]

/** Mention de MusicBrainz, en texte : ses données de base sont sous licence CC0 (ENT-18, question F-Q53). */
export const ATTRIBUTIONS_MUSIQUE =
  'Les parutions viennent de MusicBrainz, dont les données de base sont sous licence CC0. Les articles sont rapportés par les médias cités.'

/** Motifs d'un élément en une phrase : les entités suivies qui le retiennent. */
export function motifsActualite(actualite: ActualiteWeb): string {
  return (actualite.motifs ?? []).map((motif) => motif.libelle).join(' ; ')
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
