// « Ma veille » (PRF-02) et abonnements (ABO-07, ABO-08).
import { describe, expect, test, vi as simulation } from 'vitest'
import type { VueWrapper } from '@vue/test-utils'
import {
  appelsVers,
  attendre,
  erreurApi,
  monter,
  simulerApi,
  type AppelApi,
  type Repondeur,
  type ReponseSimulee,
  type TableApi,
} from './support'

const ABONNEMENT_ID = '44444444-4444-4444-8444-444444444444'
const ABONNEMENT = {
  id: ABONNEMENT_ID,
  scope: 'PERSONAL',
  ownerWorkspaceId: null,
  ownerUserId: 'moi',
  filters: [{ type: 'TECHNOLOGY', value: 'java' }],
  channel: 'EMAIL',
  frequency: 'IMMEDIATE',
  mandatory: false,
  state: 'ACTIVE',
  createdAt: '2026-11-01T00:00:00Z',
}

/** Avis de sécurité minimal de la veille (schéma `ElementVeilleProfils`), titré « Avis <nom> ». */
function avis(nom: string) {
  return {
    type: 'AVIS_SECURITE', id: `id-${nom}`, source: 'OSV', identifiant: `GHSA-${nom}`, titre: `Avis ${nom}`,
    resume: null, gravite: 'HIGH', date: '2026-11-20T00:00:00Z', dateEffet: null, lien: null, profils: ['securite'],
    rubriques: [], gardeFous: [], mentionValidation: null, projets: [], abonnements: [], mentionIa: null, mentionSource: null,
  }
}

function lectures(veille: Repondeur): TableApi {
  return {
    'GET /api/v1/me/veille': veille,
    'GET /api/v1/catalogue/profils': { corps: [] },
    'GET /api/v1/subscriptions': { corps: [ABONNEMENT] },
    'GET /api/v1/preferences': erreurApi(500, 'Préférences illisibles.'),
  }
}

/** Veille de soixante éléments : la page demandée porte l'avis « premier » ou « second ». */
function deuxPages(appel: AppelApi): ReponseSimulee {
  const page = Number(new URLSearchParams(appel.chemin.split('?')[1]).get('page') ?? '0')
  return { corps: { profilsActifs: ['securite'], items: [avis(page === 0 ? 'premier' : 'second')], page, size: 50, total: 60 } }
}

/** Bouton dont le libellé commence ainsi ; le test échoue s'il manque. */
function bouton(wrapper: VueWrapper, libelle: string) {
  const trouve = wrapper.findAll('button').find((candidat) => candidat.text().startsWith(libelle))
  if (!trouve) throw new Error(`Bouton absent : ${libelle}`)
  return trouve
}

/** Clique sur ce bouton, puis attend les réponses de l'API simulée. */
async function cliquer(wrapper: VueWrapper, libelle: string): Promise<void> {
  await bouton(wrapper, libelle).trigger('click')
  await attendre()
}

/** `fetch` sans réponse, qui n'échoue qu'à l'abandon de l'appel. */
function appelSansReponse(_adresse: string, options: RequestInit): Promise<Response> {
  return new Promise((_resoudre, rejeter) => {
    options.signal?.addEventListener('abort', () => rejeter(new DOMException('Appel annulé', 'AbortError')))
  })
}

/** Suspension acceptée de l'abonnement. */
const SUSPENSION: TableApi = {
  [`POST /api/v1/subscriptions/${ABONNEMENT_ID}/suspension`]: { corps: { ...ABONNEMENT, state: 'SUSPENDED' } },
}

describe('VeilleView', () => {
  test('affiche une veille vide et suspend un abonnement', async () => {
    const appels = simulerApi({
      ...lectures({ corps: { profilsActifs: ['securite'], items: [], page: 0, size: 50, total: 0 } }),
      ...SUSPENSION,
    })
    const { wrapper } = await monter('/veille')
    expect(wrapper.text()).toContain('Aucun élément dans votre veille')
    await cliquer(wrapper, 'Suspendre')
    expect(appelsVers(appels, 'POST', `/api/v1/subscriptions/${ABONNEMENT_ID}/suspension`)).toHaveLength(1)
  })

  test('affiche l’échec de la lecture de la veille', async () => {
    simulerApi(lectures(erreurApi(400, 'Veille indisponible.')))
    const { wrapper } = await monter('/veille')
    expect(wrapper.get('[role="alert"]').text()).toContain('Veille indisponible.')
  })
})

