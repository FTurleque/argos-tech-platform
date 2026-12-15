// Recherche d'entités dans « Gérer l’actualité » (ENT-02, ENT-03, ENT-10, ENT-11, ENT-21) : bascule vers la famille des entités,
// recherche avec type et indice de désambiguïsation, mention de recherche externe indisponible, invitation à préciser une
// liste locale incomplète, suivi par un clic, panneau d'options (types, territoire, fonctions), échecs, focus, mentions de TMDB
// et de JustWatch avec le logo de TMDB, quatre mises en page.
import type { VueWrapper } from '@vue/test-utils'
import { describe, expect, test } from 'vitest'
import { miseEnPage } from './catalogue-factice'
import {
  appelsVers, attendre, cliquer, erreurApi, monter, simulerApi, soumettre, texte, textes, verifierLogoTmdb, type AppelApi, type TableApi,
} from './support'

const CHEMIN_ENTITES = '/api/v1/entites'
const FORMULAIRE = 'form[role="search"][data-famille="entites"]'
const CHAMP = '#recherche-entites'
const ALERTE = '[role="alert"]'
const OPTIONS_PAR_DEFAUT = {
  evenements: ['ACTUALITES', 'BANDES_ANNONCES', 'SORTIES'],
  territoireParDefaut: 'FR',
  fonctions: [],
}
const FONCTIONS = ['INTERPRETATION', 'REALISATION', 'SCENARIO', 'COMPOSITION', 'DOUBLAGE']
const IDENTIFIANTS = ['classique', 'journal', 'fantaisie', 'gazette']

function entite(id: string, type: string, nom: string, indice: string, extra: Record<string, unknown> = {}) {
  return {
    id, type, nom, indice, etatSuivi: 'NON_SUIVI', externeIndisponible: false, localesIncompletes: false, ...extra,
  }
}

const SIGOURNEY = entite('tmdb-personne:10205', 'PERSONNE', 'Sigourney Weaver', 'interprétation — Alien')
const ALIEN = entite('tmdb-film:348', 'FILM', 'Alien, le huitième passager', 'film de 1979')
const STAR_WARS = entite('univers:star-wars', 'UNIVERS', 'Star Wars', 'Univers tenu par l’exploitant', { comptes: 12 })

function pageEntites(items: unknown[]) {
  return { corps: { items, page: 0, size: 12, total: items.length } }
}

function detail(base: ReturnType<typeof entite>, extra: Record<string, unknown> = {}) {
  const personne = base.type === 'PERSONNE'
  return {
    corps: {
      ...base,
      alias: [],
      options: { ...OPTIONS_PAR_DEFAUT, fonctions: personne ? FONCTIONS : [] },
      ...extra,
    },
  }
}

function cheminSuiviEntite(id: string): string {
  return `${CHEMIN_ENTITES}/${encodeURIComponent(id)}/suivi`
}

function cheminDetail(id: string): string {
  return `${CHEMIN_ENTITES}/${encodeURIComponent(id)}`
}

/** Table d'API : le catalogue des sujets (lu avant la bascule), les entités et leurs détails. */
function table(items: unknown[], extra: TableApi = {}, layout = 'classique'): TableApi {
  return {
    'GET /api/v1/veille-web/sources': { corps: [] },
    'GET /api/v1/preferences': miseEnPage(layout),
    [`GET ${CHEMIN_ENTITES}`]: pageEntites(items),
    ...extra,
  }
}

const vignetteEntite = (id: string) => `[data-entite="${id}"]`
const boutonSuiviEntite = (id: string) => `${vignetteEntite(id)} button[data-action="suivi"]`
const boutonOptions = (id: string) => `${vignetteEntite(id)} button[data-action-options]`

/** Ouvre « Gérer l’actualité », bascule vers les entités et lance une recherche. */
async function chercherEntites(tableApi: TableApi, recherche = 'alien') {
  const appels = simulerApi(tableApi)
  const { wrapper } = await monter('/abonner/actualite')
  await cliquer(wrapper, 'button[data-famille="entites"]')
  await wrapper.get(CHAMP).setValue(recherche)
  await soumettre(wrapper, FORMULAIRE)
  return { wrapper, appels }
}

/** Valeurs des cases cochées du panneau d'options, dans l'ordre affiché. */
function valeursCochees(wrapper: VueWrapper): (string | undefined)[] {
  const casesACocher = wrapper.findAll<HTMLInputElement>('.panneau-options input[type="checkbox"]')
  return casesACocher.filter((caseACocher) => caseACocher.element.checked).map((caseACocher) => caseACocher.attributes('value'))
}

function titres(wrapper: VueWrapper): string[] {
  return textes(wrapper, '[data-entite] h2')
}

