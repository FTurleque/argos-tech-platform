// Page « Actualités » et navigation regroupée sur la pile réelle (AFF-10, PRF-20-S3) : le menu « Actualités » ouvre la page,
// lue sur l'API réelle (`GET /api/v1/me/actualites`) ; un compte sans source suivie voit l'invitation à choisir des sujets,
// et « Gérer mes sujets » mène à la page « Découvrir ». Aucune donnée n'est modifiée.
import { ouvrirParLaNavigation } from '../support/ecrans'
import { expect, seConnecterDepuis, test } from '../support/fixtures'

test('AFF-10, PRF-20-S3 : « Actualités » ouverte par son menu, sans source suivie, puis « Gérer mes sujets »', async ({ page }) => {
  await seConnecterDepuis(page, '/veille', 'jules')
  await expect(page.getByRole('heading', { name: 'Ma veille', level: 1 })).toBeVisible()
  const navigation = page.getByRole('navigation', { name: 'Navigation principale' })

  const reponse = page.waitForResponse((lue) => lue.url().includes('/api/v1/me/actualites?'))
  await ouvrirParLaNavigation(page, 'Actualités', 'Toutes les actualités')
  expect((await reponse).status()).toBe(200)
  await expect(page).toHaveURL(/#\/actualites$/)
  await expect(page.getByRole('heading', { name: 'Actualités', level: 1 })).toBeVisible()
  await expect(page.locator('[data-champ="vide"]')).toContainText('Aucune actualité pour l’instant')
  // L'entrée « Actualités » porte le repère de la page courante ; le sous-menu s'est refermé au choix de l'entrée.
  const parent = navigation.getByRole('button', { name: 'Actualités' })
  await expect(parent).toHaveAttribute('aria-current', 'true')
  await expect(parent).toHaveAttribute('aria-expanded', 'false')

  await ouvrirParLaNavigation(page, 'Actualités', 'Gérer mes sujets')
  await expect(page).toHaveURL(/#\/decouvrir$/)
  await expect(page.getByRole('heading', { name: 'Découvrir', level: 1 })).toBeVisible()
  await expect(navigation.getByRole('button', { name: 'Actualités' })).not.toHaveAttribute('aria-current', 'true')
  await expect(navigation.getByRole('button', { name: 'Suivre' })).toHaveAttribute('aria-current', 'true')
})
