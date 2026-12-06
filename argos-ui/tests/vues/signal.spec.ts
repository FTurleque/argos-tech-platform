// Vue d'un signal (ALR-09-S1) : provenance et historique, ou erreur.
import { describe, expect, test } from 'vitest'
import { erreurApi, monter, retenirReponse, simulerApi, texte } from './support'
import { DETAIL_SIGNAL as DETAIL, SIGNAL_ID } from './signal-factice'

describe('SignalView', () => {
  test('affiche le signal, sa provenance et ses paquets affectés, titre rendu comme texte', async () => {
    simulerApi({
      [`GET /api/v1/signals/${SIGNAL_ID}`]: { corps: DETAIL },
      [`GET /api/v1/signals/${SIGNAL_ID}/impacts`]: { corps: { items: [], page: 0, size: 50, total: 0 } },
    })
    const { wrapper } = await monter(`/signaux/${SIGNAL_ID}`)
    expect(wrapper.get('h1').text()).toBe('Injection dans <script>alert(1)</script>')
    expect(wrapper.find('h1 script').exists()).toBe(false)
    expect(wrapper.get('[data-provenance]').text()).toContain('OSV GHSA-1234 · gravité élevée')
    expect(wrapper.find('[data-exploite]').exists()).toBe(true)
    expect(wrapper.text()).toContain('npm:lodash')
    expect(wrapper.text()).toContain('Alias : CVE-2026-0001')
  })

  test('affiche l’erreur d’un signal introuvable', async () => {
    simulerApi({ [`GET /api/v1/signals/${SIGNAL_ID}`]: erreurApi(404, 'Signal introuvable.') })
    const { wrapper } = await monter(`/signaux/${SIGNAL_ID}`)
    expect(wrapper.get('[role="alert"]').text()).toContain('Signal introuvable.')
  })

  test('refuse un identifiant qui n’est pas un UUID, sans appel', async () => {
    const appels = simulerApi({})
    const { wrapper } = await monter('/signaux/pas-un-uuid')
    expect(appels).toHaveLength(0)
    expect(wrapper.get('[role="alert"]').text()).toContain('Identifiant de signal invalide.')
  })
})

const BLOC_IMPACTS = '[data-traitement-impacts]'
const AUCUN_IMPACT = 'Aucun impact visible pour ce signal.'

describe('SignalView : lecture des impacts', () => {
  test('le signal n’est pas dit sans impact avant que ses impacts soient lus', async () => {
    simulerApi({
      [`GET /api/v1/signals/${SIGNAL_ID}`]: { corps: DETAIL },
      [`GET /api/v1/signals/${SIGNAL_ID}/impacts`]: { corps: { items: [], page: 0, size: 50, total: 0 } },
    })
    const liberer = retenirReponse('&size=200')
    const { wrapper } = await monter(`/signaux/${SIGNAL_ID}`)

    expect(wrapper.text()).not.toContain(AUCUN_IMPACT)
    expect(texte(wrapper, `${BLOC_IMPACTS} output`)).toBe('Chargement des impacts…')
    await liberer()
    expect(wrapper.text()).toContain(AUCUN_IMPACT)
    expect(wrapper.find(`${BLOC_IMPACTS} output`).exists()).toBe(false)
  })

  test('l’échec de lecture des impacts est annoncé en alerte, sans les dire absents', async () => {
    simulerApi({
      [`GET /api/v1/signals/${SIGNAL_ID}`]: { corps: DETAIL },
      [`GET /api/v1/signals/${SIGNAL_ID}/impacts`]: erreurApi(503, 'Base indisponible.'),
    })
    const { wrapper } = await monter(`/signaux/${SIGNAL_ID}`)

    expect(texte(wrapper, `${BLOC_IMPACTS} [role="alert"]`)).toBe('Impacts indisponibles.')
    expect(wrapper.text()).not.toContain(AUCUN_IMPACT)
    expect(wrapper.find(`${BLOC_IMPACTS} output`).exists()).toBe(false)
  })
})
