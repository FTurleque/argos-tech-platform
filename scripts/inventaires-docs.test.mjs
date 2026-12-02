// Tests des contrôles d'inventaire (scripts/inventaires-docs.mjs) : textes construits, aucun accès au dépôt.
// Exécution : node --test scripts/*.test.mjs
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  ecartsMigrations, ecartsStatutsAdr, ecartsTachesPlanifiees, identitesPlanifiees, sectionDe, statutDeFichierAdr,
  statutsDeIndex, statutsDeSection91,
} from './inventaires-docs.mjs';

test("le statut d'un fichier d'ADR est le premier mot de sa ligne Statut", () => {
  assert.equal(statutDeFichierAdr('# ADR\n- **Statut** : Accepté ; décisions 2 et 3 remplacées par ADR-0048\n'), 'Accepté');
  assert.equal(statutDeFichierAdr('- **Statut** : Remplacé pour la cible (VM)'), 'Remplacé');
  assert.equal(statutDeFichierAdr('sans ligne de statut'), null);
});

test("l'index lit le statut en gras ou non, la section 9.1 la troisième colonne", () => {
  const index = '- [ADR-0001 — Titre](0001-a.md) — **Accepté** ; précise ADR-0002\n- [ADR-0007 — n8n](0007-b.md) — Proposé\n'
    + '- [ADR-0017 — VM](0017-c.md) — cible remplacée\ntexte libre\n';
  assert.deepEqual(statutsDeIndex(index), [['0001', 'Accepté'], ['0007', 'Proposé'], ['0017', null]]);
  const section = '| ID | Titre | Statut |\n|---|---|---|\n| ADR-0001 | Titre | Accepté | 2026-09-24 | — |\n'
    + '| ADR-0004 | Titre | Remplacé par ADR-0029 | 2026-09-24 | — |\n';
  assert.deepEqual(statutsDeSection91(section), [['0001', 'Accepté'], ['0004', 'Remplacé']]);
});

const trois = (statut) => [['0001', statut]];

test('RI-1 : trois statuts égaux sont acceptés', () => {
  assert.deepEqual(ecartsStatutsAdr({ fichiers: trois('Accepté'), index: trois('Accepté'), section: trois('Accepté') }), []);
});

test('RI-1 : un statut divergent, un ADR absent et une entrée sans fichier sont relevés', () => {
  const ecarts = ecartsStatutsAdr({
    fichiers: [['0001', 'Accepté'], ['0002', 'Proposé']],
    index: [['0001', 'Proposé'], ['0002', 'Proposé'], ['0009', 'Accepté']],
    section: [['0001', 'Accepté']],
  });
  assert.deepEqual(ecarts, [
    "ADR-0001 : statut « Proposé » dans l'index des ADR, « Accepté » dans son fichier",
    'ADR-0002 absent de arc42 §9.1',
    "ADR-0009 listé dans l'index des ADR sans fichier d'ADR",
  ]);
});

test('RI-1 : un statut illisible aux trois endroits est relevé, même quand les trois valeurs sont égales', () => {
  assert.deepEqual(ecartsStatutsAdr({ fichiers: trois(null), index: trois(null), section: trois(null) }), [
    "ADR-0001 : statut illisible dans les fichiers d'ADR",
    "ADR-0001 : statut illisible dans l'index des ADR",
    'ADR-0001 : statut illisible dans arc42 §9.1',
  ]);
});

test('RI-1 : un numéro listé deux fois est relevé', () => {
  const ecarts = ecartsStatutsAdr({
    fichiers: trois('Accepté'), index: trois('Accepté'), section: [['0001', 'Accepté'], ['0001', 'Accepté']],
  });
  assert.deepEqual(ecarts, ['ADR-0001 listé deux fois dans arc42 §9.1']);
});

const PERSISTANCE = '## 8.7 Persistance\n\ntexte\n\n| Version | Fichier |\n|---|---|\n| V1 | `V1__socle.sql` |\n| V25 | `V25__x.sql` |\n';

