// Vue « Mes abonnements » (ABO-13) : liste, état et actions (ABO-07, ABO-08), liste vide et lecture en échec.
import { describe, expect, test, vi as simulation } from 'vitest'
import { appelsVers, attendre, erreurApi, monter, retenirReponse, simulerApi, texte, textes, type TableApi } from './support'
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

describe('AbonnementsView : sujets retirés', () => {
  const SUJET_RETIRE_ID = '66666666-6666-4666-8666-666666666666'
  const SUJET_RETIRE = {
    ...abonnement(SUJET_RETIRE_ID, 'kotlin', 'ACTIVE'),
    filters: [{ type: 'SUJET', value: 'kotlin' }],
    sujetsRetires: ['kotlin'],
  }
  const SUJET_PRESENT = {
    ...abonnement('77777777-7777-4777-8777-777777777777', 'quarkus', 'ACTIVE'),
    filters: [{ type: 'SUJET', value: 'quarkus' }],
    sujetsRetires: [],
  }

  test('SUJ-08-S1 : un abonnement à un sujet retiré est listé comme portant sur un sujet retiré, avec ses actions', async () => {
    simulerApi(repondreAvecAbonnements([SUJET_RETIRE, SUJET_PRESENT, ACTIF]))
    const { wrapper } = await monter('/abonnements')

    const lignes = wrapper.findAll('.abonnement')
    expect(lignes).toHaveLength(3)
    const signalement = lignes[0].get('[data-sujets-retires]')
    expect(signalement.text()).toBe(
      'Sujet retiré du catalogue : kotlin. L’abonnement est conservé, mais ce sujet ne retient plus aucun élément.',
    )
    expect(lignes[0].text()).toContain('sujet : kotlin')
    expect(lignes[0].findAll('button').map((bouton) => bouton.text())).toEqual(['Suspendre', 'Supprimer'])
    expect(lignes[1].find('[data-sujets-retires]').exists()).toBe(false)
    expect(lignes[2].find('[data-sujets-retires]').exists()).toBe(false)
  })

  test('SUJ-08-S1 : le signalement est du texte, lu avec l’abonnement, et suit le focus de la ligne', async () => {
    simulerApi(repondreAvecAbonnements([SUJET_RETIRE]))
    const { wrapper } = await monter('/abonnements')
    const ligne = wrapper.get('.abonnement')
    const signalement = ligne.get('[data-sujets-retires]')

    expect(signalement.element.parentElement).toBe(ligne.element)
    expect(signalement.attributes('tabindex')).toBeUndefined()
    expect(signalement.attributes('aria-hidden')).toBeUndefined()
  })

  test('un serveur antérieur, sans le champ, n’affiche aucun signalement', async () => {
    simulerApi(repondreAvecAbonnements([ACTIF]))
    const { wrapper } = await monter('/abonnements')

    expect(wrapper.find('[data-sujets-retires]').exists()).toBe(false)
  })
})

const RATTACHE = { ...ACTIF, profil: 'developpeur' }
const ADRESSE_ABONNEMENT = `/api/v1/subscriptions/${ACTIF_ID}`
const CATALOGUE = ['developpeur', 'culture', 'emploi'].map((identifiant) => ({
  identifiant, libelle: identifiant.toUpperCase(), description: '', version: '1', rubriques: [], gardeFous: [],
}))

function compteAvecProfils(corps: unknown[], profilsActifs: string[], complement: TableApi = {}): TableApi {
  return {
    ...repondreAvecAbonnements(corps),
    'GET /api/v1/catalogue/profils': { corps: CATALOGUE },
    'GET /api/v1/preferences': {
      corps: {
        miseEnPage: 'classique', miseEnPageChoisie: null, miseEnPageIndisponible: false, message: null, profilsActifs,
        profilsParDefaut: false, profilsIndisponibles: [], profilAffiche: profilsActifs[0],
      },
    },
    ...complement,
  }
}

