// Nombre de pages partagé par toutes les listes paginées de l'IHM (RP-1, AUD-QUA-35).
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readdirSync, readFileSync, statSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { nombrePages } from '../src/api/pagination.ts'

const SRC = join(resolve(dirname(fileURLToPath(import.meta.url)), '..'), 'src')

function sources(dossier) {
  return readdirSync(dossier).flatMap((nom) => {
    const chemin = join(dossier, nom)
    if (statSync(chemin).isDirectory()) return sources(chemin)
    return /\.(ts|vue)$/.test(nom) ? [chemin] : []
  })
}

test('nombre de pages : total nul, multiple de la taille, non multiple, taille nulle', () => {
  assert.equal(nombrePages(0, 20), 1)
  assert.equal(nombrePages(20, 20), 1)
  assert.equal(nombrePages(21, 20), 2)
  assert.equal(nombrePages(40, 20), 2)
  assert.equal(nombrePages(5, 0), 5)
  assert.equal(nombrePages(5, Number.NaN), 5)
  assert.equal(nombrePages(-3, 20), 1)
  assert.equal(nombrePages(Number.NaN, 20), 1)
})

test('aucun écran ne recalcule le nombre de pages', () => {
  const calculs = sources(SRC).filter((chemin) => /Math\.ceil\(/.test(readFileSync(chemin, 'utf8')) && !chemin.endsWith('pagination.ts'))
  assert.deepEqual(calculs, [])
})
