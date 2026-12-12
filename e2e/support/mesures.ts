// Mesures d'accessibilité : contraste de chaque texte rendu d'une zone sur son fond effectif (RGAA 3.2,
// WCAG 1.4.3) et état de l'élément qui a le focus, avec le contraste de son contour (RGAA 3.3, 10.7,
// WCAG 1.4.11, 2.4.7). La zone est désignée par un sélecteur CSS (MISE_EN_PAGE pour la mise en page de la
// veille). La page relève les styles calculés (fonctions « relever… », autonomes : sérialisées et exécutées
// dans le navigateur) ; les couleurs se superposent dans Node, et le rapport de contraste et les seuils sont ceux
// de argos-ui/src/mises-en-page/contraste.ts. Les contrôles qui assoient leurs assertions sur ces mesures sont dans
// support/audit-accessibilite.ts ; l'audit de la barre (accessibilite/barre.spec.ts) mesure aussi ses bordures par
// contrasteSurFonds.
import type { Page } from '@playwright/test'
import { arrondiInferieur, rapportContraste, SEUILS } from '../../argos-ui/src/mises-en-page/contraste'

/** Sélecteur de la mise en page de la veille. */
export const MISE_EN_PAGE = '[data-mise-en-page]'

/** Longueur, en caractères, des textes et des noms rapportés par les mesures. */
export const LONGUEUR_NOM_MAX = 50

/** Corps, en pixels, à partir duquel un texte est grand : courant, ou gras. */
const GRAND_CORPS = 24
const GRAND_CORPS_GRAS = 18.66
const GRAISSE_GRASSE = 700
/** Surface, en pixels carrés, sous laquelle un texte n'est pas rendu à l'écran. */
const SURFACE_RENDUE_MIN = 4

/** Mesure de contraste d'un texte rendu. */
export interface MesureContraste {
  texte: string
  rapport: number
  seuil: number
  decoratif: boolean
}

/** Élément qui a le focus : position par rapport à la zone, lien visé, nom et contour de focus. */
export interface EtatFocus {
  /** Vrai si l'élément est dans la zone désignée. */
  dansZone: boolean
  href: string | null
  /** Vrai si la tabulation reste dans le même champ de date : jour, mois, année, puis bouton du calendrier. */
  memeChampDate: boolean
  /** Texte de l'élément ou son attribut aria-label, pour nommer l'élément dans les messages. */
  nom: string
  style: string
  largeur: number
  /** Contraste du contour de focus sur le fond effectif de l'élément. */
  contraste: number
}

type Rgba = [number, number, number, number]

const BLANC: Rgba = [255, 255, 255, 1]

function lireCouleur(couleur: string): Rgba {
  const correspondance = couleur.match(/rgba?\(([^)]+)\)/)
  if (!correspondance) return [0, 0, 0, 0]
  const composantes = correspondance[1].split(/[\s,/]+/).filter(Boolean).map(Number)
  return [composantes[0], composantes[1], composantes[2], composantes.length > 3 ? composantes[3] : 1]
}

/** Couleur obtenue en posant `dessus` sur `dessous`. */
function superposer(dessus: Rgba, dessous: Rgba): Rgba {
  const opacite = dessus[3] + dessous[3] * (1 - dessus[3])
  if (opacite === 0) return [0, 0, 0, 0]
  const canaux = [0, 1, 2].map((canal) => (dessus[canal] * dessus[3] + dessous[canal] * dessous[3] * (1 - dessus[3])) / opacite)
  return [canaux[0], canaux[1], canaux[2], opacite]
}

/** Fond effectif : fonds de l'élément puis de ses ancêtres, jusqu'au premier opaque, sur le blanc de la page. */
function fondEffectif(fonds: string[]): Rgba {
  const couches = fonds.map(lireCouleur)
  const opaque = couches.findIndex((couche) => couche[3] >= 1)
  const visibles = opaque === -1 ? couches : couches.slice(0, opaque + 1)
  return visibles.reduceRight<Rgba>((dessous, dessus) => superposer(dessus, dessous), BLANC)
}

/** Couleur au format `#rrggbb` attendu par `rapportContraste`, aux canaux entiers de l'écran. */
function hexadecimal([rouge, vert, bleu]: Rgba): string {
  return `#${[rouge, vert, bleu].map((canal) => Math.round(canal).toString(16).padStart(2, '0')).join('')}`
}

/** Contraste d'une couleur calculée sur le fond effectif des `fonds`, donnés de l'élément vers la racine. */
export function contrasteSurFonds(couleur: string, fonds: string[]): number {
  const fond = fondEffectif(fonds)
  return rapportContraste(hexadecimal(superposer(lireCouleur(couleur), fond)), hexadecimal(fond))
}

