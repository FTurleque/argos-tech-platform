// Tests du contrôle du budget du paquet initial de l'IHM (scripts/verifier-budget-ihm.mjs) : AUD-PER-46,
// changement charger-vues-ihm-a-la-demande (design.md D2, I-2).
// Exécution : node --test scripts/*.test.mjs (aucune dépendance, aucun accès réseau).
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { spawnSync } from 'node:child_process'
import { randomBytes } from 'node:crypto'
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join, relative } from 'node:path'
import { fileURLToPath } from 'node:url'
import { gzipSync } from 'node:zlib'
import {
  BUDGET_PAQUET_INITIAL,
  depassements,
  dossierSousLeCourant,
  EntreeInvalide,
  fichiersInitiaux,
  mesurerAssets,
  mesurerPaquetInitial,
} from './verifier-budget-ihm.mjs'

const SCRIPT = fileURLToPath(new URL('./verifier-budget-ihm.mjs', import.meta.url))

const PAGE = `<!doctype html>
<html lang="fr">
  <head>
    <script src="./theme-initial.js"></script>
    <script type="module" crossorigin src="./assets/index-abc.js"></script>
    <link rel="modulepreload" crossorigin href="./assets/partage-def.js">
    <link rel="stylesheet" crossorigin href="./assets/index-ghi.css">
    <link rel="icon" href="./favicon.ico">
  </head>
  <body><div id="app"></div></body>
</html>`

/** Dossier construit temporaire contenant `contenus` (chemin relatif → texte ou octets). */
function construit(contexte, contenus) {
  const dossier = mkdtempSync(join(tmpdir(), 'argos-budget-'))
  contexte.after(() => rmSync(dossier, { recursive: true, force: true }))
  for (const [chemin, contenu] of Object.entries(contenus)) {
    mkdirSync(join(dossier, chemin, '..'), { recursive: true })
    writeFileSync(join(dossier, chemin), contenu)
  }
  return dossier
}

/** Paquet conforme : la page, ses quatre fichiers cités et un morceau différé que la page ne cite pas. */
function paquetConforme(contexte, differe = 'export default 1') {
  return construit(contexte, {
    'index.html': PAGE,
    'theme-initial.js': 'document.documentElement.dataset.theme = "clair"',
    'assets/index-abc.js': 'import "./partage-def.js"; console.log("entrée")',
    'assets/partage-def.js': 'export const partage = 1',
    'assets/index-ghi.css': 'body { margin: 0 }',
    'assets/RechercheView-jkl.js': differe,
    'favicon.ico': 'icone',
  })
}

/** Lance le script depuis `courant` (par défaut le parent de `dossier`), le dossier construit donné relativement. */
function lancer(dossier, courant = dossier === undefined ? undefined : dirname(dossier)) {
  const argumentsScript = dossier === undefined ? [SCRIPT] : [SCRIPT, relative(courant, dossier)]
  return spawnSync(process.execPath, argumentsScript, { encoding: 'utf8', cwd: courant })
}

test('le paquet initial est le script d’entrée, ses préchargements, ses feuilles de style et les scripts de la page', () => {
  assert.deepEqual(fichiersInitiaux(PAGE), ['theme-initial.js', 'assets/index-abc.js', 'assets/partage-def.js', 'assets/index-ghi.css'])
})

test('une adresse externe n’est pas un fichier du dossier construit ; une adresse absolue s’y rapporte', () => {
  const page = '<script src="https://exemple.org/externe.js"></script><link rel="stylesheet" href="//cdn.exemple.org/a.css">'
    + '<script type="module" src="/assets/entree.js"></script>'
  assert.deepEqual(fichiersInitiaux(page), ['assets/entree.js'])
})

test('les imports statiques des scripts cités sont comptés, même sans préchargement ; les imports dynamiques non', (contexte) => {
  const dossier = construit(contexte, {
    'index.html': '<script type="module" src="./assets/index.js"></script>',
    // Ni une chaîne exportée ni une expression `import.meta` suivie d'une chaîne ne sont des importations.
    'assets/index.js': 'import{a as b}from"./partage.js";import"./effet.js";const vue=()=>import("./Vue.js");export{b,vue};'
      + 'export const lien="./Vue.js";const base=import.meta.env.BASE_URL+"./Vue.js"',
    'assets/partage.js': 'import"./profond.js";export const a=1',
    'assets/effet.js': 'document.title="ARGOS"',
    'assets/profond.js': 'export{}from"./partage.js"',
    'assets/Vue.js': 'x'.repeat(10_000),
  })
  const chemins = mesurerPaquetInitial(dossier).fichiers.map((fichier) => fichier.chemin)
  assert.deepEqual(chemins, ['assets/index.js', 'assets/partage.js', 'assets/profond.js', 'assets/effet.js'])
})

test('le dossier construit se résout sous le dossier courant, jamais au-dessus ni ailleurs', (contexte) => {
  const courant = construit(contexte, { 'dist/index.html': PAGE })
  assert.equal(dossierSousLeCourant('dist', courant), join(courant, 'dist'))
  assert.equal(dossierSousLeCourant(join(courant, 'dist'), courant), join(courant, 'dist'))
  assert.throws(() => dossierSousLeCourant('..', courant), EntreeInvalide)
  assert.throws(() => dossierSousLeCourant(join('dist', '..', '..', 'autre'), courant), EntreeInvalide)
  assert.throws(() => dossierSousLeCourant(`${courant}-voisin`, courant), EntreeInvalide)
  assert.throws(() => dossierSousLeCourant('.', courant), EntreeInvalide)
})

