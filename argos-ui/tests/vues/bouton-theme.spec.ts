// Bouton de thème de la barre (AFF-12-S1, AFF-12-S4) : placé à gauche de l'icône de paramétrage avec une session
// ouverte, nom accessible qui dit le thème appliqué, ouverture au clavier, choix enregistré sur le compte et appliqué
// sans rechargement, Échap et choix qui rendent le focus au bouton, refus affiché sans changer de thème.
import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { afterEach, describe, expect, test } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import App from '../../src/App.vue'
import { ROUTES_IHM } from '../../src/router'
import { etatSession } from '../../src/session/session'
import { appliquerTheme, etatTheme } from '../../src/theme'
import { appelsVers, attendre, erreurApi, retenirReponse, simulerApi } from './support'

const COMPTE = { id: 'moi', nomAffiche: 'Alice Martin', email: null, adminPlateforme: false, creeLe: '2026-01-01T00:00:00Z' }

async function monterBarre(connecte = true): Promise<VueWrapper> {
  if (connecte) {
    etatSession.etat = 'CONNECTE'
    etatSession.compte = COMPTE
  }
  const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
  await router.push('/a-propos')
  const wrapper = mount(App, { global: { plugins: [router], stubs: { RouterView: true } }, attachTo: document.body })
  await flushPromises()
  return wrapper
}

const boutonTheme = (wrapper: VueWrapper) => wrapper.get('button.bouton-theme')
const choix = (wrapper: VueWrapper) => wrapper.findAll('.choix-theme-liste button')

afterEach(() => {
  etatSession.etat = 'ANONYME'
  etatSession.compte = null
  etatSession.compteVerifie = false
  appliquerTheme('SYSTEME', false)
  document.body.replaceChildren()
})

describe('bouton de thème de la barre : place, nom et clavier', () => {
  test('AFF-12 : à gauche de l’icône de paramétrage avec une session, absent sans session', async () => {
    const connecte = await monterBarre()
    const droite = connecte.get('.zone-droite')
    const ordre = droite.findAll('button.bouton-theme, button.sous-menu-bouton').map((bouton) => bouton.classes()[0])
    expect(ordre).toEqual(['bouton-theme', 'sous-menu-bouton'])
    connecte.unmount()
    etatSession.etat = 'ANONYME'
    etatSession.compte = null

    const anonyme = await monterBarre(false)
    expect(anonyme.find('button.bouton-theme').exists()).toBe(false)
  })

  test('AFF-12-S4 : le nom accessible dit le thème appliqué, et le choix « Système »', async () => {
    const wrapper = await monterBarre()
    appliquerTheme('SOMBRE', false)
    await attendre()
    expect(boutonTheme(wrapper).attributes('aria-label')).toBe('Thème appliqué : Sombre')

    appliquerTheme('SYSTEME', false)
    await attendre()
    const themeDuSysteme = etatTheme.applique === 'sombre' ? 'Sombre' : 'Clair'
    expect(boutonTheme(wrapper).attributes('aria-label')).toBe(`Thème appliqué : ${themeDuSysteme} (Système)`)
  })

  test('AFF-12-S4 : un bouton natif qui s’ouvre au clavier, se referme par Échap et rend le focus', async () => {
    const wrapper = await monterBarre()
    const bouton = boutonTheme(wrapper)
    expect(bouton.element.tagName).toBe('BUTTON')
    expect(bouton.attributes('type')).toBe('button')
    expect(bouton.attributes('tabindex')).toBeUndefined()
    expect(bouton.attributes('aria-expanded')).toBe('false')

    // Entrée ou Espace sur un bouton natif déclenchent un clic.
    await bouton.trigger('click')
    expect(bouton.attributes('aria-expanded')).toBe('true')
    expect(wrapper.get(`#${bouton.attributes('aria-controls')}`).exists()).toBe(true)
    expect(choix(wrapper).map((element) => [element.text(), element.attributes('aria-pressed')])).toEqual([
      ['Système', 'true'],
      ['Clair', 'false'],
      ['Sombre', 'false'],
    ])

    ;(choix(wrapper)[2].element as HTMLButtonElement).focus()
    await choix(wrapper)[2].trigger('keydown', { key: 'Escape' })
    expect(bouton.attributes('aria-expanded')).toBe('false')
    expect(document.activeElement).toBe(bouton.element)
  })
})

