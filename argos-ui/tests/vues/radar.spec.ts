// Vue radar d'un espace (RAD-09) : consultation par un lecteur sans commande de décision, décision par
// l'administrateur envoyée au serveur.
import { describe, expect, test } from 'vitest'
import type { VueWrapper } from '@vue/test-utils'
import {
  appelsVers,
  attendre,
  cliquer,
  erreurApi,
  monter,
  retenirReponse,
  simulerApi,
  texte,
  type ReponseSimulee,
  type TableApi,
} from './support'

const ESPACE_ID = '13131313-1313-4131-8131-131313131313'
const SUGGESTION_ID = '14141414-1414-4141-8141-141414141414'
const BASE = `/api/v1/radar/espaces/${ESPACE_ID}`

const RADAR = {
  horizon: '30j',
  depuis: '2026-11-26',
  jusqua: '2026-12-26',
  echeances: [
    {
      cle: 'postgresql',
      libelle: 'PostgreSQL',
      version: '14',
      nature: 'FIN_DE_SUPPORT',
      date: '2026-12-01',
      source: 'endoflife',
      note: null,
    },
  ],
  sources: [],
}
const STANDARD = {
  id: 's1',
  espaceId: ESPACE_ID,
  cle: 'postgresql',
  libelle: 'PostgreSQL',
  statut: 'ADOPT',
  versionRecommandee: '14',
  responsable: 'Alice',
  justification: null,
  dateRevue: '2027-01-01',
  produitCycleVie: 'postgresql',
  modifieLe: '2026-11-01T00:00:00Z',
}
const SUGGESTION = {
  id: SUGGESTION_ID,
  espaceId: ESPACE_ID,
  cle: 'postgresql',
  statut: 'HOLD',
  versionRecommandee: '14',
  justification: 'Fin de support échue.',
  origine: 'IA',
  etat: 'EN_ATTENTE',
  creeLe: '2026-11-26T00:00:00Z',
  decideLe: null,
}
const DETTE = {
  id: 'd1',
  projetId: '15151515-1515-4151-8151-151515151515',
  projet: 'Portail',
  cle: 'postgresql',
  version: '12',
  cycle: '12',
  finSupport: '2024-11-14',
  versionStandard: '14',
  source: 'endoflife',
  creeLe: '2026-11-01T00:00:00Z',
}

/** Page de dettes au format commun des listes (ARCH-0059). */
function pageDettes(items: (typeof DETTE)[], page = 0, total = items.length) {
  return { items, page, size: 50, total }
}

/** Page de suggestions au format des listes, avec le nombre de suggestions en attente. */
function pageSuggestions(items: (typeof SUGGESTION)[], page = 0, enAttente = items.length) {
  return { items, page, size: 50, total: Math.max(items.length, enAttente), enAttente }
}

function lectures(role: string): TableApi {
  return {
    [`GET /api/v1/espaces/${ESPACE_ID}`]: { corps: { id: ESPACE_ID, nom: 'Plateforme', role, creeLe: '2026-01-01T00:00:00Z' } },
    [`GET ${BASE}/echeances`]: { corps: RADAR },
    [`GET ${BASE}/dettes`]: { corps: pageDettes([DETTE]) },
    [`GET ${BASE}/standards`]: { corps: [STANDARD] },
    [`GET ${BASE}/suggestions`]: { corps: pageSuggestions([SUGGESTION]) },
  }
}

const ADRESSE_RADAR = `/espaces/${ESPACE_ID}/radar`

/** API d'un administrateur : accepter la suggestion l'applique au référentiel relu ensuite. */
function decisionAcceptee(): TableApi {
  let standardApplique = false
  return {
    ...lectures('ADMINISTRATEUR'),
    [`GET ${BASE}/standards`]: () => ({ corps: [standardApplique ? { ...STANDARD, statut: 'HOLD' } : STANDARD] }),
    [`POST ${BASE}/suggestions/${SUGGESTION_ID}/decision`]: () => {
      standardApplique = true
      return { corps: pageSuggestions([{ ...SUGGESTION, etat: 'ACCEPTEE', decideLe: '2026-11-26T09:00:00Z' }], 0, 0) }
    },
  }
}

