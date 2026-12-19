// Radar des sorties et référentiel des standards d'un espace (RAD-01 à RAD-06, RAD-09) : appels de
// `/api/v1/radar/espaces/{espaceId}/…` par le point d'appel commun `appelerApi`. Aucune règle métier ici
// (arc42 §5.1) : échéances, dettes, référentiel et suggestions sont calculés par le serveur, qui seul décide des
// droits (décision réservée à l'administrateur de l'espace, RAD-02).
import { appelerApi } from './client'
import { avecIdentifiants } from './identifiants'

const ESPACE = "Identifiant d'espace"

/** Horizons du radar acceptés par le serveur. */
export const HORIZONS = ['30j', '6m', '1a'] as const

export type Horizon = (typeof HORIZONS)[number]

/** Statut d'une technologie au référentiel, selon le principe d'un radar technologique. */
export type StatutStandard = 'ADOPT' | 'TRIAL' | 'ASSESS' | 'HOLD'

/** Échéance du radar (schéma `EcheanceRadar`) ; `nature` : `SORTIE`, `CORRECTIF` ou `FIN_DE_SUPPORT`. */
export interface EcheanceRadar {
  cle: string
  libelle: string | null
  version: string | null
  nature: string
  date: string
  source: string | null
  note: string | null
}

/** Fraîcheur du calendrier d'un produit suivi (schéma `EtatProduit`). */
export interface EtatProduit {
  produit: string
  etat: string
  derniereSynchro: string | null
  dernierSucces: string | null
  derniereErreur: string | null
}

/** Radar d'un horizon (schéma `Radar`). */
export interface Radar {
  horizon: string
  depuis: string
  jusqua: string
  echeances: EcheanceRadar[]
  sources: EtatProduit[]
}

/** Impact « dette de version » d'un projet de l'espace (schéma `DetteVersion`). */
export interface DetteVersion {
  id: string
  projetId: string
  projet: string | null
  cle: string
  version: string | null
  cycle: string | null
  finSupport: string | null
  versionStandard: string | null
  source: string | null
  creeLe: string
}

/** Page des dettes de version d'un espace (schéma `PageDetteVersion`), au format des listes paginées (ARCH-0059). */
export interface PageDettes {
  items: DetteVersion[]
  /** Numéro de page, à partir de 0. */
  page: number
  /** Taille de page appliquée par le serveur. */
  size: number
  /** Nombre total de dettes de l'espace. */
  total: number
}

/** Entrée du référentiel de l'espace (schéma `EntreeReferentiel`). */
export interface EntreeReferentiel {
  id: string
  espaceId: string
  cle: string
  libelle: string | null
  statut: StatutStandard
  versionRecommandee: string | null
  responsable: string | null
  justification: string | null
  dateRevue: string | null
  produitCycleVie: string | null
  modifieLe: string
}

/** Suggestion de l'IA pour le référentiel (schéma `Suggestion`) ; `etat` : `EN_ATTENTE`, `ACCEPTEE` ou `REJETEE`. */
export interface SuggestionReferentiel {
  id: string
  espaceId: string
  cle: string
  statut: StatutStandard
  versionRecommandee: string | null
  justification: string | null
  origine: string | null
  etat: string
  creeLe: string
  decideLe: string | null
}

/** Page des suggestions d'un espace (schéma `PageSuggestions`), au format des listes paginées : en attente d'abord. */
export interface PageSuggestions {
  items: SuggestionReferentiel[]
  /** Numéro de page, à partir de 0. */
  page: number
  /** Taille de page appliquée par le serveur. */
  size: number
  /** Nombre total de suggestions de l'espace. */
  total: number
  /** Nombre de suggestions de l'espace qui attendent une décision. */
  enAttente: number
}

/** Décision d'un administrateur sur une suggestion en attente. */
export type DecisionSuggestion = 'ACCEPTER' | 'REJETER'

/** Corps d'une décision sur une suggestion (schéma `CorpsDecision`, réduit) : seule la décision est envoyée. */
export interface DemandeDecision {
  decision: DecisionSuggestion
}

/** Échéances de l'espace sur un horizon, et fraîcheur du calendrier. */
export function fetchEcheances(espaceId: string, horizon: Horizon, signal?: AbortSignal): Promise<Radar> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<Radar>(`/api/v1/radar/espaces/${espace}/echeances?horizon=${encodeURIComponent(horizon)}`, { signal }),
  )
}

/** Page des dettes de version des projets de l'espace ; `page` à partir de 0. */
export function fetchDettes(espaceId: string, page: number, signal?: AbortSignal): Promise<PageDettes> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<PageDettes>(`/api/v1/radar/espaces/${espace}/dettes?page=${encodeURIComponent(page)}`, { signal }),
  )
}

/** Référentiel des standards de l'espace. */
export function fetchStandards(espaceId: string, signal?: AbortSignal): Promise<EntreeReferentiel[]> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<EntreeReferentiel[]>(`/api/v1/radar/espaces/${espace}/standards`, { signal }),
  )
}

/** Page des suggestions de l'IA, en attente d'abord ; `page` à partir de 0. */
export function fetchSuggestions(espaceId: string, page: number, signal?: AbortSignal): Promise<PageSuggestions> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<PageSuggestions>(`/api/v1/radar/espaces/${espace}/suggestions?page=${encodeURIComponent(page)}`, { signal }),
  )
}

/** Accepte ou rejette une suggestion en attente ; renvoie la page `page` des suggestions après la décision. */
export function deciderSuggestion(
  espaceId: string,
  suggestionId: string,
  decision: DecisionSuggestion,
  page: number,
): Promise<PageSuggestions> {
  const demande: DemandeDecision = { decision }
  return avecIdentifiants("Identifiant d'espace ou de suggestion", [espaceId, suggestionId], ([espace, suggestion]) =>
    appelerApi<PageSuggestions>(
      `/api/v1/radar/espaces/${espace}/suggestions/${suggestion}/decision?page=${encodeURIComponent(page)}`,
      { methode: 'POST', corps: demande },
    ),
  )
}

/** Réglages du radar d'un espace (schéma `Parametres`) : jours avant l'échéance où un rappel part, 0 pour le jour même. */
export interface ParametresRadar {
  rappelsJours: number[]
}

/** Réglages du radar de l'espace (tout membre). */
export function fetchParametresRadar(espaceId: string): Promise<ParametresRadar> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<ParametresRadar>(`/api/v1/radar/espaces/${espace}/parametres`),
  )
}

/** Remplace les jours de rappel du radar (administrateur de l'espace). */
export function modifierParametresRadar(espaceId: string, rappelsJours: number[]): Promise<ParametresRadar> {
  return avecIdentifiants(ESPACE, [espaceId], ([espace]) =>
    appelerApi<ParametresRadar>(`/api/v1/radar/espaces/${espace}/parametres`, { methode: 'PUT', corps: { rappelsJours } }),
  )
}
