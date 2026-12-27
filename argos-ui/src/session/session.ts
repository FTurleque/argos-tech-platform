// Branchement de la session OIDC sur le navigateur, le pont desktop, le client REST et l'état
// réactif de l'IHM (changement connecter-ihm-oidc). La logique est dans gestionnaire.ts et oidc.ts.
import { reactive, watch, watchPostEffect, type Ref } from 'vue'
import type { RouteLocationNormalizedLoaded, RouteLocationRaw, Router } from 'vue-router'
import { ApiError, apiBaseUrl, configurerAutorisation, fetchMoi, type CompteCourant } from '../api/client'
import { CODE_COMPTE_NON_CREE, type Refus } from '../api/autorisation'
import { STATUT_INTERDIT } from '../api/statuts-http'
import { GestionnaireSession, type DemandeAutorisation, type EtatSession, type TransportConnexion } from './gestionnaire'
import { decisionExpiration, decisionGarde } from './garde'
import { ConfigurationIndisponible, lireConfigurationOidc } from './configuration'
import {
  ETAT_DECONNEXION,
  ETAT_VUE_RETENUE,
  entreeDeDeconnexion,
  marquerVuesProtegees,
  retrouveUneVueRetenue,
} from './historique'
import { contientRetour, urlNettoyee } from './oidc'

const MESSAGE_CONFIGURATION_INDISPONIBLE =
  'Le serveur ne répond pas : la configuration de connexion est indisponible. Réessayez dans un instant.'

/**
 * Seule donnée écrite dans le stockage de session du navigateur, et seulement le temps de la
 * redirection vers le fournisseur (portail web) : state, vérificateur PKCE, adresse de retour et vue
 * demandée. Effacée dès le retour, avant toute vérification. Aucun jeton n'y est jamais écrit.
 */
const CLE_DEMANDE = 'argos.oidc.demande'

/** Écran dont le titre prend le focus quand la session l'affiche à la place d'un autre contenu. */
export type EcranAnnonce = 'connexion' | 'compte-non-cree'

export interface EtatSessionIhm {
  etat: EtatSession
  message: string | null
  compte: CompteCourant | null
  /** La lecture du compte de la session a abouti, avec ou sans compte : `compte` ne changera plus. */
  compteVerifie: boolean
  /** Authentifié, mais aucun compte Argos créé faute d'invitation (ACC-02, Q-2). */
  compteNonCree: boolean
  /** Refus (403) à afficher. */
  refus: string | null
  /** La session vient d'afficher cet écran : il prend le focus sur son titre, puis abaisse la demande. */
  ecranAAnnoncer: EcranAnnonce | null
}

export const etatSession = reactive<EtatSessionIhm>({
  etat: 'ANONYME',
  message: null,
  compte: null,
  compteVerifie: false,
  compteNonCree: false,
  refus: null,
  ecranAAnnoncer: null,
})

function adressePage(): string {
  return `${window.location.origin}${window.location.pathname}`
}

/** Portail web : redirection de la page entière, retour sur la même adresse. */
const transportWeb: TransportConnexion = {
  async preparer() {
    return adressePage()
  },
  async lancer(url: string, demande: DemandeAutorisation) {
    window.sessionStorage.setItem(CLE_DEMANDE, JSON.stringify(demande))
    window.location.assign(url)
    return null
  },
  reprendre() {
    if (!contientRetour(window.location.search)) return null
    const recherche = window.location.search
    let demande: DemandeAutorisation | null = null
    try {
      const brut = window.sessionStorage.getItem(CLE_DEMANDE)
      demande = brut ? (JSON.parse(brut) as DemandeAutorisation) : null
    } catch {
      demande = null
    } finally {
      try {
        window.sessionStorage.removeItem(CLE_DEMANDE)
      } catch {
        // stockage indisponible : rien à effacer
      }
    }
    // Le code et le state quittent la barre d'adresse et l'historique avant leur vérification.
    window.history.replaceState(null, '', urlNettoyee(window.location.href, demande?.retour ?? '/'))
    return { recherche, demande }
  },
  retourApresDeconnexion() {
    return adressePage()
  },
  deconnecter(url: string) {
    window.location.assign(url)
  },
}

