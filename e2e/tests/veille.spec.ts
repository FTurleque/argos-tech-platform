// « Ma veille » sur le portail web (personnaliser-profils-et-affichage, tâches 2.4, 2.6, 3.4, 3.9 et 5.2,
// partie web) : veille réelle restituée par GET /api/v1/me/veille, sous les droits de l'utilisateur,
// affichée dans la mise en page de sa préférence. Jeu de données : support/donnees.ts (preparerVeille) et
// donnees/veille.sql. L'union, le dédoublonnage et les droits sont calculés par le serveur : les parcours
// comparent ce que montre l'IHM à la réponse de l'API et vérifient qu'aucune mise en page n'en change les faits.
// « Ma veille » montre un profil à la fois (afficher-un-profil-a-la-fois, PRF-22) : chaque profil est affiché à son tour.
import type { Locator, Page } from '@playwright/test'
import { parcourirAuClavier, verifierContrastes } from '../support/audit-accessibilite'
import { api, fixerPreferences, VEILLE, veilleDe } from '../support/donnees'
import {
  afficherProfilDeJules,
  article,
  articles,
  capture,
  choisirMiseEnPage as choisirMiseEnPageDe,
  entreesDeNavigation,
  DEUX_PROFILS,
  JAMAIS_POUR_JULES,
  listeProfils,
  miseEnPage,
  MISES_EN_PAGE,
  PROFILS_JULES,
  ouvrirParLaNavigation,
  titres,
  UNION_JULES,
} from '../support/ecrans'
import { expect, seConnecterDepuis, test } from '../support/fixtures'
import { MISE_EN_PAGE } from '../support/mesures'

/** Textes mesurés au moins sur la veille réelle : la mesure porte bien sur la mise en page rendue. */
const TEXTES_MESURES_MIN = 21
/** Tabulations au plus pour parcourir « Ma veille », navigation de l'application comprise. */
const TABULATIONS_MAX = 80

const choisirMiseEnPage = (page: Page, id: string) => choisirMiseEnPageDe(page, 'jules', id)

/** Ouvre « Ma veille » par la navigation (même session) et attend la mise en page donnée. */
async function ouvrirMaVeille(page: Page, id: string): Promise<void> {
  await page.getByRole('navigation', { name: 'Navigation principale' }).getByRole('link', { name: 'Ma veille' }).click()
  await expect(page.getByRole('heading', { name: 'Ma veille', level: 1 })).toBeVisible()
  await expect(page.locator(`[data-mise-en-page="${id}"]`)).toBeVisible()
  await page.evaluate(() => document.fonts.ready)
}

/** Faits restitués par chaque article : champs, mentions et liens, dans l'ordre du document. */
async function faits(page: Page): Promise<string[][]> {
  return articles(page).evaluateAll((els) =>
    els.map((article) => [
      ...[...article.querySelectorAll('[data-champ], [data-mention]')].map(
        (champ) => `${champ.getAttribute('data-champ') ?? champ.getAttribute('data-mention')}=`
          + `${(champ.textContent ?? '').replace(/\s+/g, ' ').trim()}`,
      ),
      ...[...article.querySelectorAll('a[href]')].map((lien) => `lien=${lien.getAttribute('href')}`),
    ]),
  )
}

/** Choix des profils dans l'IHM : developpeur, déjà actif, plus expert-metier. */
async function activerExpertMetier(page: Page): Promise<void> {
  await seConnecterDepuis(page, '/profil', 'jules')
  await expect(page.getByRole('heading', { name: 'Vos profils de veille' })).toBeVisible()
  const developpeur = page.getByRole('button', { name: /^Développeur/ })
  const expert = page.getByRole('button', { name: /^Expert métier/ })
  await expect(developpeur).toHaveAttribute('aria-pressed', 'true')
  await expect(expert).toHaveAttribute('aria-pressed', 'false')
  await expert.click()
  await expect(expert).toHaveAttribute('aria-pressed', 'true')
  const profilsEnregistres = async () =>
    (await api<{ profilsActifs: string[] }>('jules', '/api/v1/preferences')).profilsActifs
  await expect.poll(profilsEnregistres).toEqual(DEUX_PROFILS)
}

