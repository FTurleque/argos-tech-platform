// Sous-menu de la navigation (AFF-10-S3, AFF-10-S4) : bouton qui annonce son état et montre une liste de liens ;
// fermé par Échap (focus rendu au bouton), par le choix d'une entrée, par un clic ailleurs et par la sortie du focus ;
// un seul sous-menu ouvert à la fois ; repère de la page courante sur le bouton et sur le lien, pour « S'abonner »,
// « À propos » et l'icône de paramétrage.
import { flushPromises, mount, type VueWrapper } from '@vue/test-utils'
import { afterEach, describe, expect, test } from 'vitest'
import { defineComponent, h as creerNoeud } from 'vue'
import { createMemoryHistory, createRouter } from 'vue-router'
import SousMenu from '../../src/contenu/SousMenu.vue'
import { construireNavigation, type GroupeNavigation } from '../../src/contenu/navigation'

const CONTEXTE = { desktop: false, adminPlateforme: false, alertesOuvertes: 0 }
const NAVIGATION = construireNavigation(CONTEXTE)
const GROUPES = [
  ...NAVIGATION.principales.filter((entree): entree is GroupeNavigation => entree.liens !== undefined),
  NAVIGATION.parametres,
]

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
    expect(bouton(wrapper, 'abonner').attributes('aria-expanded')).toBe('false')
    expect(bouton(wrapper, 'abonner').attributes('aria-controls')).toBe('liste-sous-menu-abonner')
    expect(liens(wrapper, 'abonner')).toEqual([])
  })

  test('AFF-10-S3 : Entrée ouvre, le bouton annonce aria-expanded=true et les liens suivent dans l’ordre', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'abonner').trigger('click')
    expect(bouton(wrapper, 'abonner').attributes('aria-expanded')).toBe('true')
    expect(wrapper.get('#liste-sous-menu-abonner').element.tagName).toBe('UL')
    expect(liens(wrapper, 'abonner')).toEqual(['Recherche', 'Gérer l’actualité', 'Gérer ma veille', 'Mes abonnements', 'Sources'])
  })

  test('AFF-10-S3 : Échap referme le sous-menu et rend le focus au bouton', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'abonner').trigger('click')
    wrapper.get('[data-liste-sous-menu="abonner"] a').element.focus()
    await wrapper.get('[data-liste-sous-menu="abonner"] a').trigger('keydown', { key: 'Escape' })
    expect(bouton(wrapper, 'abonner').attributes('aria-expanded')).toBe('false')
    expect(document.activeElement).toBe(bouton(wrapper, 'abonner').element)
    expect(liens(wrapper, 'abonner')).toEqual([])
  })

  test('choisir une entrée referme le sous-menu et rend le focus au bouton, sur une autre page comme sur la page courante', async () => {
    const wrapper = await monter('/veille')
    for (const adresse of ['/recherche', '/recherche']) {
      await bouton(wrapper, 'abonner').trigger('click')
      const lien = wrapper.get(`[data-liste-sous-menu="abonner"] a[href="${adresse}"]`)
      lien.element.focus()
      await lien.trigger('click')
      await flushPromises()
      expect(liens(wrapper, 'abonner')).toEqual([])
      expect(document.activeElement).toBe(bouton(wrapper, 'abonner').element)
    }
  })

  test('Échap sur le bouton lui-même referme aussi le sous-menu', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'abonner').trigger('click')
    await bouton(wrapper, 'abonner').trigger('keydown', { key: 'Escape' })
    expect(bouton(wrapper, 'abonner').attributes('aria-expanded')).toBe('false')
  })

})

