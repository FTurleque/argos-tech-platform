// « Sources » (WEB-08, PRF-13, tâche 3.3 d'`enrichir-ma-veille`) : sources web visibles, état de chacune, thème rangé et
// rangement (nouveau thème, changement, retrait). Le serveur décide des droits et valide le thème ; la page affiche
// sa réponse ou son refus.
import { describe, expect, test } from 'vitest'
import type { VueWrapper } from '@vue/test-utils'
import { appelsVers, attendre, erreurApi, monter, simulerApi, type AppelApi, type ReponseSimulee } from './support'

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
    expect(ligne(wrapper, 'b').text()).toContain('Sans thème')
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
    expect(ligne(wrapper, 'a').text()).toContain('Sans thème')
    wrapper.unmount()
  })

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
