// Page « Gérer ma veille » (SUJ-02, SUJ-03, SUJ-04) : `GET /api/v1/sujets`, `POST` et `DELETE /api/v1/sujets/{id}/suivi` par le
// point d'appel commun `appelerApi`. Aucune règle métier ici (arc42 §5.1) : le tri, le filtre, l'état de suivi (y compris
// « inclus » par l'équipe), les indicateurs et le seuil du nombre de comptes sont ceux du serveur.
import { appelerApi } from './client'
import { requeteSujets, type CriteresSujets } from './sujets-criteres'

export { TAILLE_PAGE_SUJETS, type CriteresSujets } from './sujets-criteres'

/** État de suivi d'un sujet pour l'appelant (énumération `EtatSuivi` du serveur). */
export type EtatSuiviSujet = 'NON_SUIVI' | 'SUIVI' | 'INCLUS'

/** Sujet du catalogue avec l'état de suivi de l'appelant et ses indicateurs (schéma `SujetVue`). */
export interface SujetVue {
  id: string
  libelle: string
  description: string
  categorie: string
  /** Nom d'icône du jeu embarqué par l'IHM. */
  icone: string
  etatSuivi: EtatSuiviSujet
  /** Éléments rapprochés sur les 30 derniers jours ; absent avant le premier recalcul. */
  elements30j?: number
  /** Nombre de comptes qui suivent le sujet ; absent sous le seuil de 5. */
  comptes?: number
}

/** Page du catalogue des sujets (schéma `PageSujetVue`), au format des listes paginées (ARCH-0059). */
export interface PageSujets {
  items: SujetVue[]
  /** Numéro de page, à partir de 0. */
  page: number
  /** Taille de page appliquée par le serveur. */
  size: number
  /** Nombre total de sujets qui répondent aux filtres. */
  total: number
}

/** Page du catalogue des sujets pour les critères choisis. */
export function lireSujets(criteres: CriteresSujets, signal?: AbortSignal): Promise<PageSujets> {
  return appelerApi<PageSujets>(requeteSujets(criteres), { signal })
}

/** Suit le sujet : le serveur crée l'abonnement personnel (201) ou renvoie le suivi existant (200). */
export function suivreSujet(id: string): Promise<SujetVue> {
  return appelerApi<SujetVue>(`/api/v1/sujets/${encodeURIComponent(id)}/suivi`, { methode: 'POST' })
}

/** Ne plus suivre le sujet : 204, y compris quand il n'était pas suivi. */
export function nePlusSuivreSujet(id: string): Promise<void> {
  return appelerApi<void>(`/api/v1/sujets/${encodeURIComponent(id)}/suivi`, { methode: 'DELETE' })
}
