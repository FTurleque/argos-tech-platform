// Garde des vues (ACC-07-S1, ACC-07-S5, ACC-08-S3, ACC-09-S4, ACC-09-S6, ACC-09-S7).
// Les routes réelles sont lues dans src/router.ts : seules les deux pages d'« À propos » (« ARGOS en bref » et le
// guide), la connexion et l'écran de refus sont publiques (AFF-10-S6).
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { decisionExpiration, decisionGarde } from '../src/session/garde.ts'
import { ROUTES } from './support/routes.mjs'

test('seules les pages d’« À propos », la connexion et l’écran de refus sont publiques', () => {
  assert.equal(ROUTES.length, 26, 'routes lues dans router.ts')
  assert.deepEqual(ROUTES.filter((route) => route.publique).map((route) => route.name).sort(), ['a-propos', 'compte-non-cree', 'connexion', 'guide'])
  const routeur = readFileSync(new URL('../src/router.ts', import.meta.url), 'utf8')
  assert.match(routeur, /publique \? \{ path, name, component, meta: \{ public: true \} \} : \{ path, name, component \}/,
    'seules les vues publiques portent meta.public')
})

test('ACC-07-S1 : sans session, toute vue protégée mène à l’écran de connexion avec la vue en retour', () => {
  for (const route of ROUTES.filter((candidate) => !candidate.publique)) {
    assert.deepEqual(
      decisionGarde({ publique: false, connecte: false, compteNonCree: false, chemin: route.path }),
      { type: 'connexion', retour: route.path },
      route.name,
    )
  }
})

test('ACC-07-S5 : « À propos », qui donne l’état du serveur, s’affiche sans session', () => {
  assert.deepEqual(decisionGarde({ publique: true, connecte: false, compteNonCree: false, chemin: '/a-propos' }), { type: 'afficher' })
})

test('ACC-07-S6 : l’adresse racine mène à « Ma veille », que la connexion rend en retour', () => {
  const routeur = readFileSync(new URL('../src/router.ts', import.meta.url), 'utf8')
  assert.match(routeur, /\{ path: '\/', redirect: '\/veille' \}/)
  assert.deepEqual(decisionGarde({ publique: false, connecte: false, compteNonCree: false, chemin: '/veille' }),
    { type: 'connexion', retour: '/veille' })
})

test('ACC-09-S4 : compte non créé → vues protégées inaccessibles, écran de refus', () => {
  assert.deepEqual(decisionGarde({ publique: false, connecte: true, compteNonCree: true, chemin: '/affichage' }), { type: 'compte-non-cree' })
  assert.deepEqual(decisionGarde({ publique: true, connecte: true, compteNonCree: true, chemin: '/compte-non-cree' }), { type: 'afficher' })
})

test('session ouverte et compte créé : la vue s’affiche', () => {
  assert.deepEqual(decisionGarde({ publique: false, connecte: true, compteNonCree: false, chemin: '/alertes' }), { type: 'afficher' })
})

test('ACC-08-S3, ACC-09-S6 : une session expirée ouvre la connexion avec la vue protégée en retour et laisse une vue publique affichée', () => {
  for (const route of ROUTES.filter((candidate) => candidate.name !== 'compte-non-cree')) {
    const attendu = route.publique ? { type: 'afficher' } : { type: 'connexion', retour: route.path }
    assert.deepEqual(decisionExpiration({ publique: route.publique, refusDeCompte: false, chemin: route.path }), attendu, route.name)
  }
})

test('ACC-09-S7 : une session expirée sur l’écran de refus ouvre la connexion sans vue en retour', () => {
  assert.deepEqual(decisionExpiration({ publique: true, refusDeCompte: true, chemin: '/compte-non-cree' }), { type: 'connexion' })
})

test('ACC-08-S3 : le passage à l’état expiré déclenche la décision dans installerSession', () => {
  // Constat E2E : un renouvellement refusé laissait la vue protégée affichée, sans l'état expiré.
  const session = readFileSync(new URL('../src/session/session.ts', import.meta.url), 'utf8')
  const suivi = session.indexOf("if (etat !== 'EXPIREE') return")
  assert.ok(suivi > session.indexOf('export function installerSession'), 'suivi de l’état branché par installerSession')
  assert.ok(session.indexOf('decisionExpiration(', suivi) > suivi, 'décision de la garde appliquée à la vue courante')
})
