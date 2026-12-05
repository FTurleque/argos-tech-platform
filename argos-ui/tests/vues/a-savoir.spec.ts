// Extrait de la source replié (AFF-09). happy-dom ne calcule aucune mise en forme : les hauteurs du texte sont
// simulées ici ; l'apparition réelle du bouton se vérifie dans un navigateur (e2e/accessibilite/).
import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, test, vi as simulation } from 'vitest'
import ASavoir from '../../src/mises-en-page/ASavoir.vue'
import type { FaitsElement } from '../../src/mises-en-page/modele'

const HAUTEUR_QUATRE_LIGNES = 80
const HAUTEUR_DOUZE_LIGNES = 240

const FAITS: FaitsElement = {
  extrait: 'Un message journalisé spécialement conçu fait charger et exécuter du code distant.',
  paquets: [{ nom: 'org.exemple:journalisation (Maven)', versions: 'avant 2.17.1', correctif: 'Version corrigée : 2.17.1' }],
  precision: null,
}

async function monterAvecHauteur(hauteurDuTexte: number, faits: FaitsElement = FAITS) {
  simulation.spyOn(HTMLElement.prototype, 'scrollHeight', 'get').mockReturnValue(hauteurDuTexte)
  simulation.spyOn(HTMLElement.prototype, 'clientHeight', 'get').mockReturnValue(HAUTEUR_QUATRE_LIGNES)
  const vue = mount(ASavoir, { props: { faits }, attachTo: document.body })
  await flushPromises()
  return vue
}

describe('AFF-09 extrait de la source replié', () => {
  test('AFF-09-S1 : un extrait long s’affiche en entier puis se replie, l’état étant annoncé', async () => {
    const vue = await monterAvecHauteur(HAUTEUR_DOUZE_LIGNES)
    const extrait = vue.get('.a-savoir-extrait')
    const bouton = vue.get('button')

    expect(extrait.classes()).toContain('replie')
    expect(bouton.text()).toBe('Lire la suite')
    expect(bouton.attributes('aria-expanded')).toBe('false')
    expect(bouton.attributes('aria-controls')).toBe(extrait.attributes('id'))
    expect(extrait.get('[data-champ="extrait"]').text()).toBe(FAITS.extrait)

    await bouton.trigger('click')
    expect(extrait.classes()).not.toContain('replie')
    expect(bouton.text()).toBe('Réduire l’extrait')
    expect(bouton.attributes('aria-expanded')).toBe('true')

    await bouton.trigger('click')
    expect(extrait.classes()).toContain('replie')
    expect(bouton.attributes('aria-expanded')).toBe('false')
  })

  test('AFF-09-S2 : un extrait qui tient en quatre lignes n’a aucun bouton', async () => {
    const vue = await monterAvecHauteur(HAUTEUR_QUATRE_LIGNES)
    expect(vue.find('button').exists()).toBe(false)
  })

  test('sans extrait, ni bouton ni repli ; les paquets ne sont jamais repliés', async () => {
    const vue = await monterAvecHauteur(HAUTEUR_DOUZE_LIGNES, { ...FAITS, extrait: null })
    expect(vue.find('button').exists()).toBe(false)
    expect(vue.find('.replie').exists()).toBe(false)
    expect(vue.get('[data-champ="paquet"]').text()).toBe('org.exemple:journalisation (Maven)')
  })

})

describe('AFF-09 extrait de la source : mesure reprise', () => {
  test('replier un extrait qui tient désormais en quatre lignes garde le bouton tant qu’il a le focus', async () => {
    const vue = await monterAvecHauteur(HAUTEUR_DOUZE_LIGNES)
    const bouton = vue.get('button')
    const element = bouton.element as HTMLButtonElement
    await bouton.trigger('click')
    element.focus()

    simulation.spyOn(HTMLElement.prototype, 'scrollHeight', 'get').mockReturnValue(HAUTEUR_QUATRE_LIGNES)
    await bouton.trigger('click')
    await flushPromises()
    expect(document.activeElement).toBe(element)
    expect(element.isConnected).toBe(true)

    element.blur()
    await flushPromises()
    expect(vue.find('button').exists()).toBe(false)
  })

  test('un nouvel extrait repart replié', async () => {
    const vue = await monterAvecHauteur(HAUTEUR_DOUZE_LIGNES)
    await vue.get('button').trigger('click')

    await vue.setProps({ faits: { ...FAITS, extrait: 'Un autre extrait, d’un autre élément.' } })
    await flushPromises()

    expect(vue.get('.a-savoir-extrait').classes()).toContain('replie')
    expect(vue.get('button').attributes('aria-expanded')).toBe('false')
  })
})
