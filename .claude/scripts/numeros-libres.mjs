#!/usr/bin/env node
// Numéros d'ADR et de migration Flyway libres dans toutes les branches (historique compris) et tous les worktrees,
// fichiers non validés compris.
// Usage : node .claude/scripts/numeros-libres.mjs

import { existsSync, readdirSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { pathToFileURL } from 'node:url';
import { RACINE, branchePrincipale, lignesGit } from '../lib/depot.mjs';

export const DOSSIER_ADR = 'docs/architecture/adr';
export const DOSSIER_MIGRATIONS = 'argos-server/src/main/resources/db/migration';
const MOTIF_ADR = /(?:^|\/)(?:[A-Z]+-)?(\d{4})-[^/]+\.md$/;
const MOTIF_MIGRATION = /(?:^|\/)V(\d+)__[^/]+\.sql$/;

/** Numéros distincts d'une liste de chemins, avec les noms de fichiers qui les portent. */
export function numerosPortes(chemins, motif) {
  const numeros = new Map();
  for (const chemin of chemins) {
    const correspondance = motif.exec(chemin);
    if (!correspondance) continue;
    const numero = Number(correspondance[1]);
    if (!numeros.has(numero)) numeros.set(numero, new Set());
    numeros.get(numero).add(chemin.split('/').at(-1));
  }
  return numeros;
}

/** Premier entier strictement positif absent des numéros pris. */
export function premierLibre(numeros) {
  let candidat = 1;
  while (numeros.has(candidat)) candidat++;
  return candidat;
}

/** Numéro qui suit le plus grand : Flyway refuse une migration inférieure à la dernière appliquée. */
export function suivant(numeros) {
  return Math.max(0, ...numeros.keys()) + 1;
}

function worktrees() {
  return lignesGit(['worktree', 'list', '--porcelain'])
    .filter((ligne) => ligne.startsWith('worktree '))
    .map((ligne) => ligne.slice('worktree '.length));
}

/** Chemins d'un dossier connus de l'historique de toutes les références et présents dans les worktrees. */
function cheminsConnus(dossier) {
  const historique = lignesGit(['log', '--all', '--name-only', '--pretty=format:', '--', dossier]);
  const surDisque = [RACINE, ...worktrees()]
    .map((racine) => join(racine, dossier))
    .filter((chemin) => existsSync(chemin))
    .flatMap((chemin) => readdirSync(chemin).map((nom) => `${dossier}/${nom}`));
  return [...historique, ...surDisque];
}

/**
 * Collisions entre branches : numéros absents de la branche principale et portés par plusieurs noms de fichiers. Un
 * numéro fusionné qui a connu d'autres noms dans l'historique n'est pas une collision.
 */
export function collisions(numeros, fusionnes) {
  return [...numeros.entries()].filter(([numero, noms]) => noms.size > 1 && !fusionnes.has(numero))
    .map(([numero, noms]) => `${numero} : ${[...noms].join(', ')}`);
}

function surBranchePrincipale(dossier, motif) {
  const base = branchePrincipale();
  return numerosPortes(base ? lignesGit(['ls-tree', '-r', '--name-only', base, '--', dossier]) : [], motif);
}

export function releverNumeros() {
  const adr = numerosPortes(cheminsConnus(DOSSIER_ADR), MOTIF_ADR);
  const migrations = numerosPortes(cheminsConnus(DOSSIER_MIGRATIONS), MOTIF_MIGRATION);
  return {
    adr: String(premierLibre(adr)).padStart(4, '0'),
    migration: suivant(migrations),
    collisionsAdr: collisions(adr, surBranchePrincipale(DOSSIER_ADR, MOTIF_ADR)),
    collisionsMigrations: collisions(migrations, surBranchePrincipale(DOSSIER_MIGRATIONS, MOTIF_MIGRATION)),
  };
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  const releve = releverNumeros();
  console.log(`ADR : premier numéro libre ADR-${releve.adr}`);
  console.log(`Migration Flyway : prochaine V${releve.migration}`);
  for (const ligne of releve.collisionsAdr) console.log(`Collision d’ADR non fusionnés, numéro ${ligne}`);
  for (const ligne of releve.collisionsMigrations) console.log(`Collision de migrations non fusionnées, V${ligne}`);
  console.log('Vérifier aussi les numéros réservés par les changements OpenSpec actifs et arc42 §8.7.');
}
