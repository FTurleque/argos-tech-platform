// Page « À propos » dans le client desktop (APR-01-S2) et guide d'utilisation (APR-02), pour un administrateur de la
// plateforme : toutes les entrées de la navigation y sont. Le pont desktop est posé avant le chargement des modules.
// Premier import : le pont desktop doit exister avant le chargement des modules de l'IHM.
import './pont-desktop-factice'
import { flushPromises, mount, type DOMWrapper, type VueWrapper } from '@vue/test-utils'
import { afterEach, describe, expect, test } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import App from '../../src/App.vue'
import { ROUTES_IHM } from '../../src/router'
import { etatSession } from '../../src/session/session'
import { erreurApi, monter, simulerApi, texte, textes } from './support'

const ADMIN_PLATEFORME = { id: 'moi', nomAffiche: null, email: null, adminPlateforme: true, creeLe: '2026-01-01T00:00:00Z' }

/**
 * Pages de la navigation principale, sous-menus ouverts : libellé du guide, adresse et sous-menu qui la contient. Le
 * menu « Actualités » mène à une seule page ; ses thèmes et « Gérer mes sujets » ne sont pas des pages de plus.
 */
async function pagesDeNavigation(): Promise<{ menu: string; adresse: string; sousMenu: string | null }[]> {
  const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
  await router.push('/a-propos')
  const wrapper = mount(App, { global: { plugins: [router], stubs: { RouterView: true } }, attachTo: document.body })
  await flushPromises()
  const pages: { menu: string; adresse: string; sousMenu: string | null }[] = []
  for (const entree of wrapper.findAll('nav.nav > a, nav.nav .sous-menu-bouton')) {
    if (entree.element.tagName === 'A') {
      pages.push({ menu: entree.text().replace(/\s*\(\d+\)$/, ''), adresse: entree.attributes('href') ?? '', sousMenu: null })
      continue
    }
    await entree.trigger('click')
    const nom = entree.attributes('aria-label') ?? entree.text().replace('▾', '').trim()
    const liens = wrapper.findAll(`[data-liste-sous-menu="${entree.attributes('data-sous-menu')}"] a`)
    const retenus = nom === 'Actualités' ? liens.slice(0, 1) : liens
    for (const lien of retenus) {
      const menu = nom === 'Actualités' ? nom : lien.text()
      pages.push({ menu, adresse: lien.attributes('href') ?? '', sousMenu: nom === 'Actualités' ? null : nom })
    }
  }
  wrapper.unmount()
  return pages
}

/** Sous-menu que la rubrique du guide indique, `null` pour une entrée de premier niveau. */
function sousMenuIndique(rubrique: DOMWrapper<Element>): string | null {
  const indication = rubrique.find('[data-sous-menu-guide]')
  return indication.exists() ? indication.text() : null
}

/** Mention de réserve de chaque rubrique qui en porte une, par libellé de rubrique. */
function reservesIndiquees(wrapper: VueWrapper): Record<string, string> {
  const avecReserve = wrapper.findAll('[data-rubrique-guide]').filter((rubrique) => rubrique.find('[data-reserve]').exists())
  return Object.fromEntries(avecReserve.map((rubrique) => [rubrique.get('h3').text(), rubrique.get('[data-reserve]').text()]))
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
    const entrees = await pagesDeNavigation()
    const { wrapper } = await monter('/a-propos')

    const rubriques = wrapper.findAll('[data-rubrique-guide]')
    const sousMenusAttendus = entrees.map((entree) => (entree.sousMenu === null ? null : `Menu « ${entree.sousMenu} »`))

    expect(entrees.map((entree) => entree.menu)).toEqual([
      'Ma veille', 'Actualités', 'Découvrir', 'Abonnements', 'Sources', 'Recherche', 'Inventaire', 'Alertes', 'Profil', 'Mise en page',
      'Poste', 'Intégrité', 'À propos',
    ])
    expect(textes(wrapper, '[data-rubrique-guide] h3')).toEqual(entrees.map((entree) => entree.menu))
    // Chaque rubrique dit le sous-menu qui contient sa page.
    expect(rubriques.map(sousMenuIndique)).toEqual(sousMenusAttendus)
    expect(rubriques.map((rubrique) => rubrique.attributes('data-adresse'))).toEqual(entrees.map((entree) => entree.adresse))
    expect(reservesIndiquees(wrapper)).toEqual({
      Alertes: 'Application desktop seulement',
      Poste: 'Application desktop seulement',
      'Intégrité': 'Administrateur de la plateforme seulement',
    })
  })

  test('APR-02-S2 : sans accès au serveur, le guide s’affiche en entier, sans ressource extérieure', async () => {
    const appels = simulerApi({ 'GET /api/v1/system/info': erreurApi(503, 'Base indisponible.') })
    const { wrapper } = await monter('/a-propos')

    const rubriques = wrapper.findAll('[data-rubrique-guide]')
    expect(rubriques).toHaveLength(13)
    for (const rubrique of rubriques) expect(rubrique.findAll('p').length).toBeGreaterThan(0)
    expect(wrapper.find('[data-guide] [src], [data-guide] a[href^="http"]').exists()).toBe(false)
    expect(appels.map((appel) => appel.chemin)).toEqual(['/api/v1/system/info'])
  })
})
