// Sortie de l'état connecté (ACC-08-S4, ACC-09-S3) : l'application entière, avec son `RouterView` et la garde de
// `installerSession`, à travers `session.ts` et un fournisseur simulé.
// Premier import : le pont desktop doit exister avant le chargement des modules de l'IHM.
import './pont-desktop-factice'
import type { VueWrapper } from '@vue/test-utils'
import { beforeEach, describe, expect, test } from 'vitest'
import type { Router } from 'vue-router'
import { fetchMoi } from '../../src/api/client'
import { etatSession, seConnecter } from '../../src/session/session'
import { LECTURES, monterApplication, repartirDeconnecte, simulerInstance, verifierFocusSurTitre } from './application'
import { EMETTEUR } from './fournisseur-factice'
import { attendre, cliquer, erreurApi } from './support'

/** Application montée, session ouverte sur la vue demandée. */
async function ouvrirApplication(vue: string): Promise<{ wrapper: VueWrapper; router: Router }> {
  const { wrapper, router } = await monterApplication('/a-propos')
  const destination = await seConnecter(vue)
  await router.replace(destination ?? '/a-propos')
  await attendre()
  return { wrapper, router }
}

const seDeconnecterParLeBouton = (wrapper: VueWrapper): Promise<void> => cliquer(wrapper, '.session button')

const verifierFocusSurTitreConnexion = (wrapper: VueWrapper): void => verifierFocusSurTitre(wrapper, 'Connexion')

function verifierTitreSansFocus(wrapper: VueWrapper): void {
  expect(document.activeElement).not.toBe(wrapper.get('main h1').element)
}

/**
 * Le titre porte l'état « session expirée » en description : l'annonce du focus le dit. Aucun élément désigné n'est un
 * `output`, dont le nom se calcule depuis ses étiquettes et non depuis son texte (HTML-AAM).
 */
function verifierExpirationDecriteParLeTitre(wrapper: VueWrapper): void {
  const identifiants = wrapper.get('main h1').attributes('aria-describedby')?.split(' ') ?? []
  const designes = identifiants.map((identifiant) => wrapper.get(`#${identifiant}`))
  expect(designes.map((element) => element.element.tagName)).not.toContain('OUTPUT')
  const description = designes.map((element) => element.text()).join(' ')
  expect(description).toContain('Session expirée')
  expect(description).toContain('Votre session a expiré.')
}

/** Réponse 401 reçue alors que la vue est affichée. */
async function expirerLaSession(): Promise<void> {
  simulerInstance({ ...LECTURES, 'GET /api/v1/moi': erreurApi(401, 'Jeton refusé.') })
  await expect(fetchMoi()).rejects.toThrow('Jeton refusé.')
  await attendre()
}

let finDeSession: Awaited<ReturnType<typeof repartirDeconnecte>>

beforeEach(async () => {
  finDeSession = await repartirDeconnecte()
})

describe('déconnexion', () => {
  test('ACC-08-S4 : depuis « Ma veille », l’écran de connexion remplace la veille du compte', async () => {
    const { wrapper, router } = await ouvrirApplication('/veille')
    expect(wrapper.text()).toContain('Avis suivi par Alice')

    await seDeconnecterParLeBouton(wrapper)

    expect(router.currentRoute.value.name).toBe('connexion')
    expect(wrapper.get('main h1').text()).toBe('Connexion')
    expect(wrapper.text()).not.toContain('Avis suivi par Alice')
    expect(finDeSession).toHaveBeenCalledExactlyOnceWith(expect.stringContaining(`${EMETTEUR}/logout`), '_blank', 'noopener')
  })

  test.each(['/recherche', '/a-propos'])('depuis %s, la connexion ne retient aucune vue du compte déconnecté', async (vue) => {
    const { wrapper, router } = await ouvrirApplication(vue)

    await seDeconnecterParLeBouton(wrapper)

    expect(router.currentRoute.value.name).toBe('connexion')
    expect(router.currentRoute.value.query).toEqual({})
  })

  test('le retour arrière ne ramène pas à la vue quittée', async () => {
    const { wrapper, router } = await ouvrirApplication('/recherche')
    await seDeconnecterParLeBouton(wrapper)

    router.back()
    await attendre()

    expect(router.currentRoute.value.fullPath).toBe('/connexion')
  })

  test('ACC-09-S4 : depuis l’écran « aucun compte », la déconnexion ouvre la connexion', async () => {
    simulerInstance({ ...LECTURES, 'GET /api/v1/moi': erreurApi(403, 'Sur invitation.', 'INSCRIPTION_SUR_INVITATION') })
    const { wrapper, router } = await ouvrirApplication('/veille')
    expect(router.currentRoute.value.name).toBe('compte-non-cree')

    await cliquer(wrapper, 'main button')

    expect(router.currentRoute.value.name).toBe('connexion')
  })
})

