// Recherche et suivi d'entités (ENT-02, ENT-03) : `GET /api/v1/entites`, `GET /api/v1/entites/{id}`, `POST` et `DELETE
// /api/v1/entites/{id}/suivi` par le point d'appel commun `appelerApi`. Aucune règle métier ici (arc42 §5.1) : la
// recherche (fiches locales et source externe), l'état de suivi, les options par type, le seuil du nombre de comptes et le
// refus d'une option inconnue sont ceux du serveur. Le contrat n'a aucune route pour modifier les options d'un suivi.
import { appelerApi } from './client'
import { requeteEntites, type CriteresEntites } from './entites-criteres'

export { TAILLE_PAGE_ENTITES, type CriteresEntites } from './entites-criteres'

/** État de suivi d'une entité pour l'appelant (énumération `EtatSuivi` du serveur ; une entité n'est jamais « incluse »). */
export type EtatSuiviEntite = 'NON_SUIVI' | 'SUIVI' | 'INCLUS'

/** Entité trouvée par la recherche, avec l'état de suivi de l'appelant (schéma `EntiteVue`). */
export interface EntiteVue {
  /** Identifiant `<source>:<identifiant>`. */
  id: string
  /** Type : PERSONNE, FILM, COLLECTION, SERIE, SOCIETE, PLATEFORME, UNIVERS, MEDIA, ARTISTE ou LABEL. */
  type: string
  nom: string
  /** Indice de désambiguïsation (métier, œuvre connue, années, nature de la fiche locale). */
  indice: string
  etatSuivi: EtatSuiviEntite
  /** Nombre de comptes qui suivent un univers ou un média ; absent sous 5 et pour toute autre entité. */
  comptes?: number
  /** Vrai quand la source externe n'a pas répondu : fiches locales seules. */
  externeIndisponible: boolean
  /** Vrai quand plus de 200 copies locales correspondent : seules les 200 premières par nom sont restituées (ENT-21). */
  localesIncompletes: boolean
}

/** Page des entités trouvées (schéma `PageEntiteVue`), au format des listes paginées (ARCH-0059). */
export interface PageEntites {
  items: EntiteVue[]
  /** Numéro de page, à partir de 0. */
  page: number
  size: number
  total: number
}

/** Options qu'une entité propose pour son type (schéma `OptionsDisponibles`). */
export interface OptionsDisponibles {
  evenements: string[]
  territoireParDefaut: string
  /** Fonctions à cocher ; vide hors d'une personne. */
  fonctions: string[]
  /** Formats d'édition à cocher ; vide hors d'un artiste ou d'un label (absent d'un serveur antérieur). */
  formats?: string[]
  /** Types d'événements cochés sans autre précision ; absent d'un serveur antérieur : tous ceux proposés. */
  evenementsParDefaut?: string[]
}

/** Options choisies par l'appelant pour une entité qu'il suit (schéma `OptionsChoisies`). */
export interface OptionsChoisies {
  evenements: string[]
  territoire: string
  fonctions?: string[]
  formats?: string[]
}

/** Détail d'une entité avec les options de son type et, si elle est suivie, celles choisies (schéma `EntiteDetail`). */
export interface EntiteDetail {
  id: string
  type: string
  nom: string
  indice: string
  alias: string[]
  etatSuivi: EtatSuiviEntite
  comptes?: number
  options: OptionsDisponibles
  optionsChoisies?: OptionsChoisies
}

/** Options envoyées pour suivre une entité (schéma `DemandeSuivi`) ; une option absente prend sa valeur par défaut. */
export interface DemandeSuivi {
  evenements?: string[]
  territoire?: string
  fonctions?: string[]
  formats?: string[]
}

/** Page des entités pour les critères choisis. */
export function rechercherEntites(criteres: CriteresEntites, signal?: AbortSignal): Promise<PageEntites> {
  return appelerApi<PageEntites>(requeteEntites(criteres), { signal })
}

/** Détail d'une entité : options disponibles pour son type et options choisies si l'appelant la suit. */
export function lireEntite(id: string, signal?: AbortSignal): Promise<EntiteDetail> {
  return appelerApi<EntiteDetail>(`/api/v1/entites/${encodeURIComponent(id)}`, { signal })
}

/** Suit l'entité : 201 si le suivi est créé, 200 si elle l'était déjà (options inchangées). */
export function suivreEntite(id: string, demande: DemandeSuivi): Promise<EntiteDetail> {
  return appelerApi<EntiteDetail>(`/api/v1/entites/${encodeURIComponent(id)}/suivi`, { methode: 'POST', corps: demande })
}

/** Ne plus suivre l'entité : 204, y compris quand elle n'était pas suivie. */
export function nePlusSuivreEntite(id: string): Promise<void> {
  return appelerApi<void>(`/api/v1/entites/${encodeURIComponent(id)}/suivi`, { methode: 'DELETE' })
}
