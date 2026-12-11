// Données et gestes partagés des tests de la page « Gérer ma veille » : catalogue de sujets simulé, adresses des lectures et
// du suivi, tables d'API prêtes à l'emploi et accès aux vignettes et à leur bouton.
import type { VueWrapper } from '@vue/test-utils'
import { expect } from 'vitest'
import { cliquer, erreurApi, monter, simulerApi, textes, type TableApi } from './support'

export const CHEMIN = '/api/v1/sujets'

export function sujet(id: string, libelle: string, extra: Record<string, unknown> = {}) {
  return {
    id,
    libelle,
    description: `Description de ${libelle}.`,
    categorie: 'developpement',
    icone: 'langage',
    etatSuivi: 'NON_SUIVI',
    elements30j: 3,
    ...extra,
  }
}

export const PYTHON = sujet('python', 'Python', { etatSuivi: 'SUIVI', elements30j: 12, comptes: 41 })
export const DOCKER = sujet('docker', 'Docker', { etatSuivi: 'INCLUS', icone: 'outil', elements30j: 7 })
export const KOTLIN = sujet('kotlin', 'Kotlin', { elements30j: 0 })

/** Réponse d'une page du catalogue (douze sujets par page). */
export function page(items: unknown[], total = items.length, numero = 0) {
  return { corps: { items, page: numero, size: 12, total } }
}

/** Réponse de la lecture des préférences : la mise en page choisie. */
export function miseEnPage(identifiant: string) {
  return { corps: { miseEnPage: identifiant, message: null, profilsActifs: [] } }
}

/** Adresse de la lecture d'une page du catalogue, dans la catégorie ouverte par défaut. */
export function cheminLecture(numero: number, parametres = ''): string {
  return `${CHEMIN}?categorie=developpement${parametres}&page=${numero}&size=12`
}

/** Adresse de la demande de suivi d'un sujet. */
export function cheminSuivi(identifiant: string): string {
  return `${CHEMIN}/${identifiant}/suivi`
}

export const vignette = (identifiant: string) => `[data-sujet="${identifiant}"]`

/** Sélecteur du bouton de suivi d'une vignette. */
export const boutonSuivi = (identifiant: string) => `${vignette(identifiant)} button`

/** Libellés des vignettes affichées, dans l'ordre. */
export function titresVignettes(wrapper: VueWrapper): string[] {
  return textes(wrapper, '[data-sujet] h2')
}

/** Clique sur le bouton de suivi d'une vignette et attend la suite. */
export async function cliquerSuivi(wrapper: VueWrapper, identifiant: string): Promise<void> {
  await cliquer(wrapper, boutonSuivi(identifiant))
}

/** Donne le focus à un élément, comme le ferait un clavier. */
export function focaliser(wrapper: VueWrapper, selecteur: string): void {
  ;(wrapper.get(selecteur).element as HTMLElement).focus()
}

/** État du bouton de suivi d'une vignette (`data-etat`). */
export function etatSuivi(wrapper: VueWrapper, identifiant: string): string | undefined {
  return wrapper.get(boutonSuivi(identifiant)).attributes('data-etat')
}

/** Lecture du catalogue et réponses de suivi : « Kotlin » se suit, « Python » ne se suit plus. */
export function tableSuivi(corps: unknown[]): TableApi {
  return {
    [`GET ${CHEMIN}`]: page(corps),
    [`POST ${cheminSuivi('kotlin')}`]: { statut: 201, corps: { ...KOTLIN, etatSuivi: 'SUIVI' } },
    [`DELETE ${cheminSuivi('python')}`]: { statut: 204 },
  }
}

/** Le suivi de « Kotlin » échoue ; la première lecture renvoie « Kotlin », les suivantes `apres`. */
export function tableEchec(statut: number, message: string, apres: unknown[] = [KOTLIN]): TableApi {
  let lectures = 0
  return {
    [`GET ${CHEMIN}`]: () => page(lectures++ === 0 ? [KOTLIN] : apres),
    [`POST ${cheminSuivi('kotlin')}`]: erreurApi(statut, message),
  }
}

/** Catalogue de quatorze sujets sur deux pages ; « Kotlin » se suit. */
export const DEUX_PAGES: TableApi = {
  [`GET ${CHEMIN}`]: (appel) => (appel.chemin.includes('page=1') ? page([PYTHON], 14, 1) : page([KOTLIN], 14, 0)),
  [`POST ${cheminSuivi('kotlin')}`]: { statut: 201, corps: { ...KOTLIN, etatSuivi: 'SUIVI' } },
}

/** Faits d'une vignette : textes des champs, état du bouton et libellés. */
function faitsDesVignettes(wrapper: VueWrapper): string[] {
  return wrapper.findAll('[data-sujet]').map((carte) => {
    const champs = carte.findAll('[data-champ]').map((champ) => `${champ.attributes('data-champ')}=${champ.text()}`)
    const bouton = carte.find('button')
    return [carte.attributes('data-sujet'), ...champs, bouton.exists() ? `bouton=${bouton.text()}` : 'sans bouton'].join(' | ')
  })
}

/** Monte « Gérer ma veille » avec la mise en page choisie et renvoie les faits de ses vignettes, puis démonte la vue. */
export async function lireVignettesAvec(identifiant: string): Promise<string[]> {
  const table: TableApi = {
    [`GET ${CHEMIN}`]: page([PYTHON, DOCKER, KOTLIN]),
    'GET /api/v1/preferences': miseEnPage(identifiant),
  }
  simulerApi(table)
  const { wrapper } = await monter('/abonner/veille')
  expect(wrapper.get('[data-liste-sujets]').attributes('data-liste-sujets')).toBe(identifiant)
  const lus = faitsDesVignettes(wrapper)
  wrapper.unmount()
  return lus
}
