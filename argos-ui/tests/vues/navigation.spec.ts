// Navigation principale (AFF-10, PRF-20, ABO-13, PRF-19) : cinq entrées au premier niveau dans un ordre stable, sous-menus
// « Actualités », « Suivre » et paramètres, thèmes lus sur le serveur à l'ouverture de la session, anciennes adresses.
import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { afterEach, describe, expect, test } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import App from '../../src/App.vue'
import { oublierThemesActualites } from '../../src/contenu/menu-actualites'
import { ROUTES_IHM } from '../../src/router'
import { etatSession } from '../../src/session/session'
import { appelsVers, attendre, erreurApi, simulerApi } from './support'

const COMPTE = { id: 'moi', nomAffiche: null, email: null, adminPlateforme: false, creeLe: '2026-01-01T00:00:00Z' }
const THEMES = '/api/v1/me/actualites/themes'

/** Nom accessible de chaque entrée de premier niveau : texte du lien, ou du bouton (nom de l'icône sans texte visible). */
function entrees(wrapper: VueWrapper): string[] {
  return wrapper
    .findAll('nav.nav > a, nav.nav .sous-menu-bouton')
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
  oublierThemesActualites()
  document.body.replaceChildren()
})

describe('navigation principale : entrées', () => {
  test('AFF-10-S1 : le portail web montre cinq entrées dans l’ordre, sans Alertes, Poste ni Intégrité', async () => {
    const wrapper = await monterBarre('/veille')

    expect(entrees(wrapper)).toEqual(['Ma veille', 'Actualités', 'Suivre', 'Inventaire', 'Paramètres'])
    expect(wrapper.get('nav.nav').text()).not.toMatch(/Alertes|Poste|Intégrité/)
  })

  test('les sous-menus sont fermés au chargement et ne chargent aucune page', async () => {
    const wrapper = await monterBarre('/veille')

    for (const bouton of wrapper.findAll('button.sous-menu-bouton')) expect(bouton.attributes('aria-expanded')).toBe('false')
    expect(wrapper.find('ul.sous-menu-liste').exists()).toBe(false)
  })

  test(
    'AFF-10 : « Suivre » regroupe Découvrir, Abonnements, Sources et Recherche, les paramètres Profil, Mise en page et À propos',
    async () => {
      const wrapper = await monterBarre('/veille')

      expect(await ouvrir(wrapper, 'suivre')).toEqual(['Découvrir', 'Abonnements', 'Sources', 'Recherche'])
      expect(await ouvrir(wrapper, 'parametres')).toEqual(['Profil', 'Mise en page', 'À propos'])
      // Un seul sous-menu reste ouvert.
      expect(wrapper.findAll('ul.sous-menu-liste')).toHaveLength(1)
    },
  )

  test('AFF-10-S4 : sur « Abonnements », « Suivre » porte le repère de page courante', async () => {
    const wrapper = await monterBarre('/abonnements')

    expect(wrapper.get('button[data-sous-menu="suivre"]').attributes('aria-current')).toBe('true')
    expect(wrapper.get('button[data-sous-menu="parametres"]').attributes('aria-current')).toBeUndefined()
    expect(wrapper.find('nav.nav > a[aria-current="page"]').exists()).toBe(false)
  })

  test('une entrée simple porte aria-current=page sur sa propre page, et pas sur une autre', async () => {
    const wrapper = await monterBarre('/inventaire')

    expect(wrapper.get('nav.nav > a[href="/inventaire"]').attributes('aria-current')).toBe('page')
    expect(wrapper.get('nav.nav > a[href="/veille"]').attributes('aria-current')).toBeUndefined()
  })

})

describe('navigation principale : thèmes d’« Actualités »', () => {
  test('PRF-20-S1 : session ouverte, le sous-menu « Actualités » liste les thèmes non vides avec leur nombre', async () => {
    const appels = simulerApi({
      [`GET ${THEMES}`]: { corps: [{ theme: 'IA', total: 4 }, { theme: 'Java', total: 12 }] },
    })
    etatSession.etat = 'CONNECTE'
    etatSession.compte = COMPTE
    etatSession.compteVerifie = true
    const wrapper = await monterBarre('/veille')
    await attendre()

    expect(appelsVers(appels, 'GET', THEMES)).toHaveLength(1)
    expect(await ouvrir(wrapper, 'actualites')).toEqual(['Toutes les actualités', 'IA (4)', 'Java (12)', 'Gérer mes sujets'])
    expect(wrapper.get('[data-liste-sous-menu="actualites"] a[href="/actualites?theme=Java"]').text()).toBe('Java (12)')
  })

})

