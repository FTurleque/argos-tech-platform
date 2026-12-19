#!/usr/bin/env node
// Hook PostToolUse des outils d'écriture : signale tout de suite ce que les contrôles du projet refuseraient plus tard
// (nommage, invariants vérifiés par les tests d'architecture). Code de sortie 2 : la liste est remise à Claude.

import { existsSync } from 'node:fs';
import { spawnSync } from 'node:child_process';
import { isAbsolute, join, resolve } from 'node:path';
import { pathToFileURL } from 'node:url';
import { RACINE, cheminRelatif, lireEntreeHook, racineDe } from '../lib/depot.mjs';
import { contenuEcrit } from './garde-ecriture.mjs';

const CODE_NOMME = /\.(java|ts|vue|js|mjs)$/;
const JAVA_PRODUCTION = /^argos-server\/src\/main\/java\//;
const JAVA_TEST = /^argos-server\/src\/test\/java\//;
const IHM = /^argos-ui\/src\/.*\.(ts|vue)$/;
const DESKTOP = /^argos-desktop\/src\//;
const CONTROLE_NOMMAGE = join(RACINE, 'scripts', 'verifier-nommage.mjs');
const DELAI_NOMMAGE_MS = 15_000;

/** Invariants repérables sur le texte écrit. `sauf` : chemins où la construction est la bonne. */
export const INVARIANTS = [
  { zone: JAVA_PRODUCTION, sauf: /\/io\/argos\/horloge\//,
    motif: /\b(Instant|LocalDate|LocalDateTime|LocalTime|OffsetDateTime|ZonedDateTime|Year|YearMonth)\.now\(|System\.currentTimeMillis/,
    message: 'heure murale hors du Clock injecté (HorlogeInjecteeTest, arc42 §8.16)' },
  { zone: JAVA_PRODUCTION, sauf: /\/io\/argos\/commun\/http\//, motif: /HttpClient\.(newBuilder|newHttpClient)\b/,
    message: 'client HTTP à construire par commun.http.ClientsHttp (ClientsHttpCommunsTest)' },
  { zone: JAVA_PRODUCTION, motif: /\.(setAutoCommit|rollback)\s*\(|\.commit\s*\(\s*\)/,
    message: 'transaction hors de JTA (TransactionsJtaTest, ARCH-0053)' },
  { zone: JAVA_PRODUCTION, sauf: /\/io\/argos\/commun\//, motif: /SET\s+LOCAL\s+ROLE|set_config\s*\(\s*'argos\./i,
    message: 'contexte RLS à poser par commun.ContexteBase (NoyauCommunSourceTest)' },
  { zone: JAVA_PRODUCTION, motif: /\.printStackTrace\s*\(|System\.(out|err)\.print/,
    message: 'journalisation par le journal Quarkus, exception en premier argument' },
  { zone: JAVA_PRODUCTION, motif: /catch\s*\(\s*(final\s+)?(Throwable|Error|Exception)\b/,
    message: 'capture trop large : types précis, une erreur imprévue n’est jamais absorbée (arc42 §8.5)' },
  { zone: JAVA_PRODUCTION, motif: /\b(double|float|Double|Float)\s+\w*(cout|montant|prix|tarif)\w*/i,
    message: 'montant en BigDecimal' },
  { zone: JAVA_TEST, sauf: /\/architecture\/exemples\//, motif: /Thread\.sleep\s*\(/,
    message: 'aucun sommeil dans les tests (TestsSansSommeilTest) : Awaitility' },
  { zone: IHM, motif: /\bv-html\b/, message: 'v-html interdit (contenu externe, tests/securite-session.test.mjs)' },
  { zone: IHM, sauf: /\/(session\/session|contenu\/suivi-poste)\.ts$/, motif: /\b(localStorage|sessionStorage|indexedDB)\b/,
    message: 'stockage du navigateur réservé à session.ts et suivi-poste.ts (tests/securite-session.test.mjs)' },
  { zone: IHM, sauf: /\/api\/statuts-http\.ts$/, motif: /[!=]==\s*[1-5]\d\d\b|\bcase\s+[1-5]\d\d\s*:/,
    message: 'statut HTTP en dur : constante de src/api/statuts-http.ts (tests/statuts-http.test.mjs)' },
  { zone: /^argos-ui\/src\/mises-en-page\//, motif: /\b(fetch|XMLHttpRequest|WebSocket|EventSource|sendBeacon)\b/,
    message: 'une mise en page ne fait que présenter : aucun appel réseau (tests/architecture.test.mjs, ARCH-0023)' },
  { zone: /^argos-ui\/src\/(session|api)\//, motif: /\bconsole\./,
    message: 'aucune console dans la session ni le client API : jetons et réponses ne se journalisent pas (tests/securite-session.test.mjs)' },
  { zone: DESKTOP, motif: /nodeIntegration\s*:\s*true|contextIsolation\s*:\s*false|sandbox\s*:\s*false|webSecurity\s*:\s*false/,
    message: 'affaiblissement de l’isolation de la page Electron' },
  { zone: /\.(ts|vue|js|mjs)$/, sauf: /^\.claude\//, motif: /@ts-(ignore|nocheck)\b/,
    message: 'erreur de type à corriger à la source (arc42 §8.16)' },
];

function sansCommentaires(texte) {
  return texte.split('\n').filter((ligne) => !/^\s*(\/\/|\/\*|\*)/.test(ligne) || /@ts-(ignore|nocheck)/.test(ligne));
}

/** Écarts d'un texte écrit dans un fichier : « message : ligne fautive ». */
export function ecarts(relatif, texte) {
  const lignes = sansCommentaires(texte);
  return INVARIANTS
    .filter((invariant) => invariant.zone.test(relatif) && !invariant.sauf?.test(relatif))
    .flatMap((invariant) => lignes.filter((ligne) => invariant.motif.test(ligne))
      .map((ligne) => `${invariant.message} : « ${ligne.trim()} »`));
}

// La racine du fichier écrit peut être celle d'un dépôt tiers : rien n'y est exécuté. La présence du script y désigne une
// copie soumise à la règle de nommage ; le contrôle lancé est celui de la copie qui porte le hook. Il a son propre
// processus : sa panne ou son dépassement de délai se signale comme un écart, et les invariants restent contrôlés.
function ecartsDeNommage(racine, relatif) {
  const marque = join(racine, 'scripts', 'verifier-nommage.mjs');
  if (!CODE_NOMME.test(relatif) || !existsSync(marque) || !existsSync(join(racine, relatif))) return [];
  const resultat = spawnSync(process.execPath, [CONTROLE_NOMMAGE, '--racine', racine, relatif],
    { cwd: RACINE, encoding: 'utf8', timeout: DELAI_NOMMAGE_MS });
  if (resultat.status === 0) return [];
  const violations = (resultat.stderr ?? '').split('\n').filter((ligne) => ligne.startsWith('ERREUR'));
  if (violations.length > 0) return violations;
  return [`contrôle de nommage en panne : ${resultat.error?.message ?? resultat.stderr.trim()}`];
}

function principal() {
  const entree = lireEntreeHook();
  const saisie = entree.tool_input ?? {};
  const chemin = saisie.file_path ?? saisie.notebook_path ?? saisie.path;
  if (typeof chemin !== 'string') return;
  const absolu = resolve(entree.cwd ?? process.cwd(), chemin);
  const racine = racineDe(absolu);
  const relatif = cheminRelatif(racine, absolu);
  // Hors du dépôt, y compris sur un autre lecteur où le chemin relatif reste absolu.
  if (relatif.startsWith('..') || isAbsolute(relatif)) return;
  const trouves = [...ecartsDeNommage(racine, relatif), ...ecarts(relatif, contenuEcrit(saisie))];
  if (trouves.length === 0) return;
  process.stderr.write(`Écarts aux conventions du projet dans ${relatif}, à corriger avant de continuer :\n- ${trouves.join('\n- ')}\n`);
  process.exitCode = 2;
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  principal();
}