/** Toutes les lectures refusées : espace inconnu ou dont l'utilisateur n'est pas membre. */
function espaceRefuse(): TableApi {
  const refus = erreurApi(404, 'Espace introuvable.')
  const sections = ['echeances', 'dettes', 'standards', 'suggestions'].map((suite) => `${BASE}/${suite}`)
  const chemins = [`/api/v1/espaces/${ESPACE_ID}`, ...sections]
  return Object.fromEntries(chemins.map((chemin) => [`GET ${chemin}`, refus]))
}

/** Les quatre sections du radar sont affichées avec les données de l'espace. */
function verifierSections(wrapper: VueWrapper): void {
  expect(texte(wrapper, 'h1')).toBe('Radar de l’espace Plateforme')
  expect(texte(wrapper, '[data-liste="echeances"]')).toContain('PostgreSQL 14 · fin de support')
  expect(texte(wrapper, '[data-liste="dettes"]')).toContain('Portail')
  expect(texte(wrapper, '[data-standard="postgresql"]')).toContain('ADOPT')
  expect(texte(wrapper, `[data-suggestion="${SUGGESTION_ID}"]`)).toContain('passer en HOLD')
}

/** Après l'acceptation : suggestion retirée des attentes, issue annoncée, référentiel au statut suggéré. */
function verifierDecisionAppliquee(wrapper: VueWrapper): void {
  expect(wrapper.find(`[data-suggestion="${SUGGESTION_ID}"]`).exists()).toBe(false)
  expect(texte(wrapper, '[data-issue="decision"]')).toBe('Suggestion acceptée pour postgresql.')
  expect(texte(wrapper, '[data-standard="postgresql"]')).toContain('HOLD')
}

describe('RadarView : consultation et décision', () => {
  test('un lecteur voit échéances, dettes, référentiel et suggestions, sans commande de décision', async () => {
    const appels = simulerApi(lectures('LECTEUR'))
    const { wrapper } = await monter(ADRESSE_RADAR)
    expect(appelsVers(appels, 'GET', `${BASE}/echeances`)[0].chemin).toContain('horizon=30j')
    verifierSections(wrapper)
    expect(wrapper.find('[data-decision]').exists()).toBe(false)
  })

  test('l’administrateur accepte une suggestion : décision envoyée, liste et référentiel relus', async () => {
    const appels = simulerApi(decisionAcceptee())
    const { wrapper } = await monter(ADRESSE_RADAR)
    await cliquer(wrapper, '[data-decision="ACCEPTER"]')
    expect(appelsVers(appels, 'POST', `${BASE}/suggestions/${SUGGESTION_ID}/decision`)[0].corps).toEqual({ decision: 'ACCEPTER' })
    verifierDecisionAppliquee(wrapper)
  })
})

const SECONDE_ID = '4f1a2b3c-4d5e-4f60-8a9b-0c1d2e3f4a5b'
const SUGGESTION_SUIVANTE = '[aria-label="Pagination des suggestions en attente"] [data-page="suivante"]'

/** Réponse d'une page de suggestions : une par page tant que `reste` en place une sur la page demandée. */
function pageDemandee(chemin: string, reste: number) {
  const page = chemin.includes('page=1') ? 1 : 0
  const suggestion = page === 1 ? { ...SUGGESTION, id: SECONDE_ID } : SUGGESTION
  return { corps: pageSuggestions(page * 50 < reste ? [suggestion] : [], page, reste) }
}

/** Deux pages de suggestions en attente ; une décision, ou `etat.reste = 50`, vide la seconde. */
function deuxPagesDeSuggestions() {
  const etat = { reste: 51 }
  const table: TableApi = {
    ...lectures('ADMINISTRATEUR'),
    [`GET ${BASE}/suggestions`]: (appel) => pageDemandee(appel.chemin, etat.reste),
    [`POST ${BASE}/suggestions/${SECONDE_ID}/decision`]: () => {
      etat.reste = 50
      return { corps: pageSuggestions([], 1, etat.reste) }
    },
  }
  return { etat, table }
}

/** La suggestion d'identifiant `id` est affichée. */
function affiche(wrapper: VueWrapper, id: string): boolean {
  return wrapper.find(`[data-suggestion="${id}"]`).exists()
}

