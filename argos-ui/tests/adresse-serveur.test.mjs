// Adresse du serveur appelée par l'IHM (NOT-07, securiser-publication-desktop) : le client desktop la fournit par le
// pont ; hors du desktop, la règle de VITE_ARGOS_API_URL s'applique.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { resoudreAdresseServeur } from '../src/api/adresse-serveur.ts'

const ORIGINE = 'https://argos.exemple.fr'
const DEVELOPPEMENT = 'http://localhost:8080'
const PONT = 'https://serveur.poste.fr'

test('NOT-07-S1 : dans le desktop, l’adresse du pont l’emporte sur celle fixée au build', () => {
  for (const configuree of [undefined, '', 'https://autre.exemple.fr']) {
    assert.equal(resoudreAdresseServeur({ pont: PONT, configuree, developpement: DEVELOPPEMENT, origine: ORIGINE }), PONT)
  }
  assert.equal(resoudreAdresseServeur({ pont: `${PONT}/`, configuree: undefined, developpement: undefined, origine: ORIGINE }), PONT)
})

test('hors du desktop ou pont sans adresse : règle de VITE_ARGOS_API_URL inchangée', () => {
  for (const pont of [undefined, '']) {
    assert.equal(resoudreAdresseServeur({ pont, configuree: '', developpement: DEVELOPPEMENT, origine: ORIGINE }), ORIGINE)
    assert.equal(
      resoudreAdresseServeur({ pont, configuree: 'https://autre.exemple.fr/', developpement: DEVELOPPEMENT, origine: ORIGINE }),
      'https://autre.exemple.fr',
    )
    assert.equal(resoudreAdresseServeur({ pont, configuree: undefined, developpement: DEVELOPPEMENT, origine: ORIGINE }), DEVELOPPEMENT)
  }
})

test('build de production sans variable ni pont : origine de la page, jamais une adresse localhost', () => {
  assert.equal(resoudreAdresseServeur({ pont: undefined, configuree: undefined, developpement: undefined, origine: ORIGINE }), ORIGINE)
})

test('client.ts lit l’adresse du pont et réserve le serveur local au build de développement', () => {
  const source = readFileSync(new URL('../src/api/client.ts', import.meta.url), 'utf8')
  assert.match(source, /pont: window\.argosDesktop\?\.serveur\?\.apiUrl/)
  assert.match(source, /import\.meta\.env\.DEV \? 'http:\/\/localhost:8080' : undefined/)
  const mentions = source.match(/localhost/g)?.length
  assert.equal(mentions, 2, 'une seule adresse localhost, sous la condition de développement, et son commentaire')
})
