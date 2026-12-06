// Recherche et vues enregistrées (RCH-01 à RCH-04).
import { describe, expect, test } from 'vitest'
import { appelsVers, attendre, cliquer, erreurApi, monter, retenirReponse, simulerApi, soumettre } from './support'

const VUE_ID = '33333333-3333-4333-8333-333333333333'

describe('RechercheView', () => {
  test('liste les vues enregistrées et lance une recherche', async () => {
    const appels = simulerApi({
      'GET /api/v1/vues': { corps: [{ id: VUE_ID, nom: 'Java critique', criteres: null, creeLe: '2026-11-01T00:00:00Z' }] },
      'GET /api/v1/recherche': { corps: { elements: [], page: 0, taille: 20, total: 0, message: null } },
    })
    const { wrapper } = await monter('/recherche')
    expect(wrapper.get(`a[href="/recherche/vues/${VUE_ID}"]`).text()).toBe('Java critique')
    await wrapper.get('#recherche-texte').setValue('log4j')
    await wrapper.get('form[role="search"]').trigger('submit')
    await attendre()
    const recherches = appelsVers(appels, 'GET', '/api/v1/recherche')
    expect(recherches).toHaveLength(1)
    expect(recherches[0].chemin).toContain('log4j')
  })

  test('un résultat dont la gravité est un vecteur CVSS seul ne l’affiche pas brut', async () => {
    const element = {
      type: 'AVIS_SECURITE', id: VUE_ID, source: 'OSV', identifiant: 'CVE-2026-0001', titre: 'Avis', extrait: null,
      gravite: 'CVSS_V3:CVSS:3.1/AV:N/AC:L', date: null, lien: null, pertinence: 1, projets: [],
    }
    simulerApi({
      'GET /api/v1/vues': { corps: [] },
      'GET /api/v1/recherche': { corps: { elements: [element], page: 0, taille: 20, total: 1, message: null } },
    })
    const { wrapper } = await monter('/recherche')
    await wrapper.get('#recherche-texte').setValue('avis')
    await wrapper.get('form[role="search"]').trigger('submit')
    await attendre()
    expect(wrapper.get('.resultat').text()).toContain('gravité non graduée (vecteur CVSS seul)')
    expect(wrapper.get('.resultat').text()).not.toContain('AV:N')
  })

  test('affiche l’échec de la lecture des vues', async () => {
    simulerApi({ 'GET /api/v1/vues': erreurApi(500, 'Vues illisibles.') })
    const { wrapper } = await monter('/recherche')
    expect(wrapper.findAll('[role="alert"]').some((alerte) => alerte.text().length > 0)).toBe(true)
  })
})

const VUE = { id: VUE_ID, nom: 'Suivi', criteres: null, creeLe: '2026-11-01T00:00:00Z' }

describe('RechercheView : vue quittée avant l’issue d’une action', () => {
  test.each(['la création', 'la relecture des vues'])('quittée pendant %s, la vue enregistrée n’y ramène pas', async (etape) => {
    let liberer: () => Promise<void> = async () => {}
    const appels = simulerApi({
      'GET /api/v1/vues': { corps: [] },
      'POST /api/v1/vues': () => {
        // Posée à la réception de la création : l'appel suivant est la relecture.
        if (etape === 'la relecture des vues') liberer = retenirReponse('/api/v1/vues')
        return { statut: 201, corps: VUE }
      },
    })
    const { wrapper, router } = await monter('/recherche')
    if (etape === 'la création') liberer = retenirReponse('/api/v1/vues')
    await wrapper.get('#vue-nom').setValue('Suivi')
    await soumettre(wrapper, 'form.enregistrement')
    await router.push('/a-propos')
    await attendre()

    await liberer()

    expect(router.currentRoute.value.fullPath).toBe('/a-propos')
    // Une relecture partie avant de quitter la vue compte ; aucune ne part ensuite.
    expect(appelsVers(appels, 'GET', '/api/v1/vues')).toHaveLength(etape === 'la création' ? 1 : 2)
  })
})

describe('RechercheView : autre adresse ouverte pendant un enregistrement', () => {
  test('la vue enregistrée ne la remplace pas', async () => {
    const autre = `/recherche/vues/${VUE_ID}`
    simulerApi({
      'GET /api/v1/vues': { corps: [] },
      'POST /api/v1/vues': { statut: 201, corps: { ...VUE, id: '44444444-4444-4444-8444-444444444444' } },
      [`GET /api/v1/vues/${VUE_ID}`]: { corps: VUE },
      [`GET /api/v1/vues/${VUE_ID}/resultats`]: { corps: { elements: [], page: 0, taille: 20, total: 0, message: null } },
    })
    const { wrapper, router } = await monter('/recherche')
    const liberer = retenirReponse('/api/v1/vues')
    await wrapper.get('#vue-nom').setValue('Suivi')
    await soumettre(wrapper, 'form.enregistrement')
    await router.push(autre)
    await attendre()

    await liberer()

    expect(router.currentRoute.value.fullPath).toBe(autre)
  })
})

describe('RechercheView : vue quittée pendant le rappel d’une vue', () => {
  test('ses résultats ne sont pas demandés', async () => {
    const appels = simulerApi({ 'GET /api/v1/vues': { corps: [] }, [`GET /api/v1/vues/${VUE_ID}`]: { corps: VUE } })
    const { router } = await monter('/a-propos')
    const liberer = retenirReponse(`/api/v1/vues/${VUE_ID}`)
    await router.push(`/recherche/vues/${VUE_ID}`)
    await attendre()
    await router.push('/a-propos')
    await attendre()

    await liberer()

    expect(appelsVers(appels, 'GET', `/api/v1/vues/${VUE_ID}/resultats`)).toHaveLength(0)
  })
})

describe('RechercheView : vue quittée avant l’issue d’une suppression', () => {
  test('une suppression aboutie ne fait pas relire les vues', async () => {
    const appels = simulerApi({ 'GET /api/v1/vues': { corps: [VUE] }, [`DELETE /api/v1/vues/${VUE_ID}`]: { statut: 204 } })
    const { wrapper, router } = await monter('/recherche')
    const liberer = retenirReponse(`/api/v1/vues/${VUE_ID}`)
    await cliquer(wrapper, 'button[aria-label="Supprimer la vue Suivi"]')
    await cliquer(wrapper, '.confirmation button')
    await router.push('/a-propos')
    await attendre()

    await liberer()

    expect(appelsVers(appels, 'GET', '/api/v1/vues')).toHaveLength(1)
  })
})
