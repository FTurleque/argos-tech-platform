// « Suivre le marché » dans « Gérer l’actualité » sur la pile réelle (barometres-emploi, tâche 4.1 ; EMP-03-S1,
// EMP-03-S4, EMP-05, EMP-07-S1) : `hugo`, dont le profil `emploi` est inactif, ouvre « Gérer l’actualité » par le
// sous-menu « S’abonner », bascule vers « Suivre le marché », cherche « développeur » (le métier M1805 est trouvé par
// son appellation), choisit le département du Rhône et suit
// le baromètre : abonnement personnel `BAROMETRE=M1805:DEP-69` créé, profil `emploi` activé, baromètre listé dans « Mes
// baromètres » sans nombre de personnes (un seul compte, sous le seuil de 5). Il ne le suit plus au clavier depuis « Mes
// baromètres » (abonnement supprimé, profil conservé, focus rendu au titre de la liste). La mention « Source : France Travail »
// est du texte ; aucune requête d'image ne part vers une autre origine que celle d'Argos, et la page ne contient aucune image.
// Données : support/donnees.ts, `preparerMarche` (compte de hugo, extrait du ROME de donnees/emploi.sql). Non exécuté hors CI
// (Playwright).
import type { Page } from '@playwright/test'
import { abonnementsDuBarometre, api, COMPTE_MARCHE, preparerMarche } from '../support/donnees'
import { ouvrirParLaNavigation } from '../support/ecrans'
import { expect, seConnecterDepuis, test } from '../support/fixtures'

const BAROMETRE = 'M1805:DEP-69'
const INTITULE = 'Études et développement informatique'
const REPONSE_SUIVI = /\/api\/v1\/emploi\/barometres\/M1805(%3A|:)DEP-69$/
const REPONSE_CREATION = /\/api\/v1\/emploi\/barometres$/
const RESULTATS = '[data-zone="resultats"]'
const SUIVIS = '[data-zone="suivis"]'
const VIGNETTE = `[data-barometre="${BAROMETRE}"]`
const SUIVRE = { name: `Suivre ${INTITULE}, Rhône`, exact: true } as const
const SUIVI = { name: `Suivi ${INTITULE}, Rhône`, exact: true } as const
const NE_PLUS_SUIVRE = { name: `Ne plus suivre ${INTITULE}, Rhône`, exact: true } as const

interface Preferences {
  profilsActifs: string[]
}

test.beforeAll(async () => {
  await preparerMarche()
})

