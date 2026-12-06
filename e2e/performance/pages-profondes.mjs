#!/usr/bin/env node
// Campagne des pages profondes de « Ma veille » avec des avis longs et plus de 200 fiches réglementaires (PRF-07-S4,
// PRF-10-S5 ; changement fiabiliser-ma-veille, tâche 3.1). Usage : node e2e/performance/pages-profondes.mjs
//
// 1. démarre la base jetable de e2e/compose.yaml et le serveur comme mesurer-p95.mjs, tâche signal-reprise-textes
//    arrêtée ; charge le jeu de référence, puis donnees-pages-profondes.sql : avis de plus de 20 000 caractères de
//    Markdown sans texte réduit enregistré, et `fiches` fiches validées dans un espace dont ines est l'experte ;
// 2. phase « texte réduit calculé à la lecture » : mesure les pages 0 et profondes, tailles 50 et 200, des avis
//    (alice) et des fiches (ines) ;
// 3. redémarre le serveur avec la tâche signal-reprise-textes active, attend que chaque avis ait son texte réduit
//    enregistré, puis phase « texte réduit enregistré » : mêmes mesures ;
// 4. relève le plan de la lecture des fiches sous la RLS (EXPLAIN ANALYZE, tâche 2.2) et écrit
//    e2e/resultats/performance/pages-profondes-<date>.json, comparé à pages-profondes-2026-12-01.json.
// Node.js seul (ADR-0021). Jamais lancée par `npm --prefix e2e test`.
import { spawnSync } from 'node:child_process'
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { cheminDocker } from '../support/docker.mjs'
import {
  COMPOSE,
  E2E,
  URL_API,
  api,
  arreter,
  demarrerServeur,
  espaceDe,
  executer,
  jeton,
  mesurerEnSequence,
  preparer,
  psql,
  revision,
} from './mesurer-p95.mjs'
import { UTILISATEUR_REFERENCE, parametres, verdictGlobal, verifierHoteLocal } from './mesure.mjs'

const ICI = dirname(fileURLToPath(import.meta.url))
const RESULTATS = join(E2E, 'resultats', 'performance')
const REFERENCE = 'pages-profondes-2026-12-01.json'
const EXPERTE = 'ines'
const ESPACE_FICHES = 'Espace fiches performance'
const FICHES = 1000
// Dernière page pleine de taille 200 : son plan de lecture des fiches est relevé (préfixe lu jusqu'à sa fin).
const PAGE_DU_PLAN = [4, 200]
const PAGES = [[0, 50], [19, 50], [100, 50], [0, 200], PAGE_DU_PLAN]
const PREFIXE_DU_PLAN = (PAGE_DU_PLAN[0] + 1) * PAGE_DU_PLAN[1]
const ATTENTE_REPRISE_MS = 10 * 60_000
const INTERVALLE_REPRISE_MS = 5000
const REPRISE_ARRETEE = { ARGOS_SIGNAL_REPRISE_TEXTES_CADENCE: 'off' }
const REPRISE_ACTIVE = { ARGOS_SIGNAL_REPRISE_TEXTES_CADENCE: '5s' }

/** Pages mesurées : avis d'alice (libellés de la mesure de référence) et fiches de l'experte. */
function operations() {
  const page = (utilisateur, suffixe) => PAGES.map(([numero, taille]) => {
    const chemin = `/api/v1/me/veille?page=${numero}&size=${taille}`
    return { id: `GET ${chemin}${suffixe}`, type: 'REST', libelle: `GET ${chemin}${suffixe}`, chemin, utilisateur }
  })
  return [...page(UTILISATEUR_REFERENCE, ''), ...page(EXPERTE, ' (fiches)')]
}

/**
 * Serveur démarré par la campagne avec la cadence de reprise demandée. Un serveur déjà prêt sur URL_API garderait sa
 * propre cadence et fausserait les deux phases : la campagne s'arrête.
 */
async function serveurDeLaCampagne(environnement) {
  const serveur = await demarrerServeur(environnement)
  if (serveur === null) throw new Error(`un serveur répond déjà sur ${URL_API} : l'arrêter avant la campagne`)
  return serveur
}

/** Jetons d'accès des comptes de la campagne, auprès du Keycloak du serveur en marche. */
async function jetonsDesComptes() {
  return Object.fromEntries(await Promise.all([UTILISATEUR_REFERENCE, 'bob', EXPERTE]
    .map(async (utilisateur) => [utilisateur, await jeton(utilisateur)])))
}

/** Sujet OIDC (`sub`) porté par un jeton d'accès. */
function sujet(jetonAcces) {
  return JSON.parse(Buffer.from(jetonAcces.split('.')[1], 'base64url').toString('utf8')).sub
}

