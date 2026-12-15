#!/usr/bin/env node
// Campagne de la recherche d'entités avec 5 000 copies locales (ENT-21, PERF-01 ; AUD-PER-45 ; changement
// filtrer-recherche-entites-en-base, tâches 1.1, 1.2 et 3.5). Usage : node e2e/performance/recherche-entites.mjs avant|apres
//
// 1. démarre la base jetable de e2e/compose.yaml et le serveur comme mesurer-p95.mjs, sans clé TMDB ni contact
//    MusicBrainz (aucune requête externe : fiches locales seules), limite de débit des entités relevée ;
// 2. charge donnees-entites.sql : `copies` copies locales (ARGOS_PERF_COPIES_ENTITES, 5 000 par défaut) portant chacune
//    deux alias accentués ;
// 3. si la table entite porte les noms normalisés (V60), attend que la tâche entites-reprise-noms les ait tous
//    enregistrés, puis relève le plan de la requête filtrée (EXPLAIN ANALYZE) ;
// 4. mesure le p95 de GET /api/v1/entites pour un texte fréquent de deux lettres, un texte rare, un texte accentué et un
//    texte avec type, et écrit e2e/resultats/performance/recherche-entites-<date>-<phase>.json.
// Code de sortie : 0 si chaque p95 est sous 500 ms, 1 sinon ou en cas d'échec, 2 si la phase manque. Node.js seul
// (ADR-0021). Jamais lancée par `npm --prefix e2e test`.
import { spawnSync } from 'node:child_process'
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'
import { cheminDocker } from '../support/docker.mjs'
import { COMPOSE, E2E, URL_API, api, arreter, demarrerServeur, executer, jeton, mesurerEnSequence, psql, revision }
  from './mesurer-p95.mjs'
import { UTILISATEUR_REFERENCE, entierPositif, parametres, verdictGlobal, verifierHoteLocal } from './mesure.mjs'

const ICI = dirname(fileURLToPath(import.meta.url))
const RESULTATS = join(E2E, 'resultats', 'performance')
export const PHASES = Object.freeze(['avant', 'apres'])
const COPIES_PAR_DEFAUT = 5000
const ATTENTE_REPRISE_MS = 10 * 60_000
const INTERVALLE_REPRISE_MS = 5000
// Aucune source externe branchée (une valeur vide vaut absence pour Quarkus), reprise des noms rapide, débit relevé :
// un seul compte envoie tous les appels (60 par minute et par compte en développement).
const ENVIRONNEMENT_SERVEUR = {
  ARGOS_ENTITES_TMDB_CLE: '',
  ARGOS_ENTITES_MUSICBRAINZ_CONTACT: '',
  ARGOS_ENTITES_TMDB_CADENCE: 'off',
  ARGOS_ENTITES_MUSICBRAINZ_CADENCE: 'off',
  ARGOS_ENTITES_REPRISE_NOMS_CADENCE: '5s',
  ARGOS_ENTITES_DEBIT_REQUETES_PAR_MINUTE: '1000000',
}

/** Textes cherchés (design.md, « Performance et stratégie de mesure ») : fréquent, rare, accentué, avec type. */
export const RECHERCHES = Object.freeze([
  { texte: 'an', libelle: 'texte fréquent de deux lettres' },
  { texte: 'zygmunt', libelle: 'texte rare' },
  { texte: 'hélène', libelle: 'texte accentué' },
  { texte: 'an', type: 'PERSONNE', libelle: 'texte fréquent avec type' },
])

/** Phase demandée en premier argument ; `null` si elle n'est ni « avant » ni « apres ». */
export function phaseDemandee(argumentsLigne) {
  return PHASES.includes(argumentsLigne[0]) ? argumentsLigne[0] : null
}

/** Opérations mesurées, toutes par le compte de référence. */
export function operations() {
  return RECHERCHES.map(({ texte, type, libelle }) => {
    const requete = new URLSearchParams({ q: texte, ...(type ? { type } : {}) })
    const chemin = `/api/v1/entites?${requete}`
    const filtreType = type ? '&type=' + type : ''
    return { id: `GET /api/v1/entites?q=${texte}${filtreType}`, type: 'REST', libelle, chemin,
      utilisateur: UTILISATEUR_REFERENCE }
  })
}

function scalaire(requeteSql) {
  return psql(['-At', '-c', requeteSql]).toString().trim()
}

function nomsNormalisesPresents() {
  return scalaire("SELECT count(*) FROM information_schema.columns WHERE table_name = 'entite' "
    + "AND column_name = 'nom_normalise'") === '1'
}

/** Attend que chaque copie ait ses noms normalisés, relu toutes les INTERVALLE_REPRISE_MS jusqu'à la limite. */
async function attendreReprise(limite = Date.now() + ATTENTE_REPRISE_MS) {
  const restantes = Number(scalaire('SELECT count(*) FROM entite WHERE nom_normalise IS NULL'))
  if (restantes === 0) return
  if (Date.now() >= limite) throw new Error('noms normalisés non repris après 10 minutes')
  console.log(`reprise des noms normalisés : ${restantes} copies restantes`)
  await new Promise((resoudre) => setTimeout(resoudre, INTERVALLE_REPRISE_MS))
  await attendreReprise(limite)
}

/** Codes des sources d'entités (SourceEntite) : la recherche sans type les passe tous au filtre de source. */
const SOURCES = Object.freeze(['tmdb-personne', 'tmdb-film', 'tmdb-collection', 'tmdb-serie', 'tmdb-societe',
  'tmdb-fournisseur', 'mb-artiste', 'mb-label', 'univers', 'media'])