describe('SousMenu : fermeture', () => {
  test('un second clic sur le bouton referme le sous-menu', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'abonner').trigger('click')
    await bouton(wrapper, 'abonner').trigger('click')
    expect(bouton(wrapper, 'abonner').attributes('aria-expanded')).toBe('false')
  })

  test('choisir une entrée ferme le sous-menu et ouvre la page', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'abonner').trigger('click')
    await wrapper.get('[data-liste-sous-menu="abonner"] a[href="/recherche"]').trigger('click')
    await flushPromises()
    expect(bouton(wrapper, 'abonner').attributes('aria-expanded')).toBe('false')
  })

  test('un clic ailleurs dans la page ferme le sous-menu, un clic dans le sous-menu ne le ferme pas', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'abonner').trigger('click')
    await wrapper.get('[data-liste-sous-menu="abonner"]').trigger('click')
    expect(bouton(wrapper, 'abonner').attributes('aria-expanded')).toBe('true')
    document.body.dispatchEvent(new MouseEvent('click', { bubbles: true }))
    await flushPromises()
    expect(bouton(wrapper, 'abonner').attributes('aria-expanded')).toBe('false')
  })

  test('un seul sous-menu reste ouvert : ouvrir « À propos » ferme « S’abonner »', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'abonner').trigger('click')
    await bouton(wrapper, 'a-propos').trigger('click')
    expect(bouton(wrapper, 'abonner').attributes('aria-expanded')).toBe('false')
    expect(bouton(wrapper, 'a-propos').attributes('aria-expanded')).toBe('true')
  })

  test('le focus qui sort du sous-menu (Tab après le dernier lien) le ferme', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'abonner').trigger('click')
    await wrapper.get('[data-liste-sous-menu="abonner"] li:last-child a').trigger('focusout', { relatedTarget: document.body })
    expect(bouton(wrapper, 'abonner').attributes('aria-expanded')).toBe('false')
  })

  test('le focus qui passe d’un lien à l’autre du sous-menu ne le ferme pas', async () => {
    const wrapper = await monter('/veille')
    await bouton(wrapper, 'abonner').trigger('click')
    const second = wrapper.get('[data-liste-sous-menu="abonner"] li:last-child a').element
    await wrapper.get('[data-liste-sous-menu="abonner"] li:first-child a').trigger('focusout', { relatedTarget: second })
    expect(bouton(wrapper, 'abonner').attributes('aria-expanded')).toBe('true')
  })

})

describe('SousMenu : repères et noms accessibles', () => {
  test('AFF-10-S4 : sur « Mes abonnements », « S’abonner » porte le repère et le lien aria-current=page', async () => {
    const wrapper = await monter('/abonnements')
    expect(bouton(wrapper, 'abonner').attributes('aria-current')).toBe('true')
    expect(bouton(wrapper, 'a-propos').attributes('aria-current')).toBeUndefined()
    expect(bouton(wrapper, 'parametres').attributes('aria-current')).toBeUndefined()
    await bouton(wrapper, 'abonner').trigger('click')
    expect(wrapper.get('[data-liste-sous-menu="abonner"] a[href="/abonnements"]').attributes('aria-current')).toBe('page')
    expect(wrapper.get('[data-liste-sous-menu="abonner"] a[href="/recherche"]').attributes('aria-current')).toBeUndefined()
  })

  test('sur le guide, « À propos » porte le repère et seul « Guide utilisateur » porte aria-current=page', async () => {
    const wrapper = await monter('/a-propos/guide')
    expect(bouton(wrapper, 'a-propos').attributes('aria-current')).toBe('true')
    await bouton(wrapper, 'a-propos').trigger('click')
    expect(liens(wrapper, 'a-propos')).toEqual(['ARGOS en bref', 'Guide utilisateur'])
    const courants = wrapper.findAll('[data-liste-sous-menu="a-propos"] a[aria-current="page"]').map((lien) => lien.text())
    expect(courants).toEqual(['Guide utilisateur'])
  })

  test('les paramètres portent le repère sur « Mise en page »', async () => {
    const wrapper = await monter('/affichage')
    expect(bouton(wrapper, 'parametres').attributes('aria-current')).toBe('true')
    await bouton(wrapper, 'parametres').trigger('click')
    expect(liens(wrapper, 'parametres')).toEqual(['Profils', 'Mise en page', 'Espaces'])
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
    expect(bouton(wrapper, 'abonner').attributes('aria-label')).toBeUndefined()
    expect(bouton(wrapper, 'abonner').text()).toBe('S’abonner ▾')
    expect(bouton(wrapper, 'abonner').get('span').attributes('aria-hidden')).toBe('true')
  })
})
