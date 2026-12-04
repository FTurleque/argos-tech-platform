// Vue « État du serveur » : identité du serveur, ou serveur hors ligne.
import { describe, expect, test, vi as simulation } from 'vitest'
import { erreurApi, monter, simulerApi } from './support'

describe('StatusView', () => {
  test('affiche l’identité du serveur', async () => {
    simulerApi({ 'GET /api/v1/system/info': { corps: { application: 'ARGOS', version: '1.2.3', apiVersion: 'v1' } } })
    const { wrapper } = await monter('/')
    expect(wrapper.text()).toContain('Connecté')
    expect(wrapper.text()).toContain('ARGOS · version 1.2.3 · API v1')
  })

  test('dit ce que la page vérifie, sans annoncer d’écran à venir', async () => {
    simulerApi({ 'GET /api/v1/system/info': { corps: { application: 'ARGOS', version: '1.2.3', apiVersion: 'v1' } } })
    const { wrapper } = await monter('/')
    expect(wrapper.text()).toContain('Cette page vérifie que le client navigateur joint le serveur ARGOS par son API REST')
    expect(wrapper.text()).not.toMatch(/POC|arriveront/)
  })

  test('affiche « Hors ligne » et le message du serveur en cas d’erreur', async () => {
    simulerApi({ 'GET /api/v1/system/info': erreurApi(503, 'Base indisponible.') })
    const { wrapper } = await monter('/')
    expect(wrapper.text()).toContain('Hors ligne')
    expect(wrapper.text()).toContain('Base indisponible.')
    // La page nomme ce qu'elle vérifie sans en affirmer le succès.
    expect(wrapper.text()).toContain('Cette page vérifie que le client navigateur joint le serveur ARGOS')
  })

  test('affiche « Hors ligne » quand le serveur est injoignable', async () => {
    simulation.stubGlobal('fetch', async () => {
      throw new TypeError('réseau coupé')
    })
    const { wrapper } = await monter('/')
    expect(wrapper.text()).toContain('Serveur ARGOS injoignable')
  })
})