/** Dans la page : styles calculés de chaque texte non vide de la zone. */
function releverTextes(selecteur: string) {
  const racine = document.querySelector(selecteur)
  if (!racine) throw new Error(`zone introuvable : ${selecteur}`)
  const releves = []
  const marcheur = document.createTreeWalker(racine, NodeFilter.SHOW_TEXT)
  for (let noeud = marcheur.nextNode(); noeud; noeud = marcheur.nextNode()) {
    const texte = noeud.textContent?.trim()
    const parent = noeud.parentElement
    if (!texte || !parent) continue
    const fonds: string[] = []
    let opacite = 1
    for (let ancetre: Element | null = parent; ancetre; ancetre = ancetre.parentElement) {
      const styleAncetre = getComputedStyle(ancetre)
      fonds.push(styleAncetre.backgroundColor)
      opacite *= Number(styleAncetre.opacity)
    }
    const cadre = parent.getBoundingClientRect()
    const style = getComputedStyle(parent)
    releves.push({
      texte,
      surface: cadre.width * cadre.height,
      masque: style.visibility === 'hidden' || style.display === 'none',
      couleur: style.color,
      fonds,
      opacite,
      inactif: !!parent.closest(':disabled, [aria-disabled="true"]'),
      corps: Number.parseFloat(style.fontSize),
      graisse: Number(style.fontWeight),
      decoratif: !!parent.closest('[aria-hidden="true"]'),
    })
  }
  return releves
}

type ReleveTexte = ReturnType<typeof releverTextes>[number]

function mesurerTexte(releve: ReleveTexte): MesureContraste {
  const grand = releve.corps >= GRAND_CORPS || (releve.graisse >= GRAISSE_GRASSE && releve.corps >= GRAND_CORPS_GRAS)
  const [rouge, vert, bleu, alpha] = lireCouleur(releve.couleur)
  // L'opacité héritée atténue le texte sur son fond ; un composant inactif est exempté (WCAG 1.4.3).
  const couleur = `rgba(${rouge}, ${vert}, ${bleu}, ${alpha * (releve.inactif ? 1 : releve.opacite)})`
  return {
    texte: releve.texte.slice(0, LONGUEUR_NOM_MAX),
    rapport: arrondiInferieur(contrasteSurFonds(couleur, releve.fonds)),
    seuil: SEUILS[grand ? 'grand-texte' : 'texte'],
    decoratif: releve.decoratif,
  }
}

/** Contraste de tout texte visible de la zone désignée par `selecteur`, sur son fond effectif. */
export async function mesurerContrastes(page: Page, selecteur: string): Promise<MesureContraste[]> {
  const releves = await page.evaluate(releverTextes, selecteur)
  return releves.filter((releve) => releve.surface >= SURFACE_RENDUE_MIN && !releve.masque).map(mesurerTexte)
}

/** Dans la page : styles calculés de l'élément qui a le focus, ou null si le focus est sur le corps du document. */
function releverFocus(selecteur: string) {
  const element = document.activeElement
  if (!element || element === document.body) return null
  const fonds: string[] = []
  for (let ancetre: Element | null = element; ancetre; ancetre = ancetre.parentElement) {
    fonds.push(getComputedStyle(ancetre).backgroundColor)
  }
  const style = getComputedStyle(element)
  const memeChampDate = element.matches('input[type="date"][data-audit-focus]')
  document.querySelector('[data-audit-focus]')?.removeAttribute('data-audit-focus')
  ;(element as HTMLElement).dataset.auditFocus = ''
  return {
    memeChampDate,
    dansZone: !!element.closest(selecteur),
    href: element.getAttribute('href'),
    nom: element.getAttribute('aria-label') ?? element.textContent ?? '',
    style: style.outlineStyle,
    largeur: Number.parseFloat(style.outlineWidth),
    contour: style.outlineColor,
    fonds,
  }
}

/** État de l'élément qui a le focus, ou null si le focus est sur le corps du document. */
export async function etatFocus(page: Page, selecteur: string): Promise<EtatFocus | null> {
  const releve = await page.evaluate(releverFocus, selecteur)
  if (!releve) return null
  const { contour, fonds, nom, ...etat } = releve
  return {
    ...etat,
    nom: nom.replace(/\s+/g, ' ').trim().slice(0, LONGUEUR_NOM_MAX),
    contraste: contrasteSurFonds(contour, fonds),
  }
}
