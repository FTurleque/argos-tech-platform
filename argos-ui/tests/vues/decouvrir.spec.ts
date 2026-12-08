// Page « Découvrir » (SUJ-02, SUJ-03, SUJ-04, SUJ-05, SUJ-07) : catalogue des sujets en vignettes, onglet de catégorie,
// recherche, filtre « Suivis », pagination, bouton à trois états et son geste au survol et au clavier ; états de
// chargement, vide et d'erreur ; mêmes informations dans les quatre mises en page.
import { describe, expect, test, vi as simulation } from 'vitest'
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
  textes,
  type AppelApi,
  type TableApi,
} from './support'

const CHEMIN = '/api/v1/sujets'

function sujet(id: string, libelle: string, extra: Record<string, unknown> = {}) {
  return {
    id,
    libelle,
    description: `Description de ${libelle}.`,
    categorie: 'developpement',
    icone: 'langage',
    etatSuivi: 'NON_SUIVI',
    elements30j: 3,
    ...extra,
  }
}

const PYTHON = sujet('python', 'Python', { etatSuivi: 'SUIVI', elements30j: 12, comptes: 41 })
const DOCKER = sujet('docker', 'Docker', { etatSuivi: 'INCLUS', icone: 'outil', elements30j: 7 })
const KOTLIN = sujet('kotlin', 'Kotlin', { elements30j: 0 })

function page(items: unknown[], total = items.length, numero = 0) {
  return { corps: { items, page: numero, size: 12, total } }
}

function miseEnPage(identifiant: string) {
  return { corps: { miseEnPage: identifiant, message: null, profilsActifs: [] } }
}

const vignette = (identifiant: string) => `[data-sujet="${identifiant}"]`

