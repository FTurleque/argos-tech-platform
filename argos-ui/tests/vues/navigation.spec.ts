// Navigation principale (AFF-10, AFF-11, PRF-23, ABO-13, PRF-19) : entrées de premier niveau dans un ordre stable,
// sous-menus « S'abonner » et « À propos », icône de paramétrage à droite, avant le nom et « Se déconnecter » ;
// « Actualités » en lien simple ; anciennes adresses ; hauteur de la barre réservée au défilement.
import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { afterEach, describe, expect, test } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import App from '../../src/App.vue'
import { ROUTES_IHM } from '../../src/router'
import { etatSession } from '../../src/session/session'

const COMPTE = { id: 'moi', nomAffiche: 'Alice Martin', email: null, adminPlateforme: false, creeLe: '2026-01-01T00:00:00Z' }

/** Nom accessible de chaque entrée de la navigation principale : texte du lien, ou du bouton. */
function entrees(wrapper: VueWrapper): string[] {
  return wrapper
    .findAll('nav[aria-label="Navigation principale"] > a, nav[aria-label="Navigation principale"] .sous-menu-bouton')
    .map((entree) => entree.attributes('aria-label') ?? entree.text().replace('▾', '').trim())
}

async function monterBarre(adresse: string): Promise<VueWrapper> {
  const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
  await router.push(adresse)
  const wrapper = mount(App, { global: { plugins: [router], stubs: { RouterView: true } }, attachTo: document.body })
  await flushPromises()
  return wrapper
}

async function ouvrir(wrapper: VueWrapper, sousMenu: string): Promise<string[]> {
  await wrapper.get(`button[data-sous-menu="${sousMenu}"]`).trigger('click')
  return wrapper.findAll(`[data-liste-sous-menu="${sousMenu}"] a`).map((lien) => lien.text())
}

afterEach(() => {
  etatSession.etat = 'ANONYME'
  etatSession.compte = null
  etatSession.compteVerifie = false
  document.body.replaceChildren()
})

describe('navigation principale : entrées', () => {
  test('AFF-10-S1 : le portail web montre cinq entrées dans l’ordre, sans Alertes, Poste ni Intégrité', async () => {
    const wrapper = await monterBarre('/veille')

    expect(entrees(wrapper)).toEqual(['Ma veille', 'Actualités', 'S’abonner', 'Inventaire', 'À propos'])
    expect(wrapper.get('header').text()).not.toMatch(/Alertes|Poste|Intégrité/)
  })

  test('AFF-10-S1 : à droite, l’icône de paramétrage précède le nom et « Se déconnecter »', async () => {
    etatSession.etat = 'CONNECTE'
    etatSession.compte = COMPTE
    const wrapper = await monterBarre('/veille')

    const droite = wrapper.get('.zone-droite')
    const ordre = droite.findAll('button.sous-menu-bouton, .session .muted, .session button').map(
      (element) => element.attributes('aria-label') ?? element.text(),
    )
    expect(ordre).toEqual(['Paramètres', 'Alice Martin', 'Se déconnecter'])
    expect(droite.get('nav').attributes('aria-label')).toBe('Paramètres')
  })

  test('AFF-10-S6 : sans session, « Se connecter » remplace le nom et « Se déconnecter »', async () => {
    const wrapper = await monterBarre('/a-propos')

    expect(wrapper.get('.session a').text()).toBe('Se connecter')
    expect(wrapper.find('.session button').exists()).toBe(false)
    expect(await ouvrir(wrapper, 'a-propos')).toEqual(['ARGOS en bref', 'Guide utilisateur'])
  })

  test('les sous-menus sont fermés au chargement et ne chargent aucune page', async () => {
    const wrapper = await monterBarre('/veille')

    for (const bouton of wrapper.findAll('button.sous-menu-bouton')) expect(bouton.attributes('aria-expanded')).toBe('false')
    expect(wrapper.find('ul.sous-menu-liste').exists()).toBe(false)
  })

  test('AFF-10-S2 : « S’abonner », « À propos » et les paramètres regroupent leurs pages dans l’ordre', async () => {
    const wrapper = await monterBarre('/veille')

    expect(await ouvrir(wrapper, 'abonner')).toEqual(['Recherche', 'Gérer l’actualité', 'Gérer ma veille', 'Mes abonnements', 'Sources'])
    expect(await ouvrir(wrapper, 'a-propos')).toEqual(['ARGOS en bref', 'Guide utilisateur'])
    expect(await ouvrir(wrapper, 'parametres')).toEqual(['Profils', 'Mise en page', 'Espaces'])
    // Un seul sous-menu reste ouvert.
    expect(wrapper.findAll('ul.sous-menu-liste')).toHaveLength(1)
  })
})

