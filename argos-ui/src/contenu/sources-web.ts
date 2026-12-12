// Présentation de la page « Sources » (WEB-08) : libellés des portées et des états, thème saisi envoyé au serveur et
// messages d'échec. Module pur, sans import à l'exécution hors statuts : testé directement par `node --test`. Le serveur
// reste seul juge de la validité du thème et des droits de rangement.
import {
  STATUT_INTERDIT,
  STATUT_INTROUVABLE,
  STATUT_NON_AUTHENTIFIE,
  STATUT_REQUETE_INVALIDE,
  STATUT_TROP_DE_DEMANDES,
} from '../api/statuts-http.ts'
import type { SourceWebLue } from '../api/sources-web.ts'

const PORTEES: Readonly<Record<string, string>> = { PERSONNELLE: 'Personnelle', ESPACE: 'Espace' }
const ETATS: Readonly<Record<string, string>> = { ACTIVE: 'Active', EN_ERREUR: 'En erreur' }

/** Libellé de la portée d'une source ; la valeur du serveur telle quelle si elle est inconnue. */
export function libellePortee(portee: string): string {
  return PORTEES[portee] ?? portee
}

/** Libellé de l'état d'une source ; la valeur du serveur telle quelle si elle est inconnue. */
export function libelleEtatSource(etat: string): string {
  return ETATS[etat] ?? etat
}

/** Nom affiché d'une source : son libellé, à défaut son adresse. */
export function nomSource(source: SourceWebLue): string {
  const libelle = source.libelle?.trim()
  return libelle || source.adresse
}

/**
 * Provenance du thème d'une source (WEB-11) : attribué par la règle automatique du serveur, ou choisi à la main ; `null` sans
 * thème, ou si le serveur, antérieur à la règle, ne la donne pas.
 */
export function provenanceTheme(source: Pick<SourceWebLue, 'theme' | 'themeAutomatique'>): string | null {
  if (!source.theme || source.themeAutomatique === undefined) return null
  return source.themeAutomatique ? 'Thème automatique' : 'Thème choisi'
}

/** Thème envoyé pour une saisie : la saisie sans blancs de bord, ou `null` (retrait du thème) si elle est vide. */
export function themeSaisi(saisie: string): string | null {
  const theme = saisie.trim()
  return theme === '' ? null : theme
}

/** Remplace la source de même identifiant par sa version relue. */
export function remplacerSource(sources: readonly SourceWebLue[], modifiee: SourceWebLue): SourceWebLue[] {
  return sources.map((source) => (source.id === modifiee.id ? modifiee : source))
}

/** Phrase annoncée après un rangement. */
export function annonceRangement(source: SourceWebLue): string {
  if (!source.theme) return `${nomSource(source)} : sans thème.`
  const provenance = provenanceTheme(source)
  const precision = provenance ? ` (${provenance.toLowerCase()})` : ''
  return `${nomSource(source)} : rangée dans « ${source.theme} »${precision}.`
}

/** Message d'un échec de lecture ou de rangement : le refus métier du serveur tel quel, les autres statuts traduits. */
export function messageErreurSources(status: number | undefined, message: string): string {
  if (status === undefined) return message
  if (status === STATUT_NON_AUTHENTIFIE) return 'Connectez-vous pour gérer vos sources.'
  if (status === STATUT_REQUETE_INVALIDE) return message
  if (status === STATUT_INTERDIT) return 'Accès refusé : vos droits ne permettent pas cette opération.'
  if (status === STATUT_INTROUVABLE) return 'Cette source n’existe plus ou n’est pas visible : la liste est relue.'
  if (status === STATUT_TROP_DE_DEMANDES) return 'Trop de demandes en peu de temps : réessayez dans quelques instants.'
  return `Le serveur a répondu ${status}.`
}

/** Thème de sources et nombre de sources rangées dedans (SUJ-13-S3). */
export interface ThemeDeSources {
  readonly theme: string
  readonly sources: number
}

/** Thèmes rangés des sources, chacun avec son nombre de sources, par ordre alphabétique ; les sources sans thème n'en forment aucun. */
export function themesDesSources(sources: readonly SourceWebLue[]): ThemeDeSources[] {
  const nombres = new Map<string, number>()
  for (const source of sources) {
    if (source.theme) nombres.set(source.theme, (nombres.get(source.theme) ?? 0) + 1)
  }
  return [...nombres.entries()]
    .map(([theme, nombre]) => ({ theme, sources: nombre }))
    .sort((premier, second) => premier.theme.localeCompare(second.theme, 'fr'))
}

/** Phrase du nombre de sources d'un thème. */
export function nombreDeSources(nombre: number): string {
  return `${nombre.toLocaleString('fr-FR')} ${nombre > 1 ? 'sources' : 'source'}`
}

/** Sources d'un thème, ou toutes quand le thème est `null`. */
export function sourcesDuTheme(sources: readonly SourceWebLue[], theme: string | null): SourceWebLue[] {
  return theme === null ? [...sources] : sources.filter((source) => source.theme === theme)
}