describe('DecouvrirView', () => {
  test('SUJ-02-S1 : l’onglet « Développement » s’ouvre, sous un titre de niveau 1, avec une vignette par sujet', async () => {
    const appels = simulerApi({ [`GET ${CHEMIN}`]: page([DOCKER, KOTLIN, PYTHON]) })
    const { wrapper } = await monter('/decouvrir')

    expect(texte(wrapper, 'h1')).toBe('Découvrir')
    expect(wrapper.get('[role="tab"][aria-selected="true"]').text()).toBe('Développement')
    expect(wrapper.get('[role="tablist"]').attributes('aria-label')).toBe('Catégories de sujets')
    expect(textes(wrapper, '[data-sujet] h2')).toEqual(['Docker', 'Kotlin', 'Python'])
    expect(appelsVers(appels, 'GET', CHEMIN)[0].chemin).toBe(`${CHEMIN}?categorie=developpement&page=0&size=12`)
    expect(texte(wrapper, '[data-champ="synthese"]')).toBe('3 sujets')
  })

  test('SUJ-02-S5 : une vignette porte l’icône, le libellé, la description et les indicateurs, et reflète l’état de suivi', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([PYTHON, DOCKER, KOTLIN]) })
    const { wrapper } = await monter('/decouvrir')

    const python = wrapper.get(vignette('python'))
    expect(python.get('h2').text()).toBe('Python')
    expect(python.get('[data-champ="description"]').text()).toBe('Description de Python.')
    expect(python.get('svg[aria-hidden="true"]').attributes('focusable')).toBe('false')
    expect(python.get('[data-champ="activite"]').text()).toBe('12 éléments sur 30 jours')
    expect(python.get('[data-champ="suiveurs"]').text()).toBe('41 personnes suivent')
    expect(python.get('button').text()).toContain('Suivi')
    expect(python.get('button').attributes('data-etat')).toBe('SUIVI')

    const kotlin = wrapper.get(vignette('kotlin'))
    expect(kotlin.get('button').text()).toContain('Suivre')
    expect(kotlin.get('[data-champ="activite"]').text()).toBe('Aucun élément sur 30 jours')
    expect(kotlin.find('[data-champ="suiveurs"]').exists()).toBe(false)
  })

  test('SUJ-05-S1 : un sujet inclus par l’équipe dit « Inclus » et n’a aucun bouton', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([DOCKER]) })
    const { wrapper } = await monter('/decouvrir')

    const docker = wrapper.get(vignette('docker'))
    expect(docker.get('[data-champ="inclus"]').text()).toBe('Inclus')
    expect(docker.get('[data-champ="precision"]').text()).toBe('Votre équipe suit ce sujet.')
    expect(docker.find('button').exists()).toBe(false)
  })

  test('SUJ-02-S2 : la recherche demande le texte saisi et revient à la première page', async () => {
    const appels = simulerApi({ [`GET ${CHEMIN}`]: page([KOTLIN]) })
    const { wrapper } = await monter('/decouvrir')

    await wrapper.get('input[type="search"]').setValue('jvm')
    await soumettre(wrapper, 'form[role="search"]')

    expect(appelsVers(appels, 'GET', CHEMIN).map((appel) => appel.chemin)).toEqual([
      `${CHEMIN}?categorie=developpement&page=0&size=12`,
      `${CHEMIN}?categorie=developpement&q=jvm&page=0&size=12`,
    ])
  })

  test('la recherche a un nom accessible, et le formulaire est une région de recherche', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([KOTLIN]) })
    const { wrapper } = await monter('/decouvrir')

    const champ = wrapper.get('input[type="search"]')
    expect(wrapper.get(`label[for="${champ.attributes('id')}"]`).text()).toBe('Rechercher un sujet')
    expect(wrapper.get('form[role="search"] button[type="submit"]').text()).toBe('Rechercher')
  })

  test('SUJ-02-S4 : le filtre « Suivis » demande les sujets suivis seulement, et se retire', async () => {
    const appels = simulerApi({ [`GET ${CHEMIN}`]: page([PYTHON, DOCKER]) })
    const { wrapper } = await monter('/decouvrir')

    await wrapper.get('input[data-filtre="suivis"]').setValue(true)
    await attendre()
    await wrapper.get('input[data-filtre="suivis"]').setValue(false)
    await attendre()

    expect(appelsVers(appels, 'GET', CHEMIN).map((appel) => appel.chemin)).toEqual([
      `${CHEMIN}?categorie=developpement&page=0&size=12`,
      `${CHEMIN}?categorie=developpement&suivis=true&page=0&size=12`,
      `${CHEMIN}?categorie=developpement&page=0&size=12`,
    ])
    expect(wrapper.get('label[for="filtre-suivis"]').text()).toBe('Suivis')
  })

  test('la pagination lit la page demandée et garde le total', async () => {
    const appels = simulerApi({
      [`GET ${CHEMIN}`]: (appel) => (appel.chemin.includes('page=1') ? page([KOTLIN], 14, 1) : page([PYTHON], 14, 0)),
    })
    const { wrapper } = await monter('/decouvrir')

    expect(texte(wrapper, '[data-champ="synthese"]')).toBe('14 sujets')
    expect(texte(wrapper, '[data-champ="position-sujets"]')).toBe('Page 1 sur 2')
    await cliquer(wrapper, '[data-page="suivante"]')
    expect(appelsVers(appels, 'GET', CHEMIN)[1].chemin).toBe(`${CHEMIN}?categorie=developpement&page=1&size=12`)
    expect(textes(wrapper, '[data-sujet] h2')).toEqual(['Kotlin'])
  })

  test('chargement : un message annonce la lecture, puis disparaît', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([KOTLIN]) })
    const liberer = retenirReponse(`${CHEMIN}?categorie=developpement&page=0&size=12`)
    const { wrapper } = await monter('/decouvrir')

    expect(texte(wrapper, '[data-champ="chargement"]')).toBe('Chargement des sujets…')
    await liberer()
    expect(wrapper.find('[data-champ="chargement"]').exists()).toBe(false)
    expect(wrapper.find(vignette('kotlin')).exists()).toBe(true)
  })

  test('vide : sans sujet, la page le dit et propose d’effacer la recherche', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([]) })
    const { wrapper } = await monter('/decouvrir')

    expect(texte(wrapper, '[data-champ="vide"]')).toContain('Aucun sujet ne correspond.')
    expect(wrapper.find('[data-sujet]').exists()).toBe(false)
    expect(texte(wrapper, '[data-champ="synthese"]')).toBe('')
  })

  test('erreur : le message du serveur s’affiche avec « Réessayer », qui relit la page', async () => {
    let echec = true
    const appels = simulerApi({
      [`GET ${CHEMIN}`]: () => (echec ? erreurApi(503, 'Catalogue indisponible.') : page([KOTLIN])),
    })
    const { wrapper } = await monter('/decouvrir')

    expect(texte(wrapper, '[role="alert"]')).toContain('Catalogue indisponible.')
    echec = false
    await cliquer(wrapper, '[role="alert"] button')
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(wrapper.find(vignette('kotlin')).exists()).toBe(true)
    expect(appelsVers(appels, 'GET', CHEMIN)).toHaveLength(2)
  })

  test('un texte du catalogue reste du texte : aucune balise n’est interprétée', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([sujet('piege', '<img src=x onerror=alert(1)>', { description: '<b>gras</b>' })]) })
    const { wrapper } = await monter('/decouvrir')

    const carte = wrapper.get(vignette('piege'))
    expect(carte.get('h2').text()).toBe('<img src=x onerror=alert(1)>')
    expect(carte.get('[data-champ="description"]').text()).toBe('<b>gras</b>')
    expect(carte.find('b').exists()).toBe(false)
    expect(wrapper.find('img').exists()).toBe(false)
  })

  test('SUJ-07 : la page ne contient aucune image, aucune adresse externe et dessine l’icône embarquée', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([PYTHON, DOCKER, KOTLIN, sujet('film', 'Film', { icone: 'film' })]) })
    const { wrapper } = await monter('/decouvrir')

    expect(wrapper.findAll('svg')).toHaveLength(4)
    expect(wrapper.find('img, image, use, [src], [style*="url("]').exists()).toBe(false)
    expect(wrapper.html()).not.toMatch(/https?:\/\//)
  })
})

