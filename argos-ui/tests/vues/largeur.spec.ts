// Largeur des pages (AFF-11) : chaque page occupe 80 % de la fenêtre au-delà de 48rem, toute la largeur en deçà, sans
// exception de vue ; la règle vit dans la feuille commune, et le cadre ne pose aucune classe de largeur propre à une vue. Les
// largeurs rendues se mesurent en E2E (e2e/accessibilite/cadre.spec.ts), happy-dom ne calculant pas la mise en page.
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { flushPromises, mount } from '@vue/test-utils'
import { describe, expect, test } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import App from '../../src/App.vue'
import { ROUTES_IHM } from '../../src/router'

// Vitest s'exécute depuis argos-ui.
const FEUILLE = readFileSync(resolve('src/assets/main.css'), 'utf8')

async function classesDuContenu(adresse: string): Promise<string[]> {
  const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
  await router.push(adresse)
  const wrapper = mount(App, { global: { plugins: [router], stubs: { RouterView: true } } })
  await flushPromises()
  return wrapper.get('main').classes()
}

describe('largeur de la page', () => {
  test.each(['/veille', '/affichage', '/actualites', '/sources', '/abonner/veille', '/inventaire'])(
    'AFF-11 : %s a la même largeur que toute autre page',
    async (adresse) => {
      expect(await classesDuContenu(adresse)).toEqual(['content'])
    },
  )

  test('AFF-11-S1, S4 : 80 % de la fenêtre, toute la largeur sous 48rem', () => {
    expect(FEUILLE).toMatch(/\.content \{\s*width: 80%;/)
    expect(FEUILLE).toMatch(/@media \(max-width: 48rem\) \{\s*\.content \{ width: 100%; padding: 1rem; \}/)
    expect(FEUILLE).not.toMatch(/max-width: 860px/)
  })

  test('AFF-11-S2 : la barre reste en haut de la fenêtre pendant le défilement, si la fenêtre est assez grande', () => {
    // Collée seulement à partir de 48rem de large et 30rem de haut : sur un petit écran ou à 400 % de zoom, la barre
    // étalée sur plusieurs lignes masquerait la page (RGAA 10.11) ; elle défile alors avec elle.
    const collee = /@media \(min-width: 48rem\) and \(min-height: 30rem\) \{([^}]*\}[^}]*\})\s*\}/.exec(FEUILLE)
    expect(collee?.[1]).toMatch(/\.topbar \{ position: sticky; top: 0;/)
    expect(collee?.[1]).toMatch(/scroll-padding-top: calc\(var\(--hauteur-barre/)
    expect(FEUILLE.replace(collee?.[0] ?? '', '')).not.toMatch(/sticky|scroll-padding-top/)
  })
})
