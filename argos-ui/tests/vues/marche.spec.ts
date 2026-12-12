// « Suivre le marché » dans « Gérer l’actualité » (EMP-03, EMP-05, EMP-07) : bascule vers la famille du marché du travail, recherche
// d'un métier par intitulé, choix d'un territoire de France, suivi et fin de suivi d'un baromètre, liste « Mes baromètres »,
// nombre de personnes à partir de 5 seulement, échecs (400, 429), états de chargement, vide et d'erreur, focus, texte échappé,
// aucune image, quatre mises en page.
import type { VueWrapper } from '@vue/test-utils'
import { describe, expect, test } from 'vitest'
import { miseEnPage } from './catalogue-factice'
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
  type TableApi,
} from './support'

const CHEMIN_METIERS = '/api/v1/emploi/metiers'
const CHEMIN_TERRITOIRES = '/api/v1/emploi/territoires'
const CHEMIN_BAROMETRES = '/api/v1/emploi/barometres'
const FORMULAIRE = 'form[role="search"][data-famille="marche"]'
const CHAMP = '#recherche-metiers'
const TERRITOIRE = '#territoire-marche'
const ALERTE = '[role="alert"]'
const IDENTIFIANTS = ['classique', 'journal', 'fantaisie', 'gazette']
const TERRITOIRES = [
  { code: 'FR', libelle: 'France', type: 'FRANCE' },
  { code: 'REG-84', libelle: 'Auvergne-Rhône-Alpes', type: 'REGION' },
  { code: 'DEP-69', libelle: 'Rhône', type: 'DEPARTEMENT', region: '84' },
]
const INTITULE = 'Études et développement informatique'

function metier(codeRome: string, intitule: string, extra: Record<string, unknown> = {}) {
  return { codeRome, intitule, ...extra }
}

function barometre(codeRome: string, intitule: string, territoire: string, territoireLibelle: string, extra: Record<string, unknown> = {}) {
  return { codeRome, intitule, territoire, territoireLibelle, ...extra }
}

const DEVELOPPEUR = metier('M1805', INTITULE, { appellation: 'Développeur Java' })
const INFIRMIER = metier('J1506', 'Soins infirmiers généralistes')
const DEVELOPPEUR_FRANCE = barometre('M1805', INTITULE, 'FR', 'France')
const DEVELOPPEUR_RHONE = barometre('M1805', INTITULE, 'DEP-69', 'Rhône')

function pageMetiers(items: unknown[], total = items.length, numero = 0) {
  return { corps: { items, page: numero, size: 12, total } }
}

function pageBarometres(items: unknown[]) {
  return { corps: { items, page: 0, size: 200, total: items.length } }
}

function cheminSuivi(identifiant: string): string {
  return `${CHEMIN_BAROMETRES}/${encodeURIComponent(identifiant)}`
}

/** Table d'API : le catalogue des sujets (lu avant la bascule), les territoires, les baromètres suivis et la recherche. */
function table(metiers: unknown[], suivis: unknown[] = [], extra: TableApi = {}, layout = 'classique'): TableApi {
  return {
    'GET /api/v1/veille-web/sources': { corps: [] },
    'GET /api/v1/preferences': miseEnPage(layout),
    [`GET ${CHEMIN_TERRITOIRES}`]: { corps: TERRITOIRES },
    [`GET ${CHEMIN_BAROMETRES}`]: pageBarometres(suivis),
    [`GET ${CHEMIN_METIERS}`]: pageMetiers(metiers),
    ...extra,
  }
}

const vignetteBarometre = (identifiant: string) => `[data-barometre="${identifiant}"]`
const zone = (nom: 'resultats' | 'suivis') => `[data-zone="${nom}"]`
const boutonSuivi = (nom: 'resultats' | 'suivis', identifiant: string) =>
  `${zone(nom)} ${vignetteBarometre(identifiant)} button[data-action="suivi"]`

/** Ouvre « Gérer l’actualité » et bascule vers « Suivre le marché ». */
async function ouvrirMarche(tableApi: TableApi) {
  const appels = simulerApi(tableApi)
  const { wrapper } = await monter('/abonner/actualite')
  await cliquer(wrapper, 'button[data-famille="marche"]')
  return { wrapper, appels }
}

