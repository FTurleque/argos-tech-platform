// Page « Gérer l'actualité » (SUJ-13) : vignettes des thèmes des sources web, avec leur nombre de sources et un lien vers
// « Sources » restreinte au thème ; renvoi au catalogue des sujets de « Gérer ma veille ». Les familles des entités et du
// marché sont testées par entites.spec.ts et marche.spec.ts.
import { describe, expect, test } from 'vitest'
import { miseEnPage } from './catalogue-factice'
import { attendre, erreurApi, monter, simulerApi, texte, textes } from './support'

const SOURCES = '/api/v1/veille-web/sources'

function source(id: string, theme: string | null) {
  return {
    id, portee: 'PERSONNELLE', espaceId: null, proprietaireId: 'moi', type: 'FLUX', adresse: `https://exemple.org/${id}.xml`,
    libelle: id, etat: 'ACTIVE', echecsConsecutifs: 0, derniereErreur: null, derniereCollecteLe: null, dernierSuccesLe: null,
    prochaineCollecteLe: null, creeLe: '2026-11-01T00:00:00Z', theme,
  }
}

describe('GererActualiteView, thèmes des sources web', () => {
  test('SUJ-13-S3 : deux sources rangées dans « IA » : une vignette « IA », deux sources, vers « Sources » restreinte', async () => {
    simulerApi({
      [`GET ${SOURCES}`]: { corps: [source('a', 'IA'), source('b', 'Java'), source('c', 'IA'), source('d', null)] },
      'GET /api/v1/preferences': miseEnPage('classique'),
    })
    const { wrapper } = await monter('/abonner/actualite')

    expect(texte(wrapper, 'h1')).toBe('Gérer l’actualité')
    expect(textes(wrapper, '[data-theme] .vignette-theme-nom')).toEqual(['IA', 'Java'])
    const vignetteIa = wrapper.get('[data-theme="IA"]')
    expect(vignetteIa.get('[data-champ="nombre-sources"]').text()).toBe('2 sources')
    expect(vignetteIa.get('a').attributes('href')).toBe('/sources?theme=IA')
  })

  test('sans source rangée, la page invite à ranger les sources', async () => {
    simulerApi({ [`GET ${SOURCES}`]: { corps: [source('d', null)] }, 'GET /api/v1/preferences': miseEnPage('classique') })
    const { wrapper } = await monter('/abonner/actualite')

    expect(texte(wrapper, '[data-champ="aucun-theme"]')).toContain('Aucune source rangée dans un thème')
    expect(wrapper.find('[data-theme]').exists()).toBe(false)
  })

  test('une lecture des sources refusée est signalée sans masquer les entités ni le marché', async () => {
    simulerApi({ [`GET ${SOURCES}`]: erreurApi(500, 'Boum'), 'GET /api/v1/preferences': miseEnPage('classique') })
    const { wrapper } = await monter('/abonner/actualite')

    expect(wrapper.get('[data-section="themes-sources"] [role="alert"]').text()).toContain('Réessayer')
    expect(wrapper.find('button[data-famille="entites"]').exists()).toBe(true)
    expect(wrapper.find('button[data-famille="marche"]').exists()).toBe(true)
  })

})

describe('GererActualiteView, reprise et renvois', () => {
  test('« Réessayer », qui disparaît avec le message d’échec, rend le focus au titre de la section', async () => {
    let lectures = 0
    simulerApi({
      [`GET ${SOURCES}`]: () => (lectures++ === 0 ? erreurApi(500, 'Boum') : { corps: [source('a', 'IA')] }),
      'GET /api/v1/preferences': miseEnPage('classique'),
    })
    const { wrapper } = await monter('/abonner/actualite')
    const reessayer = wrapper.get('[data-section="themes-sources"] [role="alert"] button')
    ;(reessayer.element as HTMLButtonElement).focus()

    await reessayer.trigger('click')
    await attendre()

    expect(wrapper.find('[data-section="themes-sources"] [role="alert"]').exists()).toBe(false)
    const titreSection = wrapper.get('#titre-themes-sources').element
    expect(document.activeElement).toBe(titreSection)
    expect(titreSection.getAttribute('tabindex')).toBe('-1')
    expect(textes(wrapper, '[data-theme] .vignette-theme-nom')).toEqual(['IA'])
  })

  test('la page renvoie le catalogue des sujets à « Gérer ma veille »', async () => {
    simulerApi({ [`GET ${SOURCES}`]: { corps: [] }, 'GET /api/v1/preferences': miseEnPage('classique') })
    const { wrapper } = await monter('/abonner/actualite')

    expect(wrapper.get('[data-champ="repartition"] a').attributes('href')).toBe('/abonner/veille')
  })
})
