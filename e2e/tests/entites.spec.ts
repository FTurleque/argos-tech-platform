// Recherche et suivi d'entités dans « Gérer l’actualité » sur la pile réelle (suivre-des-entites-cinema, tâche 5.3 ; ENT-02-S2,
// ENT-02-S3, ENT-03-S1, ENT-03-S2, ENT-10-S2) : `hugo`, dont le profil `culture` est inactif, ouvre « Gérer l’actualité » par le
// sous-menu « S’abonner », bascule vers « Entités du cinéma et des séries » et cherche « Star Wars ». La pile de test n'a aucune
// clé TMDB : la recherche externe est indisponible, l'univers `univers:star-wars` (fiche locale de l'exploitant) est restitué
// avec son type, son indice et la mention « Recherche externe indisponible ». Les mentions de TMDB et de JustWatch sont du
// texte. `hugo` choisit ses options (sans les bandes-annonces, territoire Belgique) et suit l'univers (abonnement personnel
// `ENTITE=univers:star-wars` créé avec ces options, profil `culture` activé), puis ne le suit plus au clavier (abonnement
// supprimé, profil conservé). Aucune requête d'image ne part vers une autre origine que celle d'Argos, et la page ne contient
// aucune image. Données : support/donnees.ts, `preparerEntites`.
// Second parcours (suivre-des-entites-musique, tâche 3.3 ; ENT-12, ENT-13) : le filtre de type propose « Artiste » et « Label » ;
// la pile de test n'a aucun contact MusicBrainz, la recherche d'un artiste ne trouve rien. Non exécuté hors CI (Playwright).
import type { Page } from '@playwright/test'
import { abonnementsDeLEntite, api, COMPTE_ENTITES, preparerEntites } from '../support/donnees'
import { ouvrirParLaNavigation } from '../support/ecrans'
import { expect, seConnecterDepuis, test } from '../support/fixtures'

const UNIVERS = 'univers:star-wars'
const REPONSE_SUIVI = /\/api\/v1\/entites\/univers(%3A|:)star-wars\/suivi$/
const VIGNETTE = `[data-entite="${UNIVERS}"]`
const SUIVRE = { name: 'Suivre Star Wars', exact: true } as const
const SUIVI = { name: 'Suivi Star Wars', exact: true } as const

interface Preferences {
  profilsActifs: string[]
}

test.beforeAll(async () => {
  await preparerEntites()
})

