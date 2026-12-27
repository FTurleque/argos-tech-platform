// Écrans « Espaces » et page d'un espace (ACC-20 à ACC-23, RAD-11) : invitations reçues, création, membres, invitations
// émises, rappels du radar, changement de nom et départ ; refus du serveur, confirmations et focus.
import type { VueWrapper } from '@vue/test-utils'
import { afterEach, describe, expect, test } from 'vitest'
import { compterInvitationsRecues, etatInvitations, oublierInvitations } from '../../src/contenu/invitations-recues'
import { etatSession } from '../../src/session/session'
import {
  appelsVers,
  attendre,
  cliquer,
  erreurApi,
  monter,
  retenirReponse,
  simulerApi,
  soumettre,
  texte,
  textes,
  type TableApi,
} from './support'

const ESPACE_ID = '21212121-2121-4212-8212-212121212121'
const AUTRE_ESPACE_ID = '22222222-2222-4222-8222-222222222222'
const INVITATION_ID = '23232323-2323-4232-8232-232323232323'
const MOI = '24242424-2424-4242-8242-242424242424'
const BEA = '25252525-2525-4252-8252-252525252525'
const BASE = `/api/v1/espaces/${ESPACE_ID}`
const RAPPELS = `/api/v1/radar/espaces/${ESPACE_ID}/parametres`

const COMPTE = { id: MOI, nomAffiche: 'Alice Martin', email: null, adminPlateforme: false, creeLe: '2026-01-01T00:00:00Z' }
const ATELIER = { id: ESPACE_ID, nom: 'Atelier', role: 'ADMINISTRATEUR', creeLe: '2026-01-01T00:00:00Z' }
const INVITATION = {
  id: INVITATION_ID,
  espaceId: ESPACE_ID,
  espaceNom: 'Atelier',
  email: 'bea@example.org',
  role: 'CONTRIBUTEUR',
  etat: 'EN_ATTENTE',
  invitePar: 'Alice Martin',
  creeLe: '2099-12-01T12:00:00Z',
  expireLe: '2099-12-15T12:00:00Z',
}
const MEMBRE_MOI = { compteId: MOI, nomAffiche: 'Alice Martin', role: 'ADMINISTRATEUR', depuis: '2026-01-01T12:00:00Z' }
const MEMBRE_BEA = { compteId: BEA, nomAffiche: 'Béa Durand', role: 'LECTEUR', depuis: '2026-02-01T12:00:00Z' }
const LIGNE_BEA = `[data-membre="${BEA}"]`

function pageInvitations(items: unknown[], page = 0, total = items.length) {
  return { items, page, size: 50, total }
}

const SUIVANTE = '[aria-label="Pagination des invitations reçues"] [data-page="suivante"]'

function pageDemandee(chemin: string): number {
  return Number(chemin.split('page=')[1])
}

/** Lectures de la page de l'espace, vues par un membre de ce rôle. */
function lectures(role = 'ADMINISTRATEUR'): TableApi {
  return {
    [`GET ${BASE}`]: { corps: { ...ATELIER, role } },
    [`GET ${BASE}/membres`]: { corps: [MEMBRE_MOI, MEMBRE_BEA] },
    [`GET ${BASE}/invitations`]: { corps: pageInvitations([INVITATION]) },
    [`GET ${RAPPELS}`]: { corps: { rappelsJours: [7, 30, 0] } },
    'GET /api/v1/espaces': { corps: [ATELIER] },
    'GET /api/v1/invitations': { corps: pageInvitations([]) },
  }
}

async function ouvrir(table: TableApi, partie = '') {
  etatSession.compte = COMPTE
  const appels = simulerApi(table)
  const montee = await monter(`/espaces/${ESPACE_ID}${partie && `?partie=${partie}`}`)
  return { ...montee, appels }
}

/** Demande puis confirme l'action d'une zone. */
async function confirmer(wrapper: VueWrapper, zone: string): Promise<void> {
  await cliquer(wrapper, `${zone} [data-action="DEMANDER"]`)
  await cliquer(wrapper, `${zone} [data-action="CONFIRMER"]`)
}

afterEach(() => {
  etatSession.compte = null
  oublierInvitations()
  document.body.replaceChildren()
})

