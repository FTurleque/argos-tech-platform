// Session OIDC de l'IHM (gestionnaire.ts, changement connecter-ihm-oidc : ACC-07, ACC-08).
// Le fournisseur d'identité est simulé en mémoire (découverte, point de jetons) : aucune requête
// réseau. Les minuteries et l'horloge sont injectées.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { createHash } from 'node:crypto'
import { GestionnaireSession } from '../src/session/gestionnaire.ts'
import { ConfigurationIndisponible, lireConfigurationOidc } from '../src/session/configuration.ts'
import { DELAI_APPEL_MS } from '../src/api/delais.ts'

const EMETTEUR = 'http://kc.test/realms/argos'

/** Échange d'un code : le vérificateur PKCE et l'adresse de retour doivent être ceux de la demande. */
function echangerCode(simule, parametres) {
  const attendu = simule.codes.get(parametres.get('code'))
  const defi = createHash('sha256').update(parametres.get('code_verifier') ?? '').digest('base64url')
  if (!attendu || attendu.defi !== defi || attendu.redirectUri !== parametres.get('redirect_uri')) {
    return reponse(400, { error: 'invalid_grant' })
  }
  simule.codes.delete(parametres.get('code'))
  return reponse(200, simule.jetons())
}

/** Renouvellement : refusé, ou des jetons sans jeton d'identité. */
function renouvelerJetons(simule) {
  if (simule.renouvellementRefuse) return reponse(400, { error: 'invalid_grant' })
  return reponse(200, { ...simule.jetons(), id_token: undefined })
}

/** Point de jetons du fournisseur, selon le type d'octroi demandé. */
function pointDeJetons(simule, parametres) {
  if (parametres.get('grant_type') === 'authorization_code') return echangerCode(simule, parametres)
  if (parametres.get('grant_type') === 'refresh_token') return renouvelerJetons(simule)
  return reponse(404, {})
}

/** Fournisseur simulé : vérifie PKCE comme Keycloak et émet des jetons numérotés. */
function fournisseur() {
  const simule = {
    codes: new Map(),
    appels: [],
    emis: 0,
    renouvellementRefuse: false,
    decouverteEnPanne: false,
    async fetch(url, init = {}) {
      simule.appels.push({ url, init })
      if (url === `${EMETTEUR}/.well-known/openid-configuration`) {
        if (simule.decouverteEnPanne) return reponse(503, {})
        return reponse(200, {
          issuer: EMETTEUR,
          authorization_endpoint: `${EMETTEUR}/auth`,
          token_endpoint: `${EMETTEUR}/token`,
          end_session_endpoint: `${EMETTEUR}/logout`,
        })
      }
      if (url === `${EMETTEUR}/token`) return pointDeJetons(simule, new URLSearchParams(init.body))
      return reponse(404, {})
    },
    jetons() {
      simule.emis += 1
      return {
        access_token: `acces-${simule.emis}`, refresh_token: `renouv-${simule.emis}`, id_token: `id-${simule.emis}`,
        expires_in: 600, token_type: 'Bearer',
      }
    },
    /** Autorise la demande contenue dans l'URL et renvoie la chaîne de requête du retour. */
    autoriser(url, { state } = {}) {
      const adresse = new URL(url)
      const code = `code-${simule.codes.size + 1}`
      simule.codes.set(code, { defi: adresse.searchParams.get('code_challenge'), redirectUri: adresse.searchParams.get('redirect_uri') })
      return `?state=${state ?? adresse.searchParams.get('state')}&session_state=x&code=${code}`
    },
  }
  return simule
}

function reponse(status, corps) {
  return { ok: status >= 200 && status < 300, status, json: async () => corps }
}

function installer({ transport, ...options } = {}) {
  const fournisseurSimule = fournisseur()
  const horloge = { instant: 1_000_000, minuteries: [] }
  const etats = []
  const ouvertes = []
  const transportChoisi = transport ?? { ...transportAccorde(fournisseurSimule), deconnecter: (url) => ouvertes.push(url) }
  const session = new GestionnaireSession({
    config: { emetteur: EMETTEUR, clientId: 'argos-ui', portee: 'openid' },
    fetch: fournisseurSimule.fetch,
    transport: transportChoisi,
    maintenant: () => horloge.instant,
    planifier: (action, delai) => {
      const minuterie = { action, delai, active: true }; horloge.minuteries.push(minuterie); return minuterie
    },
    annuler: (minuterie) => { minuterie.active = false },
    surEtat: (etat, message) => etats.push({ etat, message }),
    ...options,
  })
  return { fournisseurSimule, horloge, etats, ouvertes, session }
}

