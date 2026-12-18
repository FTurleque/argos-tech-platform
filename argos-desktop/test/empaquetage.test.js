'use strict';
// Configuration d'empaquetage du client publié (bloc `build` de package.json, NOT-11-S4) : les trois fusibles Electron
// qui ouvrent le binaire à du code injecté par l'environnement ou la ligne de commande sont déclarés désactivés.
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const systemeFichiers = require('node:fs');

const MANIFESTE = JSON.parse(systemeFichiers.readFileSync(path.join(__dirname, '..', 'package.json'), 'utf8'));
const FUSIBLES_DESACTIVES = ['runAsNode', 'enableNodeOptionsEnvironmentVariable', 'enableNodeCliInspectArguments'];

test('NOT-11-S4 : build.electronFuses désactive RunAsNode, NODE_OPTIONS et l’inspection', () => {
  const fusibles = MANIFESTE.build?.electronFuses;
  assert.equal(typeof fusibles, 'object', 'build.electronFuses absent');
  for (const fusible of FUSIBLES_DESACTIVES) assert.equal(fusibles[fusible], false, fusible);
});

test('NOT-11-S4 : @electron/fuses est une dépendance de développement déclarée, jamais d’exécution', () => {
  assert.equal(typeof MANIFESTE.devDependencies?.['@electron/fuses'], 'string');
  assert.equal(MANIFESTE.dependencies?.['@electron/fuses'], undefined);
});
