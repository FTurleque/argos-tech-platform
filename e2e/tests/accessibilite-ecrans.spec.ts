// Audit d'accessibilité des écrans de gestion (AUD-TST-23) : vue d'inventaire, actions de la page « Abonnements »,
// traitement des impacts d'un avis, page « À propos » et page « Découvrir » dans les quatre mises en page. Chaque écran
// est audité sur la pile réelle, avec le jeu de données des parcours (support/donnees.ts) : contrastes, parcours au
// clavier et focus, noms accessibles, redistribution à 320 px (support/audit-accessibilite.ts). Aucune donnée n'est
// modifiée : les actions sont ouvertes, puis annulées ; seule la mise en page du compte de « Découvrir » change, puis
// revient à « classique ».
import { auditerZone } from '../support/audit-accessibilite'
import { COMPTE_SUJETS, fixerPreferences, identifiantEspaceRadar, INVENTAIRE, preparerSujets, RADAR, VEILLE } from '../support/donnees'
import { MISES_EN_PAGE } from '../support/ecrans'
import { expect, seConnecterDepuis, test } from '../support/fixtures'

/** Avis V1 du jeu de veille (donnees/veille.sql), qui touche « Paie E2E veille » de l'espace A, administré par ines. */
const AVIS_ESPACE_A = '0e2e0000-0000-4000-8000-0000000001a1'
const ZONE_ABONNEMENTS = 'section[aria-labelledby="titre-abonnements"]'
const ZONE_IMPACTS = '[data-traitement-impacts]'
const ZONE_INTEGRITE = 'section[aria-labelledby="titre-integrite"]'
const ZONE_DETTES = 'section[aria-labelledby="titre-dettes"]'
const ZONE_SUGGESTIONS = 'section[aria-labelledby="titre-suggestions"]'
/** Textes mesurés au moins dans chaque zone : la mesure porte bien sur un écran rendu. */
const TEXTES_INVENTAIRE_MIN = 20
const TEXTES_ZONE_MIN = 3
const TEXTES_A_PROPOS_MIN = 30
const TEXTES_DECOUVRIR_MIN = 20

test('vue d’inventaire : synthèse, dépôts, composants paginés et écartés', async ({ page }) => {
  await seConnecterDepuis(page, `/inventaire/${INVENTAIRE.projet}`, 'alice')
  await expect(page.getByRole('table', { name: /^Composants inventoriés du projet / })).toBeVisible()
  await auditerZone(page, 'main', TEXTES_INVENTAIRE_MIN)
})

test('« Mes abonnements » : état et actions de chaque abonnement, confirmation de suppression', async ({ page }) => {
  await seConnecterDepuis(page, '/abonnements', 'jules')
  const abonnements = page.getByRole('region', { name: 'Mes abonnements' })
  await expect(abonnements.getByRole('listitem').first()).toBeVisible()
  await auditerZone(page, ZONE_ABONNEMENTS, TEXTES_ZONE_MIN)
  await abonnements.getByRole('listitem').first().getByRole('button', { name: 'Supprimer' }).click()
  await expect(abonnements.getByRole('group', { name: 'Confirmer la suppression' })).toBeVisible()
  await auditerZone(page, ZONE_ABONNEMENTS, TEXTES_ZONE_MIN)
  await abonnements.getByRole('button', { name: 'Annuler' }).click()
  await expect(abonnements.getByRole('group', { name: 'Confirmer la suppression' })).toHaveCount(0)
})

test('« À propos » : état, versions, guide d’utilisation et présentation, sans session', async ({ page }) => {
  await page.goto('/#/a-propos')
  await expect(page.locator('[data-version-serveur]')).toHaveText(/\S/)
  await auditerZone(page, 'main', TEXTES_A_PROPOS_MIN)
})

test('traitement des impacts : état, historique, actions et formulaire de transition', async ({ page }) => {
  await seConnecterDepuis(page, `/signaux/${AVIS_ESPACE_A}`, 'ines')
  const impact = page.locator(`${ZONE_IMPACTS} [data-impact]`).filter({ hasText: VEILLE.projetA })
  await expect(impact.locator('[data-champ="etat"]')).toBeVisible()
  await auditerZone(page, ZONE_IMPACTS, TEXTES_ZONE_MIN)
  await impact.getByRole('button', { name: 'Historique et actions' }).click()
  await expect(impact.locator('[data-actions]')).toBeVisible()
  await auditerZone(page, ZONE_IMPACTS, TEXTES_ZONE_MIN)
  await impact.locator('[data-actions]').getByRole('button').first().click()
  await expect(impact.locator('form')).toBeVisible()
  await auditerZone(page, ZONE_IMPACTS, TEXTES_ZONE_MIN)
  await impact.locator('form').getByRole('button', { name: 'Annuler' }).click()
  await expect(impact.locator('form')).toHaveCount(0)
})