describe('navigation principale : repère de page courante', () => {
  test('AFF-10-S4 : sur « Mes abonnements », « S’abonner » porte le repère de page courante', async () => {
    const wrapper = await monterBarre('/abonnements')

    expect(wrapper.get('button[data-sous-menu="abonner"]').attributes('aria-current')).toBe('true')
    expect(wrapper.get('button[data-sous-menu="parametres"]').attributes('aria-current')).toBeUndefined()
    expect(wrapper.find('nav.nav > a[aria-current="page"]').exists()).toBe(false)
  })

  test('une entrée simple porte aria-current=page sur sa propre page, et pas sur une autre', async () => {
    const wrapper = await monterBarre('/inventaire')

    expect(wrapper.get('nav.nav > a[href="/inventaire"]').attributes('aria-current')).toBe('page')
    expect(wrapper.get('nav.nav > a[href="/veille"]').attributes('aria-current')).toBeUndefined()
  })

  test('PRF-23 : « Actualités » est un lien simple, repéré sur un thème filtré', async () => {
    const wrapper = await monterBarre('/actualites?theme=Java')

    const actualites = wrapper.get('nav.nav > a[href="/actualites"]')
    expect(actualites.text()).toBe('Actualités')
    expect(actualites.attributes('aria-current')).toBe('page')
    expect(wrapper.find('button[data-sous-menu="actualites"]').exists()).toBe(false)
  })
})

describe('navigation principale : adresses', () => {
  test.each(['/abonnements', '/profil', '/affichage', '/espaces', '/sources', '/recherche', '/a-propos', '/veille'])(
    'AFF-10-S5 : l’adresse %s s’affiche sans redirection',
    async (adresse) => {
      const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
      await router.push(adresse)
      expect(router.currentRoute.value.fullPath).toBe(adresse)
      expect(router.currentRoute.value.redirectedFrom).toBeUndefined()
    },
  )

  test('AFF-10-S5 : `#/decouvrir` mène à « Gérer ma veille »', async () => {
    const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
    await router.push('/decouvrir')
    expect(router.currentRoute.value.name).toBe('gerer-veille')
    expect(router.currentRoute.value.fullPath).toBe('/abonner/veille')
  })

  test.each([
    ['/abonner/veille', 'gerer-veille', false],
    ['/abonner/actualite', 'gerer-actualite', false],
    ['/a-propos/guide', 'guide', true],
  ])('AFF-10-S6 : %s a sa route, publique : %s', async (adresse, nom, publique) => {
    const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
    await router.push(adresse)
    expect(router.currentRoute.value.name).toBe(nom)
    expect(router.currentRoute.value.meta.public === true).toBe(publique)
  })

  test('PRF-23-S2 : la page « Actualités » garde son filtre dans l’adresse', async () => {
    const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
    await router.push('/actualites?theme=Java')
    expect(router.currentRoute.value.name).toBe('actualites')
    expect(router.currentRoute.value.query).toEqual({ theme: 'Java' })
  })
})

describe('barre fixe (AFF-11)', () => {
  test('AFF-11-S3 : la hauteur de la barre est réservée en haut de la fenêtre pour le défilement et le focus', async () => {
    await monterBarre('/veille')

    expect(document.documentElement.style.getPropertyValue('--hauteur-barre')).toMatch(/^\d+(\.\d+)?px$/)
  })
})
