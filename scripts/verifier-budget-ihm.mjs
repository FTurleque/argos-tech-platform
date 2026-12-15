#!/usr/bin/env node
// Contrôle du budget du paquet initial de l'IHM construite (AUD-PER-46, changement charger-vues-ihm-a-la-demande,
// design.md D2 et I-2) : le paquet initial est l'ensemble des fichiers que `index.html` cite et que le navigateur
// télécharge au premier affichage (scripts, préchargements `modulepreload`, feuilles de style) ; les morceaux des vues
// chargées à la demande n'en font pas partie. Sa taille brute et sa taille compressée par gzip au niveau 9 ne dépassent
// pas BUDGET_PAQUET_INITIAL. Le script affiche aussi la taille totale de `assets/`. Exécuté par le job `ihm` de
// .github/workflows/integration-continue.yml après `npm run build`.
// Budget : taille mesurée après le découpage des vues, plus 10 %, arrondie à l'octet supérieur ; il n'est relevé que sur
// décision du porteur du projet (décision du 2026-12-15, arc42 §8.10).
// Usage : node scripts/verifier-budget-ihm.mjs <dossier construit, argos-ui/dist>
// Codes de sortie : 0 paquet initial dans le budget, 1 budget dépassé, 2 dossier, index.html ou fichier cité absent.
import { existsSync, readdirSync, readFileSync, statSync } from 'node:fs'
import { join, relative, resolve, sep } from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'
import { gzipSync } from 'node:zlib'

/**
 * Budget du paquet initial, en octets : 392 637 bruts et 114 130 compressés mesurés après le découpage des vues
 * (2026-12-15), plus 10 % arrondis à l'octet supérieur (décision du porteur du projet du 2026-12-15).
 */
export const BUDGET_PAQUET_INITIAL = Object.freeze({ brut: 431_901, compresse: 125_543 })

const NIVEAU_GZIP = 9

/** Entrée invalide : dossier, page ou fichier cité absent (code 2). */
export class EntreeInvalide extends Error {}

/** Valeur d'un attribut d'une balise, guillemets doubles ou simples, ou `null`. */
function attribut(balise, nom) {
  const trouve = new RegExp(`\\s${nom}\\s*=\\s*(?:"([^"]*)"|'([^']*)')`, 'i').exec(balise)
  return trouve ? (trouve[1] ?? trouve[2]) : null
}

/** Adresse hors du dossier construit : schéma (`https:`, `data:`) ou adresse relative au protocole (`//hôte`). */
function externe(adresse) {
  return /^[a-z][a-z\d+.-]*:/i.test(adresse) || adresse.startsWith('//')
}

/**
 * Fichiers du paquet initial cités par la page, dans leur ordre : `src` des `<script>`, `href` des `<link>` de type
 * `stylesheet` ou `modulepreload`. Chemins relatifs au dossier construit, sans `./` ni `/` de tête.
 * @param {string} page texte de `index.html`
 * @returns {string[]}
 */