/** Ouvre « Suivre le marché » et lance une recherche de métier. */
async function chercherMetier(tableApi: TableApi, recherche = 'développeur') {
  const ouvert = await ouvrirMarche(tableApi)
  await ouvert.wrapper.get(CHAMP).setValue(recherche)
  await soumettre(ouvert.wrapper, FORMULAIRE)
  return ouvert
}

function titres(wrapper: VueWrapper, nom: 'resultats' | 'suivis'): string[] {
  return textes(wrapper, `${zone(nom)} [data-barometre] h3`)
}

function focaliser(wrapper: VueWrapper, selecteur: string): void {
  ;(wrapper.get(selecteur).element as HTMLElement).focus()
}

describe('GererActualiteView, famille « Suivre le marché »', () => {
  test('EMP-03 : la bascule ouvre la recherche de métiers et lit territoires et baromètres, sans recherche avant la saisie', async () => {
    const appels = simulerApi(table([DEVELOPPEUR]))
    const { wrapper } = await monter('/abonner/actualite')

    const marche = wrapper.get('button[data-famille="marche"]')
    expect(marche.text()).toBe('Suivre le marché')
    expect(marche.attributes('aria-pressed')).toBe('false')
    await marche.trigger('click')
    await attendre()

    expect(marche.attributes('aria-pressed')).toBe('true')
    expect(wrapper.get('button[data-famille="entites"]').attributes('aria-pressed')).toBe('false')
    expect(wrapper.find('[role="tablist"]').exists()).toBe(false)
    expect(wrapper.get('label[for="recherche-metiers"]').text()).toBe('Rechercher un métier')
    expect(wrapper.get('label[for="territoire-marche"]').text()).toBe('Territoire')
    expect(appelsVers(appels, 'GET', CHEMIN_TERRITOIRES)).toHaveLength(1)
    expect(appelsVers(appels, 'GET', CHEMIN_BAROMETRES).map((appel) => appel.chemin)).toEqual([`${CHEMIN_BAROMETRES}?page=0&size=200`])
    expect(appelsVers(appels, 'GET', CHEMIN_METIERS)).toHaveLength(0)

    await wrapper.get('button[data-famille="entites"]').trigger('click')
    await attendre()
    expect(wrapper.find(FORMULAIRE).exists()).toBe(false)
  })

  test('EMP-05 : la mention « Source : France Travail » est écrite en texte, sans image ni lien', async () => {
    const { wrapper } = await ouvrirMarche(table([]))

    const mention = wrapper.get('[data-champ="mentions-source"]')
    expect(mention.text()).toContain('Source : France Travail')
    expect(mention.find('img, a').exists()).toBe(false)
  })

  test('EMP-03 : les territoires sont une liste fixe groupée par niveau, la France choisie par défaut', async () => {
    const { wrapper } = await ouvrirMarche(table([]))

    const choixTerritoire = wrapper.get(TERRITOIRE)
    expect(wrapper.findAll(`${TERRITOIRE} optgroup`).map((groupe) => groupe.attributes('label'))).toEqual([
      'France', 'Régions', 'Départements',
    ])
    expect(textes(wrapper, `${TERRITOIRE} option`)).toEqual(['France', 'Auvergne-Rhône-Alpes', 'Rhône'])
    expect((choixTerritoire.element as HTMLSelectElement).value).toBe('FR')
  })
})