/** Union des profils rendue par l'API sans profil demandé : chaque élément une fois. */
async function verifierUnionSansDoublon(): Promise<Awaited<ReturnType<typeof veilleDe>>> {
  const reponse = await veilleDe('jules')
  expect(reponse.profilsActifs).toEqual(DEUX_PROFILS)
  const attendus = reponse.items.map((element) => element.titre)
  expect([...attendus].sort()).toEqual([...UNION_JULES].sort())
  expect(new Set(attendus).size, 'aucun doublon dans la réponse du serveur').toBe(attendus.length)
  return reponse
}

async function verifierOrigines(page: Page, reponse: Awaited<ReturnType<typeof veilleDe>>): Promise<void> {
  // Avis du profil developpeur, retenu aussi par l'abonnement personnel : une occurrence, rubrique et deux origines.
  const commun = reponse.items.find((element) => element.titre === VEILLE.avisCommun)!
  expect(commun.profils).toEqual(['developpeur'])
  expect(commun.abonnements).toHaveLength(1)
  const avisCommun = article(page, VEILLE.avisCommun)
  await expect(avisCommun).toHaveCount(1)
  await expect(avisCommun.locator('[data-champ="rubrique"]')).toHaveText(['Sécurité'])
  await expect(avisCommun.locator('[data-champ="projet"]')).toHaveText([VEILLE.projetA])
  await expect(avisCommun.locator('[data-mention="origine"]')).toContainText('Profil Développeur')
  await expect(avisCommun.locator('[data-mention="origine"]')).toContainText(' · ')

  // Avis retenu par le seul abonnement personnel : sans rubrique, sans le projet de l'espace B.
  const avisAbonne = article(page, VEILLE.avisAbonne)
  await expect(avisAbonne).toHaveCount(1)
  await expect(avisAbonne.locator('[data-champ="rubrique"]')).toHaveCount(0)
  await expect(avisAbonne.locator('[data-champ="sans-projet"]')).toBeVisible()
  await expect(avisAbonne.locator('[data-mention="origine"]')).not.toContainText('Profil')
}

async function verifierFichesDuProfilExpert(page: Page): Promise<void> {
  // Fiches validées du profil expert-metier : rubrique, validation, licence ; mention IA pour le résumé du modèle.
  for (const titre of [VEILLE.ficheIa, VEILLE.ficheExpert]) {
    const fiche = article(page, titre)
    await expect(fiche.locator('[data-champ="rubrique"]')).toHaveText(['Réglementation'])
    await expect(fiche.locator('[data-mention="validation"]')).toBeVisible()
    await expect(fiche.locator('[data-mention="attribution"]')).toBeVisible()
    await expect(fiche.locator('[data-mention="origine"]')).toHaveText('Profil Expert métier')
  }
  await expect(article(page, VEILLE.ficheIa).locator('[data-mention="ia"]')).toBeVisible()
  await expect(article(page, VEILLE.ficheExpert).locator('[data-mention="ia"]')).toHaveCount(0)
}

async function verifierSommaireEtCloisonnement(page: Page, rubrique: string, rubriqueAbsente: string): Promise<void> {
  const sommaire = await page.locator('[data-mise-en-page] [data-rubrique]').allTextContents()
  expect(sommaire.join(' | ')).toContain(rubrique)
  expect(sommaire.join(' | ')).not.toContain(rubriqueAbsente)

  const texte = await page.locator('main, body').first().innerText()
  for (const absent of JAMAIS_POUR_JULES) expect(texte).not.toContain(absent)
  expect(texte, 'signaux de l’espace de recherche d’alice').not.toContain('Oracle')
}

