// « Sources » (WEB-08, PRF-13, tâche 3.3 d'`enrichir-ma-veille`) : sources web visibles, état de chacune, thème rangé et
// rangement (nouveau thème, changement, retrait). Le serveur décide des droits et valide le thème ; la page affiche
// sa réponse ou son refus.
import { describe, expect, test } from 'vitest'
import type { VueWrapper } from '@vue/test-utils'
import { appelsVers, attendre, erreurApi, monter, simulerApi, texte, type AppelApi, type ReponseSimulee } from './support'

const LISTE = '/api/v1/veille-web/sources'

function source(id: string, libelle: string, theme: string | null, portee = 'PERSONNELLE', etat = 'ACTIVE') {
  return {
    id, portee, espaceId: null, proprietaireId: 'moi', type: 'FLUX', adresse: `https://exemple.org/${id}.xml`, libelle,
    etat, echecsConsecutifs: 0, derniereErreur: null, derniereCollecteLe: null, dernierSuccesLe: null,
    prochaineCollecteLe: null, creeLe: '2026-11-01T00:00:00Z', theme,
  }
}

const SOURCES = [source('a', 'Blog Java', 'Java'), source('b', 'Gazette cloud', null, 'ESPACE', 'EN_ERREUR')]

function ligne(wrapper: VueWrapper, id: string) {
  return wrapper.get(`[data-source="${id}"]`)
}

/** Réponse du serveur à un rangement accepté : la source rangée sous le thème reçu. */
function rangementAccepte(rangee: ReturnType<typeof source>): (appel: AppelApi) => ReponseSimulee {
  return (appel) => ({ corps: { ...rangee, theme: (appel.corps as { theme: string }).theme } })
}

async function ranger(wrapper: VueWrapper, id: string, theme: string): Promise<void> {
  await ligne(wrapper, id).get('input[name="theme"]').setValue(theme)
  await ligne(wrapper, id).get('form').trigger('submit')
  await attendre()
}

describe('SourcesWebView : liste et thème rangé', () => {
  test('WEB-08 : chaque source montre son nom, sa portée, son état et son thème, ou l’absence de thème', async () => {
    simulerApi({ [`GET ${LISTE}`]: { corps: SOURCES } })
    const { wrapper } = await monter('/sources')

    expect(wrapper.get('h1').text()).toBe('Sources')
    expect(ligne(wrapper, 'a').text()).toContain('Blog Java')
    expect(ligne(wrapper, 'a').text()).toContain('Personnelle')
    expect((ligne(wrapper, 'a').get('input[name="theme"]').element as HTMLInputElement).value).toBe('Java')
    expect(ligne(wrapper, 'b').text()).toContain('Espace')
    expect(ligne(wrapper, 'b').text()).toContain('En erreur')
    expect((ligne(wrapper, 'b').get('input[name="theme"]').element as HTMLInputElement).value).toBe('')
    expect(ligne(wrapper, 'b').get('input[name="theme"]').attributes('placeholder')).toBe('Sans thème')
    // L'absence de thème est un texte de la ligne, lu par les aides techniques, pas seulement l'indication du champ vide.
    expect(ligne(wrapper, 'b').get('[data-champ="sans-theme"]').text()).toBe('Sans thème')
    expect(ligne(wrapper, 'a').find('[data-champ="sans-theme"]').exists()).toBe(false)
    wrapper.unmount()
  })

  test('aucune source : la page le dit', async () => {
    simulerApi({ [`GET ${LISTE}`]: { corps: [] } })
    const { wrapper } = await monter('/sources')

    expect(wrapper.text()).toContain('Aucune source')
    wrapper.unmount()
  })

  test('un échec de lecture est signalé et propose de réessayer', async () => {
    simulerApi({ [`GET ${LISTE}`]: erreurApi(500, 'Boum') })
    const { wrapper } = await monter('/sources')

    expect(wrapper.get('[role="alert"]').text()).toContain('Le serveur a répondu 500.')
    expect(wrapper.findAll('button').some((bouton) => bouton.text() === 'Réessayer')).toBe(true)
    wrapper.unmount()
  })
})

