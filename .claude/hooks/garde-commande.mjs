#!/usr/bin/env node
// Hook PreToolUse des outils de commande : refuse ou soumet à confirmation les commandes qui détruisent des données du
// poste, contournent un contrôle, publient ou changent la branche de la copie principale du dépôt. Garde-fou contre les
// erreurs, pas une frontière de sécurité.
// Ne renvoie jamais « allow » et ne réécrit jamais la commande.

import { resolve } from 'node:path';
import { pathToFileURL } from 'node:url';
import { copiePrincipale, decider, lireEntreeHook } from '../lib/depot.mjs';

const REGLES = [
  { decision: 'deny', motif: /\bdocker(\s+|-)compose\b.*\bdown\b.*(\s-[a-z]*v[a-z]*\b|\s--volumes\b)/,
    raison: 'La pile ARGOS du poste contient les données du porteur : « down » sans « -v ».' },
  { decision: 'deny', motif: /\bdocker\s+volume\s+(rm|remove|prune)\b|\bdocker\s+system\s+prune\b.*--volumes/,
    raison: 'Suppression de volumes Docker : réservée au porteur.' },
  { decision: 'deny', motif: /\bgit\s+(commit|push|merge)\b.*\s--no-verify\b/,
    raison: 'Les hooks Git ne se contournent pas : corriger la cause.' },
  { decision: 'deny', motif: /\bgit\s+commit\b.*\s-[a-z]*n[a-z]*(\s|$)/,
    raison: '« git commit -n » contourne les hooks Git : corriger la cause.' },
  { decision: 'deny', motif: /\bgit\s+push\b(?=.*(\s--force(-with-lease)?\b|\s-f\b))(?=.*\s(\S+:)?main\b)/,
    raison: 'Réécriture forcée de main.' },
  { decision: 'deny', motif: /\bgit\s+push\b.*\s\+(\S+:)?(refs\/heads\/)?main\b/, raison: 'Réécriture forcée de main.' },
  // .env et ses variantes du poste (.env.local, .env.production…), hors modèles .env.example.
  { decision: 'deny', motif: /(\b(cat|type|head|tail|less|more|gc|get-content|read)\b|\bselect-string\b)[^<>]*(\s|\/|\\)\.env(\.(?!example(?![\w.-]))[\w-]+)*(\s|$)/i,
    raison: 'Le fichier .env porte les secrets du poste : lire .env.example ou demander la valeur utile.' },
  // Dernier argument : un chemin, quelle que soit la forme de ses dossiers ($HOME, $(pwd)…), sauf un motif ancré (« ^\.env »).
  { decision: 'deny', motif: /\b(grep|rg)\b.*\s\S+\s+(?!\^)(\S*[\\/])?\.env(\.(?!example(?![\w.-]))[\w-]+)*$/,
    raison: 'Le fichier .env porte les secrets du poste : chercher dans .env.example.' },
  { decision: 'ask', motif: /\bgit\s+push\b.*(\s--force(-with-lease)?\b|\s-f\b|\s\+\S)/,
    raison: 'Push forcé : confirmer la branche réécrite.' },
  { decision: 'ask', motif: /\bgit\s+push\b.*\s(\S+:)?(refs\/heads\/)?main(\s|$)/,
    raison: 'Push direct sur main : les changements passent par une pull request.' },
  { decision: 'ask', motif: /\bgit\s+push\b.*(\s--tags\b|desktop-v)|\bgit\s+tag\b.*\bdesktop-v/,
    raison: 'Une étiquette desktop-v* déclenche la publication du client desktop.' },
  { decision: 'ask', motif: /\bgh\s+pr\s+merge\b/, raison: 'La fusion d’une pull request attend l’accord explicite du porteur.' },
  { decision: 'ask', motif: /\bgh\s+release\s+(create|delete|edit|upload)\b/, raison: 'Publication d’une release GitHub.' },
  { decision: 'ask', motif: /\bgit\s+reset\b.*\s--hard\b|\bgit\s+clean\b.*\s(-[a-z]*[fx]|--force\b)/,
    raison: 'Perte possible de travail non validé ou de fichiers ignorés (.env compris).' },
  { decision: 'ask', motif: /\bgit\s+worktree\s+remove\b.*(\s--force\b|\s-f\b)/,
    raison: 'Un worktree retiré de force perd son travail non validé.' },
  { decision: 'ask', motif: /(restaurer-base\.sh)/, raison: 'La restauration écrase les bases : confirmer la cible.' },
];

const OBJECTIFS_QUI_COMPILENT = new Set(['test', 'package', 'verify', 'install', 'integration-test']);

