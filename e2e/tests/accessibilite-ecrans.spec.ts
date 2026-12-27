// Audit d'accessibilité des écrans de gestion (AUD-TST-23) : vue d'inventaire, actions de la page « Mes abonnements »,
// traitement des impacts d'un avis, pages « ARGOS en bref » et « Guide utilisateur », et page « Gérer ma veille »
// dans les quatre mises en page. Chaque écran
// est audité sur la pile réelle, avec le jeu de données des parcours (support/donnees.ts) : contrastes, parcours au
// clavier et focus, noms accessibles, redistribution à 320 px (support/audit-accessibilite.ts). Aucune donnée n'est
// modifiée : les actions sont ouvertes, puis annulées ; seule la mise en page du compte de « Gérer ma veille » change, puis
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
/** « ARGOS en bref » : encadré d'état et de versions, puis présentation : 19 textes mesurés. */
const TEXTES_ARGOS_EN_BREF_MIN = 15
const TEXTES_GUIDE_MIN = 30
const TEXTES_GERER_VEILLE_MIN = 20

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

test('« ARGOS en bref » : état, versions et présentation, sans session', async ({ page }) => {
  await page.goto('/#/a-propos')
  await expect(page.locator('[data-version-serveur]')).toHaveText(/\S/)
  await auditerZone(page, 'main', TEXTES_ARGOS_EN_BREF_MIN)
})

test('« Guide utilisateur » : sommaire, rubriques et captures légendées, sans session', async ({ page }) => {
  await page.goto('/#/a-propos/guide')
  await expect(page.getByRole('heading', { name: 'Guide utilisateur', level: 1 })).toBeVisible()
  await expect(page.locator('[data-rubrique-guide]').first()).toBeVisible()
  await auditerZone(page, 'main', TEXTES_GUIDE_MIN)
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

for (const [theme, colorScheme] of [['clair', 'light'], ['sombre', 'dark']] as const) {
  test(`« Sources officielles » (COL-18) : sources et Journal officiel, événements ouverts, thème ${theme}`, async ({ page }) => {
    await page.emulateMedia({ colorScheme })
    await seConnecterDepuis(page, '/exploitation/sources', 'alice')
    const source = page.locator('[data-source="OSV"]')
    await expect(source.locator('[data-champ="etat"]')).not.toHaveText('')
    await expect(page.getByRole('heading', { name: 'Journal officiel' })).toBeVisible()
    await expect(page.locator('[data-champ="etat-journal"]')).not.toHaveText('')
    await source.getByRole('button', { name: /^Événements/ }).click()
    await expect(source.locator('[data-liste-pliee="evenements"]').locator('[data-vide], li').first()).toBeVisible()
    await auditerZone(page, 'main', TEXTES_ZONE_MIN)
  })
}

test('COL-18-S5 : « Sources officielles » refuse un autre compte, sans aucune donnée', async ({ page }) => {
  await seConnecterDepuis(page, '/exploitation/sources', 'jules')
  await expect(page.locator('[data-erreur="sources-officielles"]')).toBeVisible()
  await expect(page.locator('[data-source]')).toHaveCount(0)
  await expect(page.locator('#titre-journal-officiel')).toHaveCount(0)
  await auditerZone(page, 'main', TEXTES_ZONE_MIN)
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

test.describe('« Gérer ma veille » : catalogue des sujets en vignettes, dans chaque mise en page', () => {
  test.beforeAll(preparerSujets)
  test.afterAll(() => fixerPreferences(COMPTE_SUJETS, ['expert-metier'], 'classique'))

  for (const identifiant of MISES_EN_PAGE) {
    test(`« ${identifiant} » : onglet, recherche, vignettes et boutons de suivi`, async ({ page }) => {
      await fixerPreferences(COMPTE_SUJETS, ['expert-metier'], identifiant)
      await seConnecterDepuis(page, '/abonner/veille', COMPTE_SUJETS)
      await expect(page.getByRole('heading', { name: 'Gérer ma veille', level: 1 })).toBeVisible()
      await expect(page.locator(`[data-liste-sujets="${identifiant}"]`)).toBeVisible()
      await expect(page.locator('[data-sujet]').first()).toBeVisible()
      await auditerZone(page, 'main', TEXTES_GERER_VEILLE_MIN)
    })
  }
})
