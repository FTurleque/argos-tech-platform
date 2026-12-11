// Maçonnerie des quatre mises en page de « Ma veille » (AFF-08-S3, AFF-08-S5) : chaque élément couvre autant de rangées
// fines que sa hauteur, l'ordre du document reste celui de restitution, et un élément qui grandit relance le calcul.
// happy-dom ne calcule pas la mise en page : la hauteur des éléments et l'observateur de tailles sont simulés ; le
// placement rendu se vérifie en E2E (e2e/accessibilite/cadre.spec.ts).
import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, test, vi as simulation } from 'vitest'
import { defineComponent, h as creerNoeud, nextTick, ref } from 'vue'
import { VEILLE_APERCU } from '../../src/contenu/apercu'
import MiseEnPage from '../../src/mises-en-page/MiseEnPage.vue'
import { utiliserMaconnerie } from '../../src/mises-en-page/maconnerie'
import { IDENTIFIANTS_MISES_EN_PAGE } from '../../src/mises-en-page/registre'

/** Observateurs créés, pour déclencher leur rappel comme le ferait un changement de taille. */
const observateurs: { rappel: () => void; observes: Set<Element> }[] = []

class ObservateurSimule {
  readonly observes = new Set<Element>()
  constructor(readonly rappel: () => void) {
    observateurs.push(this)
  }
  observe(cible: Element): void {
    this.observes.add(cible)
  }
  disconnect(): void {
    this.observes.clear()
  }
}

/** Hauteur rendue de chaque élément de liste, par rang ; 100 px par défaut. */
const hauteurs = new Map<number, number>()

/** Rappels demandés pour l'image suivante, exécutés par `imageSuivante`. */
const images: FrameRequestCallback[] = []

function imageSuivante(): void {
  for (const rappel of images.splice(0)) rappel(0)
}

beforeEach(() => {
  observateurs.length = 0
  hauteurs.clear()
  images.length = 0
  simulation.stubGlobal('ResizeObserver', ObservateurSimule)
  simulation.stubGlobal('requestAnimationFrame', (rappel: FrameRequestCallback) => images.push(rappel))
  simulation.stubGlobal('cancelAnimationFrame', () => undefined)
  simulation.spyOn(HTMLElement.prototype, 'getBoundingClientRect').mockImplementation(function (this: HTMLElement) {
    const rang = this.parentElement ? Array.from(this.parentElement.children).indexOf(this) : 0
    const hauteur = this.tagName === 'LI' ? (hauteurs.get(rang) ?? 100) : 0
    return { height: hauteur, width: 300, left: 0, top: 0, right: 300, bottom: hauteur, x: 0, y: 0, toJSON: () => ({}) }
  })
})

afterEach(() => {
  simulation.restoreAllMocks()
  simulation.unstubAllGlobals()
})

const VEILLE = VEILLE_APERCU

function elementsDeLaListe(wrapper: ReturnType<typeof mount>): HTMLElement[] {
  const listeRangee = wrapper.get('[data-maconnerie="active"]').element
  return Array.from(listeRangee.children) as HTMLElement[]
}

