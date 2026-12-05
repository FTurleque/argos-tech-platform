// Fournisseur d'identité et pont de connexion du client desktop simulés : la session de `session.ts` s'ouvre et se
// ferme sans navigateur ni fournisseur réel.
import { vi as simulation, type MockInstance } from 'vitest'

export const EMETTEUR = 'https://auth.test/realms/argos'

/** Identité publique du serveur, telle que la lit la configuration OIDC (ACC-11). */
export const IDENTITE_SERVEUR = { oidcIssuer: EMETTEUR, oidcClientId: 'argos-ui' }

const DECOUVERTE = {
  issuer: EMETTEUR,
  authorization_endpoint: `${EMETTEUR}/auth`,
  token_endpoint: `${EMETTEUR}/token`,
  end_session_endpoint: `${EMETTEUR}/logout`,
}

export function reponseJson(corps: unknown): Response {
  return new Response(JSON.stringify(corps), { status: 200, headers: { 'Content-Type': 'application/json' } })
}

/** Réponse de la découverte ou du point de jetons ; undefined pour une adresse hors du fournisseur. */
export function repondreFournisseur(adresse: string): Response | undefined {
  if (adresse === `${EMETTEUR}/.well-known/openid-configuration`) return reponseJson(DECOUVERTE)
  // Jeton opaque tiré au hasard : aucune valeur de jeton n'est écrite dans le dépôt.
  if (adresse === DECOUVERTE.token_endpoint) return reponseJson({ access_token: crypto.randomUUID(), expires_in: 300 })
  return undefined
}

/**
 * Branche la connexion du desktop : le pont renvoie aussitôt un code et le state de la demande, et l'ouverture de la
 * fin de session est retenue au lieu d'atteindre le réseau. À appeler avant tout appel à la session. Renvoie
 * l'espion de cette ouverture.
 */
export function brancherPontConnexion(): MockInstance<typeof window.open> {
  const fenetre = window as unknown as { argosDesktop?: object }
  // L'objet du pont est complété sur place : la session garde la référence lue à sa création.
  fenetre.argosDesktop = Object.assign(fenetre.argosDesktop ?? {}, {
    preparerConnexion: () => Promise.resolve('http://127.0.0.1:49152/retour'),
    autoriserConnexion: (url: string) => Promise.resolve(`?code=code-de-test&state=${new URL(url).searchParams.get('state')}`),
  })
  return simulation.spyOn(window, 'open').mockImplementation(() => null)
}
