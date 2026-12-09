// Composition de la mise en page « gazette » comme une page de journal, aux quatre largeurs d'écran (AFF-07,
// tâche 5.1 du changement enrichir-ma-veille ; RGAA 4.1.2 critères 10.11, 12.8, 13.3 ; WCAG 1.3.2, 1.4.10, 2.4.3).
// Banc d'essai de argos-ui/banc/index.html : la mise en page sur le jeu d'exemple, sans serveur ARGOS. Le jeu
// répété une fois (`jeu=double`) donne une une et onze éléments, assez pour remplir plusieurs lignes de colonnes.
//   S1 grand écran : la une occupe plusieurs colonnes, les suivantes sont de largeurs inégales, ordre de tabulation
//      identique à l'ordre reçu ;
//   S2 téléphone : une colonne, ni défilement horizontal ni texte hors de son cadre ;
//   S3 mêmes faits : couvert par mises-en-page.spec.ts (« les quatre mises en page restituent les mêmes faits »).
import type { Page } from '@playwright/test'
import { parcourirAuClavier } from '../support/audit-accessibilite'
import { expect, test } from '../support/fixtures'
import { MISE_EN_PAGE } from '../support/mesures'

/** Largeur d'un téléphone étroit, celle de la règle de redistribution (RGAA 10.11). */
const LARGEUR_ETROITE = 320
/** Largeurs de la recette : téléphone étroit, tablette, portable, grand écran. */
const LARGEURS = [LARGEUR_ETROITE, 768, 1280, 1920] as const
/** Hauteur de la fenêtre : 256 px à 320 px de large, dimensions de la règle de redistribution (RGAA 10.11). */
const HAUTEUR = 1000
const HAUTEUR_ETROITE = 256
/** Seuils des container queries de la mise en page, en pixels (36 rem et 64 rem à 16 px par rem). */
const SEUIL_DEUX_COLONNES = 576
const SEUIL_TROIS_COLONNES = 1024
const GAZETTE = '[data-mise-en-page="gazette"]'
/** Colonnes de la composition : la une, puis les éléments suivants en colonnes. */
const COLONNES = `${GAZETTE} ul.colonnes > li`
/** Écart, en pixels, sous lequel deux largeurs ou deux positions sont tenues pour égales (arrondis). */
const TOLERANCE = 2
/** Colonnes au plus d'une ligne (AFF-08). */
const COLONNES_AU_PLUS = 3
/** Largeur à partir de laquelle les éléments se rangent sur plusieurs colonnes. */
const LARGEUR_MULTI_COLONNES = 1280
/** Hauteur, en pixels, que la bordure, le remplissage et les écarts d'un encadré ajoutent à son contenu. */
const ENCADRE_MARGE_MAX = 60
/** Éléments du jeu répété : la une et onze colonnes. */
const ELEMENTS_DU_JEU = 12

interface Boite {
  haut: number
  gauche: number
  largeur: number
}

async function ouvrirGazette(page: Page, largeur: number, variante = '&jeu=double'): Promise<void> {
  await page.setViewportSize({ width: largeur, height: largeur === LARGEUR_ETROITE ? HAUTEUR_ETROITE : HAUTEUR })
  await page.goto(`/banc/index.html?mise-en-page=gazette${variante}`)
  await expect(page.locator(GAZETTE)).toBeVisible()
  await page.evaluate(() => document.fonts.ready)
}

/** Boîte de la une, puis de chaque colonne, dans l'ordre du document. */
async function boitesDesColonnes(page: Page): Promise<Boite[]> {
  return page.locator(COLONNES).evaluateAll((colonnes) => colonnes.map((colonne) => {
    const boite = colonne.getBoundingClientRect()
    return { haut: Math.round(boite.top + window.scrollY), gauche: boite.left, largeur: boite.width }
  }))
}

/** Lignes de colonnes, de haut en bas : les éléments qui partagent le même bord haut. */
function rangerParLigne(boites: Boite[]): Boite[][] {
  const lignes = new Map<number, Boite[]>()
  for (const boite of boites) lignes.set(boite.haut, [...(lignes.get(boite.haut) ?? []), boite])
  return [...lignes.entries()].sort(([hautA], [hautB]) => hautA - hautB).map(([, ligne]) => ligne)
}

