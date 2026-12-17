// Cache des fichiers de l'IHM sur l'image construite (ACC-26, changement mettre-en-cache-les-fichiers-de-l-ihm) : la
// page est revalidée à chaque ouverture, les fichiers de build, que Vite nomme d'après leur contenu, se gardent un an.
// Hors image, Vite sert le portail avec ses propres en-têtes : le parcours est sans objet.
import { IMAGE } from '../support/pile.mjs'
import { expect, test } from '../support/fixtures'

const UN_AN_SANS_REVALIDATION = 'public, max-age=31536000, immutable'

test('ACC-26-S1, ACC-26-S2 : la page servie est revalidée, ses fichiers de build se gardent un an', async ({ request }) => {
  test.skip(IMAGE === '', 'en-têtes du serveur : image construite seulement')

  const page = await request.get('/')
  expect(page.headers()['cache-control']).toBe('no-cache')
  const revalidee = await request.get('/', { headers: { 'If-Modified-Since': page.headers()['last-modified'] } })
  expect(revalidee.status()).toBe(304)
  expect(revalidee.headers()['cache-control']).toBe('no-cache')
  const theme = await request.get('/theme-initial.js')
  expect(theme.headers()['cache-control']).toBe('no-cache')

  const fichiers = [...(await page.text()).matchAll(/="\.\/(assets\/[^"]+)"/g)].map((citation) => citation[1])
  expect(fichiers.length).toBeGreaterThan(0)
  for (const fichier of fichiers) {
    const reponse = await request.get(`/${fichier}`)
    expect(reponse.status(), fichier).toBe(200)
    expect(reponse.headers()['cache-control'], fichier).toBe(UN_AN_SANS_REVALIDATION)
  }
})
