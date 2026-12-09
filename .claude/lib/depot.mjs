// Accès au dépôt partagé par les hooks et les scripts de .claude : racine, chemins relatifs et appels à Git.
// Git est appelé par un chemin fixe (ou ARGOS_GIT), sans recherche dans le PATH, comme dans scripts/verifier-nommage.mjs.

import { existsSync, readFileSync, statSync } from 'node:fs';
import { spawnSync } from 'node:child_process';
import { dirname, join, relative, resolve, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

const EMPLACEMENTS_GIT = ['C:/Program Files/Git/cmd/git.exe', '/usr/bin/git', '/usr/local/bin/git', '/opt/homebrew/bin/git'];
const TAMPON_MAXIMAL = 64 * 1024 * 1024;
const DELAI_GIT_MS = 20_000;

/** Racine du dépôt qui porte ce fichier. */
export const RACINE = resolve(dirname(fileURLToPath(import.meta.url)), '..', '..');

/** Chemin relatif à une racine, séparateur « / ». */
export function cheminRelatif(racine, chemin) {
  return relative(racine, resolve(racine, chemin)).split(sep).join('/');
}

/**
 * Racine de la copie de travail qui contient un chemin : premier dossier parent qui porte « .git » (dossier du dépôt
 * principal ou fichier d'un worktree). Rend la racine par défaut quand aucun parent n'en porte.
 * La racine rendue peut être celle d'un dépôt tiers : elle sert à calculer des chemins et à lire des fichiers, jamais à
 * exécuter un script ni à lancer Git.
 */
export function racineDe(chemin, parDefaut = RACINE) {
  let courant = dirname(resolve(parDefaut, chemin));
  while (courant !== dirname(courant)) {
    if (existsSync(join(courant, '.git'))) return courant;
    courant = dirname(courant);
  }
  return parDefaut;
}

/**
 * Vrai quand un dossier appartient à la copie de travail principale du dépôt : son « .git » est un dossier, alors que
 * celui d'un worktree est un fichier. Faux pour un dossier hors de tout dépôt.
 */
export function copiePrincipale(dossier) {
  // racineDe part du dossier parent de son argument : un fichier fictif place le départ dans le dossier lui-même.
  const racine = racineDe(join(dossier, 'fichier'), dossier);
  const marqueur = join(racine, '.git');
  return existsSync(marqueur) && statSync(marqueur).isDirectory();
}

/**
 * Sortie standard d'une commande Git, ou `undefined` quand elle échoue ou que Git est absent.
 * Git se lance dans le dépôt qui porte ce fichier : la configuration du dépôt où il se lance peut lui faire exécuter
 * des commandes.
 */
export function git(arguments_) {
  const executable = process.env.ARGOS_GIT ?? EMPLACEMENTS_GIT.find((candidat) => existsSync(candidat));
  if (!executable) return undefined;
  const resultat = spawnSync(executable, arguments_, {
    cwd: RACINE, encoding: 'utf8', maxBuffer: TAMPON_MAXIMAL, timeout: DELAI_GIT_MS,
  });
  return resultat.status === 0 ? resultat.stdout : undefined;
}

/** Lignes non vides d'une sortie Git ; liste vide quand la commande échoue. */
export function lignesGit(arguments_) {
  return (git(arguments_) ?? '').split('\n').map((ligne) => ligne.trim()).filter(Boolean);
}

/** Référence de la branche principale : celle du dépôt distant, sinon la locale. */
export function branchePrincipale() {
  return ['origin/main', 'main'].find((reference) => git(['rev-parse', '--verify', '--quiet', reference]));
}

/** Entrée JSON d'un hook, lue sur l'entrée standard. */
export function lireEntreeHook() {
  return JSON.parse(readFileSync(0, 'utf8'));
}

/** Décision d'un hook PreToolUse (« deny » ou « ask »), écrite sur la sortie standard. */
export function decider(decision, raison) {
  process.stdout.write(JSON.stringify({
    hookSpecificOutput: { hookEventName: 'PreToolUse', permissionDecision: decision, permissionDecisionReason: raison },
  }));
}
