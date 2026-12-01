#!/usr/bin/env node
// Hook SessionStart : état du dépôt utile avant d'écrire (branche, travail en cours, worktrees parallèles, changements
// OpenSpec actifs, numéros d'ADR et de migration libres). La sortie standard est ajoutée au contexte de la session.

import { existsSync, readdirSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { pathToFileURL } from 'node:url';
import { RACINE, git, lignesGit } from '../lib/depot.mjs';
import { releverNumeros } from '../scripts/numeros-libres.mjs';

const ELEMENTS_LISTES = 12;

function liste(elements) {
  const reste = elements.length - ELEMENTS_LISTES;
  return elements.slice(0, ELEMENTS_LISTES).join(', ') + (reste > 0 ? ` (+${reste})` : '');
}

function changementsActifs() {
  const dossier = join(RACINE, 'openspec', 'changes');
  if (!existsSync(dossier)) return [];
  return readdirSync(dossier, { withFileTypes: true })
    .filter((element) => element.isDirectory() && element.name !== 'archive')
    .map((element) => element.name);
}

function autresWorktrees() {
  const ici = resolve(RACINE).toLowerCase();
  return (git(['worktree', 'list', '--porcelain']) ?? '').split('\n\n')
    .map((bloc) => ({
      chemin: /^worktree (.+)$/m.exec(bloc)?.[1],
      branche: /^branch refs\/heads\/(.+)$/m.exec(bloc)?.[1] ?? 'détaché',
    }))
    .filter((arbre) => arbre.chemin && resolve(arbre.chemin).toLowerCase() !== ici)
    .map((arbre) => `${arbre.branche} (${arbre.chemin})`);
}

/** Résumé de l'état du dépôt, une information par ligne. */
export function resume() {
  const branche = git(['branch', '--show-current'])?.trim() || 'HEAD détaché';
  const modifies = lignesGit(['status', '--porcelain']).length;
  const arbres = autresWorktrees();
  const changements = changementsActifs();
  const numeros = releverNumeros();
  return [
    'État du dépôt ARGOS au démarrage de la session :',
    `- branche ${branche}, ${modifies} fichier(s) modifié(s) ou non suivi(s)`,
    arbres.length > 0 ? `- autres worktrees (travail parallèle, ne pas toucher) : ${liste(arbres)}` : undefined,
    changements.length > 0 ? `- changements OpenSpec actifs (${changements.length}) : ${liste(changements)}` : undefined,
    `- numéros libres toutes branches : ADR-${numeros.adr}, migration V${numeros.migration}`,
  ].filter(Boolean).join('\n');
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  console.log(resume());
}
