#!/usr/bin/env node
// Hook PreToolUse des outils de commande : refuse ou soumet à confirmation les commandes qui détruisent des données du
// poste, contournent un contrôle ou publient. Garde-fou contre les erreurs, pas une frontière de sécurité.
// Ne renvoie jamais « allow » et ne réécrit jamais la commande.

import { resolve } from 'node:path';
import { pathToFileURL } from 'node:url';
import { decider, lireEntreeHook } from '../lib/depot.mjs';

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

/**
 * Sépare les sous-commandes. Les lignes continuées sont recollées ; les heredocs, commentaires et chaînes à plusieurs
 * mots sont des données ; les options globales de Git (« -C dossier ») sont retirées.
 */
export function sousCommandes(commande) {
  return commande
    .replace(/[\\`]\r?\n/g, ' ')
    .replace(ZONES, neutraliser)
    .split(/&&|\|\||[;|\n]/)
    .map((partie) => partie.trim().replace(/^(rtk\s+(proxy\s+)?)/, '').replace(OPTIONS_GLOBALES_GIT, 'git'))
    .filter(Boolean);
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
  const saisie = lireEntreeHook().tool_input ?? {};
  const commande = saisie.command ?? saisie.input;
  if (typeof commande !== 'string') return;
  const verdict = juger(commande);
  if (verdict) decider(verdict.decision, verdict.raison);
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  principal();
}
