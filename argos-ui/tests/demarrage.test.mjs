// Page servie avant que l'application soit montée : le démarrage attend la réponse du serveur (ACC-11), la page dit
// cette attente.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { runInNewContext } from 'node:vm'

test('avant le montage de l’application, la page annonce le démarrage', () => {
  const page = readFileSync(new URL('../index.html', import.meta.url), 'utf8')
  // `<output>` porte le rôle « status » : l'attente est annoncée aux lecteurs d'écran.
  assert.match(page, /<div id="app">\s*<output>Démarrage d’ARGOS…<\/output>\s*<\/div>/)
})

// Thème avant le premier rendu (AFF-12-S2) : un script classique de l'origine, chargé dans l'en-tête avant l'application,
// pose l'attribut `data-theme` d'après le thème du système, sans éclair de couleur ; aucun script en ligne, que la
// politique de sécurité du contenu du desktop refuserait.
test('AFF-12 : le thème du système est posé avant le premier rendu, par un script de l’origine', () => {
  const page = readFileSync(new URL('../index.html', import.meta.url), 'utf8')
  const entete = /<head>([\s\S]*?)<\/head>/.exec(page)[1]
  assert.match(entete, /<script src="\.\/theme-initial\.js"><\/script>/)
  assert.doesNotMatch(page, /<script(?![^>]*\bsrc=)[^>]*>/, 'aucun script en ligne')
  assert.ok(page.indexOf('theme-initial.js') < page.indexOf('/src/main.ts'), 'thème posé avant le chargement de l’application')

  const script = readFileSync(new URL('../public/theme-initial.js', import.meta.url), 'utf8')
  for (const [sombre, attendu] of [[true, 'sombre'], [false, 'clair']]) {
    const attributs = {}
    const requetes = []
    const fenetre = {
      matchMedia: (requete) => {
        requetes.push(requete)
        return { matches: sombre }
      },
    }
    const documentFactice = { documentElement: { setAttribute: (nom, valeur) => { attributs[nom] = valeur } } }
    runInNewContext(script, { window: fenetre, document: documentFactice })
    assert.deepEqual(attributs, { 'data-theme': attendu })
    assert.deepEqual(requetes, ['(prefers-color-scheme: dark)'])
  }
})
