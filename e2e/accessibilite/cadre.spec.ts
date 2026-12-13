// Cadre des pages et maçonnerie des listes, dans Chromium (refondre-navigation-et-pages ; AFF-08, AFF-11 ; RGAA 10.11,
// 12.8 ; WCAG 1.4.10, 2.4.3, 2.4.11), sans serveur ARGOS :
//   - banc argos-ui/banc/barre.html : cadre réel de l'application, session ouverte. La page occupe 80 % de la fenêtre
//     au-delà de 48 rem et toute la largeur en deçà ; la barre reste en haut de l'écran au défilement, et un élément
//     amené en haut de la vue n'est pas masqué par elle (`scroll-padding-top`) ; sur un petit
//     écran ou à fort zoom, elle défile avec la page et ses sous-menus restent atteignables ;
//   - banc argos-ui/banc/index.html : chaque mise en page sur le jeu d'exemple répété. Les éléments de « Ma veille » se
//     rangent sans trou ni chevauchement, dans l'ordre reçu, trois colonnes au plus, une seule à 320 px.
import type { Page } from '@playwright/test'
import { MISES_EN_PAGE } from '../support/ecrans'
import { expect, test } from '../support/fixtures'

const BARRE = '.topbar'
const CADRE = 'main.content'
/** Écart, en pixels, sous lequel deux positions ou deux largeurs sont tenues pour égales (arrondis). */
const TOLERANCE = 2
/** Part de la fenêtre occupée par la page au-delà de 48 rem (AFF-08). */
const PART_DE_LA_FENETRE = 0.8
/** Écart vertical maximal entre deux éléments voisins d'une même colonne : l'écart de la liste et l'arrondi des rangées. */
const ECART_VERTICAL_MAX = 48
const COLONNES_AU_PLUS = 3
const ELEMENTS = '[data-maconnerie="active"] > *'

interface Boite {
  haut: number
  bas: number
  gauche: number
  droite: number
  /** Élément étendu sur toutes les colonnes (la « une ») : il n'en ouvre pas une de plus. */
  pleineLargeur: boolean
}

async function ouvrirBarre(page: Page, largeur: number): Promise<void> {
  await page.setViewportSize({ width: largeur, height: 800 })
  await page.goto('/banc/barre.html?session=ouverte')
  await expect(page.locator(BARRE)).toBeVisible()
}

/** Ajoute à la page affichée un contenu haut de plusieurs écrans, avec une cible en tête et une en fin. */
async function allongerLaPage(page: Page): Promise<void> {
  await page.locator(CADRE).evaluate((cadre) => {
    const haut = Object.assign(document.createElement('h2'), { id: 'cible-haut', tabIndex: -1, textContent: 'Haut' })
    const intervalle = document.createElement('div')
    intervalle.style.height = '4000px'
    const bas = Object.assign(document.createElement('p'), { id: 'cible-bas', textContent: 'Bas' })
    const bloc = document.createElement('section')
    bloc.append(haut, intervalle, bas)
    cadre.append(bloc)
  })
}

for (const largeur of [1280, 1920]) {
  test(`cadre à ${largeur} px : la page occupe 80 % de la fenêtre, centrée`, async ({ page }) => {
    await ouvrirBarre(page, largeur)
    const mesure = await page.locator(CADRE).evaluate((cadre) => {
      const boite = cadre.getBoundingClientRect()
      return { gauche: boite.left, largeur: boite.width, fenetre: document.documentElement.clientWidth }
    })
    expect(Math.abs(mesure.largeur - mesure.fenetre * PART_DE_LA_FENETRE)).toBeLessThanOrEqual(TOLERANCE)
    const droite = mesure.fenetre - mesure.gauche - mesure.largeur
    expect(Math.abs(mesure.gauche - droite), 'marges gauche et droite').toBeLessThanOrEqual(TOLERANCE)
  })
}

test('cadre à 320 px : la page occupe toute la largeur, sans défilement horizontal', async ({ page }) => {
  await ouvrirBarre(page, 320)
  const mesure = await page.locator(CADRE).evaluate((cadre) => ({
    largeur: cadre.getBoundingClientRect().width,
    fenetre: document.documentElement.clientWidth,
    debord: document.documentElement.scrollWidth - document.documentElement.clientWidth,
  }))
  expect(Math.abs(mesure.largeur - mesure.fenetre)).toBeLessThanOrEqual(TOLERANCE)
  expect(mesure.debord).toBeLessThanOrEqual(0)
})

// À 1280 px, la place dépend de la police du système (« Segoe UI » sous Windows, plus large sous Linux) : seul le centrage
// du menu y est exigé.
const LARGEURS_BARRE = [
  { largeur: 1280, surUneLigne: false },
  { largeur: 1440, surUneLigne: true },
  { largeur: 1920, surUneLigne: true },
]

