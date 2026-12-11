// Rangement en maçonnerie (AFF-08-S3, AFF-08-S5) : une grille CSS à rangées fines où chaque élément couvre autant de
// rangées que sa hauteur mesurée. Le placement automatique de la grille (`grid-auto-flow: row`, sans `dense`) pose les
// éléments dans l'ordre du document, chacun à la première place libre, donc sous la colonne la plus courte : l'ordre de
// lecture et de tabulation reste celui de restitution (RGAA 12.8). Un `ResizeObserver` relance le calcul quand un
// élément change de hauteur (« Lire la suite », texte agrandi) ou quand la liste change de largeur ; le calcul attend
// l'image suivante, car écrire dans le rappel change la hauteur de la liste observée et le navigateur signale une boucle.
//
// Les mises en page appellent `utiliserMaconnerie` sur leur liste sans connaître ce calcul ; sans `ResizeObserver`, la
// liste garde sa grille ordinaire, sans chevauchement. Chaque élément reçoit `data-colonne` (0 pour la première), pour
// les filets qui séparent deux colonnes. Couche mise en page : n'importe que `vue`.
import { onBeforeUnmount, watch, type Ref } from 'vue'

/** Hauteur d'une rangée fine, en pixels : un élément dépasse sa hauteur d'au plus cette valeur. */
export const HAUTEUR_RANGEE = 4

/** Nombre de rangées fines couvertes par un élément de `hauteur` pixels suivi d'un écart de `ecart` pixels. */
export function rangeesOccupees(hauteur: number, ecart: number, rangee = HAUTEUR_RANGEE): number {
  const etendue = Math.max(0, hauteur) + Math.max(0, ecart)
  // La dernière rangée, même entamée, appartient à l'élément.
  const entamee = etendue % rangee > 0 ? 1 : 0
  return Math.max(1, Math.trunc(etendue / rangee) + entamee)
}

/**
 * Rang de la colonne (0 pour la première) d'un élément dont le bord gauche est à `decalage` pixels du début de la liste :
 * la colonne dont le début est le plus proche, les colonnes pouvant être de largeurs inégales (gazette).
 */
export function rangColonne(decalage: number, largeursColonnes: readonly number[], ecartColonnes: number): number {
  let debut = 0
  let meilleur = 0
  let distanceMeilleure = Number.POSITIVE_INFINITY
  for (const [rang, largeur] of largeursColonnes.entries()) {
    const distance = Math.abs(decalage - debut)
    if (distance < distanceMeilleure) {
      meilleur = rang
      distanceMeilleure = distance
    }
    debut += largeur + ecartColonnes
  }
  return meilleur
}

function pixels(valeur: string): number {
  const lue = Number.parseFloat(valeur)
  return Number.isFinite(lue) ? lue : 0
}

function elements(conteneur: HTMLElement): HTMLElement[] {
  return Array.from(conteneur.children).filter((enfant): enfant is HTMLElement => enfant instanceof HTMLElement)
}

/** Pose sur chaque élément le rang de sa colonne (`data-colonne`), lu sur la grille rendue. */
function marquerColonnes(conteneur: HTMLElement): void {
  const styles = getComputedStyle(conteneur)
  const largeursColonnes = styles.gridTemplateColumns
    .split(' ')
    .filter((piste) => piste.endsWith('px'))
    .map(pixels)
  const ecartColonnes = pixels(styles.columnGap)
  const gauche = conteneur.getBoundingClientRect().left + pixels(styles.paddingLeft)
  for (const element of elements(conteneur)) {
    const decalage = element.getBoundingClientRect().left - gauche
    element.dataset.colonne = String(rangColonne(decalage, largeursColonnes, ecartColonnes))
  }
}

/**
 * Donne à chaque élément autant de rangées fines que sa hauteur et l'écart vertical, puis marque les colonnes. Toutes
 * les hauteurs sont lues avant la première étendue écrite : une seule mise en page de la grille, quelle que soit la
 * longueur de la liste.
 */
function ranger(conteneur: HTMLElement, ecartRangees: number): void {
  const blocs = elements(conteneur)
  for (const element of blocs) element.style.alignSelf = 'start'
  const etendues = blocs.map((element) => `span ${rangeesOccupees(element.getBoundingClientRect().height, ecartRangees)}`)
  for (const [rang, element] of blocs.entries()) {
    if (element.style.gridRowEnd !== etendues[rang]) element.style.gridRowEnd = etendues[rang]
  }
  marquerColonnes(conteneur)
}

/** Styles de la liste que la maçonnerie remplace, rendus à l'arrêt. */
interface StylesDeLaListe {
  gridAutoRows: string
  gridAutoFlow: string
  rowGap: string
}

/**
 * Range `conteneur` en maçonnerie jusqu'à l'appel de la fonction rendue, qui arrête les observateurs et rend à la liste
 * et à ses éléments leurs styles.
 */
function rangerEnMaconnerie(conteneur: HTMLElement): () => void {
  // L'écart vertical voulu est celui que la liste déclare ; les rangées fines n'en ont plus.
  const ecartRangees = pixels(getComputedStyle(conteneur).rowGap)
  const origine: StylesDeLaListe = {
    gridAutoRows: conteneur.style.gridAutoRows,
    gridAutoFlow: conteneur.style.gridAutoFlow,
    rowGap: conteneur.style.rowGap,
  }
  Object.assign(conteneur.style, { gridAutoRows: `${HAUTEUR_RANGEE}px`, gridAutoFlow: 'row', rowGap: '0px' })
  conteneur.dataset.maconnerie = 'active'

  let imageDemandee: number | null = null
  // Un seul rangement par image, quel que soit le nombre de rappels reçus d'ici là.
  const tailles = new ResizeObserver(() => {
    if (imageDemandee !== null) return
    imageDemandee = requestAnimationFrame(() => {
      imageDemandee = null
      ranger(conteneur, ecartRangees)
    })
  })
  const observerTout = (): void => {
    tailles.disconnect()
    tailles.observe(conteneur)
    for (const element of elements(conteneur)) tailles.observe(element)
  }
  // Éléments ajoutés ou retirés (page suivante, autre thème) : ils sont observés à leur tour.
  const enfants = new MutationObserver(() => {
    observerTout()
    ranger(conteneur, ecartRangees)
  })
  observerTout()
  enfants.observe(conteneur, { childList: true })
  ranger(conteneur, ecartRangees)

  return () => {
    if (imageDemandee !== null) cancelAnimationFrame(imageDemandee)
    tailles.disconnect()
    enfants.disconnect()
    Object.assign(conteneur.style, origine)
    delete conteneur.dataset.maconnerie
    for (const element of elements(conteneur)) {
      element.style.alignSelf = ''
      element.style.gridRowEnd = ''
      delete element.dataset.colonne
    }
  }
}

/**
 * Range en maçonnerie la liste désignée par `listeElements` tant que le composant qui l'appelle est monté. La liste
 * peut paraître après le montage (`v-if` d'une liste lue) ou être remplacée : chaque liste affichée est rangée, une
 * seule fois.
 */
export function utiliserMaconnerie(listeElements: Ref<HTMLElement | null>): void {
  let arreter: (() => void) | null = null
  const arreterLeRangement = (): void => {
    arreter?.()
    arreter = null
  }
  watch(
    listeElements,
    (conteneur) => {
      arreterLeRangement()
      if (conteneur !== null && typeof ResizeObserver !== 'undefined') arreter = rangerEnMaconnerie(conteneur)
    },
    { flush: 'post', immediate: true },
  )
  onBeforeUnmount(arreterLeRangement)
}
