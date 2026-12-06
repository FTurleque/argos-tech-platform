// Sortie de l'état connecté, refus de compte (ACC-08-S4, ACC-09-S3, ACC-09-S4) et réponses arrivées après la session :
// l'application entière, avec son `RouterView` et la garde de `installerSession`, à travers `session.ts` et un
// fournisseur simulé.
// Premier import : le pont desktop doit exister avant le chargement des modules de l'IHM.
import './pont-desktop-factice'
import type { VueWrapper } from '@vue/test-utils'
import { beforeEach, describe, expect, test, vi as simulation } from 'vitest'
import { createMemoryHistory, createWebHashHistory, type Router, type RouterHistory } from 'vue-router'
import { appelerApi, fetchMoi } from '../../src/api/client'
import { etatPoste } from '../../src/contenu/suivi-poste'
import { etatSession, seConnecter, seDeconnecter } from '../../src/session/session'
import { COMPTE, LECTURES, monterApplication, repartirDeconnecte, simulerInstance, verifierFocusSurTitre } from './application'
import { EMETTEUR } from './fournisseur-factice'
import { attendre, cliquer, erreurApi, retenirReponse, soumettre, type ReponseSimulee } from './support'

/** Application montée, session ouverte sur la vue demandée. */
async function ouvrirApplication(vue: string, historique?: RouterHistory): Promise<{ wrapper: VueWrapper; router: Router }> {
  const { wrapper, router } = await monterApplication('/a-propos', historique)
  const destination = await seConnecter(vue)
  await router.replace(destination ?? '/a-propos')
  await attendre()
  return { wrapper, router }
}

const REFUS_DE_COMPTE = erreurApi(403, 'Sur invitation.', 'INSCRIPTION_SUR_INVITATION')

/** Application montée, session ouverte par une personne sans compte ARGOS : l'écran de refus est affiché. */
async function ouvrirSurRefusDeCompte(): Promise<{ wrapper: VueWrapper; router: Router }> {
  simulerInstance({ ...LECTURES, 'GET /api/v1/moi': REFUS_DE_COMPTE })
  const application = await ouvrirApplication('/veille')
  expect(application.router.currentRoute.value.name).toBe('compte-non-cree')
  return application
}

function placerLeFocus(wrapper: VueWrapper, selecteur: string): Element {
  const element = wrapper.get(selecteur).element as HTMLElement
  element.focus()
  expect(document.activeElement).toBe(element)
  return element
}

const seDeconnecterParLeBouton = (wrapper: VueWrapper): Promise<void> => cliquer(wrapper, '.session button')

const verifierFocusSurTitreConnexion = (wrapper: VueWrapper): void => verifierFocusSurTitre(wrapper, 'Connexion')

function verifierTitreSansFocus(wrapper: VueWrapper): void {
  expect(document.activeElement).not.toBe(wrapper.get('main h1').element)
}

/**
 * Le titre porte l'état « session expirée » en description : l'annonce du focus le dit. Aucun élément désigné n'est un
 * `output`, dont le nom se calcule depuis ses étiquettes et non depuis son texte (HTML-AAM).
 */
function verifierExpirationDecriteParLeTitre(wrapper: VueWrapper): void {
  const identifiants = wrapper.get('main h1').attributes('aria-describedby')?.split(' ') ?? []
  const designes = identifiants.map((identifiant) => wrapper.get(`#${identifiant}`))
  expect(designes.map((element) => element.element.tagName)).not.toContain('OUTPUT')
  const description = designes.map((element) => element.text()).join(' ')
  expect(description).toContain('Session expirée')
  expect(description).toContain('Votre session a expiré.')
}

/** Réponse 401 reçue alors que la vue est affichée. */
async function expirerLaSession(): Promise<void> {
  simulerInstance({ ...LECTURES, 'GET /api/v1/moi': erreurApi(401, 'Jeton refusé.') })
  await expect(fetchMoi()).rejects.toThrow('Jeton refusé.')
  await attendre()
}

let finDeSession: Awaited<ReturnType<typeof repartirDeconnecte>>

beforeEach(async () => {
  finDeSession = await repartirDeconnecte()
})