describe('navigation principale : thèmes d’« Actualités » selon la session', () => {
  test('sans session, les thèmes ne sont pas demandés et le sous-menu propose « Toutes » et « Gérer mes sujets »', async () => {
    const appels = simulerApi({ [`GET ${THEMES}`]: { corps: [{ theme: 'IA', total: 4 }] } })
    const wrapper = await monterBarre('/a-propos')

    expect(appelsVers(appels, 'GET', THEMES)).toHaveLength(0)
    expect(await ouvrir(wrapper, 'actualites')).toEqual(['Toutes les actualités', 'Gérer mes sujets'])
  })

  test('une panne de la lecture des thèmes laisse le sous-menu utilisable', async () => {
    simulerApi({ [`GET ${THEMES}`]: erreurApi(503, 'Base indisponible.') })
    etatSession.etat = 'CONNECTE'
    etatSession.compte = COMPTE
    etatSession.compteVerifie = true
    const wrapper = await monterBarre('/veille')
    await attendre()

    expect(await ouvrir(wrapper, 'actualites')).toEqual(['Toutes les actualités', 'Gérer mes sujets'])
  })

  test('la fin de la session retire les thèmes du sous-menu', async () => {
    simulerApi({ [`GET ${THEMES}`]: { corps: [{ theme: 'IA', total: 4 }] } })
    etatSession.etat = 'CONNECTE'
    etatSession.compte = COMPTE
    etatSession.compteVerifie = true
    const wrapper = await monterBarre('/veille')
    await attendre()
    expect(await ouvrir(wrapper, 'actualites')).toContain('IA (4)')

    etatSession.etat = 'ANONYME'
    etatSession.compte = null
    etatSession.compteVerifie = false
    await attendre()

    expect(wrapper.findAll('[data-liste-sous-menu="actualites"] a').map((lien) => lien.text())).toEqual([
      'Toutes les actualités',
      'Gérer mes sujets',
    ])
  })

})

describe('navigation principale : liens du menu « Actualités »', () => {
  test('AFF-10-S4 : sur « Découvrir », « Suivre » porte le repère de page courante, pas « Actualités »', async () => {
    const wrapper = await monterBarre('/decouvrir')

    expect(wrapper.get('button[data-sous-menu="suivre"]').attributes('aria-current')).toBe('true')
    expect(wrapper.get('button[data-sous-menu="actualites"]').attributes('aria-current')).toBeUndefined()
  })

  test('« Gérer mes sujets » du menu « Actualités » mène à « Découvrir »', async () => {
    const wrapper = await monterBarre('/veille')

    await ouvrir(wrapper, 'actualites')
    const liens = wrapper.findAll('[data-liste-sous-menu="actualites"] a')
    expect(liens.at(-1)?.text()).toBe('Gérer mes sujets')
    expect(liens.at(-1)?.attributes('href')).toBe('/decouvrir')
  })
})

describe('navigation principale : entrée « Sans thème » d’« Actualités »', () => {
  test('PRF-13-S5 : « Sans thème », tel que le serveur le donne après les thèmes nommés, mène à son filtre', async () => {
    simulerApi({ [`GET ${THEMES}`]: { corps: [{ theme: 'IA', total: 4 }, { theme: 'Sans thème', total: 3 }] } })
    etatSession.etat = 'CONNECTE'
    etatSession.compte = COMPTE
    etatSession.compteVerifie = true
    const wrapper = await monterBarre('/veille')
    await attendre()

    expect(await ouvrir(wrapper, 'actualites')).toEqual(['Toutes les actualités', 'IA (4)', 'Sans thème (3)', 'Gérer mes sujets'])
    expect(wrapper.get('[data-liste-sous-menu="actualites"] a[href="/actualites?theme=Sans%20th%C3%A8me"]').text())
      .toBe('Sans thème (3)')
  })
})

describe('navigation principale : anciennes adresses', () => {
  test.each(['/decouvrir', '/abonnements', '/profil', '/affichage', '/a-propos', '/recherche', '/veille'])(
    'AFF-10-S5 : l’adresse %s s’affiche sans redirection',
    async (adresse) => {
      const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
      await router.push(adresse)
      expect(router.currentRoute.value.fullPath).toBe(adresse)
      expect(router.currentRoute.value.redirectedFrom).toBeUndefined()
    },
  )

  test('la page « Actualités » a sa route', async () => {
    const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
    await router.push('/actualites?theme=Java')
    expect(router.currentRoute.value.name).toBe('actualites')
  })
})
