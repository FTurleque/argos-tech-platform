// Écran « Intégrité des impacts » (COR-15) : verdict et anomalies, contrôle relancé, refus du serveur, lien de
// navigation réservé à l'administrateur plateforme.
import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, describe, expect, test, vi as simulation } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import App from '../../src/App.vue'
import { ROUTES_IHM } from '../../src/router'
import { etatSession } from '../../src/session/session'
import { appelsVers, cliquer, erreurApi, monter, simulerApi, texte, type TableApi } from './support'

const CHEMIN = '/api/v1/ops/impacts/integrity'
const ADRESSE = '/exploitation/integrite'
const INTACT = {
  impacts: 12,
  withoutSignal: 0,
  withoutProject: 0,
  withoutComponent: 0,
  withoutMethod: 0,
  withoutProvenance: 0,
  intact: true,
}
const COMPTE = { id: 'moi', nomAffiche: null, email: null, adminPlateforme: true, creeLe: '2026-01-01T00:00:00Z' }

/** API dont le premier contrôle est intact et les suivants signalent trois impacts sans composant. */
function anomalieAuSecondControle(): TableApi {
  const reponses = [INTACT]
  const anomalie = { ...INTACT, withoutComponent: 3, intact: false }
  return { [`GET ${CHEMIN}`]: () => ({ corps: reponses.shift() ?? anomalie }) }
}

/** Liens du sous-menu des paramètres, pour le compte en session. */
async function liens(adminPlateforme: boolean): Promise<string> {
  etatSession.compte = { ...COMPTE, adminPlateforme }
  const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
  const wrapper = mount(App, { global: { plugins: [router], stubs: { RouterView: true } } })
  await flushPromises()
  await wrapper.get('nav[aria-label="Navigation principale"] button[data-sous-menu="parametres"]').trigger('click')
  return wrapper.get('[data-liste-sous-menu="parametres"]').text()
}

afterEach(() => {
  etatSession.compte = null
})

describe('IntegriteImpactsView (COR-15)', () => {
  test('données intactes : impacts contrôlés et verdict', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: { corps: INTACT } })
    const { wrapper } = await monter(ADRESSE)
    expect(texte(wrapper, '[data-champ="verdict"]')).toBe('12 impacts contrôlés : aucune anomalie.')
    expect(texte(wrapper, '[data-anomalie="withoutComponent"]')).toContain('0')
  })

  test('contrôle relancé : l’anomalie apparaît avec son nombre', async () => {
    const appels = simulerApi(anomalieAuSecondControle())
    const { wrapper } = await monter(ADRESSE)

    await cliquer(wrapper, '[data-action="controler"]')

    expect(appelsVers(appels, 'GET', CHEMIN)).toHaveLength(2)
    expect(texte(wrapper, '[data-champ="verdict"]')).toBe('12 impacts contrôlés : anomalies détectées.')
    expect(texte(wrapper, '[data-anomalie="withoutComponent"]')).toContain('3')
  })

  test('contrôle en cours : annoncé tant que le serveur n’a pas répondu', async () => {
    simulation.stubGlobal('fetch', () => new Promise<Response>(() => {}))
    const { wrapper } = await monter(ADRESSE)
    expect(texte(wrapper, '[data-champ="verdict"]')).toBe('Contrôle en cours…')
  })

  test('refus du serveur : message, sans aucun chiffre', async () => {
    simulerApi({ [`GET ${CHEMIN}`]: erreurApi(403, 'Action réservée à l’administrateur plateforme.') })
    const { wrapper } = await monter(ADRESSE)
    expect(texte(wrapper, '[data-erreur="integrite"]')).toContain('administrateur plateforme')
    expect(wrapper.find('[data-tableau="integrite"]').exists()).toBe(false)
  })

  test('AFF-10-S2 : l’écran n’est proposé, sous les paramètres, qu’à l’administrateur plateforme', async () => {
    simulerApi({})
    expect(await liens(true)).toContain('Intégrité')
    expect(await liens(false)).not.toContain('Intégrité')
  })
})