describe('déconnexion', () => {
  test('ACC-08-S4 : depuis « Ma veille », l’écran de connexion remplace la veille du compte', async () => {
    const { wrapper, router } = await ouvrirApplication('/veille')
    expect(wrapper.text()).toContain('Avis suivi par Alice')

    await seDeconnecterParLeBouton(wrapper)

    expect(router.currentRoute.value.name).toBe('connexion')
    expect(wrapper.get('main h1').text()).toBe('Connexion')
    expect(wrapper.text()).not.toContain('Avis suivi par Alice')
    expect(finDeSession).toHaveBeenCalledExactlyOnceWith(expect.stringContaining(`${EMETTEUR}/logout`), '_blank', 'noopener')
  })

  test.each(['/recherche', '/a-propos'])('depuis %s, la connexion ne retient aucune vue du compte déconnecté', async (vue) => {
    const { wrapper, router } = await ouvrirApplication(vue)

    await seDeconnecterParLeBouton(wrapper)

    expect(router.currentRoute.value.name).toBe('connexion')
    expect(router.currentRoute.value.query).toEqual({})
  })

  test('le retour arrière ne ramène pas à la vue quittée', async () => {
    const { wrapper, router } = await ouvrirApplication('/recherche')
    await seDeconnecterParLeBouton(wrapper)

    router.back()
    await attendre()

    expect(router.currentRoute.value.fullPath).toBe('/connexion')
  })

  test('ACC-09-S4 : depuis l’écran « aucun compte », la déconnexion ouvre la connexion', async () => {
    const { wrapper, router } = await ouvrirSurRefusDeCompte()

    await cliquer(wrapper, 'main button')

    expect(router.currentRoute.value.name).toBe('connexion')
  })
})

describe('focus après la déconnexion', () => {
  // « /connexion » : l'écran de connexion est déjà affiché, la vue n'est pas recréée.
  test.each(['/veille', '/a-propos', '/connexion'])('ACC-08-S4 : depuis %s, le titre de la connexion reçoit le focus', async (vue) => {
    const { wrapper } = await ouvrirApplication(vue)

    await seDeconnecterParLeBouton(wrapper)

    verifierFocusSurTitreConnexion(wrapper)
  })

  test('ACC-08-S4 : le bouton de l’écran « aucun compte » mène aussi le focus au titre de la connexion', async () => {
    const { wrapper } = await ouvrirSurRefusDeCompte()

    await cliquer(wrapper, 'main button')

    verifierFocusSurTitreConnexion(wrapper)
  })

  test('une arrivée sur la connexion sans déconnexion ne déplace pas le focus', async () => {
    const { wrapper, router } = await monterApplication('/recherche')

    expect(router.currentRoute.value.name).toBe('connexion')
    verifierTitreSansFocus(wrapper)
    expect(wrapper.get('main h1').attributes('aria-describedby')).toBeUndefined()
  })

  test('une visite ultérieure de la connexion ne déplace pas le focus', async () => {
    const { wrapper, router } = await ouvrirApplication('/veille')
    await seDeconnecterParLeBouton(wrapper)
    await router.push('/a-propos')

    await router.push('/connexion')
    await attendre()

    verifierTitreSansFocus(wrapper)
  })
})

describe('session expirée', () => {
  test('ACC-09-S3 : un 401 sur « Ma veille » ouvre la connexion avec la vue en retour', async () => {
    simulerInstance({ ...LECTURES, 'GET /api/v1/me/veille': erreurApi(401, 'Jeton refusé.') })

    const { wrapper, router } = await ouvrirApplication('/veille')

    expect(router.currentRoute.value.name).toBe('connexion')
    expect(router.currentRoute.value.query).toEqual({ retour: '/veille' })
    expect(wrapper.text()).toContain('Session expirée')
    verifierFocusSurTitreConnexion(wrapper)
    verifierExpirationDecriteParLeTitre(wrapper)
  })

  // « /connexion » : l'écran de connexion est déjà affiché, la vue n'est pas recréée.
  test.each(['/recherche', '/connexion'])('ACC-08-S3 : expirée depuis %s, le titre de la connexion reçoit le focus', async (vue) => {
    const { wrapper } = await ouvrirApplication(vue)
    // Élément retiré par l'expiration : sur l'écran de connexion aussi, le titre l'emporte sur le lien de l'en-tête.
    placerLeFocus(wrapper, '.session button')

    await expirerLaSession()

    verifierFocusSurTitreConnexion(wrapper)
    verifierExpirationDecriteParLeTitre(wrapper)
  })

  test('ACC-09-S3 : un 401 sur une vue publique la laisse affichée, sans déplacer le focus plus tard', async () => {
    const { wrapper, router } = await ouvrirApplication('/a-propos')

    await expirerLaSession()

    expect(etatSession.etat).toBe('EXPIREE')
    expect(router.currentRoute.value.name).toBe('a-propos')

    await router.push('/connexion')
    await attendre()

    verifierTitreSansFocus(wrapper)
  })
})

