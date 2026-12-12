// Audit d'accessibilité de la barre du haut, dans Chromium (RGAA 4.1.2 critères 3.2, 3.3, 10.7 ; WCAG 1.4.3,
// 1.4.11, 2.4.7), sur le banc argos-ui/banc/barre.html : cadre réel de l'application, session ouverte, fermée
// puis expirée, sans serveur ARGOS. Texte de chaque élément au repos, au survol et au focus ; bordure des boutons ;
// contour de focus au clavier.
import type { Locator } from '@playwright/test'
import { SEUILS } from '../../argos-ui/src/mises-en-page/contraste'
import { parcourirAuClavier, verifierClavier, verifierContrastes, verifierRedistribution } from '../support/audit-accessibilite'
import { expect, test } from '../support/fixtures'
import { contrasteSurFonds } from '../support/mesures'

const BARRE = '.topbar'

/** Textes et commandes attendus au moins dans la barre : la mesure porte bien sur la barre rendue. */
const SESSIONS = [
  { session: 'ouverte', commande: 'Se déconnecter', role: 'button', textesMin: 10 },
  { session: 'fermee', commande: 'Se connecter', role: 'link', textesMin: 9 },
  { session: 'expiree', commande: 'Se connecter', role: 'link', textesMin: 10 },
] as const

/** La bordure d'un bouton est tracée et contrastée sur le fond de la barre. */
async function verifierBordure(bouton: Locator, etat: string): Promise<void> {
  const bordure = await bouton.evaluate((element, selecteur) => {
    const style = getComputedStyle(element)
    return {
      trace: style.borderTopStyle,
      largeur: Number.parseFloat(style.borderTopWidth),
      couleur: style.borderTopColor,
      fond: getComputedStyle(element.closest(selecteur)!).backgroundColor,
    }
  }, BARRE)
  expect(bordure.trace, `tracé de la bordure (${etat})`).not.toBe('none')
  expect(bordure.largeur, `épaisseur de la bordure (${etat})`).toBeGreaterThanOrEqual(1)
  expect(contrasteSurFonds(bordure.couleur, [bordure.fond]), `contraste de la bordure (${etat})`)
    .toBeGreaterThanOrEqual(SEUILS.composant)
}

/** Vérifie l'élément survolé, puis focalisé, la souris écartée dans l'angle pour que le survol ne s'ajoute pas. */
async function auditerEtats(element: Locator, verifier: (etat: string) => Promise<void>): Promise<void> {
  await element.hover()
  await verifier('survol')
  await element.page().mouse.move(0, 0)
  await element.focus()
  await verifier('focus')
}

for (const { session, commande, role, textesMin } of SESSIONS) {
  test(`barre, session ${session} : textes, bordures et focus contrastés`, async ({ page }) => {
    await page.goto(`/banc/barre.html?session=${session}`)
    const barre = page.locator(BARRE)
    await expect(barre.getByRole(role, { name: commande })).toBeVisible()
    await verifierContrastes(page, BARRE, textesMin)
    // Au repos d'abord : aucun élément n'est encore survolé ni focalisé. Un bouton de sous-menu s'identifie par son texte
    // et son « ▾ », comme les liens voisins : sans bordure, son texte, son survol et son focus restent mesurés ci-dessous.
    const boutonsBordes = barre.locator('button:not(.sous-menu-bouton)')
    for (const bouton of await boutonsBordes.all()) await verifierBordure(bouton, 'repos')

    for (const element of await barre.locator('a, button').all()) {
      await auditerEtats(element, () => verifierContrastes(page, BARRE, textesMin))
    }
    for (const bouton of await boutonsBordes.all()) {
      await auditerEtats(bouton, (etat) => verifierBordure(bouton, etat))
    }
    await verifierClavier(page, BARRE)
  })
}

test('barre, PRF-22-S4 : la liste des profils est nommée, contrastée, au focus visible et lisible à 320 px', async ({ page }) => {
  await page.goto('/banc/barre.html?session=ouverte&profils=deux')
  const barre = page.locator(BARRE)
  const choixProfil = barre.getByRole('combobox', { name: 'Profil affiché' })
  await expect(choixProfil).toHaveValue('developpeur')
  await expect(choixProfil.locator('option')).toHaveText(['Développeur', 'Expert métier'])
  await verifierBordure(choixProfil, 'repos')
  await auditerEtats(choixProfil, async (etat) => {
    await verifierContrastes(page, BARRE, TEXTES_BARRE_FERMEE + 1)
    await verifierBordure(choixProfil, etat)
    const couleurs = await choixProfil.evaluate((element) => {
      const style = getComputedStyle(element)
      return { texte: style.color, fond: style.backgroundColor }
    })
    expect(contrasteSurFonds(couleurs.texte, [couleurs.fond]), `contraste du profil affiché (${etat})`).toBeGreaterThanOrEqual(SEUILS.texte)
  })
  await page.evaluate(() => (document.activeElement as HTMLElement).blur())
  await verifierClavier(page, BARRE)
  await verifierRedistribution(page, BARRE)
})