describe('GererActualiteView, recherche d’un métier', () => {
  test('EMP-02 : la recherche demande le texte saisi, et chaque métier devient la vignette du baromètre de la France', async () => {
    const { wrapper, appels } = await chercherMetier(table([DEVELOPPEUR, INFIRMIER]), 'développeur')

    expect(appelsVers(appels, 'GET', CHEMIN_METIERS).map((appel) => appel.chemin)).toEqual([
      `${CHEMIN_METIERS}?q=d%C3%A9veloppeur&page=0&size=12`,
    ])
    expect(titres(wrapper, 'resultats')).toEqual([INTITULE, 'Soins infirmiers généralistes'])
    const carte = wrapper.get(`${zone('resultats')} ${vignetteBarometre('M1805:FR')}`)
    expect(carte.get('[data-champ="territoire"]').text()).toBe('Territoire : France')
    expect(carte.get('[data-champ="appellation"]').text()).toBe('Appellation : Développeur Java')
    expect(wrapper.get(`${zone('resultats')} ${vignetteBarometre('J1506:FR')}`).find('[data-champ="appellation"]').exists()).toBe(false)
    expect(texte(wrapper, '[data-champ="synthese-metiers"]')).toBe('2 métiers')
    expect(wrapper.get('#titre-metiers-trouves').text()).toBe('Métiers trouvés')
  })

  test('EMP-03-S3 : changer de territoire change le baromètre de chaque métier trouvé, sans relire la recherche', async () => {
    const { wrapper, appels } = await chercherMetier(table([DEVELOPPEUR]), 'développeur')
    await wrapper.get(TERRITOIRE).setValue('DEP-69')
    await attendre()

    expect(appelsVers(appels, 'GET', CHEMIN_METIERS)).toHaveLength(1)
    expect(wrapper.find(`${zone('resultats')} ${vignetteBarometre('M1805:FR')}`).exists()).toBe(false)
    const carte = wrapper.get(`${zone('resultats')} ${vignetteBarometre('M1805:DEP-69')}`)
    expect(carte.get('[data-champ="territoire"]').text()).toBe('Territoire : Rhône')
  })

  test('EMP-02 : un texte de moins de deux caractères n’appelle pas le serveur et dit pourquoi', async () => {
    const { wrapper, appels } = await chercherMetier(table([DEVELOPPEUR]), 'a')

    expect(appelsVers(appels, 'GET', CHEMIN_METIERS)).toHaveLength(0)
    expect(texte(wrapper, ALERTE)).toBe('Saisissez au moins 2 caractères.')
  })

  test('EMP-02 : sans résultat, la page le dit', async () => {
    const { wrapper } = await chercherMetier(table([]), 'zzzz')

    expect(texte(wrapper, '[data-champ="vide-metiers"]')).toBe('Aucun métier ne correspond.')
    expect(wrapper.find(`${zone('resultats')} [data-barometre]`).exists()).toBe(false)
  })
})