describe('RadarView : suggestions en attente par pages (PERF-06)', () => {
  test('la page suivante des suggestions en attente est demandée au serveur', async () => {
    const appels = simulerApi(deuxPagesDeSuggestions().table)
    const { wrapper } = await monter(ADRESSE_RADAR)
    expect(texte(wrapper, '[data-champ="position-suggestions"]')).toBe('Page 1 sur 2')

    await cliquer(wrapper, SUGGESTION_SUIVANTE)

    expect(appelsVers(appels, 'GET', `${BASE}/suggestions`).at(-1)?.chemin).toContain('page=1')
    expect(affiche(wrapper, SECONDE_ID)).toBe(true)
    expect(texte(wrapper, '[data-champ="position-suggestions"]')).toBe('Page 2 sur 2')
  })

  test('la décision qui vide la dernière page envoie sa page et ramène à la précédente', async () => {
    const appels = simulerApi(deuxPagesDeSuggestions().table)
    const { wrapper } = await monter(ADRESSE_RADAR)
    await cliquer(wrapper, SUGGESTION_SUIVANTE)

    await cliquer(wrapper, '[data-decision="ACCEPTER"]')

    expect(appelsVers(appels, 'POST', `${BASE}/suggestions/${SECONDE_ID}/decision`)[0].chemin).toContain('page=1')
    expect(affiche(wrapper, SUGGESTION_ID)).toBe(true)
  })

  test('une page suivante vidée entre-temps ramène à la dernière page qui porte des suggestions', async () => {
    const { etat, table } = deuxPagesDeSuggestions()
    simulerApi(table)
    const { wrapper } = await monter(ADRESSE_RADAR)
    etat.reste = 50

    await cliquer(wrapper, SUGGESTION_SUIVANTE)

    expect(affiche(wrapper, SUGGESTION_ID)).toBe(true)
  })

  test('l’échec de lecture d’une autre page laisse la page affichée et sa pagination', async () => {
    simulerApi({
      ...lectures('LECTEUR'),
      [`GET ${BASE}/suggestions`]: (appel) =>
        appel.chemin.includes('page=1') ? erreurApi(503, 'Base indisponible.') : pageDemandee(appel.chemin, 51),
    })
    const { wrapper } = await monter(ADRESSE_RADAR)

    await cliquer(wrapper, SUGGESTION_SUIVANTE)

    expect(wrapper.text()).toContain('Base indisponible.')
    expect(affiche(wrapper, SUGGESTION_ID)).toBe(true)
    expect(wrapper.find(SUGGESTION_SUIVANTE).exists()).toBe(true)
  })
})

const detteDeLaSecondePage = { ...DETTE, id: 'd2', projet: 'Intranet' }

/** Deux pages de dettes : le total de l'espace dépasse la taille d'une page. */
function deuxPages(): TableApi {
  return {
    ...lectures('LECTEUR'),
    [`GET ${BASE}/dettes?page=0`]: { corps: pageDettes([DETTE], 0, 70) },
    [`GET ${BASE}/dettes?page=1`]: { corps: pageDettes([detteDeLaSecondePage], 1, 70) },
  }
}

describe('RadarView : dettes de version par pages (PERF-04)', () => {
  test('affiche le total et passe d’une page à l’autre', async () => {
    const appels = simulerApi(deuxPages())
    const { wrapper } = await monter(ADRESSE_RADAR)
    expect(texte(wrapper, '[data-champ="total-dettes"]')).toBe('70 dettes de version.')
    expect(texte(wrapper, '[data-champ="position-dettes"]')).toBe('Page 1 sur 2')
    expect(wrapper.get('[data-champ="position-dettes"]').element.tagName).toBe('OUTPUT')
    expect(wrapper.get('[data-champ="position-dettes"]').attributes('aria-live')).toBe('polite')
    await cliquer(wrapper, '[data-page="suivante"]')
    expect(texte(wrapper, '[data-liste="dettes"]')).toContain('Intranet')
    expect(texte(wrapper, '[data-champ="position-dettes"]')).toBe('Page 2 sur 2')
    await cliquer(wrapper, '[data-page="suivante"]')
    await cliquer(wrapper, '[data-page="precedente"]')
    expect(texte(wrapper, '[data-liste="dettes"]')).toContain('Portail')
    expect(appelsVers(appels, 'GET', `${BASE}/dettes`).map((appel) => appel.chemin.split('=')[1])).toEqual(['0', '1', '0'])
  })

  test('annonce l’absence de dette sans pagination', async () => {
    simulerApi({ ...lectures('LECTEUR'), [`GET ${BASE}/dettes`]: { corps: pageDettes([]) } })
    const { wrapper } = await monter(ADRESSE_RADAR)
    expect(wrapper.text()).toContain('Aucune dette de version.')
    expect(wrapper.find('[data-page]').exists()).toBe(false)
  })
})