describe('DecouvrirView, suivre et ne plus suivre', () => {
  function tableSuivi(corps: unknown[]): TableApi {
    return {
      [`GET ${CHEMIN}`]: page(corps),
      [`POST ${CHEMIN}/kotlin/suivi`]: { statut: 201, corps: { ...KOTLIN, etatSuivi: 'SUIVI' } },
      [`DELETE ${CHEMIN}/python/suivi`]: { statut: 204 },
    }
  }

  test('SUJ-03-S1 : « Suivre » demande le suivi, la vignette passe à « Suivi » et le changement est annoncé', async () => {
    const appels = simulerApi(tableSuivi([KOTLIN, PYTHON]))
    const { wrapper } = await monter('/decouvrir')

    await cliquer(wrapper, `${vignette('kotlin')} button`)

    expect(appelsVers(appels, 'POST', `${CHEMIN}/kotlin/suivi`)).toHaveLength(1)
    expect(wrapper.get(`${vignette('kotlin')} button`).attributes('data-etat')).toBe('SUIVI')
    expect(wrapper.get(`${vignette('kotlin')} button`).text()).toContain('Suivi')
    expect(texte(wrapper, '[data-champ="annonce"]')).toBe('Vous suivez « Kotlin ».')
  })

  test('SUJ-04-S1 : « Suivi » retire le suivi, la vignette repasse à « Suivre » et le changement est annoncé', async () => {
    const appels = simulerApi(tableSuivi([KOTLIN, PYTHON]))
    const { wrapper } = await monter('/decouvrir')

    await cliquer(wrapper, `${vignette('python')} button`)

    expect(appelsVers(appels, 'DELETE', `${CHEMIN}/python/suivi`)).toHaveLength(1)
    expect(wrapper.get(`${vignette('python')} button`).attributes('data-etat')).toBe('NON_SUIVI')
    expect(wrapper.get(`${vignette('python')} button`).text()).toContain('Suivre')
    expect(texte(wrapper, '[data-champ="annonce"]')).toBe('Vous ne suivez plus « Python ».')
  })

  test('SUJ-05 : « Ne plus suivre » s’affiche au survol, puis revient à « Suivi »', async () => {
    simulerApi(tableSuivi([PYTHON]))
    const { wrapper } = await monter('/decouvrir')
    const bouton = wrapper.get(`${vignette('python')} button`)

    expect(bouton.text()).toContain('Suivi')
    await bouton.trigger('mouseenter')
    expect(bouton.text()).toContain('Ne plus suivre')
    await bouton.trigger('mouseleave')
    expect(bouton.text()).toContain('Suivi')
    expect(bouton.text()).not.toContain('Ne plus suivre')
  })

  test('SUJ-05 : « Ne plus suivre » s’affiche aussi au focus clavier, et le nom accessible nomme le sujet', async () => {
    simulerApi(tableSuivi([PYTHON, KOTLIN]))
    const { wrapper } = await monter('/decouvrir')
    const bouton = wrapper.get(`${vignette('python')} button`)

    await bouton.trigger('focus')
    expect(bouton.text()).toBe('Ne plus suivre Python')
    await bouton.trigger('blur')
    expect(bouton.text()).toBe('Suivi Python')
    expect(wrapper.get(`${vignette('kotlin')} button`).text()).toBe('Suivre Kotlin')
  })

  test('le focus reste sur le bouton après l’action : le suivi ne déplace pas le clavier', async () => {
    simulerApi(tableSuivi([KOTLIN, PYTHON]))
    const { wrapper } = await monter('/decouvrir')
    const bouton = wrapper.get(`${vignette('kotlin')} button`)
    ;(bouton.element as HTMLElement).focus()

    await bouton.trigger('click')
    await attendre()

    expect(document.activeElement).toBe(wrapper.get(`${vignette('kotlin')} button`).element)
  })

  test('une demande en cours n’en lance pas une seconde', async () => {
    const appels = simulerApi(tableSuivi([KOTLIN]))
    const liberer = retenirReponse(`${CHEMIN}/kotlin/suivi`)
    const { wrapper } = await monter('/decouvrir')

    await wrapper.get(`${vignette('kotlin')} button`).trigger('click')
    await wrapper.get(`${vignette('kotlin')} button`).trigger('click')
    expect(wrapper.get(`${vignette('kotlin')} button`).attributes('aria-disabled')).toBe('true')
    await liberer()

    expect(appelsVers(appels, 'POST', `${CHEMIN}/kotlin/suivi`)).toHaveLength(1)
    expect(wrapper.get(`${vignette('kotlin')} button`).attributes('aria-disabled')).toBeUndefined()
  })

  test('SUJ-05 : un suivi refusé parce que l’équipe inclut le sujet le dit et relit le catalogue', async () => {
    let inclus = false
    const appels = simulerApi({
      [`GET ${CHEMIN}`]: () => page([inclus ? { ...KOTLIN, etatSuivi: 'INCLUS' } : KOTLIN]),
      [`POST ${CHEMIN}/kotlin/suivi`]: () => {
        inclus = true
        return erreurApi(409, 'Sujet inclus par un abonnement d’équipe', 'SUJET_INCLUS')
      },
    })
    const { wrapper } = await monter('/decouvrir')

    await cliquer(wrapper, `${vignette('kotlin')} button`)

    expect(texte(wrapper, '[role="alert"]')).toBe('« Kotlin » est inclus par votre équipe : il n’y a rien à suivre.')
    expect(appelsVers(appels, 'GET', CHEMIN)).toHaveLength(2)
    expect(wrapper.find(`${vignette('kotlin')} button`).exists()).toBe(false)
    expect(wrapper.get(`${vignette('kotlin')} [data-champ="inclus"]`).text()).toBe('Inclus')
  })

  test('un échec du suivi garde la vignette dans son état et le signale', async () => {
    simulerApi({
      [`GET ${CHEMIN}`]: page([KOTLIN]),
      [`POST ${CHEMIN}/kotlin/suivi`]: erreurApi(503, 'Abonnements indisponibles.'),
    })
    const { wrapper } = await monter('/decouvrir')

    await cliquer(wrapper, `${vignette('kotlin')} button`)

    expect(texte(wrapper, '[role="alert"]')).toBe('Abonnements indisponibles.')
    expect(wrapper.get(`${vignette('kotlin')} button`).attributes('data-etat')).toBe('NON_SUIVI')
  })

  test('avec le filtre « Suivis », la vignette qu’on ne suit plus reste en place jusqu’à la prochaine lecture', async () => {
    const appels = simulerApi(tableSuivi([PYTHON]))
    const { wrapper } = await monter('/decouvrir')
    await wrapper.get('input[data-filtre="suivis"]').setValue(true)
    await attendre()

    await cliquer(wrapper, `${vignette('python')} button`)

    expect(wrapper.find(vignette('python')).exists()).toBe(true)
    expect(appelsVers(appels, 'GET', CHEMIN)).toHaveLength(2)
  })
})