describe('GererActualiteView, métiers trouvés : pagination, limite de débit, texte sans image', () => {
  test('la pagination lit la page demandée de la recherche', async () => {
    const { wrapper, appels } = await chercherMetier(
      table([DEVELOPPEUR], [], { [`GET ${CHEMIN_METIERS}`]: pageMetiers([DEVELOPPEUR], 30) }),
    )
    await cliquer(wrapper, '[data-page="suivante"]')

    expect(appelsVers(appels, 'GET', CHEMIN_METIERS).map((appel) => appel.chemin).at(-1)).toBe(
      `${CHEMIN_METIERS}?q=d%C3%A9veloppeur&page=1&size=12`,
    )
    expect(wrapper.get('nav[aria-label="Pagination des métiers"]').exists()).toBe(true)
  })

  test('une recherche refusée par la limite de débit affiche sa phrase et propose de réessayer', async () => {
    const { wrapper } = await chercherMetier(table([], [], { [`GET ${CHEMIN_METIERS}`]: erreurApi(429, 'Trop') }))

    expect(texte(wrapper, ALERTE)).toContain('Trop de demandes en peu de temps')
    expect(wrapper.find('[data-barometre]').exists()).toBe(false)
    focaliser(wrapper, `${ALERTE} button`)
    await cliquer(wrapper, `${ALERTE} button`)
    expect(document.activeElement).toBe(wrapper.get(CHAMP).element)
  })

  test('un nom de métier ou d’appellation reste du texte : aucune balise n’est interprétée', async () => {
    const piege = metier('M1805', '<img src=x onerror=alert(1)>', { appellation: '<b>gras</b>' })
    const { wrapper } = await chercherMetier(table([piege]))

    const carte = wrapper.get(vignetteBarometre('M1805:FR'))
    expect(carte.get('h3').text()).toBe('<img src=x onerror=alert(1)>')
    expect(carte.get('[data-champ="appellation"]').text()).toBe('Appellation : <b>gras</b>')
    expect(wrapper.find('img').exists()).toBe(false)
    expect(carte.find('b').exists()).toBe(false)
  })

  test('EMP-05 : la page ne contient aucune image ni adresse externe et dessine l’icône embarquée', async () => {
    const { wrapper } = await chercherMetier(table([DEVELOPPEUR], [DEVELOPPEUR_RHONE]))

    expect(wrapper.findAll('[data-barometre] svg[aria-hidden="true"]')).toHaveLength(2)
    expect(wrapper.find('img, image, use, [src], [style*="url("]').exists()).toBe(false)
    expect(wrapper.html()).not.toMatch(/https?:\/\//)
  })
})

describe('GererActualiteView, suivre un baromètre', () => {
  test('EMP-03-S1 : « Suivre » envoie métier et territoire, annonce le suivi et ajoute le baromètre à « Mes baromètres »', async () => {
    const { wrapper, appels } = await chercherMetier(
      table([DEVELOPPEUR], [], { [`POST ${CHEMIN_BAROMETRES}`]: { statut: 201, corps: DEVELOPPEUR_FRANCE } }),
    )
    expect(wrapper.get(boutonSuivi('resultats', 'M1805:FR')).text()).toBe(`Suivre ${INTITULE}, France`)
    await cliquer(wrapper, boutonSuivi('resultats', 'M1805:FR'))

    expect(appelsVers(appels, 'POST', CHEMIN_BAROMETRES).map((appel) => appel.corps)).toEqual([{ codeRome: 'M1805', territoire: 'FR' }])
    expect(wrapper.get(boutonSuivi('resultats', 'M1805:FR')).attributes('data-etat')).toBe('SUIVI')
    expect(texte(wrapper, '[data-champ="annonce-marche"]')).toBe(`Vous suivez « ${INTITULE}, France ».`)
    expect(titres(wrapper, 'suivis')).toEqual([INTITULE])
    expect(wrapper.find('[data-champ="vide-suivis"]').text()).toBe('')
  })

  test('EMP-03-S3 : le même métier se suit pour la France, puis pour un département : deux baromètres', async () => {
    const reponses = [DEVELOPPEUR_FRANCE, DEVELOPPEUR_RHONE]
    const { wrapper } = await chercherMetier(
      table([DEVELOPPEUR], [], { [`POST ${CHEMIN_BAROMETRES}`]: () => ({ statut: 201, corps: reponses.shift() }) }),
    )
    await cliquer(wrapper, boutonSuivi('resultats', 'M1805:FR'))
    await wrapper.get(TERRITOIRE).setValue('DEP-69')
    await cliquer(wrapper, boutonSuivi('resultats', 'M1805:DEP-69'))

    expect(textes(wrapper, `${zone('suivis')} [data-champ="territoire"]`)).toEqual(['Territoire : France', 'Territoire : Rhône'])
  })
})

describe('GererActualiteView, ne plus suivre un baromètre', () => {
  test('EMP-03-S4 : « Ne plus suivre » depuis les résultats encode l’identifiant, retire le baromètre et garde le focus', async () => {
    const { wrapper, appels } = await chercherMetier(
      table([DEVELOPPEUR], [DEVELOPPEUR_FRANCE], { [`DELETE ${cheminSuivi('M1805:FR')}`]: { statut: 204 } }),
    )
    expect(wrapper.get(boutonSuivi('resultats', 'M1805:FR')).attributes('data-etat')).toBe('SUIVI')
    focaliser(wrapper, boutonSuivi('resultats', 'M1805:FR'))
    await cliquer(wrapper, boutonSuivi('resultats', 'M1805:FR'))

    expect(appelsVers(appels, 'DELETE', cheminSuivi('M1805:FR'))).toHaveLength(1)
    expect(cheminSuivi('M1805:FR')).toBe(`${CHEMIN_BAROMETRES}/M1805%3AFR`)
    expect(wrapper.get(boutonSuivi('resultats', 'M1805:FR')).attributes('data-etat')).toBe('NON_SUIVI')
    expect(texte(wrapper, '[data-champ="annonce-marche"]')).toBe(`Vous ne suivez plus « ${INTITULE}, France ».`)
    expect(wrapper.find(`${zone('suivis')} [data-barometre]`).exists()).toBe(false)
    expect(texte(wrapper, '[data-champ="vide-suivis"]')).toBe('Vous ne suivez aucun baromètre.')
    expect(document.activeElement).toBe(wrapper.get(boutonSuivi('resultats', 'M1805:FR')).element)
  })

  test('« Ne plus suivre » depuis « Mes baromètres » retire la vignette et rend le focus au titre de la liste', async () => {
    const { wrapper } = await ouvrirMarche(
      table([], [DEVELOPPEUR_RHONE], { [`DELETE ${cheminSuivi('M1805:DEP-69')}`]: { statut: 204 } }),
    )
    focaliser(wrapper, boutonSuivi('suivis', 'M1805:DEP-69'))
    await cliquer(wrapper, boutonSuivi('suivis', 'M1805:DEP-69'))

    const titre = wrapper.get('#titre-barometres-suivis').element as HTMLElement
    expect(wrapper.find(`${zone('suivis')} [data-barometre]`).exists()).toBe(false)
    expect(document.activeElement).toBe(titre)
    expect(titre.getAttribute('tabindex')).toBe('-1')
  })
})

describe('GererActualiteView, suivi d’un baromètre refusé ou déjà demandé', () => {
  test('EMP-03-S2 : un refus 400 du serveur est affiché et la vignette reste non suivie', async () => {
    const refus = erreurApi(400, 'Seuls les territoires de France sont disponibles.', 'ABONNEMENT_INVALIDE')
    const { wrapper } = await chercherMetier(table([DEVELOPPEUR], [], { [`POST ${CHEMIN_BAROMETRES}`]: refus }))
    await cliquer(wrapper, boutonSuivi('resultats', 'M1805:FR'))

    expect(texte(wrapper, ALERTE)).toBe('Seuls les territoires de France sont disponibles.')
    expect(wrapper.get(boutonSuivi('resultats', 'M1805:FR')).attributes('data-etat')).toBe('NON_SUIVI')
    expect(wrapper.find(`${zone('suivis')} [data-barometre]`).exists()).toBe(false)
  })

  test('la limite de débit à la fin d’un suivi est dite, et le baromètre reste suivi', async () => {
    const { wrapper } = await chercherMetier(
      table([DEVELOPPEUR], [DEVELOPPEUR_FRANCE], { [`DELETE ${cheminSuivi('M1805:FR')}`]: erreurApi(429, 'Trop') }),
    )
    await cliquer(wrapper, boutonSuivi('resultats', 'M1805:FR'))

    expect(texte(wrapper, ALERTE)).toBe('Trop de demandes en peu de temps : réessayez dans un instant.')
    expect(wrapper.get(boutonSuivi('resultats', 'M1805:FR')).attributes('data-etat')).toBe('SUIVI')
    expect(titres(wrapper, 'suivis')).toEqual([INTITULE])
  })

  test('un second clic pendant la demande en cours est ignoré', async () => {
    const appels = simulerApi(table([DEVELOPPEUR], [], { [`POST ${CHEMIN_BAROMETRES}`]: { statut: 201, corps: DEVELOPPEUR_FRANCE } }))
    const liberer = retenirReponse(CHEMIN_BAROMETRES)
    const { wrapper } = await monter('/abonner/actualite')
    await cliquer(wrapper, 'button[data-famille="marche"]')
    await wrapper.get(CHAMP).setValue('développeur')
    await soumettre(wrapper, FORMULAIRE)
    const bouton = wrapper.get(boutonSuivi('resultats', 'M1805:FR'))
    await bouton.trigger('click')
    await bouton.trigger('click')
    expect(bouton.attributes('aria-disabled')).toBe('true')
    await liberer()

    expect(appelsVers(appels, 'POST', CHEMIN_BAROMETRES)).toHaveLength(1)
  })
})

describe('GererActualiteView, suivi suspendu (EMP-03-S6)', () => {
  test('EMP-03-S6 : un suivi suspendu le dit dans sa vignette, et « Reprendre le suivi » le reprend, sans retrait', async () => {
    const suspendu = { ...DEVELOPPEUR_FRANCE, etat: 'SUSPENDU' }
    const { wrapper, appels } = await ouvrirMarche(
      table([], [suspendu], { [`POST ${CHEMIN_BAROMETRES}`]: { statut: 200, corps: { ...DEVELOPPEUR_FRANCE, etat: 'ACTIF' } } }),
    )
    const vignette = `${zone('suivis')} ${vignetteBarometre('M1805:FR')}`
    const bouton = boutonSuivi('suivis', 'M1805:FR')
    expect(wrapper.get(bouton).attributes('data-etat')).toBe('SUSPENDU')
    expect(wrapper.get(bouton).text()).toBe(`Reprendre le suivi ${INTITULE}, France`)
    expect(texte(wrapper, `${vignette} [data-champ="precision"]`)).toContain('Suivi suspendu')
    focaliser(wrapper, bouton)
    await cliquer(wrapper, bouton)

    expect(appelsVers(appels, 'POST', CHEMIN_BAROMETRES).map((appel) => appel.corps)).toEqual([{ codeRome: 'M1805', territoire: 'FR' }])
    expect(appelsVers(appels, 'DELETE', cheminSuivi('M1805:FR'))).toHaveLength(0)
    expect(wrapper.get(bouton).attributes('data-etat')).toBe('SUIVI')
    expect(wrapper.find(`${vignette} [data-champ="precision"]`).exists()).toBe(false)
    expect(texte(wrapper, '[data-champ="annonce-marche"]')).toBe(`Vous suivez « ${INTITULE}, France ».`)
    expect(document.activeElement).toBe(wrapper.get(bouton).element)
  })
})

describe('GererActualiteView, « Mes baromètres » et nombre de personnes', () => {
  test('EMP-03 : la liste reprend les baromètres suivis dans l’ordre du serveur, avec leur métier et leur territoire', async () => {
    const { wrapper } = await ouvrirMarche(table([], [DEVELOPPEUR_FRANCE, DEVELOPPEUR_RHONE]))

    expect(titres(wrapper, 'suivis')).toEqual([INTITULE, INTITULE])
    expect(textes(wrapper, `${zone('suivis')} [data-champ="territoire"]`)).toEqual(['Territoire : France', 'Territoire : Rhône'])
    expect(texte(wrapper, '[data-champ="synthese-suivis"]')).toBe('2 baromètres suivis')
    expect(wrapper.get('#titre-barometres-suivis').text()).toBe('Mes baromètres')
  })

  test('EMP-07-S1 : le nombre de personnes n’apparaît que s’il est restitué, à partir de 5, jamais 0 ni « moins de 5 »', async () => {
    const { wrapper } = await ouvrirMarche(
      table([], [
        { ...DEVELOPPEUR_FRANCE, comptes: 12 },
        DEVELOPPEUR_RHONE,
        barometre('J1506', 'Soins infirmiers', 'FR', 'France', { comptes: 5 }),
      ]),
    )

    expect(wrapper.get(`${vignetteBarometre('M1805:FR')} [data-champ="suiveurs"]`).text()).toBe('12 personnes suivent')
    expect(wrapper.get(`${vignetteBarometre('J1506:FR')} [data-champ="suiveurs"]`).text()).toBe('5 personnes suivent')
    const sansNombre = wrapper.get(vignetteBarometre('M1805:DEP-69'))
    expect(sansNombre.find('[data-champ="suiveurs"]').exists()).toBe(false)
    expect(sansNombre.text()).not.toMatch(/personnes?|moins de|\b0\b/)
  })

  test('EMP-07 : le nombre de personnes du serveur après un suivi s’écrit sur la vignette des résultats et de la liste', async () => {
    const suivi = { ...DEVELOPPEUR_FRANCE, comptes: 6 }
    const { wrapper } = await chercherMetier(table([DEVELOPPEUR], [], { [`POST ${CHEMIN_BAROMETRES}`]: { statut: 201, corps: suivi } }))
    await cliquer(wrapper, boutonSuivi('resultats', 'M1805:FR'))

    expect(textes(wrapper, '[data-barometre="M1805:FR"] [data-champ="suiveurs"]')).toEqual(['6 personnes suivent', '6 personnes suivent'])
  })

  test('sans baromètre suivi, la liste le dit', async () => {
    const { wrapper } = await ouvrirMarche(table([]))

    expect(texte(wrapper, '[data-champ="vide-suivis"]')).toBe('Vous ne suivez aucun baromètre.')
    expect(wrapper.find(`${zone('suivis')} ul`).exists()).toBe(false)
  })

  test('un métier déjà suivi est présenté « Suivi » dans les résultats', async () => {
    const { wrapper } = await chercherMetier(table([DEVELOPPEUR, INFIRMIER], [DEVELOPPEUR_FRANCE]))

    expect(wrapper.get(boutonSuivi('resultats', 'M1805:FR')).attributes('data-etat')).toBe('SUIVI')
    expect(wrapper.get(boutonSuivi('resultats', 'J1506:FR')).attributes('data-etat')).toBe('NON_SUIVI')
  })
})

describe('GererActualiteView, chargement et échecs de lecture', () => {
  test('pendant la lecture des baromètres et des territoires, la page annonce le chargement', async () => {
    simulerApi(table([]))
    const liberer = retenirReponse(`${CHEMIN_BAROMETRES}?page=0&size=200`)
    const { wrapper } = await monter('/abonner/actualite')
    await wrapper.get('button[data-famille="marche"]').trigger('click')
    await attendre()

    expect(texte(wrapper, '[data-champ="chargement-suivis"]')).toBe('Chargement de vos baromètres…')
    await liberer()
    expect(wrapper.find('[data-champ="chargement-suivis"]').exists()).toBe(false)
  })

  test('la lecture refusée des baromètres affiche son message, masque les résultats et « Réessayer » rend le focus au titre', async () => {
    let lectures = 0
    const { wrapper } = await ouvrirMarche(
      table([DEVELOPPEUR], [], {
        [`GET ${CHEMIN_BAROMETRES}`]: () =>
          lectures++ === 0 ? erreurApi(503, 'Baromètres indisponibles.') : pageBarometres([DEVELOPPEUR_RHONE]),
      }),
    )
    expect(texte(wrapper, ALERTE)).toContain('Baromètres indisponibles.')

    await wrapper.get(CHAMP).setValue('développeur')
    await soumettre(wrapper, FORMULAIRE)
    expect(wrapper.find(`${zone('resultats')} [data-barometre]`).exists()).toBe(false)

    focaliser(wrapper, `${ALERTE} button`)
    await cliquer(wrapper, `${ALERTE} button`)

    expect(wrapper.find(ALERTE).exists()).toBe(false)
    expect(titres(wrapper, 'suivis')).toEqual([INTITULE])
    expect(wrapper.find(`${zone('resultats')} [data-barometre]`).exists()).toBe(true)
    const titre = wrapper.get('#titre-barometres-suivis').element as HTMLElement
    expect(document.activeElement).toBe(titre)
    expect(titre.getAttribute('tabindex')).toBe('-1')
  })
})

describe('GererActualiteView, échec de lecture des territoires', () => {
  test('la lecture refusée des territoires affiche son message, désactive la liste et « Réessayer » la remplit', async () => {
    let lectures = 0
    const { wrapper } = await ouvrirMarche(
      table([], [], {
        [`GET ${CHEMIN_TERRITOIRES}`]: () =>
          lectures++ === 0 ? erreurApi(503, 'Territoires indisponibles.') : { corps: TERRITOIRES },
      }),
    )
    expect(texte(wrapper, ALERTE)).toContain('Territoires indisponibles.')
    expect((wrapper.get(TERRITOIRE).element as HTMLSelectElement).disabled).toBe(true)

    focaliser(wrapper, `${ALERTE} button`)
    await cliquer(wrapper, `${ALERTE} button`)

    expect((wrapper.get(TERRITOIRE).element as HTMLSelectElement).disabled).toBe(false)
    expect((wrapper.get(TERRITOIRE).element as HTMLSelectElement).value).toBe('FR')
    expect(document.activeElement).toBe(wrapper.get(TERRITOIRE).element)
  })
})

describe('GererActualiteView, baromètres dans les quatre mises en page', () => {
  test.each(IDENTIFIANTS)('AFF-02 : la mise en page « %s » restitue les mêmes faits, recherche et liste', async (identifiant) => {
    const { wrapper } = await chercherMetier(table([DEVELOPPEUR], [{ ...DEVELOPPEUR_RHONE, comptes: 8 }], {}, identifiant))

    expect(wrapper.findAll(`[data-liste-barometres="${identifiant}"]`)).toHaveLength(2)
    expect(titres(wrapper, 'resultats')).toEqual([INTITULE])
    expect(titres(wrapper, 'suivis')).toEqual([INTITULE])
    expect(wrapper.get(`${zone('suivis')} [data-champ="suiveurs"]`).text()).toBe('8 personnes suivent')
    expect(wrapper.get(boutonSuivi('suivis', 'M1805:DEP-69')).text()).toBe(`Suivi ${INTITULE}, Rhône`)
  })
})

describe('GererActualiteView, recherche de métiers : accessibilité et messages', () => {
  test('une saisie refusée marque le champ invalide, le relie à l’aide et à l’erreur et lui rend le focus', async () => {
    const { wrapper } = await chercherMetier(table([DEVELOPPEUR]), 'a')

    const champ = wrapper.get(CHAMP)
    const erreurSaisie = wrapper.get('[data-champ="erreur-saisie"]')
    expect(erreurSaisie.attributes('id')).toBeTruthy()
    expect(champ.attributes('aria-invalid')).toBe('true')
    const reliees = (champ.attributes('aria-describedby') ?? '').split(' ')
    expect(reliees).toContain('aide-metiers')
    expect(reliees).toContain(erreurSaisie.attributes('id'))
    expect(document.activeElement).toBe(champ.element)
  })

  test('une saisie corrigée retire l’invalidité et l’erreur du champ', async () => {
    const { wrapper } = await chercherMetier(table([DEVELOPPEUR]), 'a')
    await wrapper.get(CHAMP).setValue('développeur')
    await soumettre(wrapper, FORMULAIRE)

    expect(wrapper.find('[data-champ="erreur-saisie"]').exists()).toBe(false)
    expect(wrapper.get(CHAMP).attributes('aria-invalid')).toBeUndefined()
    expect(wrapper.get(CHAMP).attributes('aria-describedby')).toBe('aide-metiers')
  })

  test('changer de territoire remplace l’annonce de suivi par « Résultats pour <territoire> »', async () => {
    const { wrapper } = await chercherMetier(
      table([DEVELOPPEUR], [], { [`POST ${CHEMIN_BAROMETRES}`]: { statut: 201, corps: DEVELOPPEUR_FRANCE } }),
    )
    await cliquer(wrapper, boutonSuivi('resultats', 'M1805:FR'))
    expect(texte(wrapper, '[data-champ="annonce-marche"]')).toBe(`Vous suivez « ${INTITULE}, France ».`)

    await wrapper.get(TERRITOIRE).setValue('DEP-69')
    await attendre()

    expect(texte(wrapper, '[data-champ="annonce-marche"]')).toBe('Résultats pour Rhône.')
  })

  test('changer de territoire sans résultat affiché n’annonce rien', async () => {
    const { wrapper } = await ouvrirMarche(table([DEVELOPPEUR]))
    await wrapper.get(TERRITOIRE).setValue('DEP-69')
    await attendre()

    expect(wrapper.get('[data-champ="annonce-marche"]').text()).toBe('')
  })
})

describe('GererActualiteView, explication des résultats absents', () => {
  test('territoires en échec : « Métiers trouvés » dit pourquoi aucun résultat ne s’affiche', async () => {
    const { wrapper } = await chercherMetier(
      table([DEVELOPPEUR], [], { [`GET ${CHEMIN_TERRITOIRES}`]: erreurApi(503, 'Territoires indisponibles.') }),
    )

    expect(wrapper.find(`${zone('resultats')} [data-barometre]`).exists()).toBe(false)
    const raison = texte(wrapper, `${zone('resultats')} [data-champ="resultats-indisponibles"]`)
    expect(raison).toContain('territoires')
    expect(raison).toContain('ne s’affichent pas')
  })

  test('baromètres suivis en échec : « Métiers trouvés » dit pourquoi aucun résultat ne s’affiche', async () => {
    const { wrapper } = await chercherMetier(
      table([DEVELOPPEUR], [], { [`GET ${CHEMIN_BAROMETRES}`]: erreurApi(503, 'Baromètres indisponibles.') }),
    )

    const raison = texte(wrapper, `${zone('resultats')} [data-champ="resultats-indisponibles"]`)
    expect(raison).toContain('baromètres suivis')
    expect(raison).toContain('ne s’affichent pas')
  })

  test('sans échec de lecture, aucune explication n’est affichée', async () => {
    const { wrapper } = await chercherMetier(table([DEVELOPPEUR]))

    expect(wrapper.find('[data-champ="resultats-indisponibles"]').exists()).toBe(false)
  })
})