/** Sous-menus de la barre d'un administrateur plateforme sur le portail web (banc, session ouverte) et leurs liens (AFF-10). */
const SOUS_MENUS = [
  { nom: 'S’abonner', liens: ['Recherche', 'Gérer l’actualité', 'Gérer ma veille', 'Mes abonnements', 'Sources'] },
  { nom: 'À propos', liens: ['ARGOS en bref', 'Guide utilisateur'] },
  { nom: 'Paramètres', liens: ['Profils', 'Mise en page', 'Intégrité'] },
] as const

/** Textes mesurés dans la barre à sous-menus fermés (session ouverte) : un sous-menu ouvert en ajoute un par lien. */
const TEXTES_BARRE_FERMEE = 10

for (const { nom, liens } of SOUS_MENUS) {
  test(`barre, sous-menu « ${nom} » : textes contrastés, focus au clavier et lecture à 320 px (AFF-10)`, async ({ page }) => {
    await page.goto('/banc/barre.html?session=ouverte')
    const barre = page.locator(BARRE)
    const bouton = barre.getByRole('button', { name: nom })
    const textesAttendus = TEXTES_BARRE_FERMEE + liens.length
    await bouton.click()
    const sousMenu = barre.locator('.sous-menu-liste')
    await expect(sousMenu.getByRole('link')).toHaveText([...liens])
    await verifierContrastes(page, BARRE, textesAttendus)
    for (const lien of await sousMenu.getByRole('link').all()) {
      await auditerEtats(lien, () => verifierContrastes(page, BARRE, textesAttendus))
    }
    await verifierRedistribution(page, BARRE)

    // Au clavier : Tab depuis le bouton atteint chaque lien, dans l'ordre, avec un contour de focus conforme.
    await bouton.focus()
    const parcourus = await parcourirAuClavier(page, '.sous-menu-liste', liens.length + 2, { entreeImmediate: true })
    expect(parcourus.map((focus) => focus.nom)).toEqual([...liens])
  })
}

test('barre, AFF-10-S3 : Entrée ouvre le sous-menu, Tab parcourt ses liens, Échap le ferme et rend le focus', async ({ page }) => {
  await page.goto('/banc/barre.html?session=ouverte')
  const barre = page.locator(BARRE)
  const bouton = barre.getByRole('button', { name: 'S’abonner' })
  await bouton.focus()
  await expect(bouton).toHaveAttribute('aria-expanded', 'false')
  await page.keyboard.press('Enter')
  await expect(bouton).toHaveAttribute('aria-expanded', 'true')
  for (const nom of ['Recherche', 'Gérer l’actualité', 'Gérer ma veille', 'Mes abonnements', 'Sources']) {
    await page.keyboard.press('Tab')
    await expect(barre.getByRole('link', { name: nom, exact: true })).toBeFocused()
  }
  await page.keyboard.press('Escape')
  await expect(bouton).toHaveAttribute('aria-expanded', 'false')
  await expect(bouton).toBeFocused()
  await expect(barre.locator('.sous-menu-liste')).toHaveCount(0)
})

test('barre, AFF-10-S3 : un clic ailleurs ferme le sous-menu, et un seul sous-menu reste ouvert', async ({ page }) => {
  await page.goto('/banc/barre.html?session=ouverte')
  const barre = page.locator(BARRE)
  await barre.getByRole('button', { name: 'S’abonner' }).click()
  await barre.getByRole('button', { name: 'À propos' }).click()
  await expect(barre.getByRole('button', { name: 'S’abonner' })).toHaveAttribute('aria-expanded', 'false')
  await expect(barre.getByRole('button', { name: 'À propos' })).toHaveAttribute('aria-expanded', 'true')
  await page.mouse.click(5, 400)
  await expect(barre.getByRole('button', { name: 'À propos' })).toHaveAttribute('aria-expanded', 'false')
})

test('barre, AFF-10-S4 : sur « Mes abonnements », « S’abonner » et son lien portent le repère de la page courante', async ({ page }) => {
  await page.goto('/banc/barre.html?session=ouverte&page=/abonnements')
  const barre = page.locator(BARRE)
  const abonner = barre.getByRole('button', { name: 'S’abonner' })
  await expect(abonner).toHaveAttribute('aria-current', 'true')
  await expect(barre.getByRole('button', { name: 'À propos' })).not.toHaveAttribute('aria-current', 'true')
  await abonner.click()
  await expect(barre.getByRole('link', { name: 'Mes abonnements' })).toHaveAttribute('aria-current', 'page')
  await expect(barre.getByRole('link', { name: 'Recherche' })).not.toHaveAttribute('aria-current', 'page')
  // Le repère se voit autrement que par la couleur : l'entrée de la page courante est soulignée.
  await expect(abonner).toHaveCSS('text-decoration-line', 'underline')
})

test('barre, AFF-10 : l’icône de paramètres a un nom accessible sans texte visible', async ({ page }) => {
  await page.goto('/banc/barre.html?session=ouverte')
  const parametres = page.locator(BARRE).getByRole('button', { name: 'Paramètres' })
  await expect(parametres).toHaveAttribute('aria-label', 'Paramètres')
  expect(((await parametres.textContent()) ?? '').trim()).toBe('')
})