describe('DecouvrirView, échecs du suivi', () => {
  function tableEchec(statut: number, message: string, apres: unknown[] = [KOTLIN]): TableApi {
    let lectures = 0
    return {
      [`GET ${CHEMIN}`]: () => page(lectures++ === 0 ? [KOTLIN] : apres),
      [`POST ${CHEMIN}/kotlin/suivi`]: erreurApi(statut, message),
    }
  }

  test('404 : un sujet retiré du catalogue est annoncé et la page est relue sans lui', async () => {
    const appels = simulerApi(tableEchec(404, 'Sujet inconnu', []))
    const { wrapper } = await monter('/decouvrir')

    await cliquer(wrapper, `${vignette('kotlin')} button`)

    expect(texte(wrapper, '[role="alert"]')).toBe('« Kotlin » n’existe plus dans le catalogue.')
    expect(appelsVers(appels, 'GET', CHEMIN)).toHaveLength(2)
    expect(wrapper.find(vignette('kotlin')).exists()).toBe(false)
  })

  test('403 : le refus du serveur s’affiche, la vignette garde son état et la page n’est pas relue', async () => {
    const appels = simulerApi(tableEchec(403, 'Accès refusé.'))
    const { wrapper } = await monter('/decouvrir')

    await cliquer(wrapper, `${vignette('kotlin')} button`)

    expect(texte(wrapper, '[role="alert"]')).toBe('Accès refusé.')
    expect(wrapper.get(`${vignette('kotlin')} button`).attributes('data-etat')).toBe('NON_SUIVI')
    expect(appelsVers(appels, 'GET', CHEMIN)).toHaveLength(1)
  })

  test('429 : le message du serveur s’affiche, la vignette garde son état et la page n’est pas relue', async () => {
    const appels = simulerApi(tableEchec(429, 'Trop de demandes, réessayez dans une minute.'))
    const { wrapper } = await monter('/decouvrir')

    await cliquer(wrapper, `${vignette('kotlin')} button`)

    expect(texte(wrapper, '[role="alert"]')).toBe('Trop de demandes, réessayez dans une minute.')
    expect(wrapper.get(`${vignette('kotlin')} button`).attributes('data-etat')).toBe('NON_SUIVI')
    expect(appelsVers(appels, 'GET', CHEMIN)).toHaveLength(1)
  })

  test.each([
    [409, { ...KOTLIN, etatSuivi: 'INCLUS' }],
    [404, null],
  ])('focus : le bouton disparu après un %i cède le focus au message d’échec', async (statut, apres) => {
    simulerApi(tableEchec(statut, 'Échec.', apres === null ? [] : [apres]))
    const { wrapper } = await monter('/decouvrir')
    ;(wrapper.get(`${vignette('kotlin')} button`).element as HTMLElement).focus()

    await cliquer(wrapper, `${vignette('kotlin')} button`)

    const alerte = wrapper.get('[role="alert"]').element
    expect(document.activeElement).toBe(alerte)
    expect(alerte.getAttribute('tabindex')).toBe('-1')
  })

  test('focus : un échec qui laisse le bouton en place ne déplace pas le focus', async () => {
    simulerApi(tableEchec(503, 'Indisponible.'))
    const { wrapper } = await monter('/decouvrir')
    const bouton = wrapper.get(`${vignette('kotlin')} button`).element as HTMLElement
    bouton.focus()

    await cliquer(wrapper, `${vignette('kotlin')} button`)

    expect(document.activeElement).toBe(wrapper.get(`${vignette('kotlin')} button`).element)
  })
})

