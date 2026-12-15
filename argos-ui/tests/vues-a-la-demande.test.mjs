// Vues rares chargées à la demande (AUD-PER-46, changement charger-vues-ihm-a-la-demande, design.md D1 et I-1) : les
// vues d'exploitation, des espaces, de la recherche, de l'aide et des réglages sont déclarées dans src/router.ts par une
// constante `const Vue = () => import('./views/Vue.vue')` ; toute autre vue y est importée statiquement et reste dans
// le paquet initial.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readdirSync, readFileSync } from 'node:fs'
import { ROUTES, vueDifferee } from './support/routes.mjs'

const ROUTEUR = readFileSync(new URL('../src/router.ts', import.meta.url), 'utf8')

const VUES_DIFFEREES = [
  'AffichageView', 'AProposView', 'EspacesView', 'EspaceView', 'GuideView', 'IntegriteImpactsView', 'RadarView',
  'RechercheView', 'ReglagesPosteView', 'SourcesOfficiellesView',
]

const VUES_INITIALES = [
  'AbonnementsView', 'ActualitesView', 'AlertesView', 'CompteNonCreeView', 'ConnexionView', 'GererActualiteView',
  'GererVeilleView', 'InventaireView', 'ProfilView', 'SignalView', 'SourcesWebView', 'VeilleView',
]

/** Noms des vues des routes, différées ou non, sans doublon et triés. */
function vues(differee) {
  return [...new Set(ROUTES.filter((route) => vueDifferee(route.composant) === differee).map((route) => route.composant))].sort()
}

test('AUD-PER-46 : les vues rares, et elles seules, sont chargées à la demande', () => {
  assert.deepEqual(vues(true), [...VUES_DIFFEREES].sort())
  assert.deepEqual(vues(false), [...VUES_INITIALES].sort())
})

test('AUD-PER-46 : chaque vue différée est une constante nommée comme elle, qui importe son fichier', () => {
  for (const vue of VUES_DIFFEREES) {
    assert.match(ROUTEUR, new RegExp(`^const ${vue} = \\(\\) => import\\('\\./views/${vue}\\.vue'\\)$`, 'm'), vue)
    assert.doesNotMatch(ROUTEUR, new RegExp(`^import ${vue} from`, 'm'), `${vue} importée statiquement`)
  }
})

test('AUD-PER-46 : chaque vue du paquet initial est importée statiquement', () => {
  for (const vue of VUES_INITIALES) {
    assert.match(ROUTEUR, new RegExp(`^import ${vue} from '\\./views/${vue}\\.vue'$`, 'm'), vue)
  }
})

test('AUD-PER-46 : une vue différée n’est importée statiquement par aucun fichier de src/', () => {
  const racine = new URL('../src/', import.meta.url)
  const sources = readdirSync(racine, { recursive: true }).filter((chemin) => /\.(?:ts|vue)$/.test(chemin))
  for (const chemin of sources) {
    const texte = readFileSync(new URL(chemin.replaceAll('\\', '/'), racine), 'utf8')
    for (const vue of VUES_DIFFEREES) {
      assert.doesNotMatch(texte, new RegExp(`^import \\w+ from '[./]*(?:views/)?${vue}\\.vue'`, 'm'), `${chemin} importe ${vue}`)
    }
  }
})

test('AUD-PER-46 : le suivi des échecs de chargement est posé avant la première navigation, qui ne les relance pas', () => {
  const main = readFileSync(new URL('../src/main.ts', import.meta.url), 'utf8')
  const suivi = main.indexOf('suivreChargementVues(router)')
  const navigation = main.indexOf("await router.replace(vue ?? (window.location.hash.slice(1) || '/')).catch(relancerSaufEchecDeChargement)")
  assert.ok(suivi > 0 && navigation > suivi, 'suivi posé avant la première navigation')
  assert.ok(navigation < main.indexOf('createApp(App)'), 'application montée après la première navigation')
})