describe('GererActualiteView, famille des entités', () => {
  test('SUJ-13-S2, ENT-02 : « Gérer l’actualité » ouvre la recherche d’entités par défaut, sans appel avant la recherche', async () => {
    const appels = simulerApi(table([SIGOURNEY]))
    const { wrapper } = await monter('/abonner/actualite')

    const entites = wrapper.get('button[data-famille="entites"]')
    const marche = wrapper.get('button[data-famille="marche"]')
    expect(entites.attributes('aria-pressed')).toBe('true')
    expect(marche.attributes('aria-pressed')).toBe('false')
    // Le catalogue des sujets est dans « Gérer ma veille », pas ici.
    expect(wrapper.find('[role="tablist"]').exists()).toBe(false)
    expect(wrapper.find('button[data-famille="sujets"]').exists()).toBe(false)
    expect(wrapper.get(`label[for="recherche-entites"]`).text()).toBe('Rechercher une entité')
    expect(appelsVers(appels, 'GET', CHEMIN_ENTITES)).toHaveLength(0)

    await marche.trigger('click')
    await attendre()
    expect(wrapper.find(FORMULAIRE).exists()).toBe(false)
    await entites.trigger('click')
    await attendre()
    expect(wrapper.find(FORMULAIRE).exists()).toBe(true)
  })

  test('ENT-02-S1, S3 : la recherche demande le texte, et chaque résultat porte son type et son indice', async () => {
    const { wrapper, appels } = await chercherEntites(table([SIGOURNEY, ALIEN, STAR_WARS]), 'alien')

    expect(appelsVers(appels, 'GET', CHEMIN_ENTITES).map((appel) => appel.chemin)).toEqual([
      `${CHEMIN_ENTITES}?q=alien&page=0&size=12`,
    ])
    expect(titres(wrapper)).toEqual(['Sigourney Weaver', 'Alien, le huitième passager', 'Star Wars'])
    const personne = wrapper.get(vignetteEntite('tmdb-personne:10205'))
    expect(personne.get('[data-champ="type"]').text()).toBe('Personne')
    expect(personne.get('[data-champ="indice"]').text()).toBe('interprétation — Alien')
    expect(texte(wrapper, '[data-champ="synthese-entites"]')).toBe('3 entités')
  })

  test('ENT-02 : le type choisi est transmis à la recherche', async () => {
    const { wrapper, appels } = await chercherEntites(table([STAR_WARS]), 'star')
    await wrapper.get('#type-entite').setValue('UNIVERS')
    await attendre()

    const lectures = appelsVers(appels, 'GET', CHEMIN_ENTITES).map((appel) => appel.chemin)
    expect(lectures.at(-1)).toBe(`${CHEMIN_ENTITES}?q=star&type=UNIVERS&page=0&size=12`)
  })
})

describe('GererActualiteView, recherche d’entités refusée, sans résultat ou sans source externe', () => {
  test('ENT-02 : un texte de moins de deux caractères n’appelle pas le serveur et dit pourquoi', async () => {
    const { wrapper, appels } = await chercherEntites(table([SIGOURNEY]), 'a')

    expect(appelsVers(appels, 'GET', CHEMIN_ENTITES)).toHaveLength(0)
    expect(texte(wrapper, ALERTE)).toBe('Saisissez au moins 2 caractères.')
  })

  test('ENT-02-S2 : la mention de recherche externe indisponible accompagne les fiches locales', async () => {
    const local = { ...STAR_WARS, externeIndisponible: true }
    const { wrapper } = await chercherEntites(table([local]), 'star wars')

    expect(texte(wrapper, '[data-champ="externe-indisponible"]')).toBe(
      'Recherche externe indisponible : seules les fiches locales sont proposées.',
    )
    expect(titres(wrapper)).toEqual(['Star Wars'])
  })

  test('ENT-02 : sans résultat, la page le dit sans mention d’indisponibilité', async () => {
    const { wrapper } = await chercherEntites(table([]), 'zzzz')

    expect(texte(wrapper, '[data-champ="vide-entites"]')).toBe('Aucune entité ne correspond.')
    expect(texte(wrapper, '[data-champ="externe-indisponible"]')).toBe('')
    expect(texte(wrapper, '[data-champ="locales-incompletes"]')).toBe('')
  })

  test('ENT-21-S5 : plus de 200 fiches locales correspondantes, la page invite à préciser la recherche', async () => {
    const tronquees = [SIGOURNEY, STAR_WARS].map((item) => ({ ...item, localesIncompletes: true }))
    const { wrapper } = await chercherEntites(table(tronquees), 'star')

    const message = wrapper.find('[data-champ="locales-incompletes"]')
    expect(message.element.tagName).toBe('OUTPUT')
    expect(message.text()).toBe('Plus de 200 fiches locales correspondent : précisez votre recherche.')
    expect(titres(wrapper)).toEqual(['Sigourney Weaver', 'Star Wars'])
  })

  test('ENT-21-S6 : liste locale complète, aucun message d’invitation à préciser', async () => {
    const { wrapper } = await chercherEntites(table([SIGOURNEY, STAR_WARS]), 'star')

    expect(texte(wrapper, '[data-champ="locales-incompletes"]')).toBe('')
  })

  test('ENT-21-S5, S6 : une recherche à liste locale complète retire l’invitation de la recherche tronquée', async () => {
    const tronquees = [SIGOURNEY, STAR_WARS].map((item) => ({ ...item, localesIncompletes: true }))
    const parTexte = (appel: AppelApi) => pageEntites(appel.chemin.includes('q=star&') ? tronquees : [STAR_WARS])
    const { wrapper } = await chercherEntites(table([], { [`GET ${CHEMIN_ENTITES}`]: parTexte }), 'star')
    expect(texte(wrapper, '[data-champ="locales-incompletes"]')).not.toBe('')

    await wrapper.get(CHAMP).setValue('star wars')
    await soumettre(wrapper, FORMULAIRE)

    expect(titres(wrapper)).toEqual(['Star Wars'])
    expect(texte(wrapper, '[data-champ="locales-incompletes"]')).toBe('')
  })

  test('une recherche refusée par le serveur affiche son message et propose de réessayer', async () => {
    const { wrapper } = await chercherEntites(table([], { [`GET ${CHEMIN_ENTITES}`]: erreurApi(429, 'Trop de demandes') }))

    expect(texte(wrapper, ALERTE)).toContain('Trop de demandes en peu de temps')
    expect(wrapper.find('[data-entite]').exists()).toBe(false)
  })
})