test('ACC-07-S2 : connexion aboutie → jetons en mémoire, vue demandée, renouvellement planifié', async () => {
  const { fournisseurSimule, horloge, etats, session } = installer()
  assert.equal(session.jetonAcces(), null)
  const vue = await session.seConnecter('/alertes/42')
  assert.equal(vue, '/alertes/42')
  assert.equal(session.etat, 'CONNECTE')
  assert.equal(session.jetonAcces(), 'acces-1')
  assert.deepEqual(etats.map((entree) => entree.etat), ['CONNEXION_EN_COURS', 'CONNECTE'])
  const actives = horloge.minuteries.filter((minuterie) => minuterie.active)
  assert.equal(actives.length, 1)
  assert.equal(actives[0].delai, 540_000)
  // L'échange porte le vérificateur PKCE et n'envoie aucun cookie.
  const echange = fournisseurSimule.appels.find((appel) => appel.url.endsWith('/token'))
  assert.match(echange.init.body, /code_verifier=/)
  assert.equal(echange.init.credentials, 'omit')
  // Aucun jeton ni vérificateur dans une adresse appelée.
  for (const appel of fournisseurSimule.appels) assert.doesNotMatch(appel.url, /acces-|code_verifier|renouv-/)
})

test('ACC-07-S3 : un state différent n’échange aucun code et n’ouvre aucune session', async () => {
  const fournisseurSimule = fournisseur()
  const { session, etats } = installer({
    transport: {
      preparer: async () => 'http://127.0.0.1:50123/argos/retour',
      lancer: async (url) => fournisseurSimule.autoriser(url, { state: 'falsifie' }),
      reprendre: () => null,
      retourApresDeconnexion: () => null,
      deconnecter: () => {},
    },
    fetch: fournisseurSimule.fetch,
  })
  assert.equal(await session.seConnecter('/'), null)
  assert.equal(session.etat, 'ERREUR')
  assert.equal(session.jetonAcces(), null)
  assert.equal(fournisseurSimule.appels.some((appel) => appel.url.endsWith('/token')), false)
  assert.match(etats.at(-1).message, /invalide/)
})

test('ACC-07-S4 : refus du fournisseur → état refusé avec un message explicite, aucun jeton', async () => {
  const { session, fournisseurSimule } = installer({
    transport: {
      preparer: async () => 'http://localhost:5173/',
      lancer: async (url) => `?error=access_denied&error_description=texte%20libre&state=${new URL(url).searchParams.get('state')}`,
      reprendre: () => null,
      retourApresDeconnexion: () => null,
      deconnecter: () => {},
    },
  })
  assert.equal(await session.seConnecter('/'), null)
  assert.equal(session.etat, 'REFUSEE')
  assert.equal(session.message, 'Le fournisseur d’identité a refusé la connexion.')
  assert.equal(fournisseurSimule.appels.some((appel) => appel.url.endsWith('/token')), false)
})

test('portail web : le retour repris au chargement est échangé avec la demande enregistrée', async () => {
  const fournisseurSimule = fournisseur()
  let demandeEnregistree = null
  let urlAutorisation = null
  const transport = {
    preparer: async () => 'http://localhost:5173/',
    lancer: async (url, demande) => { demandeEnregistree = demande; urlAutorisation = url; return null },
    reprendre: () => (demandeEnregistree ? { recherche: fournisseurSimule.autoriser(urlAutorisation), demande: demandeEnregistree } : null),
    retourApresDeconnexion: () => 'http://localhost:5173/',
    deconnecter: () => {},
  }
  const avant = installer({ transport, fetch: fournisseurSimule.fetch })
  assert.equal(await avant.session.seConnecter('/affichage'), null)
  assert.equal(avant.session.etat, 'CONNEXION_EN_COURS')
  // Nouvelle page (rechargement) : nouvelle instance, mêmes données transitoires.
  const apres = installer({ transport, fetch: fournisseurSimule.fetch })
  assert.equal(await apres.session.reprendre(), '/affichage')
  assert.equal(apres.session.jetonAcces(), 'acces-1')
})

