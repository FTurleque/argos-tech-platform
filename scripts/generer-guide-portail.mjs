#!/usr/bin/env node
// Guide du portail en Markdown (docs/user/portail.md), produit depuis le « Guide utilisateur » livré avec l'IHM
// (argos-ui/src/contenu/guide.ts et guide-rubriques.json) et ses captures : un seul texte à tenir pour les deux.
// generer-guide-portail.test.mjs refuse un fichier versionné différent de celui-ci (job « outils » de la CI).
//
// Usage : node scripts/generer-guide-portail.mjs            réécrit le guide
//         node scripts/generer-guide-portail.mjs --verifier compare seulement
// Codes de sortie : 0 conforme ou écrit, 1 écart trouvé, 2 usage invalide.

import { readFileSync, writeFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import {
  CHARGEMENT_GUIDE,
  INTRODUCTION_GUIDE,
  LIBELLES_RESERVE,
  REPARTITION_GUIDE,
  RUBRIQUES_GUIDE,
} from '../argos-ui/src/contenu/guide.ts';

export const CHEMIN_GUIDE = fileURLToPath(new URL('../docs/user/portail.md', import.meta.url));
const CAPTURES = '../../argos-ui/src/assets/guide';
const MENU_ABONNER = 'S’abonner';

/** Texte seul de l'IHM rendu littéral en Markdown. */
export function litteral(texte) {
  return texte.replace(/[\\`*_[\]#]/g, String.raw`\$&`);
}

function etapes(liste) {
  return liste.map((etape, rang) => `${rang + 1}. ${litteral(etape)}`).join('\n');
}

function section(titre, paragraphes, suite = []) {
  return [`## ${litteral(titre)}`, ...paragraphes.map(litteral), ...suite].join('\n\n');
}

function rubriqueEnMarkdown(rubrique) {
  const acces = [
    rubrique.sousMenu && `Menu « ${rubrique.sousMenu} »`,
    rubrique.reserve && LIBELLES_RESERVE[rubrique.reserve],
  ].filter(Boolean).join(' · ');
  const { fichier, alternative, legende } = rubrique.capture;
  return section(rubrique.menu, [], [
    ...(acces ? [`*${acces}*`] : []),
    ...rubrique.paragraphes.map(litteral),
    '**Pas à pas**',
    etapes(rubrique.etapes),
    `![${litteral(alternative)}](${CAPTURES}/${fichier})`,
    `*${litteral(legende)}*`,
  ]);
}

/** Guide complet, dans l'ordre de la barre de navigation. */
export function guideEnMarkdown(rubriques = RUBRIQUES_GUIDE) {
  const premiereDuMenu = rubriques.findIndex((rubrique) => rubrique.sousMenu === MENU_ABONNER);
  const pages = rubriques.map(rubriqueEnMarkdown);
  const repartition = section('S’abonner : ce qui va où', REPARTITION_GUIDE);
  if (premiereDuMenu >= 0) pages.splice(premiereDuMenu, 0, repartition);
  return `${[
    '# Le portail, page par page',
    '<!-- Fichier produit par scripts/generer-guide-portail.mjs : modifier argos-ui/src/contenu/guide-rubriques.json. -->',
    'Ce guide est aussi dans l’application, menu « À propos », « Guide utilisateur ». Les captures montrent des données fictives.',
    ...INTRODUCTION_GUIDE.map(litteral),
    ...pages,
    section('Quand une page ne se charge pas', CHARGEMENT_GUIDE.paragraphes, ['**Pas à pas**', etapes(CHARGEMENT_GUIDE.etapes)]),
  ].join('\n\n')}\n`;
}

/** Vrai quand le guide versionné est celui que produit l'IHM, fins de ligne mises à part. */
export function guideAJour() {
  return readFileSync(CHEMIN_GUIDE, 'utf8').replaceAll('\r\n', '\n') === guideEnMarkdown();
}

function principal(options) {
  if (options.length === 0) {
    writeFileSync(CHEMIN_GUIDE, guideEnMarkdown());
    return 0;
  }
  if (options.length > 1 || options[0] !== '--verifier') {
    console.error('ERREUR usage : node scripts/generer-guide-portail.mjs [--verifier]');
    return 2;
  }
  if (guideAJour()) return 0;
  console.error('ERREUR docs/user/portail.md:1 : guide différent de celui de l’IHM ; lancer node scripts/generer-guide-portail.mjs');
  return 1;
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  process.exitCode = principal(process.argv.slice(2));
}
