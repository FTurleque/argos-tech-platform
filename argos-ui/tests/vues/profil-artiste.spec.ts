// Page « Profils » et sections du profil artiste (PRF-19, ART-07) : enregistrement des suivis, message « suivis
// requis », opportunité de l'adresse mise en avant avec son résumé, sources vérifiées pour l'administrateur
// plateforme.
import { afterEach, describe, expect, test } from 'vitest'
import { etatSession } from '../../src/session/session'
import type { VueWrapper } from '@vue/test-utils'
import {
  appelsVers,
  attendre,
  erreurApi,
  monter,
  retenirReponse,
  simulerApi,
  soumettre,
  texte,
  textes,
  type AppelApi,
  type ReponseSimulee,
  type TableApi,
} from './support'

const OPPORTUNITE_ID = '16161616-1616-4161-8161-161616161616'
const AUTRE_ID = '17171717-1717-4171-8171-171717171717'
const BASE = '/api/v1/profils/artiste'
const MESSAGE_SUIVIS = 'Choisissez au moins une discipline et un territoire pour recevoir les opportunités du profil artiste.'

const LISTES = {
  disciplines: [
    { identifiant: 'musique', libelle: 'Musique' },
    { identifiant: 'danse', libelle: 'Danse' },
  ],
  territoires: [{ identifiant: 'bretagne', libelle: 'Bretagne' }],
  rappelsJoursParDefaut: [7, 1],
}
const SANS_SUIVI = { disciplines: [], territoires: [], rappelsJours: [7, 1], rappelsParDefaut: true, complets: false }
const RESUME = {
  titre: 'Résidence d’écriture',
  organisme: 'Région Bretagne',
  criteres: 'Artistes résidant en Bretagne.',
  criteresTronques: false,
  dateLimite: '2026-12-15',
  texteOfficiel: 'https://example.org/residence',
  mention: 'Argos ne se prononce pas sur votre éligibilité : reportez-vous au texte officiel de l’organisme.',
}

function opportunite(id: string, titre: string) {
  return {
    id,
    rubrique: 'residences',
    titre,
    organisme: 'Région Bretagne',
    dateLimite: '2026-12-15',
    dateAConfirmer: false,
    lienOfficiel: 'javascript:alert(1)',
    disciplines: ['musique'],
    territoires: ['bretagne'],
    explication: 'Discipline et territoire suivis.',
    resume: RESUME,
  }
}

const OPPORTUNITES = {
  suivisRequis: false,
  message: null,
  items: [opportunite(AUTRE_ID, 'Concours de composition'), opportunite(OPPORTUNITE_ID, 'Résidence d’écriture')],
  page: 0,
  size: 50,
  total: 2,
}

const CATALOGUE = [
  { identifiant: 'developpeur', libelle: 'Développeur', description: 'Code', version: '1', rubriques: [], gardeFous: [] },
  { identifiant: 'artiste', libelle: 'Artiste', description: 'Appels', version: '1', rubriques: [], gardeFous: [] },
]

function preferences(profilsActifs: string[]) {
  return {
    miseEnPage: 'classique', miseEnPageChoisie: null, miseEnPageIndisponible: false, message: null,
    profilsActifs, profilsParDefaut: false, profilsIndisponibles: [],
  }
}

/** Choix des profils de la page « Profils », avec les profils actifs donnés. */
function choixDesProfils(profilsActifs: string[]): TableApi {
  return {
    'GET /api/v1/catalogue/profils': { corps: CATALOGUE },
    'GET /api/v1/preferences': { corps: preferences(profilsActifs) },
  }
}

function lectures(suivis: unknown, opportunites: unknown): TableApi {
  return {
    ...choixDesProfils(['artiste']),
    [`GET ${BASE}/listes`]: { corps: LISTES },
    [`GET ${BASE}/suivis`]: { corps: suivis },
    [`GET ${BASE}/opportunites`]: { corps: opportunites },
    'GET /api/v1/preferences/rubriques': { corps: [{ profil: 'artiste', identifiant: 'residences', libelle: 'Résidences' }] },
  }
}