async function seConnecter(page: Page): Promise<void> {
  await seConnecterDepuis(page, '/veille', COMPTE_ENTITES)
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

async function chercherStarWars(page: Page): Promise<void> {
  await ouvrirParLaNavigation(page, 'S’abonner', 'Gérer l’actualité')
  await expect(page.getByRole('heading', { name: 'Gérer l’actualité', level: 1 })).toBeVisible()
  await page.getByRole('button', { name: 'Entités du cinéma et des séries' }).click()
  await expect(page.getByRole('button', { name: 'Entités du cinéma et des séries' })).toHaveAttribute('aria-pressed', 'true')
  await page.getByRole('searchbox', { name: 'Rechercher une entité' }).fill('Star Wars')
  await page.getByRole('button', { name: 'Rechercher', exact: true }).click()
  await expect(page.locator(`${VIGNETTE} h2`)).toHaveText('Star Wars')
}

async function verifierVignetteEtMentions(page: Page): Promise<void> {
  await expect(page.locator(`${VIGNETTE} [data-champ="type"]`)).toHaveText('Univers')
  await expect(page.locator(`${VIGNETTE} [data-champ="indice"]`)).toHaveText('liste éditoriale')
  await expect(page.locator('[data-champ="externe-indisponible"]')).toHaveText(
    'Recherche externe indisponible : seules les fiches locales sont proposées.',
  )
  const mentions = page.locator('[data-champ="mentions-source"]')
  await expect(mentions).toContainText('TMDB')
  await expect(mentions).toContainText('JustWatch')
  await expect(mentions).toContainText('MusicBrainz')
  await expect(mentions.locator('img, a')).toHaveCount(0)
}

async function suivreAvecOptions(page: Page): Promise<void> {
  expect((await api<Preferences>(COMPTE_ENTITES, '/api/v1/preferences')).profilsActifs).not.toContain('culture')
  await page.getByRole('button', { name: 'Options Star Wars', exact: true }).click()
  const panneau = page.getByRole('form', { name: 'Options de suivi de Star Wars' })
  await expect(panneau.getByRole('checkbox')).toHaveCount(3)
  for (const nom of ['Actualités', 'Bandes-annonces', 'Sorties']) await expect(panneau.getByRole('checkbox', { name: nom })).toBeChecked()
  await expect(panneau.getByRole('combobox', { name: 'Territoire' })).toHaveValue('FR')
  await panneau.getByRole('checkbox', { name: 'Bandes-annonces' }).uncheck()
  await panneau.getByRole('combobox', { name: 'Territoire' }).selectOption('BE')
  const reponse = page.waitForResponse((lue) => REPONSE_SUIVI.test(lue.url()) && lue.request().method() === 'POST')
  await panneau.getByRole('button', { name: 'Suivre avec ces options' }).click()
  expect((await reponse).status()).toBe(201)
  await expect(page.getByRole('button', SUIVI)).toBeVisible()
  await expect(page.locator('[data-champ="annonce-entites"]')).toHaveText('Vous suivez « Star Wars ».')
  const [abonnement] = await abonnementsDeLEntite(COMPTE_ENTITES, UNIVERS)
  expect(abonnement.filters).toHaveLength(1)
  expect(abonnement.filters[0].options?.evenements).toEqual(['ACTUALITES', 'SORTIES'])
  expect(abonnement.filters[0].options?.territoire).toBe('BE')
  expect((await api<Preferences>(COMPTE_ENTITES, '/api/v1/preferences')).profilsActifs).toContain('culture')
}

async function nePlusSuivreAuClavier(page: Page): Promise<void> {
  await page.getByRole('searchbox', { name: 'Rechercher une entité' }).focus()
  await page.getByRole('button', SUIVI).focus()
  await expect(page.getByRole('button', { name: 'Ne plus suivre Star Wars', exact: true })).toBeFocused()
  const reponse = page.waitForResponse((lue) => REPONSE_SUIVI.test(lue.url()) && lue.request().method() === 'DELETE')
  await page.keyboard.press('Enter')
  expect((await reponse).status()).toBe(204)
  await expect(page.getByRole('button', SUIVRE)).toBeFocused()
  await expect(page.locator('[data-champ="annonce-entites"]')).toHaveText('Vous ne suivez plus « Star Wars ».')
  expect(await abonnementsDeLEntite(COMPTE_ENTITES, UNIVERS)).toHaveLength(0)
  expect((await api<Preferences>(COMPTE_ENTITES, '/api/v1/preferences')).profilsActifs).toContain('culture')
}

test('ENT-02-S2, ENT-02-S3, ENT-03-S1, ENT-03-S2, ENT-10-S2 : chercher, suivre puis ne plus suivre « Star Wars », sans image', async ({
  page,
}) => {
  await test.step('connexion de hugo, avant l’écoute des images', () => seConnecter(page))
  const images = enregistrerImages(page)

  await test.step('la recherche « Star Wars » restitue l’univers de l’exploitant', () => chercherStarWars(page))
  await test.step('type, indice, recherche externe indisponible, mentions de TMDB et de JustWatch en texte', () =>
    verifierVignetteEtMentions(page))
  await test.step('ENT-03-S1 : options choisies, « Suivre » crée l’abonnement personnel et active le profil culture', () =>
    suivreAvecOptions(page))
  await test.step('ENT-03-S2 : « Ne plus suivre », atteint au clavier, supprime l’abonnement et garde le profil', () =>
    nePlusSuivreAuClavier(page))

  await expect(page.locator('img')).toHaveCount(0)
  expect(images.filter((adresse) => new URL(adresse).origin !== new URL(page.url()).origin)).toEqual([])
})

test('ENT-12, ENT-13 : le type « Artiste » est proposé ; la pile de test n’a aucun contact MusicBrainz, aucune entité n’est trouvée', async ({
  page,
}) => {
  await test.step('connexion de hugo', () => seConnecter(page))
  await test.step('ouverture des entités de « Gérer l’actualité »', async () => {
    await ouvrirParLaNavigation(page, 'S’abonner', 'Gérer l’actualité')
    await page.getByRole('button', { name: 'Entités du cinéma et des séries' }).click()
  })
  await test.step('le filtre propose « Artiste » et « Label »', async () => {
    const types = page.getByRole('combobox', { name: 'Type' })
    await expect(types.getByRole('option', { name: 'Artiste', exact: true })).toHaveCount(1)
    await expect(types.getByRole('option', { name: 'Label', exact: true })).toHaveCount(1)
  })
  await test.step('une recherche d’artiste, sans connecteur disponible, ne trouve rien et ne cite que du texte', async () => {
    await page.getByRole('combobox', { name: 'Type' }).selectOption('ARTISTE')
    await page.getByRole('searchbox', { name: 'Rechercher une entité' }).fill('Nirvana')
    await page.getByRole('button', { name: 'Rechercher', exact: true }).click()
    await expect(page.locator('[data-champ="vide-entites"]')).toHaveText('Aucune entité ne correspond.')
    await expect(page.locator('[data-champ="mentions-source"]')).toContainText('MusicBrainz')
    await expect(page.locator('img')).toHaveCount(0)
  })
})
