// Thème d'affichage (AFF-12) : le système est suivi sans session et en mode « Système », le thème du compte s'applique
// à l'ouverture de la session, un choix s'applique sans rechargement et est transmis au desktop, la fin de session
// revient au système.
// Premier import : le pont desktop doit exister avant le chargement des modules de l'IHM.
import './pont-desktop-factice'
import { afterEach, beforeEach, describe, expect, test, vi as simulation } from 'vitest'
import { etatSession } from '../../src/session/session'
import {
  appliquerTheme,
  choisirEtAppliquerTheme,
  estChoixTheme,
  etatTheme,
  installerTheme,
  themeApplique,
} from '../../src/theme'
import { appelsVers, attendre, erreurApi, retenirReponse, simulerApi, type AppelApi, type ReponseSimulee } from './support'

const COMPTE = {
  id: 'aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa',
  nomAffiche: null,
  email: null,
  adminPlateforme: false,
  creeLe: '2026-01-01T00:00:00Z',
}

/** Requête média du système, réglable par le test. */
function systemeFactice(sombre: boolean) {
  const ecouteurs = new Set<() => void>()
  const requete = {
    matches: sombre,
    addEventListener: (_type: string, ecouteur: () => void) => ecouteurs.add(ecouteur),
    removeEventListener: (_type: string, ecouteur: () => void) => ecouteurs.delete(ecouteur),
  }
  simulation.stubGlobal('matchMedia', () => requete)
  return {
    basculer(sombreDesormais: boolean): void {
      requete.matches = sombreDesormais
      for (const ecouteur of ecouteurs) ecouteur()
    },
    ecouteurs,
  }
}

const themeRacine = (): string | undefined => document.documentElement.dataset.theme

function ouvrirSession(): void {
  etatSession.etat = 'CONNECTE'
  etatSession.compte = COMPTE
  etatSession.compteVerifie = true
}

function fermerSession(): void {
  etatSession.etat = 'ANONYME'
  etatSession.compte = null
  etatSession.compteVerifie = false
}

/** Réponse du serveur qui rend le thème reçu. */
function rendreThemeRecu(appel: AppelApi): ReponseSimulee {
  const { theme } = appel.corps as { theme: string }
  return { corps: { theme } }
}

let arreter: (() => void) | undefined
let transmis: ReturnType<typeof simulation.fn>

beforeEach(() => {
  transmis = simulation.fn(() => Promise.resolve(true))
  ;(window.argosDesktop as unknown as { setTheme: unknown }).setTheme = transmis
})

afterEach(async () => {
  arreter?.()
  arreter = undefined
  fermerSession()
  await attendre()
  appliquerTheme('SYSTEME', false)
})

describe('thème appliqué : choix et système', () => {
  test('choix et système', () => {
    expect(themeApplique('SYSTEME', true)).toBe('sombre')
    expect(themeApplique('SYSTEME', false)).toBe('clair')
    expect(themeApplique('SOMBRE', false)).toBe('sombre')
    expect(themeApplique('CLAIR', true)).toBe('clair')
    expect(estChoixTheme('SOMBRE')).toBe(true)
    expect(estChoixTheme('sombre')).toBe(false)
    expect(estChoixTheme(undefined)).toBe(false)
  })

  test('AFF-12-S2 : sans session, l’IHM suit le système, puis son changement sans rechargement', async () => {
    const systeme = systemeFactice(true)
    simulerApi({})
    arreter = installerTheme()
    expect(themeRacine()).toBe('sombre')

    systeme.basculer(false)
    expect(themeRacine()).toBe('clair')
    expect(etatTheme.applique).toBe('clair')

    arreter()
    arreter = undefined
    expect(systeme.ecouteurs.size).toBe(0)
  })
})

