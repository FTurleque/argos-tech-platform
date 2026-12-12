// Profil affiché (PRF-22, ADR-0051) : liste de la barre, relecture de « Ma veille » et d'« Actualités » au changement,
// repli quand un profil est désactivé, serveur antérieur sans profil affiché.
import './pont-desktop-factice'
import type { VueWrapper } from '@vue/test-utils'
import { beforeEach, describe, expect, test } from 'vitest'
import { etatSession, seDeconnecter } from '../../src/session/session'
import { LECTURES, ouvrirApplication, repartirDeconnecte, simulerInstance } from './application'
import { appelsVers, attendre, erreurApi, retenirReponse, textes, type AppelApi, type Repondeur, type TableApi } from './support'

const PROFIL_AFFICHE = '/api/v1/preferences/profil-affiche'
const VEILLE = '/api/v1/me/veille'
const ACTUALITES = '/api/v1/me/actualites'
const LISTE = '[data-champ="profil-affiche"] select'

const CATALOGUE = [
  { identifiant: 'developpeur', libelle: 'Développeur', description: '', version: '1', rubriques: [], gardeFous: [] },
  { identifiant: 'culture', libelle: 'Culture', description: '', version: '1', rubriques: [], gardeFous: [] },
  { identifiant: 'emploi', libelle: 'Emploi', description: '', version: '1', rubriques: [], gardeFous: [] },
]

function preferences(profilsActifs: string[], profilAffiche?: string) {
  return {
    miseEnPage: 'classique', miseEnPageChoisie: null, miseEnPageIndisponible: false, message: null,
    profilsActifs, profilsParDefaut: false, profilsIndisponibles: [], profilAffiche,
  }
}

