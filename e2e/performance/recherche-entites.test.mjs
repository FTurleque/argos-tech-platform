// Tests de la campagne de la recherche d'entités (ENT-21 ; changement filtrer-recherche-entites-en-base, tâche 1.1) :
// phase demandée, textes et chemins mesurés. Exécution : node --test e2e/performance/
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { RECHERCHES, operations, phaseDemandee } from './recherche-entites.mjs'

test('la phase est « avant » ou « apres », toute autre valeur est refusée', () => {
  assert.equal(phaseDemandee(['avant']), 'avant')
  assert.equal(phaseDemandee(['apres', 'autre']), 'apres')
  assert.equal(phaseDemandee([]), null)
  assert.equal(phaseDemandee(['après']), null)
})

test('chaque texte du plan de mesure a son opération, texte encodé et type transmis', () => {
  const mesurees = operations()
  assert.equal(mesurees.length, RECHERCHES.length)
  assert.deepEqual(mesurees.map((operation) => operation.chemin), [
    '/api/v1/entites?q=an',
    '/api/v1/entites?q=zygmunt',
    '/api/v1/entites?q=h%C3%A9l%C3%A8ne',
    '/api/v1/entites?q=an&type=PERSONNE',
  ])
  assert.equal(new Set(mesurees.map((operation) => operation.id)).size, mesurees.length)
  assert.ok(mesurees.every((operation) => operation.type === 'REST' && operation.utilisateur === 'alice'))
})
