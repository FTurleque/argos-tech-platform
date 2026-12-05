// Audit d'accessibilité scripté des quatre mises en page, dans Chromium (tâche 2.6, AFF-05-S1 ;
// RGAA 4.1.2 critères 3.2, 3.3, 7.3, 10.7, 10.11, 12.8, 13.8 ; WCAG 1.4.3, 1.4.10, 1.4.11, 2.3.3,
// 2.4.3, 2.4.7). Complète les contrôles du HTML et des palettes exécutés par « npm --prefix argos-ui test ».
// Aucune requête ne quitte le poste : toute requête vers un autre hôte que 127.0.0.1 fait échouer le test,
// ce qui prouve aussi qu'aucune police n'est chargée depuis un service externe.
import { expect, test, type Locator, type Page } from '@playwright/test'
import { etatFocus, MISE_EN_PAGE, mesurerContrastes } from '../support/mesures'

const MISES_EN_PAGE = ['classique', 'journal', 'fantaisie', 'gazette'] as const
const POLICES: Record<(typeof MISES_EN_PAGE)[number], string[]> = {
  classique: ['700 16px "Space Grotesk"', '400 16px Inter'],
  journal: ['400 16px UnifrakturMaguntia', '700 16px "Playfair Display"', '400 16px "Source Serif 4"'],
  fantaisie: ['900 16px Fraunces', '700 16px Caveat', '400 16px Literata'],
  gazette: ['700 16px UnifrakturCook', '400 16px "Alfa Slab One"', '700 16px "Playfair Display SC"', '400 16px "IM Fell English"'],
}
const LOCAUX = new Set(['127.0.0.1', 'localhost', '[::1]'])

/** Largeurs éprouvées pour la tenue du texte : téléphone étroit, tablette, portable, grand écran. */
const LARGEURS_DE_LECTURE = [320, 768, 1280, 1920] as const

/** Largeurs où se vérifie le nombre d'éléments par ligne (AFF-08). */
const LARGEURS_DE_RANGEMENT = [768, 1280, 1920, 2560] as const

/** Plus grand nombre d'éléments de veille admis sur une ligne (AFF-08). */
const ELEMENTS_PAR_LIGNE_AU_PLUS = 3

/** Lignes d'un extrait de source replié (AFF-09). */
const LIGNES_D_EXTRAIT = 4

/** Débord toléré, en pixels : arrondis et légère inclinaison des vignettes de « fantaisie ». */
const DEBORD_TOLERE = 4

/** Extraits des textes d'un élément de veille qui dépassent à gauche ou à droite de leur vignette. */
async function textesHorsVignette(page: Page): Promise<string[]> {
  return page.locator('[data-mise-en-page] [data-element]').evaluateAll((articles, tolerance) =>
    articles.flatMap((article) => {
      const cadre = article.getBoundingClientRect()
      const parcours = document.createTreeWalker(article, NodeFilter.SHOW_TEXT)
      const debordants: string[] = []
      for (let noeud = parcours.nextNode(); noeud; noeud = parcours.nextNode()) {
        // Les annonces réservées aux technologies d'assistance sont hors champ par construction.
        if (!noeud.textContent?.trim() || noeud.parentElement?.closest('.mentions-hors-champ')) continue
        const portee = document.createRange()
        portee.selectNodeContents(noeud)
        const sort = [...portee.getClientRects()]
          .some((ligne) => ligne.right > cadre.right + tolerance || ligne.left < cadre.left - tolerance)
        if (sort) debordants.push(noeud.textContent.trim().slice(0, 60))
      }
      return debordants
    }), DEBORD_TOLERE)
}

async function ouvrir(page: Page, id: string, variante = ''): Promise<string[]> {
  const externes: string[] = []
  await page.route('**/*', (route) => {
    const hote = new URL(route.request().url()).hostname
    if (LOCAUX.has(hote) || hote === '') return route.continue()
    externes.push(route.request().url())
    return route.abort()
  })
  await page.goto(`/banc/index.html?mise-en-page=${id}${variante}`)
  await expect(page.locator(`[data-mise-en-page="${id}"]`)).toBeVisible()
  await page.evaluate(() => document.fonts.ready)
  return externes
}