describe('SourcesWebView : rangement', () => {
  test('WEB-08 : le champ du thème ne laisse pas saisir plus que les 40 caractères admis par le serveur', async () => {
    simulerApi({ [`GET ${LISTE}`]: { corps: SOURCES } })
    const { wrapper } = await monter('/sources')

    expect(ligne(wrapper, 'a').get('input[name="theme"]').attributes('maxlength')).toBe('40')
    wrapper.unmount()
  })

  test('WEB-08-S1 : ranger une source envoie son thème, affiche la réponse et l’annonce', async () => {
    const appels = simulerApi({
      [`GET ${LISTE}`]: { corps: SOURCES },
      [`PATCH ${LISTE}/b`]: rangementAccepte(SOURCES[1]),
    })
    const { wrapper } = await monter('/sources')

    await ranger(wrapper, 'b', '  Cloud  ')

    expect(appelsVers(appels, 'PATCH', `${LISTE}/b`).map((appel) => appel.corps)).toEqual([{ theme: 'Cloud' }])
    expect((ligne(wrapper, 'b').get('input[name="theme"]').element as HTMLInputElement).value).toBe('Cloud')
    expect(wrapper.get('output[data-annonce]').text()).toContain('Gazette cloud')
    expect(wrapper.get('output[data-annonce]').text()).toContain('Cloud')
    wrapper.unmount()
  })

  test('un thème vide retire le thème de la source (theme nul)', async () => {
    const appels = simulerApi({
      [`GET ${LISTE}`]: { corps: SOURCES },
      [`PATCH ${LISTE}/a`]: { corps: { ...SOURCES[0], theme: null } },
    })
    const { wrapper } = await monter('/sources')

    await ranger(wrapper, 'a', '   ')

    expect(appelsVers(appels, 'PATCH', `${LISTE}/a`).map((appel) => appel.corps)).toEqual([{ theme: null }])
    expect((ligne(wrapper, 'a').get('input[name="theme"]').element as HTMLInputElement).value).toBe('')
    expect(texte(wrapper, '[data-annonce]')).toContain('sans thème')
    wrapper.unmount()
  })

})

describe('SourcesWebView : provenance du thème (WEB-11)', () => {
  const automatique = { ...source('a', 'Blog Java', 'Java'), themeAutomatique: true }
  const choisie = { ...source('c', 'Agile', 'IA'), themeAutomatique: false }
  const sansTheme = { ...source('b', 'Gazette cloud', null), themeAutomatique: false }

  test('chaque thème dit s’il est automatique ou choisi ; le champ porte cette description', async () => {
    simulerApi({ [`GET ${LISTE}`]: { corps: [automatique, choisie, sansTheme] } })
    const { wrapper } = await monter('/sources')

    const provenance = ligne(wrapper, 'a').get('[data-champ="provenance"]')
    expect(provenance.text()).toBe('Thème automatique')
    expect(ligne(wrapper, 'a').get('input[name="theme"]').attributes('aria-describedby')).toBe(provenance.attributes('id'))
    expect(ligne(wrapper, 'c').get('[data-champ="provenance"]').text()).toBe('Thème choisi')
    expect(ligne(wrapper, 'b').find('[data-champ="provenance"]').exists()).toBe(false)
    expect(ligne(wrapper, 'b').get('input[name="theme"]').attributes('aria-describedby')).toBeUndefined()
    wrapper.unmount()
  })

  test('WEB-11-S5 : un thème automatique corrigé devient choisi', async () => {
    simulerApi({
      [`GET ${LISTE}`]: { corps: [automatique] },
      [`PATCH ${LISTE}/a`]: { corps: { ...automatique, theme: 'JVM', themeAutomatique: false } },
    })
    const { wrapper } = await monter('/sources')

    await ranger(wrapper, 'a', 'JVM')

    expect(ligne(wrapper, 'a').get('[data-champ="provenance"]').text()).toBe('Thème choisi')
    expect(texte(wrapper, '[data-annonce]')).toContain('« JVM » (thème choisi)')
    wrapper.unmount()
  })

  test('un serveur antérieur, qui ne donne pas la provenance, n’affiche aucune mention et laisse ranger', async () => {
    simulerApi({ [`GET ${LISTE}`]: { corps: SOURCES }, [`PATCH ${LISTE}/a`]: rangementAccepte(SOURCES[0]) })
    const { wrapper } = await monter('/sources')

    expect(wrapper.find('[data-champ="provenance"]').exists()).toBe(false)
    expect(ligne(wrapper, 'a').get('input[name="theme"]').attributes('aria-describedby')).toBeUndefined()
    await ranger(wrapper, 'a', 'JVM')
    expect((ligne(wrapper, 'a').get('input[name="theme"]').element as HTMLInputElement).value).toBe('JVM')
    wrapper.unmount()
  })

  test('WEB-04 : un thème venu d’un flux s’affiche comme du texte, jamais comme du balisage', async () => {
    const piege = '<img src=x onerror=alert(1)>'
    simulerApi({ [`GET ${LISTE}`]: { corps: [{ ...automatique, theme: piege }] } })
    const { wrapper } = await monter('/sources')

    expect((ligne(wrapper, 'a').get('input[name="theme"]').element as HTMLInputElement).value).toBe(piege)
    expect(wrapper.find('img[src="x"]').exists()).toBe(false)
    wrapper.unmount()
  })
})

