// Contrat du client de l'IHM (AUD-ARC-12 ; décision du porteur du projet, 2026-11-26) : chaque chemin d'API écrit
// dans src/api existe dans l'instantané OpenAPI src/api/openapi.json, et chaque appel direct à `appelerApi`,
// `getJson` ou `postJson` utilise une méthode que le serveur déclare pour ce chemin. L'instantané est comparé au
// document servi par /q/openapi par le test serveur ContratClientIhmTest : une évolution de l'API qui casserait un
// appel de l'IHM fait échouer l'une des deux suites. Les formes des corps sont confrontées par contrat-types.test.mjs.
//
// API seule (décision du porteur du projet, 2026-11-29) : les préfixes et opérations listés ci-dessous sont servis
// sans client de l'IHM. Toute autre famille de chemins de l'instantané est appelée par l'IHM.
import { test } from 'node:test'
import assert from 'node:assert/strict'

import {
  CHEMINS_CONTRAT,
  CONTRAT,
  appelsDirects,
  cheminsLitteraux,
  correspondances,
  gabarit,
  sourcesApi,
} from './support/contrat.mjs'

/** Familles de chemins réservées à l'API, chacune consignée dans la fiche de sa capacité. */
const API_SEULE = {
  prefixes: [
    // Provisoire (suivre-des-entites-cinema, tâches 1.11 à 5.1, question Q-18 du lot 2, à confirmer par le porteur) : le
    // serveur sert les entités avant que « Découvrir » les appelle ; ce préfixe sort de la liste avec la tâche 5.1, le
    // test échouant alors tant qu'il y reste.
    '/api/v1/entites',
    '/api/v1/invitations',
    '/api/v1/me/watch',
    '/api/v1/ops/sources',
    '/api/v1/reglementaire',
    '/api/v1/veille-web',
  ],
  operations: [
    // Administration des sources du profil artiste, réservée à l'exploitant (consigner-api-administration-artiste, Q-1) :
    // fiche docs/specifications/profil-artiste.md, « Appel par l'exploitant ».
    'POST /api/v1/profils/artiste/collectes',
    'POST /api/v1/profils/artiste/sources',
    'PUT /api/v1/profils/artiste/sources/{id}/conditions-usage',
  ],
}

const RACINE_API = '/api/v1/'
/** Premiers segments qui regroupent des ressources distinctes : la famille compte alors deux segments. */
const ESPACES_DE_NOMS = new Set(['me', 'ops'])
/** Ressources des tests d'observabilité du serveur, absentes de l'application livrée. */
const RESSOURCES_DE_TEST = '/api/v1/essai-observabilite/'

const sousPrefixe = (chemin, prefixe) => chemin === prefixe || chemin.startsWith(`${prefixe}/`)

/** Famille d'un chemin : sa première ressource sous /api/v1. */
function famille(chemin) {
  const segments = chemin.slice(RACINE_API.length).split('/')
  return `${RACINE_API}${segments.slice(0, ESPACES_DE_NOMS.has(segments[0]) ? 2 : 1).join('/')}`
}

/** Opérations « MÉTHODE /chemin » de l'instantané, hors ressources de test. */
const OPERATIONS_CONTRAT = CHEMINS_CONTRAT.filter(({ chemin }) => !chemin.startsWith(RESSOURCES_DE_TEST)).flatMap(
  ({ chemin, methodes }) => methodes.map((methode) => ({ chemin, operation: `${methode.toUpperCase()} ${chemin}` })),
)

/** Opérations du contrat atteintes par les appels directs des sources. */
function operationsAppelees(sources) {
  return new Set(
    appelsDirects(sources).flatMap(({ chemin, methode }) =>
      correspondances(gabarit(chemin)).map((entree) => `${methode.toUpperCase()} ${entree.chemin}`),
    ),
  )
}

/** Opérations du contrat dont la famille n'est ni appelée par l'IHM ni listée « API seule ». */
function operationsOubliees(cites, { prefixes, operations }) {
  const listee = ({ chemin, operation }) =>
    prefixes.some((prefixe) => sousPrefixe(chemin, prefixe)) || operations.includes(operation)
  const famillesAppelees = new Set(cites.filter((chemin) => chemin.startsWith(RACINE_API)).map(famille))
  return OPERATIONS_CONTRAT.filter((entree) => !famillesAppelees.has(famille(entree.chemin)) && !listee(entree)).map(
    ({ operation }) => `${operation} : ni appelée par l'IHM ni listée « API seule »`,
  )
}

/** Préfixes et opérations listés « API seule » que l'IHM appelle pourtant. */
function listesMaisAppeles(sources, cites, { prefixes, operations }) {
  const appelees = operationsAppelees(sources)
  return [
    ...prefixes
      .filter((prefixe) => cites.some((chemin) => sousPrefixe(chemin, prefixe)))
      .map((prefixe) => `${prefixe} : listé « API seule » et appelé par l'IHM`),
    ...operations.filter((operation) => appelees.has(operation)).map((operation) => `${operation} : listée « API seule » et appelée`),
  ]
}