describe('GererActualiteView, suivre une entité', () => {
  test('ENT-03-S1 : « Suivre » d’un clic envoie une demande sans option, que le serveur complète par défaut', async () => {
    const { wrapper, appels } = await chercherEntites(
      table([ALIEN], { [`POST ${cheminSuiviEntite('tmdb-film:348')}`]: { statut: 201, ...detail({ ...ALIEN, etatSuivi: 'SUIVI' }) } }),
    )
    await cliquer(wrapper, boutonSuiviEntite('tmdb-film:348'))

    const demandes = appelsVers(appels, 'POST', cheminSuiviEntite('tmdb-film:348'))
    expect(demandes).toHaveLength(1)
    expect(demandes[0].corps).toEqual({})
    expect(wrapper.get(boutonSuiviEntite('tmdb-film:348')).attributes('data-etat')).toBe('SUIVI')
    expect(texte(wrapper, '[data-champ="annonce-entites"]')).toBe('Vous suivez « Alien, le huitième passager ».')
  })

  test('ENT-03-S2 : « Ne plus suivre » supprime le suivi et l’annonce', async () => {
    const suivie = { ...ALIEN, etatSuivi: 'SUIVI' }
    const { wrapper, appels } = await chercherEntites(
      table([suivie], { [`DELETE ${cheminSuiviEntite('tmdb-film:348')}`]: { statut: 204 } }),
    )
    expect(wrapper.get(boutonSuiviEntite('tmdb-film:348')).text()).toContain('Suivi')
    await cliquer(wrapper, boutonSuiviEntite('tmdb-film:348'))

    expect(appelsVers(appels, 'DELETE', cheminSuiviEntite('tmdb-film:348'))).toHaveLength(1)
    expect(wrapper.get(boutonSuiviEntite('tmdb-film:348')).attributes('data-etat')).toBe('NON_SUIVI')
    expect(texte(wrapper, '[data-champ="annonce-entites"]')).toBe('Vous ne suivez plus « Alien, le huitième passager ».')
  })
})