describe('session expirée sur l’écran « aucun compte »', () => {
  test('ACC-09-S3 : sur l’écran « aucun compte », la connexion s’ouvre sans vue de retour, son titre au focus', async () => {
    const { wrapper, router } = await ouvrirSurRefusDeCompte()
    placerLeFocus(wrapper, 'main button')

    await expirerLaSession()

    expect(router.currentRoute.value.name).toBe('connexion')
    expect(router.currentRoute.value.query).toEqual({})
    verifierFocusSurTitreConnexion(wrapper)
    verifierExpirationDecriteParLeTitre(wrapper)
  })

  test('après l’écran « aucun compte » expiré, le retour arrière ne le ramène pas', async () => {
    const { router } = await ouvrirSurRefusDeCompte()
    await expirerLaSession()

    router.back()
    await attendre()

    expect(router.currentRoute.value.name).not.toBe('compte-non-cree')
  })
})

/** Retour de coupure du poste, tel que le suivi des alertes le publie : son bandeau propose « Voir les alertes ». */
async function signalerRetourDeCoupure(): Promise<void> {
  Object.assign(etatPoste, { connexion: 'CONNECTE', recuesPendantCoupure: 1 })
  await attendre()
}

/** Éléments focalisables que l'expiration retire d'une vue qui reste, et ce qui les affiche. */
const ELEMENTS_RETIRES = [
  { element: '« Se déconnecter »', selecteur: '.session button', adminPlateforme: false, afficher: attendre },
  { element: '« Intégrité »', selecteur: 'nav a[href="/exploitation/integrite"]', adminPlateforme: true, afficher: attendre },
  {
    element: '« Fermer » du refus',
    selecteur: 'main [role="alert"] button',
    adminPlateforme: false,
    afficher: () => appelerEtRetenir(erreurApi(403, 'Rôle insuffisant.'))(),
  },
  { element: '« Voir les alertes »', selecteur: 'main [role="status"] a', adminPlateforme: false, afficher: signalerRetourDeCoupure },
]

/** Message de la zone d'annonce de l'en-tête. */
const annonce = (wrapper: VueWrapper): string => wrapper.get('.session output').text()

// « À propos » reste affichée à l'expiration : l'en-tête dit l'état, que l'écran de connexion dit lui-même.
describe('session expirée sur une vue qui reste affichée', () => {
  test('ACC-09-S3 : le focus placé ailleurs ne bouge pas, et l’en-tête annonce l’état', async () => {
    const { wrapper } = await ouvrirApplication('/a-propos')
    // La zone d'annonce précède son message : les aides techniques n'annoncent que ce qui change dans une zone en place.
    const zone = wrapper.get('.session output').element
    expect(annonce(wrapper)).toBe('')
    const commande = placerLeFocus(wrapper, '[data-action="reessayer"]')

    await expirerLaSession()

    expect(document.activeElement).toBe(commande)
    expect(wrapper.get('.session output').element).toBe(zone)
    expect(annonce(wrapper)).toBe('Session expirée')
  })

  test('l’écran de connexion dit l’expiration sans répétition dans l’en-tête', async () => {
    const { wrapper, router } = await ouvrirApplication('/a-propos')
    await expirerLaSession()

    await router.push('/connexion')
    await attendre()

    expect(annonce(wrapper)).toBe('')
    expect(wrapper.get('.session a').attributes('aria-describedby')).toBeUndefined()
  })
})

