// Sources web de l'appelant (WEB-01, WEB-08) : `GET /api/v1/veille-web/sources` et `PATCH /api/v1/veille-web/sources/{id}`
// par le point d'appel commun `appelerApi`. Aucune règle métier ici (arc42 §5.1) : la visibilité, les droits de
// rangement et la validité du thème sont celles du serveur. Libellé, adresse et motif d'erreur sont des textes saisis ou
// issus des sources : rendus comme texte.
import { appelerApi } from './client'

/** Source de veille web visible de l'appelant (schéma `SourceWeb`). */
export interface SourceWebLue {
  id: string
  /** `PERSONNELLE` ou `ESPACE`. */
  portee: string
  espaceId: string | null
  proprietaireId: string | null
  /** `FLUX` ou `PAGE`. */
  type: string
  adresse: string
  libelle: string | null
  /** `ACTIVE` ou `EN_ERREUR`. */
  etat: string
  echecsConsecutifs: number
  derniereErreur: string | null
  derniereCollecteLe: string | null
  dernierSuccesLe: string | null
  prochaineCollecteLe: string | null
  creeLe: string
  /** Thème de la source (WEB-08) ; nul sans thème, absent d'un serveur antérieur. */
  theme?: string | null
  /** Vrai si le thème a été attribué par la règle automatique (WEB-11) ; absent d'un serveur antérieur. */
  themeAutomatique?: boolean
}

/** Corps du rangement (schéma `ThemeSource`) : la clé est obligatoire, nulle pour retirer le thème. */
export interface ThemeSource {
  theme: string | null
}

const CHEMIN_SOURCES = '/api/v1/veille-web/sources'

/** Sources personnelles de l'appelant et sources de ses espaces, avec leur état. */
export function lireSourcesWeb(signal?: AbortSignal): Promise<SourceWebLue[]> {
  return appelerApi<SourceWebLue[]>(CHEMIN_SOURCES, { signal })
}

/**
 * Range une source dans un thème, le change ou le retire (`null`). Refus du serveur : 400 `DONNEE_INVALIDE` (thème de plus
 * de 40 caractères ou à caractère de contrôle), 403 (source d'espace, appelant non administrateur), 404.
 */
export function rangerSourceWeb(id: string, theme: string | null): Promise<SourceWebLue> {
  const corps: ThemeSource = { theme }
  return appelerApi<SourceWebLue>(`${CHEMIN_SOURCES}/${encodeURIComponent(id)}`, { methode: 'PATCH', corps })
}