describe('DecouvrirView, focus après une relecture', () => {
  test('« Effacer la recherche et les filtres » redonne le focus au champ de recherche', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([]) })
    const { wrapper } = await monter('/decouvrir')
    await wrapper.get('input[type="search"]').setValue('zzz')
    await soumettre(wrapper, 'form[role="search"]')
    ;(wrapper.get('[data-champ="vide"] button').element as HTMLElement).focus()

    await cliquer(wrapper, '[data-champ="vide"] button')

    expect(document.activeElement).toBe(wrapper.get('input[type="search"]').element)
    expect(wrapper.get('input[type="search"]').element).toHaveProperty('value', '')
  })

  test('« Réessayer » qui aboutit redonne le focus au titre de la vue', async () => {
    let echec = true
    simulerApi({ [`GET ${CHEMIN}`]: () => (echec ? erreurApi(503, 'Catalogue indisponible.') : page([KOTLIN])) })
    const { wrapper } = await monter('/decouvrir')
    ;(wrapper.get('[role="alert"] button').element as HTMLElement).focus()
    echec = false

    await cliquer(wrapper, '[role="alert"] button')

    const titre = wrapper.get('h1').element
    expect(document.activeElement).toBe(titre)
    expect(titre.getAttribute('tabindex')).toBe('-1')
  })

  test('« Réessayer » qui échoue de nouveau redonne le focus au message d’erreur', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: erreurApi(503, 'Catalogue indisponible.') })
    const { wrapper } = await monter('/decouvrir')
    ;(wrapper.get('[role="alert"] button').element as HTMLElement).focus()

    await cliquer(wrapper, '[role="alert"] button')

    const alerte = wrapper.get('[role="alert"]').element
    expect(document.activeElement).toBe(alerte)
    expect(alerte.getAttribute('tabindex')).toBe('-1')
  })
})