describe('AbonnementsView : profil d’un abonnement (ABO-14)', () => {
  test('ABO-14-S2 : rattacher un abonnement à un autre profil actif l’enregistre et l’annonce', async () => {
    const appels = simulerApi(
      compteAvecProfils([RATTACHE], ['culture', 'developpeur'], {
        [`PATCH ${ADRESSE_ABONNEMENT}`]: { corps: { ...RATTACHE, profil: 'culture' } },
      }),
    )
    const { wrapper } = await monter('/abonnements')
    const choixProfil = wrapper.get('.abonnement select')
    expect(textes(wrapper, '.abonnement option')).toEqual(['DEVELOPPEUR', 'CULTURE'])
    expect(texte(wrapper, '.abonnement label > span')).toMatch(/^Profil de Abonnement personnel — .*java/)

    await choixProfil.setValue('culture')
    await attendre()
    expect(appelsVers(appels, 'PATCH', ADRESSE_ABONNEMENT).map((appel) => appel.corps)).toEqual([{ profil: 'culture' }])
    expect((choixProfil.element as HTMLSelectElement).value).toBe('culture')
    expect(texte(wrapper, '[data-annonce]')).toContain('profil CULTURE')
  })

  test('la réponse tardive d’une autre ligne ne rétablit pas l’ancien profil', async () => {
    const autre = { ...SUSPENDU, profil: 'developpeur' }
    simulerApi(
      compteAvecProfils([RATTACHE, autre], ['culture', 'developpeur'], {
        [`PATCH /api/v1/subscriptions/${autre.id}`]: { corps: { ...autre, profil: 'culture' } },
        [`POST ${ADRESSE_ABONNEMENT}/suspension`]: { corps: { ...RATTACHE, state: 'SUSPENDED' } },
      }),
    )
    const { wrapper } = await monter('/abonnements')
    const liberer = retenirReponse('/suspension')
    await cliquer(wrapper, 'Suspendre')

    const choixProfil = wrapper.get(`[data-abonnement="${autre.id}"] select`)
    await choixProfil.setValue('culture')
    await attendre()
    await liberer()
    expect((choixProfil.element as HTMLSelectElement).value).toBe('culture')
    expect(wrapper.find(`[data-abonnement="${ACTIF_ID}"] [data-action="REACTIVER"]`).exists()).toBe(true)
  })
})

describe('AbonnementsView : changement de profil non abouti (ABO-14)', () => {
  test('un changement refusé garde le profil enregistré', async () => {
    simulerApi(compteAvecProfils([RATTACHE], ['culture', 'developpeur'], { [`PATCH ${ADRESSE_ABONNEMENT}`]: erreurApi(403, 'Refusé.') }))
    const { wrapper } = await monter('/abonnements')
    const choixProfil = wrapper.get('.abonnement select')

    await choixProfil.setValue('culture')
    await attendre()
    expect(texte(wrapper, '[role="alert"]')).toContain('Accès refusé')
    expect((choixProfil.element as HTMLSelectElement).value).toBe('developpeur')
  })

  test('un abonnement disparu du serveur fait relire la liste et mène le focus au titre', async () => {
    let lectures = 0
    simulerApi({
      ...compteAvecProfils([], ['culture', 'developpeur'], { [`PATCH ${ADRESSE_ABONNEMENT}`]: erreurApi(404, 'Introuvable.') }),
      'GET /api/v1/subscriptions': () => ({ corps: lectures++ === 0 ? [RATTACHE] : [] }),
    })
    const { wrapper } = await monter('/abonnements')
    const choixProfil = wrapper.get('.abonnement select')
    ;(choixProfil.element as HTMLSelectElement).focus()

    await choixProfil.setValue('culture')
    await attendre()
    expect(wrapper.find('.abonnement').exists()).toBe(false)
    expect(document.activeElement).toBe(wrapper.get('h1').element)
  })
})