/** Vrai si les largeurs de la ligne ne sont pas toutes égales. */
function largeursInegales(ligne: Boite[]): boolean {
  const largeurs = ligne.map((boite) => boite.largeur)
  return Math.max(...largeurs) - Math.min(...largeurs) > TOLERANCE
}

/** Largeur utile du conteneur des colonnes de la gazette, celle que mesurent les container queries. */
async function largeurDuConteneur(page: Page): Promise<number> {
  return page.locator(GAZETTE).evaluate((gazette) => {
    const style = getComputedStyle(gazette)
    return gazette.clientWidth - Number.parseFloat(style.paddingLeft) - Number.parseFloat(style.paddingRight)
  })
}

/** Colonnes (hors une) au plus trois par ligne, et de largeurs inégales sur chaque ligne qui en compte deux ou plus. */
async function verifierColonnesInegales(page: Page): Promise<{ une: Boite, lignes: Boite[][], colonnesParLigne: number }> {
  const [une, ...colonnes] = await boitesDesColonnes(page)
  const lignes = rangerParLigne(colonnes)
  const colonnesParLigne = Math.max(...lignes.map((ligne) => ligne.length))
  expect(colonnesParLigne, 'colonnes d’une ligne (AFF-08)').toBeLessThanOrEqual(COLONNES_AU_PLUS)
  for (const ligne of lignes.filter((candidate) => candidate.length >= 2)) {
    const largeurs = ligne.map((boite) => Math.round(boite.largeur)).join(', ')
    expect(largeursInegales(ligne), `largeurs de la ligne : ${largeurs}`).toBe(true)
  }
  return { une, lignes, colonnesParLigne }
}