async function seConnecter(page: Page): Promise<void> {
  await seConnecterDepuis(page, '/veille', COMPTE_MARCHE)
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

async function ouvrirSuivreLeMarche(page: Page): Promise<void> {
  await ouvrirParLaNavigation(page, 'S’abonner', 'Gérer l’actualité')
  await expect(page.getByRole('heading', { name: 'Gérer l’actualité', level: 1 })).toBeVisible()
  await page.getByRole('button', { name: 'Suivre le marché', exact: true }).click()
  await expect(page.getByRole('button', { name: 'Suivre le marché', exact: true })).toHaveAttribute('aria-pressed', 'true')
  const mention = page.locator('[data-champ="mentions-source"]')
  await expect(mention).toContainText('Source : France Travail')
  await expect(mention.locator('img, a')).toHaveCount(0)
  await expect(page.getByRole('combobox', { name: 'Territoire' })).toHaveValue('FR')
  await expect(page.locator('[data-champ="vide-suivis"]')).toHaveText('Vous ne suivez aucun baromètre.')
}

async function chercherDeveloppeurDansLeRhone(page: Page): Promise<void> {
  await page.getByRole('combobox', { name: 'Territoire' }).selectOption({ label: 'Rhône' })
  await page.getByRole('searchbox', { name: 'Rechercher un métier' }).fill('développeur')
  await page.getByRole('button', { name: 'Rechercher', exact: true }).click()
  await expect(page.locator(`${RESULTATS} ${VIGNETTE} h3`)).toHaveText(INTITULE)
  await expect(page.locator(`${RESULTATS} ${VIGNETTE} [data-champ="territoire"]`)).toHaveText('Territoire : Rhône')
  await expect(page.locator(`${RESULTATS} ${VIGNETTE} [data-champ="appellation"]`)).toHaveText('Appellation : Développeur informatique')
  await expect(page.locator(`${RESULTATS}`).getByRole('button', SUIVRE)).toBeVisible()
}

async function suivreLeBarometre(page: Page): Promise<void> {
  expect((await api<Preferences>(COMPTE_MARCHE, '/api/v1/preferences')).profilsActifs).not.toContain('emploi')
  const reponse = page.waitForResponse((lue) => REPONSE_CREATION.test(lue.url()) && lue.request().method() === 'POST')
  await page.locator(RESULTATS).getByRole('button', SUIVRE).click()
  expect((await reponse).status()).toBe(201)
  await expect(page.locator(RESULTATS).getByRole('button', SUIVI)).toBeVisible()
  await expect(page.locator('[data-champ="annonce-marche"]')).toHaveText(`Vous suivez « ${INTITULE}, Rhône ».`)
  await expect(page.locator(`${SUIVIS} ${VIGNETTE} h3`)).toHaveText(INTITULE)
  const abonnements = await abonnementsDuBarometre(COMPTE_MARCHE, BAROMETRE)
  expect(abonnements).toHaveLength(1)
  expect((await api<Preferences>(COMPTE_MARCHE, '/api/v1/preferences')).profilsActifs).toContain('emploi')
}

async function verifierSeuilDuNombreDePersonnes(page: Page): Promise<void> {
  await expect(page.locator(`${VIGNETTE} [data-champ="suiveurs"]`)).toHaveCount(0)
  await expect(page.locator(SUIVIS)).not.toContainText(/personnes? suivent?|moins de/)
}

async function nePlusSuivreAuClavier(page: Page): Promise<void> {
  await page.getByRole('searchbox', { name: 'Rechercher un métier' }).focus()
  await page.locator(SUIVIS).getByRole('button', SUIVI).focus()
  await expect(page.locator(SUIVIS).getByRole('button', NE_PLUS_SUIVRE)).toBeFocused()
  const reponse = page.waitForResponse((lue) => REPONSE_SUIVI.test(lue.url()) && lue.request().method() === 'DELETE')
  await page.keyboard.press('Enter')
  expect((await reponse).status()).toBe(204)
  await expect(page.getByRole('heading', { name: 'Mes baromètres', level: 2 })).toBeFocused()
  await expect(page.locator('[data-champ="annonce-marche"]')).toHaveText(`Vous ne suivez plus « ${INTITULE}, Rhône ».`)
  await expect(page.locator(`${SUIVIS} [data-barometre]`)).toHaveCount(0)
  await expect(page.locator('[data-champ="vide-suivis"]')).toHaveText('Vous ne suivez aucun baromètre.')
  await expect(page.locator(RESULTATS).getByRole('button', SUIVRE)).toBeVisible()
  expect(await abonnementsDuBarometre(COMPTE_MARCHE, BAROMETRE)).toHaveLength(0)
  expect((await api<Preferences>(COMPTE_MARCHE, '/api/v1/preferences')).profilsActifs).toContain('emploi')
}

test('EMP-03-S1, EMP-03-S4, EMP-05, EMP-07-S1 : suivre le baromètre « développeur, Rhône » puis ne plus le suivre, sans image', async ({
  page,
}) => {
  await test.step('connexion de hugo, avant l’écoute des images', () => seConnecter(page))
  const images = enregistrerImages(page)

  await test.step('« Suivre le marché » s’ouvre dans « Gérer l’actualité », mention « Source : France Travail » en texte', () =>
    ouvrirSuivreLeMarche(page))
  await test.step('la recherche « développeur » trouve le métier par son appellation, pour le territoire choisi', () =>
    chercherDeveloppeurDansLeRhone(page))
  await test.step('EMP-03-S1 : « Suivre » crée l’abonnement personnel et active le profil emploi', () => suivreLeBarometre(page))
  await test.step('EMP-07-S1 : un seul compte, sous le seuil de 5 : aucun nombre de personnes n’est écrit', () =>
    verifierSeuilDuNombreDePersonnes(page))
  await test.step('EMP-03-S4 : « Ne plus suivre », atteint au clavier, supprime l’abonnement et garde le profil', () =>
    nePlusSuivreAuClavier(page))

  await expect(page.locator('img')).toHaveCount(0)
  expect(images.filter((adresse) => new URL(adresse).origin !== new URL(page.url()).origin)).toEqual([])
})