export function fichiersInitiaux(page) {
  const cites = []
  for (const [balise, nom] of page.matchAll(/<(script|link)\b[^>]*>/gi)) {
    const estScript = nom.toLowerCase() === 'script'
    const relations = (attribut(balise, 'rel') ?? '').toLowerCase().split(/\s+/)
    if (!estScript && !relations.some((relation) => relation === 'stylesheet' || relation === 'modulepreload')) continue
    const adresse = attribut(balise, estScript ? 'src' : 'href')
    if (adresse === null || adresse === '' || externe(adresse)) continue
    cites.push(adresse.split(/[?#]/, 1)[0].replace(/^(?:\.\/|\/)+/, ''))
  }
  return [...new Set(cites)]
}

/** Chemin d'un fichier cité, refusé s'il sort du dossier construit ou n'existe pas. */
function cheminCite(dossier, cite) {
  const chemin = resolve(dossier, cite)
  if (relative(dossier, chemin).startsWith('..')) throw new EntreeInvalide(`${cite} : fichier cité hors du dossier ${dossier}`)
  if (!existsSync(chemin) || !statSync(chemin).isFile()) throw new EntreeInvalide(`${cite} : fichier cité par index.html absent de ${dossier}`)
  return chemin
}

/**
 * Mesure du paquet initial : chaque fichier cité par `index.html`, sa taille brute et compressée, et leurs sommes.
 * @param {string} dossier dossier construit
 * @returns {{ fichiers: { chemin: string, brut: number, compresse: number }[], brut: number, compresse: number }}
 */
export function mesurerPaquetInitial(dossier) {
  const racine = resolve(dossier)
  if (!existsSync(racine) || !statSync(racine).isDirectory()) throw new EntreeInvalide(`dossier construit absent : ${dossier}`)
  const page = join(racine, 'index.html')
  if (!existsSync(page)) throw new EntreeInvalide(`index.html absent de ${dossier}`)
  const fichiers = fichiersInitiaux(readFileSync(page, 'utf8')).map((cite) => {
    const contenu = readFileSync(cheminCite(racine, cite))
    return { chemin: cite, brut: contenu.length, compresse: gzipSync(contenu, { level: NIVEAU_GZIP }).length }
  })
  if (fichiers.length === 0) throw new EntreeInvalide(`index.html de ${dossier} ne cite aucun script ni aucune feuille de style`)
  return {
    fichiers,
    brut: fichiers.reduce((total, fichier) => total + fichier.brut, 0),
    compresse: fichiers.reduce((total, fichier) => total + fichier.compresse, 0),
  }
}

/** Fichiers d'un dossier, sous-dossiers compris. */
function fichiersDe(dossier) {
  return readdirSync(dossier, { withFileTypes: true }).flatMap((entree) => {
    const chemin = join(dossier, entree.name)
    return entree.isDirectory() ? fichiersDe(chemin) : [chemin]
  })
}

/**
 * Taille totale du dossier `assets/` du dossier construit (paquet initial, morceaux différés, polices, images).
 * @param {string} dossier dossier construit
 * @returns {{ fichiers: number, octets: number }}
 */
export function mesurerAssets(dossier) {
  const assets = join(resolve(dossier), 'assets')
  if (!existsSync(assets)) throw new EntreeInvalide(`assets/ absent de ${dossier}`)
  const fichiers = fichiersDe(assets)
  return { fichiers: fichiers.length, octets: fichiers.reduce((total, chemin) => total + statSync(chemin).size, 0) }
}

/**
 * Grandeurs du paquet initial qui excèdent leur budget, une phrase par grandeur.
 * @param {{ brut: number, compresse: number }} mesure
 * @param {{ brut: number, compresse: number }} budget
 * @returns {string[]}
 */
export function depassements(mesure, budget) {
  const constats = []
  if (mesure.brut > budget.brut) constats.push(`brut : ${mesure.brut} octets pour un budget de ${budget.brut}`)
  if (mesure.compresse > budget.compresse) constats.push(`compressé : ${mesure.compresse} octets pour un budget de ${budget.compresse}`)
  return constats
}

/** `fichier:ligne` de la déclaration du budget, cité par la ligne ERREUR. */
function emplacementBudget() {
  const source = fileURLToPath(import.meta.url)
  const ligne = readFileSync(source, 'utf8').split('\n').findIndex((texte) => texte.startsWith('export const BUDGET_PAQUET_INITIAL'))
  return `${relative(process.cwd(), source).split(sep).join('/')}:${ligne + 1}`
}

function controler(dossier) {
  const mesure = mesurerPaquetInitial(dossier)
  const assets = mesurerAssets(dossier)
  for (const fichier of mesure.fichiers) console.log(`  ${fichier.chemin} : ${fichier.brut} octets, ${fichier.compresse} compressés`)
  console.log(`Paquet initial : ${mesure.brut} octets bruts, ${mesure.compresse} compressés (gzip niveau ${NIVEAU_GZIP}) ;`
    + ` budget ${BUDGET_PAQUET_INITIAL.brut} et ${BUDGET_PAQUET_INITIAL.compresse}.`)
  console.log(`assets/ : ${assets.octets} octets en ${assets.fichiers} fichiers.`)
  const constats = depassements(mesure, BUDGET_PAQUET_INITIAL)
  if (constats.length === 0) return 0
  console.error(`ERREUR ${emplacementBudget()} : le paquet initial de ${dossier} dépasse son budget (${constats.join(' ; ')}). `
    + 'Alléger le paquet initial (vue rare chargée à la demande, arc42 §8.10) : seul le porteur du projet relève ce budget.')
  return 1
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  const dossier = process.argv[2]
  if (!dossier) {
    console.error('Usage : node scripts/verifier-budget-ihm.mjs <dossier construit, argos-ui/dist>')
    process.exit(2)
  }
  try {
    process.exit(controler(dossier))
  } catch (erreur) {
    if (!(erreur instanceof EntreeInvalide)) throw erreur
    console.error(`ERREUR ${erreur.message}`)
    process.exit(2)
  }
}