test('« Intégrité des impacts » : rapport de l’exploitant, puis refus sans chiffre pour un compte sans ce droit', async ({ page }) => {
  await seConnecterDepuis(page, '/exploitation/integrite', 'alice')
  await expect(page.getByRole('heading', { name: 'Intégrité des impacts' })).toBeVisible()
  await expect(page.locator('[data-champ="verdict"]')).toContainText(/\d+ impacts? contrôlés?/)
  await expect(page.locator('[data-tableau="integrite"] [data-anomalie]')).toHaveCount(5)
  await auditerZone(page, ZONE_INTEGRITE, TEXTES_ZONE_MIN)
})

test('« Intégrité des impacts » : un compte sans le droit d’exploitation voit son refus, sans aucun chiffre', async ({ page }) => {
  await seConnecterDepuis(page, '/exploitation/integrite', 'jules')
  await expect(page.locator('[data-erreur="integrite"]')).toBeVisible()
  await expect(page.locator('[data-tableau="integrite"]')).toHaveCount(0)
  await expect(page.locator('[data-champ="verdict"]')).toHaveText('')
  await auditerZone(page, ZONE_INTEGRITE, TEXTES_ZONE_MIN)
})

test('radar : dettes de version et suggestions en attente paginées, avant et après « Page suivante »', async ({ page }) => {
  const espace = await identifiantEspaceRadar()
  await seConnecterDepuis(page, `/espaces/${espace}/radar`, 'alice')
  await expect(page.getByRole('heading', { name: /^Radar de l’espace / })).toBeVisible()

  const dettes = page.locator(ZONE_DETTES)
  await expect(dettes.locator('[data-champ="total-dettes"]')).toHaveText(`${RADAR.elements} dettes de version.`)
  await expect(dettes.locator('[data-liste="dettes"] > li')).toHaveCount(RADAR.taillePage)
  await auditerZone(page, ZONE_DETTES, TEXTES_ZONE_MIN)
  await dettes.getByRole('button', { name: 'Page suivante' }).click()
  await expect(dettes.locator('[data-champ="position-dettes"]')).toHaveText('Page 2 sur 2')
  await expect(dettes.locator('[data-liste="dettes"] > li')).toHaveCount(RADAR.elements - RADAR.taillePage)
  await auditerZone(page, ZONE_DETTES, TEXTES_ZONE_MIN)

  const suggestions = page.locator(ZONE_SUGGESTIONS)
  await expect(suggestions.locator('[data-liste="suggestions"] > li')).toHaveCount(RADAR.taillePage)
  await auditerZone(page, ZONE_SUGGESTIONS, TEXTES_ZONE_MIN)
  await suggestions.getByRole('button', { name: 'Page suivante' }).click()
  await expect(suggestions.locator('[data-champ="position-suggestions"]')).toHaveText('Page 2 sur 2')
  await expect(suggestions.locator('[data-liste="suggestions"] > li')).toHaveCount(RADAR.elements - RADAR.taillePage)
  await auditerZone(page, ZONE_SUGGESTIONS, TEXTES_ZONE_MIN)
})

test.describe('« Découvrir » : catalogue des sujets en vignettes, dans chaque mise en page', () => {
  test.beforeAll(preparerSujets)
  test.afterAll(() => fixerPreferences(COMPTE_SUJETS, ['expert-metier'], 'classique'))

  for (const identifiant of MISES_EN_PAGE) {
    test(`« ${identifiant} » : onglet, recherche, vignettes et boutons de suivi`, async ({ page }) => {
      await fixerPreferences(COMPTE_SUJETS, ['expert-metier'], identifiant)
      await seConnecterDepuis(page, '/decouvrir', COMPTE_SUJETS)
      await expect(page.getByRole('heading', { name: 'Découvrir', level: 1 })).toBeVisible()
      await expect(page.locator(`[data-liste-sujets="${identifiant}"]`)).toBeVisible()
      await expect(page.locator('[data-sujet]').first()).toBeVisible()
      await auditerZone(page, 'main', TEXTES_DECOUVRIR_MIN)
    })
  }
})