describe('focus à l’expiration sur une vue qui reste affichée', () => {
  test.each(ELEMENTS_RETIRES)(
    'ACC-09-S3 : le focus de $element, retiré, passe au lien « Se connecter », décrit par l’état',
    async ({ selecteur, adminPlateforme, afficher }) => {
      simulerInstance({ ...LECTURES, 'GET /api/v1/moi': { corps: { ...COMPTE, adminPlateforme } } })
      const { wrapper } = await ouvrirApplication('/a-propos')
      await afficher()
      placerLeFocus(wrapper, selecteur)

      await expirerLaSession()

      expect(wrapper.find(selecteur).exists()).toBe(false)
      const lien = wrapper.get('.session a')
      expect(document.activeElement).toBe(lien.element)
      expect(lien.text()).toBe('Se connecter')
      expect(wrapper.get(`#${lien.attributes('aria-describedby')}`).text()).toBe('Session expirée')
      expect(annonce(wrapper)).toBe('Session expirée')
    },
  )

  test('ACC-09-S3 : sans élément focalisé, l’expiration ne pose aucun focus', async () => {
    await ouvrirApplication('/a-propos')
    expect(document.activeElement).toBe(document.body)

    await expirerLaSession()

    expect(document.activeElement).toBe(document.body)
  })

  test('après l’expiration, une navigation qui retire l’élément focalisé ne mène pas le focus à l’en-tête', async () => {
    const { wrapper, router } = await ouvrirApplication('/a-propos')
    await expirerLaSession()
    await router.push('/connexion')
    await attendre()
    placerLeFocus(wrapper, 'main button')

    await router.push('/a-propos')
    await attendre()

    expect(document.activeElement).not.toBe(wrapper.get('.session a').element)
  })
})

describe('refus « sur invitation » en cours de session', () => {
  const TITRE_REFUS = 'Accès refusé : aucun compte ARGOS'

  /** 403 « inscription sur invitation » reçu alors que la vue est affichée. */
  async function refuserLeCompte(): Promise<void> {
    simulerInstance({ ...LECTURES, 'GET /api/v1/moi': REFUS_DE_COMPTE })
    await expect(fetchMoi()).rejects.toThrow('Sur invitation.')
    await attendre()
  }

  // « /compte-non-cree » : l'écran de refus est déjà affiché, la vue n'est pas recréée.
  test.each(['/veille', '/connexion', '/compte-non-cree'])('ACC-09-S4 : depuis %s, le titre du refus reçoit le focus', async (vue) => {
    const { wrapper, router } = await ouvrirApplication(vue)

    await refuserLeCompte()

    expect(router.currentRoute.value.name).toBe('compte-non-cree')
    verifierFocusSurTitre(wrapper, TITRE_REFUS)
  })

  test('un refus répété ne reprend pas le focus', async () => {
    const { wrapper } = await ouvrirApplication('/veille')
    await refuserLeCompte()
    const commande = placerLeFocus(wrapper, 'main button')

    await refuserLeCompte()

    expect(document.activeElement).toBe(commande)
  })

  test('le refus reçu à la connexion ne déplace pas le focus, ni à une visite ultérieure', async () => {
    const { wrapper, router } = await ouvrirSurRefusDeCompte()
    verifierTitreSansFocus(wrapper)
    await router.push('/a-propos')

    await router.push('/compte-non-cree')
    await attendre()

    verifierTitreSansFocus(wrapper)
  })
})

/** Appel de la session ouverte dont la réponse est retenue ; la fonction rendue la délivre. */
function appelerEtRetenir(reponse: ReponseSimulee): () => Promise<void> {
  simulerInstance({ ...LECTURES, 'GET /api/v1/espaces': reponse })
  const liberer = retenirReponse('/api/v1/espaces')
  const echec = expect(appelerApi('/api/v1/espaces')).rejects.toThrow()
  return async () => {
    await liberer()
    await echec
  }
}

/** Déconnexion puis connexion suivante, sur une vue publique. */
async function changerDeSession(): Promise<void> {
  seDeconnecter()
  await attendre()
  await seConnecter('/a-propos')
  await attendre()
}