// Zones qui ne sont pas des commandes, reconnues en un seul passage de gauche à droite : la première ouverte l'emporte,
// si bien qu'une apostrophe dans un commentaire n'ouvre pas de chaîne et qu'un « # » dans une chaîne n'ouvre pas de
// commentaire.
const HEREDOC = /<<-?\s*(?<delimiteur>['"]?)(?<fin>\w+)\k<delimiteur>[\s\S]*?^\s*\k<fin>\s*$/;
const HERE_STRING = /@(?<ouvrant>['"])\r?\n[\s\S]*?^\k<ouvrant>@/;
const COMMENTAIRE = /(?<=^|\s)#[^\n]*/;
const CHAINE = /(?<guillemet>['"])(?<contenu>(?:\\.|(?!\k<guillemet>)[^\\])*)\k<guillemet>/;
const ZONES = new RegExp([HEREDOC, HERE_STRING, COMMENTAIRE, CHAINE].map((zone) => zone.source).join('|'), 'gm');
const OPTIONS_GLOBALES_GIT = /\bgit(\.exe)?(\s+(-[Cc]\s+\S+|--no-pager|--git-dir=\S+|--work-tree=\S+))+/g;

function neutraliser(...arguments_) {
  const zones = arguments_.at(-1);
  if (zones.contenu === undefined) return ' ';
  return /\s/.test(zones.contenu) ? ' "…" ' : zones.contenu;
}

/** Sous-commandes avec leurs options globales de Git : les lignes continuées sont recollées, les données neutralisées. */
function partiesBrutes(commande) {
  return commande
    .replace(/[\\`]\r?\n/g, ' ')
    .replace(ZONES, neutraliser)
    .split(/&&|\|\||[;|\n]/)
    .map((partie) => partie.trim().replace(/^(rtk\s+(proxy\s+)?)/, ''))
    .filter(Boolean);
}

/**
 * Sépare les sous-commandes. Les lignes continuées sont recollées ; les heredocs, commentaires et chaînes à plusieurs
 * mots sont des données ; les options globales de Git (« -C dossier ») sont retirées.
 */
export function sousCommandes(commande) {
  return partiesBrutes(commande).map((partie) => partie.replace(OPTIONS_GLOBALES_GIT, 'git'));
}

const OPTIONS_QUI_CREENT_OU_DETACHENT = new Set(['-b', '-B', '-c', '-C', '-d', '-f', '--detach', '--orphan', '--force']);

/**
 * Vrai pour « git checkout » ou « git switch » qui quitte `main` : branche créée, HEAD détaché ou autre branche visée.
 * Revenir sur `main` et restaurer des fichiers (« -- ») restent permis.
 */
export function quitteMain(partie) {
  const mots = partie.split(/\s+/);
  if (mots[0] !== 'git' || !['checkout', 'switch'].includes(mots[1])) return false;
  const arguments_ = mots.slice(2);
  if (arguments_.includes('--')) return false;
  if (arguments_.some((mot) => OPTIONS_QUI_CREENT_OU_DETACHENT.has(mot))) return true;
  const references = arguments_.filter((mot) => !mot.startsWith('-'));
  return references.length > 0 && references.some((reference) => reference !== 'main');
}

const DOSSIER_INCONNU = Symbol('dossier inconnu');

/** Dossier désigné par « cd <dossier> » ou « git -C <dossier> » ; `DOSSIER_INCONNU` pour un nom à espaces ou une variable. */
function dossierVise(dossier, argument) {
  if (!argument || /["'$`%]/.test(argument) || argument === '…') return DOSSIER_INCONNU;
  return resolve(dossier, argument);
}

/**
 * Refus d'un changement de branche dans la copie principale du dépôt : elle reste sur `main`, les sessions travaillent
 * dans un worktree. Le dossier suit les « cd » et les « git -C » de la commande ; un dossier inconnu n'est pas jugé.
 */
export function jugerCopiePrincipale(commande, dossierDepart, estCopiePrincipale = copiePrincipale) {
  let dossier = dossierDepart;
  for (const partie of partiesBrutes(commande)) {
    const changement = /^(?:cd|Set-Location|sl)\s+(?:-Path\s+)?(\S+)/i.exec(partie);
    if (changement) {
      dossier = dossier === DOSSIER_INCONNU ? dossier : dossierVise(dossier, changement[1]);
      continue;
    }
    const cible = /\bgit(?:\.exe)?\s+-C\s+(\S+)/.exec(partie);
    const dossierGit = cible && dossier !== DOSSIER_INCONNU ? dossierVise(dossier, cible[1]) : dossier;
    const visee = partie.replace(OPTIONS_GLOBALES_GIT, 'git');
    if (dossierGit !== DOSSIER_INCONNU && dossierGit && quitteMain(visee) && estCopiePrincipale(dossierGit)) {
      return {
        decision: 'deny',
        raison: 'La copie principale du dépôt reste sur main : travailler dans un worktree sous .claude/worktrees/ (git -C <worktree>).',
      };
    }
  }
  return undefined;
}

/** Vrai pour un build Maven qui compile sans « clean » (README : le build du serveur se lance toujours avec clean). */
export function mavenSansClean(partie) {
  const mots = partie.split(/\s+/);
  const rang = mots.findIndex((mot) => /(^|[\\/])mvn(w|\.cmd)?$/.test(mot));
  if (rang < 0) return false;
  const objectifs = mots.slice(rang + 1).filter((mot) => !mot.startsWith('-'));
  return objectifs.some((mot) => OBJECTIFS_QUI_COMPILENT.has(mot)) && !objectifs.includes('clean');
}

/** Décision la plus restrictive pour une commande : `{ decision, raison }`, ou `undefined` sans objection. */
export function juger(commande) {
  const parties = sousCommandes(commande);
  const trouvees = parties.flatMap((partie) => REGLES.filter((regle) => regle.motif.test(partie)));
  if (parties.some(mavenSansClean)) {
    trouvees.push({ decision: 'deny', raison: 'Le build du serveur se lance avec « clean » (mvn clean test, mvn clean verify).' });
  }
  const retenue = trouvees.find((regle) => regle.decision === 'deny') ?? trouvees[0];
  return retenue && { decision: retenue.decision, raison: retenue.raison };
}

function principal() {
  const entree = lireEntreeHook();
  const saisie = entree.tool_input ?? {};
  const commande = saisie.command ?? saisie.input;
  if (typeof commande !== 'string') return;
  const verdicts = [juger(commande), jugerCopiePrincipale(commande, entree.cwd ?? process.cwd())].filter(Boolean);
  const verdict = verdicts.find((candidat) => candidat.decision === 'deny') ?? verdicts[0];
  if (verdict) decider(verdict.decision, verdict.raison);
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  principal();
}