describe('« Espaces » : invitations reçues', () => {
  test('ACC-23-S1 : « Rejoindre » ajoute l’espace avec son rôle, vide l’invitation et diminue le compteur du menu', async () => {
    let acceptee = false
    const appels = simulerApi({
      'GET /api/v1/invitations': () => ({ corps: pageInvitations(acceptee ? [] : [INVITATION]) }),
      'GET /api/v1/espaces': () => ({ corps: acceptee ? [{ ...ATELIER, role: 'CONTRIBUTEUR' }] : [] }),
      [`POST /api/v1/invitations/${INVITATION_ID}/acceptation`]: () => {
        acceptee = true
        return { corps: { ...ATELIER, role: 'CONTRIBUTEUR' } }
      },
    })
    const { wrapper } = await monter('/espaces')

    expect(etatInvitations.nombre).toBe(1)
    expect(wrapper.find('[data-aucun-espace]').exists()).toBe(true)
    expect(texte(wrapper, `[data-invitation="${INVITATION_ID}"]`)).toContain('Atelier')
    expect(texte(wrapper, `[data-invitation="${INVITATION_ID}"]`)).toContain('15/12/2099')

    await cliquer(wrapper, `[data-invitation="${INVITATION_ID}"] button`)

    expect(appelsVers(appels, 'POST', `/api/v1/invitations/${INVITATION_ID}/acceptation`)).toHaveLength(1)
    expect(wrapper.find('[data-liste="invitations-recues"]').exists()).toBe(false)
    expect(textes(wrapper, '[data-liste="espaces"] li')).toEqual(['AtelierContributeur'])
    expect(texte(wrapper, '[data-annonce]')).toBe('Vous avez rejoint « Atelier », comme contributeur.')
    expect(etatInvitations.nombre).toBe(0)
    // Le bouton a disparu avec l'invitation : le titre, focalisable, reçoit le focus.
    expect(document.activeElement).toBe(wrapper.get('h1').element)
    expect(wrapper.get('h1').attributes('tabindex')).toBe('-1')
  })

  test('une invitation révoquée entre-temps : le refus s’affiche et la liste est relue', async () => {
    let lecture = 0
    simulerApi({
      ...lectures(),
      'GET /api/v1/invitations': () => ({ corps: pageInvitations((lecture += 1) === 1 ? [INVITATION] : []) }),
      [`POST /api/v1/invitations/${INVITATION_ID}/acceptation`]: erreurApi(
        409,
        'L’invitation n’est plus en attente.',
        'INVITATION_INACTIVE',
      ),
    })
    const { wrapper } = await monter('/espaces')

    await cliquer(wrapper, `[data-invitation="${INVITATION_ID}"] button`)

    expect(texte(wrapper, '[data-erreur="action"]')).toBe('L’invitation n’est plus en attente.')
    expect(wrapper.find('[data-liste="invitations-recues"]').exists()).toBe(false)
  })
})

