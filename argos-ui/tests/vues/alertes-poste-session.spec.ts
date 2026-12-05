// Alertes du poste et session (NOT-01, NOT-03, NOT-06) dans le client desktop : compteur et bandeaux suivent la
// session ouverte, la mémoire locale est propre à chaque compte.
// Premier import : le pont desktop doit exister avant le chargement des modules de l'IHM.
import './pont-desktop-factice'
import { mount, type VueWrapper } from '@vue/test-utils'
import { afterEach, describe, expect, test, vi as simulation } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'
import App from '../../src/App.vue'
import { arreterSuiviPoste } from '../../src/contenu/suivi-poste'
import { ROUTES_IHM } from '../../src/router'
import { etatSession } from '../../src/session/session'
import { appelsVers, attendre, erreurApi, simulerApi, type TableApi } from './support'

function compte(id: string) {
  return { id, nomAffiche: null, email: null, adminPlateforme: false, creeLe: '2026-01-01T00:00:00Z' }
}

const COMPTE_A = compte('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa')
const COMPTE_B = compte('bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb')
const ALERTE = {
  id: 'cccccccc-cccc-4ccc-8ccc-cccccccccccc',
  nature: 'IMMEDIATE',
  canal: 'DESKTOP',
  etat: 'EN_ATTENTE',
  titre: 'Avis',
  gravite: 'CRITICAL',
  creeLe: '2026-11-16T08:00:00Z',
}

function alertes(lues: unknown[]): TableApi {
  return { 'GET /api/v1/alertes': { corps: lues }, [`POST /api/v1/alertes/${ALERTE.id}/remise`]: { corps: ALERTE } }
}

async function ouvrirSession(compteConnecte: ReturnType<typeof compte> | null): Promise<void> {
  etatSession.etat = 'CONNECTE'
  etatSession.compte = compteConnecte
  etatSession.compteVerifie = true
  await attendre()
}

async function fermerSession(): Promise<void> {
  etatSession.etat = 'ANONYME'
  etatSession.compte = null
  etatSession.compteVerifie = false
  await attendre()
}

let application: VueWrapper | undefined

async function monterApplication(): Promise<VueWrapper> {
  const router = createRouter({ history: createMemoryHistory(), routes: [...ROUTES_IHM] })
  await router.push('/a-propos')
  application = mount(App, { global: { plugins: [router], stubs: { RouterView: true } } })
  await attendre()
  return application
}

const menuAlertes = (wrapper: VueWrapper): string => wrapper.get('nav a[href="/alertes"]').text()

afterEach(async () => {
  // Démontée d'abord : une application restée active suivrait la session des tests suivants.
  application?.unmount()
  await fermerSession()
  arreterSuiviPoste()
  window.localStorage.clear()
})

describe('alertes du poste à la fin de session', () => {
  test('NOT-03 : le compteur de la navigation et de la zone de notification revient à zéro', async () => {
    const compteur = simulation.spyOn(window.argosDesktop!, 'setAlertCount')
    simulerApi(alertes([ALERTE]))
    const wrapper = await monterApplication()
    await ouvrirSession(COMPTE_A)
    expect(menuAlertes(wrapper)).toBe('Alertes (1)')

    await fermerSession()

    expect(menuAlertes(wrapper)).toBe('Alertes')
    expect(compteur).toHaveBeenLastCalledWith(0)
  })

  test('NOT-06 : le bandeau « Hors ligne » disparaît', async () => {
    simulerApi({ 'GET /api/v1/alertes': erreurApi(503, 'Indisponible.') })
    const wrapper = await monterApplication()
    await ouvrirSession(COMPTE_A)
    expect(wrapper.text()).toContain('Hors ligne : serveur ARGOS injoignable')

    await fermerSession()

    expect(wrapper.text()).not.toContain('Hors ligne')
  })
})