describe('DecouvrirView, messages et résultats', () => {
  const deuxPages: TableApi = {
    [`GET ${CHEMIN}`]: (appel) => (appel.chemin.includes('page=1') ? page([PYTHON], 14, 1) : page([KOTLIN], 14, 0)),
    [`POST ${CHEMIN}/kotlin/suivi`]: { statut: 201, corps: { ...KOTLIN, etatSuivi: 'SUIVI' } },
  }

  test('changer de page efface l’annonce du dernier suivi', async () => {
    simulerApi(deuxPages)
    const { wrapper } = await monter('/decouvrir')
    await cliquer(wrapper, `${vignette('kotlin')} button`)
    expect(texte(wrapper, '[data-champ="annonce"]')).toBe('Vous suivez « Kotlin ».')

    await cliquer(wrapper, '[data-page="suivante"]')

    expect(texte(wrapper, '[data-champ="annonce"]')).toBe('')
  })

  test('changer de page efface le message d’échec du dernier suivi', async () => {
    simulerApi({ ...deuxPages, [`POST ${CHEMIN}/kotlin/suivi`]: erreurApi(503, 'Abonnements indisponibles.') })
    const { wrapper } = await monter('/decouvrir')
    await cliquer(wrapper, `${vignette('kotlin')} button`)
    expect(texte(wrapper, '[role="alert"]')).toBe('Abonnements indisponibles.')

    await cliquer(wrapper, '[data-page="suivante"]')

    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
  })

  test('les résultats sont annoncés par des régions de statut toujours présentes dont le texte change', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: (appel) => (appel.chemin.includes('q=zzz') ? page([]) : page([KOTLIN, PYTHON])) })
    const { wrapper } = await monter('/decouvrir')
    const synthese = wrapper.get('[data-champ="synthese"]').element
    const vide = wrapper.get('[data-champ="vide"]').element
    expect(synthese.tagName).toBe('OUTPUT')
    expect(vide.tagName).toBe('OUTPUT')
    expect(synthese.textContent?.trim()).toBe('2 sujets')
    expect(vide.textContent?.trim()).toBe('')

    await wrapper.get('input[type="search"]').setValue('zzz')
    await soumettre(wrapper, 'form[role="search"]')

    expect(wrapper.get('[data-champ="synthese"]').element).toBe(synthese)
    expect(wrapper.get('[data-champ="vide"]').element).toBe(vide)
    expect(synthese.textContent?.trim()).toBe('')
    expect(vide.textContent).toContain('Aucun sujet ne correspond.')
  })

  test('une lecture de page déjà partie n’écrase pas un suivi qui vient d’aboutir', async () => {
    simulerApi({
      [`GET ${CHEMIN}`]: (appel) => (appel.chemin.includes('page=1') ? page([KOTLIN], 14, 1) : page([KOTLIN], 14, 0)),
      [`POST ${CHEMIN}/kotlin/suivi`]: { statut: 201, corps: { ...KOTLIN, etatSuivi: 'SUIVI' } },
    })
    const libererLecture = retenirReponse(`${CHEMIN}?categorie=developpement&page=1&size=12`)
    const { wrapper } = await monter('/decouvrir')
    const libererSuivi = retenirReponse(`${CHEMIN}/kotlin/suivi`)

    await wrapper.get(`${vignette('kotlin')} button`).trigger('click')
    await wrapper.get('[data-page="suivante"]').trigger('click')
    await libererSuivi()
    expect(wrapper.get(`${vignette('kotlin')} button`).attributes('data-etat')).toBe('SUIVI')
    await libererLecture()

    expect(wrapper.get(`${vignette('kotlin')} button`).attributes('data-etat')).toBe('SUIVI')
    expect(texte(wrapper, '[data-champ="position-sujets"]')).toBe('Page 2 sur 2')
  })

  test('après « Ne plus suivre », le nombre de personnes qui suivent, devenu inexact, n’est plus affiché', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([PYTHON]), [`DELETE ${CHEMIN}/python/suivi`]: { statut: 204 } })
    const { wrapper } = await monter('/decouvrir')
    expect(wrapper.find(`${vignette('python')} [data-champ="suiveurs"]`).exists()).toBe(true)

    await cliquer(wrapper, `${vignette('python')} button`)

    expect(wrapper.get(`${vignette('python')} button`).attributes('data-etat')).toBe('NON_SUIVI')
    expect(wrapper.find(`${vignette('python')} [data-champ="suiveurs"]`).exists()).toBe(false)
  })
})

