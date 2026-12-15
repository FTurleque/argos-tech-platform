#!/usr/bin/env node
// Contrôle du budget du paquet initial de l'IHM construite (AUD-PER-46, changement charger-vues-ihm-a-la-demande,
// design.md D2 et I-2) : le paquet initial est l'ensemble des fichiers que le navigateur télécharge au premier
// affichage : ceux que `index.html` cite (scripts, préchargements `modulepreload`, feuilles de style) et les modules que
// ces scripts importent statiquement ; les morceaux des vues chargées à la demande n'en font pas partie. Sa taille
// brute et sa taille compressée par gzip au niveau 9 ne dépassent pas BUDGET_PAQUET_INITIAL. Le script affiche aussi la
// taille totale de `assets/`. Exécuté par le job `ihm` de .github/workflows/integration-continue.yml après
// `npm run build`.
// Budget : taille mesurée après le découpage des vues, plus 10 %, arrondie à l'octet supérieur ; il n'est relevé que sur
// décision du porteur du projet (décision du 2026-12-15, arc42 §8.10).
// Usage : node scripts/verifier-budget-ihm.mjs <dossier construit sous le dossier courant, argos-ui/dist>
// Codes de sortie : 0 paquet initial dans le budget, 1 budget dépassé, 2 dossier hors du dossier courant, dossier,
// index.html ou fichier cité absent ou illisible.
import { existsSync, readdirSync, readFileSync, statSync } from 'node:fs'
import { dirname, isAbsolute, join, relative, resolve, sep } from 'node:path'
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
  const trouve = new RegExp(String.raw`\s${nom}\s*=\s*(?:"([^"]*)"|'([^']*)')`, 'i').exec(balise)
  return trouve ? (trouve[1] ?? trouve[2]) : null
}

/** Adresse hors du dossier construit : schéma (`https:`, `data:`) ou adresse relative au protocole (`//hôte`). */
function externe(adresse) {
  return /^[a-z][a-z\d+.-]*:/i.test(adresse) || adresse.startsWith('//')
}

/** Relations `<link>` qui font télécharger un fichier au premier affichage. */
const RELATIONS_INITIALES = new Set(['stylesheet', 'modulepreload'])

/** Adresse du fichier qu'une balise `<script>` ou `<link>` fait télécharger au premier affichage, ou `null`. */
function adresseInitiale(balise, nom) {
  if (nom.toLowerCase() === 'script') return attribut(balise, 'src')
  const relations = (attribut(balise, 'rel') ?? '').toLowerCase().split(/\s+/)
  return relations.some((relation) => RELATIONS_INITIALES.has(relation)) ? attribut(balise, 'href') : null
}

/**
 * Fichiers du paquet initial cités par la page, dans leur ordre : `src` des `<script>`, `href` des `<link>` de type
 * `stylesheet` ou `modulepreload`. Chemins relatifs au dossier construit, sans `./` ni `/` de tête.
 * @param {string} page texte de `index.html`
 * @returns {string[]}
 */
export function fichiersInitiaux(page) {
  const cites = [...page.matchAll(/<(script|link)\b[^>]*>/gi)]
    .map(([balise, nom]) => adresseInitiale(balise, nom))
    .filter((adresse) => adresse !== null && adresse !== '' && !externe(adresse))
    .map((adresse) => adresse.split(/[?#]/, 1)[0].replace(/^(?:\.\/|\/)+/, ''))
  return [...new Set(cites)]
}

/** Chemin hors de `dossier` : remontée (`..` suivi d'un séparateur) ou autre lecteur (chemin relatif absolu). */
function horsDuDossier(dossier, chemin) {
  const relatif = relative(dossier, chemin)
  return relatif === '..' || relatif.startsWith(`..${sep}`) || isAbsolute(relatif)
}

/** Chemin d'un fichier cité, refusé s'il sort du dossier construit ou n'existe pas. */
function cheminCite(dossier, cite) {
  const chemin = resolve(dossier, cite)
  if (horsDuDossier(dossier, chemin)) throw new EntreeInvalide(`${cite} : fichier cité hors du dossier ${dossier}`)
  if (!existsSync(chemin) || !statSync(chemin).isFile()) {
    throw new EntreeInvalide(`${cite} : fichier cité par index.html absent de ${dossier}`)
  }
  return chemin
}

/**
 * Importations statiques d'un module (`import … from "./x.js"`, `import "./x.js"`, `export … from "./x.js"`), chemins
 * relatifs au module ; une importation dynamique (`import("./x.js")`) charge un morceau à la demande et n'en est pas.
 */
const IMPORT_STATIQUE = /(?:^|[;}\s])(?:import|export)\b(?:[^"';()=]*\bfrom)?\s*["'](\.{1,2}\/[^"']+)["']/g

/** Fichiers téléchargés au premier affichage : les fichiers cités et, pour chaque script, ses importations statiques. */
function avecImportsStatiques(racine, cites) {
  const fichiers = []
  const visiter = (cite) => {
    if (fichiers.includes(cite)) return
    fichiers.push(cite)
    if (!cite.endsWith('.js')) return
    const module = readFileSync(cheminCite(racine, cite), 'utf8')
    for (const [, specificateur] of module.matchAll(IMPORT_STATIQUE)) {
      visiter(relative(racine, resolve(racine, dirname(cite), specificateur)).split(sep).join('/'))
    }
  }
  cites.forEach(visiter)
  return fichiers
}

/**
 * Mesure du paquet initial : chaque fichier cité par `index.html` ou importé statiquement par un script cité, sa
 * taille brute et compressée, et leurs sommes.
 * @param {string} dossier dossier construit
 * @returns {{ fichiers: { chemin: string, brut: number, compresse: number }[], brut: number, compresse: number }}
 */
export function mesurerPaquetInitial(dossier) {
  const racine = resolve(dossier)
  if (!existsSync(racine) || !statSync(racine).isDirectory()) throw new EntreeInvalide(`dossier construit absent : ${dossier}`)
  const page = join(racine, 'index.html')
  if (!existsSync(page)) throw new EntreeInvalide(`index.html absent de ${dossier}`)
  const cites = fichiersInitiaux(readFileSync(page, 'utf8'))
  if (cites.length === 0) throw new EntreeInvalide(`index.html de ${dossier} ne cite aucun script ni aucune feuille de style`)
  const fichiers = avecImportsStatiques(racine, cites).map((chemin) => {
    const contenu = readFileSync(cheminCite(racine, chemin))
    return { chemin, brut: contenu.length, compresse: gzipSync(contenu, { level: NIVEAU_GZIP }).length }
  })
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

/**
 * Dossier construit désigné par la ligne de commande, résolu sous le dossier courant : le script ne lit rien au-dessus
 * du dossier d'où il est lancé (le dépôt, ou `argos-ui` dans la CI).
 * @param {string} argument chemin donné en ligne de commande
 * @param {string} courant dossier courant
 * @returns {string} chemin absolu du dossier construit
 */
export function dossierSousLeCourant(argument, courant = process.cwd()) {
  const base = resolve(courant)
  const dossier = resolve(base, argument)
  if (!dossier.startsWith(base + sep)) throw new EntreeInvalide(`dossier construit hors du dossier courant : ${argument}`)
  return dossier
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
    process.exit(controler(dossierSousLeCourant(dossier)))
  } catch (error_) {
    // Fichier illisible ou autre erreur de lecture : entrée invalide, jamais un succès ni un dépassement.
    console.error(`ERREUR ${error_ instanceof EntreeInvalide ? error_.message : error_}`)
    process.exit(2)
  }
}
