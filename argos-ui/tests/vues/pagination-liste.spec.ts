// Navigation de pages partagée (AUD-QUA-35, RP-2) : position par défaut ou fournie, région vivante facultative,
// boutons jamais `disabled` (`aria-disabled` aux bornes et pendant un chargement) et clics ignorés dans ces cas.
import { mount } from '@vue/test-utils'
import { describe, expect, test } from 'vitest'
import PaginationListe from '../../src/contenu/PaginationListe.vue'

const BASE = { page: 1, pages: 3, libelle: 'Pagination de test', champ: 'position-test' }

function boutons(wrapper: ReturnType<typeof mount>) {
  return {
    precedente: wrapper.get('[data-page="precedente"]'),
    suivante: wrapper.get('[data-page="suivante"]'),
  }
}

describe('PaginationListe', () => {
  test('affiche la position par défaut dans un span et ne rend rien sous deux pages', () => {
    const wrapper = mount(PaginationListe, { props: BASE })
    expect(wrapper.get('[data-champ="position-test"]').text()).toBe('Page 2 sur 3')
    expect(wrapper.get('[data-champ="position-test"]').element.tagName).toBe('SPAN')
    expect(wrapper.get('nav').attributes('aria-label')).toBe('Pagination de test')
    expect(mount(PaginationListe, { props: { ...BASE, pages: 1 } }).find('nav').exists()).toBe(false)
  })

  test('rend la position fournie dans une région vivante quand elle est annoncée', () => {
    const wrapper = mount(PaginationListe, { props: { ...BASE, position: 'Page deux', annonce: true }, attrs: { class: 'card' } })
    const position = wrapper.get('[data-champ="position-test"]')
    expect(position.element.tagName).toBe('OUTPUT')
    expect(position.attributes('aria-live')).toBe('polite')
    expect(position.text()).toBe('Page deux')
    expect(wrapper.get('nav').classes()).toContain('card')
  })

  test('demande la page voisine au clic et ne porte jamais disabled', async () => {
    const wrapper = mount(PaginationListe, { props: BASE })
    const { precedente, suivante } = boutons(wrapper)
    await suivante.trigger('click')
    await precedente.trigger('click')
    expect(wrapper.emitted('page')).toEqual([[2], [0]])
    expect(wrapper.html()).not.toMatch(/\sdisabled[\s=>]/)
  })

  test('aux bornes, le bouton reste focalisable, aria-disabled et sans effet', async () => {
    const premiere = mount(PaginationListe, { props: { ...BASE, page: 0 } })
    expect(boutons(premiere).precedente.attributes('aria-disabled')).toBe('true')
    expect(boutons(premiere).suivante.attributes('aria-disabled')).toBeUndefined()
    await boutons(premiere).precedente.trigger('click')
    expect(premiere.emitted('page')).toBeUndefined()

    const derniere = mount(PaginationListe, { props: { ...BASE, page: 2 } })
    expect(boutons(derniere).suivante.attributes('aria-disabled')).toBe('true')
    await boutons(derniere).suivante.trigger('click')
    expect(derniere.emitted('page')).toBeUndefined()
  })

  test('pendant un chargement, les deux boutons sont aria-disabled et sans effet', async () => {
    const wrapper = mount(PaginationListe, { props: { ...BASE, chargement: true } })
    const { precedente, suivante } = boutons(wrapper)
    expect(precedente.attributes('aria-disabled')).toBe('true')
    expect(suivante.attributes('aria-disabled')).toBe('true')
    await suivante.trigger('click')
    await precedente.trigger('click')
    expect(wrapper.emitted('page')).toBeUndefined()
    expect(wrapper.html()).not.toMatch(/\sdisabled[\s=>]/)
  })
})
