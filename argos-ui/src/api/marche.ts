// « Suivre le marché » de la page « Gérer l’actualité » (EMP-02, EMP-03, EMP-07) : `GET /api/v1/emploi/metiers`, `GET
// /api/v1/emploi/territoires`, `GET`, `POST` et `DELETE /api/v1/emploi/barometres` par le point d'appel commun `appelerApi`.
// Aucune règle métier ici (arc42 §5.1) : le référentiel des métiers, les territoires de France, le refus d'un territoire
// étranger, l'état de suivi et le seuil du nombre de personnes sont ceux du serveur. Aucun code de métier ni territoire n'est
// écrit dans un journal du client.
import { appelerApi } from './client'
import { requeteBarometres, requeteMetiers, type CriteresMetiers } from './marche-criteres'

export { TAILLE_PAGE_METIERS, type CriteresMetiers } from './marche-criteres'

/** Nombre maximal de pages lues pour les baromètres suivis : garde-fou contre un total que le serveur ferait croître sans fin. */
const PAGES_MAX_BAROMETRES = 50

/** Métier du référentiel ROME trouvé par la recherche (schéma `Metier`). */
export interface MetierVue {
  /** Code ROME : une lettre majuscule et quatre chiffres. */
  codeRome: string
  intitule: string
  /** Appellation qui a fait trouver le métier ; absente quand l'intitulé a suffi. */
  appellation?: string | null
}

/** Page des métiers trouvés (schéma `PageMetier`), au format des listes paginées (ARCH-0059). */
export interface PageMetiers {
  items: MetierVue[]
  /** Numéro de page, à partir de 0. */
  page: number
  size: number
  total: number
}

/** Niveau d'un territoire de France (énumération `Type` du serveur). */
export type NiveauTerritoire = 'FRANCE' | 'REGION' | 'DEPARTEMENT'

/** Territoire de France d'un baromètre : la France entière, une région ou un département (schéma `Territoire`). */
export interface TerritoireVue {
  /** `FR`, `REG-<code>` ou `DEP-<code>`. */
  code: string
  libelle: string
  type: NiveauTerritoire
  /** Code de la région d'un département ; absent pour la France et une région. */
  region?: string | null
}

/** État d'un suivi de baromètre : actif, ou suspendu (il compte dans le plafond sans donner d'élément, EMP-03-S6). */
export type EtatBarometre = 'ACTIF' | 'SUSPENDU'

/**
 * Baromètre que l'appelant suit : métier, territoire, état du suivi et nombre de personnes à partir de 5
 * (schéma `BarometreVue`).
 */
export interface BarometreVue {
  codeRome: string
  intitule: string
  /** `FR`, `REG-<code>` ou `DEP-<code>`. */
  territoire: string
  territoireLibelle: string
  /** État du suivi ; absent d'un serveur qui ne liste que les suivis actifs, il vaut alors `ACTIF`. */
  etat?: EtatBarometre
  /** Nombre de comptes qui suivent le baromètre ; absent sous le seuil de 5. */
  comptes?: number
}

/** Page des baromètres suivis (schéma `PageBarometreVue`), au format des listes paginées (ARCH-0059). */
export interface PageBarometres {
  items: BarometreVue[]
  /** Numéro de page, à partir de 0. */
  page: number
  size: number
  total: number
}

/** Baromètre à suivre (schéma `DemandeBarometre`). */
export interface DemandeBarometre {
  codeRome: string
  territoire: string
}

/** Page des métiers dont l'intitulé ou une appellation contient le texte cherché. */
export function rechercherMetiers(criteres: CriteresMetiers, signal?: AbortSignal): Promise<PageMetiers> {
  return appelerApi<PageMetiers>(requeteMetiers(criteres), { signal })
}

/** Territoires de France proposés : la France, les régions et les départements ; liste fixe, sans pagination. */
export function lireTerritoires(signal?: AbortSignal): Promise<TerritoireVue[]> {
  return appelerApi<TerritoireVue[]>('/api/v1/emploi/territoires', { signal })
}

/** Tous les baromètres que l'appelant suit, page après page, dans l'ordre du serveur (métier, puis niveau de territoire). */
export async function lireBarometresSuivis(signal?: AbortSignal): Promise<BarometreVue[]> {
  const suivis: BarometreVue[] = []
  for (let numero = 0; numero < PAGES_MAX_BAROMETRES; numero += 1) {
    const lue = await appelerApi<PageBarometres>(requeteBarometres(numero), { signal })
    suivis.push(...lue.items)
    if (lue.items.length === 0 || suivis.length >= lue.total) break
  }
  return suivis
}

/** Suit le baromètre : 201 si le suivi est créé, 200 s'il l'était déjà ; 400 si le métier ou le territoire est refusé. */
export function suivreBarometre(demande: DemandeBarometre): Promise<BarometreVue> {
  return appelerApi<BarometreVue>('/api/v1/emploi/barometres', { methode: 'POST', corps: demande })
}

/** Ne plus suivre le baromètre `<code ROME>:<territoire>` : 204, y compris quand il n'était pas suivi. */
export function nePlusSuivreBarometre(identifiant: string): Promise<void> {
  return appelerApi<void>(`/api/v1/emploi/barometres/${encodeURIComponent(identifiant)}`, { methode: 'DELETE' })
}
