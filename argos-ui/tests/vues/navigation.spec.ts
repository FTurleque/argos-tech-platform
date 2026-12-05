// Navigation principale : un menu par écran, dans un ordre stable (ABO-13, PRF-19).
import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, test } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import App from '../../src/App.vue'
import { ROUTES_IHM } from '../../src/router'

describe('navigation principale', () => {
  test('propose les menus du portail web sans session', async () => {
    const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
    await router.push('/veille')
    const wrapper = mount(App, { global: { plugins: [router], stubs: { RouterView: true } } })
    await flushPromises()

    expect(wrapper.findAll('nav.nav a').map((lien) => lien.text())).toEqual([
      'Ma veille', 'Abonnements', 'Recherche', 'Inventaire', 'Profil', 'Mise en page', 'À propos',
    ])
  })
})
