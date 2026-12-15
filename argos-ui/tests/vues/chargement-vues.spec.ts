// Échec de chargement d'une vue chargée à la demande (AUD-PER-46, changement charger-vues-ihm-a-la-demande, décision
// Q-1 du porteur du projet, 2026-12-15) : la vue affiche un message et un bouton « Recharger », sans rechargement
// automatique, qui perdrait la session tenue en mémoire (ADR-0033). Le fichier du guide est rendu introuvable.
// Premier import : le pont desktop doit exister avant le chargement des modules de l'IHM.
import './pont-desktop-factice'
import { afterEach, beforeEach, describe, expect, test, vi as simulation, type MockInstance } from 'vitest'
import { createWebHashHistory } from 'vue-router'
import { etatChargementVues, relancerSaufEchecDeChargement, suivreChargementVues } from '../../src/contenu/chargement-vues'
import { monterApplication, repartirDeconnecte } from './application'
import { attendre, cliquer } from './support'

simulation.mock('../../src/views/GuideView.vue', () => {
  throw new TypeError('Failed to fetch dynamically imported module: assets/GuideView-introuvable.js')
})

const MESSAGE = 'Cette page n’a pas pu se charger : ARGOS a peut-être été mis à jour.'

describe('vue chargée à la demande dont le fichier est introuvable', () => {
  let recharger: MockInstance<() => void>
  let arreterSuivi: () => void = () => {}

  beforeEach(async () => {
    await repartirDeconnecte()
    recharger = simulation.spyOn(window.location, 'reload').mockImplementation(() => {})
  })

  afterEach(() => {
    arreterSuivi()
    etatChargementVues.adresseEnEchec = null
    recharger.mockRestore()
    window.location.hash = ''
  })

  /** Application sur « ARGOS en bref », historique par « hash » comme en production, puis ouverture du guide. */
  async function ouvrirLeGuide() {
    const montee = await monterApplication('/a-propos', createWebHashHistory())
    arreterSuivi = suivreChargementVues(montee.router)
    await montee.router.push('/a-propos/guide').catch(() => undefined)
    await attendre()
    return montee
  }

  test('Q-1 : la vue affiche le message et le bouton « Recharger », sans recharger la page', async () => {
    const { wrapper, router } = await ouvrirLeGuide()

    const alerte = wrapper.get('main [role="alert"]')
    expect(alerte.text()).toContain(MESSAGE)
    expect(alerte.classes()).toEqual(expect.arrayContaining(['status', 'status-down']))
    expect(alerte.get('button').text()).toBe('Recharger')
    expect(alerte.get('button').attributes('type')).toBe('button')
    expect(recharger).not.toHaveBeenCalled()
    // La vue précédente cède la place au message ; l'adresse affichée reste celle de la vue ouverte.
    expect(wrapper.find('main h1').exists()).toBe(false)
    expect(router.currentRoute.value.fullPath).toBe('/a-propos')
  })

  test('Q-1 : « Recharger » recharge l’application à l’adresse demandée', async () => {
    const { wrapper } = await ouvrirLeGuide()

    await cliquer(wrapper, 'main [role="alert"] button')

    expect(window.location.hash).toBe('#/a-propos/guide')
    expect(recharger).toHaveBeenCalledTimes(1)
  })

  test('une navigation qui aboutit retire le message et affiche sa vue', async () => {
    const { wrapper, router } = await ouvrirLeGuide()

    await router.push('/connexion')
    await attendre()

    expect(wrapper.find('main [role="alert"]').exists()).toBe(false)
    expect(wrapper.get('main h1').text()).toBe('Connexion')
    expect(recharger).not.toHaveBeenCalled()
  })

  test('une autre erreur de navigation n’affiche pas le message de chargement', async () => {
    const { wrapper, router } = await monterApplication('/a-propos', createWebHashHistory())
    arreterSuivi = suivreChargementVues(router)
    router.beforeEach((cible) => {
      if (cible.name === 'connexion') throw new Error('garde en échec')
    })

    await expect(router.push('/connexion')).rejects.toThrow('garde en échec')
    await attendre()

    expect(etatChargementVues.adresseEnEchec).toBeNull()
    expect(wrapper.text()).not.toContain(MESSAGE)
  })

  test('la première navigation qui échoue faute de vue laisse l’application se monter ; une autre erreur est relancée', async () => {
    const autre = new Error('autre erreur')
    expect(() => relancerSaufEchecDeChargement(autre)).toThrow(autre)

    await ouvrirLeGuide()
    expect(() => relancerSaufEchecDeChargement(new TypeError('fichier introuvable'))).not.toThrow()
  })
})
