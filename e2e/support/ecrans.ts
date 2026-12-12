// Lecture des écrans d'argos-ui, communs au portail web (Chromium) et au client desktop (fenêtre
// Electron) : les mêmes fonctions servent aux parcours des deux projets Playwright.
import { expect, type Locator, type Page } from '@playwright/test'
import { api, SIGNAL_ATTENDU, SIGNAUX_EXCLUS, VEILLE, veilleDe, type PageVeille } from './donnees'

// ------------------------------------------------------------------ Recherche (rechercher-et-filtrer)

export function resultats(page: Page): Locator {
  return page.locator('ol.resultats > li h3')
}

/** Recherche « Oracle », projet « Paie », 30 jours : un seul résultat, le signal attendu. */
export async function verifierResultatUnique(page: Page): Promise<void> {
  await expect(resultats(page)).toHaveText([SIGNAL_ATTENDU])
  await expect(page.locator('section p.muted', { hasText: /^1 résultat\.$/ })).toBeVisible()
  await expect(page.locator('ol.resultats > li')).toContainText('Projets : Paie')
  for (const exclu of SIGNAUX_EXCLUS) await expect(page.getByText(exclu, { exact: true })).toHaveCount(0)
}

/** Critères de la vue rappelée restitués dans le formulaire : mots, période et projet. */
export async function verifierCriteresRappeles(page: Page, nomVue: string): Promise<void> {
  await expect(page.getByText(`Vue rappelée : ${nomVue}`)).toBeVisible()
  await expect(page.getByLabel('Mots recherchés')).toHaveValue('Oracle')
  await expect(page.getByLabel('Période')).toHaveValue('30')
  await expect(page.getByRole('group', { name: 'Projets' }).getByLabel('Paie')).toBeChecked()
}

// ------------------------------------------------------------------ « Ma veille » (personnaliser-profils-et-affichage)

export const MISES_EN_PAGE = ['classique', 'journal', 'fantaisie', 'gazette'] as const
export const DEUX_PROFILS = ['developpeur', 'expert-metier']
/** Profils de jules et leurs éléments : son abonnement personnel est rattaché à developpeur (ABO-14). */
export const PROFILS_JULES = [
  { identifiant: 'developpeur', libelle: 'Développeur', titres: [VEILLE.avisCommun, VEILLE.avisAbonne] },
  { identifiant: 'expert-metier', libelle: 'Expert métier', titres: [VEILLE.ficheIa, VEILLE.ficheExpert] },
] as const
/** Union attendue pour jules (developpeur + expert-metier + abonnement personnel), sans doublon. */
export const UNION_JULES = [VEILLE.avisCommun, VEILLE.avisAbonne, VEILLE.ficheIa, VEILLE.ficheExpert]
/** Ce que jules n'a pas le droit de voir, ou qui n'est pas diffusé (fiche non validée). */
export const JAMAIS_POUR_JULES = [VEILLE.avisEspaceB, VEILLE.ficheEnAttente, VEILLE.projetB, VEILLE.idProjetB]

export const miseEnPage = (page: Page): Locator => page.locator('[data-mise-en-page]')
export const articles = (page: Page): Locator => page.locator('[data-mise-en-page] [data-element]')

export function article(page: Page, titre: string): Locator {
  return articles(page).filter({ has: page.locator('[data-champ="titre"]', { hasText: titre }) })
}

export async function titres(page: Page): Promise<string[]> {
  return page.locator('[data-mise-en-page] [data-element] [data-champ="titre"]').allTextContents()
    .then((textes) => textes.map((texte) => texte.trim()))
}

/** Liste de la barre qui choisit le profil affiché (PRF-22). */
export const listeProfils = (page: Page): Locator => page.getByRole('combobox', { name: 'Profil affiché' })

/**
 * Choisit un profil de jules dans la liste de la barre et rend sa veille : celle que la page reçoit, ou une lecture de
 * l'API si le profil est déjà affiché. Une seule lecture par changement : le serveur limite leur nombre par minute.
 */