test('un retour sans demande en cours est refusé', async () => {
  const { session } = installer({
    transport: {
      preparer: async () => '', lancer: async () => null, retourApresDeconnexion: () => null, deconnecter: () => {},
      reprendre: () => ({ recherche: '?code=c&state=s', demande: null }),
    },
  })
  assert.equal(await session.reprendre(), null)
  assert.equal(session.etat, 'ERREUR')
})

test('NOT-10-S6 : le lancement qui échoue (adresse refusée, abandon, délai) nomme ces trois causes, sans les départager', async () => {
  const { session } = installer({
    transport: {
      preparer: async () => 'http://127.0.0.1:41000/',
      lancer: async () => { throw new Error('connexion abandonnée ou expirée') },
      reprendre: () => null, retourApresDeconnexion: () => null, deconnecter: () => {},
    },
  })
  assert.equal(await session.seConnecter('/'), null)
  assert.equal(session.etat, 'ERREUR')
  assert.match(session.message, /adresse de l’émetteur refusée, connexion abandonnée ou délai dépassé/)
  assert.doesNotMatch(session.message, /pas pu être lancée/)
})

const MOTIF_ADRESSE_NON_SECURISEE = /adresse non sécurisée.*https:\/\//

test('ACC-16-S2 : fournisseur injoignable en contexte sécurisé → message du fournisseur, aucune redirection lancée', async () => {
  let lance = false
  const { session, fournisseurSimule } = installer({
    transport: {
      preparer: async () => 'http://localhost:5173/', lancer: async () => { lance = true; return null },
      reprendre: () => null, retourApresDeconnexion: () => null, deconnecter: () => {},
    },
  })
  fournisseurSimule.decouverteEnPanne = true
  assert.equal(await session.seConnecter('/'), null)
  assert.equal(session.etat, 'ERREUR')
  assert.equal(lance, false)
  assert.match(session.message, /Fournisseur d’identité injoignable/)
  assert.doesNotMatch(session.message, MOTIF_ADRESSE_NON_SECURISEE)
})

test('ACC-16-S1 : sans crypto.subtle (page HTTP hors de l’hôte) → message d’adresse non sécurisée, aucune requête', async () => {
  const appelsTransport = []
  // Hors contexte sécurisé, le navigateur fournit getRandomValues mais pas subtle.
  const cryptoSansSubtle = { getRandomValues: (tableau) => globalThis.crypto.getRandomValues(tableau) }
  const { session, fournisseurSimule, etats } = installer({
    crypto: cryptoSansSubtle,
    transport: {
      preparer: async () => { appelsTransport.push('preparer'); return 'http://192.168.1.20:8080/' },
      lancer: async () => { appelsTransport.push('lancer'); return null },
      reprendre: () => null, retourApresDeconnexion: () => null, deconnecter: () => {},
    },
  })
  assert.equal(await session.seConnecter('/'), null)
  assert.equal(session.etat, 'ERREUR')
  assert.match(session.message, MOTIF_ADRESSE_NON_SECURISEE)
  assert.doesNotMatch(session.message, /injoignable/)
  assert.equal(etats.at(-1).message, session.message)
  assert.deepEqual(fournisseurSimule.appels, [])
  assert.deepEqual(appelsTransport, [])
})

test('ACC-08-S2 : la minuterie renouvelle les jetons avant expiration et en planifie une autre', async () => {
  const { session, horloge } = installer()
  await session.seConnecter('/')
  horloge.instant += 540_000
  const premiere = horloge.minuteries.find((minuterie) => minuterie.active)
  premiere.active = false // une minuterie échue n'est plus active
  premiere.action()
  // Le renouvellement est asynchrone (réponse simulée) : quelques tours de boucle suffisent.
  for (let tour = 0; tour < 5; tour += 1) await new Promise((resoudre) => setImmediate(resoudre))
  assert.equal(session.jetonAcces(), 'acces-2')
  assert.equal(session.etat, 'CONNECTE')
  assert.equal(horloge.minuteries.filter((minuterie) => minuterie.active).length, 1)
})

test('ACC-08-S3 : renouvellement refusé → session expirée, jetons oubliés', async () => {
  const { session, fournisseurSimule, etats } = installer()
  await session.seConnecter('/')
  fournisseurSimule.renouvellementRefuse = true
  assert.equal(await session.renouveler(), false)
  assert.equal(session.etat, 'EXPIREE')
  assert.equal(session.jetonAcces(), null)
  assert.match(etats.at(-1).message, /expiré/)
})

