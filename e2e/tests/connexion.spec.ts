// Parcours de session du portail web (changement connecter-ihm-oidc, tâche 5.1) : connexion réelle
// auprès du Keycloak de test, retour sur la vue demandée, adresse nettoyée, jetons hors du stockage,
// jeton porteur, déconnexion, compte non créé faute d'invitation, session expirée.
import type { Page, Request } from '@playwright/test'
import { ouvrirParLaNavigation } from '../support/ecrans'
import { EMETTEUR, URL_API, URL_IHM } from '../support/environnement'
import { expect, saisirIdentifiants, seConnecterDepuis, test } from '../support/fixtures'

function appelsApi(page: Page): Request[] {
  const appels: Request[] = []
  page.on('request', (requete) => {
    if (requete.url().startsWith(`${URL_API}/api/v1/`)) appels.push(requete)
  })
  return appels
}

/** Valeurs ressemblant à un jeton (JWT) dans les stockages et cookies lisibles de la page. */
async function jetonsDansLeNavigateur(page: Page): Promise<string[]> {
  return page.evaluate(() => {
    const valeurs: string[] = [document.cookie]
    for (const stockage of [window.localStorage, window.sessionStorage]) {
      for (let position = 0; position < stockage.length; position++) valeurs.push(stockage.getItem(stockage.key(position)!) ?? '')
    }
    return valeurs.filter((valeur) => /eyJ[\w-]+\.[\w-]+\./.test(valeur))
  })
}

