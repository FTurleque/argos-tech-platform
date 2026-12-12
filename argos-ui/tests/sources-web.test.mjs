// Présentation de la page « Sources » (WEB-08) : libellés, thème envoyé, annonce et messages d'échec. Module pur testé
// directement ; la page est testée par tests/vues/sources-web.spec.ts.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import {
  annonceRangement,
  libelleEtatSource,
  libellePortee,
  messageErreurSources,
  nombreDeSources,
  nomSource,
  provenanceTheme,
  remplacerSource,
  sourcesDuTheme,
  themeSaisi,
  themesDesSources,
} from '../src/contenu/sources-web.ts'

const SOURCE = { id: 'a', portee: 'PERSONNELLE', libelle: 'Blog Java', adresse: 'https://exemple.org/a.xml', etat: 'ACTIVE', theme: 'Java' }

test('portées et états : libellés français, valeur du serveur telle quelle si inconnue', () => {
  assert.equal(libellePortee('PERSONNELLE'), 'Personnelle')
  assert.equal(libellePortee('ESPACE'), 'Espace')
  assert.equal(libellePortee('AUTRE'), 'AUTRE')
  assert.equal(libelleEtatSource('ACTIVE'), 'Active')
  assert.equal(libelleEtatSource('EN_ERREUR'), 'En erreur')
  assert.equal(libelleEtatSource('PAUSE'), 'PAUSE')
})

test('nom d’une source : son libellé, à défaut son adresse', () => {
  assert.equal(nomSource(SOURCE), 'Blog Java')
  assert.equal(nomSource({ ...SOURCE, libelle: '   ' }), SOURCE.adresse)
  assert.equal(nomSource({ ...SOURCE, libelle: null }), SOURCE.adresse)
})

test('thème saisi : sans blancs de bord, nul quand il est vide (retrait du thème)', () => {
  assert.equal(themeSaisi('  Cloud  '), 'Cloud')
  assert.equal(themeSaisi('   '), null)
  assert.equal(themeSaisi(''), null)
})

test('WEB-11 : provenance du thème, absente sans thème ou quand le serveur ne la donne pas', () => {
  assert.equal(provenanceTheme({ theme: 'Java', themeAutomatique: true }), 'Thème automatique')
  assert.equal(provenanceTheme({ theme: 'Java', themeAutomatique: false }), 'Thème choisi')
  assert.equal(provenanceTheme({ theme: null, themeAutomatique: false }), null)
  assert.equal(provenanceTheme({ theme: 'Java' }), null)
})

test('remplacement et annonce après un rangement', () => {
  const autre = { ...SOURCE, id: 'b', theme: null }
  const modifiee = { ...SOURCE, theme: 'Cloud' }
  assert.deepEqual(remplacerSource([SOURCE, autre], modifiee), [modifiee, autre])
  assert.equal(annonceRangement(modifiee), 'Blog Java : rangée dans « Cloud ».')
  assert.equal(annonceRangement({ ...modifiee, themeAutomatique: false }), 'Blog Java : rangée dans « Cloud » (thème choisi).')
  assert.equal(annonceRangement({ ...SOURCE, theme: null }), 'Blog Java : sans thème.')
})

test('messages d’échec : refus du serveur tel quel, autres statuts traduits', () => {
  assert.equal(messageErreurSources(400, 'Thème trop long.'), 'Thème trop long.')
  assert.equal(messageErreurSources(401, 'x'), 'Connectez-vous pour gérer vos sources.')
  assert.match(messageErreurSources(403, 'x'), /Accès refusé/)
  assert.match(messageErreurSources(404, 'x'), /n’existe plus/)
  assert.match(messageErreurSources(429, 'x'), /Trop de demandes/)
  assert.equal(messageErreurSources(500, 'x'), 'Le serveur a répondu 500.')
  assert.equal(messageErreurSources(undefined, 'Serveur ARGOS injoignable'), 'Serveur ARGOS injoignable')
})

test('SUJ-13-S3 : thèmes rangés avec leur nombre de sources, par ordre alphabétique, sans les sources sans thème', () => {
  const sources = [
    { ...SOURCE, id: 'a', theme: 'IA' },
    { ...SOURCE, id: 'b', theme: 'Java' },
    { ...SOURCE, id: 'c', theme: 'IA' },
    { ...SOURCE, id: 'd', theme: null },
  ]
  assert.deepEqual(themesDesSources(sources), [
    { theme: 'IA', sources: 2 },
    { theme: 'Java', sources: 1 },
  ])
  assert.deepEqual(sourcesDuTheme(sources, 'IA').map((source) => source.id), ['a', 'c'])
  assert.equal(sourcesDuTheme(sources, null).length, 4)
  assert.equal(nombreDeSources(1), '1 source')
  assert.equal(nombreDeSources(2), '2 sources')
})

test('WEB-08 : deux thèmes qui ne diffèrent que par la casse n’en font qu’un, sous la plus petite écriture', () => {
  const sources = [
    { ...SOURCE, id: 'a', theme: 'java' },
    { ...SOURCE, id: 'b', theme: 'Java' },
    { ...SOURCE, id: 'c', theme: 'JAVA' },
    { ...SOURCE, id: 'd', theme: 'écologie' },
    { ...SOURCE, id: 'e', theme: 'Écologie' },
    { ...SOURCE, id: 'f', theme: null },
  ]
  // Majuscules avant minuscules, quel que soit l'ordre des sources : min(theme COLLATE "C") côté serveur.
  const attendus = [
    { theme: 'Écologie', sources: 2 },
    { theme: 'JAVA', sources: 3 },
  ]
  assert.deepEqual(themesDesSources(sources), attendus)
  assert.deepEqual(themesDesSources([...sources].reverse()), attendus)
  for (const ecriture of ['Java', 'java', 'JAVA', 'jAVA']) {
    assert.deepEqual(sourcesDuTheme(sources, ecriture).map((source) => source.id), ['a', 'b', 'c'])
  }
  assert.deepEqual(sourcesDuTheme(sources, 'ÉCOLOGIE').map((source) => source.id), ['d', 'e'])
  assert.deepEqual(sourcesDuTheme(sources, 'Jav'), [])
})