/** Bord gauche de chaque élément de veille, en pixels entiers : une valeur distincte par colonne. */
async function bordsGauches(page: Page): Promise<number[]> {
  return page.locator('[data-mise-en-page] [data-element]').evaluateAll((articles) =>
    articles.map((article) => Math.round(article.getBoundingClientRect().left)),
  )
}

/** Nombre d'éléments de la ligne la plus remplie. La position de grille ignore l'inclinaison des vignettes. */
async function elementsDeLaLigneLaPlusRemplie(page: Page): Promise<number> {
  return page.locator('[data-mise-en-page] [data-element]').evaluateAll((articles) => {
    const lignes = new Map<number, number>()
    for (const article of articles) {
      const haut = article.closest('li')!.offsetTop
      lignes.set(haut, (lignes.get(haut) ?? 0) + 1)
    }
    return Math.max(...lignes.values())
  })
}

/** Nombre de lignes de texte visibles dans un bloc : celles qui tiennent entre ses bords. */
async function lignesVisibles(bloc: Locator): Promise<number> {
  return bloc.evaluate((element) => {
    const portee = document.createRange()
    portee.selectNodeContents(element)
    const bas = element.getBoundingClientRect().bottom
    const hauts = [...portee.getClientRects()]
      .filter((ligne) => ligne.bottom <= bas + 1)
      .map((ligne) => Math.round(ligne.top))
    return new Set(hauts).size
  })
}

/** Tabule dans la zone mise en page, contrôle chaque contour de focus et rend les liens atteints. */
async function liensAtteintsAuClavier(page: Page, tabulationsMax: number): Promise<string[]> {
  const parcourus: string[] = []
  for (let tabulation = 0; tabulation < tabulationsMax; tabulation++) {
    await page.keyboard.press('Tab')
    const etat = await page.evaluate(etatFocus, MISE_EN_PAGE)
    const focus = etat?.dansZone ? etat : null
    if (!focus) break
    parcourus.push(focus.href ?? '')
    // Contraste du contour de focus sur le fond effectif de l'élément (WCAG 1.4.11, RGAA 3.3).
    expect(focus.style, 'contour de focus').not.toBe('none')
    expect(focus.largeur).toBeGreaterThanOrEqual(2)
    expect(focus.contraste, `contraste du contour de focus (${focus.href})`).toBeGreaterThanOrEqual(3)
  }
  return parcourus
}

/** Polices, contrastes et parcours au clavier d'une mise en page. */
function eprouverRenduEtClavier(id: (typeof MISES_EN_PAGE)[number]): void {
  test('polices embarquées chargées, aucune requête hors du poste', async ({ page }) => {
    const externes = await ouvrir(page, id)
    for (const police of POLICES[id]) {
      expect(await page.evaluate((nomPolice) => document.fonts.check(nomPolice), police), police).toBe(true)
    }
    const chargees = await page.evaluate(() =>
      [...document.fonts].filter((fonte) => fonte.status === 'loaded').map((fonte) => fonte.family))
    expect(chargees.length).toBeGreaterThanOrEqual(POLICES[id].length)
    expect(externes).toEqual([])
    await page.screenshot({ path: test.info().outputPath(`${id}-bureau.png`), fullPage: true })
  })

  test('RGAA 3.2 : contraste de chaque texte rendu (4,5:1, ou 3:1 au-delà de 24 px ou 18,66 px gras)', async ({ page }) => {
    await ouvrir(page, id)
    const mesures = await page.evaluate(mesurerContrastes, MISE_EN_PAGE)
    expect(mesures.length).toBeGreaterThan(30)
    const ecarts = mesures.filter((mesure) => mesure.rapport < mesure.seuil)
    expect(ecarts, JSON.stringify(ecarts, null, 1)).toEqual([])
    test.info().annotations.push({
      type: 'contraste minimal',
      description: String(Math.min(...mesures.map((mesure) => mesure.rapport))),
    })
  })

  test('RGAA 12.8, 10.7 : ordre de tabulation dans l’ordre du document, focus visible et contrasté (3:1)', async ({ page }) => {
    await ouvrir(page, id)
    const liens = await page.locator('[data-mise-en-page] a[href]')
      .evaluateAll((ancres) => ancres.map((ancre) => ancre.getAttribute('href')))
    expect(liens.length).toBeGreaterThan(0)
    expect(await liensAtteintsAuClavier(page, liens.length + 1)).toEqual(liens)
  })
}