for (const largeur of LARGEURS) {
  test.describe(`gazette à ${largeur} px`, () => {
    test('RGAA 10.11 : ni défilement horizontal ni élément hors de la fenêtre, valeurs sans espace comprises', async ({ page }) => {
      for (const variante of ['&jeu=double', '&jeu=double&valeurs=longues']) {
        await ouvrirGazette(page, largeur, variante)
        const mesure = await page.evaluate((selecteur) => {
          const fenetre = document.documentElement.clientWidth
          const horsFenetre = [...document.querySelectorAll(`${selecteur}, ${selecteur} *`)]
            .filter((element) => {
              const boite = element.getBoundingClientRect()
              return boite.width > 0 && (boite.right > fenetre + 1 || boite.left < -1)
            })
            .map((element) => `${element.tagName.toLowerCase()}.${element.className}`.slice(0, 60))
          const colonnesDebordantes = [...document.querySelectorAll(`${selecteur} ul.colonnes > li`)]
            .filter((colonne) => colonne.scrollWidth > colonne.clientWidth + 1).length
          return { debord: document.documentElement.scrollWidth - fenetre, horsFenetre, colonnesDebordantes }
        }, GAZETTE)
        expect(mesure.debord, `défilement horizontal (${variante})`).toBeLessThanOrEqual(0)
        expect(mesure.horsFenetre.slice(0, 5), `éléments hors de la fenêtre (${variante})`).toEqual([])
        expect(mesure.colonnesDebordantes, `colonnes dont le texte sort du cadre (${variante})`).toBe(0)
      }
    })

    test('RGAA 12.8, 13.3 (WCAG 2.4.3, 1.3.2) : la tabulation et la lecture visuelle suivent l’ordre reçu', async ({ page }) => {
      await ouvrirGazette(page, largeur)
      const liens = await page.locator(`${GAZETTE} a[href]`).evaluateAll((ancres) => ancres.map((ancre) => ancre.getAttribute('href')))
      expect(liens.length).toBeGreaterThan(0)
      const parcourus = await parcourirAuClavier(page, MISE_EN_PAGE, liens.length + 1, { entreeImmediate: true })
      expect(parcourus.map((focus) => focus.href)).toEqual(liens)

      // L'ordre visuel (ligne après ligne, de gauche à droite) est celui du document : aucune colonne n'est réordonnée.
      const boites = await boitesDesColonnes(page)
      expect(boites).toHaveLength(ELEMENTS_DU_JEU)
      for (let rang = 1; rang < boites.length; rang++) {
        const [avant, apres] = [boites[rang - 1], boites[rang]]
        const lecture = apres.haut > avant.haut || (apres.haut === avant.haut && apres.gauche > avant.gauche)
        expect(lecture, `l'élément ${rang + 1} se lit après l'élément ${rang}`).toBe(true)
      }
    })

    test('AFF-07 : titre de journal, sommaire par thème, une avec lettrine et encadré', async ({ page }) => {
      await ouvrirGazette(page, largeur)
      const racine = page.locator(GAZETTE)
      await expect(racine.getByRole('heading', { level: 2, name: 'Argos' })).toBeVisible()
      const sommaire = racine.getByRole('region', { name: 'Dans ce numéro' })
      await expect(sommaire).toBeVisible()
      expect(await sommaire.locator('[data-rubrique]').count()).toBeGreaterThan(0)

      const une = page.locator(COLONNES).first()
      const lettrine = await une.locator('.resume').evaluate((resume) => {
        const style = getComputedStyle(resume, '::first-letter')
        return { flottante: style.float, bordure: style.borderTopStyle }
      })
      expect(lettrine).toEqual({ flottante: 'left', bordure: 'double' })
      const encadre = await une.locator('.signalement').evaluate((signalement) => {
        const style = getComputedStyle(signalement)
        return { trace: style.borderTopStyle, epaisseur: Number.parseFloat(style.borderTopWidth) }
      })
      expect(encadre.trace).toBe('double')
      expect(encadre.epaisseur).toBeGreaterThanOrEqual(3)
    })

    if (largeur >= LARGEUR_MULTI_COLONNES) {
      test(`AFF-07-S1 : la une sur plusieurs colonnes, les suivantes de largeurs inégales (${largeur} px)`, async ({ page }) => {
        await ouvrirGazette(page, largeur)
        const { une, lignes, colonnesParLigne } = await verifierColonnesInegales(page)
        expect(colonnesParLigne, 'colonnes d’une ligne').toBe(COLONNES_AU_PLUS)

        // La une couvre toute la largeur de la rangée de colonnes, du bord gauche de la première au bord droit de la dernière.
        const ligneComplete = lignes.find((ligne) => ligne.length === colonnesParLigne)!
        const derniere = ligneComplete[ligneComplete.length - 1]
        expect(une.gauche).toBeLessThanOrEqual(ligneComplete[0].gauche + TOLERANCE)
        expect(une.gauche + une.largeur).toBeGreaterThanOrEqual(derniere.gauche + derniere.largeur - TOLERANCE)
        await page.screenshot({ path: test.info().outputPath(`gazette-${largeur}.png`), fullPage: true })
      })
    }

    if (largeur === 768) {
      test('AFF-07 : à 768 px, deux colonnes de largeurs inégales', async ({ page }) => {
        await ouvrirGazette(page, largeur)
        const { colonnesParLigne } = await verifierColonnesInegales(page)
        expect(colonnesParLigne, 'colonnes d’une ligne').toBe(2)
        await page.screenshot({ path: test.info().outputPath(`gazette-${largeur}.png`), fullPage: true })
      })
    }

    if (largeur === LARGEUR_ETROITE) {
      test('AFF-07-S2 : à 320 px, les éléments s’empilent sur une seule colonne', async ({ page }) => {
        await ouvrirGazette(page, largeur)
        const boites = await boitesDesColonnes(page)
        expect(new Set(boites.map((boite) => Math.round(boite.gauche))).size, 'positions horizontales').toBe(1)
        expect(new Set(boites.map((boite) => boite.haut)).size, 'lignes').toBe(boites.length)
        const largeurs = boites.map((boite) => boite.largeur)
        expect(Math.max(...largeurs) - Math.min(...largeurs)).toBeLessThanOrEqual(TOLERANCE)
        await page.screenshot({ path: test.info().outputPath(`gazette-${largeur}.png`), fullPage: true })
      })
    }
  })
}

/** Fenêtres de part et d'autre de chaque seuil des container queries : une colonne de plus à partir du seuil. */
const AUTOUR_DES_SEUILS = [
  { fenetre: 636, colonnes: 1, sens: 'sous', seuil: SEUIL_DEUX_COLONNES },
  { fenetre: 637, colonnes: 2, sens: 'au-dessus de', seuil: SEUIL_DEUX_COLONNES },
  { fenetre: 1084, colonnes: 2, sens: 'sous', seuil: SEUIL_TROIS_COLONNES },
  { fenetre: 1085, colonnes: 3, sens: 'au-dessus de', seuil: SEUIL_TROIS_COLONNES },
] as const

