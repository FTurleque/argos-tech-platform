// Largeur de la page : les écrans qui présentent une mise en page de veille occupent la largeur de la fenêtre,
// les écrans de saisie et de listes gardent une colonne de lecture.
import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, test } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import App from '../../src/App.vue'
import { ROUTES_IHM } from '../../src/router'

async function classesDuContenu(adresse: string): Promise<string[]> {
  const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
  await router.push(adresse)
  const wrapper = mount(App, { global: { plugins: [router], stubs: { RouterView: true } } })
  await flushPromises()
  return wrapper.get('main').classes()
}

describe('largeur de la page', () => {
  test.each(['/veille', '/affichage'])('%s occupe la largeur de la fenêtre', async (adresse) => {
    expect(await classesDuContenu(adresse)).toContain('pleine-largeur')
  })

  test.each(['/inventaire', '/profil', '/abonnements', '/alertes'])('%s garde une colonne de lecture', async (adresse) => {
    expect(await classesDuContenu(adresse)).not.toContain('pleine-largeur')
  })
})