describe('SourcesWebView : refus du rangement', () => {
  test('un refus du serveur est affiché tel quel et laisse le thème rangé', async () => {
    simulerApi({
      [`GET ${LISTE}`]: { corps: SOURCES },
      [`PATCH ${LISTE}/a`]: erreurApi(400, 'Le thème ne peut pas dépasser 40 caractères.', 'DONNEE_INVALIDE'),
    })
    const { wrapper } = await monter('/sources')

    await ranger(wrapper, 'a', 'x'.repeat(41))

    expect(wrapper.get('[role="alert"]').text()).toContain('Le thème ne peut pas dépasser 40 caractères.')
    expect(ligne(wrapper, 'a').text()).toContain('Java')
    wrapper.unmount()
  })

  test('un refus de droits (403) est traduit', async () => {
    simulerApi({ [`GET ${LISTE}`]: { corps: SOURCES }, [`PATCH ${LISTE}/b`]: erreurApi(403, 'Interdit') })
    const { wrapper } = await monter('/sources')

    await ranger(wrapper, 'b', 'Cloud')

    expect(wrapper.get('[role="alert"]').text()).toContain('Accès refusé')
    wrapper.unmount()
  })
})

describe('SourcesWebView : thème modifiable et restriction à un thème (WEB-08, SUJ-13-S3)', () => {
  test('le champ du thème propose les thèmes existants et se libelle « Thème »', async () => {
    simulerApi({ [`GET ${LISTE}`]: { corps: [...SOURCES, source('c', 'Agile', 'IA')] } })
    const { wrapper } = await monter('/sources')

    const options = wrapper.findAll('datalist#themes-existants option').map((option) => option.attributes('value'))
    expect(options).toEqual(['IA', 'Java'])
    const champ = ligne(wrapper, 'a').get('input[name="theme"]')
    expect(champ.attributes('list')).toBe('themes-existants')
    expect(ligne(wrapper, 'a').get(`label[for="${champ.attributes('id')}"]`).text()).toBe('Thème de Blog Java')
    expect(ligne(wrapper, 'a').get('button[type="submit"]').text()).toBe('Enregistrer')
    wrapper.unmount()
  })

  test('SUJ-13-S3 : `?theme=IA` ne montre que les sources de ce thème et propose de revenir à toutes', async () => {
    simulerApi({ [`GET ${LISTE}`]: { corps: [...SOURCES, source('c', 'Agile', 'IA')] } })
    const { wrapper } = await monter('/sources?theme=IA')

    expect(wrapper.get('h1').text()).toBe('Sources : IA')
    expect(wrapper.findAll('[data-source]').map((element) => element.attributes('data-source'))).toEqual(['c'])
    expect(wrapper.get('[data-restriction] a').attributes('href')).toBe('/sources')
    wrapper.unmount()
  })

  test('WEB-08 : `?theme=Java` montre aussi les sources rangées dans « java », proposé sous une seule écriture', async () => {
    simulerApi({ [`GET ${LISTE}`]: { corps: [source('c', 'Blog JVM', 'java'), ...SOURCES, source('d', 'Agile', 'IA')] } })
    const { wrapper } = await monter('/sources?theme=Java')

    expect(wrapper.findAll('[data-source]').map((element) => element.attributes('data-source'))).toEqual(['c', 'a'])
    const options = wrapper.findAll('datalist#themes-existants option').map((option) => option.attributes('value'))
    expect(options).toEqual(['IA', 'Java'])
    wrapper.unmount()
  })

  test('une source rangée hors du thème affiché quitte la liste et rend le focus au titre de la page', async () => {
    const agile = source('c', 'Agile', 'IA')
    simulerApi({ [`GET ${LISTE}`]: { corps: [...SOURCES, agile] }, [`PATCH ${LISTE}/c`]: rangementAccepte(agile) })
    const { wrapper } = await monter('/sources?theme=IA')
    ligne(wrapper, 'c').get('button[type="submit"]').element.focus()

    await ranger(wrapper, 'c', 'Java')

    expect(wrapper.find('[data-source="c"]').exists()).toBe(false)
    const titre = wrapper.get('h1').element
    expect(document.activeElement).toBe(titre)
    expect(titre.getAttribute('tabindex')).toBe('-1')
    wrapper.unmount()
  })
})