describe('DecouvrirView, onglets et panneau', () => {
  test('chaque onglet désigne un panneau qui contient la recherche, la liste et la pagination', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([KOTLIN, PYTHON], 14) })
    const { wrapper } = await monter('/decouvrir')

    for (const onglet of wrapper.findAll('[role="tab"]')) {
      const panneau = wrapper.get(`#${onglet.attributes('aria-controls')}`)
      expect(panneau.attributes('role')).toBe('tabpanel')
      expect(panneau.find('form[role="search"]').exists()).toBe(true)
      expect(panneau.find('[data-liste-sujets]').exists()).toBe(true)
      expect(panneau.find('nav[aria-label="Pagination des sujets"]').exists()).toBe(true)
    }
    const selectionne = wrapper.get('[role="tab"][aria-selected="true"]')
    expect(wrapper.get('[role="tabpanel"]').attributes('aria-labelledby')).toBe(selectionne.attributes('id'))
  })
})

describe('DecouvrirView, lectures concurrentes', () => {
  test('une lecture tardive, abandonnée au profit d’une plus récente, n’écrase pas la liste', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: (appel) => (appel.chemin.includes('q=jvm') ? page([KOTLIN]) : page([PYTHON])) })
    const libererPremiere = retenirReponse(`${CHEMIN}?categorie=developpement&page=0&size=12`)
    const { wrapper } = await monter('/decouvrir')

    await wrapper.get('input[type="search"]').setValue('jvm')
    await soumettre(wrapper, 'form[role="search"]')
    expect(textes(wrapper, '[data-sujet] h2')).toEqual(['Kotlin'])
    await libererPremiere()

    expect(textes(wrapper, '[data-sujet] h2')).toEqual(['Kotlin'])
    expect(wrapper.find('[data-champ="chargement"]').exists()).toBe(false)
  })

  test('une page vide au-delà de la dernière est remplacée par la dernière page existante', async () => {
    let premiereLue = false
    const appels = simulerApi({
      [`GET ${CHEMIN}`]: (appel) => {
        if (appel.chemin.includes('page=1')) return page([], 12, 1)
        const reponse = premiereLue ? page([KOTLIN], 12, 0) : page([PYTHON], 14, 0)
        premiereLue = true
        return reponse
      },
    })
    const { wrapper } = await monter('/decouvrir')

    await cliquer(wrapper, '[data-page="suivante"]')

    expect(appelsVers(appels, 'GET', CHEMIN).map((appel) => appel.chemin)).toEqual([
      `${CHEMIN}?categorie=developpement&page=0&size=12`,
      `${CHEMIN}?categorie=developpement&page=1&size=12`,
      `${CHEMIN}?categorie=developpement&page=0&size=12`,
    ])
    expect(textes(wrapper, '[data-sujet] h2')).toEqual(['Kotlin'])
    expect(texte(wrapper, '[data-champ="synthese"]')).toBe('12 sujets')
  })

  test('démonter la vue pendant la lecture abandonne l’appel en cours', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([KOTLIN]) })
    const liberer = retenirReponse(`${CHEMIN}?categorie=developpement&page=0&size=12`)
    const signaux: Array<AbortSignal | null | undefined> = []
    const retenant = globalThis.fetch
    simulation.stubGlobal('fetch', (adresse: string, init?: RequestInit) => {
      if (String(adresse).includes(CHEMIN)) signaux.push(init?.signal)
      return retenant(adresse, init)
    })
    const { wrapper } = await monter('/decouvrir')
    expect(signaux.length).toBeGreaterThan(0)
    expect(signaux.every((signal) => signal?.aborted === false)).toBe(true)

    wrapper.unmount()
    expect(signaux.every((signal) => signal?.aborted === true)).toBe(true)
    await liberer()

    expect(document.body.querySelector('[data-sujet]')).toBeNull()
  })
})

