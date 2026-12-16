// Échec de chargement d'une vue chargée à la demande (AUD-PER-46, changement charger-vues-ihm-a-la-demande, décision
// Q-1 du porteur du projet, 2026-12-15) : la vue affiche un message et un bouton « Recharger », sans rechargement
// automatique, qui perdrait la session tenue en mémoire (ADR-0033). Le fichier du guide est rendu introuvable.
// Premier import : le pont desktop doit exister avant le chargement des modules de l'IHM.
import './pont-desktop-factice'
import { mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, test, vi as simulation, type MockInstance } from 'vitest'
import { createRouter, createWebHashHistory, type Router } from 'vue-router'
import App from '../../src/App.vue'
import { etatChargementVues, retenirEchecInitial, suivreChargementVues } from '../../src/contenu/chargement-vues'
import { ROUTES_IHM } from '../../src/router'
import { monterApplication, repartirDeconnecte } from './application'
import { attendre, cliquer } from './support'

simulation.mock('../../src/views/GuideView.vue', () => {
  throw new TypeError('Failed to fetch dynamically imported module: assets/GuideView-introuvable.js')
})

const MESSAGE = 'Cette page n’a pas pu se charger : ARGOS a peut-être été mis à jour.'
const RECONNEXION = 'Après rechargement, vous devrez vous reconnecter.'
const ALERTE = 'main [role="alert"]'

let recharger: MockInstance<() => void>
let journal: MockInstance<typeof console.error>
let arreterSuivi: () => void = () => {}

beforeEach(async () => {
  await repartirDeconnecte()
  window.history.replaceState(null, '', window.location.pathname)
  recharger = simulation.spyOn(window.location, 'reload').mockImplementation(() => {})
  journal = simulation.spyOn(console, 'error').mockImplementation(() => {})
})

afterEach(() => {
  arreterSuivi()
  etatChargementVues.adresseEnEchec = null
  recharger.mockRestore()
  journal.mockRestore()
  window.history.replaceState(null, '', window.location.pathname)
})

/** Application sur « ARGOS en bref », historique par « hash » comme en production, suivi des échecs posé. */
async function monterSurAPropos() {
  const montee = await monterApplication('/a-propos', createWebHashHistory())
  arreterSuivi = suivreChargementVues(montee.router)
  return montee
}

/** Ouverture du guide, dont le fichier est introuvable. */
async function ouvrirLeGuide() {
  const montee = await monterSurAPropos()
  await montee.router.push('/a-propos/guide').catch(() => undefined)
  await attendre()
  return montee
}

describe('vue chargée à la demande dont le fichier est introuvable', () => {
  test('Q-1 : la vue affiche le message et le bouton « Recharger », sans recharger la page', async () => {
    const { wrapper, router } = await ouvrirLeGuide()

    const alerte = wrapper.get(ALERTE)
    expect(alerte.text()).toContain(MESSAGE)
    expect(alerte.classes()).toEqual(expect.arrayContaining(['status', 'status-down']))
    expect(alerte.get('button').text()).toBe('Recharger')
    expect(alerte.get('button').attributes('type')).toBe('button')
    expect(recharger).not.toHaveBeenCalled()
    // La vue précédente cède la place au message ; l'adresse affichée reste celle de la vue ouverte.
    expect(wrapper.find('main h1').exists()).toBe(false)
    expect(router.currentRoute.value.fullPath).toBe('/a-propos')
    // L'erreur reste écrite dans la console, pour le diagnostic.
    expect(journal).toHaveBeenCalled()
  })

  test('ADR-0033 : le message prévient que le rechargement oblige à se reconnecter', async () => {
    const { wrapper } = await ouvrirLeGuide()

    expect(wrapper.get(ALERTE).text()).toContain(`${MESSAGE} ${RECONNEXION}`)
  })

  test('Q-1 : « Recharger » ouvre l’adresse demandée dans une nouvelle entrée de l’historique, puis recharge', async () => {
    const { wrapper } = await ouvrirLeGuide()
    const entrees = window.history.length

    await cliquer(wrapper, `${ALERTE} button`)

    expect(window.location.hash).toBe('#/a-propos/guide')
    expect(window.history).toHaveLength(entrees + 1)
    expect(recharger).toHaveBeenCalledTimes(1)
  })

  test('RGAA : le lien qui ouvrait la vue disparaît avec elle, le message reçoit le focus', async () => {
    const { wrapper, router } = await monterSurAPropos()
    const lien = wrapper.get('main a[href="#/a-propos/guide"]').element as HTMLElement
    lien.focus()

    await wrapper.get('main a[href="#/a-propos/guide"]').trigger('click')
    await simulation.waitFor(() => expect(etatChargementVues.adresseEnEchec).toBe('/a-propos/guide'))
    await attendre()

    const alerte = wrapper.get(ALERTE)
    expect(document.activeElement).toBe(alerte.element)
    expect(alerte.attributes('tabindex')).toBe('-1')
    expect(router.currentRoute.value.fullPath).toBe('/a-propos')
  })

})

describe('fin du message de chargement', () => {
  test('une navigation qui aboutit retire le message et affiche sa vue', async () => {
    const { wrapper, router } = await ouvrirLeGuide()

    await router.push('/connexion')
    await attendre()

    expect(wrapper.find(ALERTE).exists()).toBe(false)
    expect(wrapper.get('main h1').text()).toBe('Connexion')
    expect(recharger).not.toHaveBeenCalled()
  })

  test('une erreur de garde vers une vue différée n’affiche pas le message de chargement', async () => {
    const { wrapper, router } = await monterSurAPropos()
    router.beforeEach((cible) => {
      if (cible.name === 'guide') throw new Error('garde en échec')
    })

    await expect(router.push('/a-propos/guide')).rejects.toThrow('garde en échec')
    await attendre()

    expect(etatChargementVues.adresseEnEchec).toBeNull()
    expect(wrapper.text()).not.toContain(MESSAGE)
    expect(journal).toHaveBeenCalledWith(expect.objectContaining({ message: 'garde en échec' }))
  })
})

describe('première navigation de l’application vers une vue introuvable', () => {
  /** Séquence de main.ts : routeur, suivi, première navigation, puis montage de l'application. */
  async function demarrer(adresse: string): Promise<{ router: Router; texte: () => string }> {
    const router = createRouter({ history: createWebHashHistory(), routes: [...ROUTES_IHM] })
    arreterSuivi = suivreChargementVues(router)
    await router.replace(adresse).catch(retenirEchecInitial(router))
    const wrapper = mount(App, { global: { plugins: [router] }, attachTo: document.body })
    await attendre()
    return { router, texte: () => wrapper.text() }
  }

  test('l’application se monte sur le message, à l’adresse demandée', async () => {
    const { texte } = await demarrer('/a-propos/guide')

    expect(texte()).toContain(MESSAGE)
    expect(window.location.hash).toBe('#/a-propos/guide')
    expect(recharger).not.toHaveBeenCalled()
  })

  test('une autre erreur de la première navigation est relancée', async () => {
    const router = createRouter({ history: createWebHashHistory(), routes: [...ROUTES_IHM] })
    arreterSuivi = suivreChargementVues(router)
    router.beforeEach(() => {
      throw new Error('garde en échec')
    })

    await expect(router.replace('/connexion').catch(retenirEchecInitial(router))).rejects.toThrow('garde en échec')
  })
})