test('3.4, 3.9 (PRF-02, PRF-02-S3, PRF-02-S5, PRF-22-S1) : deux profils actifs et un abonnement personnel, '
  + 'union sans doublon au serveur, un profil à la fois à l’écran', async ({ page }) => {
  await fixerPreferences('jules', ['developpeur'], 'classique')

  await activerExpertMetier(page)
  const reponse = await verifierUnionSansDoublon()
  await ouvrirMaVeille(page, 'classique')
  await expect(page.getByText('Profils actifs : Développeur, Expert métier')).toBeVisible()
  const [developpeur, expert] = PROFILS_JULES
  await afficherProfilDeJules(page, developpeur)
  await verifierOrigines(page, reponse)
  await verifierSommaireEtCloisonnement(page, 'Sécurité', 'Réglementation')
  await capture(page, 'veille-developpeur-classique')

  await afficherProfilDeJules(page, expert)
  await verifierFichesDuProfilExpert(page)
  await verifierSommaireEtCloisonnement(page, 'Réglementation', 'Sécurité')
  await capture(page, 'veille-expert-metier-classique')
})

test('PRF-22-S1, PRF-22-S2, PRF-22-S4 : profil choisi au clavier, annoncé, retrouvé dans une nouvelle session ; '
  + 'aucune liste avec un seul profil', async ({ page }) => {
  await fixerPreferences('jules', DEUX_PROFILS, 'classique')
  await seConnecterDepuis(page, '/veille', 'jules')
  await expect(listeProfils(page)).toHaveValue('developpeur')
  await listeProfils(page).focus()
  await page.keyboard.type('Expert')
  await expect(listeProfils(page)).toHaveValue('expert-metier')
  await expect(listeProfils(page)).toBeFocused()
  await expect(page.locator('[data-annonce-profil]')).toHaveText('Profil affiché : Expert métier.')
  const profilEnregistre = async () => (await api<{ profilAffiche: string }>('jules', '/api/v1/preferences')).profilAffiche
  await expect.poll(profilEnregistre).toBe('expert-metier')

  await page.reload()
  await page.getByRole('button', { name: 'Se connecter' }).click()
  await expect(listeProfils(page)).toHaveValue('expert-metier')
  await expect.poll(() => titres(page)).toEqual((await veilleDe('jules', 'expert-metier')).items.map((element) => element.titre))

  // Profil affiché désactivé (PRF-22-S3), puis seul profil actif : plus aucune liste.
  await ouvrirParLaNavigation(page, 'Paramètres', 'Profils')
  await page.getByRole('button', { name: /^Expert métier/ }).click()
  await expect(listeProfils(page)).toHaveCount(0)
  await expect.poll(profilEnregistre).toBe('developpeur')
})

test('3.9, AFF-02-S2 (PRF-02-S4) : un utilisateur d’un autre espace ne voit rien de plus que ses droits', async ({ page }) => {
  await fixerPreferences('karim', DEUX_PROFILS, 'classique')
  await seConnecterDepuis(page, '/veille', 'karim')
  await expect(page.locator('[data-mise-en-page="classique"]')).toBeVisible()

  const reponse = await veilleDe('karim')
  expect(reponse.items.map((element) => element.titre).sort()).toEqual([VEILLE.avisAbonne, VEILLE.avisEspaceB].sort())
  expect(await titres(page)).toEqual(reponse.items.map((element) => element.titre))
  await expect(article(page, VEILLE.avisAbonne).locator('[data-champ="projet"]')).toHaveText([VEILLE.projetB])
  const texte = await page.locator('body').innerText()
  for (const absent of [VEILLE.avisCommun, VEILLE.ficheIa, VEILLE.ficheExpert, VEILLE.ficheEnAttente, VEILLE.projetA]) {
    expect(texte).not.toContain(absent)
  }

  // Côté jules : le projet de l'espace B n'est restitué ni par l'API ni par aucun champ de sa veille.
  await fixerPreferences('jules', DEUX_PROFILS, 'classique')
  const deJules = JSON.stringify(await veilleDe('jules'))
  expect(deJules).not.toContain(VEILLE.projetB)
  expect(deJules).not.toContain(VEILLE.idProjetB)
  expect(deJules).not.toContain(VEILLE.avisEspaceB)
})