describe('GererActualiteView, refus du suivi d’une entité et nombre de personnes', () => {
  test('ENT-03-S3 : un refus du serveur est affiché et la vignette reste non suivie', async () => {
    const refus = erreurApi(400, 'Type d’événement inconnu : TOURNEES', 'DONNEE_INVALIDE')
    const { wrapper } = await chercherEntites(table([ALIEN], { [`POST ${cheminSuiviEntite('tmdb-film:348')}`]: refus }))
    await cliquer(wrapper, boutonSuiviEntite('tmdb-film:348'))

    expect(texte(wrapper, ALERTE)).toBe('Type d’événement inconnu : TOURNEES')
    expect(wrapper.get(boutonSuiviEntite('tmdb-film:348')).attributes('data-etat')).toBe('NON_SUIVI')
  })

  test('une entité disparue (404) est dite indisponible et la recherche est relue', async () => {
    const { wrapper, appels } = await chercherEntites(
      table([ALIEN], { [`POST ${cheminSuiviEntite('tmdb-film:348')}`]: erreurApi(404, 'Not Found') }),
    )
    await cliquer(wrapper, boutonSuiviEntite('tmdb-film:348'))

    expect(texte(wrapper, ALERTE)).toBe('« Alien, le huitième passager » n’est plus disponible.')
    expect(appelsVers(appels, 'GET', CHEMIN_ENTITES)).toHaveLength(2)
  })

  test('ENT-11 : le nombre de personnes n’est écrit que pour un univers à partir de 5, jamais pour une personne', async () => {
    const { wrapper } = await chercherEntites(table([SIGOURNEY, STAR_WARS]), 'star')

    expect(wrapper.get(vignetteEntite('univers:star-wars')).get('[data-champ="suiveurs"]').text()).toBe('12 personnes suivent')
    expect(wrapper.get(vignetteEntite('tmdb-personne:10205')).find('[data-champ="suiveurs"]').exists()).toBe(false)
  })
})

describe('GererActualiteView, panneau d’options', () => {
  test('ENT-03-S4 : le panneau propose tous les types cochés et le territoire par défaut, sans fonction pour une œuvre', async () => {
    const { wrapper, appels } = await chercherEntites(table([ALIEN], { [`GET ${cheminDetail('tmdb-film:348')}`]: detail(ALIEN) }))
    await cliquer(wrapper, boutonOptions('tmdb-film:348'))

    expect(appelsVers(appels, 'GET', cheminDetail('tmdb-film:348'))).toHaveLength(1)
    const panneau = wrapper.get('.panneau-options')
    expect(panneau.findAll('fieldset legend').map((legende) => legende.text())).toEqual(['Types d’événements'])
    expect(panneau.findAll('fieldset label').map((libelle) => libelle.text())).toEqual(['Actualités', 'Bandes-annonces', 'Sorties'])
    expect(panneau.findAll('input[type="checkbox"]').every((caseACocher) => (caseACocher.element as HTMLInputElement).checked)).toBe(true)
    expect((panneau.get('select').element as HTMLSelectElement).value).toBe('FR')
    expect(wrapper.get(boutonOptions('tmdb-film:348')).attributes('aria-expanded')).toBe('true')
  })

  test('ENT-07 : une personne propose en plus ses cinq fonctions, toutes cochées', async () => {
    const { wrapper } = await chercherEntites(table([SIGOURNEY], { [`GET ${cheminDetail('tmdb-personne:10205')}`]: detail(SIGOURNEY) }))
    await cliquer(wrapper, boutonOptions('tmdb-personne:10205'))

    const panneau = wrapper.get('.panneau-options')
    expect(panneau.findAll('fieldset legend').map((legende) => legende.text())).toEqual(['Types d’événements', 'Fonctions'])
    expect(panneau.findAll('fieldset')[1].findAll('label').map((libelle) => libelle.text())).toEqual([
      'Interprétation', 'Réalisation', 'Scénario', 'Composition', 'Doublage',
    ])
  })
})

describe('GererActualiteView, suivi d’une entité avec des options', () => {
  test('ENT-03 : suivre avec les options choisies envoie types, territoire et fonctions', async () => {
    const { wrapper, appels } = await chercherEntites(
      table([SIGOURNEY], {
        [`GET ${cheminDetail('tmdb-personne:10205')}`]: detail(SIGOURNEY),
        [`POST ${cheminSuiviEntite('tmdb-personne:10205')}`]: { statut: 201, ...detail({ ...SIGOURNEY, etatSuivi: 'SUIVI' }) },
      }),
    )
    await cliquer(wrapper, boutonOptions('tmdb-personne:10205'))
    await wrapper.get('.panneau-options input[value="BANDES_ANNONCES"]').setValue(false)
    await wrapper.get('.panneau-options input[value="INTERPRETATION"]').setValue(false)
    await wrapper.get('.panneau-options select').setValue('BE')
    await soumettre(wrapper, '.panneau-options')

    expect(appelsVers(appels, 'POST', cheminSuiviEntite('tmdb-personne:10205'))[0].corps).toEqual({
      evenements: ['ACTUALITES', 'SORTIES'],
      territoire: 'BE',
      fonctions: ['REALISATION', 'SCENARIO', 'COMPOSITION', 'DOUBLAGE'],
    })
    expect(wrapper.get(boutonSuiviEntite('tmdb-personne:10205')).attributes('data-etat')).toBe('SUIVI')
    expect(wrapper.find('.panneau-options').exists()).toBe(false)
  })

  test('ENT-03 : aucun type d’événement coché, aucune demande n’est envoyée et le panneau le dit', async () => {
    const { wrapper, appels } = await chercherEntites(table([ALIEN], { [`GET ${cheminDetail('tmdb-film:348')}`]: detail(ALIEN) }))
    await cliquer(wrapper, boutonOptions('tmdb-film:348'))
    for (const valeur of OPTIONS_PAR_DEFAUT.evenements) await wrapper.get(`.panneau-options input[value="${valeur}"]`).setValue(false)
    await soumettre(wrapper, '.panneau-options')

    expect(appelsVers(appels, 'POST', cheminSuiviEntite('tmdb-film:348'))).toHaveLength(0)
    expect(texte(wrapper, '.panneau-options [data-champ="erreur-options"]')).toBe('Cochez au moins un type d’événement.')
  })
})

