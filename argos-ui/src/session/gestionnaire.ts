// Session OIDC de l'IHM (changement connecter-ihm-oidc : ACC-07, ACC-08, ACC-10).
// Toutes les dépendances sont injectées (réseau, horloge, minuteries, transport du retour) :
// la logique est testée par node:test sans navigateur ni fournisseur réel (tests/session.test.mjs).
// Les jetons vivent dans un champ privé de l'instance, jamais dans un stockage du navigateur,
// jamais dans une adresse ni dans un journal (ACC-08).
import { DELAI_APPEL_MS } from '../api/delais.ts'
import {
  aleatoire,
  cheminInterne,
  construireUrlAutorisation,
  construireUrlDeconnexion,
  corpsEchangeCode,
  corpsRenouvellement,
  defiPkce,
  delaiRenouvellement,
  jetonValide,
  lireDecouverte,
  lireRetour,
  lireReponseJetons,
  messageRefus,
  normaliserEmetteur,
  type ConfigOidc,
  type Decouverte,
  type Jetons,
} from './oidc.ts'

/** Message affiché quand le portail est ouvert dans un contexte non sécurisé (ACC-16). */
export const MESSAGE_ADRESSE_NON_SECURISEE =
  'Connexion impossible depuis une adresse non sécurisée. Ouvrez le portail à son adresse https:// ' +
  '(ou depuis la machine qui héberge Argos).'

/** Message affiché quand le client desktop ne rend aucun retour : ses causes ne se distinguent pas à l'IHM (NOT-10-S6). */
export const MESSAGE_LANCEMENT_ECHOUE =
  'La connexion n’a pas abouti : adresse de l’émetteur refusée, connexion abandonnée ou délai dépassé. ' +
  'Réessayez, ou vérifiez l’adresse de l’émetteur d’identité.'

/** États présentés par l'IHM. */
export type EtatSession =
  | 'ANONYME'
  | 'CONNEXION_EN_COURS'
  | 'CONNECTE'
  | 'EXPIREE'
  | 'REFUSEE'
  | 'ERREUR'

/** Demande d'autorisation en cours : ce qu'il faut pour vérifier le retour et échanger le code. */
export interface DemandeAutorisation {
  state: string
  verificateur: string
  redirectUri: string
  /** Vue à afficher une fois connecté. */
  retour: string
}

/**
 * Transport du retour du fournisseur, propre à la plateforme :
 * - portail web : redirection de la page entière, retour sur la même adresse ;
 * - client desktop : navigateur du système et redirection vers l'interface de bouclage (ACC-10).
 */
export interface TransportConnexion {
  /** Adresse de redirection à déclarer dans la demande. */
  preparer(): Promise<string>
  /**
   * Lance l'autorisation. Renvoie la chaîne de requête du retour (desktop) ou null quand la page
   * quitte l'application (web : le retour est repris au chargement suivant par `reprendre`).
   */
  lancer(url: string, demande: DemandeAutorisation): Promise<string | null>
  /** Retour en attente au chargement de la page (web), lu puis effacé ; null sinon. */
  reprendre(): { recherche: string; demande: DemandeAutorisation | null } | null
  /** Adresse où revenir après la fin de session (web), ou null (desktop). */
  retourApresDeconnexion(): string | null
  /** Ouvre la fin de session du fournisseur. */
  deconnecter(url: string): void
}

export interface DependancesSession {
  config: ConfigOidc
  fetch: (url: string, init?: RequestInit) => Promise<Response>
  transport: TransportConnexion
  maintenant?: () => number
  planifier?: (action: () => void, delai: number) => unknown
  annuler?: (minuterie: unknown) => void
  crypto?: Crypto
  /**
   * Attente maximale de la découverte et de l'échange du code, à « Se connecter » comme au retour du fournisseur, où
   * l'application attend ces deux réponses pour se monter. Le renouvellement des jetons n'y est pas soumis.
   */
  delaiMs?: number
  /** Appelé à chaque changement d'état, avec un message à afficher le cas échéant. */
  surEtat?: (etat: EtatSession, message: string | null) => void
}

export class GestionnaireSession {
  #dependances: DependancesSession
  #maintenant: () => number
  #planifier: (action: () => void, delai: number) => unknown
  #annuler: (minuterie: unknown) => void
  #crypto: Crypto
  #delaiMs: number
  #decouverte: Decouverte | null = null
  #jetons: Jetons | null = null
  #minuterie: unknown = null
  #etat: EtatSession = 'ANONYME'
  #message: string | null = null
  /** Numéro de la tentative de connexion en cours : une relance ou une déconnexion rend caduque la précédente. */
  #tentative = 0

