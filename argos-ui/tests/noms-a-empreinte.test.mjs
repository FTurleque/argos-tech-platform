// Le serveur laisse garder un an les fichiers de /assets/ (ACC-26, changement mettre-en-cache-les-fichiers-de-l-ihm) :
// chacun doit porter dans son nom l'empreinte de son contenu. Vite la pose sur ce qu'il construit, sauf réglage contraire ;
// un fichier de public/ est copié tel quel, et le serveur le fait revalider. Les noms du build réel sont contrôlés par
// bundle.test.mjs.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { existsSync, readdirSync, readFileSync, statSync } from 'node:fs'

const lire = (chemin) => readFileSync(new URL(chemin, import.meta.url), 'utf8')

test('ACC-26-S2 : aucun fichier sans empreinte n’arrive sous assets/', () => {
  assert.equal(existsSync(new URL('../public/assets', import.meta.url)), false, 'public/assets serait copié sans empreinte')
  assert.doesNotMatch(lire('../vite.config.ts'), /(entry|chunk|asset)FileNames/, 'nom de fichier construit fixé à la main')
})

test('ACC-26-S2 : aucune route de l’API ne répond sous /assets/', () => {
  const routes = Object.keys(JSON.parse(lire('../src/api/openapi.json')).paths)
  assert.ok(routes.length > 0, 'contrat lu')
  assert.deepEqual(routes.filter((route) => route.startsWith('/assets')), [], 'sa réponse serait gardée un an')
})

test('ACC-26-S4 : le serveur fait revalider chaque fichier de public/, sans empreinte', () => {
  const filtre = lire('../../argos-server/src/main/java/io/argos/api/EnTetesCache.java')
  const cheminsRevalides = filtre.match(/CHEMINS_REVALIDES = Set\.of\(([^)]*)\)/)
  assert.ok(cheminsRevalides, 'liste des chemins revalidés du filtre')
  const dossier = new URL('../public/', import.meta.url)
  const fichiers = readdirSync(dossier, { recursive: true })
    .map((nom) => nom.replaceAll('\\', '/'))
    .filter((nom) => statSync(new URL(nom, dossier)).isFile())
  assert.ok(fichiers.length > 0, 'fichiers de public/ lus')
  for (const fichier of fichiers) {
    assert.ok(cheminsRevalides[1].includes(`"/${fichier}"`), `${fichier} garderait l’en-tête par défaut des ressources statiques`)
  }
})
