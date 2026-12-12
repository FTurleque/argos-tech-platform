// Lecture prudente d'un échec d'appel au serveur, pour les messages des pages « Gérer ma veille » et « Gérer l’actualité » :
// message, statut HTTP et code d'erreur, quel que soit l'objet levé. Module pur, sans import : testé par `node --test`.

/** Ce qu'une page lit d'un échec pour en écrire la phrase. */
export interface EchecLu {
  readonly message: string
  readonly status?: number
  readonly code?: string
}

/** Échec lu, ou `null` quand ce qui a été levé ne porte pas de message. */
export function lireEchec(echec: unknown): EchecLu | null {
  if (typeof echec !== 'object' || echec === null) return null
  const { message, status, code } = echec as { message?: unknown; status?: unknown; code?: unknown }
  if (typeof message !== 'string') return null
  return {
    message,
    status: typeof status === 'number' ? status : undefined,
    code: typeof code === 'string' ? code : undefined,
  }
}
