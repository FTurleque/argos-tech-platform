// Alertes du poste : liste, détail avec lien vers le signal, alerte introuvable, réponses d'une alerte quittée.
import { describe, expect, test, vi as simulation } from 'vitest'
import * as suiviPoste from '../../src/contenu/suivi-poste'
import { attendre, erreurApi, monter, retenirReponse, simulerApi, texte, type ReponseSimulee } from './support'

const ALERTE_ID = '11111111-1111-4111-8111-111111111111'
const AUTRE_ALERTE_ID = '33333333-3333-4333-8333-333333333333'
const SIGNAL_ID = '22222222-2222-4222-8222-222222222222'
const ALERTE = {
  id: ALERTE_ID,
  nature: 'IMPACT',
  canal: 'DESKTOP',
  etat: 'ENVOYEE',
  titre: 'Faille critique dans log4j',
  gravite: 'CRITICAL',
  contenu: {
    elements: [{ signalId: SIGNAL_ID, titre: 'CVE-2021-44228', gravite: 'CRITICAL', projets: [], sources: [], lien: null }],
    resumeIa: null,
    etatResumeIa: 'ABSENT',
  },
  tentatives: 1,
  creeLe: '2026-11-20T10:00:00Z',
  envoyeLe: '2026-11-20T10:01:00Z',
}

describe('AlertesView', () => {
  test('liste les alertes du poste', async () => {
    simulerApi({ 'GET /api/v1/alertes': { corps: [ALERTE] } })
    const { wrapper } = await monter('/alertes')
    expect(wrapper.get(`a[href="/alertes/${ALERTE_ID}"]`).text()).toBe('Faille critique dans log4j')
    expect(wrapper.text()).toContain('gravité critique')
  })

  test('le détail d’une alerte mène à la vue du signal', async () => {
    simulerApi({
      [`GET /api/v1/alertes/${ALERTE_ID}`]: { corps: ALERTE },
      [`GET /api/v1/signals/${SIGNAL_ID}/impacts`]: { corps: { items: [], page: 0, size: 50, total: 0 } },
    })
    const { wrapper } = await monter(`/alertes/${ALERTE_ID}`)
    expect(wrapper.get('h1').text()).toBe('Faille critique dans log4j')
    expect(wrapper.find(`a[href="/signaux/${SIGNAL_ID}"]`).exists()).toBe(true)
  })

  test('REG-14 : un rappel sans signal mène à la fiche, dans l’application affichée', async () => {
    const lien = `https://argos.example/#/espaces/${SIGNAL_ID}?partie=reglementaire&fiche=${AUTRE_ALERTE_ID}`
    const rappel = { signalId: null, titre: 'Décret', gravite: null, projets: [], sources: [], lien }
    simulerApi({
      [`GET /api/v1/alertes/${ALERTE_ID}`]: { corps: { ...ALERTE, contenu: { ...ALERTE.contenu, elements: [rappel] } } },
    })
    const { wrapper } = await monter(`/alertes/${ALERTE_ID}`)

    expect(wrapper.get('[data-lien-rappel] a').attributes('href')).toBe(
      `/espaces/${SIGNAL_ID}?partie=reglementaire&fiche=${AUTRE_ALERTE_ID}`,
    )
    expect(wrapper.text()).not.toContain('Projets concernés')
  })

  test('une gravité faite d’un vecteur CVSS seul est nommée, en liste comme en détail', async () => {
    const vecteur = 'CVSS_V3:CVSS:3.1/AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H'
    simulerApi({
      'GET /api/v1/alertes': { corps: [{ ...ALERTE, gravite: vecteur }] },
      [`GET /api/v1/alertes/${ALERTE_ID}`]: { corps: { ...ALERTE, gravite: vecteur } },
      [`GET /api/v1/signals/${SIGNAL_ID}/impacts`]: { corps: { items: [], page: 0, size: 50, total: 0 } },
    })
    for (const adresse of ['/alertes', `/alertes/${ALERTE_ID}`]) {
      const { wrapper } = await monter(adresse)
      expect(wrapper.text()).toContain('non graduée (vecteur CVSS seul)')
      expect(wrapper.text()).not.toContain('AV:N')
    }
  })

  test('une gravité qui porte le nom d’une propriété d’objet reste affichée telle quelle', async () => {
    simulerApi({ 'GET /api/v1/alertes': { corps: [{ ...ALERTE, gravite: 'constructor' }] } })
    const { wrapper } = await monter('/alertes')
    expect(wrapper.text()).toContain('gravité constructor ·')
  })

  test('signale une alerte introuvable', async () => {
    simulerApi({ [`GET /api/v1/alertes/${ALERTE_ID}`]: erreurApi(404, 'Inconnue.') })
    const { wrapper } = await monter(`/alertes/${ALERTE_ID}`)
    expect(wrapper.text()).toContain('Alerte introuvable.')
  })
})

