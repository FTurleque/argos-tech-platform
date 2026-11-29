// Libellés de l'alimentation d'un projet : issues de la collecte immédiate de l'activité (PIN-06, PIN-07) et des
// imports d'inventaire (INV-15-S5), lus sans navigateur ni réseau.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { libelleCollecte, libelleImport } from '../src/contenu/alimentation.ts'

test('PIN-07-S1 : la collecte refusée pour un propriétaire non admis a son libellé', () => {
  assert.equal(
    libelleCollecte('NON_ADMIS'),
    'Collecte refusée : le propriétaire du dépôt n’est pas admis par l’exploitant de la plateforme.',
  )
})

test('INV-15-S5 : l’import refusé pour un propriétaire non admis affiche le motif du serveur', () => {
  const libelle = libelleImport({
    status: 'REJECTED',
    origin: null,
    components: 0,
    ignored: 0,
    reason: 'propriétaire non admis pour GITHUB : autre',
  })
  assert.match(libelle, /motif : propriétaire non admis pour GITHUB : autre/)
})
