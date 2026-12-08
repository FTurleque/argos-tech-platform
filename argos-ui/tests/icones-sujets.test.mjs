// Jeu d'icônes des sujets (SUJ-07, SUJ-01-S3) : les noms d'icône que le serveur accepte dans une fiche
// (`argos-server/src/main/resources/catalog/icones-sujets.json`, lu par le validateur du catalogue) sont exactement
// ceux que l'IHM sait dessiner. Chaque icône est un dessin neutre, local à l'IHM : aucune adresse, aucune image.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { ICONE_DE_REPLI, ICONES_SUJETS, tracesIcone } from '../src/mises-en-page/icones-sujets.ts'

const RACINE_DEPOT = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..')
const NOMS_DU_SERVEUR = JSON.parse(
  readFileSync(join(RACINE_DEPOT, 'argos-server', 'src', 'main', 'resources', 'catalog', 'icones-sujets.json'), 'utf8'),
)

test('SUJ-07 : le jeu d’icônes de l’IHM porte les mêmes noms que la liste partagée avec le validateur du serveur', () => {
  assert.ok(NOMS_DU_SERVEUR.length >= 6, 'liste du serveur vide ou illisible')
  assert.deepEqual(Object.keys(ICONES_SUJETS).sort(), [...NOMS_DU_SERVEUR].sort())
})

test('SUJ-07 : chaque icône a au moins un tracé, fait de commandes de tracé et de nombres seulement', () => {
  for (const [nom, traces] of Object.entries(ICONES_SUJETS)) {
    assert.ok(traces.length > 0, `${nom} : aucun tracé`)
    for (const trace of traces) assert.match(trace, /^[MmLlHhVvCcSsQqTtAaZz0-9\s.,-]+$/, `${nom} : ${trace}`)
  }
})

test('une icône inconnue de cette IHM (fiche d’un serveur plus récent) prend l’icône de repli, qui existe', () => {
  assert.ok(Object.hasOwn(ICONES_SUJETS, ICONE_DE_REPLI))
  assert.deepEqual(tracesIcone('inconnue'), ICONES_SUJETS[ICONE_DE_REPLI])
  assert.deepEqual(tracesIcone('constructor'), ICONES_SUJETS[ICONE_DE_REPLI])
  assert.deepEqual(tracesIcone('film'), ICONES_SUJETS.film)
})
