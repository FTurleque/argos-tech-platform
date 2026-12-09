// Présentation de « Ma veille » choisie sur le portail web, appliquée par le client desktop (enrichir-ma-veille,
// tâche 3.3 ; PRF-14-S3). Le parcours agit d'abord sur le portail web (Chromium), puis ouvre l'application Electron
// réelle, connectée avec le même compte par le navigateur du système, et y vérifie la présentation relue sur le serveur.
// Le choix est remis à « Par date » en fin de parcours : les autres parcours de « Ma veille » comptent sur l'ordre par date.
import { api } from '../support/donnees'
import { appelApiAuthentifie, lancerDesktop, ouvrirVueConnectee, verifierJournalLocal, type ApplicationDesktop } from '../support/electron'
import { expect, seConnecterDepuis, test } from '../support/fixtures'

let desktop: ApplicationDesktop | undefined

async function choisirPresentationParApi(compte: string, presentation: string): Promise<void> {
  await api(compte, '/api/v1/preferences/presentation', { method: 'PUT', body: JSON.stringify({ presentation }) })
}

test.afterEach(async () => {
  await desktop?.fermer()
  desktop = undefined
  await choisirPresentationParApi('alice', 'DATE')
})

test('PRF-14-S3 : « Par priorité » choisie sur le web, la veille du client desktop est présentée par priorité',
  async ({ page, navigateurSysteme }, testInfo) => {
    await choisirPresentationParApi('alice', 'DATE')

    // 1. Portail web : alice choisit « Par priorité ».
    await seConnecterDepuis(page, '/veille', 'alice')
    const choixWeb = page.getByRole('group', { name: 'Présentation de votre veille' })
    await choixWeb.getByRole('radio', { name: 'Par priorité' }).check()
    await expect.poll(async () => (await api<{ presentation: string }>('alice', '/api/v1/preferences')).presentation).toBe('PRIORITE')

    // 2. Client desktop, même compte : la présentation est relue sur le serveur et appliquée.
    desktop = await lancerDesktop({ dossierDonnees: testInfo.outputPath('donnees-desktop') })
    const { fenetre } = desktop
    await ouvrirVueConnectee(desktop, navigateurSysteme, 'alice', '/veille')
    await expect(fenetre.getByText('Application desktop', { exact: true })).toBeVisible()
    await expect(fenetre.getByRole('heading', { name: 'Ma veille', level: 1 })).toBeAttached()
    const choix = fenetre.getByRole('group', { name: 'Présentation de votre veille' })
    await expect(choix.getByRole('radio', { name: 'Par priorité' })).toBeChecked()
    await expect(choix.getByRole('radio', { name: 'Par date' })).not.toBeChecked()

    await expect.poll(() => appelApiAuthentifie(desktop!, '/api/v1/preferences')).toBe(true)
    await expect.poll(() => appelApiAuthentifie(desktop!, '/api/v1/me/veille')).toBe(true)
    await verifierJournalLocal(desktop)
  })
