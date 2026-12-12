// Compte aux profils actifs réglables pour les tests du profil affiché (PRF-22) : préférences qui suivent leurs
// enregistrements comme au serveur, et gestes sur la liste de la barre.
import type { VueWrapper } from '@vue/test-utils'
import { LECTURES, simulerInstance } from './application'
import { appelsVers, attendre, type AppelApi, type Repondeur, type TableApi } from './support'

export const PROFIL_AFFICHE = '/api/v1/preferences/profil-affiche'
export const VEILLE = '/api/v1/me/veille'
export const ACTUALITES = '/api/v1/me/actualites'
export const LISTE = '[data-champ="profil-affiche"] select'

export const CATALOGUE = [
  { identifiant: 'developpeur', libelle: 'Développeur', description: '', version: '1', rubriques: [], gardeFous: [] },
  { identifiant: 'culture', libelle: 'Culture', description: '', version: '1', rubriques: [], gardeFous: [] },
  { identifiant: 'emploi', libelle: 'Emploi', description: '', version: '1', rubriques: [], gardeFous: [] },
]

export function preferences(profilsActifs: string[], profilAffiche?: string) {
  return {
    miseEnPage: 'classique', miseEnPageChoisie: null, miseEnPageIndisponible: false, message: null,
    profilsActifs, profilsParDefaut: false, profilsIndisponibles: [], profilAffiche,
  }
}

/** Compte dont les préférences suivent ses enregistrements, comme au serveur. */
export function compteAuxProfils(actifs: string[], affiche?: string, complement: TableApi = {}): AppelApi[] {
  let enregistrees = preferences(actifs, affiche)
  const recus: AppelApi[] = []
  const noter = (repondeur: Repondeur): Repondeur => (appel) => {
    recus.push(appel)
    return typeof repondeur === 'function' ? repondeur(appel) : repondeur
  }
  const table: TableApi = {
    ...LECTURES,
    'GET /api/v1/catalogue/profils': { corps: CATALOGUE },
    'GET /api/v1/preferences': () => ({ corps: enregistrees }),
    [`PUT ${PROFIL_AFFICHE}`]: (appel) => {
      enregistrees = { ...enregistrees, profilAffiche: (appel.corps as { profilAffiche: string }).profilAffiche }
      return { corps: enregistrees }
    },
    'PUT /api/v1/preferences/profils': (appel) => {
      const { profilsActifs } = appel.corps as { profilsActifs: string[] }
      const garde = profilsActifs.includes(enregistrees.profilAffiche ?? '')
      enregistrees = { ...enregistrees, profilsActifs, profilAffiche: garde ? enregistrees.profilAffiche : profilsActifs[0] }
      return { corps: enregistrees }
    },
    [`GET ${ACTUALITES}`]: { corps: { items: [], page: 0, size: 20, total: 0 } },
    [`GET ${ACTUALITES}/themes`]: { corps: [] },
    ...complement,
  }
  simulerInstance(Object.fromEntries(Object.entries(table).map(([cle, repondeur]) => [cle, noter(repondeur)])))
  return recus
}

/** Profils demandés par les lectures d'un chemin, dans l'ordre. */
export function profilsDemandes(appels: readonly AppelApi[], chemin: string): (string | null)[] {
  return appelsVers(appels, 'GET', chemin).map((appel) => new URLSearchParams(appel.chemin.split('?')[1]).get('profil'))
}

export function choisie(wrapper: VueWrapper): string {
  return (wrapper.get(LISTE).element as HTMLSelectElement).value
}

export async function choisir(wrapper: VueWrapper, profil: string): Promise<void> {
  await wrapper.get(LISTE).setValue(profil)
  await attendre()
}
