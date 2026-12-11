// Présentation d'une actualité de la page « Actualités » : intertitre de sa nature (AFF-06) et faits de sa source
// (PRF-11). Les textes viennent de sources externes : ils restent du texte, rendu échappé par les composants.
import type { ActualiteWeb, ValeurMarche } from '../api/actualites'
import type { FaitsElement } from '../mises-en-page/modele'

const NATURES: Readonly<Record<string, string>> = {
  ARTICLE: 'Article',
  SORTIE: 'Sortie',
  DISPONIBILITE: 'Disponibilité',
  BANDE_ANNONCE: 'Bande-annonce',
  PARUTION: 'Parution',
  CHANGEMENT_PAGE: 'Page modifiée',
  BAROMETRE: 'Baromètre',
}

/** Sections du thème « Cinéma et séries », dans l'ordre de la page (rubriques du profil culture, PRF-16). */
export const SECTIONS_CINEMA: readonly { code: string; titre: string }[] = [
  { code: 'ACTUALITES', titre: 'Actualités' },
  { code: 'SORTIES', titre: 'Sorties' },
  { code: 'DISPONIBILITES', titre: 'Disponibilités' },
]

/** Mentions que les données de TMDB et de JustWatch imposent ; le logo de TMDB (`LogoTmdb.vue`) les précède à l'écran (ENT-10). */
export const ATTRIBUTIONS_CINEMA =
  'Ce produit utilise l’API de TMDB mais n’est ni approuvé ni certifié par TMDB. Les disponibilités sont fournies par JustWatch.'

/** Attributions des données venues de TMDB : les siennes et les disponibilités de JustWatch qu'elle relaie (ENT-06, ENT-10). */
const ATTRIBUTIONS_TMDB: ReadonlySet<string> = new Set(['TMDB', 'JustWatch'])

/** Vrai quand un élément au moins porte une donnée de TMDB : la page doit alors montrer sa mention et son logo (ENT-10). */
export function porteDonneesTmdb(actualites: readonly { attribution?: string | null }[]): boolean {
  return actualites.some((actualite) => ATTRIBUTIONS_TMDB.has(actualite.attribution ?? ''))
}

/** Sections du thème « Musique » : les articles de la presse musicale, puis les parutions (rubriques du profil culture, ENT-18). */
export const SECTIONS_MUSIQUE: readonly { code: string; titre: string }[] = [
  { code: 'ACTUALITES', titre: 'Actualités' },
  { code: 'PARUTIONS', titre: 'Parutions' },
]

/** Mention de MusicBrainz, en texte : ses données de base sont sous licence CC0 (ENT-18, question F-Q53). */
export const ATTRIBUTIONS_MUSIQUE =
  'Les parutions viennent de MusicBrainz, dont les données de base sont sous licence CC0. Les articles sont rapportés par les médias cités.'

/** Section unique du thème « Emploi » : les baromètres suivis (EMP-06). */
export const SECTIONS_EMPLOI: readonly { code: string; titre: string }[] = [{ code: 'MARCHE', titre: 'Marché du travail' }]

/** Source d'un baromètre, à défaut de l'attribution du serveur. */
const SOURCE_BAROMETRE = 'France Travail'

/** Phrase d'un baromètre sans donnée publiée pour son territoire : aucun chiffre n'est fabriqué. */
export const MARCHE_SANS_DONNEE = 'Aucune donnée publiée pour ce territoire.'

/** Valeur d'un indicateur à défaut de nombre et de texte. */
const VALEUR_NON_PUBLIEE = 'non publiée'

/**
 * Motifs d'un élément en une phrase : les entités suivies qui le retiennent. Un baromètre n'en porte pas : son titre
 * nomme déjà le métier et le territoire.
 */
export function motifsActualite(actualite: ActualiteWeb): string {
  if (actualite.marche) return ''
  return (actualite.motifs ?? []).map((motif) => motif.libelle).join(' ; ')
}

/** Mention de source d'un baromètre, par exemple « Source : France Travail ». */
export function sourceBarometre(actualite: ActualiteWeb): string {
  return `Source : ${actualite.attribution || SOURCE_BAROMETRE}`
}

/** Valeur publiée : le nombre en notation française, ou le texte ; l'unité d'un salaire suit, entre parenthèses. */
export function valeurMarche(valeur: ValeurMarche): string {
  const chiffre = typeof valeur.nombre === 'number' ? valeur.nombre.toLocaleString('fr-FR') : valeur.texte?.trim() || VALEUR_NON_PUBLIEE
  return valeur.uniteLibelle ? `${chiffre} (${valeur.uniteLibelle})` : chiffre
}

/** Période précédente d'un indicateur, par exemple « période précédente : 2024 : 2 300 (euros par mois) ». */
export function precedenteMarche(valeur: ValeurMarche): string {
  return `période précédente : ${valeur.periode} : ${valeurMarche(valeur)}`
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