const AUTRE_ALERTE = { ...ALERTE, id: AUTRE_ALERTE_ID, titre: 'Faille dans OpenSSL' }

/**
 * Ouvre l'alerte, dont la réponse est retenue ; `quitter` mène à une autre adresse, et `liberer` fait ensuite arriver
 * la réponse de l'alerte quittée.
 */
async function ouvrirAlerteRetenue(reponseRetenue: ReponseSimulee = { corps: ALERTE }) {
  const consultee = simulation.spyOn(suiviPoste, 'alerteConsultee')
  simulerApi({
    'GET /api/v1/alertes': { corps: [] },
    [`GET /api/v1/alertes/${ALERTE_ID}`]: reponseRetenue,
    [`GET /api/v1/alertes/${AUTRE_ALERTE_ID}`]: { corps: AUTRE_ALERTE },
    [`GET /api/v1/signals/${SIGNAL_ID}/impacts`]: { corps: { items: [], page: 0, size: 50, total: 0 } },
  })
  const liberer = retenirReponse(`/api/v1/alertes/${ALERTE_ID}`)
  const { wrapper, router } = await monter(`/alertes/${ALERTE_ID}`)
  const quitter = async (adresse: string): Promise<void> => {
    await router.push(adresse)
    await attendre()
  }
  return { wrapper, consultee, quitter, liberer }
}

describe('AlertesView : réponse d’une alerte quittée', () => {
  test('ne remplace pas l’alerte affichée et ne marque que celle-ci comme consultée', async () => {
    const { wrapper, consultee, quitter, liberer } = await ouvrirAlerteRetenue()
    await quitter(`/alertes/${AUTRE_ALERTE_ID}`)

    await liberer()

    expect(wrapper.get('h1').text()).toBe('Faille dans OpenSSL')
    expect(consultee.mock.calls).toEqual([[AUTRE_ALERTE_ID]])
  })

  test('son échec ne remplace pas l’alerte affichée', async () => {
    const { wrapper, quitter, liberer } = await ouvrirAlerteRetenue(erreurApi(404, 'Inconnue.'))
    await quitter(`/alertes/${AUTRE_ALERTE_ID}`)

    await liberer()

    expect(wrapper.get('h1').text()).toBe('Faille dans OpenSSL')
    expect(wrapper.text()).not.toContain('Alerte introuvable.')
  })

  test('arrivée une fois la vue quittée, ne marque aucune alerte comme consultée', async () => {
    const { consultee, quitter, liberer } = await ouvrirAlerteRetenue()
    await quitter('/a-propos')

    await liberer()

    expect(consultee).not.toHaveBeenCalled()
  })

  test('la liste quittée puis rouverte n’est pas remplacée par son ancienne lecture', async () => {
    let lectures = 0
    simulerApi({
      'GET /api/v1/alertes': () => ({ corps: [(lectures += 1) === 1 ? ALERTE : AUTRE_ALERTE] }),
      [`GET /api/v1/alertes/${ALERTE_ID}`]: { corps: ALERTE },
      [`GET /api/v1/signals/${SIGNAL_ID}/impacts`]: { corps: { items: [], page: 0, size: 50, total: 0 } },
    })
    const liberer = retenirReponse('/api/v1/alertes?canal=DESKTOP&limite=50')
    const { wrapper, router } = await monter('/alertes')
    for (const adresse of [`/alertes/${ALERTE_ID}`, '/alertes']) {
      await router.push(adresse)
      await attendre()
    }

    await liberer()

    expect(wrapper.get('ul').text()).toContain('Faille dans OpenSSL')
    expect(wrapper.get('ul').text()).not.toContain('log4j')
  })
})

