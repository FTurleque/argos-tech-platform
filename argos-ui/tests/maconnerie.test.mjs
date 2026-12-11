// Calcul du rangement en maçonnerie (AFF-08-S3, AFF-08-S5) : rangées fines couvertes par un élément, colonne d'un
// élément d'après sa position. Module pur, sans navigateur ; le composable est testé par tests/vues/maconnerie.spec.ts.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { HAUTEUR_RANGEE, rangColonne, rangeesOccupees } from '../src/mises-en-page/maconnerie.ts'

test('un élément couvre ses rangées, écart compris, la dernière entamée comprise', () => {
  assert.equal(HAUTEUR_RANGEE, 4)
  assert.equal(rangeesOccupees(100, 12), 28)
  assert.equal(rangeesOccupees(100.5, 12), 29)
  assert.equal(rangeesOccupees(101, 12), 29)
  // Un élément plus haut couvre plus de rangées : ceux du dessous se décalent (« Lire la suite », texte agrandi).
  assert.ok(rangeesOccupees(400, 12) > rangeesOccupees(200, 12))
})

test('un élément vide ou mesuré à tort couvre au moins une rangée', () => {
  assert.equal(rangeesOccupees(0, 0), 1)
  assert.equal(rangeesOccupees(-5, -3), 1)
})

test('la colonne est celle dont le début est le plus proche, colonnes égales ou inégales', () => {
  assert.equal(rangColonne(0, [300, 300, 300], 16), 0)
  assert.equal(rangColonne(316, [300, 300, 300], 16), 1)
  assert.equal(rangColonne(632, [300, 300, 300], 16), 2)
  // Gazette : une première colonne plus large.
  assert.equal(rangColonne(500, [480, 300, 300], 20), 1)
  assert.equal(rangColonne(800, [480, 300, 300], 20), 2)
  assert.equal(rangColonne(0, [], 0), 0)
})
