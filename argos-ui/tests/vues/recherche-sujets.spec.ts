// « Recherche » combinée (RCH-08) : un même champ cherche les sujets du catalogue et les éléments de veille ; la section
// « Sujets à suivre » vient d'abord, avec le bouton de suivi de chaque sujet, puis la section « Éléments de veille ».
import { describe, expect, test } from 'vitest'
import { CHEMIN, cheminSuivi, page, sujet } from './catalogue-factice'
import { appelsVers, attendre, cliquer, monter, simulerApi, texte, type TableApi } from './support'

const JAVA = sujet('java', 'Java')

const AVIS = {
  type: 'AVIS_SECURITE', id: '44444444-4444-4444-8444-444444444444', source: 'OSV', identifiant: 'CVE-2026-0002',
  titre: 'Java : faille corrigée', extrait: null, gravite: 'HIGH', date: null, lien: null, pertinence: 1, projets: [],
}

function table(sujets: unknown[]): TableApi {
  return {
    'GET /api/v1/vues': { corps: [] },
    'GET /api/v1/recherche': { corps: { elements: [AVIS], page: 0, taille: 20, total: 1, message: null } },
    [`GET ${CHEMIN}`]: page(sujets),
    [`POST ${cheminSuivi('java')}`]: { statut: 201, corps: { ...JAVA, etatSuivi: 'SUIVI' } },
  }
}

async function rechercher(texteCherche: string, sujets: unknown[]) {
  const appels = simulerApi(table(sujets))
  const { wrapper } = await monter('/recherche')
  await wrapper.get('#recherche-texte').setValue(texteCherche)
  await wrapper.get('form[role="search"]').trigger('submit')
  await attendre()
  return { appels, wrapper }
}

describe('RechercheView : sujets à suivre', () => {
  test('RCH-08-S1 : « Sujets à suivre » vient avant « Éléments de veille », chacune avec son nombre', async () => {
    const { appels, wrapper } = await rechercher('java', [JAVA])

    const lecture = appelsVers(appels, 'GET', CHEMIN)
    expect(lecture).toHaveLength(1)
    expect(lecture[0].chemin).toContain('q=java')
    const sections = wrapper.findAll('[data-section]').map((section) => section.attributes('data-section'))
    expect(sections.indexOf('sujets')).toBeLessThan(sections.indexOf('elements'))
    expect(texte(wrapper, '[data-champ="nombre-sujets"]')).toBe('1 sujet trouvé')
    expect(wrapper.get('[data-sujet="java"] button').text()).toContain('Suivre')
    expect(wrapper.get('[data-section="elements"]').text()).toContain('Java : faille corrigée')
  })

  test('RCH-08-S2 : « Suivre » suit le sujet sans relancer la recherche', async () => {
    const { appels, wrapper } = await rechercher('java', [JAVA])

    await cliquer(wrapper, '[data-sujet="java"] button')

    expect(appelsVers(appels, 'POST', cheminSuivi('java'))).toHaveLength(1)
    expect(wrapper.get('[data-sujet="java"] button').text()).toContain('Suivi')
    expect(appelsVers(appels, 'GET', '/api/v1/recherche')).toHaveLength(1)
    expect(appelsVers(appels, 'GET', CHEMIN)).toHaveLength(1)
    // Le suivi est annoncé aux aides techniques par une zone de sortie, sans déplacer le focus.
    const annonce = wrapper.get('output[data-annonce-sujets]')
    expect(annonce.attributes('aria-live')).toBe('polite')
    expect(annonce.text()).not.toBe('')
  })

  test('RCH-08-S3 : aucun sujet trouvé, les éléments de veille restent affichés', async () => {
    const { wrapper } = await rechercher('Oracle correctif', [])

    expect(texte(wrapper, '[data-champ="aucun-sujet"]')).toBe('Aucun sujet ne correspond à votre recherche.')
    expect(wrapper.find('[data-sujet]').exists()).toBe(false)
    expect(wrapper.get('[data-section="elements"]').text()).toContain('Java : faille corrigée')
  })
})