/**
 * Client desktop : navigateur du système et redirection vers l'interface de bouclage, menés par
 * le processus principal (ACC-10, RFC 8252). La page du fournisseur ne s'affiche jamais dans
 * l'application.
 */
function transportDesktop(pont: ArgosDesktopBridge): TransportConnexion {
  return {
    async preparer() {
      const redirectUri = await pont.preparerConnexion()
      if (!redirectUri) throw new Error('écoute locale indisponible')
      return redirectUri
    },
    async lancer(url: string) {
      const recherche = await pont.autoriserConnexion(url)
      if (recherche === null) throw new Error('connexion abandonnée ou expirée')
      return recherche
    },
    reprendre() {
      return null
    },
    retourApresDeconnexion() {
      return null
    },
    deconnecter(url: string) {
      // Ouverte dans le navigateur du système, où vit la session du fournisseur (setWindowOpenHandler).
      window.open(url, '_blank', 'noopener')
    },
  }
}

/** Rang de la session : il avance à chaque passage à un état non connecté, pour écarter ce qui appartient à une session close. */
let rangSession = 0

/** Retient la session en cours ; la fonction rendue dit si elle s'est close depuis. */
export function suivreSession(): () => boolean {
  const rang = rangSession
  return () => rang !== rangSession
}

/**
 * La dernière session s'est close autrement que par expiration, dont par la déconnexion, et aucune autre ne s'est ouverte
 * depuis.
 */
let derniereSessionQuittee = false

/** Vrai tant que la session close reste quittée : ses vues et ses alertes ne sont pas retenues (ACC-08-S4). */
export function sessionQuittee(): boolean {
  return derniereSessionQuittee
}

function surEtat(etat: EtatSession, message: string | null): void {
  etatSession.etat = etat
  etatSession.message = message
  if (etat === 'CONNECTE') {
    derniereSessionQuittee = false
  } else {
    rangSession += 1
    etatSession.compte = null
    etatSession.compteVerifie = false
    etatSession.compteNonCree = false
    etatSession.refus = null
  }
}

/** Créé après la lecture de l'émetteur de l'instance (ACC-11) ; absent tant que le serveur n'a pas répondu. */
let gestionnaire: GestionnaireSession | undefined

/** Lecture de la configuration en cours : le chargement de la page et un clic sur « Se connecter » la partagent. */
let chargement: Promise<GestionnaireSession | undefined> | undefined

/**
 * Lit l'émetteur et le client de l'instance puis crée le gestionnaire de session. Sans réponse valable du
 * serveur, aucune connexion n'est tentée : l'état d'erreur le dit sur l'écran de connexion.
 */
function obtenirGestionnaire(): Promise<GestionnaireSession | undefined> {
  if (gestionnaire !== undefined) return Promise.resolve(gestionnaire)
  chargement ??= creerGestionnaire().finally(() => {
    chargement = undefined
  })
  return chargement
}

async function creerGestionnaire(): Promise<GestionnaireSession | undefined> {
  try {
    const config = await lireConfigurationOidc((url, init) => window.fetch(url, init), apiBaseUrl)
    gestionnaire = new GestionnaireSession({
      config,
      fetch: (url, init) => window.fetch(url, init),
      transport: window.argosDesktop ? transportDesktop(window.argosDesktop) : transportWeb,
      surEtat,
    })
  } catch (error_) {
    if (!(error_ instanceof ConfigurationIndisponible)) throw error_
    // La couche session n'écrit aucun journal : la cause est donnée à l'utilisateur dans le message affiché.
    surEtat('ERREUR', `${MESSAGE_CONFIGURATION_INDISPONIBLE} (${error_.message})`)
  }
  return gestionnaire
}

/** Vrai si les vues protégées sont accessibles (session ouverte et compte créé). */
export function sessionOuverte(): boolean {
  return etatSession.etat === 'CONNECTE' && !etatSession.compteNonCree
}

/**
 * Lit le compte courant ; un 403 « inscription sur invitation » ouvre l'écran dédié. La réponse arrivée après la fin de
 * la session qui l'a demandée n'écrit rien.
 */
