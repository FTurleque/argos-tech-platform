// Vue « Abonnements » (ABO-13) : liste, état et actions (ABO-07, ABO-08), liste vide et lecture en échec.
import { describe, expect, test } from 'vitest'
import { appelsVers, attendre, erreurApi, monter, simulerApi, texte, textes, type TableApi } from './support'
import type { VueWrapper } from '@vue/test-utils'

const ACTIF_ID = '44444444-4444-4444-8444-444444444444'
const SUSPENDU_ID = '55555555-5555-4555-8555-555555555555'

function abonnement(id: string, technologie: string, state: string) {
  return {
    id,
    scope: 'PERSONAL',
    ownerWorkspaceId: null,
    ownerUserId: 'moi',
    filters: [{ type: 'TECHNOLOGY', value: technologie }],
    channel: 'EMAIL',
    frequency: 'IMMEDIATE',
    mandatory: false,
    state,
    createdAt: '2026-11-01T00:00:00Z',
  }
}

const ACTIF = abonnement(ACTIF_ID, 'java', 'ACTIVE')
const SUSPENDU = abonnement(SUSPENDU_ID, 'rust', 'SUSPENDED')

function repondreAvecAbonnements(corps: unknown[]): TableApi {
  return { 'GET /api/v1/subscriptions': { corps } }
}

/** Bouton portant exactement ce libellé ; le test échoue s'il manque. */
async function cliquer(wrapper: VueWrapper, libelle: string): Promise<void> {
  const trouve = wrapper.findAll('button').find((candidat) => candidat.text() === libelle)
  if (!trouve) throw new Error(`Bouton absent : ${libelle}`)
  await trouve.trigger('click')
  await attendre()
}

describe('AbonnementsView : liste et lecture', () => {
  test('ABO-13-S1 : liste chaque abonnement avec son état et ses actions', async () => {
    simulerApi(repondreAvecAbonnements([ACTIF, SUSPENDU]))
    const { wrapper } = await monter('/abonnements')

    expect(texte(wrapper, 'h1')).toBe('Mes abonnements')
    const lignes = textes(wrapper, '.abonnement')
    expect(lignes).toHaveLength(2)
    expect(lignes[0]).toMatch(/java.*Actif.*Suspendre.*Supprimer/)
    expect(lignes[1]).toMatch(/rust.*Suspendu.*Réactiver.*Supprimer/)
  })

  test('ABO-13-S3 : sans abonnement, la page le dit', async () => {
    simulerApi(repondreAvecAbonnements([]))
    const { wrapper } = await monter('/abonnements')

    expect(texte(wrapper, '[data-aucun-abonnement]')).toBe('Vous n’avez aucun abonnement.')
  })

  test('ABO-13-S4 : une lecture refusée s’affiche avec « Réessayer », sans annoncer une liste vide', async () => {
    let refus = true
    simulerApi({
      'GET /api/v1/subscriptions': () => (refus ? erreurApi(429, 'Trop de demandes.') : { corps: [ACTIF] }),
    })
    const { wrapper } = await monter('/abonnements')

    expect(texte(wrapper, '[role="alert"]')).toContain('Trop de demandes')
    expect(wrapper.find('[data-aucun-abonnement]').exists()).toBe(false)

    refus = false
    await cliquer(wrapper, 'Réessayer')
    expect(wrapper.findAll('.abonnement')).toHaveLength(1)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  test.each([403, 404])('ABO-13-S4 : une lecture refusée (%i) ne vise aucun abonnement', async (statut) => {
    simulerApi({ 'GET /api/v1/subscriptions': erreurApi(statut, 'Refusé.') })
    const { wrapper } = await monter('/abonnements')

    expect(texte(wrapper, '[role="alert"]')).toContain(`Lecture de vos abonnements impossible : le serveur a répondu ${statut}.`)
  })
})

describe('AbonnementsView : actions sur un abonnement', () => {
  test('suspend un abonnement et annonce son nouvel état', async () => {
    const appels = simulerApi({
      ...repondreAvecAbonnements([ACTIF]),
      [`POST /api/v1/subscriptions/${ACTIF_ID}/suspension`]: { corps: { ...ACTIF, state: 'SUSPENDED' } },
    })
    const { wrapper } = await monter('/abonnements')

    await cliquer(wrapper, 'Suspendre')

    expect(appelsVers(appels, 'POST', `/api/v1/subscriptions/${ACTIF_ID}/suspension`)).toHaveLength(1)
    expect(texte(wrapper, '.etat')).toBe('Suspendu')
    expect(texte(wrapper, '[data-annonce]')).toContain('suspendu')
  })

  test('ABO-13-S2 : la suppression se confirme dans la page, puis s’annonce', async () => {
    const appels = simulerApi({ ...repondreAvecAbonnements([ACTIF]), [`DELETE /api/v1/subscriptions/${ACTIF_ID}`]: { statut: 204 } })
    const { wrapper } = await monter('/abonnements')

    await cliquer(wrapper, 'Supprimer')
    expect(appelsVers(appels, 'DELETE', `/api/v1/subscriptions/${ACTIF_ID}`)).toHaveLength(0)
    expect(texte(wrapper, 'fieldset legend')).toBe('Confirmer la suppression')
    await cliquer(wrapper, 'Confirmer la suppression')

    expect(appelsVers(appels, 'DELETE', `/api/v1/subscriptions/${ACTIF_ID}`)).toHaveLength(1)
    expect(wrapper.find('.abonnement').exists()).toBe(false)
    expect(texte(wrapper, '[data-annonce]')).toContain('supprimé')
    expect(texte(wrapper, '[data-aucun-abonnement]')).toBe('Vous n’avez aucun abonnement.')
  })

})

describe('AbonnementsView : action refusée', () => {
  test('affiche le refus d’une action sans changer la liste', async () => {
    simulerApi({
      ...repondreAvecAbonnements([ACTIF]),
      [`POST /api/v1/subscriptions/${ACTIF_ID}/suspension`]: erreurApi(403, 'Refusé.'),
    })
    const { wrapper } = await monter('/abonnements')

    await cliquer(wrapper, 'Suspendre')

    expect(texte(wrapper, '[role="alert"]')).toContain('Accès refusé')
    expect(texte(wrapper, '.etat')).toBe('Actif')
  })

  test('un abonnement disparu du serveur fait relire la liste, message conservé', async () => {
    let lectures = 0
    simulerApi({
      'GET /api/v1/subscriptions': () => ({ corps: lectures++ === 0 ? [ACTIF] : [] }),
      [`POST /api/v1/subscriptions/${ACTIF_ID}/suspension`]: erreurApi(404, 'Introuvable.'),
    })
    const { wrapper } = await monter('/abonnements')

    await cliquer(wrapper, 'Suspendre')

    expect(texte(wrapper, '[role="alert"]')).toContain('n’existe plus')
    expect(wrapper.find('.abonnement').exists()).toBe(false)
  })
})
