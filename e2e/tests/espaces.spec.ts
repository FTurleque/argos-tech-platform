// Espaces et membres sur la pile réelle (ACC-20 à ACC-23, RAD-11, AFF-10-S2) : alice crée un espace, invite jules, qui
// voit le nombre d'invitations dans le menu, rejoint l'espace puis le quitte ; le départ de la seule administratrice est
// refusé. Les deux écrans sont audités en thème clair et en thème sombre. L'espace créé porte un nom propre au parcours.
import type { Page } from '@playwright/test'
import { auditerZone } from '../support/audit-accessibilite'
import { api } from '../support/donnees'
import { expect, seConnecterDepuis, test } from '../support/fixtures'

const TEXTES_ESPACES_MIN = 6
const TEXTES_ESPACE_MIN = 12
const ADMINISTRATRICE = 'alice'
const INVITE = 'jules'

const parametres = (page: Page) => page.getByRole('navigation', { name: 'Paramètres' })

/** Ouvre « Espaces » par l'icône de paramétrage ; `libelle` dit le nombre d'invitations attendu. */
async function ouvrirEspaces(page: Page, libelle: string): Promise<void> {
  await parametres(page).getByRole('button', { name: 'Paramètres' }).click()
  await parametres(page).getByRole('link', { name: libelle, exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Espaces', level: 1 })).toBeVisible()
}

/** Demande une action confirmée dans la page, puis la confirme. */
async function confirmer(page: Page, demande: string, confirmation: string): Promise<void> {
  await page.getByRole('button', { name: demande }).click()
  await expect(page.getByRole('button', { name: 'Annuler' })).toBeFocused()
  await page.getByRole('button', { name: confirmation }).click()
}

test('ACC-23-S1, S2, S5 ; ACC-20 ; RAD-11-S1 : créer, inviter, rejoindre, régler, quitter', async ({
  page,
  navigateurSysteme,
}) => {
  const nom = `Espace E2E membres ${Date.now()}`
  await seConnecterDepuis(page, '/espaces', ADMINISTRATRICE)
  await page.getByLabel('Nom de l’espace').fill(nom)
  await page.getByRole('button', { name: 'Créer l’espace' }).click()
  await page.getByRole('link', { name: nom }).click()
  await expect(page.getByRole('heading', { name: nom, level: 1 })).toBeVisible()

  const parties = page.getByRole('navigation', { name: 'Parties de l’espace' })
  await parties.getByRole('link', { name: 'Invitations' }).click()
  await expect(page.getByText('ARGOS n’envoie aucun e-mail')).toBeVisible()
  await page.getByLabel('Adresse e-mail').fill(`${INVITE}@argos.test`)
  await page.getByLabel('Rôle').selectOption({ label: 'Contributeur' })
  await page.getByRole('button', { name: 'Inviter' }).click()
  await expect(page.locator('[data-liste="invitations"] li')).toContainText([`${INVITE}@argos.test`])
  await expect(page.locator('[data-liste="invitations"] [data-champ="etat"]')).toHaveText('En attente')
  // ACC-24-S1 : la même adresse n'est pas invitée deux fois.
  await page.getByLabel('Adresse e-mail').fill(`${INVITE}@argos.test`)
  await page.getByRole('button', { name: 'Inviter' }).click()
  await expect(page.locator('[data-erreur="action-invitations"]')).toContainText('Une invitation attend déjà cette adresse')

  // L'invité voit le nombre dans le menu, puis le nom de l'espace avant de le rejoindre (ACC-22-S1).
  const invite = navigateurSysteme
  await seConnecterDepuis(invite, '/profil', INVITE)
  await ouvrirEspaces(invite, 'Espaces (1)')
  await invite.getByRole('button', { name: `Rejoindre ${nom}` }).click()
  await expect(invite.locator('[data-liste="espaces"] li', { hasText: nom })).toContainText('Contributeur')
  await ouvrirEspaces(invite, 'Espaces')

  await parties.getByRole('link', { name: 'Membres' }).click()
  await expect(page.locator('[data-liste="membres"] li')).toHaveCount(2)

  await parties.getByRole('link', { name: 'Radar' }).click()
  await page.getByLabel('Jours avant l’échéance').fill('60, 15')
  await page.getByRole('button', { name: 'Enregistrer' }).click()
  await expect(page.locator('[data-champ="rappels"]')).toHaveText('J-60, J-15')

  // La seule administratrice reste : le motif s'affiche et la page ne change pas.
  await confirmer(page, 'Quitter l’espace', 'Confirmer le départ')
  await expect(page.locator('[data-erreur="action"]')).toBeVisible()
  await expect(page.getByRole('heading', { name: nom, level: 1 })).toBeVisible()

  await invite.getByRole('link', { name: nom }).click()
  await expect(invite.getByRole('navigation', { name: 'Parties de l’espace' }).getByRole('link')).toHaveText(['Membres', 'Radar', 'Réglementaire'])
  await confirmer(invite, 'Quitter l’espace', 'Confirmer le départ')
  await expect(invite.getByRole('heading', { name: 'Espaces', level: 1 })).toBeFocused()
  await expect(invite.getByRole('link', { name: nom })).toHaveCount(0)
})

for (const [theme, colorScheme] of [['clair', 'light'], ['sombre', 'dark']] as const) {
  test(`« Espaces » et la page d’un espace : audit d’accessibilité, thème ${theme}`, async ({ page }) => {
    await page.emulateMedia({ colorScheme })
    const nom = `Espace E2E audit ${theme} ${Date.now()}`
    const espace = await api<{ id: string }>(ADMINISTRATRICE, '/api/v1/espaces', { method: 'POST', body: JSON.stringify({ nom }) })
    await api(ADMINISTRATRICE, `/api/v1/espaces/${espace.id}/invitations`, {
      method: 'POST',
      body: JSON.stringify({ email: `audit-${theme}@argos.test`, role: 'LECTEUR' }),
    })
    await seConnecterDepuis(page, '/espaces', ADMINISTRATRICE)
    await expect(page.getByRole('link', { name: nom })).toBeVisible()
    await auditerZone(page, 'main', TEXTES_ESPACES_MIN)

    await page.getByRole('link', { name: nom }).click()
    const parties = page.getByRole('navigation', { name: 'Parties de l’espace' })
    await expect(page.locator('[data-liste="membres"] li')).toHaveCount(1)
    await auditerZone(page, 'main', TEXTES_ESPACE_MIN)
    await parties.getByRole('link', { name: 'Invitations' }).click()
    await page.getByRole('button', { name: /^Révoquer/ }).click()
    await expect(page.locator('[data-confirmation]')).toBeVisible()
    await auditerZone(page, 'main', TEXTES_ESPACE_MIN)
    await parties.getByRole('link', { name: 'Radar' }).click()
    await expect(page.locator('[data-champ="rappels"]')).toBeVisible()
    await auditerZone(page, 'main', TEXTES_ESPACE_MIN)
  })
}