describe.each(IDENTIFIANTS_MISES_EN_PAGE)('mise en page « %s »', (identifiant) => {
  test('AFF-08-S3 : la liste passe en rangées fines et chaque élément couvre sa hauteur, dans l’ordre du document', async () => {
    hauteurs.set(0, 200)
    const wrapper = mount(MiseEnPage, { props: { identifiant, veille: VEILLE }, attachTo: document.body })
    await nextTick()

    const listeRangee = wrapper.get('[data-maconnerie="active"]').element as HTMLElement
    expect(listeRangee.style.gridAutoRows).toBe('4px')
    expect(listeRangee.style.gridAutoFlow).toBe('row')
    const elements = elementsDeLaListe(wrapper)
    expect(elements).toHaveLength(VEILLE.elements.length)
    // Le premier élément, deux fois plus haut, couvre deux fois plus de rangées (écart compris).
    const premier = Number(elements[0].style.gridRowEnd.replace('span ', ''))
    const second = Number(elements[1].style.gridRowEnd.replace('span ', ''))
    expect(premier).toBeGreaterThan(second)
    for (const element of elements) expect(element.style.alignSelf).toBe('start')
    // L'ordre du document reste celui de la veille : aucune propriété « order » ni placement explicite.
    const titres = elements.map((element) => element.querySelector('[data-champ="titre"]')?.textContent?.trim())
    expect(titres).toEqual(VEILLE.elements.map((element) => element.titre))
    for (const element of elements) expect(element.style.order).toBe('')
    wrapper.unmount()
  })

  test('AFF-08-S5 : un élément qui grandit couvre plus de rangées après le rappel de l’observateur', async () => {
    const wrapper = mount(MiseEnPage, { props: { identifiant, veille: VEILLE }, attachTo: document.body })
    await nextTick()
    const deuxieme = elementsDeLaListe(wrapper)[1]
    const avant = deuxieme.style.gridRowEnd

    hauteurs.set(1, 500)
    for (const observateur of observateurs) observateur.rappel()
    imageSuivante()

    expect(deuxieme.style.gridRowEnd).not.toBe(avant)
    expect(observateurs.some((observateur) => observateur.observes.has(deuxieme))).toBe(true)
    wrapper.unmount()
  })
})

describe('rappel de l’observateur de tailles', () => {
  test('il n’écrit aucun style pendant son exécution : le rangement attend l’image suivante, une seule fois', async () => {
    // Écrire dans le rappel change la hauteur de la liste observée, et le navigateur signale alors une boucle
    // (« ResizeObserver loop completed with undelivered notifications »).
    const wrapper = mount(MiseEnPage, { props: { identifiant: 'classique', veille: VEILLE }, attachTo: document.body })
    await nextTick()
    const deuxieme = elementsDeLaListe(wrapper)[1]
    const avant = deuxieme.style.gridRowEnd

    hauteurs.set(1, 500)
    for (const observateur of observateurs) observateur.rappel()
    for (const observateur of observateurs) observateur.rappel()
    expect(deuxieme.style.gridRowEnd).toBe(avant)
    expect(images).toHaveLength(1)

    imageSuivante()
    expect(deuxieme.style.gridRowEnd).not.toBe(avant)
    wrapper.unmount()
  })
})

/** Liste de trois éléments de 100 px dont l'écart vertical déclaré est de 16 px. */
const ListeEspacee = defineComponent({
  setup() {
    const listeElements = ref<HTMLElement | null>(null)
    utiliserMaconnerie(listeElements)
    return () => creerNoeud('ul', { ref: listeElements, style: 'display: grid; row-gap: 16px' },
      ['un', 'deux', 'trois'].map((texte) => creerNoeud('li', texte)))
  },
})

describe('écart vertical déclaré par la liste', () => {
  test('chaque élément couvre sa hauteur et l’écart déclaré, et l’arrêt rend à la liste ses styles', async () => {
    const wrapper = mount(ListeEspacee, { attachTo: document.body })
    await nextTick()
    await nextTick()
    const listeEspacee = wrapper.get('ul').element as HTMLElement
    // (100 + 16) / 4 = 29 rangées fines : l'écart lu est celui que déclare la feuille, non celui que pose la maçonnerie.
    for (const element of Array.from(listeEspacee.children) as HTMLElement[]) expect(element.style.gridRowEnd).toBe('span 29')
    expect(listeEspacee.style.rowGap).toBe('0px')

    wrapper.unmount()
    expect(listeEspacee.style.rowGap).toBe('16px')
    expect(listeEspacee.style.gridAutoRows).toBe('')
    expect(listeEspacee.dataset.maconnerie).toBeUndefined()
  })
})

describe('sans observateur de tailles', () => {
  test('la liste garde sa grille ordinaire, sans rangées fines', async () => {
    simulation.stubGlobal('ResizeObserver', undefined)
    const wrapper = mount(MiseEnPage, { props: { identifiant: 'classique', veille: VEILLE }, attachTo: document.body })
    await nextTick()

    expect(wrapper.find('[data-maconnerie]').exists()).toBe(false)
    wrapper.unmount()
  })
})
