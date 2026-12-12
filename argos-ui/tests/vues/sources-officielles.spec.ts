// Écran « Sources officielles » (COL-18) : état des sources d'avis, relance, avis écartés et événements, Journal officiel et
// rejeu d'un jour, refus sans aucune donnée pour un compte sans ce droit.
import { afterEach, describe, expect, test } from 'vitest'
import { appelsVers, attendre, cliquer, erreurApi, monter, retenirReponse, simulerApi, soumettre, texte, textes, type TableApi } from './support'

const ADRESSE = '/exploitation/sources'
const SOURCES = '/api/v1/ops/sources'
const ETAT_JOURNAL = '/api/v1/reglementaire/collecte'
const REJEU = '/api/v1/reglementaire/collectes'

const OSV = {
  sourceId: 'OSV',
  label: 'OSV, base d’avis',
  state: 'DEGRADED',
  consecutiveFailures: 3,
  lastSuccessAt: '2026-12-10T08:00:00Z',
  lastFailureAt: '2026-12-12T08:00:00Z',
  lastError: '<b>HTTP 503</b>',
  cursor: null,
}
const JOURNAL = {
  source: 'JORF',
  libelle: 'Journal officiel',
  etat: 'DEGRADE',
  echecsConsecutifs: 5,
  dernierSucces: '2026-12-09T06:30:00Z',
  dernierEchec: '2026-12-12T06:30:00Z',
  derniereErreur: 'Archive illisible',
  dernierJourCollecte: '2026-12-09',
  joursEnEchec: ['2026-12-11'],
  joursAbandonnes: ['2026-12-10'],
  mentionSource: 'Source : DILA, Licence Ouverte.',
}
const RAPPORT = {
  joursCollectes: ['2026-12-10'],
  jourEnEchec: null,
  erreur: null,
  textesNouveaux: 2,
  textesDejaConnus: 0,
  fichiersRefuses: 0,
  fichesPreparees: 1,
  etatSource: 'NOMINAL',
  joursAbandonnes: [],
  archivesEcartees: [],
}
const page = (items: unknown[], total = items.length, numero = 0) => ({ items, page: numero, size: 20, total })

function lectures(): TableApi {
  return { [`GET ${SOURCES}`]: { corps: [OSV] }, [`GET ${ETAT_JOURNAL}`]: { corps: JOURNAL } }
}

afterEach(() => document.body.replaceChildren())

describe('sources d’avis', () => {
  test('COL-18-S1 : une source dégradée est dite par un texte, avec sa dernière réussite et sa dernière erreur', async () => {
    simulerApi(lectures())
    const { wrapper } = await monter(ADRESSE)
    expect(texte(wrapper, '[data-source="OSV"] [data-champ="etat"]')).toBe('Dégradée : 3 échecs de suite')
    expect(texte(wrapper, '[data-source="OSV"] [data-champ="reussite"]')).toContain('10/12/2026')
    // Message de la source : donnée externe, jamais interprétée.
    expect(texte(wrapper, '[data-source="OSV"] [data-champ="erreur"]')).toBe('<b>HTTP 503</b>')
  })

  test('COL-18-S2 : la relance annonce le démarrage, sans double envoi', async () => {
    const appels = simulerApi({ ...lectures(), [`POST ${SOURCES}/OSV/synchronizations`]: { statut: 202, corps: {} } })
    const { wrapper } = await monter(ADRESSE)
    const liberer = retenirReponse('/synchronizations')
    await wrapper.get('[data-action="relancer"]').trigger('click')
    await wrapper.get('[data-action="relancer"]').trigger('click')
    await liberer()
    expect(appelsVers(appels, 'POST', `${SOURCES}/OSV/synchronizations`)).toHaveLength(1)
    expect(texte(wrapper, '[data-annonce-relance]')).toContain('Synchronisation démarrée')
  })

  test('COL-18-S3 : une synchronisation en cours est dite, sans annonce de démarrage', async () => {
    const message = 'Une synchronisation de la source est déjà en cours.'
    simulerApi({ ...lectures(), [`POST ${SOURCES}/OSV/synchronizations`]: erreurApi(409, message, 'SYNCHRONISATION_EN_COURS') })
    const { wrapper } = await monter(ADRESSE)
    await cliquer(wrapper, '[data-action="relancer"]')
    expect(texte(wrapper, '[data-erreur="relance"]')).toBe(message)
    expect(texte(wrapper, '[data-annonce-relance]')).toBe('')
  })

  test('les avis écartés se lisent à l’ouverture, par pages ; les événements en clair', async () => {
    const avis = (externalId: string) => ({ id: externalId, externalId, reason: 'Version illisible', receivedAt: '2026-12-12T08:00:00Z' })
    const appels = simulerApi({
      ...lectures(),
      [`GET ${SOURCES}/OSV/rejected?page=0&size=20`]: { corps: page([avis('GHSA-1')], 21) },
      [`GET ${SOURCES}/OSV/rejected?page=1&size=20`]: { corps: page([avis('GHSA-21')], 21, 1) },
      [`GET ${SOURCES}/OSV/events`]: { corps: page([{ kind: 'SOURCE_DEGRADED', detail: null, occurredAt: '2026-12-12T08:00:00Z' }]) },
    })
    const { wrapper } = await monter(ADRESSE)
    expect(appelsVers(appels, 'GET', `${SOURCES}/OSV/rejected`)).toEqual([])
    const bouton = wrapper.get('[data-ouvrir="ecartes"]')
    expect(bouton.attributes('aria-expanded')).toBe('false')

    await cliquer(wrapper, '[data-ouvrir="ecartes"]')
    expect(bouton.attributes('aria-expanded')).toBe('true')
    await cliquer(wrapper, '[data-liste-pliee="ecartes"] [data-page="suivante"]')
    expect(textes(wrapper, '[data-liste-pliee="ecartes"] li strong')).toEqual(['GHSA-21'])

    await cliquer(wrapper, '[data-ouvrir="evenements"]')
    expect(textes(wrapper, '[data-liste-pliee="evenements"] li strong')).toEqual(['Source dégradée'])
  })
})