/** Tenue d'une mise en page aux différentes largeurs d'écran. */
function eprouverLargeurs(id: (typeof MISES_EN_PAGE)[number]): void {
  test('RGAA 10.11 (WCAG 1.4.10) : lisible à 320 px de large, sans défilement horizontal', async ({ page }) => {
    await page.setViewportSize({ width: 320, height: 800 })
    await ouvrir(page, id)
    const debord = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
    expect(debord).toBeLessThanOrEqual(0)
    const horsCadre = await page.locator('[data-mise-en-page] [data-element]').evaluateAll((articles) =>
      articles.filter((article) => article.getBoundingClientRect().right > document.documentElement.clientWidth + 1).length,
    )
    expect(horsCadre).toBe(0)
  })

  test('AFF-02 : aucun texte ne sort de sa vignette, même avec des valeurs sans espace', async ({ page }) => {
    for (const largeur of LARGEURS_DE_LECTURE) {
      await page.setViewportSize({ width: largeur, height: 900 })
      await ouvrir(page, id, '&valeurs=longues')
      expect(await textesHorsVignette(page), `textes hors de leur vignette à ${largeur} px`).toEqual([])
    }
  })

  test('sur un grand écran (1920 px), les éléments se rangent sur plusieurs colonnes', async ({ page }) => {
    await page.setViewportSize({ width: 1920, height: 1050 })
    await ouvrir(page, id)
    const gauches = await bordsGauches(page)
    expect(new Set(gauches).size, `positions horizontales : ${gauches.join(', ')}`).toBeGreaterThan(1)
  })

  test('AFF-08-S1 : au plus trois éléments par ligne, quelle que soit la largeur', async ({ page }) => {
    for (const largeur of LARGEURS_DE_RANGEMENT) {
      await page.setViewportSize({ width: largeur, height: 1050 })
      await ouvrir(page, id, '&jeu=double')
      await expect(page.locator('[data-mise-en-page] [data-element]')).toHaveCount(12)
      expect(await elementsDeLaLigneLaPlusRemplie(page), `éléments par ligne à ${largeur} px`)
        .toBeLessThanOrEqual(ELEMENTS_PAR_LIGNE_AU_PLUS)
    }
  })

  test('à la largeur d’un téléphone (375 px), les colonnes s’empilent', async ({ page }) => {
    await page.setViewportSize({ width: 375, height: 812 })
    await ouvrir(page, id)
    const gauches = await bordsGauches(page)
    expect(new Set(gauches).size, `positions horizontales : ${gauches.join(', ')}`).toBe(1)
    await page.screenshot({ path: `resultats/accessibilite/${id}-telephone.png` })
  })
}