describe('refus reçu après la fin de la session qui a demandé', () => {
  test('ACC-09-S5 : un 403 reçu pendant la session affiche le refus', async () => {
    const { wrapper } = await ouvrirApplication('/a-propos')

    await appelerEtRetenir(erreurApi(403, 'Rôle insuffisant.'))()

    expect(wrapper.text()).toContain('Accès refusé')
    expect(etatSession.etat).toBe('CONNECTE')
  })

  test('ACC-09-S3 : un 401 tardif n’expire pas la session suivante', async () => {
    await ouvrirApplication('/a-propos')
    const delivrer = appelerEtRetenir(erreurApi(401, 'Jeton refusé.'))
    await changerDeSession()

    await delivrer()

    expect(etatSession.etat).toBe('CONNECTE')
  })

  test('ACC-09-S5 : un 403 tardif n’affiche aucun refus après la déconnexion', async () => {
    const { wrapper } = await ouvrirApplication('/a-propos')
    const delivrer = appelerEtRetenir(erreurApi(403, 'Rôle insuffisant.'))
    await seDeconnecterParLeBouton(wrapper)

    await delivrer()

    expect(etatSession.refus).toBeNull()
    expect(wrapper.text()).not.toContain('Accès refusé')
  })

  test('ACC-09-S4 : un « aucun compte » tardif ne remplace pas l’écran de connexion', async () => {
    const { wrapper, router } = await ouvrirApplication('/a-propos')
    const delivrer = appelerEtRetenir(erreurApi(403, 'Sur invitation.', 'INSCRIPTION_SUR_INVITATION'))
    await seDeconnecterParLeBouton(wrapper)

    await delivrer()

    expect(etatSession.compteNonCree).toBe(false)
    expect(router.currentRoute.value.name).toBe('connexion')
  })
})

const IDENTIFIANT_CREE = 'cccccccc-cccc-4ccc-8ccc-cccccccccccc'
const ESPACE = { id: 'dddddddd-dddd-4ddd-8ddd-dddddddddddd', nom: 'Équipe', role: 'ADMINISTRATEUR', creeLe: '2026-01-01T00:00:00Z' }

/** Enregistre une vue de recherche, session ouverte ; la réponse du serveur est retenue. */
async function enregistrerUneVueRetenue(): Promise<{ wrapper: VueWrapper; router: Router; liberer: () => Promise<void> }> {
  simulerInstance({
    ...LECTURES,
    'GET /api/v1/vues': { corps: [] },
    'POST /api/v1/vues': { statut: 201, corps: { id: IDENTIFIANT_CREE, nom: 'Suivi', criteres: null, creeLe: ESPACE.creeLe } },
  })
  const { wrapper, router } = await ouvrirApplication('/recherche')
  const liberer = retenirReponse('/api/v1/vues')
  await wrapper.get('#vue-nom').setValue('Suivi')
  await soumettre(wrapper, 'form.enregistrement')
  return { wrapper, router, liberer }
}

describe('action aboutie après la fin de la session', () => {
  test('ACC-08-S4 : une vue enregistrée n’est pas retenue pour le compte suivant', async () => {
    const { wrapper, router, liberer } = await enregistrerUneVueRetenue()
    await seDeconnecterParLeBouton(wrapper)

    await liberer()

    expect(router.currentRoute.value.fullPath).toBe('/connexion')
  })

  test('ACC-09-S3 : après une expiration, la vue enregistrée entre-temps ne devient pas l’adresse en retour', async () => {
    const { router, liberer } = await enregistrerUneVueRetenue()
    await expirerLaSession()

    await liberer()

    expect(router.currentRoute.value.fullPath).toBe('/connexion?retour=/recherche')
  })

  test('ACC-08-S4 : un projet créé n’est pas retenu pour le compte suivant', async () => {
    simulerInstance({
      ...LECTURES,
      'GET /api/v1/projects': { corps: { items: [], page: 0, size: 200, total: 0 } },
      'GET /api/v1/espaces': { corps: [ESPACE] },
      'POST /api/v1/projects': { statut: 201, corps: { id: IDENTIFIANT_CREE, espaceId: ESPACE.id, nom: 'Nouveau' } },
    })
    const { wrapper, router } = await ouvrirApplication('/inventaire')
    // La relecture de la liste, qui précède l'affichage du projet créé.
    const liberer = retenirReponse('/api/v1/projects?page=0&size=200')
    await wrapper.get('#creation-nom').setValue('Nouveau')
    await soumettre(wrapper, '[data-formulaire="creation-projet"]')
    await seDeconnecterParLeBouton(wrapper)

    await liberer()

    expect(router.currentRoute.value.fullPath).toBe('/connexion')
  })
})