describe('DecouvrirView, mises en page', () => {
  const IDENTIFIANTS = ['classique', 'journal', 'fantaisie', 'gazette']

  /** Faits d'une vignette : textes des champs, état du bouton et libellés. */
  function faits(wrapper: Awaited<ReturnType<typeof monter>>['wrapper']): string[] {
    return wrapper.findAll('[data-sujet]').map((carte) => {
      const champs = carte.findAll('[data-champ]').map((champ) => `${champ.attributes('data-champ')}=${champ.text()}`)
      const bouton = carte.find('button')
      return [carte.attributes('data-sujet'), ...champs, bouton.exists() ? `bouton=${bouton.text()}` : 'sans bouton'].join(' | ')
    })
  }

  async function monterAvec(identifiant: string): Promise<ReturnType<typeof faits>> {
    const table: TableApi = {
      [`GET ${CHEMIN}`]: page([PYTHON, DOCKER, KOTLIN]),
      'GET /api/v1/preferences': miseEnPage(identifiant),
    }
    simulerApi(table)
    const { wrapper } = await monter('/decouvrir')
    expect(wrapper.get('[data-liste-sujets]').attributes('data-liste-sujets')).toBe(identifiant)
    const lus = faits(wrapper)
    wrapper.unmount()
    return lus
  }

  test('SUJ-02-S3 : chaque mise en page porte les mêmes informations et le même bouton que « classique »', async () => {
    const reference = await monterAvec('classique')
    expect(reference).toHaveLength(3)
    for (const identifiant of IDENTIFIANTS.slice(1)) {
      expect(await monterAvec(identifiant), identifiant).toEqual(reference)
    }
  })

  test('SUJ-02-S3 : une préférence inconnue ou illisible affiche « classique »', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: page([PYTHON]), 'GET /api/v1/preferences': miseEnPage('inconnue') })
    const inconnue = await monter('/decouvrir')
    expect(inconnue.wrapper.get('[data-liste-sujets]').attributes('data-liste-sujets')).toBe('classique')
    inconnue.wrapper.unmount()

    simulerApi({ [`GET ${CHEMIN}`]: page([PYTHON]), 'GET /api/v1/preferences': erreurApi(500, 'Préférences illisibles.') })
    const illisible = await monter('/decouvrir')
    expect(illisible.wrapper.get('[data-liste-sujets]').attributes('data-liste-sujets')).toBe('classique')
  })

  test('les titres des vignettes sont de niveau 2, sous le titre de page de niveau 1, dans les quatre mises en page', async () => {
    for (const identifiant of IDENTIFIANTS) {
      simulerApi({ [`GET ${CHEMIN}`]: page([PYTHON]), 'GET /api/v1/preferences': miseEnPage(identifiant) })
      const { wrapper } = await monter('/decouvrir')
      expect(wrapper.findAll('h1')).toHaveLength(1)
      expect(wrapper.findAll('[data-sujet] h2'), identifiant).toHaveLength(1)
      wrapper.unmount()
    }
  })

  test('la préférence n’est lue qu’une fois : relire le catalogue ne la relit pas', async () => {
    const appels: AppelApi[] = simulerApi({ [`GET ${CHEMIN}`]: page([PYTHON], 14), 'GET /api/v1/preferences': miseEnPage('journal') })
    const { wrapper } = await monter('/decouvrir')
    await cliquer(wrapper, '[data-page="suivante"]')

    expect(appelsVers(appels, 'GET', '/api/v1/preferences')).toHaveLength(1)
    expect(wrapper.get('[data-liste-sujets]').attributes('data-liste-sujets')).toBe('journal')
  })
})