describe('« Espaces » : pages d’invitations reçues', () => {
  test('ACC-25-S2 : le menu porte le nombre total et la pagination lit la page suivante', async () => {
    const appels = simulerApi({
      ...lectures(),
      'GET /api/v1/invitations': (appel) => ({ corps: pageInvitations([INVITATION], pageDemandee(appel.chemin), 60) }),
    })
    const { wrapper } = await monter('/espaces')
    expect(etatInvitations.nombre).toBe(60)

    await cliquer(wrapper, SUIVANTE)

    expect(texte(wrapper, '[data-champ="position-invitations-recues"]')).toBe('Page 2 sur 2')

    expect(appelsVers(appels, 'GET', '/api/v1/invitations').map((appel) => appel.chemin)).toEqual([
      '/api/v1/invitations?page=0',
      '/api/v1/invitations?page=1',
    ])
  })

  test('ACC-25-S3 : la dernière invitation d’une page acceptée, la page précédente s’affiche', async () => {
    let acceptee = false
    simulerApi({
      ...lectures(),
      'GET /api/v1/invitations': (appel) => {
        const page = pageDemandee(appel.chemin)
        if (!acceptee) return { corps: pageInvitations([INVITATION], page, 51) }
        return { corps: pageInvitations(page === 0 ? [{ ...INVITATION, id: AUTRE_ESPACE_ID }] : [], page, 50) }
      },
      [`POST /api/v1/invitations/${INVITATION_ID}/acceptation`]: () => {
        acceptee = true
        return { corps: ATELIER }
      },
    })
    const { wrapper } = await monter('/espaces')
    await cliquer(wrapper, SUIVANTE)
    await cliquer(wrapper, `[data-invitation="${INVITATION_ID}"] button`)

    expect(wrapper.find(`[data-invitation="${AUTRE_ESPACE_ID}"]`).exists()).toBe(true)
    expect(etatInvitations.nombre).toBe(50)
  })

  test('la pagination disparue pendant la navigation rend le focus au titre', async () => {
    simulerApi({
      ...lectures(),
      'GET /api/v1/invitations': (appel) => ({
        corps: pageInvitations([INVITATION], pageDemandee(appel.chemin), etatInvitations.nombre === 0 ? 51 : 50),
      }),
    })
    const { wrapper } = await monter('/espaces')
    wrapper.get<HTMLButtonElement>(SUIVANTE).element.focus()
    await cliquer(wrapper, SUIVANTE)

    expect(wrapper.find(SUIVANTE).exists()).toBe(false)
    expect(document.activeElement).toBe(wrapper.get('h1').element)
  })

  test('après l’échec d’une page, « Rejoindre » relit la page affichée', async () => {
    const appels = simulerApi({
      ...lectures(),
      'GET /api/v1/invitations': (appel) =>
        pageDemandee(appel.chemin) === 1 ? erreurApi(503, 'Base indisponible.') : { corps: pageInvitations([INVITATION], 0, 51) },
      [`POST /api/v1/invitations/${INVITATION_ID}/acceptation`]: { corps: ATELIER },
    })
    const { wrapper } = await monter('/espaces')
    await cliquer(wrapper, SUIVANTE)
    await cliquer(wrapper, `[data-invitation="${INVITATION_ID}"] button`)

    expect(appelsVers(appels, 'GET', '/api/v1/invitations').at(-1)?.chemin).toBe('/api/v1/invitations?page=0')
  })
})

describe('« Espaces » : échec de lecture', () => {
  test('l’échec de la lecture des invitations n’empêche pas la liste des espaces', async () => {
    simulerApi({ ...lectures(), 'GET /api/v1/invitations': erreurApi(503, 'Base indisponible.') })
    const { wrapper } = await monter('/espaces')

    expect(texte(wrapper, '[data-erreur="invitations"]')).toContain('Base indisponible.')
    expect(textes(wrapper, '[data-liste="espaces"] li')).toEqual(['AtelierAdministrateur'])
  })
})

describe('« Espaces » : création et lecture', () => {
  test('la création envoie le nom sans espaces de bord et relit la liste ; un nom vide n’est pas envoyé', async () => {
    const appels = simulerApi({ ...lectures(), 'POST /api/v1/espaces': { statut: 201, corps: ATELIER } })
    const { wrapper } = await monter('/espaces')

    await soumettre(wrapper, '[data-formulaire="creation-espace"]')
    expect(texte(wrapper, '[data-erreur="action"]')).toBe('Saisissez le nom de l’espace.')

    await wrapper.get('#nom-espace').setValue('  Atelier ')
    await soumettre(wrapper, '[data-formulaire="creation-espace"]')

    expect(appelsVers(appels, 'POST', '/api/v1/espaces').map((appel) => appel.corps)).toEqual([{ nom: 'Atelier' }])
    expect(appelsVers(appels, 'GET', '/api/v1/espaces')).toHaveLength(2)
    expect(texte(wrapper, '[data-annonce]')).toContain('Espace « Atelier » créé')
  })

  test('une première lecture lente n’efface pas l’espace créé entre-temps', async () => {
    let lecture = 0
    simulerApi({
      ...lectures(),
      'GET /api/v1/espaces': () => ({ corps: (lecture += 1) === 1 ? [] : [ATELIER] }),
      'POST /api/v1/espaces': { statut: 201, corps: ATELIER },
    })
    const liberer = retenirReponse('/api/v1/espaces')
    const { wrapper } = await monter('/espaces')
    await wrapper.get('#nom-espace').setValue('Atelier')
    await soumettre(wrapper, '[data-formulaire="creation-espace"]')
    await liberer()

    expect(textes(wrapper, '[data-liste="espaces"] li')).toEqual(['AtelierAdministrateur'])
  })

  test('« Réessayer » relit les espaces et rend le focus au titre, qui est focalisable', async () => {
    let lecture = 0
    simulerApi({
      ...lectures(),
      'GET /api/v1/espaces': () => ((lecture += 1) === 1 ? erreurApi(503, 'Base indisponible.') : { corps: [ATELIER] }),
    })
    const { wrapper } = await monter('/espaces')
    const bouton = wrapper.get<HTMLButtonElement>('[data-erreur="espaces"] button')
    bouton.element.focus()
    await bouton.trigger('click')
    await attendre()

    expect(textes(wrapper, '[data-liste="espaces"] li')).toEqual(['AtelierAdministrateur'])
    expect(document.activeElement).toBe(wrapper.get('#titre-mes-espaces').element)
    expect(wrapper.get('#titre-mes-espaces').attributes('tabindex')).toBe('-1')
  })
})

