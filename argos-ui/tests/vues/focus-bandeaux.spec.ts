// Bandeaux du cadre de l'application, session ouverte : où va le focus quand l'élément qui le portait est retiré (RGAA).
// Les bandeaux du poste sont publiés par le suivi réel des alertes, sur horloge simulée.
// Premier import : le pont desktop doit exister avant le chargement des modules de l'IHM.
import './pont-desktop-factice'
import type { VueWrapper } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, test, vi as simulation } from 'vitest'
import type { Router } from 'vue-router'
import { INTERVALLE_MS } from '../../src/contenu/alertes-poste'
import {
  appelerEtRetenir, LECTURES, ouvrirApplication, placerLeFocus, repartirDeconnecte, simulerInstance, verifierFocusSurTitre,
} from './application'
import { attendre, cliquer, erreurApi, retenirReponse, type ReponseSimulee } from './support'

const ALERTE = {
  id: 'eeeeeeee-eeee-4eee-8eee-eeeeeeeeeeee',
  nature: 'IMMEDIATE',
  canal: 'DESKTOP',
  etat: 'EN_ATTENTE',
  titre: 'Avis',
  gravite: 'CRITICAL',
  creeLe: '2026-11-16T08:00:00Z',
}
const AUCUNE_ALERTE: ReponseSimulee = { corps: [] }
const UNE_ALERTE: ReponseSimulee = { corps: [ALERTE] }
const ALERTE_SUIVANTE = { ...ALERTE, id: 'ffffffff-ffff-4fff-8fff-ffffffffffff' }
const SERVEUR_INJOIGNABLE = erreurApi(503, 'Indisponible.')
const LECTURE_REFUSEE = erreurApi(403, 'Rôle insuffisant.')

const FERMER = 'main [role="alert"] button'
const BANDEAU_POSTE = 'main > output'
const VOIR_LES_ALERTES = `${BANDEAU_POSTE} a`

beforeEach(async () => {
  await repartirDeconnecte()
  simulation.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] })
})

afterEach(() => {
  simulation.useRealTimers()
  window.localStorage.clear()
})

/** Lectures du suivi des alertes dues dans l'intervalle ordinaire, avec la réponse donnée. */
async function lireLesAlertes(reponse: ReponseSimulee): Promise<void> {
  const remises = [ALERTE, ALERTE_SUIVANTE].map((alerte) => [`POST /api/v1/alertes/${alerte.id}/remise`, { corps: alerte }])
  simulerInstance({ ...LECTURES, 'GET /api/v1/alertes': reponse, ...Object.fromEntries(remises) })
  await simulation.advanceTimersByTimeAsync(INTERVALLE_MS)
  await attendre()
}

/** « À propos » ouverte, puis une coupure et son retour : le bandeau propose « Voir les alertes ». */
async function ouvrirSurRetourDeCoupure(): Promise<{ wrapper: VueWrapper; router: Router }> {
  const application = await ouvrirApplication('/a-propos')
  await lireLesAlertes(SERVEUR_INJOIGNABLE)
  await lireLesAlertes(UNE_ALERTE)
  expect(application.wrapper.get(VOIR_LES_ALERTES).text()).toBe('Voir les alertes')
  return application
}

function verifierFocusSurBandeau(wrapper: VueWrapper, message: string): void {
  const bandeau = wrapper.get(BANDEAU_POSTE)
  expect(bandeau.text()).toContain(message)
  expect(document.activeElement).toBe(bandeau.element)
  // Un vrai navigateur ne focalise un paragraphe que s'il porte un `tabindex`, et ne le nomme que par `aria-labelledby`.
  expect(bandeau.attributes('tabindex')).toBe('-1')
  expect(bandeau.attributes('aria-labelledby')).toBe(bandeau.attributes('id'))
}

describe('bandeau de refus 403', () => {
  test('ACC-09 : « Fermer » retire le bandeau et mène le focus au titre de la vue', async () => {
    const { wrapper } = await ouvrirApplication('/a-propos')
    await appelerEtRetenir(erreurApi(403, 'Rôle insuffisant.'))()
    placerLeFocus(wrapper, FERMER)

    await cliquer(wrapper, FERMER)

    expect(wrapper.find(FERMER).exists()).toBe(false)
    verifierFocusSurTitre(wrapper, 'ARGOS en bref')
  })

  test('ACC-09 : tant que le titre de la vue attend ses données, « Fermer » mène le focus à la zone de contenu', async () => {
    const { wrapper, router } = await ouvrirApplication('/a-propos')
    simulerInstance({ ...LECTURES, [`GET /api/v1/alertes/${ALERTE.id}`]: { corps: ALERTE } })
    const livrer = retenirReponse(`/api/v1/alertes/${ALERTE.id}`)
    await router.push(`/alertes/${ALERTE.id}`)
    await attendre()
    expect(wrapper.find('main h1').exists()).toBe(false)
    await appelerEtRetenir(erreurApi(403, 'Rôle insuffisant.'))()
    placerLeFocus(wrapper, FERMER)

    await cliquer(wrapper, FERMER)

    const contenu = wrapper.get('main').element
    expect(document.activeElement).toBe(contenu)
    expect(wrapper.get('main').attributes('tabindex')).toBe('-1')
    // La zone de contenu n'est focalisable que tant qu'elle garde ce focus.
    await livrer()
    ;(document.activeElement as HTMLElement).blur()
    expect(contenu.hasAttribute('tabindex')).toBe(false)
  })
})