test('2.4 (AFF-02-S1, AFF-02-S2) : la même veille réelle dans les quatre mises en page', async ({ page }) => {
  await fixerPreferences('jules', DEUX_PROFILS, 'classique')
  await seConnecterDepuis(page, '/affichage', 'jules')
  await expect(page.getByRole('heading', { name: 'Mise en page', exact: true })).toBeVisible()
  const parMiseEnPage: Record<string, string[][]> = {}
  for (const id of MISES_EN_PAGE) {
    // Changement de mise en page dans l'IHM (classique, puis journal, fantaisie, gazette), puis « Ma veille ».
    await choisirMiseEnPage(page, id)
    await ouvrirMaVeille(page, id)
    // AFF-10 : la navigation est la même dans les quatre mises en page, sur le portail web d'un compte sans rôle d'exploitation.
    expect(await entreesDeNavigation(page), id).toEqual(['Ma veille', 'Actualités', 'S’abonner', 'Inventaire', 'À propos'])
    // AFF-10-S6 : l'icône de paramétrage, à droite de la barre, est la même dans chaque mise en page.
    await expect(page.getByRole('navigation', { name: 'Paramètres' }).getByRole('button', { name: 'Paramètres' }), id).toBeVisible()
    parMiseEnPage[id] = []
    let liensOfficiels = 0
    for (const profil of PROFILS_JULES) {
      const contexte = `${id}, ${profil.identifiant}`
      const reponse = await afficherProfilDeJules(page, profil)
      const liens = reponse.items.map((element) => element.lien).filter((lien): lien is string => !!lien)
      liensOfficiels += liens.length
      parMiseEnPage[id].push(...await faits(page))
      // AFF-01 : la veille réelle n'est jamais annoncée comme un exemple.
      await expect(miseEnPage(page).locator('[data-exemple]')).toHaveCount(0)
      // Liens externes : http(s) seulement, nouvelle fenêtre, sans référent ni accès à la fenêtre d'origine.
      const hrefs = await miseEnPage(page).locator('[data-element] a[href]').evaluateAll((ancres) =>
        ancres.map((ancre) => ({ href: ancre.getAttribute('href'), rel: ancre.getAttribute('rel'), target: ancre.getAttribute('target') })),
      )
      expect(hrefs.map((attributs) => attributs.href), contexte).toEqual(liens)
      for (const attributs of hrefs) expect(attributs, contexte).toMatchObject({ rel: 'noopener noreferrer', target: '_blank' })
      // AFF-02-S2 : l'impact sur le projet de l'espace B n'est restitué dans aucune mise en page.
      const texte = await page.locator('body').innerText()
      for (const absent of JAMAIS_POUR_JULES) expect(texte, contexte).not.toContain(absent)
      await capture(page, `veille-${id}-${profil.identifiant}`)
    }
    expect(liensOfficiels, 'liens officiels des fiches').toBe(2)
    // ADR-0023 : la fiche au résumé produit par l'IA porte la mention dans chaque mise en page.
    await expect(article(page, VEILLE.ficheIa).locator('[data-mention="ia"]'), id).toBeVisible()
  }
  expect(parMiseEnPage.classique).toHaveLength(UNION_JULES.length)
  for (const id of MISES_EN_PAGE) expect(parMiseEnPage[id], id).toEqual(parMiseEnPage.classique)
  // Mêmes projets dans chacune : celui de l'espace A pour l'avis du profil, aucun pour l'avis de l'abonnement.
  expect(parMiseEnPage.classique.flat()).toContain(`projet=${VEILLE.projetA}`)
  expect(parMiseEnPage.classique.flat()).toContain('sans-projet=aucun projet visible')
})

