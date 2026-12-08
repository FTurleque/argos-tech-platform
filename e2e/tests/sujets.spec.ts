// Page « Découvrir » sur la pile réelle (suivre-des-sujets, tâche 7.4 ; SUJ-02-S1, SUJ-03-S1, SUJ-04-S1, SUJ-05, SUJ-07-S1) :
// `hugo`, dont le profil `developpeur` est inactif, ouvre « Découvrir » par le sous-menu « Suivre », voit les dix sujets de
// départ de la catégorie Développement, suit « Python » (abonnement personnel `SUJET=python` créé, profil `developpeur`
// activé), puis ne le suit plus au clavier (abonnement supprimé, profil conservé). Aucune requête d'image ne part vers une
// autre origine que celle d'Argos, et la page ne contient aucune image : les icônes sont dessinées par l'IHM.
// Données : support/donnees.ts, `preparerSujets` (compte et état initial de hugo).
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

test('SUJ-02-S1, SUJ-03-S1, SUJ-04-S1, SUJ-07-S1 : suivre « Python » depuis « Découvrir », puis ne plus le suivre, sans image externe', async ({
  page,
}) => {
  const images: string[] = []
  page.on('request', (requete) => {
    if (requete.resourceType() === 'image') images.push(requete.url())
  })

  await test.step('« Découvrir » s’ouvre par le sous-menu « Suivre » et montre les dix sujets de départ', async () => {
    await seConnecterDepuis(page, '/veille', COMPTE_SUJETS)
    await expect(page.getByRole('heading', { name: 'Ma veille', level: 1 })).toBeVisible()
    await ouvrirParLaNavigation(page, 'Suivre', 'Découvrir')
    await expect(page).toHaveURL(/#\/decouvrir$/)
    await expect(page.getByRole('heading', { name: 'Découvrir', level: 1 })).toBeVisible()
    await expect(page.getByRole('tab', { name: 'Développement' })).toHaveAttribute('aria-selected', 'true')
    await expect(page.locator('[data-sujet] h2')).toHaveText(SUJETS_DE_DEPART)
    await expect(page.getByRole('button', { name: 'Suivre Python', exact: true })).toBeVisible()
  })

  await test.step('SUJ-07-S1 : icônes dessinées sur place, aucune image, aucune requête d’image externe', async () => {
    await expect(page.locator('[data-sujet] svg[aria-hidden="true"]')).toHaveCount(SUJETS_DE_DEPART.length)
    await expect(page.locator('img')).toHaveCount(0)
    const origine = new URL(page.url()).origin
    expect(images.filter((adresse) => new URL(adresse).origin !== origine)).toEqual([])
  })

  await test.step('SUJ-03-S1 : « Suivre » crée l’abonnement personnel et active le profil developpeur', async () => {
    expect((await api<Preferences>(COMPTE_SUJETS, '/api/v1/preferences')).profilsActifs).not.toContain('developpeur')
    const reponse = page.waitForResponse((lue) => lue.url().endsWith(REPONSE_SUIVI) && lue.request().method() === 'POST')
    await page.getByRole('button', { name: 'Suivre Python', exact: true }).click()
    expect((await reponse).status()).toBe(201)
    await expect(page.getByRole('button', { name: 'Suivi Python', exact: true })).toBeVisible()
    await expect(page.locator('[data-champ="annonce"]')).toHaveText('Vous suivez « Python ».')
    expect(await abonnementsDuSujet(COMPTE_SUJETS, 'python')).toHaveLength(1)
    expect((await api<Preferences>(COMPTE_SUJETS, '/api/v1/preferences')).profilsActifs).toContain('developpeur')
  })

  await test.step('SUJ-04-S1 : « Ne plus suivre », atteint au clavier, supprime l’abonnement et garde le profil', async () => {
    await page.getByRole('searchbox', { name: 'Rechercher un sujet' }).focus()
    await page.getByRole('button', { name: 'Suivi Python', exact: true }).focus()
    const nePlusSuivre = page.getByRole('button', { name: 'Ne plus suivre Python', exact: true })
    await expect(nePlusSuivre).toBeFocused()
    const reponse = page.waitForResponse((lue) => lue.url().endsWith(REPONSE_SUIVI) && lue.request().method() === 'DELETE')
    await page.keyboard.press('Enter')
    expect((await reponse).status()).toBe(204)
    await expect(page.getByRole('button', { name: 'Suivre Python', exact: true })).toBeFocused()
    await expect(page.locator('[data-champ="annonce"]')).toHaveText('Vous ne suivez plus « Python ».')
    expect(await abonnementsDuSujet(COMPTE_SUJETS, 'python')).toHaveLength(0)
    expect((await api<Preferences>(COMPTE_SUJETS, '/api/v1/preferences')).profilsActifs).toContain('developpeur')
  })

  expect(images.filter((adresse) => new URL(adresse).origin !== new URL(page.url()).origin)).toEqual([])
})
