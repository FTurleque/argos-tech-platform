// Formes des corps de l'IHM confrontées au contrat (AUD-ARC-12 ; décision du porteur du projet, 2026-11-26 : test de
// contrat, aucun type généré). Chaque interface de src/api ou src/contenu marquée `(schéma `Nom`)` suit le schéma de
// l'instantané OpenAPI : propriétés existantes et types compatibles. Chaque corps de requête et de réponse des appels
// de l'IHM est décrit par une interface marquée, et un schéma a au plus une interface complète. L'optionalité et les
// énumérations ne sont pas publiées par le contrat : elles ne sont pas vérifiées.
import { test } from 'node:test'
import assert from 'node:assert/strict'

import { CONTRAT, appelsDirects, correspondances, gabarit, sourcesApi } from './support/contrat.mjs'
import {
  doublons,
  ecartsDeContrat,
  fichiersTs,
  interfacesMarquees,
  nomReference,
  programme,
  reponsesNonDecrites,
} from './support/interfaces.mjs'

const SCHEMAS = CONTRAT.components.schemas
const API = programme(fichiersTs('api'))
const IHM = programme([...fichiersTs('api'), ...fichiersTs('contenu')])
const MARQUEES = interfacesMarquees(IHM)

/** Schéma référencé par un corps, directement ou comme élément d'une liste. */
function schemaDuCorps(contenu) {
  const schema = Object.values(contenu?.content ?? {})[0]?.schema
  return nomReference(schema) ?? nomReference(schema?.items)
}

/** Schémas des corps de requête et de réponse 2xx d'une opération du contrat. */
function schemasDeLOperation(operation) {
  const reussites = Object.entries(operation.responses ?? {}).filter(([code]) => code.startsWith('2'))
  return [operation.requestBody, ...reussites.map(([, reponse]) => reponse)].map(schemaDuCorps).filter(Boolean)
}

/** Schémas échangés par les appels, sans interface marquée qui les décrive. */
function schemasNonDecrits(appels, interfaces) {
  const decrits = new Set(interfaces.map(({ schema }) => schema))
  const manquants = appels.flatMap(({ methode, chemin }) =>
    correspondances(gabarit(chemin))
      .filter((entree) => entree.methodes.includes(methode))
      .flatMap((entree) => schemasDeLOperation(CONTRAT.paths[entree.chemin][methode]))
      .filter((schema) => !decrits.has(schema))
      .map((schema) => `${schema} (${methode.toUpperCase()} ${chemin})`),
  )
  return [...new Set(manquants)]
}

test('chaque interface marquée suit son schéma', () => {
  assert.ok(MARQUEES.length > 50, 'interfaces marquées introuvables')
  assert.deepEqual(ecartsDeContrat(IHM, SCHEMAS), [])
})

test('chaque corps échangé par un appel de l’IHM est décrit par une interface marquée', () => {
  const appels = appelsDirects(sourcesApi())
  assert.ok(appels.length > 20, 'aucun appel trouvé dans src/api')
  assert.deepEqual(schemasNonDecrits(appels, MARQUEES), [])
})

test('chaque type de réponse attendu par un appel est une interface marquée', () => {
  assert.deepEqual(reponsesNonDecrites(API), [])
})

test('un schéma a au plus une interface complète, les autres vues sont déclarées réduites', () => {
  assert.deepEqual(doublons(MARQUEES), [])
})

test('une propriété renommée dans le contrat est détectée', () => {
  const alerte = SCHEMAS.AlerteVue.properties
  const { titre, ...autres } = alerte
  const renomme = { ...SCHEMAS, AlerteVue: { ...SCHEMAS.AlerteVue, properties: { ...autres, intitule: titre } } }
  const ecarts = ecartsDeContrat(IHM, renomme)
  assert.deepEqual(ecarts, ['client.ts : AlerteVue.titre : propriété absente du contrat'])
})

test('un type divergent, un schéma disparu et un schéma imbriqué remplacé sont détectés', () => {
  const fictif = programme([], {
    '/fictif/modele.ts': [
      '/** Élément (schéma `Projet`). */',
      'export interface Cite { id: number; nom: string | null }',
      '/** Disparu (schéma `Disparu`). */',
      'export interface Perdu { id: string }',
      '/** Page (schéma `Resultats`). */',
      "export interface Page { elements: Cite[]; total: 'un' | 'deux'; message?: string | null }",
    ].join('\n'),
  })
  assert.deepEqual(ecartsDeContrat(fictif, SCHEMAS), [
    "modele.ts : Cite.id : type number dans l'IHM, string dans le contrat",
    'modele.ts : Perdu : schéma Disparu absent du contrat',
    "modele.ts : Page.elements[] : schéma Projet dans l'IHM, Element1 dans le contrat",
    "modele.ts : Page.total : type string dans l'IHM, integer dans le contrat",
  ])
})

test('le retrait d’une marque et une seconde interface complète sont détectés', () => {
  const sansAlerte = MARQUEES.filter(({ schema }) => schema !== 'AlerteVue')
  const manquants = schemasNonDecrits(appelsDirects(sourcesApi()), sansAlerte)
  assert.ok(manquants.some((manquant) => manquant.startsWith('AlerteVue (GET /api/v1/alertes')), manquants.join('\n'))

  const double = programme([], {
    '/fictif/appel.ts': [
      'export interface NonMarquee { id: string }',
      'declare function appelerApi<T>(chemin: string): Promise<T>',
      'export const lire = () => appelerApi<NonMarquee[]>("/api/v1/alertes")',
    ].join('\n'),
  })
  assert.deepEqual(reponsesNonDecrites(double), ['appel.ts : NonMarquee[]'])
  assert.deepEqual(doublons([...MARQUEES, { schema: 'AlerteVue', nom: 'Copie', fichier: 'copie.ts', reduite: false }]), [
    'AlerteVue → client.ts : AlerteVue, copie.ts : Copie',
  ])
})
