// Page servie avant que l'application soit montée : le démarrage attend la réponse du serveur (ACC-11), la page dit
// cette attente.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

test('avant le montage de l’application, la page annonce le démarrage', () => {
  const page = readFileSync(new URL('../index.html', import.meta.url), 'utf8')
  assert.match(page, /<div id="app">\s*<p role="status">Démarrage d’ARGOS…<\/p>\s*<\/div>/)
})