describe('RadarView : échec de lecture des dettes de version', () => {
  test('l’échec de lecture d’une autre page laisse la page affichée et sa pagination', async () => {
    simulerApi({
      ...deuxPages(),
      [`GET ${BASE}/dettes?page=1`]: erreurApi(503, 'Base indisponible.'),
    })
    const { wrapper } = await monter(ADRESSE_RADAR)

    await cliquer(wrapper, '[data-page="suivante"]')

    expect(wrapper.find('[data-erreur="dettes"]').text()).toContain('Base indisponible.')
    expect(texte(wrapper, '[data-liste="dettes"]')).toContain('Portail')
    expect(texte(wrapper, '[data-champ="position-dettes"]')).toBe('Page 1 sur 2')
  })

  test('l’échec de la première lecture n’affiche ni page ni chargement', async () => {
    simulerApi({ ...lectures('LECTEUR'), [`GET ${BASE}/dettes`]: erreurApi(503, 'Base indisponible.') })
    const { wrapper } = await monter(ADRESSE_RADAR)

    expect(wrapper.find('[data-erreur="dettes"]').text()).toContain('Base indisponible.')
    expect(wrapper.find('[data-liste="dettes"]').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('Chargement des dettes de version…')
  })
})

describe('RadarView : horizons et erreurs', () => {
  test('change d’horizon et affiche l’erreur d’une section sans masquer les autres', async () => {
    const appels = simulerApi({ ...lectures('LECTEUR'), [`GET ${BASE}/dettes`]: erreurApi(500, 'Dettes illisibles.') })
    const { wrapper } = await monter(ADRESSE_RADAR)
    expect(wrapper.text()).toContain('Dettes illisibles.')
    expect(wrapper.find('[data-liste="echeances"]').exists()).toBe(true)
    await wrapper.get('#horizon-radar').setValue('6m')
    await attendre()
    expect(appelsVers(appels, 'GET', `${BASE}/echeances`).map((appel) => appel.chemin.split('=')[1])).toEqual(['30j', '6m'])
  })

  test('RAD-09-S5 : affiche le refus d’un espace dont l’utilisateur n’est pas membre, sans aucune donnée', async () => {
    simulerApi(espaceRefuse())
    const { wrapper } = await monter(ADRESSE_RADAR)
    expect(texte(wrapper, '[data-erreur="espace"]')).toBe('Espace introuvable.')
    for (const donnee of ['[data-liste="echeances"]', '[data-liste="dettes"]', '[data-standard]', '[data-suggestion]']) {
      expect(wrapper.find(donnee).exists(), donnee).toBe(false)
    }
  })
})

const DECISION = `${BASE}/suggestions/${SUGGESTION_ID}/decision`

describe('RadarView : suggestion refusée et décision refusée par le serveur', () => {
  test('RAD-09-S3 : l’administrateur refuse une suggestion', async () => {
    const appels = simulerApi({
      ...lectures('ADMINISTRATEUR'),
      [`POST ${DECISION}`]: { corps: pageSuggestions([{ ...SUGGESTION, etat: 'REJETEE' }], 0, 0) },
    })
    const { wrapper } = await monter(ADRESSE_RADAR)
    expect(affiche(wrapper, SUGGESTION_ID)).toBe(true)

    await cliquer(wrapper, '[data-decision="REJETER"]')

    expect(appelsVers(appels, 'POST', DECISION)[0].corps).toEqual({ decision: 'REJETER' })
    expect(affiche(wrapper, SUGGESTION_ID)).toBe(false)
    expect(texte(wrapper, '[data-issue="decision"]')).toBe('Suggestion refusée pour postgresql.')
    expect(texte(wrapper, '[data-standard="postgresql"]')).toContain('ADOPT')
  })

  test('RAD-09-S4 : le refus du serveur s’affiche et le référentiel affiché est inchangé', async () => {
    simulerApi({
      ...lectures('ADMINISTRATEUR'),
      [`POST ${DECISION}`]: erreurApi(409, 'La suggestion n’est plus en attente.', 'SUGGESTION_DECIDEE'),
    })
    const { wrapper } = await monter(ADRESSE_RADAR)

    await cliquer(wrapper, '[data-decision="ACCEPTER"]')

    expect(texte(wrapper, '[data-erreur="decision"]')).toBe('La suggestion n’est plus en attente.')
    expect(texte(wrapper, '[data-issue="decision"]')).toBe('')
    expect(texte(wrapper, '[data-standard="postgresql"]')).toContain('ADOPT')
  })
})

/** Échéances propres à un horizon : la technologie affichée dit quelle réponse a été retenue. */
function echeancesDeLHorizon(chemin: string) {
  const horizon = chemin.split('=')[1]
  return { corps: { ...RADAR, horizon, echeances: [{ ...RADAR.echeances[0], libelle: `Horizon ${horizon}` }] } }
}

/** Passe à l'horizon de 6 mois, dont la réponse est retenue, puis à celui d'un an, répondu aussitôt. */
async function changerDeuxFoisDHorizon(reponseSixMois: (chemin: string) => ReponseSimulee = echeancesDeLHorizon) {
  simulerApi({
    ...lectures('LECTEUR'),
    [`GET ${BASE}/echeances`]: (appel) =>
      appel.chemin.endsWith('=6m') ? reponseSixMois(appel.chemin) : echeancesDeLHorizon(appel.chemin),
  })
  const liberer = retenirReponse(`${BASE}/echeances?horizon=6m`)
  const { wrapper } = await monter(ADRESSE_RADAR)
  await wrapper.get('#horizon-radar').setValue('6m')
  await attendre()
  await wrapper.get('#horizon-radar').setValue('1a')
  await attendre()
  return { wrapper, liberer }
}

const AUTRE_ESPACE_ID = '16161616-1616-4161-8161-161616161616'

/** Lectures d'un second espace, dont la seule suggestion en attente porte son propre identifiant. */
function lecturesDUnAutreEspace(): TableApi {
  const base = `/api/v1/radar/espaces/${AUTRE_ESPACE_ID}`
  return {
    [`GET /api/v1/espaces/${AUTRE_ESPACE_ID}`]: { corps: { id: AUTRE_ESPACE_ID, nom: 'Mobile', role: 'ADMINISTRATEUR' } },
    [`GET ${base}/echeances`]: { corps: RADAR },
    [`GET ${base}/dettes`]: { corps: pageDettes([]) },
    [`GET ${base}/standards`]: { corps: [] },
    [`GET ${base}/suggestions`]: { corps: pageSuggestions([{ ...SUGGESTION, id: SECONDE_ID, espaceId: AUTRE_ESPACE_ID }]) },
  }
}

describe('RadarView : réponses dépassées', () => {
  test('la réponse d’un horizon quitté ne remplace pas celle de l’horizon choisi', async () => {
    const { wrapper, liberer } = await changerDeuxFoisDHorizon()

    await liberer()

    expect(texte(wrapper, '[data-liste="echeances"]')).toContain('Horizon 1a')
  })

  test('l’échec d’un horizon quitté ne masque pas les échéances de l’horizon choisi', async () => {
    const { wrapper, liberer } = await changerDeuxFoisDHorizon(() => erreurApi(503, 'Base indisponible.'))

    await liberer()

    expect(wrapper.find('[data-erreur="echeances"]').exists()).toBe(false)
    expect(texte(wrapper, '[data-liste="echeances"]')).toContain('Horizon 1a')
  })

  test('la décision prise dans un espace quitté ne s’affiche pas dans l’espace ouvert ensuite', async () => {
    simulerApi({ ...decisionAcceptee(), ...lecturesDUnAutreEspace() })
    const liberer = retenirReponse('/decision?page=0')
    const { wrapper, router } = await monter(ADRESSE_RADAR)
    await cliquer(wrapper, '[data-decision="ACCEPTER"]')
    await router.push(`/espaces/${AUTRE_ESPACE_ID}/radar`)
    await attendre()

    await liberer()

    expect(texte(wrapper, '[data-issue="decision"]')).toBe('')
    expect(affiche(wrapper, SECONDE_ID)).toBe(true)
  })

  test('la lecture initiale du référentiel, arrivée après sa relecture, ne l’efface pas', async () => {
    simulerApi(decisionAcceptee())
    const liberer = retenirReponse(`${BASE}/standards`)
    const { wrapper } = await monter(ADRESSE_RADAR)
    await cliquer(wrapper, '[data-decision="ACCEPTER"]')

    await liberer()

    expect(texte(wrapper, '[data-standard="postgresql"]')).toContain('HOLD')
  })
})

const ETAT_REFERENTIEL = 'section[aria-labelledby="titre-referentiel"] output'
const ETAT_ECHEANCES = 'section[aria-labelledby="titre-echeances"] output'
const ETAT_DETTES = 'section[aria-labelledby="titre-dettes"] output'
// La section des suggestions porte aussi l'issue de la dernière décision.
const ETAT_SUGGESTIONS = 'section[aria-labelledby="titre-suggestions"] output:not([data-issue])'

describe('RadarView : lecture en cours', () => {
  test('le référentiel n’est pas annoncé vide avant d’être lu', async () => {
    simulerApi({ ...lectures('LECTEUR'), [`GET ${BASE}/standards`]: { corps: [] } })
    const liberer = retenirReponse(`${BASE}/standards`)
    const { wrapper } = await monter(ADRESSE_RADAR)

    expect(wrapper.text()).not.toContain('Référentiel vide.')
    expect(texte(wrapper, ETAT_REFERENTIEL)).toBe('Chargement du référentiel…')
    await liberer()
    expect(wrapper.text()).toContain('Référentiel vide.')
    expect(wrapper.find(ETAT_REFERENTIEL).exists()).toBe(false)
  })

  test('le référentiel de l’espace quitté ne reste pas pendant la lecture du suivant', async () => {
    simulerApi({ ...lectures('LECTEUR'), ...lecturesDUnAutreEspace() })
    const liberer = retenirReponse(`/api/v1/radar/espaces/${AUTRE_ESPACE_ID}/standards`)
    const { wrapper, router } = await monter(ADRESSE_RADAR)

    await router.push(`/espaces/${AUTRE_ESPACE_ID}/radar`)
    await attendre()

    expect(wrapper.find('[data-standard="postgresql"]').exists()).toBe(false)
    expect(texte(wrapper, ETAT_REFERENTIEL)).toBe('Chargement du référentiel…')
    await liberer()
    expect(wrapper.text()).toContain('Référentiel vide.')
  })

  test('les échéances de l’horizon quitté ne restent pas sous le nouvel horizon', async () => {
    simulerApi({ ...lectures('LECTEUR'), [`GET ${BASE}/echeances`]: (appel) => echeancesDeLHorizon(appel.chemin) })
    const liberer = retenirReponse(`${BASE}/echeances?horizon=6m`)
    const { wrapper } = await monter(ADRESSE_RADAR)

    await wrapper.get('#horizon-radar').setValue('6m')
    await attendre()

    expect(wrapper.find('[data-liste="echeances"]').exists()).toBe(false)
    expect(texte(wrapper, ETAT_ECHEANCES)).toBe('Chargement des échéances…')
    await liberer()
    expect(texte(wrapper, '[data-liste="echeances"]')).toContain('Horizon 6m')
    expect(wrapper.find(ETAT_ECHEANCES).exists()).toBe(false)
  })
})

describe('RadarView : lecture des dettes et des suggestions', () => {
  test.each([
    { section: 'dettes', etat: ETAT_DETTES, annonce: 'Chargement des dettes de version…', lue: '[data-liste="dettes"]' },
    { section: 'suggestions', etat: ETAT_SUGGESTIONS, annonce: 'Chargement des suggestions…', lue: '[data-liste="suggestions"]' },
  ])('la lecture des $section est annoncée jusqu’à sa réponse', async ({ section, etat, annonce, lue }) => {
    simulerApi(lectures('LECTEUR'))
    const liberer = retenirReponse(`${BASE}/${section}?page=0`)
    const { wrapper } = await monter(ADRESSE_RADAR)

    expect(texte(wrapper, etat)).toBe(annonce)
    await liberer()
    expect(wrapper.find(lue).exists()).toBe(true)
    expect(wrapper.find(etat).exists()).toBe(false)
  })

  test.each([
    { section: 'dettes', etat: ETAT_DETTES },
    { section: 'suggestions', etat: ETAT_SUGGESTIONS },
  ])('l’échec de lecture des $section n’annonce plus de chargement', async ({ section, etat }) => {
    simulerApi({ ...lectures('LECTEUR'), [`GET ${BASE}/${section}`]: erreurApi(503, 'Base indisponible.') })
    const { wrapper } = await monter(ADRESSE_RADAR)

    expect(wrapper.text()).toContain('Base indisponible.')
    expect(wrapper.find(etat).exists()).toBe(false)
  })
})

const SECTION_SUGGESTIONS = 'section[aria-labelledby="titre-suggestions"]'
const BOUTON_ACCEPTER = '[data-decision="ACCEPTER"]'
const DECISION_DU_SECOND_ESPACE = `/api/v1/radar/espaces/${AUTRE_ESPACE_ID}/suggestions/${SECONDE_ID}/decision`

/**
 * Accepte la suggestion du premier espace, dont la réponse est retenue, puis ouvre le second ; `liberer` fait ensuite
 * arriver la réponse de la décision.
 */
async function changerDEspacePendantUneDecision() {
  const appels = simulerApi({
    ...decisionAcceptee(),
    ...lecturesDUnAutreEspace(),
    [`POST ${DECISION_DU_SECOND_ESPACE}`]: { corps: pageSuggestions([], 0, 0) },
  })
  const liberer = retenirReponse(`${SUGGESTION_ID}/decision?page=0`)
  const { wrapper, router } = await monter(ADRESSE_RADAR)
  await cliquer(wrapper, BOUTON_ACCEPTER)
  await router.push(`/espaces/${AUTRE_ESPACE_ID}/radar`)
  await attendre()
  return { appels, wrapper, router, liberer }
}

/** Les commandes de décision de l'espace ouvert sont désactivées et la section se dit occupée. */
function decisionsBloquees(wrapper: VueWrapper): boolean {
  const desactivees = wrapper.get(BOUTON_ACCEPTER).attributes('disabled') !== undefined
  expect(wrapper.get(SECTION_SUGGESTIONS).attributes('aria-busy')).toBe(desactivees ? 'true' : undefined)
  return desactivees
}

describe('RadarView : changement d’espace pendant une décision', () => {
  test('les suggestions de l’espace ouvert ensuite peuvent être décidées', async () => {
    const { wrapper } = await changerDEspacePendantUneDecision()

    expect(decisionsBloquees(wrapper)).toBe(false)
  })

  test('la réponse de l’espace quitté ne débloque pas la décision en cours dans l’espace ouvert', async () => {
    const { appels, wrapper, liberer } = await changerDEspacePendantUneDecision()
    retenirReponse(`${SECONDE_ID}/decision?page=0`)
    await cliquer(wrapper, BOUTON_ACCEPTER)
    expect(appelsVers(appels, 'POST', DECISION_DU_SECOND_ESPACE)).toHaveLength(1)

    await liberer()

    expect(decisionsBloquees(wrapper)).toBe(true)
  })

  test('de retour sur l’espace quitté, ses commandes restent bloquées jusqu’à la réponse de sa décision', async () => {
    const { wrapper, router, liberer } = await changerDEspacePendantUneDecision()

    await router.push(ADRESSE_RADAR)
    await attendre()

    expect(decisionsBloquees(wrapper)).toBe(true)
    await liberer()
    expect(decisionsBloquees(wrapper)).toBe(false)
  })
})

describe('RadarView : relecture après une décision', () => {
  test('le référentiel affiché le reste pendant sa relecture', async () => {
    simulerApi(decisionAcceptee())
    const { wrapper } = await monter(ADRESSE_RADAR)
    retenirReponse(`${BASE}/standards`)

    await cliquer(wrapper, '[data-decision="ACCEPTER"]')

    expect(texte(wrapper, '[data-standard="postgresql"]')).toContain('ADOPT')
    expect(wrapper.find(ETAT_REFERENTIEL).exists()).toBe(false)
  })
})
