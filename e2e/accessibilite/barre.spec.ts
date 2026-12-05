// Audit d'accessibilité de la barre du haut, dans Chromium (RGAA 4.1.2 critères 3.2, 3.3, 10.7 ; WCAG 1.4.3,
// 1.4.11, 2.4.7), sur le banc argos-ui/banc/barre.html : cadre réel de l'application, session ouverte puis
// fermée, sans serveur ARGOS. Texte de chaque élément au repos, au survol et au focus ; bordure des boutons ;
// contour de focus au clavier.
import type { Locator } from '@playwright/test'
import { rapportContraste, SEUILS } from '../../argos-ui/src/mises-en-page/contraste'
import { verifierClavier, verifierContrastes } from '../support/audit-accessibilite'
import { expect, test } from '../support/fixtures'

const BARRE = '.topbar'

/** Textes et commandes attendus au moins dans la barre : la mesure porte bien sur la barre rendue. */
const SESSIONS = [
  { session: 'ouverte', commande: 'Se déconnecter', role: 'button', textesMin: 12 },
  { session: 'fermee', commande: 'Se connecter', role: 'link', textesMin: 10 },
] as const

/** Couleur opaque calculée `rgb(r, g, b)`, au format `#rrggbb` attendu par `rapportContraste`. */
function hexadecimal(couleur: string): string {
  const correspondance = /^rgb\((\d+), (\d+), (\d+)\)$/.exec(couleur)
  if (!correspondance) throw new Error(`couleur opaque attendue : ${couleur}`)
  return `#${correspondance.slice(1).map((canal) => Number(canal).toString(16).padStart(2, '0')).join('')}`
}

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
  expect(rapportContraste(hexadecimal(bordure.couleur), hexadecimal(bordure.fond)), `contraste de la bordure (${etat})`)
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
    // Au repos d'abord : aucun élément n'est encore survolé ni focalisé.
    for (const bouton of await barre.getByRole('button').all()) await verifierBordure(bouton, 'repos')

    for (const element of await barre.locator('a, button').all()) {
      await auditerEtats(element, () => verifierContrastes(page, BARRE, textesMin))
    }
    for (const bouton of await barre.getByRole('button').all()) {
      await auditerEtats(bouton, (etat) => verifierBordure(bouton, etat))
    }
    await verifierClavier(page, BARRE)
  })
}