const SUIVIS_REQUIS = { suivisRequis: true, message: MESSAGE_SUIVIS, items: [], page: 0, size: 50, total: 0 }
const SUIVIS_COMPLETS = { ...SANS_SUIVI, disciplines: ['musique'], territoires: ['bretagne'], complets: true }
const ADMIN_PLATEFORME = { id: 'moi', nomAffiche: null, email: null, adminPlateforme: true, creeLe: '2026-01-01T00:00:00Z' }

/** API dont les opportunités ne sont restituées qu'après l'enregistrement des suivis. */
function enregistrementDesSuivis(): TableApi {
  let enregistres = false
  return {
    ...lectures(SANS_SUIVI, SUIVIS_REQUIS),
    [`GET ${BASE}/opportunites`]: () => ({ corps: enregistres ? OPPORTUNITES : SUIVIS_REQUIS }),
    [`PUT ${BASE}/suivis`]: (appel) => {
      enregistres = true
      return { corps: { ...SANS_SUIVI, ...(appel.corps as object), complets: true } }
    },
  }
}

/** API d'un administrateur plateforme : une source vérifiée et une source à vérifier. */
function registreDesSources(): TableApi {
  const source = { profil: 'artiste', type: 'FLUX', adresse: 'https://example.org/flux', rubrique: 'residences' }
  const conditions = { licence: 'CC-BY', etat: 'ACTIVE', conditionsUrl: 'https://example.org/cgu' }
  const verifiee = { ...source, ...conditions, id: 'a', libelle: 'Flux vérifié' }
  const aVerifier = { ...source, id: 'b', libelle: 'Flux à vérifier', licence: null, etat: 'CONDITIONS_A_VERIFIER', conditionsUrl: null }
  return { ...lectures(SANS_SUIVI, SUIVIS_REQUIS), [`GET ${BASE}/sources`]: { corps: [verifiee, aVerifier] } }
}

/** Monte la vue d'une opportunité dont le résumé est `resume`. */
async function monterOpportunite(resume: unknown): Promise<{ wrapper: VueWrapper; appels: AppelApi[] }> {
  const appels = simulerApi({
    ...lectures(SUIVIS_COMPLETS, OPPORTUNITES),
    [`GET ${BASE}/opportunites/${OPPORTUNITE_ID}/resume`]: { corps: resume },
  })
  const { wrapper } = await monter(`/profils/artiste/opportunites/${OPPORTUNITE_ID}`)
  return { wrapper, appels }
}

/** L'opportunité de l'adresse est mise en avant avec son résumé, ses mentions et son lien officiel. */
function verifierMiseEnAvant(wrapper: VueWrapper): void {
  const enAvant = wrapper.get('[data-opportunite-en-avant]')
  expect(enAvant.get('h3').text()).toBe('Résidence d’écriture')
  expect(enAvant.find('a[href="/profil"]').exists()).toBe(true)
  expect(enAvant.get('[data-mention="ia"]').text()).toBe('produit par l’IA')
  expect(enAvant.get('[data-mention="eligibilite"]').text()).toContain('ne se prononce pas')
  expect(enAvant.get('a[target="_blank"]').attributes('href')).toBe('https://example.org/residence')
  expect(wrapper.get(`[data-opportunite="${OPPORTUNITE_ID}"]`).attributes('aria-current')).toBe('true')
}

afterEach(() => {
  etatSession.compte = null
})

describe('ProfilView, profil artiste : suivis', () => {
  test('sans suivi, affiche le message « suivis requis » sans liste', async () => {
    simulerApi(lectures(SANS_SUIVI, SUIVIS_REQUIS))
    const { wrapper } = await monter('/profil')
    expect(texte(wrapper, '[data-suivis-requis]')).toBe(MESSAGE_SUIVIS)
    expect(wrapper.find('[data-liste="opportunites"]').exists()).toBe(false)
    expect(texte(wrapper, '[data-liste="rubriques"]')).toContain('Résidences')
  })
})