test('un jeton arrivé à expiration n’est plus fourni, même sans renouvellement', async () => {
  const { session, horloge } = installer()
  await session.seConnecter('/')
  horloge.instant += 600_000
  assert.equal(session.jetonAcces(), null)
})

test('ACC-09-S3 : un 401 de l’API (expirer) oublie les jetons et signale la session expirée', async () => {
  const { session, horloge } = installer()
  await session.seConnecter('/')
  session.expirer()
  assert.equal(session.etat, 'EXPIREE')
  assert.equal(session.jetonAcces(), null)
  assert.equal(horloge.minuteries.filter((minuterie) => minuterie.active).length, 0)
  // Sans session ouverte, expirer ne change rien.
  session.expirer()
  assert.equal(session.etat, 'EXPIREE')
})

test('ACC-08-S4 : déconnexion → jetons oubliés, fin de session du fournisseur ouverte', async () => {
  const { session, ouvertes, horloge } = installer()
  await session.seConnecter('/')
  session.deconnecter()
  assert.equal(session.etat, 'ANONYME')
  assert.equal(session.jetonAcces(), null)
  assert.equal(horloge.minuteries.filter((minuterie) => minuterie.active).length, 0)
  assert.equal(ouvertes.length, 1)
  const url = new URL(ouvertes[0])
  assert.equal(url.origin + url.pathname, `${EMETTEUR}/logout`)
  assert.equal(url.searchParams.get('id_token_hint'), 'id-1')
})

test('l’instance n’expose aucun jeton par ses propriétés', async () => {
  const { session } = installer()
  await session.seConnecter('/')
  assert.doesNotMatch(JSON.stringify(session), /acces-|renouv-|id-1/)
  assert.deepEqual(Object.keys(session), [])
})

test('desktop : une connexion relancée rend caduque la précédente sans afficher d’erreur', async () => {
  const fournisseurSimule = fournisseur()
  const attentes = []
  const { session, etats } = installer({
    transport: {
      preparer: async () => {
        // Comme le processus principal : une nouvelle écoute ferme la précédente (retour null).
        attentes.splice(0).forEach((attente) => attente.resoudre(null))
        return 'http://127.0.0.1:50123/argos/retour'
      },
      lancer: (url) => new Promise((resoudre) => attentes.push({ url, resoudre })),
      reprendre: () => null,
      retourApresDeconnexion: () => null,
      deconnecter: () => {},
    },
    fetch: fournisseurSimule.fetch,
  })
  const enAttente = async () => {
    for (let tour = 0; tour < 200 && attentes.length === 0; tour += 1) await new Promise((resoudre) => setTimeout(resoudre, 1))
    assert.equal(attentes.length, 1, 'une seule autorisation en attente')
  }
  const premiere = session.seConnecter('/alertes')
  await enAttente()
  const seconde = session.seConnecter('/recherche')
  assert.equal(await premiere, null)
  await enAttente()
  assert.equal(session.etat, 'CONNEXION_EN_COURS')
  assert.equal(etats.some((entree) => entree.etat === 'ERREUR'), false)
  const courante = attentes.at(-1)
  courante.resoudre(fournisseurSimule.autoriser(courante.url))
  assert.equal(await seconde, '/recherche')
  assert.equal(session.etat, 'CONNECTE')
})

test('RFC 9207 : un retour annonçant un autre émetteur n’échange aucun code', async () => {
  const fournisseurSimule = fournisseur()
  const { session } = installer({
    transport: {
      preparer: async () => 'http://127.0.0.1:50123/argos/retour',
      lancer: async (url) => `${fournisseurSimule.autoriser(url)}&iss=${encodeURIComponent('http://autre.test/realms/argos')}`,
      reprendre: () => null,
      retourApresDeconnexion: () => null,
      deconnecter: () => {},
    },
    fetch: fournisseurSimule.fetch,
  })
  assert.equal(await session.seConnecter('/'), null)
  assert.equal(session.etat, 'ERREUR')
  assert.equal(fournisseurSimule.appels.some((appel) => appel.url.endsWith('/token')), false)
})

// ACC-11, ACC-11-S3 : l'émetteur et le client viennent de la réponse publique du serveur, sans valeur de repli.
const SERVEUR = 'https://argos.test'

