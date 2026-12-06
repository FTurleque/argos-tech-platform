// Traitement des impacts d'un signal (COR-09, COR-10, COR-12) : envoi d'une transition et lecture du détail d'un impact
// quand plusieurs gestes se croisent. Seul le dernier geste de l'utilisateur détermine ce qui s'affiche.
import type { VueWrapper } from '@vue/test-utils'
import { describe, expect, test } from 'vitest'
import {
  appelsVers,
  attendre,
  cliquer,
  erreurApi,
  monter,
  retenirReponse,
  simulerApi,
  soumettre,
  texte,
  type AppelApi,
  type TableApi,
} from './support'
import { DETAIL_SIGNAL, SIGNAL_ID } from './signal-factice'

const IMPACT_A = 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa'
const IMPACT_B = 'bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb'
const PROJET_ID = 'cccccccc-cccc-4ccc-8ccc-cccccccccccc'
const TRANSITIONS_A = `/api/v1/impacts/${IMPACT_A}/transitions`
const LIGNE_A = '[data-traitement-impacts] > ul > li:nth-child(1)'
const LIGNE_B = '[data-traitement-impacts] > ul > li:nth-child(2)'
const DETAILLER_A = `${LIGNE_A} button[aria-expanded]`
const DETAILLER_B = `${LIGNE_B} button[aria-expanded]`
const ACTION_A = `${LIGNE_A} [data-actions] button`
const ACTION_B = `${LIGNE_B} [data-actions] button`
const COMMENTAIRE_B = `${LIGNE_B} form label:nth-of-type(2) textarea`
const MESSAGE_ENVOI = 'Envoi en cours…'
const MESSAGE_CONFIRME = 'Impact confirmé.'
const MESSAGE_DETAIL_INDISPONIBLE = 'Détail de l’impact indisponible.'

function impact(id: string, projet: string, etat = 'OUVERT') {
  return {
    id,
    signalId: SIGNAL_ID,
    signalSource: 'OSV',
    signalExternalId: 'GHSA-1234',
    signalTitle: 'Injection',
    projectId: PROJET_ID,
    projectName: projet,
    componentPurl: 'pkg:npm/lodash@4.17.20',
    componentVersion: '4.17.20',
    level: 'EXACT',
    etat,
  }
}

/** Impact consulté : avec son historique et la transition que le serveur propose. */
function impactConsulte(id: string, projet: string, etat = 'OUVERT') {
  return { ...impact(id, projet, etat), historique: [], transitionsPossibles: ['CONFIRME'] }
}

/** API simulée d'un signal qui touche deux impacts ; `surcharge` remplace des réponses. */
function apiDeuxImpacts(surcharge: TableApi = {}): TableApi {
  return {
    [`GET /api/v1/signals/${SIGNAL_ID}`]: { corps: DETAIL_SIGNAL },
    [`GET /api/v1/signals/${SIGNAL_ID}/impacts`]: {
      corps: { items: [impact(IMPACT_A, 'Projet A'), impact(IMPACT_B, 'Projet B')], page: 0, size: 200, total: 2 },
    },
    [`GET /api/v1/impacts/${IMPACT_A}`]: { corps: impactConsulte(IMPACT_A, 'Projet A') },
    [`GET /api/v1/impacts/${IMPACT_B}`]: { corps: impactConsulte(IMPACT_B, 'Projet B') },
    [`POST ${TRANSITIONS_A}`]: { corps: impactConsulte(IMPACT_A, 'Projet A', 'CONFIRME') },
    ...surcharge,
  }
}

/** Signal monté avec ses deux impacts, sans aucun détail ouvert. */
async function monterSignal(surcharge: TableApi = {}): Promise<VueWrapper> {
  simulerApi(apiDeuxImpacts(surcharge))
  const { wrapper } = await monter(`/signaux/${SIGNAL_ID}`)
  return wrapper
}

/** Signal monté avec le formulaire de la transition proposée pour l'impact A ouvert. */
async function monterAvecFormulaireA(surcharge: TableApi = {}): Promise<{ appels: AppelApi[]; wrapper: VueWrapper }> {
  const appels = simulerApi(apiDeuxImpacts(surcharge))
  const { wrapper } = await monter(`/signaux/${SIGNAL_ID}`)
  await cliquer(wrapper, DETAILLER_A)
  await cliquer(wrapper, ACTION_A)
  return { appels, wrapper }
}