describe('compteur d’invitations', () => {
  test('« Espaces » quittée pendant sa lecture : le menu reçoit quand même le nombre', async () => {
    simulerApi({ ...lectures(), 'GET /api/v1/invitations': { corps: pageInvitations([INVITATION]) } })
    const liberer = retenirReponse('/api/v1/invitations')
    const { router } = await monter('/espaces')
    await router.push('/a-propos')
    await liberer()

    expect(etatInvitations.nombre).toBe(1)
  })

  test('la lecture d’un compte qui a fermé sa session ne change pas le nombre', async () => {
    simulerApi({ 'GET /api/v1/invitations': { corps: pageInvitations([INVITATION]) } })
    const liberer = retenirReponse('/api/v1/invitations')
    const lecture = compterInvitationsRecues()
    oublierInvitations()
    await liberer()
    await lecture

    expect(etatInvitations.nombre).toBe(0)
  })

  test('un échec de lecture laisse le menu sans nombre', async () => {
    simulerApi({ 'GET /api/v1/invitations': erreurApi(503, 'Base indisponible.') })
    await compterInvitationsRecues()
    expect(etatInvitations.nombre).toBe(0)
  })
})

describe('page d’un espace : membres', () => {
  test('ACC-23-S3 : un lecteur voit les membres et « Quitter l’espace », sans commande d’administration', async () => {
    const { wrapper, appels } = await ouvrir(lectures('LECTEUR'), 'invitations')

    expect(texte(wrapper, 'h1')).toBe('Atelier')
    expect(textes(wrapper, 'nav[aria-label="Parties de l’espace"] a')).toEqual(['Membres', 'Radar', 'Réglementaire'])
    expect(textes(wrapper, '[data-liste="membres"] [data-champ="role"]')).toEqual(['Administrateur', 'Lecteur'])
    expect(wrapper.find('[data-liste="membres"] button, [data-liste="membres"] select').exists()).toBe(false)
    expect(wrapper.find('[data-formulaire="nom-espace"]').exists()).toBe(false)
    expect(texte(wrapper, '[data-depart] button')).toBe('Quitter l’espace')
    expect(appelsVers(appels, 'GET', `${BASE}/invitations`)).toHaveLength(0)
  })

  test('ACC-23-S4 : le retrait nomme le membre ; l’annulation ne change rien et rend le focus à la commande', async () => {
    const { wrapper, appels } = await ouvrir({ ...lectures(), [`DELETE ${BASE}/membres/${BEA}`]: { statut: 204 } })

    await cliquer(wrapper, `${LIGNE_BEA} [data-action="DEMANDER"]`)
    expect(texte(wrapper, `${LIGNE_BEA} legend`)).toContain('Retirer Béa Durand de l’espace')
    expect(document.activeElement).toBe(wrapper.get(`${LIGNE_BEA} [data-action="ANNULER"]`).element)

    await cliquer(wrapper, `${LIGNE_BEA} [data-action="ANNULER"]`)
    expect(appelsVers(appels, 'DELETE', `${BASE}/membres/${BEA}`)).toHaveLength(0)
    expect(document.activeElement).toBe(wrapper.get(`${LIGNE_BEA} [data-action="DEMANDER"]`).element)

    await confirmer(wrapper, LIGNE_BEA)
    expect(appelsVers(appels, 'DELETE', `${BASE}/membres/${BEA}`)).toHaveLength(1)
    expect(wrapper.find(LIGNE_BEA).exists()).toBe(false)
    expect(document.activeElement).toBe(wrapper.get('#titre-membres').element)
    expect(wrapper.get('#titre-membres').attributes('tabindex')).toBe('-1')
  })

  test('l’administrateur ne se retire pas lui-même de la liste : il quitte l’espace', async () => {
    const { wrapper } = await ouvrir(lectures())
    expect(texte(wrapper, `[data-membre="${MOI}"]`)).toContain('(vous)')
    expect(wrapper.find(`[data-membre="${MOI}"] [data-action="DEMANDER"]`).exists()).toBe(false)
  })
})