describe('ProfilView, profil artiste : rubriques de la veille', () => {
  test('n’annonce pas « Aucune rubrique. » avant la lecture des rubriques', async () => {
    simulerApi(lectures(SANS_SUIVI, SUIVIS_REQUIS))
    const liberer = retenirReponse('/api/v1/preferences/rubriques')
    const { wrapper } = await monter('/profil')

    expect(wrapper.text()).not.toContain('Aucune rubrique.')
    expect(texte(wrapper, '#titre-rubriques + output')).toBe('Chargement des rubriques…')

    await liberer()

    expect(texte(wrapper, '[data-liste="rubriques"]')).toContain('Résidences')
    expect(wrapper.text()).not.toContain('Chargement des rubriques…')
  })

  test('annonce « Aucune rubrique. » quand la lecture n’en rapporte aucune', async () => {
    simulerApi({ ...lectures(SANS_SUIVI, SUIVIS_REQUIS), 'GET /api/v1/preferences/rubriques': { corps: [] } })
    const { wrapper } = await monter('/profil')

    expect(texte(wrapper, '#titre-rubriques ~ p')).toBe('Aucune rubrique.')
  })
})

describe('ProfilView, profil artiste : échec de lecture des rubriques', () => {
  test('annonce l’échec sans dire qu’il n’y a aucune rubrique', async () => {
    simulerApi({
      ...lectures(SANS_SUIVI, SUIVIS_REQUIS),
      'GET /api/v1/preferences/rubriques': erreurApi(503, 'Rubriques indisponibles.'),
    })
    const { wrapper } = await monter('/profil')

    expect(texte(wrapper, '[data-erreur="rubriques"]')).toContain('Rubriques indisponibles.')
    expect(wrapper.find('[data-erreur="rubriques"]').attributes('role')).toBe('alert')
    expect(wrapper.text()).not.toContain('Aucune rubrique.')
    expect(wrapper.text()).not.toContain('Chargement des rubriques…')
  })
})

describe('ProfilView, profil artiste : enregistrement des suivis', () => {
  test('enregistre les suivis choisis puis affiche les opportunités rapprochées', async () => {
    const appels = simulerApi(enregistrementDesSuivis())
    const { wrapper } = await monter('/profil')
    await wrapper.get('input[name="discipline"][value="musique"]').setValue(true)
    await wrapper.get('input[name="territoire"][value="bretagne"]').setValue(true)
    await soumettre(wrapper, '[data-formulaire="suivis"]')
    expect(appelsVers(appels, 'PUT', `${BASE}/suivis`)[0].corps).toEqual({ disciplines: ['musique'], territoires: ['bretagne'] })
    expect(texte(wrapper, '[data-issue="suivis"]')).toBe('Suivis enregistrés.')
    expect(wrapper.find('[data-suivis-requis]').exists()).toBe(false)
    expect(texte(wrapper, '[data-liste="opportunites"]')).toContain('Concours de composition')
  })

  test('affiche le refus des suivis renvoyé par le serveur', async () => {
    simulerApi({
      ...choixDesProfils(['artiste']),
      [`GET ${BASE}/listes`]: { corps: LISTES },
      [`GET ${BASE}/suivis`]: erreurApi(409, 'Activez le profil artiste pour choisir vos suivis.', 'PROFIL_INACTIF'),
      [`GET ${BASE}/opportunites`]: erreurApi(409, 'Activez le profil artiste.', 'PROFIL_INACTIF'),
      'GET /api/v1/preferences/rubriques': { corps: [] },
    })
    const { wrapper } = await monter('/profil')
    expect(texte(wrapper, '[data-erreur="suivis"]')).toContain('Activez le profil artiste pour choisir vos suivis.')
    expect(texte(wrapper, '[data-erreur="opportunites"]')).toBe('Activez le profil artiste.')
  })
})

