// Captures du guide utilisateur (APR-02-S1, APR-02-S5) : chaque rubrique a sa capture, chaque capture livrée est citée
// par une rubrique, et toutes sont des images WebP de 1440 × 900 produites par e2e/captures/guide.spec.ts.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readdirSync, readFileSync } from 'node:fs'
import { RUBRIQUES_GUIDE } from '../src/contenu/guide.ts'

const DOSSIER = new URL('../src/assets/guide/', import.meta.url)
const LIVREES = readdirSync(DOSSIER).filter((nom) => nom.endsWith('.webp')).sort()

/** Largeur et hauteur d'une image WebP, lues dans son en-tête (formats VP8, VP8L et VP8X). */
function dimensionsWebp(octets) {
  assert.equal(octets.toString('ascii', 0, 4), 'RIFF')
  assert.equal(octets.toString('ascii', 8, 12), 'WEBP')
  const format = octets.toString('ascii', 12, 16)
  if (format === 'VP8X') return [1 + octets.readUIntLE(24, 3), 1 + octets.readUIntLE(27, 3)]
  if (format === 'VP8L') {
    const bits = octets.readUInt32LE(21)
    return [(bits & 0x3fff) + 1, ((bits >> 14) & 0x3fff) + 1]
  }
  return [octets.readUInt16LE(26) & 0x3fff, octets.readUInt16LE(28) & 0x3fff]
}

test('chaque rubrique du guide a sa capture, et chaque capture livrée est citée', () => {
  const citees = RUBRIQUES_GUIDE.map((rubrique) => rubrique.capture.fichier).sort()
  assert.equal(new Set(citees).size, citees.length, 'une capture par rubrique, sans doublon')
  assert.deepEqual(LIVREES, citees)
})

test('chaque capture a un texte alternatif et une légende', () => {
  for (const rubrique of RUBRIQUES_GUIDE) {
    assert.ok(rubrique.capture.alternative.length > 20, rubrique.id)
    assert.ok(rubrique.capture.legende.length > 0, rubrique.id)
    assert.ok(rubrique.etapes.length > 0, `${rubrique.id} : actions pas à pas`)
  }
})

test('les captures sont des images WebP de 1440 × 900', () => {
  for (const nom of LIVREES) assert.deepEqual(dimensionsWebp(readFileSync(new URL(nom, DOSSIER))), [1440, 900], nom)
})