describe('page d’un espace : rôles', () => {
  test('le changement de rôle envoie le rôle choisi et l’annonce', async () => {
    const { wrapper, appels } = await ouvrir({
      ...lectures(),
      [`PUT ${BASE}/membres/${BEA}/role`]: { corps: { ...MEMBRE_BEA, role: 'CONTRIBUTEUR' } },
    })
    await wrapper.get(`${LIGNE_BEA} select`).setValue('CONTRIBUTEUR')
    await soumettre(wrapper, `${LIGNE_BEA} form`)

    expect(appelsVers(appels, 'PUT', `${BASE}/membres/${BEA}/role`)[0].corps).toEqual({ role: 'CONTRIBUTEUR' })
    expect(texte(wrapper, '[data-annonce-membres]')).toBe('Béa Durand : contributeur.')
  })

  test('ACC-23-S5 : le refus du dernier administrateur s’affiche et le rôle enregistré revient', async () => {
    const { wrapper } = await ouvrir({
      ...lectures(),
      [`PUT ${BASE}/membres/${MOI}/role`]: erreurApi(409, 'L’espace doit garder un administrateur.', 'DERNIER_ADMINISTRATEUR'),
    })
    const choix = wrapper.get<HTMLSelectElement>(`[data-membre="${MOI}"] select`)
    await choix.setValue('LECTEUR')
    await confirmer(wrapper, `[data-membre="${MOI}"]`)

    expect(texte(wrapper, '[data-erreur="action-membres"]')).toBe('L’espace doit garder un administrateur.')
    expect(choix.element.value).toBe('ADMINISTRATEUR')
    expect(document.activeElement).toBe(wrapper.get('#titre-membres').element)
  })

  test('ACC-23-S6 : baisser son propre rôle se confirme ; l’annulation n’envoie rien', async () => {
    const { wrapper, appels } = await ouvrir(lectures())
    const ligne = `[data-membre="${MOI}"]`
    expect(wrapper.find(`${ligne} button[type="submit"]`).exists()).toBe(true)

    await wrapper.get(`${ligne} select`).setValue('CONTRIBUTEUR')
    expect(wrapper.find(`${ligne} button[type="submit"]`).exists()).toBe(false)
    await cliquer(wrapper, `${ligne} [data-action="DEMANDER"]`)
    expect(texte(wrapper, `${ligne} legend`)).toContain('Devenir contributeur ? Vous ne pourrez plus gérer cet espace')
    await cliquer(wrapper, `${ligne} [data-action="ANNULER"]`)

    expect(appelsVers(appels, 'PUT', `${BASE}/membres/${MOI}/role`)).toHaveLength(0)
    expect(document.activeElement).toBe(wrapper.get(`${ligne} [data-action="DEMANDER"]`).element)
  })
})