/** Serveur simulé : renvoie le statut et le corps donnés pour l'identité du serveur. */
function serveurIdentite(statut, corps) {
  const appels = []
  const fetcher = async (url, init) => {
    appels.push({ url, init })
    if (corps instanceof Error) throw corps
    return new Response(typeof corps === 'string' ? corps : JSON.stringify(corps), { status: statut })
  }
  return { fetcher, appels }
}

test("la configuration OIDC est lue dans l'identité publique du serveur", async () => {
  const { fetcher, appels } = serveurIdentite(200, {
    application: 'argos-server', version: '1', apiVersion: 'v1',
    oidcIssuer: 'https://auth.exemple.fr/realms/argos', oidcClientId: 'argos-ui',
  })
  const config = await lireConfigurationOidc(fetcher, SERVEUR)
  assert.deepEqual(config, { emetteur: 'https://auth.exemple.fr/realms/argos', clientId: 'argos-ui', portee: 'openid' })
  assert.equal(appels.length, 1)
  assert.equal(appels[0].url, `${SERVEUR}/api/v1/system/info`)
  assert.equal(appels[0].init.headers.Authorization, undefined, 'la lecture se fait sans jeton')
})

test('un autre émetteur configuré sur le serveur est repris sans reconstruction', async () => {
  const lire = (emetteur) => lireConfigurationOidc(
    serveurIdentite(200, { oidcIssuer: emetteur, oidcClientId: 'argos-ui' }).fetcher, SERVEUR)
  assert.equal((await lire('https://premier.test/realms/argos')).emetteur, 'https://premier.test/realms/argos')
  assert.equal((await lire('https://second.test/realms/argos')).emetteur, 'https://second.test/realms/argos')
})

test("sans réponse valable, la configuration est indisponible et aucun repli vers localhost n'existe", async () => {
  const echecs = [
    serveurIdentite(200, new TypeError('réseau coupé')),
    serveurIdentite(503, {}),
    serveurIdentite(200, 'pas du JSON'),
    serveurIdentite(200, { application: 'argos-server' }),
    serveurIdentite(200, { oidcIssuer: '  ', oidcClientId: 'argos-ui' }),
    serveurIdentite(200, { oidcIssuer: 'https://auth.test/realms/argos' }),
  ]
  for (const { fetcher } of echecs) {
    await assert.rejects(lireConfigurationOidc(fetcher, SERVEUR), (erreur) => {
      assert.ok(erreur instanceof ConfigurationIndisponible)
      assert.ok(!String(erreur.message).includes('localhost'))
      return true
    })
  }
})

/** Au-delà, le serveur muet raccroche de lui-même : la requête n'a pas été interrompue, et le test échoue. */
const SILENCE_MAXIMAL_MS = 1000

/**
 * Serveur qui accepte la requête et ne répond jamais. Comme une connexion ouverte, son attente retient Node, que la
 * minuterie d'`AbortSignal.timeout` ne retient pas.
 */
function serveurMuet(_url, init) {
  return new Promise((_resoudre, rejeter) => {
    const raccrochage = setTimeout(() => rejeter(new Error('requête jamais interrompue')), SILENCE_MAXIMAL_MS)
    init.signal?.addEventListener('abort', () => {
      clearTimeout(raccrochage)
      rejeter(init.signal.reason)
    })
  })
}

test('un serveur qui ne répond pas rend la configuration indisponible une fois le délai écoulé', async () => {
  await assert.rejects(lireConfigurationOidc(serveurMuet, SERVEUR, 20), (erreur) => {
    assert.ok(erreur instanceof ConfigurationIndisponible)
    assert.equal(erreur.message, 'serveur injoignable')
    assert.equal(erreur.cause?.name, 'TimeoutError')
    return true
  })
})

// ACC-07, ACC-08 : fournisseur muet ou lent, et réponses devenues sans objet.
const DELAI_COURT_MS = 20

/** Retour en attente au chargement de la page, avec la demande qui l'a précédé. */
const RETOUR_EN_ATTENTE = {
  recherche: '?code=code-1&state=etat',
  demande: { state: 'etat', verificateur: 'verificateur', redirectUri: 'http://localhost:5173/', retour: '/alertes' },
}

/** Transport dont l'autorisation est accordée par `fournisseurSimule`, sans quitter la page. */
function transportAccorde(fournisseurSimule, retourEnAttente = null) {
  return {
    preparer: async () => 'http://127.0.0.1:50123/argos/retour',
    lancer: async (url) => fournisseurSimule.autoriser(url),
    reprendre: () => retourEnAttente,
    retourApresDeconnexion: () => null,
    deconnecter: () => {},
  }
}

