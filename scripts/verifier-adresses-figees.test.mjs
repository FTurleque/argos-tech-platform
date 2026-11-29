// Tests du contrôle des adresses locales figées (scripts/verifier-adresses-figees.mjs) : NOT-07-S4.
// Exécution : node --test scripts/*.test.mjs (aucune dépendance, aucun accès réseau).
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { adressesFigees } from './verifier-adresses-figees.mjs'

/** Dossier de bundle temporaire contenant `contenus` (chemin relatif → texte). */
function bundle(contexte, contenus) {
  const dossier = mkdtempSync(join(tmpdir(), 'argos-adresses-'))
  contexte.after(() => rmSync(dossier, { recursive: true, force: true }))
  for (const [chemin, texte] of Object.entries(contenus)) {
    mkdirSync(join(dossier, chemin, '..'), { recursive: true })
    writeFileSync(join(dossier, chemin), texte, 'utf8')
  }
  return dossier
}

test('une adresse de serveur local figée est trouvée, quelle que soit sa forme', (contexte) => {
  const dossier = bundle(contexte, {
    'assets/index.js': 'const a="http://localhost:8080";const b="http://127.0.0.1:8180/realms/argos";',
    'assets/autre.css': 'url(http://[::1]:9000/x)',
  })
  const trouvees = adressesFigees(dossier).map((ligne) => ligne.split(' : ')[1]).sort()
  assert.deepEqual(trouvees, ['127.0.0.1:8180', '[::1]:9000', 'localhost:8080'])
})

test('un bundle sans adresse locale, ou une mention sans port, ne produit aucun constat', (contexte) => {
  const dossier = bundle(contexte, {
    'index.html': '<script src="./assets/index.js"></script>',
    'assets/index.js': 'const redirection="http://127.0.0.1/argos/retour";const origine=window.location.origin;',
    'assets/police.woff2': 'localhost:8080',
  })
  assert.deepEqual(adressesFigees(dossier), [])
})
