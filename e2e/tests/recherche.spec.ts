// Parcours de recherche du portail web (changement rechercher-et-filtrer, tâche 4.2, partie web) :
// recherche « Oracle » filtrée sur le projet « Paie » et 30 jours, enregistrée en vue, rappelée dans
// la même session puis dans une nouvelle session. Données : support/donnees.ts, donnees/recherche.sql.
import { SIGNAL_ATTENDU } from '../support/donnees'
import { ouvrirParLaNavigation, resultats, verifierCriteresRappeles, verifierResultatUnique } from '../support/ecrans'
import { expect, seConnecterDepuis, test } from '../support/fixtures'
import type { Locator, Page } from '@playwright/test'

const NOM_VUE = `Oracle Paie 30 jours ${Date.now()}`

/** Étape 1 — mots et période : les signaux « Oracle » des 30 derniers jours, tous projets. */
async function rechercherOracleSurTrenteJours(page: Page): Promise<void> {
  await page.getByLabel('Mots recherchés').fill('Oracle')
  await page.getByLabel('Période').selectOption({ label: '30 derniers jours' })
  const reponse = page.waitForResponse((candidate) => candidate.url().includes('/api/v1/recherche?'))
  await page.getByRole('button', { name: 'Rechercher' }).click()
  // Réponse de l'API jointe au rapport : elle explique un écart d'affichage éventuel.
  await test.info().attach('reponse-recherche-oracle-30j.json', { body: await (await reponse).body(), contentType: 'application/json' })
  // L'ordre dépend de la pertinence : seul l'ensemble est vérifié.
  await expect(resultats(page)).toHaveCount(2)
  await expect(resultats(page).filter({ hasText: SIGNAL_ATTENDU })).toHaveCount(1)
  await expect(resultats(page).filter({ hasText: 'Oracle Java : faille' })).toHaveCount(1)
  await expect(page.getByText('Oracle Database : faille ancienne', { exact: true })).toHaveCount(0)
}

/** Étape 2 — filtre projet : les projets cités par les résultats sont proposés. */
async function filtrerSurLeProjetPaie(page: Page): Promise<void> {
  await page.getByRole('group', { name: 'Projets' }).getByLabel('Paie').check()
  await page.getByRole('button', { name: 'Rechercher' }).click()
  await verifierResultatUnique(page)
  await page.screenshot({ path: 'resultats/recherche-oracle-paie-30j.png', fullPage: true })
}

/** Étape 3 — enregistrement de la vue ; rend le lien de la vue et son adresse. */
async function enregistrerLaVue(page: Page): Promise<{ lienVue: Locator; adresseVue: string }> {
  await page.getByLabel('Nom de la vue').fill(NOM_VUE)
  await page.getByRole('button', { name: 'Enregistrer la recherche' }).click()
  const lienVue = page.getByRole('link', { name: NOM_VUE })
  await expect(lienVue).toBeVisible()
  // L'écran passe sur l'adresse de la vue enregistrée.
  await expect(page).toHaveURL(/#\/recherche\/vues\/[0-9a-f-]{36}$/)
  return { lienVue, adresseVue: new URL(page.url()).hash }
}

/** Étape 4 — rappel dans la même session : retour à une recherche vierge, puis clic sur la vue. */
async function rappelerDansLaMemeSession(page: Page, lienVue: Locator, adresseVue: string): Promise<void> {
  await ouvrirParLaNavigation(page, 'S’abonner', 'Recherche')
  await expect(page).toHaveURL(/#\/recherche$/)
  await page.getByRole('button', { name: 'Effacer les filtres' }).click()
  await expect(page.getByLabel('Mots recherchés')).toHaveValue('')
  await lienVue.click()
  await expect(page).toHaveURL((url) => url.hash === adresseVue)
  await expect(page).toHaveURL(/#\/recherche\/vues\/[0-9a-f-]{36}$/)
  await verifierCriteresRappeles(page, NOM_VUE)
  await verifierResultatUnique(page)
}

/** Étape 5 — rappel dans une nouvelle session : page rechargée, jetons oubliés, vue lue sur le serveur. */
async function rappelerDansUneNouvelleSession(page: Page, adresseVue: string): Promise<void> {
  await page.reload()
  await expect(page.getByRole('heading', { name: 'Connexion' })).toBeVisible()
  await page.getByRole('button', { name: 'Se connecter' }).click()
  // Session du fournisseur encore ouverte : retour direct, sans saisie.
  await expect(page).toHaveURL((url) => url.hash === adresseVue)
  await expect(page.getByText(`Vue rappelée : ${NOM_VUE}`)).toBeVisible()
  await verifierResultatUnique(page)
}

test('RCH-01, RCH-02-S1, RCH-04-S1 : recherche « Oracle », projet Paie, 30 jours, vue enregistrée puis rappelée', async ({ page }) => {
  await seConnecterDepuis(page, '/recherche', 'alice')
  await expect(page.getByRole('heading', { name: 'Recherche', exact: true })).toBeVisible()

  await rechercherOracleSurTrenteJours(page)
  await filtrerSurLeProjetPaie(page)
  const { lienVue, adresseVue } = await enregistrerLaVue(page)
  await rappelerDansLaMemeSession(page, lienVue, adresseVue)
  await rappelerDansUneNouvelleSession(page, adresseVue)
})