describe('alertes du poste par compte', () => {
  test('NOT-03 : les alertes ouvertes d’un compte ne sont pas comptées pour un autre', async () => {
    simulerApi(alertes([ALERTE]))
    const wrapper = await monterApplication()
    await ouvrirSession(COMPTE_A)
    await fermerSession()

    simulerApi(alertes([]))
    await ouvrirSession(COMPTE_B)
    expect(menuAlertes(wrapper)).toBe('Alertes')

    await fermerSession()
    await ouvrirSession(COMPTE_A)
    expect(menuAlertes(wrapper)).toBe('Alertes (1)')
  })

  test('NOT-01 : aucune lecture avant que le compte de la session soit connu', async () => {
    const appels = simulerApi(alertes([ALERTE]))
    await monterApplication()
    etatSession.etat = 'CONNECTE'
    await attendre()
    expect(appelsVers(appels, 'GET', '/api/v1/alertes')).toHaveLength(0)

    await ouvrirSession(COMPTE_A)

    expect(appelsVers(appels, 'GET', '/api/v1/alertes')).toHaveLength(1)
    expect(window.localStorage.getItem(`argos.alertes-ouvertes.${COMPTE_A.id}`)).toBe(JSON.stringify([ALERTE.id]))
  })

  test('NOT-01 : compte illisible, les alertes sont suivies sans être mémorisées sur le poste', async () => {
    simulerApi(alertes([ALERTE]))
    const wrapper = await monterApplication()

    await ouvrirSession(null)

    expect(menuAlertes(wrapper)).toBe('Alertes (1)')
    expect(window.localStorage).toHaveLength(0)
  })
})

const memoriser = (nom: string, ids: string[] = [ALERTE.id]): void => window.localStorage.setItem(nom, JSON.stringify(ids))

describe('reprise des mémoires gardées sans compte', () => {
  test('NOT-03 : les alertes ouvertes reviennent au premier compte connecté, et à lui seul', async () => {
    memoriser('argos.alertes-ouvertes')
    simulerApi(alertes([]))
    const wrapper = await monterApplication()

    await ouvrirSession(COMPTE_A)
    expect(menuAlertes(wrapper)).toBe('Alertes (1)')
    expect(window.localStorage.getItem('argos.alertes-ouvertes')).toBeNull()

    await fermerSession()
    await ouvrirSession(COMPTE_B)
    expect(menuAlertes(wrapper)).toBe('Alertes')
  })

  test('NOT-06 : une alerte déjà traitée n’est pas notifiée de nouveau', async () => {
    memoriser('argos.alertes-traitees')
    const notification = simulation.spyOn(window.argosDesktop!, 'notifyAlert')
    const appels = simulerApi(alertes([ALERTE]))
    await monterApplication()

    await ouvrirSession(COMPTE_A)

    // L'alerte est bien lue et remise : seule sa notification est évitée.
    expect(appelsVers(appels, 'POST', `/api/v1/alertes/${ALERTE.id}/remise`)).toHaveLength(1)
    expect(notification).not.toHaveBeenCalled()
    expect(window.localStorage.getItem('argos.alertes-traitees')).toBeNull()
  })
})

describe('mémoires gardées sans compte que la session ne reprend pas', () => {
  test('NOT-03 : un compte illisible les laisse au compte connu suivant', async () => {
    memoriser('argos.alertes-ouvertes')
    simulerApi(alertes([]))
    const wrapper = await monterApplication()
    await ouvrirSession(null)
    expect(menuAlertes(wrapper)).toBe('Alertes')

    await fermerSession()
    await ouvrirSession(COMPTE_A)

    expect(menuAlertes(wrapper)).toBe('Alertes (1)')
  })

  test('NOT-03 : un compte qui a déjà sa liste la garde, et la liste sans compte est effacée', async () => {
    memoriser(`argos.alertes-ouvertes.${COMPTE_A.id}`)
    memoriser('argos.alertes-ouvertes', ['dddddddd-dddd-4ddd-8ddd-dddddddddddd', 'eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee'])
    simulerApi(alertes([]))
    const wrapper = await monterApplication()

    await ouvrirSession(COMPTE_A)

    expect(menuAlertes(wrapper)).toBe('Alertes (1)')
    expect(window.localStorage.getItem('argos.alertes-ouvertes')).toBeNull()
  })
})
