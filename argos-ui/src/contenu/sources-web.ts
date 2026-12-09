// Présentation de la page « Sources » (WEB-08) : libellés des portées et des états, thème saisi envoyé au serveur et
// messages d'échec. Module pur, sans import à l'exécution hors statuts : testé directement par `node --test`. Le serveur
// reste seul juge de la validité du thème et des droits de rangement.
import {
  STATUT_INTERDIT,
  STATUT_INTROUVABLE,
  STATUT_NON_AUTHENTIFIE,
  STATUT_REQUETE_INVALIDE,
  STATUT_TROP_DE_DEMANDES,
} from '../api/statuts-http'
import type { SourceWebLue } from '../api/sources-web'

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
  return libelle ? libelle : source.adresse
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
  return source.theme ? `${nomSource(source)} : rangée dans « ${source.theme} ».` : `${nomSource(source)} : sans thème.`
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
