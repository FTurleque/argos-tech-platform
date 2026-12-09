// Sous-menu de la navigation (AFF-10-S3, AFF-10-S4) : bouton qui annonce son état et montre une liste de liens ;
// fermé par Échap (focus rendu au bouton), par le choix d'une entrée, par un clic ailleurs et par la sortie du focus ;
// un seul sous-menu ouvert à la fois ; repère de la page courante sur le bouton et sur le lien.
import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { afterEach, describe, expect, test } from 'vitest'
import { defineComponent, h as creerNoeud } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'
import SousMenu from '../../src/contenu/SousMenu.vue'
import { construireNavigation, type GroupeNavigation } from '../../src/contenu/navigation'

const CONTEXTE = { desktop: false, adminPlateforme: false, alertesOuvertes: 0, themesActualites: [{ theme: 'Java', total: 2 }] }
const GROUPES = construireNavigation(CONTEXTE).filter((entree): entree is GroupeNavigation => entree.liens !== undefined)

const Barre = defineComponent({
  components: { SousMenu },
  setup: () => ({ groupes: GROUPES }),
  template: `
    <nav aria-label="Navigation principale">
      <SousMenu v-for="groupe in groupes" :key="groupe.id" :groupe="groupe" />
    </nav>
    <RouterView />`,
})

/** Les pages ne sont pas l'objet de ce test : une vue vide tient lieu de chacune. */
const VueVide = { render: () => creerNoeud('p') }

let monte: VueWrapper | null = null

async function monter(adresse: string): Promise<VueWrapper> {
  const router = createRouter({ history: createMemoryHistory(), routes: [{ path: '/:chemin(.*)*', component: VueVide }] })
  await router.push(adresse)
  monte = mount(Barre, { global: { plugins: [router] }, attachTo: document.body })
  await flushPromises()
  return monte
}

const bouton = (wrapper: VueWrapper, nom: string) => wrapper.get(`button[data-sous-menu="${nom}"]`)
const liens = (wrapper: VueWrapper, nom: string) => wrapper.findAll(`[data-liste-sous-menu="${nom}"] a`).map((lien) => lien.text())

afterEach(() => {
  monte?.unmount()
  monte = null
  document.body.replaceChildren()
})

describe('SousMenu : ouverture et clavier', () => {
  test('fermé au départ : le bouton annonce aria-expanded=false et aucun lien n’est rendu', async () => {
    const wrapper = await monter('/veille')
    expect(bouton(wrapper, 'suivre').attributes('aria-expanded')).toBe('false')
    expect(bouton(wrapper, 'suivre').attributes('aria-controls')).toBe('liste-sous-menu-suivre')
    expect(liens(wrapper, 'suivre')).toEqual([])
  })

  test('AFF-10-S3 : Entrée ouvre, le bouton annonce aria-expanded=true et les liens suivent dans l’ordre', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'suivre').trigger('click')
    expect(bouton(wrapper, 'suivre').attributes('aria-expanded')).toBe('true')
    expect(wrapper.get('#liste-sous-menu-suivre').element.tagName).toBe('UL')
    expect(liens(wrapper, 'suivre')).toEqual(['Découvrir', 'Abonnements', 'Sources', 'Recherche'])
  })

  test('AFF-10-S3 : Échap referme le sous-menu et rend le focus au bouton', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'suivre').trigger('click')
    wrapper.get('[data-liste-sous-menu="suivre"] a').element.focus()
    await wrapper.get('[data-liste-sous-menu="suivre"] a').trigger('keydown', { key: 'Escape' })
    expect(bouton(wrapper, 'suivre').attributes('aria-expanded')).toBe('false')
    expect(document.activeElement).toBe(bouton(wrapper, 'suivre').element)
    expect(liens(wrapper, 'suivre')).toEqual([])
  })

  test('choisir une entrée referme le sous-menu et rend le focus au bouton, sur une autre page comme sur la page courante', async () => {
    const wrapper = await monter('/veille')
    for (const adresse of ['/recherche', '/recherche']) {
      await bouton(wrapper, 'suivre').trigger('click')
      const lien = wrapper.get(`[data-liste-sous-menu="suivre"] a[href="${adresse}"]`)
      lien.element.focus()
      await lien.trigger('click')
      await flushPromises()
      expect(liens(wrapper, 'suivre')).toEqual([])
      expect(document.activeElement).toBe(bouton(wrapper, 'suivre').element)
    }
  })

  test('Échap sur le bouton lui-même referme aussi le sous-menu', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'suivre').trigger('click')
    await bouton(wrapper, 'suivre').trigger('keydown', { key: 'Escape' })
    expect(bouton(wrapper, 'suivre').attributes('aria-expanded')).toBe('false')
  })

})