describe('GererActualiteView, options d’une entité déjà suivie', () => {
  test('ENT-03 : pour une entité suivie, le panneau reprend ses options et l’enregistrement les remplace', async () => {
    const suivie = { ...ALIEN, etatSuivi: 'SUIVI' }
    const choisies = { evenements: ['SORTIES'], territoire: 'BE' }
    const { wrapper, appels } = await chercherEntites(
      table([suivie], {
        [`GET ${cheminDetail('tmdb-film:348')}`]: detail(suivie, { optionsChoisies: choisies }),
        [`DELETE ${cheminSuiviEntite('tmdb-film:348')}`]: { statut: 204 },
        [`POST ${cheminSuiviEntite('tmdb-film:348')}`]: { statut: 201, ...detail(suivie) },
      }),
    )
    await cliquer(wrapper, boutonOptions('tmdb-film:348'))

    expect(valeursCochees(wrapper)).toEqual(['SORTIES'])
    expect((wrapper.get('.panneau-options select').element as HTMLSelectElement).value).toBe('BE')

    await wrapper.get('.panneau-options input[value="ACTUALITES"]').setValue(true)
    await soumettre(wrapper, '.panneau-options')

    const ordre = appels.filter((appel) => appel.chemin === cheminSuiviEntite('tmdb-film:348')).map((appel) => appel.methode)
    expect(ordre).toEqual(['DELETE', 'POST'])
    expect(appelsVers(appels, 'POST', cheminSuiviEntite('tmdb-film:348'))[0].corps).toEqual({
      evenements: ['ACTUALITES', 'SORTIES'],
      territoire: 'BE',
    })
    expect(wrapper.get(boutonSuiviEntite('tmdb-film:348')).attributes('data-etat')).toBe('SUIVI')
  })
})

const IDENTIFIANT_ARTISTE = 'mb-artiste:11111111-1111-4111-8111-111111111111'
const NIRVANA = entite(IDENTIFIANT_ARTISTE, 'ARTISTE', 'Nirvana', 'groupe, 1987')
const OPTIONS_ARTISTE = {
  evenements: ['ACTUALITES', 'PARUTIONS', 'REEDITIONS', 'PARTICIPATIONS'],
  territoireParDefaut: 'FR',
  fonctions: [],
  formats: ['VINYLE', 'CD', 'CASSETTE', 'NUMERIQUE'],
  evenementsParDefaut: ['ACTUALITES', 'PARUTIONS'],
}

const tableArtiste = (extra: TableApi = {}) =>
  table([NIRVANA], { [`GET ${cheminDetail(IDENTIFIANT_ARTISTE)}`]: detail(NIRVANA, { options: OPTIONS_ARTISTE }), ...extra })

describe('GererActualiteView, vignette et panneau d’un artiste (ENT-14, ENT-15)', () => {
  test('ENT-14 : la vignette d’un artiste porte son type et l’icône musicale', async () => {
    const { wrapper } = await chercherEntites(tableArtiste(), 'nirvana')

    expect(wrapper.get(`${vignetteEntite(IDENTIFIANT_ARTISTE)} [data-champ="type"]`).text()).toBe('Artiste')
    expect(wrapper.get(`${vignetteEntite(IDENTIFIANT_ARTISTE)} [data-icone]`).attributes('data-icone')).toBe('musique')
  })

  test('ENT-14, ENT-15 : le panneau d’un artiste propose ses événements et ses formats, seuls actualités et parutions cochés', async () => {
    const { wrapper } = await chercherEntites(tableArtiste(), 'nirvana')
    await cliquer(wrapper, boutonOptions(IDENTIFIANT_ARTISTE))

    const panneau = wrapper.get('.panneau-options')
    expect(panneau.findAll('fieldset legend').map((legende) => legende.text())).toEqual(['Types d’événements', 'Formats d’édition'])
    expect(panneau.findAll('fieldset')[0].findAll('label').map((libelle) => libelle.text())).toEqual([
      'Actualités', 'Nouvelles parutions', 'Rééditions', 'Participations et crédits',
    ])
    expect(panneau.findAll('fieldset')[1].findAll('label').map((libelle) => libelle.text())).toEqual([
      'Vinyle', 'CD', 'Cassette', 'Numérique',
    ])
    expect(valeursCochees(wrapper)).toEqual(['ACTUALITES', 'PARUTIONS'])
  })
})