async function verifierCompte(): Promise<void> {
  const sessionClose = suivreSession()
  try {
    const compte = await fetchMoi()
    if (sessionClose()) return
    etatSession.compte = compte
    etatSession.compteNonCree = false
  } catch (erreur) {
    if (sessionClose()) return
    if (erreur instanceof ApiError && erreur.status === STATUT_INTERDIT && erreur.code === CODE_COMPTE_NON_CREE) {
      etatSession.compteNonCree = true
    }
  }
  etatSession.compteVerifie = true
}

/**
 * Vue à afficher une fois la connexion aboutie, compte vérifié ; aucune si la session s'est close pendant la
 * vérification.
 */
async function apresConnexion(vue: string | null): Promise<string | null> {
  if (vue === null) return null
  const sessionClose = suivreSession()
  await verifierCompte()
  if (sessionClose()) return null
  return etatSession.compteNonCree ? '/compte-non-cree' : vue
}

/** Au chargement : reprend un retour du fournisseur laissé dans l'adresse (portail web). */
export async function demarrerSession(): Promise<string | null> {
  const session = await obtenirGestionnaire()
  if (session === undefined) return null
  return apresConnexion(await session.reprendre())
}

/** Lance la connexion ; renvoie la vue à afficher si elle aboutit sans quitter la page (desktop). */
export async function seConnecter(retour: string): Promise<string | null> {
  const session = await obtenirGestionnaire()
  if (session === undefined) return null
  return apresConnexion(await session.seConnecter(retour))
}

export function seDeconnecter(): void {
  gestionnaire?.deconnecter()
}

export function oublierRefus(): void {
  etatSession.refus = null
}

/**
 * Porte le focus sur le titre de l'écran quand la session le demande, ce qui l'annonce (RGAA). À appeler à la création de
 * l'écran ; l'effet vaut aussi pour un écran déjà affiché, que la navigation ne recrée pas.
 */
export function focaliserTitreAnnonce(ecran: EcranAnnonce, titre: Ref<HTMLElement | null>): void {
  watchPostEffect(() => {
    if (etatSession.ecranAAnnoncer !== ecran || titre.value === null) return
    titre.value.focus()
    etatSession.ecranAAnnoncer = null
  })
}

/** Ce qui, de la vue affichée, décide de son devenir à l'expiration. */
function situationDeLaVue(vue: RouteLocationNormalizedLoaded): Parameters<typeof decisionExpiration>[0] {
  return { publique: vue.meta.public === true, refusDeCompte: vue.name === 'compte-non-cree', chemin: vue.fullPath }
}

/**
 * Session expirée sur une vue qui reste affichée : le cadre de l'application le dit (ACC-09-S6). L'écran de connexion
 * dit cet état lui-même.
 */
export function expirationSurPlace(vue: RouteLocationNormalizedLoaded): boolean {
  return etatSession.etat === 'EXPIREE' && vue.name !== 'connexion' && decisionExpiration(situationDeLaVue(vue)).type === 'afficher'
}

/**
 * Toute sortie de l'état connecté autre que l'expiration, dont la déconnexion : l'écran de connexion remplace la vue,
 * sans la retenir pour le compte suivant (ACC-08-S4). La navigation est demandée ici, car la garde ne s'exécute qu'à
 * une navigation, et une redirection vers la vue courante n'en est pas une.
 */
function suivreFermetureSession(router: Router): void {
  watch(
    () => etatSession.etat,
    (etat, precedent) => {
      if (precedent !== 'CONNECTE' || etat === 'EXPIREE') return
      etatSession.ecranAAnnoncer = 'connexion'
      derniereSessionQuittee = true
      // Remplacement : le retour arrière ne ramène pas à la vue quittée. Forcé : la marque est écrite même quand la
      // connexion est déjà affichée.
      void router.replace({ name: 'connexion', state: ETAT_DECONNEXION, force: true })
    },
  )
}

