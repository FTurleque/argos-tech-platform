// Page « ARGOS en bref » du menu « À propos » dans le portail web (APR-01) : encadré de l'état du serveur et des versions,
// puis présentation ; publique (ACC-07).
import { describe, expect, test, vi as simulation } from 'vitest'
import { appelsVers, attendre, erreurApi, monter, simulerApi, texte, type TableApi } from './support'

const IDENTITE: TableApi = {
  'GET /api/v1/system/info': { corps: { application: 'ARGOS', version: '1.2.3', apiVersion: 'v1' } },
}

describe('AProposView, portail web', () => {
  test('APR-01-S1 : connecté, version du serveur et de l’API, présentation et licence, sans client desktop', async () => {
    const appels = simulerApi(IDENTITE)
    const { wrapper } = await monter('/a-propos')

    expect(texte(wrapper, 'h1')).toBe('ARGOS en bref')
    // L'encadré de l'état précède la présentation (APR-01).
    const page = wrapper.html()
    expect(page.indexOf('data-encadre-etat')).toBeLessThan(page.indexOf('data-presentation'))
    expect(wrapper.get('[data-encadre-etat]').find('[data-etat]').exists()).toBe(true)
    expect(texte(wrapper, '[data-etat]')).toContain('Connecté')
    expect(wrapper.text()).toContain('Serveur ARGOS')
    expect(texte(wrapper, '[data-version-serveur]')).toBe('1.2.3')
    expect(texte(wrapper, '[data-version-api]')).toBe('v1')
    expect(wrapper.find('[data-version-client]').exists()).toBe(false)
    expect(texte(wrapper, '[data-presentation]')).toContain('Observer. Corréler. Comprendre. Anticiper.')
    expect(texte(wrapper, '[data-presentation]')).toContain('PolyForm Internal Use License 1.0.0')
    // ACC-07-S5 : l'identité du serveur est publique, interrogée sans jeton.
    expect(appelsVers(appels, 'GET', '/api/v1/system/info')[0].entetes.authorization).toBeUndefined()
  })
})

describe('AProposView, serveur hors ligne', () => {
  test('APR-01-S3 : hors ligne, réessayer ; présentation et guide restent lisibles', async () => {
    let panne = true
    simulerApi({
      'GET /api/v1/system/info': () =>
        panne ? erreurApi(503, 'Base indisponible.') : { corps: { application: 'ARGOS', version: '1.2.3', apiVersion: 'v1' } },
    })
    const { wrapper } = await monter('/a-propos')

    expect(texte(wrapper, '[data-etat]')).toContain('Hors ligne')
    expect(texte(wrapper, '[data-etat]')).toContain('Base indisponible.')
    // La consigne s'adresse à la personne qui utilise l'application, sans commande de développement.
    expect(wrapper.text()).not.toMatch(/docker|mvn|quarkus/i)
    expect(wrapper.find('[data-presentation]').exists()).toBe(true)
    // Le guide est une page à part, que la présentation propose d'ouvrir.
    expect(wrapper.get('[data-presentation] a').attributes('href')).toBe('/a-propos/guide')

    panne = false
    await wrapper.get('[data-action="reessayer"]').trigger('click')
    await attendre()
    expect(texte(wrapper, '[data-etat]')).toContain('Connecté')
  })

  test('affiche « Hors ligne » quand le serveur est injoignable', async () => {
    simulation.stubGlobal('fetch', async () => {
      throw new TypeError('réseau coupé')
    })
    const { wrapper } = await monter('/a-propos')

    expect(texte(wrapper, '[data-etat]')).toContain('Serveur ARGOS injoignable')
  })
})

describe('AProposView : notification de test et ouverture de l’application', () => {
  test('garde « Tester une notification »', async () => {
    simulerApi(IDENTITE)
    const { wrapper } = await monter('/a-propos')

    await wrapper.get('[data-action="notification"]').trigger('click')
    await attendre()

    expect(texte(wrapper, '[data-resultat-notification]')).toMatch(/Notification/)
  })

  test('ACC-07-S6 : l’adresse racine mène à « Ma veille »', async () => {
    simulerApi(IDENTITE)
    const { router } = await monter('/')

    expect(router.currentRoute.value.fullPath).toBe('/veille')
  })
})