  constructor(dependances: DependancesSession) {
    this.#dependances = dependances
    this.#maintenant = dependances.maintenant ?? (() => Date.now())
    this.#planifier = dependances.planifier ?? ((action, delai) => setTimeout(action, delai))
    this.#annuler = dependances.annuler ?? ((minuterie) => clearTimeout(minuterie as ReturnType<typeof setTimeout>))
    this.#crypto = dependances.crypto ?? globalThis.crypto
    this.#delaiMs = dependances.delaiMs ?? DELAI_APPEL_MS
  }

  get etat(): EtatSession {
    return this.#etat
  }

  get message(): string | null {
    return this.#message
  }

  /** Jeton d'accès s'il est encore valide, sinon null (ACC-09-S1). */
  jetonAcces(): string | null {
    return jetonValide(this.#jetons, this.#maintenant()) ? this.#jetons!.acces : null
  }

  /**
   * Démarre la connexion pour revenir ensuite sur la vue `retour` (ACC-07-S1).
   * Renvoie la vue à afficher quand la connexion aboutit dans la même page (desktop), sinon null.
   */
  async seConnecter(retour: string): Promise<string | null> {
    this.#tentative += 1
    const caduque = this.#suivreTentative()
    // Hors contexte sécurisé (page HTTP hors de l'hôte), le navigateur ne fournit pas crypto.subtle,
    // requis par le défi PKCE : aucune requête ne part vers le fournisseur (ACC-16-S1).
    if (!this.#crypto?.subtle) {
      this.#changer('ERREUR', MESSAGE_ADRESSE_NON_SECURISEE)
      return null
    }
    this.#changer('CONNEXION_EN_COURS', null)
    let demande: DemandeAutorisation
    let url: string
    try {
      const decouverte = await this.#decouvrir()
      const verificateur = aleatoire(32, this.#crypto)
      demande = {
        state: aleatoire(32, this.#crypto),
        verificateur,
        redirectUri: await this.#dependances.transport.preparer(),
        retour: cheminInterne(retour),
      }
      url = construireUrlAutorisation({
        pointAutorisation: decouverte.authorization_endpoint,
        clientId: this.#dependances.config.clientId,
        redirectUri: demande.redirectUri,
        portee: this.#dependances.config.portee,
        state: demande.state,
        defi: await defiPkce(verificateur, this.#crypto),
      })
    } catch {
      if (!caduque()) this.#changer('ERREUR', 'Fournisseur d’identité injoignable. Réessayez plus tard.')
      return null
    }
    if (caduque()) return null
    let recherche: string | null
    try {
      recherche = await this.#dependances.transport.lancer(url, demande)
    } catch {
      // Une connexion relancée entre-temps ferme l'écoute précédente : son échec n'est pas affiché. Le client desktop ne
      // distingue pas ses causes à l'IHM (adresse refusée, abandon, délai) : le message les nomme, et la boîte du desktop
      // précise un refus d'adresse.
      if (!caduque()) this.#changer('ERREUR', MESSAGE_LANCEMENT_ECHOUE)
      return null
    }
    if (recherche === null || caduque()) return null
    return this.terminer(recherche, demande)
  }

  /** Reprend, au chargement de la page, un retour du fournisseur laissé dans l'adresse (web). */
  async reprendre(): Promise<string | null> {
    const enAttente = this.#dependances.transport.reprendre()
    if (!enAttente) return null
    if (!enAttente.demande) {
      this.#changer('ERREUR', 'Retour de connexion inattendu : aucune connexion n’était en cours.')
      return null
    }
    return this.terminer(enAttente.recherche, enAttente.demande)
  }

  /**
   * Vérifie le retour (state), échange le code contre les jetons avec le vérificateur PKCE et
   * planifie le renouvellement. Renvoie la vue à afficher, ou null en cas d'échec ou si la tentative est devenue caduque
   * pendant l'échange (relance, déconnexion) : son issue ne change alors rien.
   */
  async terminer(recherche: string, demande: DemandeAutorisation): Promise<string | null> {
    const retour = lireRetour(recherche, demande.state, this.#decouverte?.issuer ?? this.#dependances.config.emetteur)
    if (retour.type === 'refus') {
      this.#changer('REFUSEE', messageRefus(retour.erreur))
      return null
    }
    if (retour.type !== 'code') {
      // state absent ou différent : aucun échange de code (ACC-07-S3).
      this.#changer('ERREUR', 'Retour de connexion invalide : la demande a été ignorée.')
      return null
    }
    const caduque = this.#suivreTentative()
    try {
      const decouverte = await this.#decouvrir()
      const jetons = await this.#demanderJetons(decouverte.token_endpoint, corpsEchangeCode({
        code: retour.code,
        redirectUri: demande.redirectUri,
        clientId: this.#dependances.config.clientId,
        verificateur: demande.verificateur,
      }), AbortSignal.timeout(this.#delaiMs))
      if (caduque()) return null
      this.#installer(jetons)
      this.#changer('CONNECTE', null)
      return cheminInterne(demande.retour)
    } catch {
      if (caduque()) return null
      this.#oublier()
      this.#changer('ERREUR', 'La connexion n’a pas pu aboutir auprès du fournisseur d’identité.')
      return null
    }
  }

  /**
   * Renouvelle les jetons ; en cas d'échec, la session passe à l'état expiré (ACC-08-S3). La réponse arrivée après que
   * les jetons renouvelés ont été oubliés ou remplacés ne change rien (ACC-08-S4).
   */
  async renouveler(): Promise<boolean> {
    const renouveles = this.#jetons
    const renouvellement = renouveles?.renouvellement
    if (!renouvellement || !this.#decouverte) {
      this.expirer()
      return false
    }
    try {
      const jetons = await this.#demanderJetons(this.#decouverte.token_endpoint, corpsRenouvellement({
        renouvellement,
        clientId: this.#dependances.config.clientId,
      }))
      if (this.#jetons !== renouveles) return false
      // Le fournisseur peut ne pas renvoyer de nouveau jeton d'identité ou de renouvellement.
      this.#installer({
        ...jetons,
        renouvellement: jetons.renouvellement ?? renouvellement,
        identite: jetons.identite ?? this.#jetons?.identite ?? null,
      })
      return true
    } catch {
      if (this.#jetons === renouveles) this.expirer()
      return false
    }
  }

  /** La session n'est plus valide (renouvellement refusé, API qui répond 401) : jetons oubliés. */
  expirer(): void {
    const etaitConnecte = this.#etat === 'CONNECTE'
    this.#oublier()
    if (etaitConnecte) this.#changer('EXPIREE', 'Votre session a expiré. Reconnectez-vous pour continuer.')
  }

  /** Déconnexion : jetons oubliés, connexion en cours abandonnée, puis fin de session chez le fournisseur (ACC-08-S4). */
  deconnecter(): void {
    this.#tentative += 1
    const identite = this.#jetons?.identite ?? null
    this.#oublier()
    this.#changer('ANONYME', null)
    const url = construireUrlDeconnexion({
      pointFinSession: this.#decouverte?.end_session_endpoint ?? null,
      clientId: this.#dependances.config.clientId,
      jetonIdentite: identite,
      retourApresDeconnexion: this.#dependances.transport.retourApresDeconnexion(),
    })
    if (url) this.#dependances.transport.deconnecter(url)
  }

  /** Retient la tentative en cours ; la fonction rendue dit si elle est devenue caduque depuis. */
  #suivreTentative(): () => boolean {
    const tentative = this.#tentative
    return () => tentative !== this.#tentative
  }