for (const { fenetre, colonnes, sens, seuil } of AUTOUR_DES_SEUILS) {
  test(`AFF-07 : ${colonnes} colonne(s) à ${fenetre} px, conteneur ${sens} ${seuil} px`, async ({ page }) => {
    await ouvrirGazette(page, fenetre)
    // La fenêtre choisie place bien le conteneur du côté voulu du seuil : sinon le banc a changé et ce test est à revoir.
    const conteneur = await largeurDuConteneur(page)
    expect(sens === 'sous' ? conteneur < seuil : conteneur >= seuil, `conteneur de ${conteneur} px`).toBe(true)
    const [, ...suivantes] = await boitesDesColonnes(page)
    expect(Math.max(...rangerParLigne(suivantes).map((ligne) => ligne.length))).toBe(colonnes)
  })
}

/** Largeurs de décision du porteur du 2026-12-09 : trois colonnes, deux colonnes. */
const LARGEURS_DE_FINITION = [768, 1280, 1920] as const

for (const largeur of LARGEURS_DE_FINITION) {
  test.describe(`gazette à ${largeur} px : finitions décidées par le porteur`, () => {
    test('chaque colonne garde sa hauteur : les colonnes d’une ligne ne s’étirent pas à la plus haute', async ({ page }) => {
      await ouvrirGazette(page, largeur)
      const [, ...colonnes] = await page.locator(COLONNES).evaluateAll((elements) => elements.map((element) => ({
        haut: Math.round(element.getBoundingClientRect().top + window.scrollY),
        hauteur: element.getBoundingClientRect().height,
      })))
      const lignes = new Map<number, number[]>()
      for (const colonne of colonnes) lignes.set(colonne.haut, [...(lignes.get(colonne.haut) ?? []), colonne.hauteur])
      const inegales = [...lignes.values()].filter((hauteurs) => hauteurs.length >= 2
        && Math.max(...hauteurs) - Math.min(...hauteurs) > TOLERANCE)
      expect(inegales.length, 'lignes dont les colonnes ont des hauteurs différentes').toBeGreaterThan(0)
    })

    test('le filet vertical sépare deux colonnes voisines : la première colonne de chaque ligne n’en a pas', async ({ page }) => {
      await ouvrirGazette(page, largeur)
      const [, ...colonnes] = await page.locator(COLONNES).evaluateAll((elements) => elements.map((element) => ({
        haut: Math.round(element.getBoundingClientRect().top + window.scrollY),
        gauche: element.getBoundingClientRect().left,
        filet: Number.parseFloat(getComputedStyle(element).borderLeftWidth),
      })))
      const gaucheDesLignes = new Map<number, number>()
      for (const colonne of colonnes) {
        gaucheDesLignes.set(colonne.haut, Math.min(gaucheDesLignes.get(colonne.haut) ?? Infinity, colonne.gauche))
      }
      for (const colonne of colonnes) {
        const premiere = colonne.gauche === gaucheDesLignes.get(colonne.haut)
        expect(colonne.filet > 0, `filet de la colonne à ${Math.round(colonne.gauche)} px, ligne à ${colonne.haut} px`).toBe(!premiere)
      }
    })

    test('l’encadré de la une prend la hauteur de son contenu, non celle du texte voisin', async ({ page }) => {
      await ouvrirGazette(page, largeur)
      const une = page.locator(COLONNES).first()
      const hauteurs = await une.evaluate((element) => ({
        encadre: element.querySelector('.signalement')!.getBoundingClientRect().height,
        contenu: [...element.querySelector('.signalement')!.children]
          .reduce((somme, enfant) => somme + enfant.getBoundingClientRect().height, 0),
        voisin: element.querySelector('.recit')!.getBoundingClientRect().height,
      }))
      // Le texte voisin est plus haut que l'encadré : si l'encadré s'étirait, il le rejoindrait.
      expect(hauteurs.voisin).toBeGreaterThan(hauteurs.encadre + TOLERANCE)
      // Aux bordures, remplissage et écarts près, l'encadré n'est pas plus haut que son contenu.
      expect(hauteurs.encadre - hauteurs.contenu).toBeLessThan(ENCADRE_MARGE_MAX)
    })
  })
}