describe('GererActualiteView, suivi d’un artiste avec formats (ENT-14, ENT-12)', () => {
  test('ENT-14 : suivre avec des formats cochés envoie les formats, dans l’ordre proposé', async () => {
    const { wrapper, appels } = await chercherEntites(
      tableArtiste({
        [`POST ${cheminSuiviEntite(IDENTIFIANT_ARTISTE)}`]: { statut: 201, ...detail({ ...NIRVANA, etatSuivi: 'SUIVI' }) },
      }),
      'nirvana',
    )
    await cliquer(wrapper, boutonOptions(IDENTIFIANT_ARTISTE))
    await wrapper.get('.panneau-options input[value="CD"]').setValue(true)
    await wrapper.get('.panneau-options input[value="VINYLE"]').setValue(true)
    await wrapper.get('.panneau-options input[value="REEDITIONS"]').setValue(true)
    await soumettre(wrapper, '.panneau-options')

    expect(appelsVers(appels, 'POST', cheminSuiviEntite(IDENTIFIANT_ARTISTE))[0].corps).toEqual({
      evenements: ['ACTUALITES', 'PARUTIONS', 'REEDITIONS'],
      territoire: 'FR',
      formats: ['VINYLE', 'CD'],
    })
  })

  test('ENT-14 : pour un artiste suivi, le panneau reprend les formats choisis', async () => {
    const suivi = { ...NIRVANA, etatSuivi: 'SUIVI' }
    const choisies = { evenements: ['PARUTIONS'], territoire: 'BE', formats: ['CASSETTE'] }
    const { wrapper } = await chercherEntites(
      table([suivi], {
        [`GET ${cheminDetail(IDENTIFIANT_ARTISTE)}`]: detail(suivi, { options: OPTIONS_ARTISTE, optionsChoisies: choisies }),
      }),
      'nirvana',
    )
    await cliquer(wrapper, boutonOptions(IDENTIFIANT_ARTISTE))

    expect(valeursCochees(wrapper)).toEqual(['PARUTIONS', 'CASSETTE'])
  })

  test('ENT-12 : la mention de MusicBrainz est écrite en texte avec celle de TMDB', async () => {
    const { wrapper } = await chercherEntites(tableArtiste(), 'nirvana')

    const mention = texte(wrapper, '[data-champ="mentions-source"]')
    expect(mention).toContain('MusicBrainz')
    expect(mention).toContain('CC0')
    expect(mention).toContain('TMDB')
  })
})

describe('GererActualiteView, remplacement des options d’un suivi', () => {
  test('ENT-03 : si le nouveau suivi est refusé après la fin de l’ancien, l’ancien est rétabli et le refus affiché', async () => {
    const suivie = { ...ALIEN, etatSuivi: 'SUIVI' }
    const choisies = { evenements: ['SORTIES'], territoire: 'BE' }
    const refus = erreurApi(400, 'Territoire inconnu : ZZ')
    let envois = 0
    const { wrapper, appels } = await chercherEntites(
      table([suivie], {
        [`GET ${cheminDetail('tmdb-film:348')}`]: detail(suivie, { optionsChoisies: choisies }),
        [`DELETE ${cheminSuiviEntite('tmdb-film:348')}`]: { statut: 204 },
        [`POST ${cheminSuiviEntite('tmdb-film:348')}`]: () => (envois++ === 0 ? refus : { statut: 201, ...detail(suivie) }),
      }),
    )
    await cliquer(wrapper, boutonOptions('tmdb-film:348'))
    await wrapper.get('.panneau-options input[value="ACTUALITES"]').setValue(true)
    await soumettre(wrapper, '.panneau-options')

    const envoyes = appelsVers(appels, 'POST', cheminSuiviEntite('tmdb-film:348')).map((appel) => appel.corps)
    expect(envoyes[1]).toEqual({ evenements: ['SORTIES'], territoire: 'BE' })
    expect(texte(wrapper, ALERTE)).toBe('Territoire inconnu : ZZ')
    expect(wrapper.get(boutonSuiviEntite('tmdb-film:348')).attributes('data-etat')).toBe('SUIVI')
  })

  test('ENT-03 : un suivi créé ailleurs depuis la recherche est remplacé, non ignoré, quand on enregistre ses options', async () => {
    const suivie = { ...ALIEN, etatSuivi: 'SUIVI' }
    const { wrapper, appels } = await chercherEntites(
      table([ALIEN], {
        [`GET ${cheminDetail('tmdb-film:348')}`]: detail(suivie, { optionsChoisies: { evenements: ['SORTIES'], territoire: 'BE' } }),
        [`DELETE ${cheminSuiviEntite('tmdb-film:348')}`]: { statut: 204 },
        [`POST ${cheminSuiviEntite('tmdb-film:348')}`]: { statut: 201, ...detail(suivie) },
      }),
    )
    await cliquer(wrapper, boutonOptions('tmdb-film:348'))
    await wrapper.get('.panneau-options input[value="ACTUALITES"]').setValue(true)
    await soumettre(wrapper, '.panneau-options')

    const ordre = appels.filter((appel) => appel.chemin === cheminSuiviEntite('tmdb-film:348')).map((appel) => appel.methode)
    expect(ordre).toEqual(['DELETE', 'POST'])
    expect(appelsVers(appels, 'POST', cheminSuiviEntite('tmdb-film:348'))[0].corps).toEqual({
      evenements: ['ACTUALITES', 'SORTIES'],
      territoire: 'BE',
    })
  })
})

