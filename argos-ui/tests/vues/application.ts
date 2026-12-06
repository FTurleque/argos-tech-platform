// Application entière, avec son `RouterView` et la garde de `installerSession`, à travers `session.ts` et un fournisseur
// simulé : outillage des tests qui ouvrent et ferment une session. Le test importe `pont-desktop-factice` en premier.
import { mount, type VueWrapper } from '@vue/test-utils'
import { afterEach, expect, vi as simulation, type MockInstance } from 'vitest'
import { effectScope } from 'vue'
import { createMemoryHistory, createRouter, type Router, type RouterHistory } from 'vue-router'
import App from '../../src/App.vue'
import { ROUTES_IHM } from '../../src/router'
import { etatSession, installerSession, seDeconnecter } from '../../src/session/session'
import { brancherPontConnexion, IDENTITE_SERVEUR, repondreFournisseur } from './fournisseur-factice'
import { attendre, erreurApi, simulerApi, type TableApi } from './support'

export const COMPTE = {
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

export const LECTURES: TableApi = {
  'GET /api/v1/system/info': { corps: IDENTITE_SERVEUR },
  'GET /api/v1/moi': { corps: COMPTE },
  'GET /api/v1/alertes': { corps: [] },
  'GET /api/v1/me/veille': { corps: { profilsActifs: ['securite'], items: [AVIS_DU_COMPTE], page: 0, size: 50, total: 1 } },
  'GET /api/v1/catalogue/profils': { corps: [] },
  'GET /api/v1/subscriptions': { corps: [] },
  'GET /api/v1/preferences': erreurApi(500, 'Préférences illisibles.'),
}

/** API simulée derrière `fetch`, complétée par le fournisseur d'identité. */
export function simulerInstance(table: TableApi): void {
  simulerApi(table)
  const repondreApi = globalThis.fetch
  simulation.stubGlobal('fetch', (adresse: string, init?: RequestInit) => {
    const duFournisseur = repondreFournisseur(String(adresse))
    return duFournisseur ? Promise.resolve(duFournisseur) : repondreApi(adresse, init)
  })
}

/** Suivis de session posés par l'application d'un test : arrêtés avec lui, ils ne réagissent pas aux tests suivants. */
const suivis = effectScope()
let suiviDuTest = suivis.run(() => effectScope())!

afterEach(() => {
  suiviDuTest.stop()
  suiviDuTest = suivis.run(() => effectScope())!
})

/** Application montée à l'adresse demandée, sans ouvrir de session ; historique en mémoire par défaut. */
export async function monterApplication(
  adresse: string,
  historique: RouterHistory = createMemoryHistory(),
): Promise<{ wrapper: VueWrapper; router: Router }> {
  const router = createRouter({ history: historique, routes: [...ROUTES_IHM] })
  suiviDuTest.run(() => installerSession(router))
  await router.push(adresse)
  const wrapper = mount(App, { global: { plugins: [router] }, attachTo: document.body })
  await attendre()
  return { wrapper, router }
}

/**
 * Session close, aucune annonce en attente et instance simulée : à appeler avant chaque test. Renvoie l'espion de
 * l'ouverture de la fin de session chez le fournisseur.
 */
export async function repartirDeconnecte(): Promise<MockInstance<typeof window.open>> {
  const finDeSession = brancherPontConnexion()
  seDeconnecter()
  await attendre()
  // Aucune vue montée ne consomme l'annonce de cette déconnexion de remise à zéro.
  etatSession.ecranAAnnoncer = null
  finDeSession.mockClear()
  simulerInstance(LECTURES)
  return finDeSession
}

/** Le focus est sur le titre de la vue affichée : les aides techniques l'annoncent (RGAA). */
export function verifierFocusSurTitre(wrapper: VueWrapper, intitule: string): void {
  const titre = wrapper.get('main h1')
  expect(titre.text()).toBe(intitule)
  expect(document.activeElement).toBe(titre.element)
}
