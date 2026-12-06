// Sortie de l'état connecté (ACC-08-S4, ACC-09-S3) et réponses arrivées après elle : l'application entière, avec son
// `RouterView` et la garde de `installerSession`, à travers `session.ts` et un fournisseur simulé.
// Premier import : le pont desktop doit exister avant le chargement des modules de l'IHM.
import './pont-desktop-factice'
import type { VueWrapper } from '@vue/test-utils'
import { beforeEach, describe, expect, test, vi as simulation } from 'vitest'
import { createMemoryHistory, createWebHashHistory, type Router, type RouterHistory } from 'vue-router'
import { appelerApi, fetchMoi } from '../../src/api/client'
import { etatSession, seConnecter, seDeconnecter } from '../../src/session/session'
import { LECTURES, monterApplication, repartirDeconnecte, simulerInstance, verifierFocusSurTitre } from './application'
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
    simulerInstance({ ...LECTURES, 'GET /api/v1/moi': erreurApi(403, 'Sur invitation.', 'INSCRIPTION_SUR_INVITATION') })
    const { wrapper, router } = await ouvrirApplication('/veille')
    expect(router.currentRoute.value.name).toBe('compte-non-cree')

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
    simulerInstance({ ...LECTURES, 'GET /api/v1/moi': erreurApi(403, 'Sur invitation.', 'INSCRIPTION_SUR_INVITATION') })
    const { wrapper } = await ouvrirApplication('/veille')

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

  test('ACC-09-S3 : session expirée, la connexion retient l’alerte', async () => {
    const { router, cliquerNotification } = await ouvrirAvecNotification()
    await expirerLaSession()

    await cliquerNotification()

    expect(router.currentRoute.value.query).toEqual({ retour: `/alertes/${ALERTE_NOTIFIEE}` })
  })
})