/** Session au délai court dont les adresses finissant par `adresseMuette` ne répondent jamais. */
function sessionAvecFournisseurMuet(adresseMuette, retourEnAttente = null) {
  const fournisseurSimule = fournisseur()
  const interruptions = []
  const { session } = installer({
    delaiMs: DELAI_COURT_MS,
    transport: transportAccorde(fournisseurSimule, retourEnAttente),
    fetch: (url, init) => {
      if (!url.endsWith(adresseMuette)) return fournisseurSimule.fetch(url, init)
      return serveurMuet(url, init).catch((raison) => {
        interruptions.push(raison.name)
        throw raison
      })
    },
  })
  return { session, interruptions }
}

const ATTENTES_DU_RETOUR = [
  ['de la découverte', '/.well-known/openid-configuration'],
  ['de l’échange du code', '/token'],
]

for (const [etape, adresseMuette] of ATTENTES_DU_RETOUR) {
  test(`ACC-07 : au retour du fournisseur, l’attente sans réponse ${etape} est abandonnée et l’échec signalé`, async () => {
    const { session, interruptions } = sessionAvecFournisseurMuet(adresseMuette, RETOUR_EN_ATTENTE)
    assert.equal(await session.reprendre(), null)
    assert.deepEqual(interruptions, ['TimeoutError'])
    assert.equal(session.etat, 'ERREUR')
    assert.match(session.message, /n’a pas pu aboutir/)
  })
}

test('ACC-07 : sans délai injecté, la découverte et l’échange du code sont chacun bornés par le délai d’appel', async (contexte) => {
  const bornes = contexte.mock.method(AbortSignal, 'timeout')
  const { session } = installer()
  await session.seConnecter('/')
  assert.deepEqual(bornes.mock.calls.map((appel) => appel.arguments), [[DELAI_APPEL_MS], [DELAI_APPEL_MS]])
})

test('ACC-07 : « Se connecter » abandonne une découverte sans réponse et dit le fournisseur injoignable', async () => {
  const { session, interruptions } = sessionAvecFournisseurMuet('/.well-known/openid-configuration')
  assert.equal(await session.seConnecter('/'), null)
  assert.deepEqual(interruptions, ['TimeoutError'])
  assert.match(session.message, /injoignable/)
})

/**
 * Session dont la première demande de jetons du type `typeDeDemande` est retenue : `demandee` aboutit quand elle part,
 * `liberer` la laisse suivre son cours, ou la fait refuser avec le statut donné.
 */
function sessionRetenant(typeDeDemande, options = {}) {
  const fournisseurSimule = fournisseur()
  const retenue = Promise.withResolvers()
  const demandee = Promise.withResolvers()
  let aRetenir = true
  const installee = installer({
    transport: transportAccorde(fournisseurSimule),
    fetch: async (url, init = {}) => {
      if (!aRetenir || new URLSearchParams(init.body).get('grant_type') !== typeDeDemande) return fournisseurSimule.fetch(url, init)
      aRetenir = false
      init.signal?.addEventListener('abort', () => retenue.reject(init.signal.reason))
      demandee.resolve()
      const statutImpose = await retenue.promise
      return statutImpose ? reponse(statutImpose, {}) : fournisseurSimule.fetch(url, init)
    },
    ...options,
  })
  return { ...installee, demandee: demandee.promise, liberer: (statutImpose) => retenue.resolve(statutImpose) }
}

const minuteriesActives = (horloge) => horloge.minuteries.filter((minuterie) => minuterie.active).length

test('ACC-08-S2 : un renouvellement plus lent que le délai de connexion n’est pas abandonné', async () => {
  const { session, liberer } = sessionRetenant('refresh_token', { delaiMs: DELAI_COURT_MS })
  await session.seConnecter('/')
  const renouvellement = session.renouveler()
  await new Promise((resoudre) => setTimeout(resoudre, DELAI_COURT_MS * 5))
  liberer()
  assert.equal(await renouvellement, true)
  assert.equal(session.etat, 'CONNECTE')
  assert.equal(session.jetonAcces(), 'acces-2')
})