describe('bandeau du poste remplacé', () => {
  test.each([
    { lecture: SERVEUR_INJOIGNABLE, cas: 'serveur injoignable', message: 'Hors ligne' },
    { lecture: LECTURE_REFUSEE, cas: 'lecture refusée', message: 'Connexion requise' },
  ])('NOT-06 : $cas, le focus de « Voir les alertes » passe au bandeau « $message »', async ({ lecture, message }) => {
    const { wrapper } = await ouvrirSurRetourDeCoupure()
    placerLeFocus(wrapper, VOIR_LES_ALERTES)

    await lireLesAlertes(lecture)

    expect(wrapper.find(VOIR_LES_ALERTES).exists()).toBe(false)
    verifierFocusSurBandeau(wrapper, message)
  })

  test.each([
    { lecture: LECTURE_REFUSEE, message: 'Connexion requise' },
    { lecture: { corps: [ALERTE_SUIVANTE] }, message: 'Connexion rétablie' },
  ])('NOT-06 : le focus du bandeau « Hors ligne » passe au bandeau « $message » qui le remplace', async ({ lecture, message }) => {
    const { wrapper } = await ouvrirSurRetourDeCoupure()
    placerLeFocus(wrapper, VOIR_LES_ALERTES)
    await lireLesAlertes(SERVEUR_INJOIGNABLE)

    await lireLesAlertes(lecture)

    verifierFocusSurBandeau(wrapper, message)
  })

  test('NOT-06 : à la reconnexion sans nouvelle alerte, le focus du bandeau retiré passe au titre de la vue', async () => {
    const { wrapper } = await ouvrirSurRetourDeCoupure()
    placerLeFocus(wrapper, VOIR_LES_ALERTES)
    await lireLesAlertes(SERVEUR_INJOIGNABLE)

    await lireLesAlertes(AUCUNE_ALERTE)

    expect(wrapper.find(BANDEAU_POSTE).exists()).toBe(false)
    verifierFocusSurTitre(wrapper, 'ARGOS en bref')
  })
})

describe('focus que le bandeau du poste ne déplace pas', () => {
  test('NOT-06 : un focus placé hors du bandeau ne bouge pas', async () => {
    const { wrapper } = await ouvrirSurRetourDeCoupure()
    const commande = placerLeFocus(wrapper, '[data-action="reessayer"]')

    await lireLesAlertes(SERVEUR_INJOIGNABLE)

    expect(document.activeElement).toBe(commande)
  })
})

describe('fin de session, bandeau du poste qui a le focus', () => {
  test('ACC-08-S4 : la déconnexion mène le focus au titre de la connexion, non au titre de la vue', async () => {
    const { wrapper } = await ouvrirSurRetourDeCoupure()
    placerLeFocus(wrapper, VOIR_LES_ALERTES)

    await cliquer(wrapper, '.session button')

    verifierFocusSurTitre(wrapper, 'Connexion')
  })

  test('ACC-09-S3 : une lecture refusée (401) mène le focus à « Se connecter » sur une vue publique', async () => {
    const { wrapper } = await ouvrirSurRetourDeCoupure()
    placerLeFocus(wrapper, VOIR_LES_ALERTES)

    await lireLesAlertes(erreurApi(401, 'Jeton refusé.'))

    expect(document.activeElement).toBe(wrapper.get('.session a').element)
  })

  test('ACC-09-S4 : une lecture refusée « aucun compte » mène le focus au titre de l’écran de refus', async () => {
    const { wrapper } = await ouvrirSurRetourDeCoupure()
    placerLeFocus(wrapper, VOIR_LES_ALERTES)

    await lireLesAlertes(erreurApi(403, 'Sur invitation.', 'INSCRIPTION_SUR_INVITATION'))

    verifierFocusSurTitre(wrapper, 'Accès refusé : aucun compte ARGOS')
  })
})

describe('« Voir les alertes »', () => {
  const MODIFICATEURS = ['ctrlKey', 'shiftKey', 'metaKey']

  test.each(MODIFICATEURS)('NOT-06 : un clic avec %s ne navigue pas, le bandeau et le focus restent', async (modificateur) => {
    const { wrapper, router } = await ouvrirSurRetourDeCoupure()
    const lien = placerLeFocus(wrapper, VOIR_LES_ALERTES)

    await wrapper.get(VOIR_LES_ALERTES).trigger('click', { [modificateur]: true })
    await attendre()

    expect(router.currentRoute.value.fullPath).toBe('/a-propos')
    expect(document.activeElement).toBe(lien)
  })

  test('NOT-06 : le lien ouvre les alertes du poste, retire son bandeau et mène le focus au titre', async () => {
    const { wrapper, router } = await ouvrirSurRetourDeCoupure()
    placerLeFocus(wrapper, VOIR_LES_ALERTES)

    await cliquer(wrapper, VOIR_LES_ALERTES)

    expect(router.currentRoute.value.fullPath).toBe('/alertes')
    expect(wrapper.find(BANDEAU_POSTE).exists()).toBe(false)
    verifierFocusSurTitre(wrapper, 'Alertes du poste')
  })

  test('NOT-06 : depuis le détail d’une alerte, le lien ouvre la liste et mène le focus à son titre', async () => {
    const { wrapper, router } = await ouvrirSurRetourDeCoupure()
    simulerInstance({ ...LECTURES, [`GET /api/v1/alertes/${ALERTE.id}`]: { corps: ALERTE } })
    await router.push(`/alertes/${ALERTE.id}`)
    await attendre()
    placerLeFocus(wrapper, VOIR_LES_ALERTES)

    await cliquer(wrapper, VOIR_LES_ALERTES)

    expect(router.currentRoute.value.fullPath).toBe('/alertes')
    verifierFocusSurTitre(wrapper, 'Alertes du poste')
  })
})