/**
 * Plan de la requête filtrée des copies locales, texte identique à celle de RechercheEntites.copiesLocales : texte
 * fréquent, texte rare, texte fréquent avec le type PERSONNE.
 */
function planDeLaRecherche() {
  const requete = (texte, sources) => `EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
(SELECT identifiant, nom, alias, nom_normalise FROM entite
WHERE nom_normalise IS NOT NULL AND source = ANY ('{${sources.join(',')}}'::text[])
    AND (strpos(nom_normalise, '${texte}') > 0 OR EXISTS (SELECT 1 FROM unnest(alias_normalises) AS alias_normalise
        WHERE strpos(alias_normalise, '${texte}') > 0))
ORDER BY nom_normalise COLLATE "C", identifiant COLLATE "C" LIMIT 201)
UNION ALL
SELECT identifiant, nom, alias, NULL FROM entite
WHERE nom_normalise IS NULL AND source = ANY ('{${sources.join(',')}}'::text[]);`
  const plan = (texte, sources) => psql(['-At'], requete(texte, sources)).toString().split('\n')
    .filter((ligne) => ligne.trim())
  return { frequent: plan('an', SOURCES), rare: plan('zygmunt', SOURCES), frequentAvecType: plan('an', ['tmdb-personne']) }
}

/** Nombre d'éléments, total et indications de chaque recherche, lus une fois (contrôle du jeu de données). */
async function avecContenu(resultats, token) {
  return Promise.all(resultats.map(async (resultat, rang) => {
    const operation = operations()[rang]
    const page = await api(token, operation.chemin)
    const premier = page.items[0] ?? {}
    return { ...resultat, chemin: operation.chemin, elements: page.items.length, total: page.total,
      externeIndisponible: premier.externeIndisponible ?? null, localesIncompletes: premier.localesIncompletes ?? null }
  }))
}

async function principal(phase) {
  const reglages = parametres(process.env)
  const copies = entierPositif(process.env.ARGOS_PERF_COPIES_ENTITES, COPIES_PAR_DEFAUT)
  verifierHoteLocal(URL_API)
  let serveur = null
  // Une base déjà en marche (pile lancée par ailleurs) est réutilisée et laissée en place.
  const baseEnMarche = Boolean(spawnSync(cheminDocker(), [...COMPOSE, 'ps', '-q', 'postgres'], { cwd: E2E })
    .stdout?.toString().trim())
  try {
    if (executer(cheminDocker(), [...COMPOSE, 'up', '-d', '--wait']) !== 0) {
      throw new Error('base de test indisponible : Docker est-il démarré ?')
    }
    serveur = await demarrerServeur(ENVIRONNEMENT_SERVEUR)
    if (serveur === null) throw new Error(`un serveur répond déjà sur ${URL_API} : l'arrêter avant la campagne`)
    const token = await jeton(UTILISATEUR_REFERENCE)
    await api(token, '/api/v1/moi')
    psql(['-v', `copies=${copies}`], readFileSync(join(ICI, 'donnees-entites.sql')))
    const normalises = nomsNormalisesPresents()
    if (normalises) await attendreReprise()
    const mesures = await mesurerEnSequence(operations(), { [UTILISATEUR_REFERENCE]: token }, reglages)
    const resultats = await avecContenu(mesures, token)
    const rapport = {
      date: new Date().toISOString(),
      revision: revision(),
      phase,
      objet: 'Recherche d’entités avec 5 000 copies locales (changement filtrer-recherche-entites-en-base, ENT-21)',
      environnement: `pile de test locale de la campagne (base de e2e/compose.yaml, quarkus:dev ${URL_API}), `
        + 'sans clé TMDB ni contact MusicBrainz',
      jeuDeDonnees: `${scalaire('SELECT count(*) FROM entite')} copies locales (donnees-entites.sql, ${copies} demandées), `
        + 'deux alias accentués chacune',
      nomsNormalises: normalises,
      parametres: { appelsParOperation: reglages.appelsParOperation, concurrence: reglages.concurrence,
        echauffement: reglages.echauffement },
      resultats,
      ...(normalises ? { plan: planDeLaRecherche() } : {}),
      verdict: verdictGlobal(resultats),
    }
    mkdirSync(RESULTATS, { recursive: true })
    const fichier = `recherche-entites-${rapport.date.slice(0, 10)}-${phase}.json`
    writeFileSync(join(RESULTATS, fichier), `${JSON.stringify(rapport, null, 2)}\n`)
    console.log(`rapport : e2e/resultats/performance/${fichier} ; code de sortie ${rapport.verdict.codeSortie}`)
    return rapport.verdict.codeSortie
  } finally {
    arreter(serveur)
    if (!baseEnMarche && !process.env.ARGOS_E2E_GARDER_BASE) executer(cheminDocker(), [...COMPOSE, 'down', '--volumes'])
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  const phase = phaseDemandee(process.argv.slice(2))
  let codeSortie = 2
  if (phase === null) {
    console.error('ERREUR usage : node e2e/performance/recherche-entites.mjs avant|apres')
  } else {
    try {
      codeSortie = await principal(phase)
    } catch (error_) {
      console.error(`ERREUR campagne de la recherche d'entités : ${error_?.message ?? error_}`)
      codeSortie = 1
    }
  }
  process.exit(codeSortie)
}