const PROJET_CONSULTE = 'eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee'
const VUE_ANCIENNE = `/inventaire/${PROJET_CONSULTE}`

/** Traversée de l'historique : attend la navigation qu'elle provoque, redirection comprise. */
async function reculer(router: Router): Promise<void> {
  const arrivee = new Promise<void>((resolve) => {
    const arreter = router.afterEach(() => {
      arreter()
      resolve()
    })
  })
  router.back()
  await arrivee
  await attendre()
}

/** Deux vues protégées dans l'historique : un projet de l'inventaire puis la recherche. */
async function consulterDeuxVues(historique: RouterHistory = createWebHashHistory()): ReturnType<typeof ouvrirApplication> {
  const application = await ouvrirApplication(VUE_ANCIENNE, historique)
  await application.router.push('/recherche')
  await attendre()
  return application
}

/** Adresse saisie dans la barre du navigateur : nouvelle entrée de l'historique, sans état. */
async function saisirAdresse(adresse: string): Promise<void> {
  window.history.pushState(null, '', `#${adresse}`)
  window.dispatchEvent(new PopStateEvent('popstate', { state: null }))
  await attendre()
}

describe('historique après la déconnexion', () => {
  test.each([
    { historique: 'par « hash », celui de l’application', creer: () => createWebHashHistory() },
    { historique: 'en mémoire', creer: () => createMemoryHistory() },
  ])('ACC-08-S4 : le retour arrière ne retient aucune vue du compte déconnecté (historique $historique)', async ({ creer }) => {
    const { wrapper, router } = await consulterDeuxVues(creer())
    await seDeconnecterParLeBouton(wrapper)

    await reculer(router)

    expect(router.currentRoute.value.fullPath).toBe('/connexion')
  })

  test('ACC-08-S4 : après le rechargement du portail sur la connexion, le retour arrière ne retient pas la vue', async () => {
    const { wrapper } = await consulterDeuxVues()
    await seDeconnecterParLeBouton(wrapper)
    wrapper.unmount()
    const rechargee = await monterApplication('/connexion', createWebHashHistory())

    await reculer(rechargee.router)

    expect(rechargee.router.currentRoute.value.fullPath).toBe('/connexion')
  })
})

describe('adresses retenues après la fin d’une session', () => {
  test('ACC-07-S1 : une adresse saisie après la déconnexion est retenue', async () => {
    const { wrapper, router } = await consulterDeuxVues()
    await seDeconnecterParLeBouton(wrapper)

    await saisirAdresse(VUE_ANCIENNE)

    expect(router.currentRoute.value.query).toEqual({ retour: VUE_ANCIENNE })
  })

  test('ACC-07-S1 : une vue demandée depuis une entrée rendue à la connexion est retenue', async () => {
    const { wrapper, router } = await consulterDeuxVues()
    await seDeconnecterParLeBouton(wrapper)
    await reculer(router)

    await router.push('/veille')

    expect(router.currentRoute.value.query).toEqual({ retour: '/veille' })
  })

  test('ACC-09-S3 : après une expiration, le retour arrière retient la vue retrouvée', async () => {
    const { router } = await consulterDeuxVues()
    await expirerLaSession()

    await reculer(router)

    expect(router.currentRoute.value.query).toEqual({ retour: '/recherche' })
  })

  test('ACC-09-S3 : la session ouverte après une déconnexion retient de nouveau ses vues', async () => {
    const { wrapper, router } = await consulterDeuxVues()
    await seDeconnecterParLeBouton(wrapper)
    await router.push('/a-propos')
    await seConnecter('/a-propos')
    await router.push('/recherche')
    await expirerLaSession()

    await reculer(router)

    expect(router.currentRoute.value.query).toEqual({ retour: '/recherche' })
  })
})