describe('GererActualiteView, échec de l’enregistrement des options', () => {
  test('ENT-03 : si l’ancien suivi ne peut pas non plus être rétabli, la personne apprend qu’il est supprimé', async () => {
    const suivie = { ...ALIEN, etatSuivi: 'SUIVI' }
    const { wrapper } = await chercherEntites(
      table([suivie], {
        [`GET ${cheminDetail('tmdb-film:348')}`]: detail(suivie, { optionsChoisies: { evenements: ['SORTIES'], territoire: 'BE' } }),
        [`DELETE ${cheminSuiviEntite('tmdb-film:348')}`]: { statut: 204 },
        [`POST ${cheminSuiviEntite('tmdb-film:348')}`]: erreurApi(429, 'Trop de demandes'),
      }),
    )
    await cliquer(wrapper, boutonOptions('tmdb-film:348'))
    await wrapper.get('.panneau-options input[value="ACTUALITES"]').setValue(true)
    await soumettre(wrapper, '.panneau-options')

    const alertes = wrapper.findAll(ALERTE).map((alerte) => alerte.text())
    expect(alertes.some((alerte) => alerte.includes('a été supprimé') && alerte.includes('Alien'))).toBe(true)
    expect(alertes.some((alerte) => alerte.includes('Trop de demandes'))).toBe(true)
  })

  test('un refus de l’enregistrement des options est dit dans le panneau, à côté du bouton', async () => {
    const { wrapper } = await chercherEntites(
      table([ALIEN], {
        [`GET ${cheminDetail('tmdb-film:348')}`]: detail(ALIEN),
        [`POST ${cheminSuiviEntite('tmdb-film:348')}`]: erreurApi(400, 'Territoire inconnu : ZZ'),
      }),
    )
    await cliquer(wrapper, boutonOptions('tmdb-film:348'))
    await soumettre(wrapper, '.panneau-options')

    expect(texte(wrapper, '.panneau-options [data-champ="erreur-options"]')).toBe('Territoire inconnu : ZZ')
  })
})

describe('GererActualiteView, panneau d’options : fermeture, panne et noms accessibles', () => {
  test('« Fermer » replie le panneau et rend le focus au bouton « Options »', async () => {
    const { wrapper } = await chercherEntites(table([ALIEN], { [`GET ${cheminDetail('tmdb-film:348')}`]: detail(ALIEN) }))
    await cliquer(wrapper, boutonOptions('tmdb-film:348'))
    ;(wrapper.get('.panneau-options button[data-action-fermer]').element as HTMLElement).focus()
    await cliquer(wrapper, '.panneau-options button[data-action-fermer]')

    expect(wrapper.find('.panneau-options').exists()).toBe(false)
    expect(wrapper.get(boutonOptions('tmdb-film:348')).attributes('aria-expanded')).toBe('false')
    expect(document.activeElement).toBe(wrapper.get(boutonOptions('tmdb-film:348')).element)
  })

  test('une lecture des options qui échoue est dite dans le panneau, sans bloquer la vignette', async () => {
    const panne = erreurApi(500, 'Panne du serveur')
    const { wrapper } = await chercherEntites(table([ALIEN], { [`GET ${cheminDetail('tmdb-film:348')}`]: panne }))
    await cliquer(wrapper, boutonOptions('tmdb-film:348'))

    expect(texte(wrapper, '.panneau-options [data-champ="erreur-options"]')).toBe('Panne du serveur')
    expect(wrapper.find('.panneau-options input[type="checkbox"]').exists()).toBe(false)
    expect(wrapper.find(boutonSuiviEntite('tmdb-film:348')).exists()).toBe(true)
  })

  test('les cases et la liste du panneau ont un nom accessible : légende de groupe et étiquettes', async () => {
    const { wrapper } = await chercherEntites(table([SIGOURNEY], { [`GET ${cheminDetail('tmdb-personne:10205')}`]: detail(SIGOURNEY) }))
    await cliquer(wrapper, boutonOptions('tmdb-personne:10205'))

    const panneau = wrapper.get('.panneau-options')
    for (const champ of panneau.findAll('input, select')) {
      const etiquette = champ.element.closest('label') ?? panneau.find(`label[for="${champ.attributes('id')}"]`).element
      expect(etiquette).toBeTruthy()
    }
    const identifiants = wrapper.findAll('[id]').map((element) => element.attributes('id'))
    expect(new Set(identifiants).size).toBe(identifiants.length)
  })
})

