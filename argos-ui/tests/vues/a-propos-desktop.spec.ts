// Page « À propos » dans le client desktop (APR-01-S2) et guide d'utilisation (APR-02), pour un administrateur de la
// plateforme : toutes les entrées de la navigation y sont. Le pont desktop est posé avant le chargement des modules.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, test, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import App from '../../src/App.vue'
import { ROUTES_IHM } from '../../src/router'
import { etatSession } from '../../src/session/session'
import { erreurApi, monter, simulerApi, texte, textes } from './support'

vi.hoisted(() => {
  const reglages = { notificationsPoste: true, demarrageSession: false, demarrageSessionDisponible: true, version: '0.2.0' }
  ;(window as unknown as { argosDesktop: unknown }).argosDesktop = {
    platform: 'win32',
    getSettings: async () => reglages,
    onSettingsChanged: () => () => {},
    onOpenAlert: () => () => {},
  }
})

const ADMIN_PLATEFORME = { id: 'moi', nomAffiche: null, email: null, adminPlateforme: true, creeLe: '2026-01-01T00:00:00Z' }

/** Entrées de la navigation principale : libellé (sans compteur) et adresse. */
async function entreesDeNavigation(): Promise<{ menu: string; adresse: string }[]> {
  const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
  await router.push('/a-propos')
  const wrapper = mount(App, { global: { plugins: [router], stubs: { RouterView: true } } })
  await flushPromises()
  return wrapper.findAll('nav.nav a').map((lien) => ({ menu: lien.text(), adresse: lien.attributes('href') ?? '' }))
}

afterEach(() => {
  etatSession.compte = null
})

describe('AProposView, client desktop', () => {
  test('APR-01-S2 : la version installée du client s’affiche, même serveur injoignable', async () => {
    simulerApi({ 'GET /api/v1/system/info': erreurApi(503, 'Base indisponible.') })
    const { wrapper } = await monter('/a-propos')

    expect(texte(wrapper, '[data-version-client]')).toBe('0.2.0')
  })

  test('APR-02-S1 : une rubrique par entrée de la navigation, les entrées réservées signalées', async () => {
    etatSession.compte = ADMIN_PLATEFORME
    simulerApi({ 'GET /api/v1/system/info': { corps: { application: 'ARGOS', version: '1.2.3', apiVersion: 'v1' } } })
    const entrees = await entreesDeNavigation()
    const { wrapper } = await monter('/a-propos')

    expect(entrees.map((entree) => entree.menu)).toEqual([
      'Ma veille', 'Abonnements', 'Recherche', 'Inventaire', 'Profil', 'Mise en page', 'Alertes', 'Poste', 'Intégrité',
      'À propos',
    ])
    expect(textes(wrapper, '[data-rubrique-guide] h3')).toEqual(entrees.map((entree) => entree.menu))
    expect(wrapper.findAll('[data-rubrique-guide]').map((rubrique) => rubrique.attributes('data-adresse'))).toEqual(
      entrees.map((entree) => entree.adresse),
    )
    const reservees = Object.fromEntries(
      wrapper.findAll('[data-rubrique-guide]')
        .filter((rubrique) => rubrique.find('[data-reserve]').exists())
        .map((rubrique) => [rubrique.get('h3').text(), rubrique.get('[data-reserve]').text()]),
    )
    expect(reservees).toEqual({
      Alertes: 'Application desktop seulement',
      Poste: 'Application desktop seulement',
      'Intégrité': 'Administrateur de la plateforme seulement',
    })
  })

  test('APR-02-S2 : sans accès au serveur, le guide s’affiche en entier, sans ressource extérieure', async () => {
    const appels = simulerApi({ 'GET /api/v1/system/info': erreurApi(503, 'Base indisponible.') })
    const { wrapper } = await monter('/a-propos')

    const rubriques = wrapper.findAll('[data-rubrique-guide]')
    expect(rubriques).toHaveLength(10)
    for (const rubrique of rubriques) expect(rubrique.findAll('p').length).toBeGreaterThan(0)
    expect(wrapper.find('[data-guide] [src], [data-guide] a[href^="http"]').exists()).toBe(false)
    expect(appels.map((appel) => appel.chemin)).toEqual(['/api/v1/system/info'])
  })
})