/** Rattache chaque compte de la campagne, retrouvé par son adresse, au sujet de son nouveau jeton. */
function rattacherAuxNouveauxSujets(jetons) {
  const instructions = Object.entries(jetons).map(([utilisateur, jetonAcces]) =>
    `UPDATE compte SET sujet_oidc = '${sujet(jetonAcces)}' WHERE email = '${utilisateur}@argos.test';`)
  psql([], instructions.join('\n'))
}

/** Les deux phases mesurent les mêmes pages : mêmes nombres d'éléments et mêmes totaux, sinon la campagne échoue. */
function verifierMemesPages(avant, apres) {
  avant.resultats.forEach((resultat, rang) => {
    const suivant = apres.resultats[rang]
    if (resultat.elements !== suivant.elements || resultat.total !== suivant.total) {
      throw new Error(`${resultat.id} : ${resultat.elements}/${resultat.total} puis ${suivant.elements}/${suivant.total}`)
    }
  })
}

/** Espace des fiches créé par alice, dont l'experte devient membre par invitation, avec le profil expert-metier. */
async function espaceDesFiches(jetons) {
  const espace = await espaceDe(jetons[UTILISATEUR_REFERENCE], ESPACE_FICHES)
  // Avant sa première invitation, l'experte n'a pas de compte : la liste de ses espaces lui est refusée.
  const espacesDeLExperte = await api(jetons[EXPERTE], '/api/v1/espaces').catch(() => [])
  if (!espacesDeLExperte.some((candidat) => candidat.id === espace.id)) {
    const invitation = await api(jetons[UTILISATEUR_REFERENCE], `/api/v1/espaces/${espace.id}/invitations`, {
      method: 'POST', body: JSON.stringify({ email: `${EXPERTE}@argos.test`, role: 'CONTRIBUTEUR' }) })
    await api(jetons[EXPERTE], `/api/v1/invitations/${invitation.id}/acceptation`, { method: 'POST' })
  }
  await api(jetons[EXPERTE], '/api/v1/preferences/profils', { method: 'PUT',
    body: JSON.stringify({ profilsActifs: ['expert-metier'] }) })
  const moi = await api(jetons[EXPERTE], '/api/v1/moi')
  return { espace: espace.id, experte: moi.id }
}

/** Nombre d'éléments et total de chaque page, lus une fois (contrôle du jeu de données). */
async function avecContenu(resultats, jetons) {
  return Promise.all(resultats.map(async (resultat, rang) => {
    const operation = operations()[rang]
    const page = await api(jetons[operation.utilisateur], operation.chemin)
    return { ...resultat, chemin: operation.chemin, elements: page.items.length, total: page.total }
  }))
}

async function phase(nom, jetons, reglages) {
  console.log(`— phase : ${nom}`)
  const resultats = await mesurerEnSequence(operations(), jetons, reglages)
  return { nom, resultats: await avecContenu(resultats, jetons) }
}

function avisSansTexteReduit() {
  return Number(psql(['-At', '-c', "SELECT count(*) FROM signal WHERE summary_reduit IS NULL AND summary IS NOT NULL"])
    .toString().trim())
}

/** Attend que chaque avis ait son texte réduit enregistré, relu toutes les INTERVALLE_REPRISE_MS jusqu'à la limite. */
async function attendreReprise(limite = Date.now() + ATTENTE_REPRISE_MS) {
  const restants = avisSansTexteReduit()
  if (restants === 0) return
  if (Date.now() >= limite) throw new Error('textes réduits non repris après 10 minutes')
  console.log(`reprise des textes réduits : ${restants} avis restants`)
  await new Promise((resoudre) => setTimeout(resoudre, INTERVALLE_REPRISE_MS))
  await attendreReprise(limite)
}

/** Plan de la lecture du préfixe des fiches (FichesEnBase.premieres) sous le rôle et le contexte de l'experte. */
function planDesFiches(contexte, nombre) {
  const sql = `BEGIN;
SET LOCAL ROLE argos_app;
SELECT set_config('argos.compte_courant', '${contexte.experte}', true);
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT f.id, f.espace_id, t.date_publication FROM fiche_reglementaire f JOIN texte_officiel t ON t.id = f.texte_id
WHERE f.espace_id = ANY (ARRAY['${contexte.espace}']::uuid[]) AND f.etat_validation = 'VALIDEE'
ORDER BY t.date_publication DESC, f.id LIMIT ${nombre};
EXPLAIN (ANALYZE, BUFFERS, COSTS OFF)
SELECT count(*) FROM fiche_reglementaire f JOIN texte_officiel t ON t.id = f.texte_id
WHERE f.espace_id = ANY (ARRAY['${contexte.espace}']::uuid[]) AND f.etat_validation = 'VALIDEE';
ROLLBACK;
`
  return psql(['-At'], sql).toString().split('\n').filter((ligne) => ligne.trim() && ligne.trim() !== contexte.experte)
}