  async #decouvrir(): Promise<Decouverte> {
    if (this.#decouverte) return this.#decouverte
    const emetteur = normaliserEmetteur(this.#dependances.config.emetteur)
    const reponse = await this.#dependances.fetch(`${emetteur}/.well-known/openid-configuration`, {
      headers: { Accept: 'application/json' },
      signal: AbortSignal.timeout(this.#delaiMs),
    })
    if (!reponse.ok) throw new Error(`découverte : ${reponse.status}`)
    this.#decouverte = lireDecouverte(await reponse.json(), emetteur)
    return this.#decouverte
  }

  /**
   * Sans `signal`, la demande attend la réponse : un renouvellement abandonné ferait expirer une session dont le jeton
   * d'accès reste valide.
   */
  async #demanderJetons(point: string, corps: URLSearchParams, signal?: AbortSignal): Promise<Jetons> {
    const reponse = await this.#dependances.fetch(point, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded', Accept: 'application/json' },
      body: corps.toString(),
      // Aucun cookie : le client public s'authentifie par le vérificateur PKCE seul.
      credentials: 'omit',
      signal,
    })
    if (!reponse.ok) throw new Error(`jetons : ${reponse.status}`)
    return lireReponseJetons(await reponse.json(), this.#maintenant())
  }

  #installer(jetons: Jetons): void {
    this.#jetons = jetons
    if (this.#minuterie !== null) this.#annuler(this.#minuterie)
    this.#minuterie = this.#planifier(() => {
      this.#minuterie = null
      void this.renouveler()
    }, delaiRenouvellement(jetons.expireLe, this.#maintenant()))
  }

  #oublier(): void {
    this.#jetons = null
    if (this.#minuterie !== null) this.#annuler(this.#minuterie)
    this.#minuterie = null
  }

  #changer(etat: EtatSession, message: string | null): void {
    this.#etat = etat
    this.#message = message
    this.#dependances.surEtat?.(etat, message)
  }
}
