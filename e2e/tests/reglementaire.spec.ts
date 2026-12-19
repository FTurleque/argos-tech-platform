// Veille réglementaire d'un espace sur la pile réelle (completer-le-parametrage, REG-12, REG-13) : alice crée un domaine,
// sa règle et s'en désigne experte, rédige le résumé d'une fiche en attente puis la valide ; jules, lecteur, ne la voit
// qu'ensuite, sans commande d'expertise. Les écrans sont audités en thème clair et en thème sombre. Espace, texte et fiche
// propres à chaque parcours : support/donnees.ts, donnees/reglementaire.sql.
import { randomUUID } from 'node:crypto'
import type { Page } from '@playwright/test'
import { auditerZone } from '../support/audit-accessibilite'
import { api, sql } from '../support/donnees'
import { expect, seConnecterDepuis, test } from '../support/fixtures'

const TEXTES_MIN = 20
const EXPERTE = 'alice'
const LECTEUR = 'jules'
const REGLE = 'Mot-clé du titre : bulletin de paie'

interface EspaceCree {
  id: string
  adresse: string
}

async function creerEspace(nom: string): Promise<EspaceCree> {
  const { id } = await api<{ id: string }>(EXPERTE, '/api/v1/espaces', { method: 'POST', body: JSON.stringify({ nom }) })
  return { id, adresse: `/espaces/${id}?partie=reglementaire` }
}

/** Fiche en attente du domaine « paie » de l'espace, sans résumé ; rend son titre. */
function ajouterFiche(espace: string): string {
  const numero = String(Date.now()).slice(-12)
  const titre = `Décret E2E relatif au bulletin de paie ${numero}`
  sql('reglementaire.sql', { espace, texte: randomUUID(), fiche: randomUUID(), identifiant: `JORFTEXT${numero}`, titre })
  return titre
}

/** Recharge la page et rouvre la session, que la page ne garde qu'en mémoire (SEC-0057) ; celle du fournisseur dure. */
async function rouvrir(page: Page): Promise<void> {
  await page.reload()
  await page.getByRole('button', { name: 'Se connecter' }).click()
}

/** Crée « Paie », sa règle et son experte par l'écran ; rend la zone du domaine, dépliée. */
async function creerDomaine(page: Page) {
  await page.getByLabel('Nom du domaine').fill('Paie')
  await page.getByRole('button', { name: 'Créer le domaine' }).click()
  const domaine = page.locator('[data-domaine="paie"]')
  await domaine.locator('summary').click()
  await domaine.getByLabel('Valeur').fill('bulletin de paie')
  await domaine.getByRole('button', { name: 'Ajouter la règle' }).click()
  await expect(domaine.locator('[data-liste="regles"] .nom')).toHaveText(REGLE)
  await domaine.locator('[data-formulaire="experts"] input').first().check()
  await domaine.getByRole('button', { name: 'Enregistrer les experts' }).click()
  await expect(domaine.locator('[data-liste="experts"] li')).toHaveCount(1)
  return domaine
}

test('REG-12-S1 ; REG-13-S1 à S4 : domaine, règle, experte, fiche validée puis vue du lecteur, au calendrier', async ({
  page,
  navigateurSysteme,
}) => {
  const espace = await creerEspace(`Espace E2E réglementaire ${Date.now()}`)
  const invitation = await api<{ id: string }>(EXPERTE, `/api/v1/espaces/${espace.id}/invitations`, {
    method: 'POST',
    body: JSON.stringify({ email: `${LECTEUR}@argos.test`, role: 'LECTEUR' }),
  })
  await api(LECTEUR, `/api/v1/invitations/${invitation.id}/acceptation`, { method: 'POST' })

  await seConnecterDepuis(page, espace.adresse, EXPERTE)
  await creerDomaine(page)
  const titre = ajouterFiche(espace.id)

  // Avant la validation, le lecteur ne voit pas la fiche (REG-13-S2).
  const lecteur = navigateurSysteme
  await seConnecterDepuis(lecteur, espace.adresse, LECTEUR)
  await expect(lecteur.locator('[data-aucune-fiche]')).toBeVisible()

  await rouvrir(page)
  await page.getByRole('link', { name: titre }).click()
  await expect(page.getByRole('heading', { name: titre, level: 2 })).toBeVisible()
  await expect(page.locator('[data-champ="date-effet"]')).toContainText('à confirmer ; l’IA propose')

  // Sans résumé, le serveur refuse (REG-13-S3).
  await page.getByRole('button', { name: 'Valider la fiche' }).click()
  await page.getByRole('button', { name: 'Confirmer la validation' }).click()
  await expect(page.locator('[data-erreur="expertise"]')).toContainText('résumé')

  await page.getByRole('textbox', { name: 'Résumé' }).fill('Le bulletin de paie change de modèle.')
  await page.getByRole('button', { name: /^Reprendre la date proposée/ }).click()
  await page.getByRole('button', { name: 'Enregistrer la correction' }).click()
  await expect(page.locator('[data-champ="resume"]')).toHaveText('Le bulletin de paie change de modèle.')
  await page.getByRole('button', { name: 'Valider la fiche' }).click()
  await page.getByRole('button', { name: 'Confirmer la validation' }).click()
  await expect(page.locator('[data-champ="etat"]')).toContainText('Validée')
  await expect(page.getByRole('heading', { name: titre, level: 2 })).toBeFocused()

  await rouvrir(lecteur)
  await expect(lecteur.locator('[data-liste="calendrier"]').getByRole('link', { name: titre })).toBeVisible()
  await lecteur.locator('[data-liste="fiches"]').getByRole('link', { name: titre }).click()
  await expect(lecteur.locator('[data-champ="suivi"]')).toHaveText('en analyse')
  await expect(lecteur.locator('[data-mention="avis-juridique"]')).toBeVisible()
  await expect(lecteur.locator('[data-mention="source"]')).toBeVisible()
  await expect(lecteur.locator('[data-expertise]')).toHaveCount(0)
})

// La fiche validée paraîtrait sinon dans « Ma veille » de jules, que d'autres parcours contrôlent.
test.afterEach(async () => {
  for (const espace of await api<{ id: string; nom: string }[]>(LECTEUR, '/api/v1/espaces')) {
    if (espace.nom.startsWith('Espace E2E réglementaire')) await api(LECTEUR, `/api/v1/espaces/${espace.id}/depart`, { method: 'POST' })
  }
})

for (const [theme, colorScheme] of [['clair', 'light'], ['sombre', 'dark']] as const) {
  test(`« Réglementaire » : audit d’accessibilité de la page et d’une fiche, thème ${theme}`, async ({ page }) => {
    await page.emulateMedia({ colorScheme })
    const espace = await creerEspace(`Espace E2E audit réglementaire ${theme} ${Date.now()}`)
    await seConnecterDepuis(page, espace.adresse, EXPERTE)
    await creerDomaine(page)
    const titre = ajouterFiche(espace.id)
    await rouvrir(page)
    await expect(page.getByRole('link', { name: titre })).toBeVisible()
    await page.locator('[data-domaine="paie"] summary').click()
    await auditerZone(page, 'main', TEXTES_MIN)

    await page.getByRole('link', { name: titre }).click()
    await page.getByRole('button', { name: 'Valider la fiche' }).click()
    await expect(page.locator('[data-confirmation]')).toBeVisible()
    await auditerZone(page, 'main', TEXTES_MIN)
  })
}
