// Tests du contrôle documentaire (scripts/verifier-docs.mjs) : chemins cités en code en ligne, README des sous-projets.
// Exécution : node --test scripts/*.test.mjs (aucune dépendance, aucun accès réseau).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtempSync, mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { tmpdir } from 'node:os';
import {
  ancresDeMethodes, blocsDeCode, cheminsCites, ecartsTachesCitees, methodeDeclaree, pointsVirgulesDeSequence, readmeSousProjets,
} from './verifier-docs.mjs';

test('un chemin de fichier ou de dossier du dépôt cité en code est relevé, ancre et ligne retirées', () => {
  const ligne = 'voir `/openspec/specs/comptes-acces/spec.md#acc-01`, `scripts/verifier-docs.mjs:12` et `docs/deploiement/`';
  assert.deepEqual(cheminsCites(ligne),
    ['openspec/specs/comptes-acces/spec.md', 'scripts/verifier-docs.mjs', 'docs/deploiement']);
});

test('les motifs, chemins générés, noms sans extension et dossiers hors dépôt ne sont pas relevés', () => {
  const ligne = [
    '`docs/specifications/<capability-path>.md`', '`argos-server/target/site/jacoco/index.html`',
    '`openspec/changes/*/tasks.md`', '`e2e/chaine-front`', '`io.argos.mcp`', '`ARGOS_DB_URL`',
    '`npm --prefix e2e test`', '`src/main.js`',
  ].join(' ');
  assert.deepEqual(cheminsCites(ligne), []);
});

test('un audit daté cité en code est relevé comme tout fichier du dépôt', () => {
  assert.deepEqual(cheminsCites('voir `docs/audit/2026-11-21/findings.md`'), ['docs/audit/2026-11-21/findings.md']);
});

test('seuls les README des dossiers de premier niveau hors docs, openspec et dossiers cachés sont retenus', () => {
  const racine = mkdtempSync(join(tmpdir(), 'argos-docs-'));
  try {
    for (const dossier of ['argos-server', 'e2e', 'docs', '.github', 'sans-readme']) mkdirSync(join(racine, dossier));
    for (const dossier of ['argos-server', 'e2e', 'docs', '.github']) writeFileSync(join(racine, dossier, 'README.md'), '# x\n');
    assert.deepEqual(readmeSousProjets(racine), [join(racine, 'argos-server', 'README.md'), join(racine, 'e2e', 'README.md')]);
  } finally {
    rmSync(racine, { recursive: true, force: true });
  }
});

const CLASSE_TEST = 'argos-server/src/test/java/io/argos/chain/ParcoursIaTest.java';

test("une ancre de méthode d'un chemin Java cité est relevée, un chemin sans ancre ou non Java est ignoré", () => {
  const ligne = `voir \`${CLASSE_TEST}#iag02S1Refuse\`, \`scripts/verifier-docs.mjs#fonction\` et \`${CLASSE_TEST}\``;
  assert.deepEqual(ancresDeMethodes(ligne), [{ chemin: CLASSE_TEST, methode: 'iag02S1Refuse' }]);
});

test("une méthode déclarée est trouvée, une méthode absente ou seulement commentée ne l'est pas", () => {
  const source = ['class T {', '  // void commentee() {}', '  @Test', '  void presente() {', '  }', '}'].join('\n');
  assert.equal(methodeDeclaree(source, 'presente'), true);
  assert.equal(methodeDeclaree(source, 'absente'), false);
  assert.equal(methodeDeclaree(source, 'commentee'), false);
  assert.equal(methodeDeclaree(source, 'pres'), false);
});

test('les blocs de code sont délimités avec leur langage et un bloc non fermé est signalé', () => {
  const texte = ['```mermaid', 'flowchart TD', '```', 'texte', '```java', 'x'].join('\n');
  const { blocs, ligneNonFermee } = blocsDeCode(texte);
  assert.deepEqual(blocs, [{ langage: 'mermaid', ligneDebut: 0, corps: ['flowchart TD'] }]);
  assert.equal(ligneNonFermee, 4);
});

test('un « ; » dans un message ou une note de séquence est relevé, y compris avec des fins de ligne CRLF', () => {
  const corps = ['sequenceDiagram', 'A->>B: lire ; écrire', 'A-->>B: réponse', 'Note over A: attendre ; reprendre', 'B--)A: ok\r'];
  assert.deepEqual(pointsVirgulesDeSequence(corps), [1, 3]);
  assert.deepEqual(pointsVirgulesDeSequence(['sequenceDiagram\r', 'A->>B: lire ; écrire\r']), [1]);
});

test('un « ; » hors message de séquence ou hors sequenceDiagram est ignoré', () => {
  assert.deepEqual(pointsVirgulesDeSequence(['sequenceDiagram', 'participant A as Acteur', 'A->>B: lire, écrire']), []);
  assert.deepEqual(pointsVirgulesDeSequence(['flowchart TD', 'A -->|oui ; non| B']), []);
});

const TACHES = '- [x] 3.1 Créer la migration\n- [ ] 3.2 Écrire le test\n';
const lireTaches = (changement) => (changement === 'archive/2026-11-20-chaine' ? TACHES : null);
const LIEN = '[tasks](/openspec/changes/archive/2026-11-20-chaine/tasks.md)';

test("une tâche citée dans l'état du tasks.md du changement nommé est acceptée", () => {
  assert.deepEqual(ecartsTachesCitees(`Matrice : ${LIEN}. Tâche 3.1 cochée ; tâche 3.2 décochée.`, lireTaches), []);
});

test("une tâche citée décochée alors qu'elle est cochée est une erreur", () => {
  const ecarts = ecartsTachesCitees(`Matrice : ${LIEN}. Tâche 3.1 décochée : à valider.`, lireTaches);
  assert.equal(ecarts.length, 1);
  assert.equal(ecarts[0].niveau, 'erreur');
  assert.equal(ecarts[0].ligne, 1);
  assert.match(ecarts[0].message, /cochée dans le tasks\.md de archive\/2026-11-20-chaine/);
});

test('une tâche citée sans changement identifiable est un avertissement, une tâche absente une erreur', () => {
  assert.deepEqual(ecartsTachesCitees('Tâche 3.1 cochée.', lireTaches).map((ecart) => ecart.niveau), ['avertissement']);
  assert.deepEqual(ecartsTachesCitees(`${LIEN} Tâche 9.9 cochée.`, lireTaches).map((ecart) => ecart.niveau), ['erreur']);
  assert.deepEqual(ecartsTachesCitees('[x](/openspec/changes/inconnu/tasks.md) Tâche 3.1 cochée.', lireTaches)
    .map((ecart) => ecart.niveau), ['erreur']);
});

test("dans un tableau, le changement d'une ligne ne s'applique pas à la ligne suivante", () => {
  const texte = `| a | ${LIEN} Tâche 3.1 cochée |\n| b | Tâche 3.1 cochée |`;
  assert.deepEqual(ecartsTachesCitees(texte, lireTaches).map((ecart) => [ecart.ligne, ecart.niveau]), [[2, 'avertissement']]);
});