describe('page d’un espace : droits perdus', () => {
  test('son propre rôle changé, la page ne propose plus les commandes d’administration', async () => {
    let role = 'ADMINISTRATEUR'
    const { wrapper } = await ouvrir({
      ...lectures(),
      [`GET ${BASE}`]: () => ({ corps: { ...ATELIER, role } }),
      [`PUT ${BASE}/membres/${MOI}/role`]: () => {
        role = 'LECTEUR'
        return { corps: { ...MEMBRE_MOI, role } }
      },
    })
    await wrapper.get(`[data-membre="${MOI}"] select`).setValue('LECTEUR')
    await confirmer(wrapper, `[data-membre="${MOI}"]`)

    expect(textes(wrapper, 'nav[aria-label="Parties de l’espace"] a')).toEqual(['Membres', 'Radar', 'Réglementaire'])
    expect(wrapper.find('[data-liste="membres"] select').exists()).toBe(false)
    expect(document.activeElement).toBe(wrapper.get('h1').element)
  })

  test('une confirmation pendant un autre changement de rôle annonce qu’elle n’a rien envoyé', async () => {
    const { wrapper, appels } = await ouvrir({
      ...lectures(),
      [`PUT ${BASE}/membres/${BEA}/role`]: { corps: { ...MEMBRE_BEA, role: 'CONTRIBUTEUR' } },
    })
    const liberer = retenirReponse(`${BASE}/membres/${BEA}/role`)
    await wrapper.get(`${LIGNE_BEA} select`).setValue('CONTRIBUTEUR')
    await soumettre(wrapper, `${LIGNE_BEA} form`)
    await wrapper.get(`[data-membre="${MOI}"] select`).setValue('LECTEUR')
    await confirmer(wrapper, `[data-membre="${MOI}"]`)

    expect(appelsVers(appels, 'PUT', `${BASE}/membres/${MOI}/role`)).toHaveLength(0)
    expect(texte(wrapper, '[data-annonce-membres]')).toContain('Un autre changement de rôle est en cours')
    await liberer()
  })

  test('un refus 403 relit l’espace : les commandes que la personne a perdues disparaissent', async () => {
    let role = 'ADMINISTRATEUR'
    const { wrapper } = await ouvrir({
      ...lectures(),
      [`GET ${BASE}`]: () => ({ corps: { ...ATELIER, role } }),
      [`DELETE ${BASE}/membres/${BEA}`]: () => {
        role = 'LECTEUR'
        return erreurApi(403, 'Droits insuffisants.')
      },
    })
    await confirmer(wrapper, LIGNE_BEA)
    await attendre()

    expect(texte(wrapper, '[data-erreur="action-membres"]')).toBe('Droits insuffisants.')
    expect(wrapper.find('[data-liste="membres"] button').exists()).toBe(false)
    expect(document.activeElement).toBe(wrapper.get('h1').element)
  })
})

describe('page d’un espace : invitations', () => {
  test('ACC-23-S2 : l’invitation émise figure avec son rôle et sa date, et la page dit qu’aucun e-mail ne part', async () => {
    let emises: unknown[] = []
    const { wrapper, appels } = await ouvrir(
      {
        ...lectures(),
        [`GET ${BASE}/invitations`]: () => ({ corps: pageInvitations(emises) }),
        [`POST ${BASE}/invitations`]: () => {
          emises = [INVITATION]
          return { statut: 201, corps: INVITATION }
        },
      },
      'invitations',
    )
    expect(texte(wrapper, '[data-aucun-courriel]')).toContain('n’envoie aucun e-mail')
    expect(wrapper.get('nav[aria-label="Parties de l’espace"] a[aria-current="page"]').text()).toBe('Invitations')

    await wrapper.get('#invitation-email').setValue(' bea@example.org ')
    await wrapper.get('#invitation-role').setValue('CONTRIBUTEUR')
    await soumettre(wrapper, '[data-formulaire="invitation"]')

    expect(appelsVers(appels, 'POST', `${BASE}/invitations`)[0].corps).toEqual({ email: 'bea@example.org', role: 'CONTRIBUTEUR' })
    const ligne = `[data-invitation="${INVITATION_ID}"]`
    expect(texte(wrapper, `${ligne} [data-champ="role"]`)).toBe('Contributeur')
    expect(texte(wrapper, `${ligne} [data-champ="expiration"]`)).toBe('jusqu’au 15/12/2099')
  })

  test('la révocation est confirmée, puis la page relue', async () => {
    let etat = 'EN_ATTENTE'
    const { wrapper, appels } = await ouvrir(
      {
        ...lectures(),
        [`GET ${BASE}/invitations`]: () => ({ corps: pageInvitations([{ ...INVITATION, etat }]) }),
        [`DELETE ${BASE}/invitations/${INVITATION_ID}`]: () => {
          etat = 'REVOQUEE'
          return { statut: 204 }
        },
      },
      'invitations',
    )
    await confirmer(wrapper, `[data-invitation="${INVITATION_ID}"]`)

    expect(appelsVers(appels, 'DELETE', `${BASE}/invitations/${INVITATION_ID}`)).toHaveLength(1)
    expect(appelsVers(appels, 'GET', `${BASE}/invitations`)).toHaveLength(2)
    expect(texte(wrapper, '[data-champ="etat"]')).toBe('Révoquée')
    expect(document.activeElement).toBe(wrapper.get('#titre-invitations').element)
  })
})

