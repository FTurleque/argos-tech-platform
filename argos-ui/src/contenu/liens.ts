// Liens vers les sources externes des éléments de veille (AFF-02, sécurité de l'IHM).
// Module pur, sans import : testé directement par `node --test`.

const SCHEMAS_AUTORISES = new Set(['http:', 'https:'])

/**
 * Adresse utilisable dans un `href`, ou null : seules les URL absolues `http` et `https` sont
 * acceptées. Une adresse `javascript:`, `data:` ou relative, venue d'un avis externe, n'est jamais
 * rendue cliquable (le portail web comme le client desktop Electron l'exécuteraient).
 */
export function urlSure(url: string | null | undefined): string | null {
  if (typeof url !== 'string' || url.trim() === '') {
    return null
  }
  let analysee: URL
  try {
    analysee = new URL(url.trim())
  } catch {
    return null
  }
  return SCHEMAS_AUTORISES.has(analysee.protocol) ? analysee.href : null
}

/**
 * Chemin de la vue que désigne un lien produit par le serveur (`…/#/espaces/{id}…`, ALR-09), ou null pour une adresse
 * d'un autre format. Le lien s'ouvre ainsi dans l'application affichée, portail web ou client desktop.
 */
export function cheminDeVue(lien: string | null | undefined): string | null {
  const adresse = urlSure(lien)
  const ancre = adresse === null ? '' : new URL(adresse).hash
  return ancre.startsWith('#/') ? ancre.slice(1) : null
}