test('RI-2 : migrations et lignes concordantes sont acceptées', () => {
  assert.deepEqual(ecartsMigrations(PERSISTANCE, ['V1__socle.sql', 'V25__x.sql', 'README.md']), []);
});

test('RI-2 : une ligne répétée est relevée', () => {
  const doublee = `${PERSISTANCE}| V25 | \`V25__x.sql\` |\n`;
  assert.deepEqual(ecartsMigrations(doublee, ['V1__socle.sql', 'V25__x.sql']), ['ligne V25 répétée en §8.7']);
});

test('RI-2 : une migration sans ligne et une ligne sans fichier sont relevées', () => {
  assert.deepEqual(ecartsMigrations(PERSISTANCE, ['V1__socle.sql', 'V26__y.sql']), [
    'ligne V25 de §8.7 sans fichier de migration', 'migration V26 sans ligne en §8.7',
  ]);
});

const RESILIENCE = [
  '## 8.5 Résilience', '', 'Autre tableau', '', '| `pas-une-tache` | `x` |', '', '### Tâches planifiées', '',
  'Cette liste tient l\'inventaire à jour (2 tâches).', '', '| Identité | Module |', '|---|---|',
  '| `tache-a` | `signal` |', '| `tache-b` | `alerting` |', '', 'Exécuteurs', '', '### Suite',
].join('\n');

test('RI-3 : identités et lignes concordantes avec un décompte exact sont acceptées', () => {
  assert.deepEqual(ecartsTachesPlanifiees(RESILIENCE, ['tache-a', 'tache-b']), []);
});

test("RI-3 : une identité sans ligne, une ligne sans identité et un décompte faux sont relevés", () => {
  assert.deepEqual(ecartsTachesPlanifiees(RESILIENCE, ['tache-a', 'tache-c']), [
    'ligne tache-b de §8.5 sans @Scheduled', 'tâche tache-c sans ligne en §8.5',
  ]);
  assert.deepEqual(ecartsTachesPlanifiees(RESILIENCE.replace('(2 tâches)', '(3 tâches)'), ['tache-a', 'tache-b']),
    ['§8.5 annonce 3 tâches pour 2 lignes']);
  assert.deepEqual(ecartsTachesPlanifiees(RESILIENCE.replace('(2 tâches)', ''), ['tache-a', 'tache-b']),
    ["décompte « (N tâches) » absent de l'introduction de §8.5"]);
});

test('RI-3 : une ligne répétée est relevée', () => {
  const doublee = RESILIENCE.replace('| `tache-b` | `alerting` |', '| `tache-b` | `alerting` |\n| `tache-b` | `alerting` |');
  assert.deepEqual(ecartsTachesPlanifiees(doublee, ['tache-a', 'tache-b']),
    ['ligne tache-b répétée en §8.5', '§8.5 annonce 2 tâches pour 3 lignes']);
});

test("les identités littérales des annotations @Scheduled sont lues, une identité calculée est ignorée", () => {
  const source = [
    '@Scheduled(identity = "tache-a", every = "{x}",', '    concurrentExecution = SKIP)', 'void a() {}',
    '@Scheduled(cron = "{y}", identity = "tache-b")', 'void b() {}', '@Scheduled(identity = NOM, every = "1s")',
  ].join('\n');
  assert.deepEqual(identitesPlanifiees(source), ['tache-a', 'tache-b']);
});

test('une section Markdown s\'arrête au titre suivant de même niveau ou supérieur', () => {
  const texte = '# Haut\n## A\nligne a\n### sous\nligne sous\n## B\nligne b\n';
  assert.equal(sectionDe(texte, '## A', 2), '\nligne a\n### sous\nligne sous');
  assert.equal(sectionDe(texte, '## C', 2), '');
  assert.equal(sectionDe('## A\nligne\n## B', '## A', 2), '\nligne');
});
