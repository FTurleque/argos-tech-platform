// Profil affiché (PRF-22, ARCH-0060) : liste de la barre, relecture de « Ma veille » et d'« Actualités » au changement,
// repli quand un profil est désactivé, serveur antérieur sans profil affiché.
import './pont-desktop-factice'
import { beforeEach, describe, expect, test } from 'vitest'
import { etatSession, seDeconnecter } from '../../src/session/session'
import { ouvrirApplication, repartirDeconnecte } from './application'
import { ACTUALITES, choisie, choisir, compteAuxProfils, LISTE, PROFIL_AFFICHE, profilsDemandes, VEILLE } from './compte-aux-profils'
import { appelsVers, attendre, erreurApi, retenirReponse, textes } from './support'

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
  test('PRF-22-S3 : désactiver le profil affiché dans « Profils » montre aussitôt celui que rend le serveur', async () => {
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
    // Le nom n'est pas affiché dans la barre : il reste lu par les aides techniques et s'affiche au survol (RGAA 11.1).
    expect(wrapper.get('[data-champ="profil-affiche"] > span').classes()).toContain('sr-only')
    expect(choixProfil.attributes('title')).toBe('Profil affiché')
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