describe('page d’un espace : pages des invitations', () => {
  test('ACC-23-S2 : au-delà d’une page, l’invitation émise est montrée sur la dernière', async () => {
    let total = 50
    const { wrapper } = await ouvrir(
      {
        ...lectures(),
        [`GET ${BASE}/invitations`]: (appel) =>
          appel.chemin.endsWith('page=1')
            ? { corps: pageInvitations([INVITATION], 1, total) }
            : { corps: pageInvitations([{ ...INVITATION, id: MOI }], 0, total) },
        [`POST ${BASE}/invitations`]: () => {
          total = 51
          return { statut: 201, corps: INVITATION }
        },
      },
      'invitations',
    )
    await wrapper.get('#invitation-email').setValue('bea@example.org')
    await soumettre(wrapper, '[data-formulaire="invitation"]')

    expect(wrapper.find(`[data-invitation="${INVITATION_ID}"]`).exists()).toBe(true)
  })

  test('au-delà d’une page, la pagination lit la suivante', async () => {
    const { wrapper, appels } = await ouvrir(
      { ...lectures(), [`GET ${BASE}/invitations`]: { corps: pageInvitations([INVITATION], 0, 60) } },
      'invitations',
    )
    await cliquer(wrapper, '[data-page="suivante"]')
    expect(appelsVers(appels, 'GET', `${BASE}/invitations`).map((appel) => appel.chemin)).toEqual([
      `${BASE}/invitations?page=0`,
      `${BASE}/invitations?page=1`,
    ])
  })
})

describe('page d’un espace : rappels du radar', () => {
  test('RAD-11-S1 : l’administrateur remplace les rappels', async () => {
    const { wrapper, appels } = await ouvrir({ ...lectures(), [`PUT ${RAPPELS}`]: { corps: { rappelsJours: [60, 15] } } }, 'radar')
    expect(texte(wrapper, '[data-champ="rappels"]')).toBe('J-30, J-7, J0')

    await wrapper.get('#rappels-jours').setValue('60, 15')
    await soumettre(wrapper, '[data-formulaire="rappels"]')

    expect(appelsVers(appels, 'PUT', RAPPELS)[0].corps).toEqual({ rappelsJours: [60, 15] })
    expect(texte(wrapper, '[data-champ="rappels"]')).toBe('J-60, J-15')
    expect(texte(wrapper, '[data-annonce-rappels]')).toBe('Rappels enregistrés.')
  })

  test('RAD-11-S2 : le refus du serveur garde la saisie et les rappels enregistrés', async () => {
    const { wrapper } = await ouvrir({ ...lectures(), [`PUT ${RAPPELS}`]: erreurApi(400, 'Un rappel va de 0 à 365 jours.') }, 'radar')
    await wrapper.get('#rappels-jours').setValue('400')
    await soumettre(wrapper, '[data-formulaire="rappels"]')

    expect(texte(wrapper, '[data-erreur="action-rappels"]')).toBe('Un rappel va de 0 à 365 jours.')
    expect(wrapper.get<HTMLInputElement>('#rappels-jours').element.value).toBe('400')
    expect(texte(wrapper, '[data-champ="rappels"]')).toBe('J-30, J-7, J0')
  })

  test('RAD-11-S3 : un contributeur lit les rappels sans pouvoir les modifier', async () => {
    const { wrapper } = await ouvrir(lectures('CONTRIBUTEUR'), 'radar')
    expect(texte(wrapper, '[data-champ="rappels"]')).toBe('J-30, J-7, J0')
    expect(wrapper.find('[data-formulaire="rappels"]').exists()).toBe(false)
  })
})

describe('page d’un espace : saisie des rappels du radar', () => {
  test('RAD-11-S4 : des doublons saisis sont enregistrés sans refus', async () => {
    const { wrapper, appels } = await ouvrir({ ...lectures(), [`PUT ${RAPPELS}`]: { corps: { rappelsJours: [15, 2] } } }, 'radar')

    await wrapper.get('#rappels-jours').setValue('15, 2, 15')
    await soumettre(wrapper, '[data-formulaire="rappels"]')

    expect(appelsVers(appels, 'PUT', RAPPELS)[0].corps).toEqual({ rappelsJours: [15, 2, 15] })
    expect(texte(wrapper, '[data-champ="rappels"]')).toBe('J-15, J-2')
    expect(texte(wrapper, '[data-annonce-rappels]')).toBe('Rappels enregistrés.')
    expect(wrapper.find('[data-erreur="action-rappels"]').exists()).toBe(false)
  })

  test('RAD-11-S5 : une saisie qui n’est pas une suite d’entiers n’est pas envoyée', async () => {
    const { wrapper, appels } = await ouvrir(lectures(), 'radar')

    await wrapper.get('#rappels-jours').setValue('sept')
    await soumettre(wrapper, '[data-formulaire="rappels"]')

    expect(texte(wrapper, '[data-erreur="action-rappels"]')).toBe(
      'Saisissez des nombres de jours entiers, séparés par des virgules.',
    )
    expect(appelsVers(appels, 'PUT', RAPPELS)).toHaveLength(0)
    expect(wrapper.get<HTMLInputElement>('#rappels-jours').element.value).toBe('sept')
    expect(texte(wrapper, '[data-champ="rappels"]')).toBe('J-30, J-7, J0')
  })
})