describe('ProfilView, profil artiste : opportunités paginées', () => {
  test('signale une première page partielle avec le total des opportunités ouvertes', async () => {
    simulerApi(lectures(SUIVIS_COMPLETS, { ...OPPORTUNITES, total: 120 }))
    const { wrapper } = await monter('/profil')
    expect(texte(wrapper, '[data-page-partielle]')).toContain('2 opportunités affichées sur 120')
  })

  test('sans page partielle, aucune mention du total', async () => {
    simulerApi(lectures(SUIVIS_COMPLETS, OPPORTUNITES))
    const { wrapper } = await monter('/profil')
    expect(wrapper.find('[data-page-partielle]').exists()).toBe(false)
  })
})

describe('ProfilView, profil artiste : opportunité de l’adresse', () => {
  test('met en avant l’opportunité avec son résumé, liens dangereux non rendus', async () => {
    const { wrapper, appels } = await monterOpportunite({ ...RESUME, mentionIa: 'produit par l’IA' })
    expect(appelsVers(appels, 'GET', `${BASE}/opportunites/${OPPORTUNITE_ID}/resume`)).toHaveLength(1)
    verifierMiseEnAvant(wrapper)
    expect(wrapper.find('a[href^="javascript:"]').exists()).toBe(false)
  })

  test('sans mention de l’IA, le résumé n’est pas marqué « produit par l’IA »', async () => {
    const { wrapper } = await monterOpportunite(RESUME)
    expect(texte(wrapper, '[data-resume] > :last-child')).toBe(RESUME.mention)
    expect(wrapper.find('[data-mention="ia"]').exists()).toBe(false)
  })
})

describe('ProfilView, profil artiste : sources', () => {
  test('affiche les seules sources vérifiées à l’administrateur plateforme', async () => {
    etatSession.compte = ADMIN_PLATEFORME
    simulerApi(registreDesSources())
    const { wrapper } = await monter('/profil')
    expect(texte(wrapper, '[data-liste="sources"]')).toContain('Flux vérifié')
    expect(texte(wrapper, '[data-liste="sources"]')).not.toContain('Flux à vérifier')
  })
})

/** Appels faits à l'API du profil artiste. */
function appelsArtiste(appels: AppelApi[]): AppelApi[] {
  return appels.filter((appel) => appel.chemin.startsWith(BASE))
}

/** Bouton du profil artiste dans le choix des profils. */
async function basculerArtiste(wrapper: VueWrapper): Promise<void> {
  await wrapper.findAll('button.profil')[1].trigger('click')
  await attendre()
}

describe('ProfilView : sections du profil artiste sous condition', () => {
  test('PRF-19-S1 : profil inactif, ni section artiste ni donnée demandée', async () => {
    const appels = simulerApi({ ...lectures(SANS_SUIVI, SUIVIS_REQUIS), ...choixDesProfils(['developpeur']) })
    const { wrapper } = await monter('/profil')

    expect(texte(wrapper, 'h1')).toBe('Profils')
    expect(wrapper.findAll('button.profil')).toHaveLength(2)
    expect(wrapper.find('#titre-profil-artiste').exists()).toBe(false)
    expect(appelsArtiste(appels)).toHaveLength(0)
  })

  test('PRF-19-S2 : activer le profil fait paraître ses sections, le désactiver les retire', async () => {
    let actifs = ['developpeur']
    simulerApi({
      ...lectures(SANS_SUIVI, SUIVIS_REQUIS),
      ...choixDesProfils(actifs),
      'PUT /api/v1/preferences/profils': (appel) => {
        actifs = (appel.corps as { profilsActifs: string[] }).profilsActifs
        return { corps: preferences(actifs) }
      },
    })
    const { wrapper } = await monter('/profil')

    await basculerArtiste(wrapper)
    expect(wrapper.find('#titre-profil-artiste').exists()).toBe(true)
    expect(texte(wrapper, '[data-suivis-requis]')).toBe(MESSAGE_SUIVIS)

    await basculerArtiste(wrapper)
    expect(wrapper.find('#titre-profil-artiste').exists()).toBe(false)
  })
})