describe('bouton de thème de la barre : choix', () => {
  test('AFF-12-S1 : « Sombre » s’enregistre sur le compte, s’applique sans rechargement et rend le focus', async () => {
    const appels = simulerApi({ 'PUT /api/v1/preferences/theme': { corps: { theme: 'SOMBRE', themeChoisi: 'SOMBRE' } } })
    const wrapper = await monterBarre()
    await boutonTheme(wrapper).trigger('click')
    await choix(wrapper)[2].trigger('click')
    await attendre()

    expect(appelsVers(appels, 'PUT', '/api/v1/preferences/theme').map((appel) => appel.corps)).toEqual([{ theme: 'SOMBRE' }])
    expect(document.documentElement.dataset.theme).toBe('sombre')
    expect(boutonTheme(wrapper).attributes('aria-expanded')).toBe('false')
    expect(boutonTheme(wrapper).attributes('aria-label')).toBe('Thème appliqué : Sombre')
    expect(document.activeElement).toBe(boutonTheme(wrapper).element)
  })

  test('AFF-12-S5 : un refus s’affiche sous les choix et laisse le thème courant', async () => {
    simulerApi({ 'PUT /api/v1/preferences/theme': erreurApi(400, 'Le thème doit valoir SYSTEME, CLAIR ou SOMBRE.', 'DONNEE_INVALIDE') })
    const wrapper = await monterBarre()
    await boutonTheme(wrapper).trigger('click')
    await choix(wrapper)[2].trigger('click')
    await attendre()

    expect(wrapper.get('.choix-theme-liste [role="alert"]').text()).toBe('Le thème doit valoir SYSTEME, CLAIR ou SOMBRE.')
    expect(etatTheme.choix).toBe('SYSTEME')
  })
})

describe('bouton de thème de la barre : fermeture des choix', () => {
  test('un clic ailleurs ou un focus qui sort referme les choix', async () => {
    const wrapper = await monterBarre()
    await boutonTheme(wrapper).trigger('click')
    document.body.click()
    await attendre()
    expect(boutonTheme(wrapper).attributes('aria-expanded')).toBe('false')

    await boutonTheme(wrapper).trigger('click')
    await wrapper.get('.choix-theme').trigger('focusout', { relatedTarget: document.body })
    expect(boutonTheme(wrapper).attributes('aria-expanded')).toBe('false')
  })

  test('pendant l’envoi, les choix restent focalisables, un second clic est ignoré et le refus reste affiché', async () => {
    const appels = simulerApi({ 'PUT /api/v1/preferences/theme': erreurApi(503, 'Service indisponible.') })
    const liberer = retenirReponse('/api/v1/preferences/theme')
    const wrapper = await monterBarre()
    await boutonTheme(wrapper).trigger('click')
    const sombre = choix(wrapper)[2]
    ;(sombre.element as HTMLButtonElement).focus()
    await sombre.trigger('click')

    expect(sombre.attributes('disabled')).toBeUndefined()
    expect(sombre.attributes('aria-disabled')).toBe('true')
    await choix(wrapper)[1].trigger('click')
    await wrapper.get('.choix-theme').trigger('focusout', { relatedTarget: null })
    expect(boutonTheme(wrapper).attributes('aria-expanded')).toBe('true')

    await liberer()
    expect(appelsVers(appels, 'PUT', '/api/v1/preferences/theme')).toHaveLength(1)
    expect(wrapper.get('.choix-theme-liste [role="alert"]').text()).toBe('Service indisponible.')
    expect(document.activeElement).toBe(choix(wrapper)[2].element)
  })
})
