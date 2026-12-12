// Profil affiché (PRF-22) : réponses tardives ou croisées, refus et changement par un autre client du compte.
import './pont-desktop-factice'
import { beforeEach, describe, expect, test } from 'vitest'
import { etatProfilAffiche } from '../../src/contenu/profil-affiche'
import { seDeconnecter } from '../../src/session/session'
import { ouvrirApplication, repartirDeconnecte } from './application'
import {
  ACTUALITES, choisie, choisir, compteAuxProfils, LISTE, preferences, PROFIL_AFFICHE, profilsDemandes, VEILLE,
} from './compte-aux-profils'
import { appelsVers, attendre, cliquer, erreurApi, retenirReponse, type AppelApi } from './support'

const DEUX_PROFILS = ['developpeur', 'culture']
/** Veille sans élément : la page nomme alors le profil qu'elle affiche. */
const VEILLE_VIDE = { [`GET ${VEILLE}`]: { corps: { profilsActifs: DEUX_PROFILS, items: [], page: 0, size: 50, total: 0 } } }

function profilDe(appel: AppelApi): string | null {
  return new URLSearchParams(appel.chemin.split('?')[1]).get('profil')
}

beforeEach(async () => {
  await repartirDeconnecte()
})

describe('« Ma veille » pendant la lecture d’un autre profil', () => {
  test('la veille du profil précédent n’est pas attribuée au nouveau', async () => {
    compteAuxProfils(DEUX_PROFILS, 'developpeur', VEILLE_VIDE)
    const { wrapper } = await ouvrirApplication('/veille')
    expect(wrapper.text()).toContain('pour le profil « Développeur »')
    const liberer = retenirReponse('profil=culture')

    await choisir(wrapper, 'culture')
    expect(wrapper.text()).toContain('Chargement de votre veille')
    expect(wrapper.text()).not.toContain('pour le profil')

    await liberer()
    expect(wrapper.text()).toContain('pour le profil « Culture »')
  })

  test('changer la présentation avant la réponse ne laisse pas la page en chargement', async () => {
    const appels = compteAuxProfils(DEUX_PROFILS, 'developpeur', {
      ...VEILLE_VIDE,
      'PUT /api/v1/preferences/presentation': {
        corps: { ...preferences(DEUX_PROFILS, 'culture'), presentation: 'PRIORITE', presentationChoisie: 'PRIORITE' },
      },
    })
    const { wrapper } = await ouvrirApplication('/veille')
    const liberer = retenirReponse('profil=culture')
    await choisir(wrapper, 'culture')

    await wrapper.get('input[name="presentation-veille"][value="PRIORITE"]').setValue()
    await attendre()
    await liberer()
    expect(wrapper.text()).not.toContain('Chargement de votre veille')
    expect(wrapper.text()).toContain('pour le profil « Culture »')
    expect(profilsDemandes(appels, VEILLE)).toEqual(['developpeur', 'culture', 'culture'])
  })
})

describe('« Actualités » et le profil affiché', () => {
  test('« Réessayer » suit le profil que rend le serveur quand un autre client a désactivé celui de la page', async () => {
    let desactive = false
    const appels = compteAuxProfils(DEUX_PROFILS, 'culture', {
      'GET /api/v1/preferences': () => ({
        corps: desactive ? preferences(['developpeur'], 'developpeur') : preferences(DEUX_PROFILS, 'culture'),
      }),
      [`GET ${ACTUALITES}`]: (appel) =>
        desactive && profilDe(appel) === 'culture'
          ? erreurApi(400, 'Le profil demandé n’est pas actif.')
          : { corps: { items: [], page: 0, size: 20, total: 0 } },
    })
    const { wrapper, router } = await ouvrirApplication('/actualites')
    desactive = true
    await router.push('/actualites?theme=Java')
    await attendre()
    expect(wrapper.get('main [role="alert"]').text()).toContain('Le profil demandé n’est pas actif.')

    await cliquer(wrapper, 'main [role="alert"] button')
    expect(wrapper.find('main [role="alert"]').exists()).toBe(false)
    expect(profilsDemandes(appels, ACTUALITES).at(-1)).toBe('developpeur')
    expect(profilsDemandes(appels, `${ACTUALITES}/themes`).at(-1)).toBe('developpeur')
  })

  test('les thèmes du profil précédent quittent le filtre dès le changement', async () => {
    compteAuxProfils(DEUX_PROFILS, 'developpeur', {
      [`GET ${ACTUALITES}/themes`]: (appel) => ({ corps: profilDe(appel) === 'culture' ? [] : [{ theme: 'Java', total: 3 }] }),
    })
    const { wrapper } = await ouvrirApplication('/actualites')
    expect(wrapper.find('[data-theme-filtre="Java"]').exists()).toBe(true)
    const liberer = retenirReponse('profil=culture')

    await choisir(wrapper, 'culture')
    expect(wrapper.find('[data-theme-filtre="Java"]').exists()).toBe(false)
    await liberer()
  })
})

describe('liste des profils : réponses tardives et refus', () => {
  test('la réponse reçue après la fin de la session ne pose pas les profils du compte quitté', async () => {
    const appels = compteAuxProfils([...DEUX_PROFILS, 'emploi'], 'developpeur')
    const { wrapper } = await ouvrirApplication('/veille')
    const liberer = retenirReponse(PROFIL_AFFICHE)
    await choisir(wrapper, 'culture')
    await choisir(wrapper, 'emploi')

    seDeconnecter()
    await attendre()
    await liberer()
    expect(etatProfilAffiche.affiche).toBeNull()
    expect(appelsVers(appels, 'PUT', PROFIL_AFFICHE)).toHaveLength(1)
  })

  test('un refus n’abandonne pas le choix fait entre-temps, et s’efface au changement de page', async () => {
    const appels = compteAuxProfils([...DEUX_PROFILS, 'emploi'], 'developpeur', {
      [`PUT ${PROFIL_AFFICHE}`]: erreurApi(400, 'Profil inactif.'),
    })
    const { wrapper, router } = await ouvrirApplication('/veille')
    const liberer = retenirReponse(PROFIL_AFFICHE)
    await choisir(wrapper, 'culture')
    await choisir(wrapper, 'emploi')
    await liberer()
    expect(appelsVers(appels, 'PUT', PROFIL_AFFICHE).map((appel) => appel.corps)).toEqual([
      { profilAffiche: 'culture' },
      { profilAffiche: 'emploi' },
    ])
    expect(wrapper.get('header [role="alert"]').text()).toContain('Profil inactif.')
    expect(choisie(wrapper)).toBe('developpeur')

    await router.push('/a-propos')
    await attendre()
    expect(wrapper.find(LISTE).exists()).toBe(true)
    expect(wrapper.find('header [role="alert"]').exists()).toBe(false)
  })
})