describe('page d’un espace : nom et départ', () => {
  test('ACC-21 : le nom renvoyé par le serveur remplace le titre', async () => {
    const { wrapper, appels } = await ouvrir({ ...lectures(), [`PUT ${BASE}/nom`]: { corps: { ...ATELIER, nom: 'Atelier Java' } } })
    await wrapper.get('#nom-espace').setValue('Atelier Java')
    await soumettre(wrapper, '[data-formulaire="nom-espace"]')

    expect(appelsVers(appels, 'PUT', `${BASE}/nom`)[0].corps).toEqual({ nom: 'Atelier Java' })
    expect(texte(wrapper, 'h1')).toBe('Atelier Java')
  })

  test('un départ confirmé puis une autre page : la personne reste sur la page choisie', async () => {
    const { wrapper, router } = await ouvrir({ ...lectures('LECTEUR'), [`POST ${BASE}/depart`]: { statut: 204 } })
    const liberer = retenirReponse(`${BASE}/depart`)
    await confirmer(wrapper, '[data-depart]')
    await router.push('/a-propos')
    await liberer()
    await attendre()

    expect(router.currentRoute.value.path).toBe('/a-propos')
  })

  test('ACC-20 : le départ confirmé mène à « Espaces »', async () => {
    const { wrapper, router, appels } = await ouvrir({ ...lectures('LECTEUR'), [`POST ${BASE}/depart`]: { statut: 204 } })
    await confirmer(wrapper, '[data-depart]')
    await attendre()

    expect(appelsVers(appels, 'POST', `${BASE}/depart`)).toHaveLength(1)
    expect(router.currentRoute.value.path).toBe('/espaces')
  })

  test('ACC-23-S5 : le départ refusé au dernier administrateur s’affiche, et la page reste', async () => {
    const { wrapper, router } = await ouvrir({
      ...lectures(),
      [`POST ${BASE}/depart`]: erreurApi(409, 'L’espace doit garder un administrateur.', 'DERNIER_ADMINISTRATEUR'),
    })
    await confirmer(wrapper, '[data-depart]')

    expect(texte(wrapper, '[data-erreur="action"]')).toBe('L’espace doit garder un administrateur.')
    expect(router.currentRoute.value.path).toBe(`/espaces/${ESPACE_ID}`)
    expect(document.activeElement).toBe(wrapper.get('[data-depart] button').element)
  })
})

describe('page d’un espace : lecture', () => {
  test('un espace inconnu affiche le refus du serveur sans ses parties', async () => {
    const { wrapper } = await ouvrir({ [`GET ${BASE}`]: erreurApi(404, 'Espace introuvable.') })
    expect(texte(wrapper, '[data-erreur="espace"]')).toContain('Espace introuvable.')
    expect(wrapper.find('nav[aria-label="Parties de l’espace"]').exists()).toBe(false)
  })

  test('la réponse d’un espace quitté pour un autre est ignorée', async () => {
    etatSession.compte = COMPTE
    simulerApi({
      ...lectures(),
      [`GET /api/v1/espaces/${AUTRE_ESPACE_ID}`]: { corps: { ...ATELIER, id: AUTRE_ESPACE_ID, nom: 'Bureau' } },
      [`GET /api/v1/espaces/${AUTRE_ESPACE_ID}/membres`]: { corps: [MEMBRE_MOI] },
    })
    const liberer = retenirReponse(BASE)
    const { wrapper, router } = await monter(`/espaces/${ESPACE_ID}`)
    await router.push(`/espaces/${AUTRE_ESPACE_ID}`)
    await attendre()
    await liberer()

    expect(texte(wrapper, 'h1')).toBe('Bureau')
  })
})