/** Écart de chaque p95 à la mesure de référence (même libellé), en millisecondes. */
function comparaison(phases) {
  const reference = JSON.parse(readFileSync(join(RESULTATS, REFERENCE), 'utf8'))
  const p95Reference = new Map(reference.resultats.map((resultat) => [resultat.id, resultat.p95Ms]))
  return phases.flatMap((mesure) => mesure.resultats
    .filter((resultat) => p95Reference.has(resultat.id))
    .map((resultat) => ({ phase: mesure.nom, id: resultat.id, p95Ms: resultat.p95Ms,
      p95ReferenceMs: p95Reference.get(resultat.id),
      ecartMs: Math.round((resultat.p95Ms - p95Reference.get(resultat.id)) * 10) / 10 })))
}

/** Rapport de la campagne : mesures des deux phases, écarts à la référence, plan des fiches et verdict. */
function construireRapport(reglages, contexte, avant, apres) {
  const phases = [avant, apres]
  return {
    date: new Date().toISOString(),
    revision: revision(),
    objet: 'Pages profondes de « Ma veille » avec des avis longs et plus de 200 fiches réglementaires '
      + '(changement fiabiliser-ma-veille, tâche 3.1)',
    environnement: `pile de test locale de la campagne (base de e2e/compose.yaml, quarkus:dev ${URL_API})`,
    jeuDeDonnees: `jeu de référence de la campagne (${reglages.signaux} avis, résumés Markdown de plus de 20 000 caractères) `
      + `et ${FICHES} fiches validées de l’espace « ${ESPACE_FICHES} » dont ${EXPERTE} est l’experte (profil expert-metier)`,
    parametres: { appelsParOperation: reglages.appelsParOperation, concurrence: reglages.concurrence,
      echauffement: reglages.echauffement },
    phases,
    comparaison: comparaison(phases),
    planFiches: planDesFiches(contexte, PREFIXE_DU_PLAN),
    // Verdict sur le comportement livré (texte réduit enregistré) ; la première phase mesure le calcul à la lecture
    // qu'il remplace, pour comparaison.
    verdict: verdictGlobal(apres.resultats),
  }
}

async function principal() {
  const reglages = parametres(process.env)
  verifierHoteLocal(URL_API)
  let serveur = null
  // Une base déjà en marche (pile lancée par ailleurs) est réutilisée et laissée en place.
  const baseEnMarche = Boolean(spawnSync(cheminDocker(), [...COMPOSE, 'ps', '-q', 'postgres'], { cwd: E2E })
    .stdout?.toString().trim())
  try {
    if (executer(cheminDocker(), [...COMPOSE, 'up', '-d', '--wait']) !== 0) {
      throw new Error('base de test indisponible : Docker est-il démarré ?')
    }
    serveur = await serveurDeLaCampagne(REPRISE_ARRETEE)
    let jetons = await jetonsDesComptes()
    await preparer(jetons, reglages)
    const contexte = await espaceDesFiches(jetons)
    psql(['-v', `espace_fiches=${contexte.espace}`, '-v', `auteur=${contexte.experte}`, '-v', `fiches=${FICHES}`],
      readFileSync(join(ICI, 'donnees-pages-profondes.sql')))
    const avant = await phase('texte réduit calculé à la lecture', jetons, reglages)
    arreter(serveur)
    serveur = await serveurDeLaCampagne(REPRISE_ACTIVE)
    await attendreReprise()
    // Le serveur redémarré relance le Keycloak des Dev Services : nouveaux jetons et nouveaux sujets OIDC, auxquels les
    // comptes de la campagne sont rattachés par leur adresse avant tout appel (sinon un compte neuf et vide répondrait).
    jetons = await jetonsDesComptes()
    rattacherAuxNouveauxSujets(jetons)
    const apres = await phase('texte réduit enregistré', jetons, reglages)
    verifierMemesPages(avant, apres)
    const rapport = construireRapport(reglages, contexte, avant, apres)
    const date = rapport.date
    mkdirSync(RESULTATS, { recursive: true })
    const fichier = `pages-profondes-${date.slice(0, 10)}.json`
    writeFileSync(join(RESULTATS, fichier), `${JSON.stringify(rapport, null, 2)}\n`)
    console.log(`rapport : e2e/resultats/performance/${fichier} ; code de sortie ${rapport.verdict.codeSortie}`)
    return rapport.verdict.codeSortie
  } finally {
    arreter(serveur)
    if (!baseEnMarche && !process.env.ARGOS_E2E_GARDER_BASE) executer(cheminDocker(), [...COMPOSE, 'down', '--volumes'])
  }
}

let codeSortie
try {
  codeSortie = await principal()
} catch (echec) {
  console.error(`campagne des pages profondes en échec : ${echec?.message ?? echec}`)
  codeSortie = 1
}
process.exit(codeSortie)
