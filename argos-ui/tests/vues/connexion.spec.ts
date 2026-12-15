// Vue de connexion : invitation à se connecter, ou état d'échec de la connexion.
// Premier import : le pont desktop doit exister avant le chargement des modules de l'IHM.
import './pont-desktop-factice'
import { afterEach, beforeEach, describe, expect, test, vi as simulation } from 'vitest'
import type { VueWrapper } from '@vue/test-utils'
import { MESSAGE_ADRESSE_NON_SECURISEE } from '../../src/session/gestionnaire'
import { etatSession } from '../../src/session/session'
import { LECTURES, monterApplication, repartirDeconnecte, simulerInstance, verifierFocusSurTitre } from './application'
import { attendre, cliquer, monter, retenirReponse, simulerApi } from './support'

describe('ConnexionView', () => {
  afterEach(() => {
    etatSession.etat = 'ANONYME'
    etatSession.message = null
  })

  test('propose de se connecter sans saisir de mot de passe dans l’application', async () => {
    simulerApi({})
    const { wrapper } = await monter('/connexion?retour=/veille')
    expect(wrapper.get('button').text()).toBe('Se connecter')
    expect(wrapper.find('input[type="password"]').exists()).toBe(false)
  })

  test('affiche l’échec de la connexion avec son message', async () => {
    simulerApi({})
    etatSession.etat = 'ERREUR'
    etatSession.message = 'Configuration de connexion indisponible.'
    const { wrapper } = await monter('/connexion')
    expect(wrapper.get('[role="alert"]').text()).toContain('Connexion impossible')
    expect(wrapper.get('[role="alert"]').text()).toContain('Configuration de connexion indisponible.')
  })

  test('ACC-16-S1 : affiche en entier le message d’adresse non sécurisée dans l’alerte de connexion', async () => {
    simulerApi({})
    etatSession.etat = 'ERREUR'
    etatSession.message = MESSAGE_ADRESSE_NON_SECURISEE
    const { wrapper } = await monter('/connexion')
    const alerte = wrapper.get('[role="alert"]')
    expect(alerte.classes()).toEqual(expect.arrayContaining(['status', 'status-down']))
    expect(alerte.text()).toContain(MESSAGE_ADRESSE_NON_SECURISEE)
    expect(alerte.text()).not.toContain('injoignable')
  })
})

/**
 * Clique sur « Se connecter » et attend l'issue attendue : le défi PKCE est calculé hors de la boucle d'événements, un
 * nombre fixe de tours ne garantit pas sa fin.
 */
async function seConnecterParLeBouton(wrapper: VueWrapper, issue: () => void): Promise<void> {
  await cliquer(wrapper, 'main button')
  await simulation.waitFor(issue)
  await attendre()
}

// Client desktop : la connexion aboutit sans quitter la page, et la vue demandée remplace le bouton qui avait le focus.
describe('focus après une connexion réussie', () => {
  beforeEach(async () => {
    await repartirDeconnecte()
  })

  test.each([
    ['/veille', 'Ma veille'],
    ['/recherche', 'Recherche'],
    ['/connexion', 'Connexion'],
  ])('ACC-10 : vers %s, le titre de la vue ouverte reçoit le focus', async (vue, intitule) => {
    const { wrapper, router } = await monterApplication(`/connexion?retour=${vue}`)

    // La vue demandée s'affiche une fois son fichier chargé : la recherche est chargée à la demande (AUD-PER-46).
    await seConnecterParLeBouton(wrapper, () => {
      expect(etatSession.compte).not.toBeNull()
      expect(router.currentRoute.value.fullPath).toBe(vue)
    })

    expect(router.currentRoute.value.fullPath).toBe(vue)
    verifierFocusSurTitre(wrapper, intitule)
  })

  test('ART-07-S3 : vers une opportunité, son titre garde le focus qu’il prend à l’arrivée', async () => {
    const adresse = '/profils/artiste/opportunites/cccccccc-cccc-4ccc-8ccc-cccccccccccc'
    const { wrapper } = await monterApplication(`/connexion?retour=${adresse}`)

    await seConnecterParLeBouton(wrapper, () => expect(etatSession.compte).not.toBeNull())

    expect(document.activeElement).toBe(wrapper.get('[data-opportunite-en-avant] h3').element)
  })

  test('une connexion qui n’aboutit pas laisse le focus sur le bouton', async () => {
    const pont = (window as unknown as { argosDesktop: { autoriserConnexion: () => Promise<null> } }).argosDesktop
    pont.autoriserConnexion = () => Promise.resolve(null)
    const { wrapper } = await monterApplication('/connexion?retour=/recherche')
    const bouton = wrapper.get<HTMLButtonElement>('main button')
    bouton.element.focus()

    await seConnecterParLeBouton(wrapper, () => expect(etatSession.etat).toBe('ERREUR'))

    expect(document.activeElement).toBe(wrapper.get('main button').element)
  })
})

describe('focus pendant la lecture de la vue ouverte', () => {
  beforeEach(async () => {
    await repartirDeconnecte()
  })

  test('ACC-10 : tant que la vue ouverte n’a pas de titre, la zone de contenu garde le focus', async () => {
    const signal = '/api/v1/signals/bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb'
    simulerInstance({ ...LECTURES, [`GET ${signal}`]: { statut: 500, corps: { code: 'ERREUR', message: 'Illisible.' } } })
    const libererSignal = retenirReponse(signal)
    const { wrapper, router } = await monterApplication('/signaux/bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb')

    await seConnecterParLeBouton(wrapper, () => expect(router.currentRoute.value.name).toBe('signal'))

    expect(wrapper.find('main h1').exists()).toBe(false)
    expect(document.activeElement).toBe(wrapper.get('main').element)

    await libererSignal()

    expect(wrapper.get('main h1').text()).toBe('Signal')
    expect(document.activeElement).toBe(wrapper.get('main').element)

    wrapper.get<HTMLElement>('main').element.blur()

    // La zone de contenu ne reste pas focalisable : un clic dans une zone inerte ne lui rend pas le focus.
    expect(wrapper.get('main').attributes('tabindex')).toBeUndefined()
  })
})