describe('AbonnementsView : profil inactif ou inconnu (ABO-14)', () => {
  test('ABO-14 : un abonnement dont le profil est inactif est listé comme masqué, et peut changer de profil', async () => {
    simulerApi(compteAvecProfils([{ ...RATTACHE, profil: 'emploi' }, { ...SUSPENDU, profil: 'culture' }], ['culture']))
    const { wrapper } = await monter('/abonnements')
    const lignes = wrapper.findAll('.abonnement')

    expect(lignes[0].get('[data-profil-inactif]').text()).toContain('Masqué : le profil « EMPLOI » n’est pas actif.')
    expect(lignes[0].get('[data-profil-inactif]').text()).toContain('sans alerte ni résumé')
    expect(lignes[0].findAll('option').map((option) => option.text())).toEqual(['CULTURE', 'EMPLOI'])
    expect(lignes[1].find('[data-profil-inactif]').exists()).toBe(false)
  })

  test('sans profil (abonnement d’équipe, serveur antérieur) ni préférences lues, aucun choix n’est proposé', async () => {
    simulerApi(compteAvecProfils([ACTIF, { ...SUSPENDU, scope: 'TEAM', profil: null }], ['culture']))
    const premiere = await monter('/abonnements')
    expect(premiere.wrapper.find('select').exists()).toBe(false)
    expect(premiere.wrapper.find('[data-profil-inactif]').exists()).toBe(false)

    simulerApi(compteAvecProfils([RATTACHE], [], { 'GET /api/v1/preferences': erreurApi(500, 'Illisible.') }))
    const seconde = await monter('/abonnements')
    expect(seconde.wrapper.findAll('.abonnement')).toHaveLength(1)
    expect(seconde.wrapper.find('select').exists()).toBe(false)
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

/** Active un bouton comme au clavier : il a le focus au moment du clic. */
async function actionner(wrapper: VueWrapper, libelle: string, rang = 0): Promise<void> {
  const trouve = wrapper.findAll('button').filter((candidat) => candidat.text() === libelle)[rang]
  if (!trouve) throw new Error(`Bouton absent : ${libelle}`)
  ;(trouve.element as HTMLElement).focus()
  await trouve.trigger('click')
  await attendre()
}

/** Libellé et ligne de l'élément qui a le focus. */
function focus(): { texte: string; ligne: string } {
  const actif = document.activeElement
  return { texte: actif?.textContent?.trim() ?? '', ligne: actif?.closest('.abonnement')?.querySelector('.nom')?.textContent ?? '' }
}

function apiDeuxAbonnements(): TableApi {
  return {
    ...repondreAvecAbonnements([ACTIF, SUSPENDU]),
    [`POST /api/v1/subscriptions/${ACTIF_ID}/suspension`]: { corps: { ...ACTIF, state: 'SUSPENDED' } },
    [`POST /api/v1/subscriptions/${SUSPENDU_ID}/reactivation`]: { corps: { ...SUSPENDU, state: 'ACTIVE' } },
    [`DELETE /api/v1/subscriptions/${ACTIF_ID}`]: { statut: 204 },
    [`DELETE /api/v1/subscriptions/${SUSPENDU_ID}`]: { statut: 204 },
  }
}

describe('AbonnementsView : suppression en cours', () => {
  test('ABO-13-S2 : « Annuler » est inactif tant que la suppression n’a pas abouti', async () => {
    simulerApi(apiDeuxAbonnements())
    const liberer = retenirReponse(`/subscriptions/${ACTIF_ID}`)
    const { wrapper } = await monter('/abonnements')
    await cliquer(wrapper, 'Supprimer')
    await cliquer(wrapper, 'Confirmer la suppression')

    const annuler = wrapper.findAll('button').find((candidat) => candidat.text() === 'Annuler')
    expect(annuler?.attributes('disabled')).toBeDefined()
    await liberer()
    expect(wrapper.findAll('.abonnement')).toHaveLength(1)
  })
})

describe('AbonnementsView : focus après une action', () => {
  test('suspendre puis réactiver laisse le focus sur l’action inverse du même abonnement', async () => {
    simulerApi({
      ...apiDeuxAbonnements(),
      [`POST /api/v1/subscriptions/${ACTIF_ID}/reactivation`]: { corps: ACTIF },
    })
    const { wrapper } = await monter('/abonnements')

    await actionner(wrapper, 'Suspendre')
    expect(focus()).toEqual({ texte: 'Réactiver', ligne: expect.stringContaining('java') })

    await actionner(wrapper, 'Réactiver')
    expect(focus()).toEqual({ texte: 'Suspendre', ligne: expect.stringContaining('java') })
  })

  test('demander la suppression mène à « Annuler », qui ramène à « Supprimer »', async () => {
    simulerApi(apiDeuxAbonnements())
    const { wrapper } = await monter('/abonnements')

    await actionner(wrapper, 'Supprimer', 1)
    expect(focus()).toEqual({ texte: 'Annuler', ligne: expect.stringContaining('rust') })
    // La question posée est lue avec le bouton qui reçoit le focus.
    const question = document.getElementById(document.activeElement?.getAttribute('aria-describedby') ?? '')
    expect(question?.textContent).toContain('rust')

    await actionner(wrapper, 'Annuler')
    expect(focus()).toEqual({ texte: 'Supprimer', ligne: expect.stringContaining('rust') })
  })
})

describe('AbonnementsView : focus après une suppression', () => {
  test('supprimer mène à l’abonnement qui prend la place, puis au titre quand la liste est vide', async () => {
    simulerApi(apiDeuxAbonnements())
    const { wrapper } = await monter('/abonnements')

    await actionner(wrapper, 'Supprimer')
    await actionner(wrapper, 'Confirmer la suppression')
    expect(focus()).toEqual({ texte: 'Réactiver', ligne: expect.stringContaining('rust') })

    await actionner(wrapper, 'Supprimer')
    await actionner(wrapper, 'Confirmer la suppression')
    expect(document.activeElement).toBe(wrapper.get('h1').element)
  })

  test('supprimer le dernier de la liste mène à celui qui le précède', async () => {
    simulerApi(apiDeuxAbonnements())
    const { wrapper } = await monter('/abonnements')

    await actionner(wrapper, 'Supprimer', 1)
    await actionner(wrapper, 'Confirmer la suppression')

    expect(focus()).toEqual({ texte: 'Suspendre', ligne: expect.stringContaining('java') })
  })
})

describe('AbonnementsView : focus après une action refusée', () => {
  test('le focus revient au bouton actionné', async () => {
    simulerApi({
      ...repondreAvecAbonnements([ACTIF]),
      [`POST /api/v1/subscriptions/${ACTIF_ID}/suspension`]: erreurApi(403, 'Refusé.'),
      [`DELETE /api/v1/subscriptions/${ACTIF_ID}`]: erreurApi(403, 'Refusé.'),
    })
    const { wrapper } = await monter('/abonnements')

    await actionner(wrapper, 'Suspendre')
    expect(focus().texte).toBe('Suspendre')

    await actionner(wrapper, 'Supprimer')
    await actionner(wrapper, 'Confirmer la suppression')
    expect(focus().texte).toBe('Supprimer')
  })

  test('un abonnement disparu du serveur laisse le focus au titre', async () => {
    let lectures = 0
    simulerApi({
      'GET /api/v1/subscriptions': () => ({ corps: lectures++ === 0 ? [ACTIF] : [] }),
      [`POST /api/v1/subscriptions/${ACTIF_ID}/suspension`]: erreurApi(404, 'Introuvable.'),
    })
    const { wrapper } = await monter('/abonnements')

    await actionner(wrapper, 'Suspendre')

    expect(document.activeElement).toBe(wrapper.get('h1').element)
  })

  test('le focus déplacé ailleurs pendant l’action n’est pas repris', async () => {
    simulerApi(apiDeuxAbonnements())
    const liberer = retenirReponse(`${ACTIF_ID}/suspension`)
    const { wrapper } = await monter('/abonnements')
    await actionner(wrapper, 'Suspendre')
    const ailleurs = document.body.appendChild(document.createElement('button'))
    ailleurs.focus()

    await liberer()

    expect(document.activeElement).toBe(ailleurs)
    ailleurs.remove()
  })
})

describe('AbonnementsView : vue quittée avant l’issue d’une action', () => {
  // `onUnmounted` annule le signal des lectures : la relecture demandée ensuite ne part pas.
  test('un abonnement disparu du serveur ne fait pas relire la liste', async () => {
    const appels = simulerApi({
      ...repondreAvecAbonnements([ACTIF]),
      [`POST /api/v1/subscriptions/${ACTIF_ID}/suspension`]: erreurApi(404, 'Introuvable.'),
    })
    const { wrapper, router } = await monter('/abonnements')
    const liberer = retenirReponse('/suspension')
    const envois = simulation.spyOn(globalThis, 'fetch')
    await cliquer(wrapper, 'Suspendre')
    await router.push('/a-propos')
    await attendre()

    await liberer()

    const relectures = envois.mock.calls.filter(([adresse]) => String(adresse).endsWith('/api/v1/subscriptions'))
    expect(relectures.map(([, demande]) => demande?.signal?.aborted)).toEqual([true])
    expect(appelsVers(appels, 'GET', '/api/v1/subscriptions')).toHaveLength(1)
  })
})