describe('thème appliqué : compte de la session', () => {
  test('AFF-12-S1 : le thème du compte s’applique à l’ouverture de la session et revient au système à sa fin', async () => {
    const systeme = systemeFactice(false)
    simulerApi({ 'GET /api/v1/preferences': { corps: { theme: 'SOMBRE', themeChoisi: 'SOMBRE' } } })
    arreter = installerTheme()
    expect(themeRacine()).toBe('clair')

    ouvrirSession()
    await attendre()

    expect(themeRacine()).toBe('sombre')
    expect(etatTheme.choix).toBe('SOMBRE')
    expect(transmis).toHaveBeenLastCalledWith('SOMBRE')
    systeme.basculer(false)
    expect(themeRacine()).toBe('sombre')

    transmis.mockClear()
    fermerSession()
    await attendre()
    expect(themeRacine()).toBe('clair')
    expect(etatTheme.choix).toBe('SYSTEME')
    expect(transmis).not.toHaveBeenCalled()
  })

  test('préférences illisibles ou sans thème : le système reste appliqué', async () => {
    systemeFactice(true)
    simulerApi({ 'GET /api/v1/preferences': erreurApi(503, 'Indisponible') })
    arreter = installerTheme()
    ouvrirSession()
    await attendre()
    expect(etatTheme.choix).toBe('SYSTEME')
    expect(themeRacine()).toBe('sombre')
  })
})

describe('thème appliqué : choix de l’utilisateur', () => {
  test('AFF-12-S1 : un choix est enregistré sur le compte puis appliqué sans rechargement', async () => {
    systemeFactice(false)
    const appels = simulerApi({ 'PUT /api/v1/preferences/theme': { corps: { theme: 'SOMBRE', themeChoisi: 'SOMBRE' } } })
    arreter = installerTheme()

    await choisirEtAppliquerTheme('SOMBRE')

    expect(appelsVers(appels, 'PUT', '/api/v1/preferences/theme').map((appel) => appel.corps)).toEqual([{ theme: 'SOMBRE' }])
    expect(themeRacine()).toBe('sombre')
    expect(transmis).toHaveBeenLastCalledWith('SOMBRE')
  })

  test('AFF-12-S5 : un refus du serveur laisse le thème courant', async () => {
    systemeFactice(false)
    simulerApi({ 'PUT /api/v1/preferences/theme': erreurApi(400, 'Le thème doit valoir SYSTEME, CLAIR ou SOMBRE.', 'DONNEE_INVALIDE') })
    arreter = installerTheme()

    await expect(choisirEtAppliquerTheme('SOMBRE')).rejects.toThrow()
    expect(themeRacine()).toBe('clair')
    expect(transmis).not.toHaveBeenCalled()
  })
})

describe('thème appliqué : réponses du serveur en retard', () => {
  test('AFF-12-S1 : la lecture du compte arrivée après un choix ne l’écrase pas', async () => {
    systemeFactice(false)
    simulerApi({
      'GET /api/v1/preferences': { corps: { theme: 'SOMBRE', themeChoisi: 'SOMBRE' } },
      'PUT /api/v1/preferences/theme': { corps: { theme: 'CLAIR', themeChoisi: 'CLAIR' } },
    })
    const liberer = retenirReponse('/api/v1/preferences')
    arreter = installerTheme()
    ouvrirSession()
    await attendre()

    await choisirEtAppliquerTheme('CLAIR')
    await liberer()

    expect(etatTheme.choix).toBe('CLAIR')
    expect(themeRacine()).toBe('clair')
    expect(transmis).toHaveBeenLastCalledWith('CLAIR')
  })

  test('AFF-12-S1 : deux choix rapprochés, le dernier geste l’emporte sur la dernière réponse', async () => {
    systemeFactice(false)
    simulerApi({ 'PUT /api/v1/preferences/theme': rendreThemeRecu })
    const liberer = retenirReponse('/api/v1/preferences/theme')
    arreter = installerTheme()

    const premier = choisirEtAppliquerTheme('SOMBRE')
    await choisirEtAppliquerTheme('CLAIR')
    await liberer()
    await premier

    expect(etatTheme.choix).toBe('CLAIR')
    expect(themeRacine()).toBe('clair')
  })
})