describe('Journal officiel', () => {
  test('COL-18-S4 : un jour abandonné rejoué donne le bilan et l’état à jour, et le titre reçoit le focus', async () => {
    let lecture = 0
    const appels = simulerApi({
      ...lectures(),
      [`GET ${ETAT_JOURNAL}`]: () => ({
        corps: (lecture += 1) === 1 ? JOURNAL : { ...JOURNAL, etat: 'NOMINAL', echecsConsecutifs: 0, joursAbandonnes: [] },
      }),
      [`POST ${REJEU}`]: { corps: RAPPORT },
    })
    const { wrapper } = await monter(ADRESSE)
    expect(textes(wrapper, '[data-liste="jours-manquants"] .nom')).toEqual(['10/12/2026, abandonné', '11/12/2026, en échec'])
    const bouton = wrapper.get<HTMLButtonElement>('[data-jour="2026-12-10"] button')
    bouton.element.focus()
    await bouton.trigger('click')
    await attendre()

    expect(appelsVers(appels, 'POST', REJEU)[0].corps).toEqual({ jour: '2026-12-10' })
    expect(texte(wrapper, '[data-annonce-rejeu]')).toContain('collecté : 2 textes nouveaux')
    expect(texte(wrapper, '[data-champ="etat-journal"]')).toBe('En ordre')
    expect(wrapper.find('[data-jour="2026-12-10"]').exists()).toBe(false)
    expect(document.activeElement).toBe(wrapper.get('#titre-journal-officiel').element)
    expect(wrapper.get('#titre-journal-officiel').attributes('tabindex')).toBe('-1')
  })

  test('sans jour choisi, rien n’est envoyé ; un jour refusé par le serveur garde la saisie', async () => {
    const refus = 'Le jour rejoué est compris dans l’année écoulée.'
    const appels = simulerApi({ ...lectures(), [`POST ${REJEU}`]: erreurApi(400, refus, 'DONNEE_INVALIDE') })
    const { wrapper } = await monter(ADRESSE)
    await soumettre(wrapper, '[data-formulaire="rejeu"]')
    expect(texte(wrapper, '[data-erreur="rejeu"]')).toBe('Choisissez le jour à rejouer.')
    expect(appelsVers(appels, 'POST', REJEU)).toEqual([])

    await wrapper.get('#jour-journal').setValue('2020-01-01')
    await soumettre(wrapper, '[data-formulaire="rejeu"]')
    expect(texte(wrapper, '[data-erreur="rejeu"]')).toBe(refus)
    expect(texte(wrapper, '[data-annonce-rejeu]')).toBe('')
    expect(wrapper.get<HTMLInputElement>('#jour-journal').element.value).toBe('2020-01-01')
  })
})

test('COL-18-S5 : un autre compte voit le refus du serveur, sans aucune donnée ni lecture du Journal officiel', async () => {
  const appels = simulerApi({ ...lectures(), [`GET ${SOURCES}`]: erreurApi(403, 'Action réservée à l’administrateur plateforme.') })
  const { wrapper } = await monter(ADRESSE)
  expect(texte(wrapper, '[data-erreur="sources-officielles"]')).toContain('administrateur plateforme')
  expect(wrapper.find('[data-source]').exists()).toBe(false)
  expect(wrapper.find('#titre-journal-officiel').exists()).toBe(false)
  expect(appelsVers(appels, 'GET', ETAT_JOURNAL)).toEqual([])
})