/** Refus d'un appel à l'API : session expirée (401), compte non créé ou action interdite (403) (ACC-09). */
function traiterRefus(refus: Refus, router: Router): void {
  if (refus === 'NON_AUTHENTIFIE') {
    // L'écran de connexion est ouvert par le suivi de l'état « session expirée » d'installerSession.
    if (gestionnaire?.etat === 'CONNECTE') gestionnaire.expirer()
  } else if (refus === 'COMPTE_NON_CREE') {
    // En cours de session, le refus remplace la vue : son titre est annoncé. La vérification du compte qui suit la
    // connexion précède l'affichage de la session, et un refus répété ne remplace rien.
    if (etatSession.compteVerifie && !etatSession.compteNonCree) etatSession.ecranAAnnoncer = 'compte-non-cree'
    etatSession.compteNonCree = true
    void router.push({ name: 'compte-non-cree' })
  } else {
    etatSession.refus = 'Accès refusé : vos droits ne permettent pas cette action.'
  }
}

/** La navigation retrouve par l'historique une entrée qui retient une vue d'une session quittée. */
function retrouveUneSessionQuittee(router: Router, adresse: string): boolean {
  return derniereSessionQuittee && retrouveUneVueRetenue(router, adresse)
}

/**
 * Redirection vers la connexion depuis la vue `retour`. La retrouver par l'historique après une session quittée ne la
 * retient pas pour le compte suivant : son entrée est rendue à la connexion. Une adresse que la personne ouvre est
 * retenue (ACC-07-S1).
 */
function versConnexion(router: Router, retour: string): RouteLocationRaw {
  return retrouveUneSessionQuittee(router, retour) ? { name: 'connexion', replace: true } : { name: 'connexion', query: { retour } }
}

/** Garde des vues (voir decisionGarde), avec ce que l'historique retient d'une session. */
function garderVues(router: Router): void {
  // Rechargement sur l'écran de connexion qu'une déconnexion a laissé (portail web) : la session reste quittée.
  derniereSessionQuittee = entreeDeDeconnexion(router)
  marquerVuesProtegees(router)
  router.beforeEach((destination) => {
    // Écran « session expirée » retrouvé après une session quittée : il est rendu à la connexion, sans sa vue.
    const retientUneVue = destination.name === 'connexion' && destination.query.retour !== undefined
    if (retientUneVue && retrouveUneSessionQuittee(router, destination.fullPath)) return { name: 'connexion', replace: true }
    const decision = decisionGarde({
      publique: destination.meta.public === true,
      connecte: etatSession.etat === 'CONNECTE',
      compteNonCree: etatSession.compteNonCree,
      chemin: destination.fullPath,
    })
    if (decision.type === 'connexion') return versConnexion(router, decision.retour)
    if (decision.type === 'compte-non-cree') return { name: 'compte-non-cree' }
    return true
  })
}

/** Branche le client REST et la garde des vues sur la session (ACC-07-S1, ACC-09). */
export function installerSession(router: Router): void {
  configurerAutorisation({
    jeton: () => gestionnaire?.jetonAcces() ?? null,
    suivreSession,
    surRefus: (refus: Refus) => traiterRefus(refus, router),
  })
  // Session expirée pendant l'affichage d'une vue (renouvellement refusé ou réponse 401) : une vue protégée et l'écran
  // de refus cèdent la place à l'écran de connexion, avec l'état « session expirée » (ACC-08-S3, ACC-09-S3, ACC-09-S7).
  // Une autre vue publique reste affichée (ACC-09-S6).
  watch(
    () => etatSession.etat,
    (etat) => {
      if (etat !== 'EXPIREE') return
      const courante = router.currentRoute.value
      const decision = decisionExpiration(situationDeLaVue(courante))
      if (decision.type === 'connexion') {
        // Un écran quitté sans vue de retour sort aussi de l'historique : le retour arrière ne le ramène pas.
        const { retour } = decision
        void router.push({ name: 'connexion', query: { retour }, replace: retour === undefined, state: ETAT_VUE_RETENUE })
      } else if (courante.name !== 'connexion') return
      // L'écran de connexion remplace la vue, ou son lien « Continuer » : l'élément qui avait le focus disparaît.
      etatSession.ecranAAnnoncer = 'connexion'
    },
  )
  suivreFermetureSession(router)
  garderVues(router)
}