test('ACC-07-S1 : une vue protégée sans session affiche la connexion sans appeler l’API', async ({ page }) => {
  const appels = appelsApi(page)
  await page.goto('/#/recherche')
  await expect(page.getByRole('heading', { name: 'Connexion' })).toBeVisible()
  await expect(page).toHaveURL(/#\/connexion\?retour=\/recherche$/)
  expect(appels.map((requete) => requete.url()).filter((adresse) => !adresse.endsWith('/api/v1/system/info'))).toEqual([])
})

test('ACC-07-S5, APR-01-S1 : « ARGOS en bref » se lit sans session et interroge l’identité du serveur sans jeton', async ({ page }) => {
  const appels = appelsApi(page)
  await page.goto('/#/a-propos')
  await expect(page.getByRole('heading', { name: 'ARGOS en bref', level: 1 })).toBeVisible()
  await expect(page.locator('[data-version-serveur]')).toHaveText(/\S/)
  await expect(page).toHaveURL(`${URL_IHM}/#/a-propos`)
  expect(appels.length).toBeGreaterThan(0)
  for (const requete of appels) {
    expect(requete.url()).toBe(`${URL_API}/api/v1/system/info`)
    expect(await requete.headerValue('authorization')).toBeNull()
  }
})

test('ACC-07-S6 : sans session, l’adresse racine ouvre la connexion avec « Ma veille » en retour', async ({ page }) => {
  await page.goto('/')
  await expect(page.getByRole('heading', { name: 'Connexion' })).toBeVisible()
  await expect(page).toHaveURL(/#\/connexion\?retour=\/veille$/)
})

test('ACC-07-S2, ACC-08-S1, ACC-09-S1/S2 : connexion réelle, retour sur la vue, adresse nettoyée', async ({ page }) => {
  const appels = appelsApi(page)
  await seConnecterDepuis(page, '/recherche', 'alice')

  // Retour sur la vue demandée, sans code ni state dans l'adresse.
  await expect(page.getByRole('heading', { name: 'Recherche', exact: true })).toBeVisible()
  await expect(page).toHaveURL(`${URL_IHM}/#/recherche`)
  expect(page.url()).not.toMatch(/[?&](code|state|session_state|iss)=/)
  await expect(page.getByRole('button', { name: 'Se déconnecter' })).toBeVisible()

  // Aucun jeton dans le stockage local, le stockage de session ni les cookies lisibles (ACC-08-S1).
  expect(await jetonsDansLeNavigateur(page)).toEqual([])
  // La demande transitoire du portail web est effacée dès le retour ; seule reste la clé de
  // défilement de vue-router.
  expect(await page.evaluate(() => Object.keys(window.sessionStorage))).not.toContain('argos.oidc.demande')
  expect(await page.evaluate(() => Object.keys(window.localStorage))).toEqual([])

  // Jeton porteur sur /api/v1 sauf l'identité du serveur, jamais dans l'adresse (ACC-09-S1, S2).
  await ouvrirParLaNavigation(page, 'À propos', 'ARGOS en bref')
  await expect(page.getByText('Serveur argos-server', { exact: true })).toBeVisible()
  await expect(page.locator('[data-version-serveur]')).toHaveText(/\S/)
  const protegees = appels.filter((requete) => !requete.url().endsWith('/api/v1/system/info'))
  expect(protegees.length).toBeGreaterThan(0)
  for (const requete of protegees.filter((candidate) => candidate.method() !== 'OPTIONS')) {
    expect(await requete.headerValue('authorization'), requete.url()).toMatch(/^Bearer eyJ/)
    expect(requete.url()).not.toMatch(/eyJ/)
  }
  const info = appels.filter((requete) => requete.url().endsWith('/api/v1/system/info') && requete.method() === 'GET')
  expect(info.length).toBeGreaterThan(0)
  for (const requete of info) expect(await requete.headerValue('authorization')).toBeNull()
})

test('ACC-07-S3 : un retour au state différent de la demande est refusé sans échange de code', async ({ page }) => {
  const echanges: string[] = []
  page.on('request', (requete) => {
    if (requete.url().endsWith('/protocol/openid-connect/token')) echanges.push(requete.url())
  })
  await page.goto('/#/recherche')
  await page.getByRole('button', { name: 'Se connecter' }).click()
  await expect(page.locator('#username')).toBeVisible()
  // Retour forgé : code et state inventés, la demande en cours attend un autre state.
  await page.goto('/?code=code-forge&state=state-forge')
  await expect(page.getByText('Connexion impossible')).toBeVisible()
  await expect(page.getByText('Retour de connexion invalide : la demande a été ignorée.')).toBeVisible()
  expect(page.url()).not.toMatch(/code-forge|state-forge/)
  expect(echanges).toEqual([])
  await expect(page.getByRole('link', { name: 'Se connecter' })).toBeVisible()
})

test('ACC-08-S4 : la déconnexion ferme la session de l’IHM et celle du fournisseur', async ({ page }) => {
  await seConnecterDepuis(page, '/recherche', 'alice')
  await expect(page.getByRole('heading', { name: 'Recherche', exact: true })).toBeVisible()

  await page.getByRole('button', { name: 'Se déconnecter' }).click()
  // Fin de session du fournisseur, puis retour sur le portail.
  await page.waitForURL((adresse) => adresse.origin === new URL(URL_IHM).origin)
  await expect(page.getByRole('link', { name: 'Se connecter' })).toBeVisible()

  // Une vue protégée ouverte ensuite affiche l'écran de connexion.
  await page.goto('/#/recherche')
  await expect(page.getByRole('heading', { name: 'Connexion' })).toBeVisible()
  // La session du fournisseur est close : il redemande les identifiants.
  await page.getByRole('button', { name: 'Se connecter' }).click()
  await expect(page.locator('#username')).toBeVisible()
})

test('ACC-08-S4 : après la déconnexion, le retour arrière ne retient aucune vue du compte', async ({ page }) => {
  await seConnecterDepuis(page, '/recherche', 'alice')
  await page.getByRole('link', { name: 'Inventaire', exact: true }).click()
  await expect(page).toHaveURL(/#\/inventaire$/)

  await page.getByRole('button', { name: 'Se déconnecter' }).click()
  // Page neuve au retour du fournisseur : la racine mène à la connexion, avec « Ma veille » en retour.
  await page.waitForURL(/#\/connexion\?retour=\/veille$/)
  await expect(page.getByRole('heading', { name: 'Connexion' })).toBeVisible()

  // L'écran de connexion de la déconnexion, puis la vue consultée avant elle.
  await page.goBack()
  await expect(page).toHaveURL(/#\/connexion$/)
  await expect(page.getByRole('heading', { name: 'Connexion' })).toBeVisible()
  await page.goBack()
  await expect(page).toHaveURL(/#\/connexion$/)
})

test('ACC-09-S4 : une personne sans invitation voit le refus dédié et aucune vue protégée', async ({ page }) => {
  // paul n'est invité dans aucun espace du jeu de données.
  await seConnecterDepuis(page, '/recherche', 'paul')
  await expect(page.getByRole('heading', { name: 'Accès refusé : aucun compte ARGOS' })).toBeVisible()
  await expect(page).toHaveURL(/#\/compte-non-cree$/)
  await expect(page.getByRole('alert')).toContainText('aucune invitation en attente')
  await expect(page.getByText(/inviter/i).filter({ has: page.locator('button') })).toHaveCount(0)

  // Les vues protégées restent inaccessibles.
  await ouvrirParLaNavigation(page, 'S’abonner', 'Recherche')
  await expect(page).toHaveURL(/#\/compte-non-cree$/)
  await expect(page.getByRole('heading', { name: 'Accès refusé : aucun compte ARGOS' })).toBeVisible()
})

test('ACC-08-S3 : renouvellement refusé par le fournisseur, état « session expirée »', async ({ page, context }) => {
  // Horloge de la page maîtrisée : le renouvellement planifié est déclenché sans attendre 9 minutes.
  await page.clock.install()
  await seConnecterDepuis(page, '/recherche', 'alice')
  await expect(page.getByRole('heading', { name: 'Recherche', exact: true })).toBeVisible()

  // La session du fournisseur est close ailleurs (autre onglet) : le jeton de renouvellement est révoqué.
  const onglet = await context.newPage()
  await onglet.goto(`${EMETTEUR}/protocol/openid-connect/logout`)
  await onglet.locator('#kc-logout').click()
  await expect(onglet.getByText(/you are logged out|vous êtes déconnecté/i).first()).toBeVisible()
  await onglet.close()

  const renouvellement = page.waitForResponse((reponse) => reponse.url().endsWith('/protocol/openid-connect/token'))
  await page.clock.fastForward('10:00')
  expect((await renouvellement).status()).toBe(400)

  // L'IHM présente l'état « session expirée » et propose de se reconnecter.
  await expect(page.getByText('Session expirée')).toBeVisible()
  await expect(page.getByRole('button', { name: 'Se connecter' })).toBeVisible()
  await expect(page).toHaveURL(/#\/connexion\?retour=\/recherche$/)
  // Le titre prend le focus et sa description dit l'expiration (RGAA).
  const titre = page.getByRole('heading', { name: 'Connexion' })
  await expect(titre).toBeFocused()
  await expect(titre).toHaveAccessibleDescription(/Session expirée/)

  // Reconnexion : retour sur la vue d'origine.
  await page.getByRole('button', { name: 'Se connecter' }).click()
  await saisirIdentifiants(page, 'alice')
  await expect(page.getByRole('heading', { name: 'Recherche', exact: true })).toBeVisible()
})
