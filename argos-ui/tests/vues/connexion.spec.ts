// Vue de connexion : invitation à se connecter, ou état d'échec de la connexion.
import { afterEach, describe, expect, test } from 'vitest'
import { MESSAGE_ADRESSE_NON_SECURISEE } from '../../src/session/gestionnaire'
import { etatSession } from '../../src/session/session'
import { monter, simulerApi } from './support'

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
