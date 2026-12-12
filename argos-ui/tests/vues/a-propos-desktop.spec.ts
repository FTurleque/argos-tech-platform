// « ARGOS en bref » dans le client desktop (APR-01-S2) et « Guide utilisateur » (APR-02), pour un administrateur de la
// plateforme : toutes les pages de la navigation y ont leur rubrique. Le pont desktop est posé avant le chargement des modules.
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

/** Pages de la barre de navigation, sous-menus ouverts : libellé du guide, adresse et menu qui la contient. */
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
    for (const lien of liens) pages.push({ menu: lien.text(), adresse: lien.attributes('href') ?? '', sousMenu: nom })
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
  return Object.fromEntries(avecReserve.map((rubrique) => [rubrique.get('h2').text(), rubrique.get('[data-reserve]').text()]))
}

afterEach(() => {
  etatSession.compte = null
})

describe('« ARGOS en bref », client desktop', () => {
  test('APR-01-S2 : la version installée du client s’affiche, même serveur injoignable', async () => {
    simulerApi({ 'GET /api/v1/system/info': erreurApi(503, 'Base indisponible.') })
    const { wrapper } = await monter('/a-propos')

    expect(texte(wrapper, '[data-version-client]')).toBe('0.2.0')
  })
})

describe('« Guide utilisateur », client desktop', () => {
  test('APR-02-S1 : une rubrique par entrée de la navigation, les entrées réservées signalées', async () => {
    etatSession.compte = ADMIN_PLATEFORME
    simulerApi({ 'GET /api/v1/system/info': { corps: { application: 'ARGOS', version: '1.2.3', apiVersion: 'v1' } } })
    const entrees = await pagesDeNavigation()
    const { wrapper } = await monter('/a-propos/guide')

    const rubriques = wrapper.findAll('[data-rubrique-guide]')
    const sousMenusAttendus = entrees.map((entree) => (entree.sousMenu === null ? null : `Menu « ${entree.sousMenu} »`))

    expect(entrees.map((entree) => entree.menu)).toEqual([
      'Ma veille', 'Actualités', 'Recherche', 'Gérer l’actualité', 'Gérer ma veille', 'Mes abonnements', 'Sources', 'Inventaire',
      'Alertes', 'ARGOS en bref', 'Guide utilisateur', 'Profils', 'Mise en page', 'Espaces', 'Poste',
      'Sources officielles', 'Intégrité',
    ])
    expect(textes(wrapper, '[data-rubrique-guide] h2')).toEqual(entrees.map((entree) => entree.menu))
    // Chaque rubrique dit le sous-menu qui contient sa page.
    expect(rubriques.map(sousMenuIndique)).toEqual(sousMenusAttendus)
    expect(rubriques.map((rubrique) => rubrique.attributes('data-adresse'))).toEqual(entrees.map((entree) => entree.adresse))
    expect(reservesIndiquees(wrapper)).toEqual({
      Alertes: 'Application desktop seulement',
      Poste: 'Application desktop seulement',
      'Sources officielles': 'Administrateur de la plateforme seulement',
      'Intégrité': 'Administrateur de la plateforme seulement',
    })
  })

  test('APR-02-S2 : sans accès au serveur, le guide s’affiche en entier, captures comprises, sans ressource extérieure', async () => {
    const appels = simulerApi({ 'GET /api/v1/system/info': erreurApi(503, 'Base indisponible.') })
    const { wrapper } = await monter('/a-propos/guide')

    const rubriques = wrapper.findAll('[data-rubrique-guide]')
    expect(rubriques).toHaveLength(17)
    for (const rubrique of rubriques) {
      expect(rubrique.findAll('p').length).toBeGreaterThan(0)
      expect(rubrique.findAll('[data-etapes] li').length).toBeGreaterThan(0)
      const image = rubrique.get('[data-capture] img')
      // Capture livrée avec l'IHM : une adresse locale, jamais une adresse externe.
      expect(image.attributes('src')).toMatch(/\.webp$/)
      expect(image.attributes('src')).not.toMatch(/^https?:/)
      expect(image.attributes('alt')?.length).toBeGreaterThan(10)
      expect(rubrique.get('[data-capture] figcaption').text().length).toBeGreaterThan(0)
    }
    expect(wrapper.find('main a[href^="http"]').exists()).toBe(false)
    // Le guide ne demande rien au serveur.
    expect(appels).toEqual([])
  })
})