describe('GererActualiteView, mentions de source, images et mises en page des entités', () => {
  test('ENT-10 : la mention de TMDB et de JustWatch est du texte dans la famille des entités', async () => {
    const { wrapper } = await chercherEntites(table([ALIEN]))

    const mention = texte(wrapper, '[data-champ="mentions-source"]')
    expect(mention).toContain('TMDB')
    expect(mention).toContain('JustWatch')
    expect(wrapper.find('[data-champ="mentions-source"] img, [data-champ="mentions-source"] a').exists()).toBe(false)
  })

  test('ENT-10-S2 : aucune image, aucune adresse externe, aucune requête hors du serveur', async () => {
    const { wrapper, appels } = await chercherEntites(
      table([SIGOURNEY, ALIEN, STAR_WARS], { [`GET ${cheminDetail('tmdb-film:348')}`]: detail(ALIEN) }),
    )
    await cliquer(wrapper, boutonOptions('tmdb-film:348'))

    expect(wrapper.find('img, image, use, [src], [style*="url("]').exists()).toBe(false)
    expect(wrapper.html()).not.toMatch(/https?:\/\//)
    expect(appels.every((appel) => appel.chemin.startsWith('/api/v1/'))).toBe(true)
  })

  test('un nom et un indice d’une source externe restent du texte : aucune balise n’est interprétée', async () => {
    const piege = entite('tmdb-personne:1', 'PERSONNE', '<img src=x onerror=alert(1)>', '<b>gras</b>')
    const { wrapper } = await chercherEntites(table([piege]))

    const carte = wrapper.get(vignetteEntite('tmdb-personne:1'))
    expect(carte.get('h2').text()).toBe('<img src=x onerror=alert(1)>')
    expect(carte.get('[data-champ="indice"]').text()).toBe('<b>gras</b>')
    expect(carte.find('b').exists()).toBe(false)
    expect(wrapper.find('img').exists()).toBe(false)
  })

  test.each(IDENTIFIANTS)('ENT-03 : la mise en page « %s » restitue les vignettes d’entités avec leurs boutons', async (identifiant) => {
    const { wrapper } = await chercherEntites(table([SIGOURNEY, STAR_WARS], {}, identifiant))

    expect(wrapper.get('[data-liste-entites]').attributes('data-liste-entites')).toBe(identifiant)
    expect(titres(wrapper)).toEqual(['Sigourney Weaver', 'Star Wars'])
    expect(wrapper.findAll('[data-entite] button[data-action="suivi"]')).toHaveLength(2)
    expect(wrapper.findAll('[data-entite] button[data-action-options]')).toHaveLength(2)
  })
})

describe('GererActualiteView, liste locale incomplète dans les quatre mises en page (ENT-21)', () => {
  test.each(IDENTIFIANTS)('ENT-21-S5 : la mise en page « %s » garde l’invitation à préciser la recherche', async (identifiant) => {
    const tronquees = [SIGOURNEY, STAR_WARS].map((item) => ({ ...item, localesIncompletes: true }))
    const { wrapper } = await chercherEntites(table(tronquees, {}, identifiant), 'star')

    expect(wrapper.get('[data-liste-entites]').attributes('data-liste-entites')).toBe(identifiant)
    expect(texte(wrapper, '[data-champ="locales-incompletes"]')).toBe(
      'Plus de 200 fiches locales correspondent : précisez votre recherche.',
    )
  })
})

describe('DecouvrirView, logo de TMDB dans les quatre mises en page (ENT-10)', () => {
  test.each(IDENTIFIANTS)('ENT-10 : la mise en page « %s » montre le logo de TMDB avec sa mention', async (identifiant) => {
    const { wrapper } = await chercherEntites(table([ALIEN], {}, identifiant))

    expect(wrapper.get('[data-liste-entites]').attributes('data-liste-entites')).toBe(identifiant)
    verifierLogoTmdb(wrapper, 'mentions-source')
    expect(texte(wrapper, '[data-champ="mentions-source"]')).toContain('ni approuvé ni certifié par TMDB')
  })
})
