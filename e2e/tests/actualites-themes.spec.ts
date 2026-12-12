// Actualités rangées par thème sur la pile réelle (PRF-13-S1, PRF-13-S5, WEB-05-S1, WEB-08, WEB-11 ; jeu de démonstration des
// captures du guide, changement refondre-navigation-et-pages, tâche 5.1) : carla suit des sources web
// personnelles rangées dans « Développement » et « Sécurité » ou sans thème (donnees/actualites.sql, réécrites par
// preparerActualites). Le filtre de « Actualités » propose chaque thème avec son total puis « Sans thème » ; un thème
// restreint la liste ; l'actualité citée par deux sources ne paraît qu'une fois ; « Gérer l’actualité » donne une vignette
// par thème, qui mène à « Sources » restreinte à ce thème. Aucune donnée n'est modifiée par le parcours.
import { ACTUALITES, COMPTE_ACTUALITES, preparerActualites } from '../support/donnees'
import { expect, seConnecterDepuis, test } from '../support/fixtures'

const [DEVELOPPEMENT, SECURITE] = ACTUALITES.themes
const TOTAL = DEVELOPPEMENT.actualites + SECURITE.actualites + ACTUALITES.sansTheme.actualites

test.beforeAll(async () => {
  await preparerActualites()
})

test('PRF-13-S1, PRF-13-S5, WEB-05-S1 : filtre par thème, actualité citée deux fois montrée une fois', async ({ page }) => {
  await seConnecterDepuis(page, '/actualites', COMPTE_ACTUALITES)
  await expect(page.getByRole('heading', { name: 'Actualités', level: 1 })).toBeVisible()
  const listeActualites = page.getByRole('list', { name: 'Actualités', exact: true })
  const titres = listeActualites.getByRole('heading', { level: 2 })
  await expect(titres).toHaveCount(TOTAL)
  await expect(listeActualites.getByRole('heading', { name: ACTUALITES.citeeDeuxFois, level: 2 })).toHaveCount(1)

  const filtre = page.getByRole('navigation', { name: 'Thèmes des actualités' })
  await expect(filtre.getByRole('link')).toHaveText([
    'Tous',
    `${DEVELOPPEMENT.nom} (${DEVELOPPEMENT.actualites})`,
    `${SECURITE.nom} (${SECURITE.actualites})`,
    `Sans thème (${ACTUALITES.sansTheme.actualites})`,
  ])

  await filtre.getByRole('link', { name: `${SECURITE.nom} (${SECURITE.actualites})` }).click()
  await expect(filtre.getByRole('link', { name: `${SECURITE.nom} (${SECURITE.actualites})` })).toHaveAttribute('aria-current', 'page')
  await expect(titres).toHaveCount(SECURITE.actualites)

  await filtre.getByRole('link', { name: `Sans thème (${ACTUALITES.sansTheme.actualites})` }).click()
  await expect(titres).toHaveCount(ACTUALITES.sansTheme.actualites)
})

test('WEB-08, WEB-11 : vignettes des thèmes de « Gérer l’actualité », puis « Sources » restreinte au thème, avec sa provenance', async ({ page }) => {
  await seConnecterDepuis(page, '/abonner/actualite', COMPTE_ACTUALITES)
  await expect(page.getByRole('heading', { name: 'Gérer l’actualité', level: 1 })).toBeVisible()
  const vignettes = page.locator('[data-section="themes-sources"]').getByRole('link')
  // Nom du thème et nombre de sources sont deux blocs de la vignette, sans blanc entre eux dans le texte.
  await expect(vignettes).toHaveText([
    new RegExp(`^${DEVELOPPEMENT.nom}\\s*${DEVELOPPEMENT.sources} sources$`),
    new RegExp(`^${SECURITE.nom}\\s*${SECURITE.sources} sources$`),
  ])

  await vignettes.filter({ hasText: DEVELOPPEMENT.nom }).click()
  await expect(page.getByRole('heading', { name: `Sources : ${DEVELOPPEMENT.nom}`, level: 1 })).toBeVisible()
  await expect(page.getByRole('combobox', { name: /^Thème de / })).toHaveCount(DEVELOPPEMENT.sources)
  await expect(page.getByText('Thème automatique', { exact: true })).toHaveCount(DEVELOPPEMENT.sources)

  await page.getByRole('link', { name: 'Toutes les sources' }).click()
  await expect(page.getByRole('heading', { name: 'Sources', level: 1 })).toBeVisible()
  const total = DEVELOPPEMENT.sources + SECURITE.sources + ACTUALITES.sansTheme.sources
  await expect(page.getByRole('combobox', { name: /^Thème de / })).toHaveCount(total)
  await expect(page.getByText('Thème choisi', { exact: true })).toHaveCount(SECURITE.sources)
  await expect(page.getByRole('listitem').filter({ hasText: ACTUALITES.sourceEnErreur })).toContainText('En erreur')
})
