// Client minimal de l'API REST ARGOS (/api/v1). Aucune règle métier ici (arc42 §5.1).

import { resoudreAdresseServeur } from './adresse-serveur'
import { classerRefus, entetesAvecJeton, type Refus } from './autorisation'
import { DELAI_APPEL_MS } from './delais'
import { STATUT_SANS_CONTENU } from './statuts-http'

// Serveur local de développement : écrit sous la condition `import.meta.env.DEV`, que Vite remplace par `false` au build
// de production, pour qu'aucune adresse localhost ne reste dans le bundle embarqué par le client desktop (NOT-07-S4).
const ADRESSE_DEVELOPPEMENT: string | undefined = import.meta.env.DEV ? 'http://localhost:8080' : undefined

/** URL du serveur ARGOS (règles dans `adresse-serveur.ts`). */
export const apiBaseUrl: string = resoudreAdresseServeur({
  pont: window.argosDesktop?.serveur?.apiUrl,
  configuree: import.meta.env.VITE_ARGOS_API_URL,
  developpement: ADRESSE_DEVELOPPEMENT,
  origine: window.location.origin,
})

/** Identité du serveur (schéma `SystemInfo`), réduite : la session lit elle-même les paramètres OIDC. */
export interface SystemInfo {
  application: string
  version: string
  apiVersion: string
}

/** Échec d'un appel sans réponse du serveur : délai dépassé ou annulation par l'appelant. */
export type MotifSansReponse = 'DELAI_DEPASSE' | 'ANNULE'

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status?: number,
    readonly code?: string,
    readonly motif?: MotifSansReponse,
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

// --- Jeton porteur et refus (ACC-09) -----------------------------------------

/** Branchement de la session : fournisseur du jeton et réaction aux refus. */
export interface AutorisationClient {
  jeton: () => string | null
  /** Retient la session en cours à l'envoi d'un appel ; la fonction rendue dit si elle s'est close depuis. */
  suivreSession: () => () => boolean
  surRefus: (refus: Refus, chemin: string) => void
}

let autorisation: AutorisationClient = { jeton: () => null, suivreSession: () => () => false, surRefus: () => {} }

/** Branche le client sur la session de l'IHM (appelé une fois au démarrage, avant tout appel). */
export function configurerAutorisation(nouvelleAutorisation: AutorisationClient): void {
  autorisation = nouvelleAutorisation
}

/** Corps d'une demande refusée (schéma `Erreur`). */
interface ErreurApi {
  code?: string
  message?: string
  attribut?: string | null
}

/** Options d'un appel à l'API ARGOS. */
export interface OptionsAppel {
  methode?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  /** Corps JSON de la demande ; absent : aucun corps. */
  corps?: unknown
  delaiMs?: number
  /** Annulation par l'appelant (réponse devenue sans objet) : l'appel lève `ApiError` de motif `ANNULE`. */
  signal?: AbortSignal
}

/** Options d'un appel dont l'appelant lit aussi des en-têtes de réponse. */
export interface OptionsAppelAvecEntetes extends OptionsAppel {
  /** Noms des en-têtes de réponse rendus avec le corps. */
  entetesRendus: readonly string[]
}

/** Corps d'une réponse et valeur de chaque en-tête demandé ; `null` pour un en-tête absent ou que le serveur n'expose pas. */
export interface ReponseAvecEntetes<T> {
  corps: T
  entetes: Record<string, string | null>
}

/** Demande envoyée, sans son signal : corps en JSON quand il y en a un, jeton porteur selon le chemin. */
function preparerDemande(chemin: string, methode: string, corps: unknown): RequestInit {
  const headers: Record<string, string> = { Accept: 'application/json' }
  let body: string | undefined
  if (corps !== undefined) {
    headers['Content-Type'] = 'application/json'
    body = JSON.stringify(corps)
  }
  return { method: methode, headers: entetesAvecJeton(chemin, headers, autorisation.jeton()), body }
}

/**
 * Refus du serveur : l'erreur reprend le message et le code du corps `Erreur`. La session n'en est pas avertie si elle
 * s'est close depuis l'envoi de l'appel : un refus tardif ne touche ni l'écran de connexion ni la session suivante.
 */
async function erreurDeRefus(chemin: string, response: Response, sessionClose: () => boolean): Promise<ApiError> {
  let erreur: ErreurApi | null = null
  try {
    erreur = (await response.json()) as ErreurApi | null
  } catch {
    // corps absent ou non JSON : message générique
  }
  const refus = classerRefus(response.status, erreur)
  if (refus && !sessionClose()) autorisation.surRefus(refus, chemin)
  const message = typeof erreur?.message === 'string' ? erreur.message : `Le serveur a répondu ${response.status}`
  return new ApiError(message, response.status, typeof erreur?.code === 'string' ? erreur.code : undefined)
}

/** Appel resté sans réponse exploitable : délai dépassé, annulation par l'appelant, sinon serveur injoignable. */
function erreurSansReponse(delaiDepasse: boolean, annule: boolean): ApiError {
  if (delaiDepasse) {
    return new ApiError(`Le serveur ARGOS n'a pas répondu dans le délai imparti (${apiBaseUrl}).`, undefined, undefined, 'DELAI_DEPASSE')
  }
  if (annule) return new ApiError('Appel annulé.', undefined, undefined, 'ANNULE')
  return new ApiError(`Serveur ARGOS injoignable à ${apiBaseUrl}`)
}

/**
 * Point d'appel unique de l'API ARGOS : tous les appels de l'IHM y passent. Le jeton porteur
 * s'ajoute ici, sur tout /api/v1 sauf l'identité du serveur ; un 401 relance la connexion et un 403
 * affiche le refus, par le rappel de la session. Réponse 204 : `undefined`. Refus : `ApiError` avec
 * le statut, et le message et le code du corps `Erreur` quand le serveur en renvoie un. Avec l'option
 * `entetesRendus`, le corps vient accompagné des en-têtes de réponse nommés.
 */