for (const { largeur, surUneLigne } of LARGEURS_BARRE) {
  const titre = `barre à ${largeur} px : le menu est centré entre la liste des profils et la zone de droite`
  test(surUneLigne ? `${titre}, sur une ligne` : titre, async ({ page }) => {
    await page.setViewportSize({ width: largeur, height: 900 })
    await page.goto('/banc/barre.html?session=ouverte&profils=deux')
    const barre = page.locator(BARRE)
    await expect(barre.getByRole('combobox', { name: 'Profil affiché' })).toBeVisible()
    const mesures = await barre.evaluate((element) => {
      const cadre = (selecteur: string): DOMRect => element.querySelector(selecteur)!.getBoundingClientRect()
      const entrees = [...element.querySelector('nav')!.children].map((entree) => entree.getBoundingClientRect())
      return {
        gauche: entrees[0]!.left - cadre('.brand').right,
        droite: cadre('.zone-droite').left - entrees.at(-1)!.right,
        milieux: ['.brand', 'nav', '.zone-droite', '.badge'].map((selecteur) => cadre(selecteur).top + cadre(selecteur).height / 2),
      }
    })
    expect(Math.abs(mesures.gauche - mesures.droite), 'écart entre les deux marges du menu').toBeLessThanOrEqual(1)
    if (surUneLigne) {
      expect(Math.max(...mesures.milieux) - Math.min(...mesures.milieux), 'barre sur une ligne').toBeLessThanOrEqual(2)
    }
  })
}

test('barre à 1200 px : sans place pour une seule ligne, le menu reste entier', async ({ page }) => {
  await page.setViewportSize({ width: 1200, height: 900 })
  await page.goto('/banc/barre.html?session=ouverte&profils=deux')
  const barre = page.locator(BARRE)
  await expect(barre.getByRole('combobox', { name: 'Profil affiché' })).toBeVisible()
  const hauts = await barre.evaluate((element) =>
    [...element.querySelector('nav')!.children].map((entree) => entree.getBoundingClientRect()).map(({ top, height }) => top + height / 2))
  expect(Math.max(...hauts) - Math.min(...hauts), 'entrées du menu sur une ligne').toBeLessThanOrEqual(2)
})

test('barre fixe : elle reste en haut de l’écran au défilement et ne masque pas l’élément amené en haut de la vue', async ({ page }) => {
  await ouvrirBarre(page, 1280)
  await allongerLaPage(page)
  await page.locator('#cible-bas').scrollIntoViewIfNeeded()
  expect(await page.evaluate(() => window.scrollY)).toBeGreaterThan(1000)
  const barre = await page.locator(BARRE).boundingBox()
  expect(barre?.y, 'bord haut de la barre').toBe(0)
  await expect(page.locator(BARRE).getByRole('button', { name: 'Se déconnecter' })).toBeInViewport()

  // Retour vers une cible située en tête de page : elle s'affiche sous la barre, non dessous.
  await page.locator('#cible-haut').evaluate((cible) => cible.scrollIntoView({ block: 'start' }))
  const hauteurBarre = (await page.locator(BARRE).boundingBox())!.height
  const cible = (await page.locator('#cible-haut').boundingBox())!
  expect(cible.y, 'bord haut de la cible sous la barre').toBeGreaterThanOrEqual(hauteurBarre - 1)

  // Le focus clavier dans le contenu reste visible : l'élément focalisé n'est pas sous la barre.
  await page.locator('#cible-haut').focus()
  expect((await page.locator('#cible-haut').boundingBox())!.y).toBeGreaterThanOrEqual(hauteurBarre - 1)
})

// Petit écran ou zoom à 400 % (RGAA 10.11) : la barre étalée sur plusieurs lignes défile avec la page, et chaque lien
// d'un sous-menu déplié s'amène dans la fenêtre au clavier.
for (const fenetre of [{ width: 320, height: 256 }, { width: 568, height: 320 }]) {
  const dimensions = `${fenetre.width} × ${fenetre.height} px`
  test(`barre à ${dimensions} : elle défile avec la page et ses sous-menus restent atteignables`, async ({ page }) => {
    await page.setViewportSize(fenetre)
    await page.goto('/banc/barre.html?session=ouverte')
    const barre = page.locator(BARRE)
    await expect(barre).toHaveCSS('position', 'static')
    await barre.getByRole('button', { name: 'S’abonner' }).click()
    for (const lien of await barre.getByRole('list').last().getByRole('link').all()) {
      await lien.focus()
      await expect(lien).toBeInViewport()
    }
  })
}

async function ouvrirMiseEnPage(page: Page, identifiant: string, largeur: number): Promise<void> {
  await page.setViewportSize({ width: largeur, height: 1000 })
  await page.goto(`/banc/index.html?mise-en-page=${identifiant}&jeu=double`)
  await expect(page.locator(`[data-mise-en-page="${identifiant}"]`)).toBeVisible()
  await page.evaluate(() => document.fonts.ready)
  // La maçonnerie s'applique à la mesure suivante des éléments.
  await expect(page.locator(ELEMENTS).first()).toHaveCSS('grid-row-end', /span \d+/)
}