describe('ProfilView : adresses de la page', () => {
  test.each(['/veille/profils', '/profils/artiste'])('PRF-19-S3 : %s mène à la page « Profils »', async (adresse) => {
    simulerApi(lectures(SANS_SUIVI, SUIVIS_REQUIS))
    const { wrapper, router } = await monter(adresse)

    expect(router.currentRoute.value.fullPath).toBe('/profil')
    expect(texte(wrapper, 'h1')).toBe('Profils')
  })

  test('PRF-19-S4 : lien d’un rappel, profil inactif : réponse du serveur et choix des profils', async () => {
    const refus = erreurApi(409, 'Activez le profil artiste.', 'PROFIL_INACTIF')
    simulerApi({
      ...choixDesProfils(['developpeur']),
      [`GET ${BASE}/listes`]: refus,
      [`GET ${BASE}/suivis`]: refus,
      [`GET ${BASE}/opportunites`]: refus,
      [`GET ${BASE}/opportunites/${OPPORTUNITE_ID}/resume`]: refus,
      'GET /api/v1/preferences/rubriques': { corps: [] },
    })
    const { wrapper } = await monter(`/profils/artiste/opportunites/${OPPORTUNITE_ID}`)

    expect(texte(wrapper, '[data-erreur="resume"]')).toBe('Activez le profil artiste.')
    // Sans profil actif, aucune liste d'opportunités à rejoindre : pas de lien de retour.
    expect(wrapper.find('[data-opportunite-en-avant] a[href="/profil"]').exists()).toBe(false)
    expect(wrapper.findAll('button.profil')).toHaveLength(2)
  })
})

/** API d'un compte qui peut changer de profils ; ses rubriques suivent les profils actifs. */
function profilsModifiables(): TableApi {
  let actifs = ['artiste']
  return {
    ...lectures(SANS_SUIVI, SUIVIS_REQUIS),
    'GET /api/v1/preferences/rubriques': () => ({
      corps: actifs.map((profil) => ({ profil, identifiant: `rubrique-${profil}`, libelle: `Rubrique ${profil}` })),
    }),
    'PUT /api/v1/preferences/profils': (appel) => {
      actifs = (appel.corps as { profilsActifs: string[] }).profilsActifs
      return { corps: preferences(actifs) }
    },
  }
}

describe('ProfilView : les sections artiste suivent la page', () => {
  test('relit « Rubriques de ma veille » quand un autre profil est activé', async () => {
    simulerApi(profilsModifiables())
    const { wrapper } = await monter('/profil')

    await wrapper.findAll('button.profil')[0].trigger('click')
    await attendre()

    expect(texte(wrapper, '[data-liste="rubriques"]')).toContain('Rubrique developpeur')
  })

  test('catalogue illisible, profil artiste actif : ses sections restent proposées', async () => {
    simulerApi({ ...lectures(SANS_SUIVI, SUIVIS_REQUIS), 'GET /api/v1/catalogue/profils': erreurApi(503, 'Catalogue indisponible.') })
    const { wrapper } = await monter('/profil')

    expect(texte(wrapper, '[data-suivis-requis]')).toBe(MESSAGE_SUIVIS)
  })

  test('les sections artiste sont des sous-titres de « Profil artiste » (RGAA 9.1)', async () => {
    simulerApi(lectures(SUIVIS_COMPLETS, OPPORTUNITES))
    const { wrapper } = await monter('/profil')

    expect(textes(wrapper, 'h2')).toEqual(['Vos profils de veille', 'Profil artiste'])
    expect(textes(wrapper, 'h3')).toEqual(['Mes suivis', 'Opportunités', 'Rubriques de ma veille'])
  })
})