test('5.2 (partie web) : « gazette » choisie sur le web, « Ma veille » affichée en gazette pour chaque profil', async ({ page }) => {
  await fixerPreferences('jules', DEUX_PROFILS, 'classique')
  await seConnecterDepuis(page, '/affichage', 'jules')
  await choisirMiseEnPage(page, 'gazette')

  // Nouvelle session : la préférence et la veille sont relues sur le serveur.
  await page.reload()
  await page.getByRole('button', { name: 'Se connecter' }).click()
  await expect(page).toHaveURL(/#\/affichage$/)
  await ouvrirMaVeille(page, 'gazette')

  const reponse = await veilleDe('jules')
  expect(reponse.profilsActifs).toEqual(DEUX_PROFILS)
  expect(reponse.items.map((element) => element.titre).sort()).toEqual([...UNION_JULES].sort())
  const [developpeur, expert] = PROFILS_JULES
  await afficherProfilDeJules(page, developpeur)
  await expect(article(page, VEILLE.avisCommun).locator('[data-champ="rubrique"]')).toHaveText(['Sécurité'])
  await expect(article(page, VEILLE.avisAbonne).locator('[data-champ="rubrique"]')).toHaveCount(0)
  await afficherProfilDeJules(page, expert)
  await expect(article(page, VEILLE.ficheIa).locator('[data-champ="rubrique"]')).toHaveText(['Réglementation'])
  await capture(page, 'veille-gazette-web')
})

/** Noms accessibles : région nommée, un article par élément, nommé par son titre ; liens annoncés. */
async function verifierNomsAccessibles(racine: Locator, reponse: Awaited<ReturnType<typeof veilleDe>>): Promise<void> {
  await expect(racine).toHaveRole('region')
  await expect(racine).toHaveAccessibleName(/.+/)
  await expect(racine.getByRole('article')).toHaveCount(reponse.items.length)
  for (const element of reponse.items) {
    await expect(racine.getByRole('article', { name: element.titre, exact: true })).toHaveCount(1)
    await expect(racine.getByRole('heading', { name: element.titre, exact: true })).toHaveCount(1)
  }
  for (const lien of await racine.getByRole('link').all()) {
    await expect(lien).toHaveAccessibleName(/\(nouvelle fenêtre\)$/)
  }
  expect(await racine.ariaSnapshot()).not.toContain('Données d’exemple')
}

for (const id of MISES_EN_PAGE) {
  test(`2.6 : accessibilité de « ${id} » sur la veille réelle (contrastes, tabulation, noms accessibles)`, async ({ page }) => {
    await fixerPreferences('jules', DEUX_PROFILS, id)
    await seConnecterDepuis(page, '/veille', 'jules')
    const racine = page.locator(`[data-mise-en-page="${id}"]`)
    await expect(racine).toBeVisible()
    await page.evaluate(() => document.fonts.ready)

    // RGAA 3.2 : contraste de chaque texte rendu sur son fond effectif, pour les avis puis pour les fiches.
    const [developpeur, expert] = PROFILS_JULES
    await afficherProfilDeJules(page, developpeur)
    await verifierContrastes(page, MISE_EN_PAGE, TEXTES_MESURES_MIN)
    await verifierNomsAccessibles(racine, await veilleDe('jules', developpeur.identifiant))
    await afficherProfilDeJules(page, expert)
    await verifierContrastes(page, MISE_EN_PAGE, TEXTES_MESURES_MIN)

    // RGAA 12.8, 10.7, 3.3 : ordre de tabulation dans la mise en page = ordre du document ; focus visible et contrasté.
    const liens = await racine.locator('a[href]').evaluateAll((ancres) => ancres.map((ancre) => ancre.getAttribute('href')))
    expect(liens.length).toBeGreaterThan(0)
    const parcourus = await parcourirAuClavier(page, MISE_EN_PAGE, TABULATIONS_MAX)
    expect(parcourus.map((focus) => focus.href)).toEqual(liens)
    const contrasteFocus = Math.min(...parcourus.map((focus) => focus.contraste))
    test.info().annotations.push({ type: 'contraste minimal du focus', description: contrasteFocus.toFixed(2) })

    await verifierNomsAccessibles(racine, await veilleDe('jules', expert.identifiant))
  })
}
