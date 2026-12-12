// Lecture du contrat de l'API pour les tests de contrat de l'IHM : instantané OpenAPI src/api/openapi.json et appels
// écrits dans src/api (chemins littéraux et appels directs à `appelerApi`, `getJson`, `postJson` ou `putJson`).
import { readdirSync, readFileSync } from 'node:fs'

export const DOSSIER_API = new URL('../../src/api/', import.meta.url)
export const CONTRAT = JSON.parse(readFileSync(new URL('openapi.json', DOSSIER_API), 'utf8'))

const METHODES_HTTP = ['get', 'post', 'put', 'delete', 'patch']
/** Préfixe commun des chemins de l'API, cité seul pour désigner toute l'API. */
const PREFIXE_API = '/api/v1'

/** Littéraux (chaîne ou gabarit) qui commencent par /api/v1, avec leur position dans le source. */
const LITTERAL_API = /(['`])(\/api\/v1[^'`]*)\1/g
/** Appel direct : fonction, chemin littéral, puis options éventuelles jusqu'à la parenthèse fermante. */
const APPEL_DIRECT = /\b(appelerApi|getJson|postJson|putJson)\s*(?:<[^>(]*>)?\(\s*(['`])(\/api\/v1[^'`]*)\2([^)]*)\)/g

/** Chemin du source ramené à un gabarit : requête retirée, expressions `${…}` remplacées par un paramètre. */
export function gabarit(chemin) {
  return chemin.replace(/\$\{[^}]*\}/g, '{p}').split('?')[0]
}

/** Expression régulière d'un chemin OpenAPI, chaque `{nom}` acceptant un segment. */
function motifOpenApi(chemin) {
  const echappe = chemin.replace(/[.*+?^$()|[\]\\]/g, String.raw`\$&`).replace(/\{[^{}]+\}/g, '[^/]+')
  return new RegExp(`^${echappe}$`)
}

export const CHEMINS_CONTRAT = Object.entries(CONTRAT.paths).map(([chemin, operations]) => ({
  chemin,
  motif: motifOpenApi(chemin),
  methodes: METHODES_HTTP.filter((methode) => methode in operations),
}))

/** Entrées du contrat dont le chemin correspond au gabarit (un préfixe terminé par « / » vaut pour ses suites). */
export function correspondances(chemin) {
  const concret = chemin.replaceAll('{p}', 'parametre')
  if (concret === PREFIXE_API || concret.endsWith('/')) {
    return CHEMINS_CONTRAT.filter((entree) => entree.chemin.startsWith(chemin.replace(/\{p\}.*$/, '')))
  }
  return CHEMINS_CONTRAT.filter((entree) => entree.motif.test(concret))
}

/** Commentaire en bloc, en déroulant la boucle pour ne jamais revenir en arrière. */
const COMMENTAIRE_BLOC = /\/\*[^*]*\*+(?:[^*/][^*]*\*+)*\//g
/** Commentaire occupant sa ligne, et commentaire en fin de ligne. */
const COMMENTAIRE_LIGNE = /^[ \t]*\/\/.*$/gm
const COMMENTAIRE_FIN_DE_LIGNE = /[ \t]\/\/ .*$/gm

/** Source sans commentaires : un chemin cité dans un commentaire n'est pas un appel. */
function sansCommentaires(texte) {
  return texte.replace(COMMENTAIRE_BLOC, '').replace(COMMENTAIRE_LIGNE, '').replace(COMMENTAIRE_FIN_DE_LIGNE, '')
}

export function sourcesApi() {
  return readdirSync(DOSSIER_API)
    .filter((fichier) => fichier.endsWith('.ts'))
    .map((fichier) => ({ fichier, texte: sansCommentaires(readFileSync(new URL(fichier, DOSSIER_API), 'utf8')) }))
}

function methodeDe(fonction, options) {
  if (fonction === 'getJson') return 'get'
  if (fonction === 'postJson') return 'post'
  if (fonction === 'putJson') return 'put'
  const declaree = /methode:\s*'(\w+)'/.exec(options)
  return declaree ? declaree[1].toLowerCase() : 'get'
}

/** Chemins littéraux écrits dans les sources données. */
export function cheminsLitteraux(sources) {
  return sources.flatMap(({ fichier, texte }) =>
    [...texte.matchAll(LITTERAL_API)].map(([, , chemin]) => ({ fichier, chemin })),
  )
}

/** Appels directs des sources données : méthode (minuscules) et chemin écrit. */
export function appelsDirects(sources) {
  return sources.flatMap(({ fichier, texte }) =>
    [...texte.matchAll(APPEL_DIRECT)].map(([, fonction, , chemin, options]) => ({
      fichier,
      chemin,
      methode: methodeDe(fonction, options),
    })),
  )
}