async function veilleDuProfilChoisi(page: Page, { identifiant, libelle }: (typeof PROFILS_JULES)[number]): Promise<PageVeille> {
  if ((await listeProfils(page).inputValue()) === identifiant) return veilleDe('jules', identifiant)
  const recue = page.waitForResponse((reponse) => {
    const { pathname, searchParams } = new URL(reponse.url())
    return pathname === '/api/v1/me/veille' && searchParams.get('profil') === identifiant && reponse.ok()
  })
  await listeProfils(page).selectOption({ label: libelle })
  return (await recue).json() as Promise<PageVeille>
}

/** Affiche un profil de jules dans « Ma veille » et attend exactement ses éléments, dans l'ordre du serveur. */
export async function afficherProfilDeJules(page: Page, profil: (typeof PROFILS_JULES)[number]): Promise<PageVeille> {
  const reponse = await veilleDuProfilChoisi(page, profil)
  const attendus = reponse.items.map((element) => element.titre)
  expect(attendus).toHaveLength(profil.titres.length)
  expect(attendus).toEqual(expect.arrayContaining([...profil.titres]))
  await expect(page.locator('section[aria-labelledby="titre-veille"]')).toContainText(`Profil affiché : ${profil.libelle}`)
  await expect.poll(() => titres(page)).toEqual(attendus)
  return reponse
}

/** Capture légère : JPEG de la fenêtre, mise en page en haut de l'écran. */
export async function capture(page: Page, nom: string): Promise<void> {
  await miseEnPage(page).first().evaluate((element) => element.scrollIntoView({ block: 'start' }))
  await page.screenshot({ path: `resultats/${nom}.jpg`, type: 'jpeg', quality: 60 })
}

/**
 * Ouvre une page par la barre (AFF-10) : une entrée de premier niveau se clique directement (`sousMenu` nul) ; une
 * entrée d'un sous-menu (« S’abonner », « À propos ») s'atteint par son bouton, et celle de l'icône « Paramètres »,
 * à droite de la barre, par la navigation « Paramètres ». Le sous-menu se referme au choix de l'entrée.
 */
export async function ouvrirParLaNavigation(page: Page | Locator, sousMenu: string | null, entree: string): Promise<void> {
  const nomNavigation = sousMenu === 'Paramètres' ? 'Paramètres' : 'Navigation principale'
  const navigation = page.getByRole('navigation', { name: nomNavigation })
  if (sousMenu !== null) await navigation.getByRole('button', { name: sousMenu }).click()
  await navigation.getByRole('link', { name: entree, exact: true }).click()
}

/** Nom accessible de chaque entrée de premier niveau de la navigation principale, dans l'ordre (AFF-10). */
export function entreesDeNavigation(page: Page): Promise<string[]> {
  const navigation = page.getByRole('navigation', { name: 'Navigation principale' })
  return navigation.locator('> a, .sous-menu-bouton').evaluateAll((entrees) =>
    entrees.map((entree) => entree.getAttribute('aria-label') ?? (entree.textContent ?? '').replace('▾', '').replace(/\s+/g, ' ').trim()),
  )
}

/** Choisit une mise en page dans `#/affichage` par la navigation et attend son enregistrement sur le serveur. */
export async function choisirMiseEnPage(page: Page, utilisateur: string, id: string): Promise<void> {
  await ouvrirParLaNavigation(page, 'Paramètres', 'Mise en page')
  const radio = page.getByRole('radiogroup', { name: 'Mises en page disponibles' }).getByRole('radio', { name: new RegExp(id, 'i') })
  await radio.click()
  await expect(radio).toHaveAttribute('aria-checked', 'true')
  await expect.poll(async () => (await api<{ miseEnPage: string }>(utilisateur, '/api/v1/preferences')).miseEnPage).toBe(id)
}
