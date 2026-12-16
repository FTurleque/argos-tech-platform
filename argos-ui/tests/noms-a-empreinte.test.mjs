// Le serveur laisse garder un an les fichiers de /assets/ (ACC-26, changement mettre-en-cache-les-fichiers-de-l-ihm) :
// chacun doit porter dans son nom l'empreinte de son contenu. Vite la pose sur ce qu'il construit, sauf réglage contraire ;
// un fichier de public/ est copié tel quel.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { existsSync, readFileSync } from 'node:fs'

test('ACC-26-S2 : aucun fichier sans empreinte n’arrive sous assets/', () => {
  assert.equal(existsSync(new URL('../public/assets', import.meta.url)), false, 'public/assets serait copié sans empreinte')
  const configuration = readFileSync(new URL('../vite.config.ts', import.meta.url), 'utf8')
  assert.doesNotMatch(configuration, /(entry|chunk|asset)FileNames/, 'nom de fichier construit fixé à la main')
})
