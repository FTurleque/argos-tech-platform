// Sortie de l'état connecté (ACC-08-S4, ACC-09-S3) : l'application entière, avec son `RouterView` et la garde de
// `installerSession`, à travers `session.ts` et un fournisseur simulé.
// Premier import : le pont desktop doit exister avant le chargement des modules de l'IHM.
import './pont-desktop-factice'
import { mount, type VueWrapper } from '@vue/test-utils'
import { beforeEach, describe, expect, test, vi as simulation } from 'vitest'
import { createMemoryHistory, createRouter, type Router } from 'vue-router'
import { fetchMoi } from '../../src/api/client'
import App from '../../src/App.vue'
import { ROUTES_IHM } from '../../src/router'
import { etatSession, installerSession, seConnecter, seDeconnecter } from '../../src/session/session'
import { brancherPontConnexion, EMETTEUR, IDENTITE_SERVEUR, repondreFournisseur } from './fournisseur-factice'
import { attendre, cliquer, erreurApi, simulerApi, type TableApi } from './support'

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

/** Application montée, session ouverte sur la vue demandée. */
async function ouvrirApplication(vue: string): Promise<{ wrapper: VueWrapper; router: Router }> {
  const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
  installerSession(router)
  await router.push('/a-propos')
  const wrapper = mount(App, { global: { plugins: [router] }, attachTo: document.body })
  const destination = await seConnecter(vue)
  await router.replace(destination ?? '/a-propos')
  await attendre()
  return { wrapper, router }
}

const seDeconnecterParLeBouton = (wrapper: VueWrapper): Promise<void> => cliquer(wrapper, '.session button')

let finDeSession: ReturnType<typeof brancherPontConnexion>

beforeEach(async () => {
  finDeSession = brancherPontConnexion()
  seDeconnecter()
  await attendre()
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

describe('session expirée', () => {
  test('ACC-09-S3 : un 401 sur « Ma veille » ouvre la connexion avec la vue en retour', async () => {
    simulerInstance({ ...LECTURES, 'GET /api/v1/me/veille': erreurApi(401, 'Jeton refusé.') })

    const { wrapper, router } = await ouvrirApplication('/veille')

    expect(router.currentRoute.value.name).toBe('connexion')
    expect(router.currentRoute.value.query).toEqual({ retour: '/veille' })
    expect(wrapper.text()).toContain('Session expirée')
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
