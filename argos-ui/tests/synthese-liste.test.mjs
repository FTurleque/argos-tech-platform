// Synthèse « N éléments » des écrans de recherche (entités, sujets, métiers, baromètres suivis).
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { syntheseListe } from '../src/contenu/synthese-liste.ts'

test('synthèse de liste : vide pour un total nul', () => {
  assert.equal(syntheseListe(0, 'entité', 'entités'), '')
})

test('synthèse de liste : singulier pour un élément, pluriel au-delà', () => {
  assert.equal(syntheseListe(1, 'entité', 'entités'), '1 entité')
  assert.equal(syntheseListe(2, 'baromètre suivi', 'baromètres suivis'), '2 baromètres suivis')
})

test('synthèse de liste : nombre au format français', () => {
  assert.equal(syntheseListe(1234, 'métier', 'métiers'), `${(1234).toLocaleString('fr-FR')} métiers`)
})