/** Préfixes et opérations listés « API seule » sans opération correspondante au contrat. */
function listesPerimes({ prefixes, operations }) {
  return [
    ...prefixes.filter((prefixe) => !OPERATIONS_CONTRAT.some(({ chemin }) => sousPrefixe(chemin, prefixe))),
    ...operations.filter((operation) => !OPERATIONS_CONTRAT.some((entree) => entree.operation === operation)),
  ].map((entree) => `${entree} : listé « API seule » sans opération au contrat`)
}

/** Écarts entre les appels des sources et la liste « API seule ». */
function ecartsApiSeule(sources, apiSeule) {
  const cites = cheminsLitteraux(sources).map(({ chemin }) => gabarit(chemin))
  return [
    ...operationsOubliees(cites, apiSeule),
    ...listesMaisAppeles(sources, cites, apiSeule),
    ...listesPerimes(apiSeule),
  ]
}

test("l'instantané du contrat déclare des chemins", () => {
  assert.ok(Object.keys(CONTRAT.paths).length > 20, 'instantané OpenAPI vide ou illisible')
})

test('chaque chemin d’API du client existe dans le contrat', () => {
  const litteraux = cheminsLitteraux(sourcesApi())
  const absents = litteraux
    .filter(({ chemin }) => correspondances(gabarit(chemin)).length === 0)
    .map(({ fichier, chemin }) => `${fichier} : ${chemin}`)
  assert.ok(litteraux.length > 20, 'aucun chemin d’API trouvé dans src/api')
  assert.deepEqual(absents, [], 'chemins absents du contrat OpenAPI')
})

test('chaque appel direct utilise une méthode déclarée pour son chemin', () => {
  const ecarts = appelsDirects(sourcesApi())
    .filter(({ chemin, methode }) => !correspondances(gabarit(chemin)).some((entree) => entree.methodes.includes(methode)))
    .map(({ fichier, chemin, methode }) => `${fichier} : ${methode.toUpperCase()} ${chemin}`)
  assert.deepEqual(ecarts, [], 'méthodes non déclarées par le contrat')
})

test('un chemin inconnu du contrat est détecté', () => {
  assert.equal(correspondances(gabarit('/api/v1/inexistant/${id}')).length, 0)
  assert.ok(correspondances(gabarit('/api/v1/projects/${projet}/inventory/sbom')).length > 0)
})

test('chaque famille de chemins est appelée par l’IHM ou listée « API seule »', () => {
  assert.deepEqual(ecartsApiSeule(sourcesApi(), API_SEULE), [])
})

test('un appel d’une opération « API seule » est détecté, les autres méthodes du même chemin restent admises', () => {
  const appels = [
    "appelerApi<SourceProfil>('/api/v1/profils/artiste/sources', { methode: 'POST', corps: declaration })",
    "appelerApi<SourceProfil>(`/api/v1/profils/artiste/sources/${id}/conditions-usage`, { methode: 'PUT' })",
    "postJson<Rapport[]>('/api/v1/profils/artiste/collectes')",
  ]
  for (const [rang, texte] of appels.entries()) {
    const ecarts = ecartsApiSeule([...sourcesApi(), { fichier: 'fictif.ts', texte }], API_SEULE)
    assert.equal(ecarts.length, 1, `appel ${rang} : ${ecarts.join('\n')}`)
    assert.match(ecarts[0], /\/api\/v1\/profils\/artiste\/.* : listée « API seule » et appelée$/)
  }
})

test('un appel d’un préfixe « API seule » et un préfixe retiré de la liste sont détectés', () => {
  const fictif = { fichier: 'fictif.ts', texte: "getJson<Invitation[]>('/api/v1/invitations')" }
  assert.deepEqual(ecartsApiSeule([...sourcesApi(), fictif], API_SEULE), [
    "/api/v1/invitations : listé « API seule » et appelé par l'IHM",
  ])
  const sansInvitations = { ...API_SEULE, prefixes: API_SEULE.prefixes.filter((prefixe) => prefixe !== '/api/v1/invitations') }
  const ecarts = ecartsApiSeule(sourcesApi(), sansInvitations)
  assert.ok(ecarts.includes("GET /api/v1/invitations : ni appelée par l'IHM ni listée « API seule »"), ecarts.join('\n'))
  assert.deepEqual(ecartsApiSeule(sourcesApi(), { ...API_SEULE, prefixes: [...API_SEULE.prefixes, '/api/v1/disparu'] }), [
    '/api/v1/disparu : listé « API seule » sans opération au contrat',
  ])
})
