// Page « Gérer ma veille » sur la pile réelle (suivre-des-sujets, tâche 7.4 ; SUJ-02-S1, SUJ-03-S1, SUJ-04-S1, SUJ-05, SUJ-07-S1 ;
// `hugo`, dont le profil `developpeur` est inactif, ouvre « Gérer ma veille » par le sous-menu « S’abonner », voit les dix sujets de
// départ de la catégorie Développement, suit « Python » (abonnement personnel `SUJET=python` créé, profil `developpeur`
// activé), puis ne le suit plus au clavier (abonnement supprimé, profil conservé). Aucune requête d'image ne part vers une
// autre origine que celle d'Argos, et la page ne contient aucune image : les icônes sont dessinées par l'IHM.
// Données : support/donnees.ts, `preparerSujets` (compte et état initial de hugo).
import type { Page } from '@playwright/test'
import { abonnementsDuSujet, api, COMPTE_SUJETS, preparerSujets } from '../support/donnees'
import { ouvrirParLaNavigation } from '../support/ecrans'
import { expect, seConnecterDepuis, test } from '../support/fixtures'

const SUJETS_DE_DEPART = ['Docker', 'Java', 'Kotlin', 'Node.js', 'OpenJDK', 'PostgreSQL', 'Python', 'Quarkus', 'Spring Boot', 'Vue.js']
const REPONSE_SUIVI = '/api/v1/sujets/python/suivi'

interface Preferences {
  profilsActifs: string[]
}

test.beforeAll(async () => {
  await preparerSujets()
})

const SUIVRE_PYTHON = { name: 'Suivre Python', exact: true } as const
const SUIVI_PYTHON = { name: 'Suivi Python', exact: true } as const

async function seConnecter(page: Page): Promise<void> {
  await seConnecterDepuis(page, '/veille', COMPTE_SUJETS)
  await expect(page.getByRole('heading', { name: 'Ma veille', level: 1 })).toBeVisible()
}

/** Adresses des images demandées dès l'appel : à appeler une fois connecté, la page de connexion de l'émetteur OIDC a les siennes. */
function enregistrerImages(page: Page): string[] {
  const images: string[] = []
  page.on('request', (requete) => {
    if (requete.resourceType() === 'image') images.push(requete.url())
  })
  return images
}

async function ouvrirGererVeille(page: Page): Promise<void> {
  await ouvrirParLaNavigation(page, 'S’abonner', 'Gérer ma veille')
  await expect(page).toHaveURL(/#\/abonner\/veille$/)
  await expect(page.getByRole('heading', { name: 'Gérer ma veille', level: 1 })).toBeVisible()
  await expect(page.getByRole('tab', { name: 'Développement' })).toHaveAttribute('aria-selected', 'true')
  await expect(page.locator('[data-sujet] h2')).toHaveText(SUJETS_DE_DEPART)
  await expect(page.getByRole('button', SUIVRE_PYTHON)).toBeVisible()
}

async function verifierIconesSansImage(page: Page, images: string[]): Promise<void> {
  await expect(page.locator('[data-sujet] svg[aria-hidden="true"]')).toHaveCount(SUJETS_DE_DEPART.length)
  await expect(page.locator('img')).toHaveCount(0)
  expect(images.filter((adresse) => new URL(adresse).origin !== new URL(page.url()).origin)).toEqual([])
}

async function suivrePython(page: Page): Promise<void> {
  expect((await api<Preferences>(COMPTE_SUJETS, '/api/v1/preferences')).profilsActifs).not.toContain('developpeur')
  const reponse = page.waitForResponse((lue) => lue.url().endsWith(REPONSE_SUIVI) && lue.request().method() === 'POST')
  await page.getByRole('button', SUIVRE_PYTHON).click()
  expect((await reponse).status()).toBe(201)
  await expect(page.getByRole('button', SUIVI_PYTHON)).toBeVisible()
  await expect(page.locator('[data-champ="annonce"]')).toHaveText('Vous suivez « Python ».')
  expect(await abonnementsDuSujet(COMPTE_SUJETS, 'python')).toHaveLength(1)
  expect((await api<Preferences>(COMPTE_SUJETS, '/api/v1/preferences')).profilsActifs).toContain('developpeur')
}

async function nePlusSuivrePythonAuClavier(page: Page): Promise<void> {
  await page.getByRole('searchbox', { name: 'Rechercher un sujet' }).focus()
  await page.getByRole('button', SUIVI_PYTHON).focus()
  await expect(page.getByRole('button', { name: 'Ne plus suivre Python', exact: true })).toBeFocused()
  const reponse = page.waitForResponse((lue) => lue.url().endsWith(REPONSE_SUIVI) && lue.request().method() === 'DELETE')
  await page.keyboard.press('Enter')
  expect((await reponse).status()).toBe(204)
  await expect(page.getByRole('button', SUIVRE_PYTHON)).toBeFocused()
  await expect(page.locator('[data-champ="annonce"]')).toHaveText('Vous ne suivez plus « Python ».')
  expect(await abonnementsDuSujet(COMPTE_SUJETS, 'python')).toHaveLength(0)
  expect((await api<Preferences>(COMPTE_SUJETS, '/api/v1/preferences')).profilsActifs).toContain('developpeur')
}

test('SUJ-02-S1, SUJ-03-S1, SUJ-04-S1, SUJ-07-S1 : suivre « Python » dans « Gérer ma veille », puis plus, sans image', async ({
  page,
}) => {
  await test.step('connexion de hugo, avant l’écoute des images', () => seConnecter(page))
  const images = enregistrerImages(page)

  await test.step('« Gérer ma veille » s’ouvre par le sous-menu « S’abonner » et montre les dix sujets de départ', () =>
    ouvrirGererVeille(page))
  await test.step('SUJ-07-S1 : icônes dessinées sur place, aucune image, aucune requête d’image externe', () =>
    verifierIconesSansImage(page, images))
  await test.step('SUJ-03-S1 : « Suivre » crée l’abonnement personnel et active le profil developpeur', () => suivrePython(page))
  await test.step('SUJ-04-S1 : « Ne plus suivre », atteint au clavier, supprime l’abonnement et garde le profil', () =>
    nePlusSuivrePythonAuClavier(page))

  expect(images.filter((adresse) => new URL(adresse).origin !== new URL(page.url()).origin)).toEqual([])
})

test('AFF-08-S4 : vignettes de « Gérer ma veille » par trois au plus, puis deux et une quand la largeur diminue', async ({ page }) => {
  await seConnecter(page)
  await ouvrirGererVeille(page)
  for (const [largeur, colonnes] of [[1920, 3], [1000, 2], [320, 1]] as const) {
    await page.setViewportSize({ width: largeur, height: 900 })
    await expect.poll(async () => {
      const gauches = await page.locator('[data-sujet]').evaluateAll((vignettes) =>
        vignettes.map((vignette) => Math.round(vignette.getBoundingClientRect().left)))
      return new Set(gauches).size
    }, { message: `colonnes de vignettes à ${largeur} px` }).toBe(colonnes)
    expect(await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)).toBeLessThanOrEqual(0)
  }
})