describe('TraitementImpacts : envoi d’une transition', () => {
  test('un second envoi pendant le premier ne part pas', async () => {
    const { appels, wrapper } = await monterAvecFormulaireA()

    const liberer = retenirReponse('/transitions')
    await soumettre(wrapper, `${LIGNE_A} form`)
    await soumettre(wrapper, `${LIGNE_A} form`)

    expect(appelsVers(appels, 'POST', TRANSITIONS_A)).toHaveLength(1)
    expect(wrapper.get(`${LIGNE_A} form button[type="submit"]`).attributes('aria-disabled')).toBe('true')
    expect(texte(wrapper, '[role="status"]')).toBe(MESSAGE_ENVOI)

    await liberer()
    expect(appelsVers(appels, 'POST', TRANSITIONS_A)).toHaveLength(1)
    expect(wrapper.find(`${LIGNE_A} form`).exists()).toBe(false)
    expect(texte(wrapper, `${LIGNE_A} [data-champ="etat"]`)).toBe('confirmé')
    expect(texte(wrapper, '[role="status"]')).toBe(MESSAGE_CONFIRME)
  })

  test('la réponse d’un envoi ne ferme pas le formulaire ouvert pour un autre impact', async () => {
    const { wrapper } = await monterAvecFormulaireA()
    const liberer = retenirReponse('/transitions')
    await soumettre(wrapper, `${LIGNE_A} form`)

    await cliquer(wrapper, DETAILLER_B)
    await cliquer(wrapper, ACTION_B)
    await wrapper.get(COMMENTAIRE_B).setValue('saisie en cours')
    await liberer()

    expect(texte(wrapper, `${LIGNE_A} [data-champ="etat"]`)).toBe('confirmé')
    expect(wrapper.find(`${LIGNE_B} form`).exists()).toBe(true)
    expect((wrapper.get(COMMENTAIRE_B).element as HTMLTextAreaElement).value).toBe('saisie en cours')
  })

  test('un refus du serveur laisse le formulaire ouvert et permet un nouvel envoi', async () => {
    const refus = { [`POST ${TRANSITIONS_A}`]: erreurApi(409, 'Transition refusée par le serveur.') }
    const { appels, wrapper } = await monterAvecFormulaireA(refus)

    await soumettre(wrapper, `${LIGNE_A} form`)
    expect(texte(wrapper, '[role="status"]')).toBe('Transition refusée par le serveur.')
    expect(wrapper.find(`${LIGNE_A} form`).exists()).toBe(true)

    await soumettre(wrapper, `${LIGNE_A} form`)
    expect(appelsVers(appels, 'POST', TRANSITIONS_A)).toHaveLength(2)
  })
})

describe('TraitementImpacts : détail d’un impact', () => {
  test('le détail qui arrive après celui d’un autre impact ne l’écarte pas', async () => {
    const wrapper = await monterSignal()
    const libererA = retenirReponse(`/api/v1/impacts/${IMPACT_A}`)
    await cliquer(wrapper, DETAILLER_A)
    await cliquer(wrapper, DETAILLER_B)
    expect(wrapper.find(`${LIGNE_B} [data-detail-impact]`).exists()).toBe(true)

    await libererA()

    expect(wrapper.find(`${LIGNE_B} [data-detail-impact]`).exists()).toBe(true)
    expect(wrapper.get(DETAILLER_B).attributes('aria-expanded')).toBe('true')
    expect(wrapper.find(`${LIGNE_A} [data-detail-impact]`).exists()).toBe(false)
    expect(wrapper.get(DETAILLER_A).attributes('aria-expanded')).toBe('false')
  })

  test('l’échec du détail d’un impact dépassé n’annonce rien', async () => {
    const wrapper = await monterSignal({ [`GET /api/v1/impacts/${IMPACT_A}`]: erreurApi(503, 'Base indisponible.') })
    const libererA = retenirReponse(`/api/v1/impacts/${IMPACT_A}`)
    await cliquer(wrapper, DETAILLER_A)
    await cliquer(wrapper, DETAILLER_B)

    await libererA()

    expect(wrapper.find('[role="status"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain(MESSAGE_DETAIL_INDISPONIBLE)
    expect(wrapper.find(`${LIGNE_B} [data-detail-impact]`).exists()).toBe(true)
  })

  test('l’échec du détail de l’impact demandé en dernier est annoncé', async () => {
    const wrapper = await monterSignal({ [`GET /api/v1/impacts/${IMPACT_B}`]: erreurApi(503, 'Base indisponible.') })

    await cliquer(wrapper, DETAILLER_B)

    expect(texte(wrapper, '[role="status"]')).toBe(MESSAGE_DETAIL_INDISPONIBLE)
    expect(wrapper.find(`${LIGNE_B} [data-detail-impact]`).exists()).toBe(false)
  })

  test('masquer un détail pendant la lecture d’un autre empêche celui-ci de s’ouvrir', async () => {
    const wrapper = await monterSignal()
    await cliquer(wrapper, DETAILLER_B)
    const libererA = retenirReponse(`/api/v1/impacts/${IMPACT_A}`)
    await cliquer(wrapper, DETAILLER_A)
    await cliquer(wrapper, DETAILLER_B)
    expect(wrapper.find('[data-detail-impact]').exists()).toBe(false)

    await libererA()
    await attendre()

    expect(wrapper.find('[data-detail-impact]').exists()).toBe(false)
  })
})
