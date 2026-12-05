// Compte de la session (ACC-09, NOT-03), à travers `session.ts` et un fournisseur simulé : la lecture du compte d'une
// session close ne s'écrit pas, ni après la déconnexion ni dans la session suivante.
import { beforeEach, describe, expect, test, vi as simulation } from 'vitest'
import { etatSession, seConnecter, seDeconnecter } from '../../src/session/session'

const EMETTEUR = 'https://auth.test/realms/argos'

function compte(id: string) {
  return { id, nomAffiche: null, email: null, adminPlateforme: false, creeLe: '2026-01-01T00:00:00Z' }
}

const COMPTE_A = compte('aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa')
const COMPTE_B = compte('bbbbbbbb-bbbb-4bbb-8bbb-bbbbbbbbbbbb')

/** Réponses de `GET /api/v1/moi`, une par lecture, dans l'ordre. */
let lecturesCompte: PromiseWithResolvers<unknown>[] = []

function reponseJson(corps: unknown): Response {
  return new Response(JSON.stringify(corps), { status: 200, headers: { 'Content-Type': 'application/json' } })
}

async function repondre(adresse: string): Promise<Response> {
  if (adresse.endsWith('/api/v1/system/info')) return reponseJson({ oidcIssuer: EMETTEUR, oidcClientId: 'argos-ui' })
  if (adresse.endsWith('/openid-configuration')) {
    return reponseJson({ issuer: EMETTEUR, authorization_endpoint: `${EMETTEUR}/auth`, token_endpoint: `${EMETTEUR}/token` })
  }
  if (adresse.endsWith('/token')) return reponseJson({ access_token: 'jeton-de-test', expires_in: 300 })
  const lecture = Promise.withResolvers<unknown>()
  lecturesCompte.push(lecture)
  return reponseJson(await lecture.promise)
}

/** Lance une connexion par le pont desktop et attend qu'elle en soit à la lecture du compte. */
async function connecterJusquAuCompte(): Promise<{ aboutie: Promise<unknown>; lecture: PromiseWithResolvers<unknown> }> {
  const rang = lecturesCompte.length
  const aboutie = seConnecter('/veille')
  await simulation.waitFor(() => expect(lecturesCompte.length).toBeGreaterThan(rang))
  return { aboutie, lecture: lecturesCompte[rang] }
}

beforeEach(() => {
  seDeconnecter()
  lecturesCompte = []
  simulation.stubGlobal('fetch', (adresse: string) => repondre(String(adresse)))
  Object.assign(window, {
    argosDesktop: {
      preparerConnexion: () => Promise.resolve('http://127.0.0.1:49152/retour'),
      autoriserConnexion: (url: string) => Promise.resolve(`?code=code-de-test&state=${new URL(url).searchParams.get('state')}`),
    },
  })
})

describe('compte de la session', () => {
  test('le compte lu est retenu et marqué vérifié', async () => {
    const { aboutie, lecture } = await connecterJusquAuCompte()
    expect(etatSession.compteVerifie).toBe(false)

    lecture.resolve(COMPTE_A)
    await aboutie

    expect(etatSession.compte).toEqual(COMPTE_A)
    expect(etatSession.compteVerifie).toBe(true)
  })

  test('illisible, la lecture est quand même marquée vérifiée', async () => {
    const { aboutie, lecture } = await connecterJusquAuCompte()

    lecture.reject(new TypeError('réseau coupé'))
    await aboutie

    expect(etatSession.compte).toBeNull()
    expect(etatSession.compteVerifie).toBe(true)
  })

  test('la déconnexion oublie le compte et sa vérification', async () => {
    const { aboutie, lecture } = await connecterJusquAuCompte()
    lecture.resolve(COMPTE_A)
    await aboutie

    seDeconnecter()

    expect(etatSession.compte).toBeNull()
    expect(etatSession.compteVerifie).toBe(false)
  })
})

describe('compte d’une session close', () => {
  test('lu après la déconnexion, il n’est pas écrit', async () => {
    const { aboutie, lecture } = await connecterJusquAuCompte()
    seDeconnecter()

    lecture.resolve(COMPTE_A)
    await aboutie

    expect(etatSession.compte).toBeNull()
    expect(etatSession.compteVerifie).toBe(false)
  })

  test('lu après la connexion d’un autre compte, il ne le remplace pas', async () => {
    const premiere = await connecterJusquAuCompte()
    seDeconnecter()
    const seconde = await connecterJusquAuCompte()
    seconde.lecture.resolve(COMPTE_B)
    await seconde.aboutie

    premiere.lecture.resolve(COMPTE_A)
    await premiere.aboutie

    expect(etatSession.compte).toEqual(COMPTE_B)
  })
})