/** Retire le focus à l'élément qui l'a, s'il y en a un : le document est commun aux tests du fichier. */
function rendreLeFocusAuDocument(): void {
  ;(document.activeElement as HTMLElement | null)?.blur()
}

describe('ProfilView : opportunité demandée et focus', () => {
  test('ART-07-S3 : le titre de l’opportunité reçoit le focus à l’arrivée et au changement d’adresse', async () => {
    simulerApi(lectures(SUIVIS_COMPLETS, OPPORTUNITES))
    rendreLeFocusAuDocument()
    const { wrapper, router } = await monter(`/profils/artiste/opportunites/${AUTRE_ID}`)
    expect(document.activeElement).toBe(wrapper.get('[data-opportunite-en-avant] h3').element)

    rendreLeFocusAuDocument()
    await router.push(`/profils/artiste/opportunites/${OPPORTUNITE_ID}`)
    await attendre()
    expect(document.activeElement).toBe(wrapper.get('[data-opportunite-en-avant] h3').element)
  })

  test('activer le profil artiste sur une opportunité laisse le focus sur le bouton utilisé', async () => {
    simulerApi({ ...profilsModifiables(), ...choixDesProfils(['developpeur']) })
    const { wrapper } = await monter(`/profils/artiste/opportunites/${OPPORTUNITE_ID}`)
    const bouton = wrapper.findAll('button.profil')[1]
    ;(bouton.element as HTMLElement).focus()

    await bouton.trigger('click')
    await attendre()

    expect(document.activeElement).toBe(wrapper.findAll('button.profil')[1].element)
  })
})

/** Ouvre l'opportunité `AUTRE_ID`, dont le résumé tarde, puis passe à `OPPORTUNITE_ID`, dont le résumé arrive. */
async function changerAvantLeResume(reponseTardive: ReponseSimulee) {
  simulerApi({
    ...lectures(SUIVIS_COMPLETS, OPPORTUNITES),
    [`GET ${BASE}/opportunites/${AUTRE_ID}/resume`]: reponseTardive,
    [`GET ${BASE}/opportunites/${OPPORTUNITE_ID}/resume`]: { corps: RESUME },
  })
  const liberer = retenirReponse(`${AUTRE_ID}/resume`)
  const { wrapper, router } = await monter(`/profils/artiste/opportunites/${AUTRE_ID}`)
  await router.push(`/profils/artiste/opportunites/${OPPORTUNITE_ID}`)
  await attendre()
  await liberer()
  return wrapper
}

describe('ProfilView, profil artiste : réponses dépassées', () => {
  test('ART-07 : le résumé tardif d’une opportunité quittée ne remplace pas celui de l’opportunité affichée', async () => {
    const wrapper = await changerAvantLeResume({ corps: { ...RESUME, criteres: 'Critères de l’opportunité quittée.' } })

    expect(texte(wrapper, '[data-resume] blockquote')).toBe(RESUME.criteres)
  })

  test('ART-07 : l’échec tardif d’un résumé quitté ne masque pas le résumé affiché', async () => {
    const wrapper = await changerAvantLeResume(erreurApi(503, 'Résumé indisponible.'))

    expect(wrapper.find('[data-erreur="resume"]').exists()).toBe(false)
    expect(texte(wrapper, '[data-resume] blockquote')).toBe(RESUME.criteres)
  })

  test('ART-07 : la première lecture des opportunités, tardive, ne remplace pas celle qui suit l’enregistrement', async () => {
    simulerApi(enregistrementDesSuivis())
    const liberer = retenirReponse(`${BASE}/opportunites`)
    const { wrapper } = await monter('/profil')
    await wrapper.get('input[name="discipline"][value="musique"]').setValue(true)
    await soumettre(wrapper, '[data-formulaire="suivis"]')

    await liberer()

    expect(texte(wrapper, '[data-liste="opportunites"]')).toContain('Concours de composition')
    expect(wrapper.find('[data-suivis-requis]').exists()).toBe(false)
  })
})