describe('SousMenu : fermeture', () => {
  test('un second clic sur le bouton referme le sous-menu', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'suivre').trigger('click')
    await bouton(wrapper, 'suivre').trigger('click')
    expect(bouton(wrapper, 'suivre').attributes('aria-expanded')).toBe('false')
  })

  test('choisir une entrée ferme le sous-menu et ouvre la page', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'suivre').trigger('click')
    await wrapper.get('[data-liste-sous-menu="suivre"] a[href="/recherche"]').trigger('click')
    await flushPromises()
    expect(bouton(wrapper, 'suivre').attributes('aria-expanded')).toBe('false')
  })

  test('un clic ailleurs dans la page ferme le sous-menu, un clic dans le sous-menu ne le ferme pas', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'suivre').trigger('click')
    await wrapper.get('[data-liste-sous-menu="suivre"]').trigger('click')
    expect(bouton(wrapper, 'suivre').attributes('aria-expanded')).toBe('true')
    document.body.dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await flushPromises()
    expect(bouton(wrapper, 'suivre').attributes('aria-expanded')).toBe('false')
  })

  test('un seul sous-menu reste ouvert : ouvrir « Actualités » ferme « Suivre »', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'suivre').trigger('click')
    await bouton(wrapper, 'actualites').trigger('click')
    expect(bouton(wrapper, 'suivre').attributes('aria-expanded')).toBe('false')
    expect(bouton(wrapper, 'actualites').attributes('aria-expanded')).toBe('true')
  })

  test('le focus qui sort du sous-menu (Tab après le dernier lien) le ferme', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'suivre').trigger('click')
    await wrapper.get('[data-liste-sous-menu="suivre"] li:last-child a').trigger('focusout', { relatedTarget: document.body })
    expect(bouton(wrapper, 'suivre').attributes('aria-expanded')).toBe('false')
  })

  test('le focus qui passe d’un lien à l’autre du sous-menu ne le ferme pas', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'suivre').trigger('click')
    const second = wrapper.get('[data-liste-sous-menu="suivre"] li:last-child a').element
    await wrapper.get('[data-liste-sous-menu="suivre"] li:first-child a').trigger('focusout', { relatedTarget: second })
    expect(bouton(wrapper, 'suivre').attributes('aria-expanded')).toBe('true')
  })

})

describe('SousMenu : repères et noms accessibles', () => {
  test('AFF-10-S4 : sur « Abonnements », « Suivre » porte le repère et le lien aria-current=page', async () => {
    const wrapper = await monter('/abonnements')
    expect(bouton(wrapper, 'suivre').attributes('aria-current')).toBe('true')
    expect(bouton(wrapper, 'actualites').attributes('aria-current')).toBeUndefined()
    await bouton(wrapper, 'suivre').trigger('click')
    expect(wrapper.get('[data-liste-sous-menu="suivre"] a[href="/abonnements"]').attributes('aria-current')).toBe('page')
    expect(wrapper.get('[data-liste-sous-menu="suivre"] a[href="/recherche"]').attributes('aria-current')).toBeUndefined()
  })

  test('sur un thème d’« Actualités », seul le lien du thème porte aria-current=page', async () => {
    const wrapper = await monter('/actualites?theme=Java')
    await bouton(wrapper, 'actualites').trigger('click')
    expect(bouton(wrapper, 'actualites').attributes('aria-current')).toBe('true')
    const courants = wrapper.findAll('[data-liste-sous-menu="actualites"] a[aria-current="page"]').map((lien) => lien.text())
    expect(courants).toEqual(['Java (2)'])
  })

  test('le compteur d’un thème est dans le nom du lien, séparé du libellé', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'actualites').trigger('click')
    expect(liens(wrapper, 'actualites')).toEqual(['Toutes les actualités', 'Java (2)', 'Gérer mes sujets'])
  })

  test('l’icône de paramètres a un nom accessible, sans texte visible, et son dessin est masqué aux aides techniques', async () => {
    const wrapper = await monter('/veille')
    const parametres = bouton(wrapper, 'parametres')
    expect(parametres.attributes('aria-label')).toBe('Paramètres')
    expect(parametres.text()).toBe('')
    expect(parametres.get('svg').attributes('aria-hidden')).toBe('true')
    expect(parametres.get('svg').attributes('focusable')).toBe('false')
  })

  test('un bouton à texte visible a pour nom ce texte, sans aria-label qui le contredirait', async () => {
    const wrapper = await monter('/veille')
    expect(bouton(wrapper, 'suivre').attributes('aria-label')).toBeUndefined()
    expect(bouton(wrapper, 'suivre').text()).toBe('Suivre ▾')
    expect(bouton(wrapper, 'suivre').get('span').attributes('aria-hidden')).toBe('true')
  })
})