/** Compte dont les préférences suivent ses enregistrements, comme au serveur. */
function compteAuxProfils(actifs: string[], affiche?: string, complement: TableApi = {}): AppelApi[] {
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
function profilsDemandes(appels: readonly AppelApi[], chemin: string): (string | null)[] {
  return appelsVers(appels, 'GET', chemin).map((appel) => new URLSearchParams(appel.chemin.split('?')[1]).get('profil'))
}

function choisie(wrapper: VueWrapper): string {
  return (wrapper.get(LISTE).element as HTMLSelectElement).value
}

async function choisir(wrapper: VueWrapper, profil: string): Promise<void> {
  await wrapper.get(LISTE).setValue(profil)
  await attendre()
}

beforeEach(async () => {
  await repartirDeconnecte()
})

describe('liste des profils de la barre', () => {
  test('PRF-22-S1 : choisir un profil l’enregistre et relit « Ma veille » pour lui seul', async () => {
    const appels = compteAuxProfils(['culture', 'developpeur'], 'developpeur')
    const { wrapper } = await ouvrirApplication('/veille')

    expect(textes(wrapper, `${LISTE} option`)).toEqual(['Développeur', 'Culture'])
    expect(choisie(wrapper)).toBe('developpeur')
    expect(profilsDemandes(appels, VEILLE)).toEqual(['developpeur'])

    await choisir(wrapper, 'culture')
    expect(appelsVers(appels, 'PUT', PROFIL_AFFICHE).map((appel) => appel.corps)).toEqual([{ profilAffiche: 'culture' }])
    expect(profilsDemandes(appels, VEILLE)).toEqual(['developpeur', 'culture'])
    expect(choisie(wrapper)).toBe('culture')
    expect(wrapper.get('section[aria-labelledby="titre-veille"]').text()).toContain('Profil affiché : Culture')
  })

  test('PRF-22-S1 : « Actualités » et ses thèmes suivent le profil affiché', async () => {
    const appels = compteAuxProfils(['developpeur', 'culture'], 'developpeur')
    const { wrapper } = await ouvrirApplication('/actualites')
    expect(profilsDemandes(appels, ACTUALITES)).toEqual(['developpeur'])

    await choisir(wrapper, 'culture')
    expect(profilsDemandes(appels, ACTUALITES)).toEqual(['developpeur', 'culture'])
    expect(profilsDemandes(appels, `${ACTUALITES}/themes`)).toEqual(['developpeur', 'culture'])
  })

  test('PRF-22-S2 : aucune liste avec un seul profil actif', async () => {
    const appels = compteAuxProfils(['developpeur'], 'developpeur')
    const { wrapper } = await ouvrirApplication('/veille')

    expect(wrapper.find('header select').exists()).toBe(false)
    expect(profilsDemandes(appels, VEILLE)).toEqual(['developpeur'])
    expect(wrapper.text()).not.toContain('Profil affiché')
  })
})

describe('liste des profils de la barre : profil désactivé et clavier', () => {
  test('PRF-22-S3 : désactiver le profil affiché dans « Profil » montre aussitôt celui que rend le serveur', async () => {
    compteAuxProfils(['culture', 'developpeur', 'emploi'], 'culture')
    const { wrapper } = await ouvrirApplication('/profil')
    expect(choisie(wrapper)).toBe('culture')

    await wrapper.findAll('button.profil').find((bouton) => bouton.text().includes('Culture'))!.trigger('click')
    await attendre()
    expect(textes(wrapper, `${LISTE} option`)).toEqual(['Développeur', 'Emploi'])
    expect(choisie(wrapper)).toBe('developpeur')
  })

  test('PRF-22-S4 : la liste a un nom, garde le focus et la page annonce le profil affiché', async () => {
    compteAuxProfils(['developpeur', 'culture'], 'developpeur')
    const { wrapper } = await ouvrirApplication('/veille')
    const choixProfil = wrapper.get(LISTE)
    expect(wrapper.get('[data-champ="profil-affiche"]').element.tagName).toBe('LABEL')
    expect(wrapper.get('[data-champ="profil-affiche"] > span').text()).toBe('Profil affiché')
    ;(choixProfil.element as HTMLSelectElement).focus()

    await choisir(wrapper, 'culture')
    expect(document.activeElement).toBe(wrapper.get(LISTE).element)
    expect(wrapper.get('[data-annonce-profil]').text()).toBe('Profil affiché : Culture.')
  })

  test('PRF-22-S4 : deux choix rapides au clavier enregistrent le dernier', async () => {
    const appels = compteAuxProfils(['developpeur', 'culture', 'emploi'], 'developpeur')
    const { wrapper } = await ouvrirApplication('/veille')
    const liberer = retenirReponse(PROFIL_AFFICHE)

    await choisir(wrapper, 'culture')
    await choisir(wrapper, 'emploi')
    await liberer()
    expect(appelsVers(appels, 'PUT', PROFIL_AFFICHE).map((appel) => appel.corps)).toEqual([
      { profilAffiche: 'culture' },
      { profilAffiche: 'emploi' },
    ])
    expect(choisie(wrapper)).toBe('emploi')
  })
})

describe('liste des profils de la barre : refus, serveur antérieur et fin de session', () => {
  test('un choix refusé garde le profil affiché et le dit', async () => {
    const appels = compteAuxProfils(['developpeur', 'culture'], 'developpeur', {
      [`PUT ${PROFIL_AFFICHE}`]: erreurApi(400, 'Profil inactif.'),
    })
    const { wrapper } = await ouvrirApplication('/veille')

    await choisir(wrapper, 'culture')
    expect(wrapper.get('header [role="alert"]').text()).toBe('Profil affiché inchangé. Profil inactif.')
    expect(choisie(wrapper)).toBe('developpeur')
    expect(profilsDemandes(appels, VEILLE)).toEqual(['developpeur'])
  })

  test('serveur antérieur : sans profil affiché, aucune liste et la lecture reste l’union', async () => {
    const appels = compteAuxProfils(['developpeur', 'culture'])
    const { wrapper } = await ouvrirApplication('/veille')

    expect(wrapper.find('header select').exists()).toBe(false)
    expect(profilsDemandes(appels, VEILLE)).toEqual([null])
  })

  test('préférences illisibles : la veille reste lue, sans profil', async () => {
    const appels = compteAuxProfils([], undefined, { 'GET /api/v1/preferences': erreurApi(500, 'Illisible.') })
    const { wrapper } = await ouvrirApplication('/veille')

    expect(wrapper.find('header select').exists()).toBe(false)
    expect(profilsDemandes(appels, VEILLE)).toEqual([null])
  })

  test('la fin de la session retire la liste', async () => {
    compteAuxProfils(['developpeur', 'culture'], 'developpeur')
    const { wrapper } = await ouvrirApplication('/veille')
    expect(wrapper.find(LISTE).exists()).toBe(true)

    seDeconnecter()
    await attendre()
    expect(etatSession.compteVerifie).toBe(false)
    expect(wrapper.find('header select').exists()).toBe(false)
  })
})