async function boites(page: Page): Promise<Boite[]> {
  return page.locator(ELEMENTS).evaluateAll((elements) => elements.map((element) => {
    const boite = element.getBoundingClientRect()
    const pleineLargeur = getComputedStyle(element).gridColumnEnd === '-1'
    return { haut: boite.top + window.scrollY, bas: boite.bottom + window.scrollY, gauche: boite.left, droite: boite.right, pleineLargeur }
  }))
}

function chevauchent(premiere: Boite, seconde: Boite): boolean {
  const horizontal = Math.min(premiere.droite, seconde.droite) - Math.max(premiere.gauche, seconde.gauche) > TOLERANCE
  const vertical = Math.min(premiere.bas, seconde.bas) - Math.max(premiere.haut, seconde.haut) > TOLERANCE
  return horizontal && vertical
}

/** Vrai si un élément est posé juste au-dessus de `boite`, dans la même colonne (aucun trou entre eux). */
function appuye(boite: Boite, autres: Boite[]): boolean {
  return autres.some((autre) => autre !== boite
    && Math.min(boite.droite, autre.droite) - Math.max(boite.gauche, autre.gauche) > TOLERANCE
    && boite.haut - autre.bas >= -TOLERANCE
    && boite.haut - autre.bas <= ECART_VERTICAL_MAX)
}

function verifierSansChevauchement(rangees: Boite[]): void {
  for (let rang = 0; rang < rangees.length; rang++) {
    for (let suivant = rang + 1; suivant < rangees.length; suivant++) {
      expect(chevauchent(rangees[rang], rangees[suivant]), `éléments ${rang + 1} et ${suivant + 1}`).toBe(false)
    }
  }
}

/** Hors de la première rangée, chaque élément s'appuie sur un autre de sa colonne. */
function verifierSansTrou(rangees: Boite[]): void {
  const hautDeLaListe = Math.min(...rangees.map((boite) => boite.haut))
  for (const [rang, boite] of rangees.entries()) {
    if (boite.haut - hautDeLaListe <= TOLERANCE) continue
    expect(appuye(boite, rangees), `trou au-dessus de l’élément ${rang + 1}`).toBe(true)
  }
}

/** Chaque élément commence au même niveau ou plus bas que le précédent, à sa droite s'il est au même niveau. */
function verifierOrdreDeLecture(rangees: Boite[]): void {
  for (let rang = 1; rang < rangees.length; rang++) {
    const [avant, apres] = [rangees[rang - 1], rangees[rang]]
    const memeNiveau = Math.abs(apres.haut - avant.haut) <= TOLERANCE
    const lecture = apres.haut - avant.haut > TOLERANCE || (memeNiveau && apres.gauche > avant.gauche)
    expect(lecture, `l’élément ${rang + 1} se lit après l’élément ${rang}`).toBe(true)
  }
}

for (const identifiant of MISES_EN_PAGE) {
  for (const largeur of [1280, 1920, 2560]) {
    test(`maçonnerie « ${identifiant} » à ${largeur} px : sans trou, sans chevauchement, dans l’ordre reçu (AFF-11)`, async ({ page }) => {
      await ouvrirMiseEnPage(page, identifiant, largeur)
      const rangees = await boites(page)
      expect(rangees.length).toBeGreaterThan(COLONNES_AU_PLUS)
      verifierSansChevauchement(rangees)
      verifierSansTrou(rangees)
      verifierOrdreDeLecture(rangees)
      const colonnes = new Set(rangees.filter((boite) => !boite.pleineLargeur).map((boite) => Math.round(boite.gauche)))
      expect(colonnes.size, 'colonnes').toBeLessThanOrEqual(COLONNES_AU_PLUS)
      await page.screenshot({ path: test.info().outputPath(`maconnerie-${identifiant}-${largeur}.png`), fullPage: true })
    })
  }

  test(`maçonnerie « ${identifiant} » à 320 px : une seule colonne, sans trou ni chevauchement`, async ({ page }) => {
    await ouvrirMiseEnPage(page, identifiant, 320)
    const rangees = await boites(page)
    expect(new Set(rangees.map((boite) => Math.round(boite.gauche))).size, 'positions horizontales').toBe(1)
    for (let rang = 1; rang < rangees.length; rang++) {
      const ecart = rangees[rang].haut - rangees[rang - 1].bas
      expect(ecart, `écart entre les éléments ${rang} et ${rang + 1}`).toBeGreaterThanOrEqual(-TOLERANCE)
      expect(ecart, `écart entre les éléments ${rang} et ${rang + 1}`).toBeLessThanOrEqual(ECART_VERTICAL_MAX)
    }
  })
}