export function appelerApi<T>(chemin: string, options: OptionsAppelAvecEntetes): Promise<ReponseAvecEntetes<T>>
export function appelerApi<T>(chemin: string, options?: OptionsAppel): Promise<T>
export async function appelerApi<T>(
  chemin: string,
  options: OptionsAppel & Partial<OptionsAppelAvecEntetes> = {},
): Promise<T | ReponseAvecEntetes<T>> {
  const { methode = 'GET', corps, delaiMs = DELAI_APPEL_MS, signal, entetesRendus } = options
  const controller = new AbortController()
  let delaiDepasse = false
  const timer = setTimeout(() => {
    delaiDepasse = true
    controller.abort()
  }, delaiMs)
  const annuler = (): void => controller.abort()
  signal?.addEventListener('abort', annuler)
  const sessionClose = autorisation.suivreSession()
  try {
    if (signal?.aborted) controller.abort()
    const response = await fetch(`${apiBaseUrl}${chemin}`, { ...preparerDemande(chemin, methode, corps), signal: controller.signal })
    if (!response.ok) throw await erreurDeRefus(chemin, response, sessionClose)
    const corpsRecu = response.status === STATUT_SANS_CONTENU ? (undefined as T) : ((await response.json()) as T)
    if (!entetesRendus) return corpsRecu
    return { corps: corpsRecu, entetes: Object.fromEntries(entetesRendus.map((nom) => [nom, response.headers.get(nom)])) }
  } catch (error) {
    if (error instanceof ApiError) throw error
    throw erreurSansReponse(delaiDepasse, signal?.aborted === true)
  } finally {
    clearTimeout(timer)
    signal?.removeEventListener('abort', annuler)
  }
}

function getJson<T>(path: string): Promise<T> {
  return appelerApi<T>(path)
}

function postJson<T>(path: string): Promise<T> {
  return appelerApi<T>(path, { methode: 'POST' })
}

/** Identité du serveur : publique, appelée sans jeton (ACC-01-S2). */
export function fetchSystemInfo(): Promise<SystemInfo> {
  return getJson<SystemInfo>('/api/v1/system/info')
}

// --- Compte courant (ACC-02) -------------------------------------------------

/** Compte courant (schéma `CompteCourant` de `GET /api/v1/moi`). */
export interface CompteCourant {
  id: string
  nomAffiche: string | null
  email: string | null
  adminPlateforme: boolean
  creeLe: string
}

/** Compte de l'utilisateur connecté ; 403 `INSCRIPTION_SUR_INVITATION` quand aucun compte n'est créé. */
export function fetchMoi(): Promise<CompteCourant> {
  return getJson<CompteCourant>('/api/v1/moi')
}

// --- Catalogue des mises en page (AFF-01, AFF-03) ------------------------------

/** Élément de `GET /api/v1/catalogue/mises-en-page` (schéma `MiseEnPageCatalogue`). */
export interface MiseEnPageCatalogue {
  identifiant: string
  libelle: string
  description: string
  parDefaut: boolean
}

export function fetchMisesEnPage(): Promise<MiseEnPageCatalogue[]> {
  return getJson<MiseEnPageCatalogue[]>('/api/v1/catalogue/mises-en-page')
}

// --- Alertes du poste (ALR-06, NOT-01 à NOT-06) -----------------------------

/** Projet cité par une alerte (schéma `Projet`). */
export interface ProjetAlerte {
  id: string
  nom: string | null
  niveau: string
}

/** Source d'un élément d'alerte (schéma `Source`). */
export interface SourceAlerte {
  nom: string | null
  identifiant: string | null
  url: string | null
}

/** Élément d'une alerte (schéma `Element`). */
export interface ElementAlerteApi {
  signalId: string
  titre: string
  gravite: string | null
  projets: ProjetAlerte[]
  sources: SourceAlerte[]
  lien: string | null
}

/** Alerte ou résumé de l'appelant (schéma `AlerteVue` de `GET /api/v1/alertes`). */
export interface AlerteVue {
  id: string
  nature: string
  canal: string
  etat: string
  titre: string
  gravite: string | null
  contenu: {
    elements: ElementAlerteApi[]
    resumeIa: string | null
    etatResumeIa: string
    /** « produit par l'IA » dès qu'un résumé est présent (IAG-05). */
    mentionResumeIa?: string | null
  } | null
  tentatives: number
  creeLe: string
  envoyeLe: string | null
}

/** Alertes du canal DESKTOP encore à remettre au poste (au plus 200, contrat `AlertesResource`). */
export function fetchAlertesPosteEnAttente(): Promise<AlerteVue[]> {
  return getJson<AlerteVue[]>('/api/v1/alertes?canal=DESKTOP&etat=EN_ATTENTE&limite=200')
}

/** Alertes du canal DESKTOP de l'appelant, des plus récentes aux plus anciennes. */
export function fetchAlertesPoste(): Promise<AlerteVue[]> {
  return getJson<AlerteVue[]>('/api/v1/alertes?canal=DESKTOP&limite=50')
}

export function fetchAlerte(id: string): Promise<AlerteVue> {
  return getJson<AlerteVue>(`/api/v1/alertes/${encodeURIComponent(id)}`)
}

/** Confirme la remise d'une alerte DESKTOP au poste. */
export function confirmerRemise(id: string): Promise<AlerteVue> {
  return postJson<AlerteVue>(`/api/v1/alertes/${encodeURIComponent(id)}/remise`)
}
