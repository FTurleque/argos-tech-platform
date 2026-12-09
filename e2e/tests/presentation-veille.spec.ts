// Présentation de « Ma veille » sur le portail web (enrichir-ma-veille, tâche 3.3 ; PRF-14-S3, partie web) : « Par priorité »
// choisie, enregistrée sur le serveur et retrouvée dans une nouvelle session. La partie desktop est dans
// desktop/presentation-veille.spec.ts. Le choix est remis à « Par date » en fin de parcours : les autres parcours de
// « Ma veille » comptent sur l'ordre par date.
import { api } from '../support/donnees'
import { expect, seConnecterDepuis, test } from '../support/fixtures'

interface PreferencesPresentation {
  presentation: string
  presentationChoisie: string | null
}

async function choisirPresentationParApi(compte: string, presentation: string): Promise<void> {
  await api(compte, '/api/v1/preferences/presentation', { method: 'PUT', body: JSON.stringify({ presentation }) })
}

test.afterEach(async () => {
  await choisirPresentationParApi('alice', 'DATE')
})

test('PRF-14-S3 (web) : la présentation « Par priorité » choisie est retrouvée dans une nouvelle session', async ({ page }) => {
  // État initial connu : présentation par date.
  await choisirPresentationParApi('alice', 'DATE')

  await seConnecterDepuis(page, '/veille', 'alice')
  const choix = page.getByRole('group', { name: 'Présentation de votre veille' })
  await expect(choix.getByRole('radio', { name: 'Par date' })).toBeChecked()

  await choix.getByRole('radio', { name: 'Par priorité' }).check()
  await expect(choix.getByRole('radio', { name: 'Par priorité' })).toBeChecked()
  await expect.poll(async () => (await api<PreferencesPresentation>('alice', '/api/v1/preferences')).presentation).toBe('PRIORITE')

  // Nouvelle session : la préférence est relue sur le serveur.
  await page.reload()
  await page.getByRole('button', { name: 'Se connecter' }).click()
  await expect(page).toHaveURL(/#\/veille$/)
  await expect(choix.getByRole('radio', { name: 'Par priorité' })).toBeChecked()
  await expect(page.getByRole('heading', { name: 'Ma veille', level: 1 })).toBeAttached()

  const preferences = await api<PreferencesPresentation>('alice', '/api/v1/preferences')
  expect(preferences.presentationChoisie).toBe('PRIORITE')
})
