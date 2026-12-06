// Sortie de l'état connecté (ACC-08-S4, ACC-09-S3) et réponses arrivées après elle : l'application entière, avec son
// `RouterView` et la garde de `installerSession`, à travers `session.ts` et un fournisseur simulé.
// Premier import : le pont desktop doit exister avant le chargement des modules de l'IHM.
import './pont-desktop-factice'
import { mount, type VueWrapper } from '@vue/test-utils'
import { beforeEach, describe, expect, test, vi as simulation } from 'vitest'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import { appelerApi, fetchMoi } from '../../src/api/client'
import App from '../../src/App.vue'
import { ROUTES_IHM } from '../../src/router'
import { etatSession, installerSession, seConnecter, seDeconnecter } from '../../src/session/session'
import { brancherPontConnexion, EMETTEUR, IDENTITE_SERVEUR, repondreFournisseur } from './fournisseur-factice'
import { attendre, cliquer, erreurApi, retenirReponse, simulerApi, soumettre, type ReponseSimulee, type TableApi } from './support'

const COMPTE = {
  id: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
  nomAffiche: 'Alice',
  email: null,
  adminPlateforme: false,
  creeLe: '2026-01-01T00:00:00Z',
}

const AVIS_DU_COMPTE = {
  type: 'AVIS_SECURITE', id: 'id-alice', source: 'OSV', identifiant: 'GHSA-alice', titre: 'Avis suivi par Alice',
  resume: null, gravite: 'HIGH', date: '2026-11-20T00:00:00Z', dateEffet: null, lien: null, profils: ['securite'],
  rubriques: [], gardeFous: [], mentionValidation: null, projets: [], abonnements: [], mentionIa: null, mentionSource: null,
}

const LECTURES: TableApi = {
  'GET /api/v1/system/info': { corps: IDENTITE_SERVEUR },
  'GET /api/v1/moi': { corps: COMPTE },
  'GET /api/v1/alertes': { corps: [] },
  'GET /api/v1/me/veille': { corps: { profilsActifs: ['securite'], items: [AVIS_DU_COMPTE], page: 0, size: 50, total: 1 } },
  'GET /api/v1/catalogue/profils': { corps: [] },
  'GET /api/v1/subscriptions': { corps: [] },
  'GET /api/v1/preferences': erreurApi(500, 'Préférences illisibles.'),
}

/** API simulée derrière `fetch`, complétée par le fournisseur d'identité. */
function simulerInstance(table: TableApi): void {
  simulerApi(table)
  const repondreApi = globalThis.fetch
  simulation.stubGlobal('fetch', (adresse: string, init?: RequestInit) => {
    const duFournisseur = repondreFournisseur(String(adresse))
    return duFournisseur ? Promise.resolve(duFournisseur) : repondreApi(adresse, init)
  })
}

/** Application montée à l'adresse demandée, sans ouvrir de session. */
async function monterApplication(adresse: string): Promise<{ wrapper: VueWrapper; router: Router }> {
  const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
  installerSession(router)
  await router.push(adresse)
  const wrapper = mount(App, { global: { plugins: [router] }, attachTo: document.body })
  await attendre()
  return { wrapper, router }
}

/** Application montée, session ouverte sur la vue demandée. */
async function ouvrirApplication(vue: string): Promise<{ wrapper: VueWrapper; router: Router }> {
  const { wrapper, router } = await monterApplication('/a-propos')
  const destination = await seConnecter(vue)
  await router.replace(destination ?? '/a-propos')
  await attendre()
  return { wrapper, router }
}

const seDeconnecterParLeBouton = (wrapper: VueWrapper): Promise<void> => cliquer(wrapper, '.session button')

/** Le focus est sur le titre de l'écran de connexion : les aides techniques l'annoncent (RGAA). */
function verifierFocusSurTitreConnexion(wrapper: VueWrapper): void {
  const titre = wrapper.get('main h1')
  expect(titre.text()).toBe('Connexion')
  expect(document.activeElement).toBe(titre.element)
}

function verifierTitreSansFocus(wrapper: VueWrapper): void {
  expect(document.activeElement).not.toBe(wrapper.get('main h1').element)
}

let finDeSession: ReturnType<typeof brancherPontConnexion>

beforeEach(async () => {
  finDeSession = brancherPontConnexion()
  seDeconnecter()
  await attendre()
  // Aucune vue montée ne consomme l'annonce de cette déconnexion de remise à zéro.
  etatSession.fermetureAAnnoncer = false
  finDeSession.mockClear()
  simulerInstance(LECTURES)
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
    // L'expiration n'est pas une déconnexion demandée : le focus n'est pas déplacé.
    verifierTitreSansFocus(wrapper)
  })

  test('ACC-09-S3 : un 401 sur une vue publique la laisse affichée', async () => {
    const { router } = await ouvrirApplication('/a-propos')
    simulerInstance({ ...LECTURES, 'GET /api/v1/moi': erreurApi(401, 'Jeton refusé.') })

    await expect(fetchMoi()).rejects.toThrow('Jeton refusé.')
    await attendre()

    expect(etatSession.etat).toBe('EXPIREE')
    expect(router.currentRoute.value.name).toBe('a-propos')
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
    simulerInstance({ ...LECTURES, 'GET /api/v1/moi': erreurApi(401, 'Jeton refusé.') })
    await expect(fetchMoi()).rejects.toThrow('Jeton refusé.')
    await attendre()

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