test('ACC-08-S4 : un renouvellement qui répond après la déconnexion ne réinstalle aucun jeton', async () => {
  const { session, horloge, demandee, liberer } = sessionRetenant('refresh_token')
  await session.seConnecter('/')
  const renouvellement = session.renouveler()
  await demandee
  session.deconnecter()
  liberer()
  assert.equal(await renouvellement, false)
  assert.equal(session.etat, 'ANONYME')
  assert.equal(session.jetonAcces(), null)
  assert.equal(minuteriesActives(horloge), 0)
})

test('ACC-08-S3 : un renouvellement refusé après une reconnexion laisse la nouvelle session ouverte', async () => {
  const { session, demandee, liberer } = sessionRetenant('refresh_token')
  await session.seConnecter('/')
  const renouvellement = session.renouveler()
  await demandee
  session.expirer()
  await session.seConnecter('/')
  liberer(400)
  assert.equal(await renouvellement, false)
  assert.equal(session.etat, 'CONNECTE')
  assert.equal(session.jetonAcces(), 'acces-2')
})

test('ACC-09-S3 : un renouvellement qui répond après l’expiration ne réinstalle aucun jeton', async () => {
  const { session, horloge, demandee, liberer } = sessionRetenant('refresh_token')
  await session.seConnecter('/')
  const renouvellement = session.renouveler()
  await demandee
  session.expirer()
  liberer()
  assert.equal(await renouvellement, false)
  assert.equal(session.etat, 'EXPIREE')
  assert.equal(session.jetonAcces(), null)
  assert.equal(minuteriesActives(horloge), 0)
})

test('ACC-08-S4 : un renouvellement accordé après une reconnexion laisse la nouvelle session intacte', async () => {
  const { session, horloge, demandee, liberer } = sessionRetenant('refresh_token')
  await session.seConnecter('/')
  const renouvellement = session.renouveler()
  await demandee
  session.deconnecter()
  await session.seConnecter('/')
  liberer()
  assert.equal(await renouvellement, false)
  assert.equal(session.etat, 'CONNECTE')
  assert.equal(session.jetonAcces(), 'acces-2')
  assert.equal(minuteriesActives(horloge), 1)
})

const ISSUES_DE_LA_TENTATIVE_REMPLACEE = [
  ['refusé', 400],
  ['accordé', undefined],
]

for (const [issue, statutImpose] of ISSUES_DE_LA_TENTATIVE_REMPLACEE) {
  test(`ACC-07 : l’échange ${issue} d’une tentative remplacée ne touche pas la session ouverte ensuite`, async () => {
    const { session, horloge, demandee, liberer } = sessionRetenant('authorization_code')
    const remplacee = session.seConnecter('/alertes')
    await demandee
    assert.equal(await session.seConnecter('/recherche'), '/recherche')
    liberer(statutImpose)
    assert.equal(await remplacee, null)
    assert.equal(session.etat, 'CONNECTE')
    assert.equal(session.jetonAcces(), 'acces-1')
    assert.equal(minuteriesActives(horloge), 1)
  })
}

for (const [issue, statutImpose] of ISSUES_DE_LA_TENTATIVE_REMPLACEE) {
  test(`ACC-08-S4 : un échange ${issue} après la déconnexion n’ouvre aucune session`, async () => {
    const { session, horloge, demandee, liberer } = sessionRetenant('authorization_code')
    const connexion = session.seConnecter('/alertes')
    await demandee
    session.deconnecter()
    liberer(statutImpose)
    assert.equal(await connexion, null)
    assert.equal(session.etat, 'ANONYME')
    assert.equal(session.jetonAcces(), null)
    assert.equal(minuteriesActives(horloge), 0)
  })
}

test('ACC-08-S4 : une autorisation accordée après la déconnexion n’échange aucun code', async () => {
  const fournisseurSimule = fournisseur()
  const autorisation = Promise.withResolvers()
  const lancee = Promise.withResolvers()
  const { session } = installer({
    transport: {
      ...transportAccorde(fournisseurSimule),
      lancer: (url) => {
        lancee.resolve(url)
        return autorisation.promise
      },
    },
    fetch: fournisseurSimule.fetch,
  })
  const connexion = session.seConnecter('/alertes')
  const url = await lancee.promise
  session.deconnecter()
  autorisation.resolve(fournisseurSimule.autoriser(url))
  assert.equal(await connexion, null)
  assert.equal(session.etat, 'ANONYME')
  assert.equal(fournisseurSimule.appels.some((appel) => appel.url.endsWith('/token')), false)
})