describe('entrées de connexion de l’historique', () => {
  test('ACC-08-S4 : l’écran « session expirée » retrouvé après la déconnexion ne retient pas sa vue', async () => {
    const { wrapper, router } = await consulterDeuxVues()
    await expirerLaSession()
    // « Se connecter » de l'en-tête : l'entrée de l'expiration reste derrière la connexion.
    await router.push('/connexion')
    simulerInstance(LECTURES)
    await seConnecter('/a-propos')
    await router.replace('/a-propos')
    await attendre()
    await seDeconnecterParLeBouton(wrapper)

    await reculer(router)

    expect(router.currentRoute.value.fullPath).toBe('/connexion')
  })

  test('ACC-07-S1 : l’adresse ouverte après la déconnexion reste retenue quand on y revient', async () => {
    const { wrapper, router } = await consulterDeuxVues()
    await seDeconnecterParLeBouton(wrapper)
    await saisirAdresse(VUE_ANCIENNE)
    await router.push('/a-propos')

    await reculer(router)

    expect(router.currentRoute.value.query).toEqual({ retour: VUE_ANCIENNE })
  })

  test('ACC-08-S4 : la déconnexion depuis l’écran de connexion vaut encore après le rechargement du portail', async () => {
    const { wrapper, router } = await consulterDeuxVues()
    await router.push('/connexion')
    await seDeconnecterParLeBouton(wrapper)
    wrapper.unmount()
    const rechargee = await monterApplication('/connexion', createWebHashHistory())

    await reculer(rechargee.router)

    expect(rechargee.router.currentRoute.value.fullPath).toBe('/connexion')
  })
})

const ALERTE_NOTIFIEE = 'ffffffff-ffff-4fff-8fff-ffffffffffff'

type ApplicationOuverte = Awaited<ReturnType<typeof ouvrirApplication>>

/** Application ouverte dont la fonction rendue clique sur la notification d'une alerte (pont desktop). */
async function ouvrirAvecNotification(): Promise<ApplicationOuverte & { cliquerNotification: () => Promise<void> }> {
  let ouvrirAlerte: (id: string) => void = () => {}
  simulation.spyOn(window.argosDesktop!, 'onOpenAlert').mockImplementation((rappel) => {
    ouvrirAlerte = rappel as (id: string) => void
    return () => {}
  })
  const application = await ouvrirApplication('/a-propos')
  const cliquerNotification = async (): Promise<void> => {
    ouvrirAlerte(ALERTE_NOTIFIEE)
    await attendre()
  }
  return { ...application, cliquerNotification }
}

describe('clic sur la notification d’une alerte', () => {
  test('NOT-02-S1 : session ouverte, l’alerte s’affiche', async () => {
    const { router, cliquerNotification } = await ouvrirAvecNotification()

    await cliquerNotification()

    expect(router.currentRoute.value.fullPath).toBe(`/alertes/${ALERTE_NOTIFIEE}`)
  })

  test('ACC-08-S4 : après la déconnexion, la connexion ne retient pas l’alerte du compte déconnecté', async () => {
    const { wrapper, router, cliquerNotification } = await ouvrirAvecNotification()
    await seDeconnecterParLeBouton(wrapper)

    await cliquerNotification()

    expect(router.currentRoute.value.fullPath).toBe('/connexion')
  })

  test('ACC-07-S1 : après la déconnexion, le clic garde l’adresse que la personne a ouverte', async () => {
    const { wrapper, router, cliquerNotification } = await ouvrirAvecNotification()
    await seDeconnecterParLeBouton(wrapper)
    await router.push(VUE_ANCIENNE)

    await cliquerNotification()

    expect(router.currentRoute.value.query).toEqual({ retour: VUE_ANCIENNE })
  })

  test('ACC-09-S3 : session expirée, la connexion retient l’alerte', async () => {
    const { router, cliquerNotification } = await ouvrirAvecNotification()
    await expirerLaSession()

    await cliquerNotification()

    expect(router.currentRoute.value.query).toEqual({ retour: `/alertes/${ALERTE_NOTIFIEE}` })
  })
})