const ADRESSE_LISTE = '/api/v1/alertes?canal=DESKTOP&limite=50'

describe('AlertesView : lecture en cours', () => {
  test('l’alerte quittée ne reste pas affichée pendant la lecture de la suivante', async () => {
    simulerApi({
      [`GET /api/v1/alertes/${ALERTE_ID}`]: { corps: ALERTE },
      [`GET /api/v1/alertes/${AUTRE_ALERTE_ID}`]: { corps: AUTRE_ALERTE },
      [`GET /api/v1/signals/${SIGNAL_ID}/impacts`]: { corps: { items: [], page: 0, size: 50, total: 0 } },
    })
    const liberer = retenirReponse(`/api/v1/alertes/${AUTRE_ALERTE_ID}`)
    const { wrapper, router } = await monter(`/alertes/${ALERTE_ID}`)

    await router.push(`/alertes/${AUTRE_ALERTE_ID}`)
    await attendre()

    expect(wrapper.text()).not.toContain('log4j')
    expect(texte(wrapper, 'output')).toBe('Chargement de l’alerte…')
    await liberer()
    expect(wrapper.get('h1').text()).toBe('Faille dans OpenSSL')
    expect(wrapper.text()).not.toContain('Chargement')
  })

  test('la liste n’est pas annoncée vide avant d’être lue', async () => {
    simulerApi({ 'GET /api/v1/alertes': { corps: [] } })
    const liberer = retenirReponse(ADRESSE_LISTE)
    const { wrapper } = await monter('/alertes')

    expect(wrapper.text()).not.toContain('Aucune alerte.')
    expect(texte(wrapper, 'output')).toBe('Chargement de vos alertes…')
    await liberer()
    expect(wrapper.text()).toContain('Aucune alerte.')
    expect(wrapper.text()).not.toContain('Chargement')
  })

  test('la liste lue vide n’est pas annoncée vide pendant sa relecture', async () => {
    simulerApi({
      'GET /api/v1/alertes': { corps: [] },
      [`GET /api/v1/alertes/${ALERTE_ID}`]: { corps: ALERTE },
      [`GET /api/v1/signals/${SIGNAL_ID}/impacts`]: { corps: { items: [], page: 0, size: 50, total: 0 } },
    })
    const { wrapper, router } = await monter('/alertes')
    await router.push(`/alertes/${ALERTE_ID}`)
    await attendre()
    retenirReponse(ADRESSE_LISTE)

    await router.push('/alertes')
    await attendre()

    expect(wrapper.text()).not.toContain('Aucune alerte.')
    expect(texte(wrapper, 'output')).toBe('Chargement de vos alertes…')
  })
})

describe('AlertesView : échec de lecture', () => {
  test.each(['/alertes', `/alertes/${ALERTE_ID}`])('l’échec de lecture de %s est annoncé comme une alerte (RGAA)', async (adresse) => {
    simulerApi({
      'GET /api/v1/alertes': erreurApi(503, 'Base indisponible.'),
      [`GET /api/v1/alertes/${ALERTE_ID}`]: erreurApi(503, 'Base indisponible.'),
    })
    const { wrapper } = await monter(adresse)

    expect(texte(wrapper, '[role="alert"]')).toBe('Base indisponible.')
    expect(wrapper.text()).not.toContain('Chargement')
  })
})

describe('AlertesView : échec sans message', () => {
  test.each(['/alertes', `/alertes/${ALERTE_ID}`])('le chargement de %s s’achève sur une erreur générique', async (adresse) => {
    simulerApi({ 'GET /api/v1/alertes': erreurApi(503, ''), [`GET /api/v1/alertes/${ALERTE_ID}`]: erreurApi(503, '') })
    const { wrapper } = await monter(adresse)

    expect(wrapper.text()).not.toContain('Chargement')
    expect(texte(wrapper, '[role="alert"]')).toBe('Erreur inattendue.')
  })
})
