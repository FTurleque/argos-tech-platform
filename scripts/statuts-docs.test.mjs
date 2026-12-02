// Tests du contrôle des statuts recopiés (scripts/statuts-docs.mjs) : textes construits, aucun accès au dépôt.
// Exécution : node --test scripts/*.test.mjs
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  changementsSansDate, ecartsChangementsCites, ecartsDecisionProposee, ecartsEnteteFiche, ecartsStatutsAdrCites,
} from './statuts-docs.mjs';

const STATUTS = new Map([
  ['0004', 'Remplacé'], ['0007', 'Proposé'], ['0016', 'Accepté'], ['0022', 'Accepté'], ['0026', 'Accepté'],
  ['0027', 'Accepté'],
]);

const messagesAdr = (texte) => ecartsStatutsAdrCites(texte, STATUTS).map((ecart) => `${ecart.ligne} ${ecart.message}`);

test('RI-7 : un statut recopié qui diverge du fichier de son ADR est relevé avec sa ligne', () => {
  const texte = [
    'Source : ADR-0016 (Proposé). Statut : [PROPOSITION].',
    '(ADR-0022, proposé)',
    'ADR-0004 (Proposé) ; QS-15.',
  ].join('\n');
  assert.deepEqual(messagesAdr(texte), [
    '1 ADR-0016 cité « Proposé », « Accepté » dans son fichier',
    '2 ADR-0022 cité « Proposé », « Accepté » dans son fichier',
    '3 ADR-0004 cité « Proposé », « Remplacé » dans son fichier',
  ]);
});

test('RI-7 : lien, point cité et qualificatif après le statut sont lus', () => {
  const texte = [
    '[ADR-0016](../architecture/adr/0016-a.md) (Proposé, conséquences neutres)',
    'ADR-0022 point 6 (Proposé), ADR-0022 points 4 et 6 (Proposé)',
  ].join('\n');
  assert.equal(messagesAdr(texte).length, 3);
});

test('RI-7 : un statut écrit à la suite de l’identifiant, sans parenthèse ni virgule, est lu', () => {
  assert.deepEqual(messagesAdr('le format SBOM retenu (ADR-0016 proposé).'),
    ['1 ADR-0016 cité « Proposé », « Accepté » dans son fichier']);
  assert.deepEqual(messagesAdr('ADR-0022 décision 3 remplacée pour le desktop ; ADR-0004 remplacé par ADR-0027'), []);
});

test('RI-7 : un statut au pluriel vaut pour la liste, au singulier pour le dernier ADR cité', () => {
  assert.deepEqual(messagesAdr('ADR-0007, ADR-0027 (Acceptés)'), ['1 ADR-0007 cité « Accepté », « Proposé » dans son fichier']);
  assert.deepEqual(messagesAdr('ADR-0007, ADR-0027 (Accepté)'), []);
});

test('RI-7 : un statut exact, le statut d’un point d’ADR et un ADR sans fichier ne sont pas relevés', () => {
  const texte = [
    'ADR-0016 (Accepté) ; ADR-0007 (Proposé) ; ADR-0004, remplacé par ADR-0027.',
    'ADR-0026 (point 6, Proposé) ; ADR-0026 (Accepté), point 6 [Proposé].',
    'ADR-9999 (Proposé)',
  ].join('\n');
  assert.deepEqual(messagesAdr(texte), []);
});

test('RI-8 : un ADR accepté dont la décision se dit « Proposition » est relevé, un ADR proposé ne l’est pas', () => {
  const adr = (statut) => `- **Statut** : ${statut}\n\n## Options\n\nProposition : x\n\n## Décision\n\nProposition : **option A**.\n`;
  assert.deepEqual(ecartsDecisionProposee(adr('Accepté')).map((ecart) => ecart.ligne), [9]);
  assert.deepEqual(ecartsDecisionProposee(adr('Proposé')), []);
  assert.deepEqual(ecartsDecisionProposee('- **Statut** : Accepté\n\n## Décision\n\n**Proposition : option B.**\n').length, 1);
  assert.deepEqual(ecartsDecisionProposee('- **Statut** : Accepté\n\n## Décision\n\nDécision : **option A**.\n'), []);
});

const DEPOT = { actifs: ['borner-imports'], archives: changementsSansDate(['2026-11-16-construire-radar', '2026-12-01-paginer']) };
const messagesChangements = (texte) => ecartsChangementsCites(texte, DEPOT).map((ecart) => `${ecart.ligne} ${ecart.message}`);

test('les changements archivés se nomment sans leur date', () => {
  assert.deepEqual(changementsSansDate(['2026-11-16-construire-radar']), ['construire-radar']);
});

test('RI-9 : un changement archivé dit « non archivé », « actif » ou « en cours » est relevé', () => {
  const texte = [
    '**Statut : implémenté, changement `construire-radar` non archivé.**',
    '[`paginer`](/openspec/changes/archive/2026-12-01-paginer/proposal.md) (PERF-04, actif, non archivé)',
    '| Changement en cours | [`paginer`](/openspec/changes/archive/2026-12-01-paginer/proposal.md) (PERF-04) |',
    '| Changements en cours | `2026-11-16-construire-radar` |',
  ].join('\n');
  assert.deepEqual(messagesChangements(texte), [
    '1 changement `construire-radar` archivé, cité comme non archivé',
    '2 changement `paginer` archivé, cité comme non archivé',
    '3 changement `paginer` archivé, cité comme non archivé',
    '4 changement `construire-radar` archivé, cité comme non archivé',
  ]);
});

test('RI-9 : un changement actif dit « archivé » est relevé, les citations exactes ne le sont pas', () => {
  assert.deepEqual(messagesChangements('le changement archivé `borner-imports`'), [
    '1 changement `borner-imports` actif, cité comme archivé',
  ]);
  const exact = [
    '| Changement en cours | [`borner-imports`](/openspec/changes/borner-imports/proposal.md) (INV-16) |',
    '[`paginer`](/openspec/changes/archive/2026-12-01-paginer/proposal.md) (PERF-04, archivé)',
    '`borner-imports` (non archivé) ; `paginer` borne les listes en cours de lecture.',
  ].join('\n');
  assert.deepEqual(messagesChangements(exact), []);
});

test('RI-10 : l’en-tête d’une fiche cite chaque changement qui porte un delta de sa capacité', () => {
  const fiche = [
    '# Fiche',
    '| Élément | Valeur |',
    '| Changements archivés | [`2026-12-01-paginer-listes`](x) |',
    '',
    '## Objectif',
    '`borner-imports` est cité hors de l’en-tête.',
  ].join('\n');
  assert.deepEqual(ecartsEnteteFiche(fiche, ['paginer-listes', 'borner-imports', 'paginer']), [
    'changement `borner-imports` (delta de cette capacité) absent de l’en-tête',
    'changement `paginer` (delta de cette capacité) absent de l’en-tête',
  ]);
});

test('RI-9 : « actifs », « en cours » ou « pas encore archivé » hors de la position d’un statut ne sont pas relevés', () => {
  const texte = [
    '`paginer` (20 000 impacts actifs), `paginer` (traitement en cours)',
    '`borner-imports` (pas encore archivé)',
  ].join('\n');
  assert.deepEqual(messagesChangements(texte), []);
});
