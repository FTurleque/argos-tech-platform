// Page « Actualités » et navigation sur la pile réelle (AFF-10, PRF-23) : le lien « Actualités » de la barre ouvre la
// page, lue sur l'API réelle (`GET /api/v1/me/actualites`) ; un compte sans source suivie voit l'invitation, son lien
// mène à « Gérer l’actualité » dont le sous-menu « S’abonner » porte alors le repère. Aucune donnée n'est modifiée.
import { ouvrirParLaNavigation } from '../support/ecrans'
import { expect, seConnecterDepuis, test } from '../support/fixtures'

test('AFF-10, PRF-23 : « Actualités » ouverte par la barre, sans source suivie, puis « Gérer l’actualité »', async ({ page }) => {
  await seConnecterDepuis(page, '/veille', 'jules')
  await expect(page.getByRole('heading', { name: 'Ma veille', level: 1 })).toBeVisible()
  const navigation = page.getByRole('navigation', { name: 'Navigation principale' })

  const reponse = page.waitForResponse((lue) => lue.url().includes('/api/v1/me/actualites?'))
  await ouvrirParLaNavigation(page, null, 'Actualités')
  expect((await reponse).status()).toBe(200)
  await expect(page).toHaveURL(/#\/actualites$/)
  await expect(page.getByRole('heading', { name: 'Actualités', level: 1 })).toBeVisible()
  await expect(page.locator('[data-champ="vide"]')).toContainText('Aucune actualité pour l’instant')
  // Le filtre par thème est dans la page : « Tous » est la position courante.
  const filtre = page.getByRole('navigation', { name: 'Thèmes des actualités' })
  await expect(filtre.getByRole('link', { name: 'Tous' })).toHaveAttribute('aria-current', 'page')
  await expect(navigation.getByRole('link', { name: 'Actualités', exact: true })).toHaveAttribute('aria-current', 'page')

  await page.locator('[data-champ="vide"]').getByRole('link', { name: 'Gérer l’actualité' }).click()
  await expect(page).toHaveURL(/#\/abonner\/actualite$/)
  await expect(page.getByRole('heading', { name: 'Gérer l’actualité', level: 1 })).toBeVisible()
  await expect(navigation.getByRole('button', { name: 'S’abonner' })).toHaveAttribute('aria-current', 'true')
})
