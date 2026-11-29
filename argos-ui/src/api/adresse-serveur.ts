// Choix de l'adresse du serveur ARGOS appelée par l'IHM (NOT-07). Module pur, sans `import.meta.env`, testé par
// `node --test` (tests/adresse-serveur.test.mjs).

/** Sources possibles de l'adresse du serveur, par ordre de priorité. */
export interface SourcesAdresse {
  /** Adresse résolue par le client desktop pour ce poste (`window.argosDesktop.serveur.apiUrl`), absente hors du desktop. */
  pont: string | undefined
  /** Valeur de `VITE_ARGOS_API_URL` fixée au build : absente, vide ou renseignée. */
  configuree: string | undefined
  /** Adresse du serveur local de développement, définie seulement dans un build de développement. */
  developpement: string | undefined
  /** Origine de la page (`window.location.origin`). */
  origine: string
}

/**
 * URL du serveur ARGOS, sans barre finale.
 * - dans le client desktop : l'adresse fournie par le pont, celle de la politique de sécurité du contenu ;
 * - variable vide : IHM servie par le serveur lui-même (image Docker), même adresse ;
 * - variable renseignée : serveur indiqué (autre hébergement) ;
 * - variable absente : serveur local en développement (Vite sur 5173, Quarkus sur 8080), sinon origine de la page.
 */
export function resoudreAdresseServeur({ pont, configuree, developpement, origine }: SourcesAdresse): string {
  if (pont) return sansBarreFinale(pont)
  if (configuree === undefined) return developpement ?? origine
  if (configuree === '') return origine
  return sansBarreFinale(configuree)
}

function sansBarreFinale(adresse: string): string {
  return adresse.replace(/\/$/, '')
}