/** Repli de l'extrait de la source, au clavier. */
function eprouverExtraitReplie(id: (typeof MISES_EN_PAGE)[number]): void {
  test('AFF-09 : un extrait long tient en quatre lignes et se déplie au clavier ; un court n’a pas de bouton', async ({ page }) => {
    await page.setViewportSize({ width: 1280, height: 900 })
    await ouvrir(page, id, '&extrait=long')
    const avecExtrait = page.locator('[data-mise-en-page] [data-element]')
      .filter({ has: page.locator('.a-savoir-extrait') })
    const [long, court] = [avecExtrait.nth(0), avecExtrait.nth(1)]
    const extrait = long.locator('.a-savoir-extrait')

    await expect(long.getByRole('button', { name: 'Lire la suite' })).toHaveAttribute('aria-expanded', 'false')
    expect(await lignesVisibles(extrait)).toBe(LIGNES_D_EXTRAIT)
    await expect(court.locator('.a-savoir-extrait')).toBeVisible()
    await expect(court.getByRole('button')).toHaveCount(0)

    await long.getByRole('button', { name: 'Lire la suite' }).focus()
    await page.keyboard.press('Enter')
    await expect(long.getByRole('button', { name: 'Réduire l’extrait' })).toHaveAttribute('aria-expanded', 'true')
    expect(await lignesVisibles(extrait)).toBeGreaterThan(LIGNES_D_EXTRAIT)

    await page.keyboard.press('Enter')
    expect(await lignesVisibles(extrait)).toBe(LIGNES_D_EXTRAIT)
    await page.screenshot({ path: test.info().outputPath(`${id}-extrait.png`) })
  })
}

/** Réduction des animations et arbre d'accessibilité d'une mise en page. */
function eprouverMouvementEtArbre(id: (typeof MISES_EN_PAGE)[number]): void {
  test('RGAA 13.8 : aucun mouvement quand l’utilisateur demande la réduction des animations', async ({ page }) => {
    await page.emulateMedia({ reducedMotion: 'reduce' })
    await ouvrir(page, id)
    await page.locator('[data-mise-en-page] [data-element]').first().hover()
    const animes = await page.locator('[data-mise-en-page], [data-mise-en-page] *').evaluateAll((elements) =>
      elements.filter((element) => {
        const style = getComputedStyle(element)
        return style.transitionDuration.split(',').some((duree) => parseFloat(duree) > 0) || style.animationName !== 'none'
      }).length,
    )
    expect(animes).toBe(0)
  })

  test('arbre d’accessibilité : région, articles, titres et liens nommés ; décor ignoré', async ({ page }) => {
    await ouvrir(page, id)
    const racine = page.locator(`[data-mise-en-page="${id}"]`)
    await expect(racine).toHaveRole('region')
    await expect(racine.getByRole('article')).toHaveCount(6)
    await expect(racine.getByRole('heading', { level: 3 })).toHaveCount(7)
    for (const lien of await racine.getByRole('link').all()) {
      await expect(lien).toHaveAccessibleName(/\(nouvelle fenêtre\)$/)
    }
    const arbre = await racine.ariaSnapshot()
    for (const decor of ['à lire avant le café', 'Les intrus', 'Avis de recherche', 'Signalement', 'Alerte critique']) {
      expect(arbre).not.toContain(decor)
    }
    expect(arbre).toContain('Données d’exemple')
  })
}

for (const id of MISES_EN_PAGE) {
  test.describe(`mise en page « ${id} »`, () => {
    eprouverRenduEtClavier(id)
    eprouverLargeurs(id)
    eprouverExtraitReplie(id)
    eprouverMouvementEtArbre(id)
  })
}

test('AFF-02 (banc) : les quatre mises en page restituent les mêmes faits du même jeu de données', async ({ page }) => {
  const parMiseEnPage: Record<string, string[][]> = {}
  for (const id of MISES_EN_PAGE) {
    await ouvrir(page, id)
    parMiseEnPage[id] = await page.locator('[data-mise-en-page] [data-element]').evaluateAll((articles) =>
      articles.map((article) =>
        [...article.querySelectorAll('[data-champ], [data-mention]')].map(
          (champ) => `${champ.getAttribute('data-champ') ?? champ.getAttribute('data-mention')}=`
            + `${(champ.textContent ?? '').replace(/\s+/g, ' ').trim()}`,
        ),
      ),
    )
    await page.unrouteAll()
  }
  expect(parMiseEnPage.classique).toHaveLength(6)
  for (const id of MISES_EN_PAGE) expect(parMiseEnPage[id], id).toEqual(parMiseEnPage.classique)
})
