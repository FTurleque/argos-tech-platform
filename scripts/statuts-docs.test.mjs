// Tests du contrôle des statuts recopiés (scripts/statuts-docs.mjs) : textes construits, aucun accès au dépôt.
// Exécution : node --test scripts/*.test.mjs
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  changementsSansDate, ecartsChangementsCites, ecartsDecisionProposee, ecartsEnteteFiche, ecartsStatutsAdrCites,
} from './statuts-docs.mjs';

const STATUTS = new Map([
  ['ADR-0004', 'Remplacé'], ['ADR-0007', 'Proposé'], ['ADR-0016', 'Accepté'], ['ADR-0022', 'Accepté'], ['ADR-0026', 'Accepté'],
  ['ADR-0027', 'Accepté'],
]);

const STATUTS_ACTIFS = new Map([...STATUTS, ['SEC-0055', 'Accepté']]);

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

test('RI-7 : un identifiant à préfixe de domaine est contrôlé comme un ADR numéroté', () => {
  const messages = (texte) => ecartsStatutsAdrCites(texte, STATUTS_ACTIFS).map((ecart) => ecart.message);
  assert.deepEqual(messages('SEC-0055 (Proposé)'), ['SEC-0055 cité « Proposé », « Accepté » dans son fichier']);
  assert.deepEqual(messages('[SEC-0055 — Isolation](SEC-0055-a.md) (Accepté)'), []);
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

test('RI-8 : la section Decision d’un ADR au format Archgate est lue', () => {
  const adr = '- **Statut** : Accepté\n\n## Decision\n\nProposition : **option A**.\n';
  assert.deepEqual(ecartsDecisionProposee(adr).map((ecart) => ecart.ligne), [5]);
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

const CITE_ACCEPTE = ['1 ADR-0016 cité « Proposé », « Accepté » dans son fichier'];

test('RI-7 : un statut écrit après un lien dont le texte ou le titre porte un intitulé est lu', () => {
  assert.deepEqual(messagesAdr('[ADR-0016 — Espaces et RLS](../adr/0016-a.md) (Proposé)'), CITE_ACCEPTE);
  assert.deepEqual(messagesAdr('[ADR-0016](../adr/0016-a.md "Espaces (RLS)") (Proposé)'), CITE_ACCEPTE);
  assert.deepEqual(messagesAdr('[la décision ADR-0016](../adr/0016-a.md), proposé'), CITE_ACCEPTE);
});

test('RI-7 : un identifiant entre accents graves ou en gras est lu', () => {
  assert.deepEqual(messagesAdr('`ADR-0016` (Proposé)'), CITE_ACCEPTE);
  assert.deepEqual(messagesAdr('**ADR-0016** (Proposé)'), CITE_ACCEPTE);
  assert.deepEqual(messagesAdr('[`ADR-0016`](../adr/0016-a.md) (Proposé)'), CITE_ACCEPTE);
  assert.deepEqual(messagesAdr('**[ADR-0016](../adr/0016-a.md)**, proposé'), CITE_ACCEPTE);
  assert.deepEqual(messagesAdr('`ADR-0007`, **ADR-0027** (Acceptés)'),
    ['1 ADR-0007 cité « Accepté », « Proposé » dans son fichier']);
});

test('RI-7 : un lien voisin d’un ADR ne lui prête pas le statut d’une autre phrase', () => {
  assert.deepEqual(messagesAdr('`ADR-0016` (Accepté) ; voir [la fiche](x.md) (proposée au porteur)'), []);
  assert.deepEqual(messagesAdr('**ADR-0016** et la [fiche proposée](x.md)'), []);
});

test('RI-8 : une décision « Proposition » écrite en item de liste ou entre crochets est relevée', () => {
  const decision = (ligne) => ecartsDecisionProposee(`- **Statut** : Accepté\n\n## Décision\n\n${ligne}\n`).length;
  for (const ligne of ['- Proposition : A', '* **Proposition** : A', '1. Proposition : A', '[PROPOSITION] A',
    '- [PROPOSITION] A', '**[PROPOSITION — porteur]** A', '  - [PROPOSITION] A']) {
    assert.equal(decision(ligne), 1, ligne);
  }
  for (const ligne of ['- La proposition d’un assistant n’est pas une décision.', '4. [Proposé] Accès extérieur',
    '- Propositions écartées : B']) {
    assert.equal(decision(ligne), 0, ligne);
  }
});

test('RI-9 : « changement actif `x` », « `x`, non archivé » et la ligne « Changement actif » sont relevés', () => {
  const ecart = ['1 changement `construire-radar` archivé, cité comme non archivé'];
  for (const ligne of [
    'le changement actif `construire-radar`',
    'les changements en cours `construire-radar`',
    'le changement non archivé [`construire-radar`](x.md)',
    '`construire-radar`, non archivé',
    '[`construire-radar`](x.md), actif.',
    '| Changement actif | `construire-radar` |',
    '| Changements actifs | [`construire-radar`](x.md) |',
  ]) {
    assert.deepEqual(messagesChangements(ligne), ecart, ligne);
  }
});

test('RI-9 : un changement réellement actif et un « en cours » à complément ne sont pas relevés', () => {
  assert.deepEqual(messagesChangements([
    'le changement actif `borner-imports`, `borner-imports`, non archivé',
    '| Changement actif | `borner-imports` |',
    '`paginer`, en cours de lecture ; `paginer`, actifs compris',
    'aucun changement actif ne touche `paginer`',
  ].join('\n')), []);
});

test('RI-7 : une cible de lien orpheline et un intitulé qui porte un autre ADR gardent leur statut lisible', () => {
  assert.deepEqual(messagesAdr('ADR-0016](../adr/0016-a.md) (Proposé)'), CITE_ACCEPTE);
  assert.deepEqual(messagesAdr('[ADR-0007 — suite de ADR-0016 (Proposé)](a.md)'), CITE_ACCEPTE);
  assert.deepEqual(messagesAdr('[ADR-0007 - voir ADR-0016, proposé](a.md)'), CITE_ACCEPTE);
});

test('RI-9 : une ligne « Changement actif » qui dit « aucun » ne déclare aucun changement en cours', () => {
  assert.deepEqual(messagesChangements('| Changement actif | aucun (dernier : `paginer`, archivé) |'), []);
});

test('RI-7 : un statut écrit après un tiret ou après « est » est lu', () => {
  const ecart = ['1 ADR-0016 cité « Proposé », « Accepté » dans son fichier'];
  assert.deepEqual(messagesAdr('### 5.4.6 Baromètres (ADR-0016 — proposé)'), ecart);
  assert.deepEqual(messagesAdr('Statut : [ADR-0016](../adr/0016-a.md) est `Proposé` et le code existe.'), ecart);
  assert.deepEqual(messagesAdr('ADR-0016 – proposé'), ecart);
});

test('RI-7 : après un tiret ou « est », un statut exact et l’intitulé d’un lien ne sont pas relevés', () => {
  for (const ligne of ['ADR-0016 — Accepté', 'ADR-0016 est `Accepté`', '[ADR-0016 — Profil emploi : proposé au porteur](a.md)',
    'ADR-0016 est un cadre proposé', 'ADR-0016 — cadre proposé']) {
    assert.deepEqual(messagesAdr(ligne), [], ligne);
  }
});

test('RI-7 : un statut écrit après « sont » vaut pour toute la liste', () => {
  assert.deepEqual(messagesAdr('ADR-0016 et ADR-0022 sont proposés'), [
    '1 ADR-0016 cité « Proposé », « Accepté » dans son fichier',
    '1 ADR-0022 cité « Proposé », « Accepté » dans son fichier',
  ]);
  assert.deepEqual(messagesAdr('ADR-0016 et ADR-0022 sont `Acceptés` ; ADR-0016 et ADR-0007 sont des cadres proposés'), []);
});

const REJETE = new Map([...STATUTS, ['ADR-0012', 'Rejeté']]);
const messagesTableau = (texte) => ecartsStatutsAdrCites(texte, REJETE).map((ecart) => `${ecart.ligne} ${ecart.message}`);

test('RI-7 : un statut placé dans une cellule avant celle de son ADR est lu', () => {
  assert.deepEqual(messagesTableau('| n8n | Proposé, non utilisé | ADR-0012 |\r\n| IA | n8n | Décision proposée | [ADR-0012 — n8n](a.md) |'), [
    '1 ADR-0012 cité « Proposé », « Rejeté » dans son fichier',
    '2 ADR-0012 cité « Proposé », « Rejeté » dans son fichier',
  ]);
  assert.deepEqual(messagesTableau('| IA | **Décision proposée** | ADR-0016 (remplace ADR-0004) |'), CITE_ACCEPTE);
});

test('RI-7 : un tableau au statut exact, à plusieurs ADR ou sans cellule de statut n’est pas relevé', () => {
  for (const ligne of ['| n8n | Rejeté (2026-12-19) | ADR-0012 |', '| Stockage | Décision acceptée | ADR-0016 + ADR-0012 |',
    '| ADR-0012 | Une proposition acceptée par lot | 3 |', '| Hébergement | Proposé | ADR à venir |',
    'Proposé | ADR-0016 hors tableau']) {
    assert.deepEqual(messagesTableau(ligne), [], ligne);
  }
});
