// Captures d'écran du « Guide utilisateur » (refondre-navigation-et-pages, tâche 5.1 ; APR-02-S2) : une image WebP de
// 1440 × 900 par rubrique de argos-ui/src/contenu/guide.ts, prise sur la pile E2E avec son jeu de démonstration
// (comptes et données fictifs de support/donnees.ts ; sources web rangées par thème et actualités de carla :
// donnees/actualites.sql), en mise en page « classique ». Les images sont écrites dans
// argos-ui/src/assets/guide/ et versionnées ; le test argos-ui/tests/guide.test.mjs en contrôle la présence et les
// dimensions. Chromium enregistre une capture en PNG : elle est réencodée en WebP par le canevas de la page.
// Projet « captures » de playwright.config.ts, déclaré seulement avec ARGOS_E2E_CAPTURES=1, jamais en CI ; commande de
// lancement dans e2e/README.md, section « Captures du guide utilisateur ».
import { mkdirSync, writeFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import type { Page } from '@playwright/test'
import {
  ACTUALITES,
  COMPTE_ACTUALITES,
  COMPTE_POSTE,
  COMPTE_SUJETS,
  emettreAlertePoste,
  fixerPreferences,
  INVENTAIRE,
  preparerActualites,
  preparerAlertesPoste,
  preparerSujets,
} from '../support/donnees'
import { DEUX_PROFILS, listeProfils } from '../support/ecrans'
import { expect, seConnecterDepuis, test } from '../support/fixtures'

const DOSSIER = join(dirname(fileURLToPath(import.meta.url)), '..', '..', 'argos-ui', 'src', 'assets', 'guide')
const LARGEUR = 1440
const HAUTEUR = 900
/** Qualité de l'encodage WebP (0 à 1) : texte net, poids contenu. */
const QUALITE_WEBP = 0.8
/** Durée sans requête en cours au-delà de laquelle la page est tenue pour chargée. */
const CALME_MS = 500

test.use({ viewport: { width: LARGEUR, height: HAUTEUR } })
test.describe.configure({ mode: 'serial' })
test.beforeAll(() => { mkdirSync(DOSSIER, { recursive: true }) })

/** Attend que la page n'ait plus de requête en cours depuis `CALME_MS`. */
async function attendreLeCalme(enCours: Set<string>): Promise<void> {
  let calmeDepuis = Date.now()
  await expect.poll(() => {
    if (enCours.size > 0) calmeDepuis = Date.now()
    return Date.now() - calmeDepuis >= CALME_MS
  }, { intervals: [100] }).toBe(true)
}

function suivreLesRequetes(page: Page): Set<string> {
  const enCours = new Set<string>()
  page.on('request', (requete) => { enCours.add(requete.url() + requete.method()) })
  const fin = (requete: { url: () => string, method: () => string }): void => { enCours.delete(requete.url() + requete.method()) }
  page.on('requestfinished', fin)
  page.on('requestfailed', fin)
  return enCours
}

/** Ouvre une vue de l'application déjà chargée, sans recharger la page (la session est en mémoire). */
async function ouvrir(page: Page, adresse: string, titre: string): Promise<void> {
  await page.evaluate((cible) => { window.location.hash = `#${cible}` }, adresse)
  await expect(page.getByRole('heading', { name: titre, level: 1 })).toBeVisible()
}

/** Adresse de serveur fictive montrée à la place de celle de la pile E2E : aucune capture ne livre une adresse réelle. */
const SERVEUR_FICTIF = 'https://argos.example'

/**
 * Capture la fenêtre, page en haut, sans focus ni survol, puis l'enregistre en WebP. La barre montre la liste des profils
 * et le bouton de thème : le compte a donc deux profils actifs.
 */
async function capturer(page: Page, enCours: Set<string>, fichier: string): Promise<void> {
  await attendreLeCalme(enCours)
  await expect(listeProfils(page)).toBeVisible()
  await expect(page.getByRole('button', { name: /^Thème/ })).toBeVisible()
  await page.mouse.move(0, 0)
  await page.evaluate(async (serveurFictif) => {
    for (const code of document.querySelectorAll('code')) {
      if (/^https?:\/\/(localhost|127\.0\.0\.1)\b/.test(code.textContent ?? '')) code.textContent = serveurFictif
    }
    ;(document.activeElement as HTMLElement | null)?.blur()
    window.scrollTo(0, 0)
    await document.fonts.ready
  }, SERVEUR_FICTIF)
  const png = await page.screenshot({ type: 'png', animations: 'disabled', caret: 'hide' })
  const webp = await page.evaluate(async ({ donnees, qualite }) => {
    const image = await createImageBitmap(await (await fetch(`data:image/png;base64,${donnees}`)).blob())
    const canevas = document.createElement('canvas')
    canevas.width = image.width
    canevas.height = image.height
    canevas.getContext('2d')!.drawImage(image, 0, 0)
    return canevas.toDataURL('image/webp', qualite).replace(/^data:image\/webp;base64,/, '')
  }, { donnees: png.toString('base64'), qualite: QUALITE_WEBP })
  writeFileSync(join(DOSSIER, fichier), Buffer.from(webp, 'base64'))
}

test('captures du compte jules : Ma veille, Mes abonnements, Profils, Mise en page, Espaces, Poste', async ({ page }) => {
  await fixerPreferences('jules', DEUX_PROFILS, 'classique')
  const enCours = suivreLesRequetes(page)
  await seConnecterDepuis(page, '/veille', 'jules')
  await expect(page.getByRole('heading', { name: 'Ma veille', level: 1 })).toBeVisible()
  await capturer(page, enCours, 'ma-veille.webp')
  for (const [adresse, titre, fichier] of [
    ['/abonnements', 'Mes abonnements', 'abonnements.webp'],
    ['/profil', 'Profils', 'profils.webp'],
    ['/affichage', 'Mise en page', 'mise-en-page.webp'],
    ['/espaces', 'Espaces', 'espaces.webp'],
    ['/poste', 'Réglages du poste', 'poste.webp'],
  ] as const) {
    await ouvrir(page, adresse, titre)
    await capturer(page, enCours, fichier)
  }
})

test('captures du compte carla : Actualités, Gérer l’actualité, Sources', async ({ page }) => {
  await preparerActualites()
  const enCours = suivreLesRequetes(page)
  await seConnecterDepuis(page, '/actualites', COMPTE_ACTUALITES)
  await expect(page.getByRole('heading', { name: 'Actualités', level: 1 })).toBeVisible()
  await expect(page.getByRole('navigation', { name: 'Thèmes des actualités' }).getByRole('link')).toHaveCount(ACTUALITES.themes.length + 2)
  await capturer(page, enCours, 'actualites.webp')
  await ouvrir(page, '/abonner/actualite', 'Gérer l’actualité')
  await expect(page.locator('[data-section="themes-sources"]').getByRole('link')).toHaveCount(ACTUALITES.themes.length)
  await capturer(page, enCours, 'gerer-actualite.webp')
  await ouvrir(page, '/sources', 'Sources')
  await expect(page.getByRole('combobox', { name: /^Thème de / }).first()).toBeVisible()
  await capturer(page, enCours, 'sources.webp')
})

test('capture du compte hugo : Gérer ma veille', async ({ page }) => {
  await preparerSujets()
  await fixerPreferences(COMPTE_SUJETS, DEUX_PROFILS, 'classique')
  const enCours = suivreLesRequetes(page)
  await seConnecterDepuis(page, '/abonner/veille', COMPTE_SUJETS)
  await expect(page.getByRole('heading', { name: 'Gérer ma veille', level: 1 })).toBeVisible()
  await expect(page.locator('[data-sujet]').first()).toBeVisible()
  await capturer(page, enCours, 'gerer-veille.webp')
})

test('captures du compte alice : Recherche, Inventaire, ARGOS en bref, Guide utilisateur, Sources officielles, Intégrité', async ({ page }) => {
  await fixerPreferences('alice', DEUX_PROFILS, 'classique')
  const enCours = suivreLesRequetes(page)
  await seConnecterDepuis(page, '/recherche', 'alice')
  await expect(page.getByRole('heading', { name: 'Recherche', exact: true })).toBeVisible()
  await page.getByLabel('Mots recherchés').fill('Oracle')
  await page.getByRole('button', { name: 'Rechercher' }).click()
  await capturer(page, enCours, 'recherche.webp')

  await ouvrir(page, '/inventaire', 'Inventaire d’un projet')
  await page.getByRole('combobox', { name: 'Projet' }).selectOption({ label: INVENTAIRE.libelle })
  await page.getByRole('button', { name: 'Afficher l’inventaire' }).click()
  await expect(page.getByRole('heading', { name: 'Inventaire de référence', level: 2 })).toBeVisible()
  await capturer(page, enCours, 'inventaire.webp')

  for (const [adresse, titre, fichier] of [
    ['/a-propos', 'ARGOS en bref', 'argos-en-bref.webp'],
    ['/a-propos/guide', 'Guide utilisateur', 'guide.webp'],
    ['/exploitation/sources', 'Sources officielles', 'sources-officielles.webp'],
  ] as const) {
    await ouvrir(page, adresse, titre)
    await capturer(page, enCours, fichier)
  }
  await page.evaluate(() => { window.location.hash = '#/exploitation/integrite' })
  await expect(page.getByRole('heading', { name: 'Intégrité des impacts', level: 1 })).toBeVisible()
  await capturer(page, enCours, 'integrite.webp')
})

test('capture du compte lina : Alertes', async ({ page }) => {
  const compte = await preparerAlertesPoste()
  await fixerPreferences(COMPTE_POSTE, DEUX_PROFILS, 'classique')
  emettreAlertePoste(compte, '03')
  emettreAlertePoste(compte, '01')
  const enCours = suivreLesRequetes(page)
  await seConnecterDepuis(page, '/alertes', COMPTE_POSTE)
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  await capturer(page, enCours, 'alertes.webp')
})