describe('focus après la déconnexion', () => {
  // « /connexion » : l'écran de connexion est déjà affiché, la vue n'est pas recréée.
  test.each(['/veille', '/a-propos', '/connexion'])('ACC-08-S4 : depuis %s, le titre de la connexion reçoit le focus', async (vue) => {
    const { wrapper } = await ouvrirApplication(vue)

    await seDeconnecterParLeBouton(wrapper)

    verifierFocusSurTitreConnexion(wrapper)
  })

  test('ACC-08-S4 : le bouton de l’écran « aucun compte » mène aussi le focus au titre de la connexion', async () => {
    simulerInstance({ ...LECTURES, 'GET /api/v1/moi': erreurApi(403, 'Sur invitation.', 'INSCRIPTION_SUR_INVITATION') })
    const { wrapper } = await ouvrirApplication('/veille')

    await cliquer(wrapper, 'main button')

    verifierFocusSurTitreConnexion(wrapper)
  })

  test('une arrivée sur la connexion sans déconnexion ne déplace pas le focus', async () => {
    const { wrapper, router } = await monterApplication('/recherche')

    expect(router.currentRoute.value.name).toBe('connexion')
    verifierTitreSansFocus(wrapper)
    expect(wrapper.get('main h1').attributes('aria-describedby')).toBeUndefined()
  })

  test('une visite ultérieure de la connexion ne déplace pas le focus', async () => {
    const { wrapper, router } = await ouvrirApplication('/veille')
    await seDeconnecterParLeBouton(wrapper)
    await router.push('/a-propos')

    await router.push('/connexion')
    await attendre()

    verifierTitreSansFocus(wrapper)
  })
})

describe('session expirée', () => {
  test('ACC-09-S3 : un 401 sur « Ma veille » ouvre la connexion avec la vue en retour', async () => {
    simulerInstance({ ...LECTURES, 'GET /api/v1/me/veille': erreurApi(401, 'Jeton refusé.') })

    const { wrapper, router } = await ouvrirApplication('/veille')

    expect(router.currentRoute.value.name).toBe('connexion')
    expect(router.currentRoute.value.query).toEqual({ retour: '/veille' })
    expect(wrapper.text()).toContain('Session expirée')
    verifierFocusSurTitreConnexion(wrapper)
    verifierExpirationDecriteParLeTitre(wrapper)
  })

  // « /connexion » : l'écran de connexion est déjà affiché, la vue n'est pas recréée.
  test.each(['/recherche', '/connexion'])('ACC-08-S3 : expirée depuis %s, le titre de la connexion reçoit le focus', async (vue) => {
    const { wrapper } = await ouvrirApplication(vue)

    await expirerLaSession()

    verifierFocusSurTitreConnexion(wrapper)
    verifierExpirationDecriteParLeTitre(wrapper)
  })

  test('ACC-09-S3 : un 401 sur une vue publique la laisse affichée, sans déplacer le focus plus tard', async () => {
    const { wrapper, router } = await ouvrirApplication('/a-propos')

    await expirerLaSession()

    expect(etatSession.etat).toBe('EXPIREE')
    expect(router.currentRoute.value.name).toBe('a-propos')

    await router.push('/connexion')
    await attendre()

    verifierTitreSansFocus(wrapper)
  })
})