test('un import statique introuvable est une entrée invalide', (contexte) => {
  const dossier = construit(contexte, {
    'index.html': '<script type="module" src="./assets/index.js"></script>',
    'assets/index.js': 'import{a}from"./absent.js";console.log(a)',
  })
  assert.throws(() => mesurerPaquetInitial(dossier), EntreeInvalide)
})

test('la mesure additionne les tailles brutes et compressées (gzip niveau 9) des fichiers cités, différés exclus', (contexte) => {
  const dossier = paquetConforme(contexte, 'x'.repeat(50_000))
  const mesure = mesurerPaquetInitial(dossier)
  assert.deepEqual(mesure.fichiers.map((fichier) => fichier.chemin), fichiersInitiaux(PAGE))
  const attendu = ['document.documentElement.dataset.theme = "clair"', 'import "./partage-def.js"; console.log("entrée")',
    'export const partage = 1', 'body { margin: 0 }']
  assert.equal(mesure.brut, attendu.reduce((total, texte) => total + Buffer.byteLength(texte), 0))
  assert.equal(mesure.compresse, attendu.reduce((total, texte) => total + gzipSync(texte, { level: 9 }).length, 0))
})

test('un fichier cité dont le nom commence par deux points est mesuré ; un fichier hors du dossier est refusé', (contexte) => {
  const dossier = construit(contexte, { 'index.html': '<script src="./..entree.js"></script>', '..entree.js': 'export {}' })
  assert.deepEqual(mesurerPaquetInitial(dossier).fichiers.map((fichier) => fichier.chemin), ['..entree.js'])
  const dehors = construit(contexte, { 'site/index.html': '<script src="../dehors.js"></script>', 'dehors.js': 'export {}' })
  assert.throws(() => mesurerPaquetInitial(join(dehors, 'site')), EntreeInvalide)
})

test('la taille de dist/assets compte tous ses fichiers, différés compris', (contexte) => {
  const dossier = paquetConforme(contexte)
  assert.deepEqual(mesurerAssets(dossier), { fichiers: 4, octets: [
    'import "./partage-def.js"; console.log("entrée")', 'export const partage = 1', 'body { margin: 0 }', 'export default 1',
  ].reduce((total, texte) => total + Buffer.byteLength(texte), 0) })
})

test('un dépassement est signalé pour chaque grandeur qui excède son budget', () => {
  const budget = { brut: 100, compresse: 50 }
  assert.deepEqual(depassements({ brut: 100, compresse: 50 }, budget), [])
  assert.deepEqual(depassements({ brut: 101, compresse: 50 }, budget), ['brut : 101 octets pour un budget de 100'])
  assert.deepEqual(depassements({ brut: 100, compresse: 51 }, budget), ['compressé : 51 octets pour un budget de 50'])
})

test('le budget est un nombre entier positif d’octets, brut et compressé', () => {
  for (const valeur of [BUDGET_PAQUET_INITIAL.brut, BUDGET_PAQUET_INITIAL.compresse]) {
    assert.ok(Number.isSafeInteger(valeur) && valeur > 0, String(valeur))
  }
  assert.ok(BUDGET_PAQUET_INITIAL.compresse < BUDGET_PAQUET_INITIAL.brut)
})

test('un paquet conforme sort avec le code 0 et affiche ses mesures, différés exclus', (contexte) => {
  const resultat = lancer(paquetConforme(contexte, 'x'.repeat(BUDGET_PAQUET_INITIAL.brut + 1)))
  assert.equal(resultat.status, 0, resultat.stderr)
  assert.match(resultat.stdout, /Paquet initial : \d+ octets bruts, \d+ compressés/)
  assert.match(resultat.stdout, /assets\/ : \d+ octets en 4 fichiers/)
})

test('un paquet initial qui dépasse le budget sort avec le code 1 et une ligne ERREUR qui cite mesures et budget', (contexte) => {
  // Octets aléatoires : le fichier dépasse le budget brut comme le budget compressé.
  const dossier = paquetConforme(contexte)
  writeFileSync(join(dossier, 'assets/index-abc.js'), randomBytes(BUDGET_PAQUET_INITIAL.brut + 1))
  const resultat = lancer(dossier)
  assert.equal(resultat.status, 1)
  assert.match(resultat.stderr, /^ERREUR /m)
  assert.match(resultat.stderr, new RegExp(`brut : \\d+ octets pour un budget de ${BUDGET_PAQUET_INITIAL.brut}`))
  assert.match(resultat.stderr, new RegExp(`compressé : \\d+ octets pour un budget de ${BUDGET_PAQUET_INITIAL.compresse}`))
  assert.match(resultat.stderr, /porteur/)
})

test('un dossier, une page ou un fichier cité absent sort avec le code 2', (contexte) => {
  assert.equal(lancer().status, 2, 'dossier non donné')
  assert.equal(lancer(join(tmpdir(), 'argos-budget-absent-0d1e')).status, 2, 'dossier absent')
  assert.equal(lancer(construit(contexte, { 'assets/index-abc.js': '1' })).status, 2, 'index.html absent')
  const sansFichierCite = construit(contexte, { 'index.html': PAGE, 'theme-initial.js': '1', 'assets/index-abc.js': '1' })
  const resultat = lancer(sansFichierCite)
  assert.equal(resultat.status, 2, 'fichier cité absent')
  assert.match(resultat.stderr, /partage-def\.js/)
})

test('un dossier construit hors du dossier courant n’est pas lu et sort avec le code 2', (contexte) => {
  const courant = construit(contexte, { 'lisez-moi.txt': 'dossier courant' })
  const resultat = lancer(paquetConforme(contexte), courant)
  assert.equal(resultat.status, 2, resultat.stdout)
  assert.match(resultat.stderr, /hors du dossier courant/)
  assert.doesNotMatch(resultat.stdout, /Paquet initial/)
})