describe('VeilleView : retour en tête de page', () => {
  test('après un changement de page, revient en tête de « Ma veille »', async () => {
    const defilement = simulation.spyOn(Element.prototype, 'scrollIntoView')
    const appels = simulerApi({
      ...lectures(deuxPages),
      ...SUSPENSION,
    })
    const { wrapper } = await monter('/veille')
    const titre = wrapper.get('#titre-veille')

    await cliquer(wrapper, 'Suspendre')
    await cliquer(wrapper, 'Page précédente')
    expect(appelsVers(appels, 'GET', '/api/v1/me/veille')).toHaveLength(2)
    expect(defilement).not.toHaveBeenCalled()
    expect(document.activeElement).not.toBe(titre.element)

    await cliquer(wrapper, 'Page suivante')
    expect(defilement).toHaveBeenCalledExactlyOnceWith({ block: 'start' })
    expect(defilement.mock.contexts).toEqual([titre.element])
    expect(titre.attributes('tabindex')).toBe('-1')
    expect(document.activeElement).toBe(titre.element)
    wrapper.unmount()
  })

  test('l’échec de lecture d’une page ramène aussi en tête, où il est signalé', async () => {
    const defilement = simulation.spyOn(Element.prototype, 'scrollIntoView')
    simulerApi(lectures((appel) => (appel.chemin.includes('page=1') ? erreurApi(400, 'Page illisible.') : deuxPages(appel))))
    const { wrapper } = await monter('/veille')

    await cliquer(wrapper, 'Page suivante')
    expect(wrapper.get('[role="alert"]').text()).toContain('Page illisible.')
    expect(defilement).toHaveBeenCalledExactlyOnceWith({ block: 'start' })
    expect(document.activeElement).toBe(wrapper.get('#titre-veille').element)
    wrapper.unmount()
  })
})

describe('VeilleView : pagination', () => {
  test('une lecture de page abandonnée ne déplace rien', async () => {
    const defilement = simulation.spyOn(Element.prototype, 'scrollIntoView')
    simulerApi({
      ...lectures(deuxPages),
      ...SUSPENSION,
    })
    const { wrapper } = await monter('/veille')
    const apiSimulee = globalThis.fetch
    simulation.stubGlobal('fetch', (adresse: string, options: RequestInit) =>
      adresse.includes('page=1') ? appelSansReponse(adresse, options) : apiSimulee(adresse, options),
    )

    // La relecture qui suit l'action sur l'abonnement abandonne la lecture de la page 2, encore sans réponse.
    await bouton(wrapper, 'Page suivante').trigger('click')
    await cliquer(wrapper, 'Suspendre')
    expect(wrapper.get('[data-champ="position-veille"]').text()).toBe('Page 1 sur 2')
    expect(defilement).not.toHaveBeenCalled()
    expect(document.activeElement).not.toBe(wrapper.get('#titre-veille').element)
    wrapper.unmount()
  })

  test('le sommaire compte toute la veille, le même à chaque page', async () => {
    const sommaire = [{ profil: 'developpeur', identifiant: 'securite', libelle: 'Sécurité', nombre: 42 }]
    simulerApi(lectures((appel) => ({ corps: { ...(deuxPages(appel).corps as object), sommaire } })))
    const { wrapper } = await monter('/veille')
    const rubriques = () => wrapper.findAll('[data-rubrique]').map((rubrique) => rubrique.text())

    expect(rubriques()).toEqual([expect.stringMatching(/Sécurité.*42 éléments/)])
    await cliquer(wrapper, 'Page suivante')
    expect(rubriques()).toEqual([expect.stringMatching(/Sécurité.*42 éléments/)])
    wrapper.unmount()
  })

  test('PRF-09-S4 : affiche le total et passe à la page suivante', async () => {
    const appels = simulerApi(lectures(deuxPages))
    const { wrapper } = await monter('/veille')
    expect(wrapper.get('[data-champ="synthese-veille"]').text()).toBe('60 éléments dans votre veille')
    expect(wrapper.get('[data-champ="position-veille"]').text()).toBe('Page 1 sur 2')
    await cliquer(wrapper, 'Page suivante')
    expect(wrapper.get('[data-champ="position-veille"]').text()).toBe('Page 2 sur 2')
    expect(wrapper.text()).toContain('Avis second')
    const chemins = appelsVers(appels, 'GET', '/api/v1/me/veille').map((appel) => appel.chemin)
    expect(chemins).toEqual(['/api/v1/me/veille?page=0&size=50', '/api/v1/me/veille?page=1&size=50'])
  })
})
