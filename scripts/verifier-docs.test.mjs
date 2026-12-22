// Tests du contrôle documentaire (scripts/verifier-docs.mjs) : diagrammes, tâches citées, README des sous-projets.
// Exécution : node --test scripts/*.test.mjs (aucune dépendance, aucun accès réseau).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { copyFileSync, mkdtempSync, mkdirSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { tmpdir } from 'node:os';
import { spawnSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import {
  blocsDeCode, ecartsTachesCitees, pointsVirgulesDeSequence, readmeSousProjets, typeMermaid,
} from './verifier-docs.mjs';

// Le contrôle et les modules qu'il importe.
const SCRIPTS_DU_CONTROLE = ['verifier-docs.mjs', 'citations-docs.mjs', 'inventaires-docs.mjs', 'statuts-docs.mjs',
  'versions-docs.mjs', 'verifier-configuration.mjs'];

function copierControle(depot) {
  mkdirSync(join(depot, 'scripts'), { recursive: true });
  for (const script of SCRIPTS_DU_CONTROLE) {
    copyFileSync(fileURLToPath(new URL(script, import.meta.url)), join(depot, 'scripts', script));
  }
}

// Le script contrôle le dépôt qui le contient : il est copié dans un dépôt jetable réduit à une archive.
test('des changements archivés, les diagrammes sont à rendre et les « ; » refusés, sans contrôle des liens ni des chemins', () => {
  const depot = mkdtempSync(join(tmpdir(), 'argos-archives-'));
  try {
    const archive = join(depot, 'openspec', 'changes', 'archive', '2026-01-01-exemple');
    for (const dossier of [archive, join(depot, 'scripts')]) mkdirSync(dossier, { recursive: true });
    copierControle(depot);
    writeFileSync(join(archive, 'design.md'), [
      '[lien mort](absent.md) et `docs/absent.md`', '',
      '```mermaid', 'flowchart TD', '  A --> B', '```', '',
      '```mermaid', 'sequenceDiagram', '  A->>B: lire ; écrire', '```', '',
    ].join('\n'));
    const { stdout } = spawnSync(process.execPath, [join(depot, 'scripts', 'verifier-docs.mjs')], { encoding: 'utf8' });
    assert.match(stdout, /Blocs Mermaid : 2 \(flowchart, sequenceDiagram\)/);
    assert.match(stdout, /2026-01-01-exemple\/design\.md:10 « ; »/);
    assert.doesNotMatch(stdout, /absent\.md/);
  } finally {
    rmSync(depot, { recursive: true, force: true });
  }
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

test("l'en-tête YAML et les commentaires %% d'un bloc Mermaid ne masquent pas son type", () => {
  assert.equal(typeMermaid(['---', 'title: x', '---', '%% note', 'sequenceDiagram']), 'sequenceDiagram');
  assert.equal(typeMermaid(['', 'flowchart TD']), 'flowchart');
  assert.equal(typeMermaid(['%% seulement']), undefined);
  assert.deepEqual(pointsVirgulesDeSequence(['---', 'title: x', '---', 'sequenceDiagram', 'A->>B: a ; b']), [4]);
  assert.deepEqual(pointsVirgulesDeSequence(['sequenceDiagram', '%% A->>B: a ; b']), []);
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

test("le changement d'un item de liste ou d'un titre ne s'applique pas à l'item ou au titre suivant", () => {
  const itemsDeListe = `- voir ${LIEN}\n- Tâche 3.1 décochée`;
  assert.deepEqual(ecartsTachesCitees(itemsDeListe, lireTaches).map((ecart) => [ecart.ligne, ecart.niveau]), [[2, 'avertissement']]);
  const titres = `# ${LIEN}\n## Tâche 3.1 cochée`;
  assert.deepEqual(ecartsTachesCitees(titres, lireTaches).map((ecart) => [ecart.ligne, ecart.niveau]), [[2, 'avertissement']]);
});

test("un chemin de changement cité en code, sans « / » initial, désigne le changement de la citation", () => {
  const texte = '`openspec/changes/archive/2026-11-20-chaine/tasks.md:62` Tâche 3.1 cochée.';
  assert.deepEqual(ecartsTachesCitees(texte, lireTaches), []);
});

test('une tâche citée dans un bloc de code est ignorée', () => {
  assert.deepEqual(ecartsTachesCitees('```\nTâche 3.1 décochée\n```', lireTaches), []);
});

test("dans un tableau, le changement d'une ligne ne s'applique pas à la ligne suivante", () => {
  const texte = `| a | ${LIEN} Tâche 3.1 cochée |\n| b | Tâche 3.1 cochée |`;
  assert.deepEqual(ecartsTachesCitees(texte, lireTaches).map((ecart) => [ecart.ligne, ecart.niveau]), [[2, 'avertissement']]);
});

test("statuts recopiés : un ADR historique reste contrôlé", () => {
  const depot = mkdtempSync(join(tmpdir(), 'argos-adr-archive-'));
  try {
    const adr = join(depot, 'docs', 'architecture', 'adr');
    const archive = join(depot, 'docs', 'project', 'history', 'adr');
    for (const dossier of [adr, archive, join(depot, 'openspec', 'changes', 'archive'), join(depot, 'openspec', 'specs'), join(depot, 'scripts')]) mkdirSync(dossier, { recursive: true });
    copierControle(depot);
    writeFileSync(join(archive, '0007-exemple.md'), '# ADR-0007\n\n- **Statut** : Rejeté\n');
    writeFileSync(join(depot, 'docs', 'note.md'), '# Note\n\nADR-0007 (Proposé)\n');
    const { stdout } = spawnSync(process.execPath, [join(depot, 'scripts', 'verifier-docs.mjs')], { encoding: 'utf8' });
    assert.match(stdout, /docs\/note\.md:3 ADR-0007 cité « Proposé », « Rejeté » dans son fichier/);
  } finally {
    rmSync(depot, { recursive: true, force: true });
  }
});

test('statuts recopiés : le script relève une citation qui diverge du fichier de l’ADR ou du dossier du changement', () => {
  const depot = mkdtempSync(join(tmpdir(), 'argos-statuts-'));
  try {
    const adr = join(depot, 'docs', 'architecture', 'adr');
    const archive = join(depot, 'openspec', 'changes', 'archive', '2026-01-01-ancien');
    for (const dossier of [adr, archive, join(depot, 'openspec', 'specs'), join(depot, 'scripts')]) mkdirSync(dossier, { recursive: true });
    copierControle(depot);
    writeFileSync(join(adr, '0001-exemple.md'), '# ADR-0001\n\n- **Statut** : Accepté\n');
    writeFileSync(join(depot, 'docs', 'note.md'), '# Note\n\nADR-0001 (Proposé)\n\n`ancien` non archivé\n');
    const { stdout } = spawnSync(process.execPath, [join(depot, 'scripts', 'verifier-docs.mjs')], { encoding: 'utf8' });
    assert.match(stdout, /docs\/note\.md:3 ADR-0001 cité « Proposé »/);
    assert.match(stdout, /docs\/note\.md:5 changement `ancien` archivé, cité comme non archivé/);
  } finally {
    rmSync(depot, { recursive: true, force: true });
  }
});

/** Sources de versions d'un dépôt jetable, et des recopies périmées dans un NOTICE, une note et un ADR. */
function ecrireRecopiesPerimees(depot) {
  const verrou = JSON.stringify({ packages: { 'node_modules/vue': { version: '3.5.46' } } });
  const fichiers = {
    'argos-server/pom.xml': '<jsoup.version>1.24.1</jsoup.version>',
    'argos-ui/package-lock.json': verrou,
    'argos-desktop/package-lock.json': verrou,
    'e2e/package-lock.json': verrou,
    'compose.yaml': '',
    'e2e/compose.yaml': '',
    'e2e/compose.image.yaml': '',
    'deploiement/age/Dockerfile': '',
    'deploiement/keycloak/Dockerfile': '',
    'Dockerfile': 'FROM maven:3.10-eclipse-temurin-17 AS server',
    'argos-ui/NOTICE': '  vue 3.5.45   MIT',
    'docs/note.md': 'jsoup 1.22.1, image `maven:3.9-eclipse-temurin-17`',
    'docs/architecture/adr/0001-exemple.md': ['# ADR-0001', '', 'jsoup 1.22.1'].join('\n'),
  };
  for (const [fichier, contenu] of Object.entries(fichiers)) {
    mkdirSync(dirname(join(depot, fichier)), { recursive: true });
    writeFileSync(join(depot, fichier), contenu);
  }
}

test('versions recopiées : le script relève la documentation et les NOTICE, pas les ADR', () => {
  const depot = mkdtempSync(join(tmpdir(), 'argos-versions-'));
  try {
    copierControle(depot);
    ecrireRecopiesPerimees(depot);
    const { stdout } = spawnSync(process.execPath, [join(depot, 'scripts', 'verifier-docs.mjs')], { encoding: 'utf8' });
    assert.match(stdout, /docs\/note\.md:1 jsoup 1\.22\.1 citée/);
    assert.match(stdout, /docs\/note\.md:1 image maven:3\.9-eclipse-temurin-17 citée/);
    assert.match(stdout, /argos-ui\/NOTICE:1 vue 3\.5\.45 recopiée/);
    assert.doesNotMatch(stdout, /0001-exemple\.md:\d+ jsoup/);
    assert.match(stdout, /version de Quarkus introuvable dans argos-server\/pom\.xml/);
  } finally {
    rmSync(depot, { recursive: true, force: true });
  }
});


const CHEMIN_CLASSE_RESILIENCE = 'argos-server/src/test/java/io/argos/chain/ResilienceTest.java';

// Sortie du contrôle sur un dépôt jetable dont la seule source Java est chain/ResilienceTest (méthode `reprise`) et
// dont docs/note.md porte la note donnée.
function controlerNote(note) {
  const depot = mkdtempSync(join(tmpdir(), 'argos-ancres-'));
  try {
    const paquet = join(depot, 'argos-server', 'src', 'test', 'java', 'io', 'argos', 'chain');
    for (const dossier of [paquet, join(depot, 'docs')]) mkdirSync(dossier, { recursive: true });
    copierControle(depot);
    writeFileSync(join(paquet, 'ResilienceTest.java'), 'class ResilienceTest {\n  void reprise() {\n  }\n}\n');
    writeFileSync(join(depot, 'docs', 'note.md'), note);
    return spawnSync(process.execPath, [join(depot, 'scripts', 'verifier-docs.mjs')], { encoding: 'utf8' }).stdout;
  } finally {
    rmSync(depot, { recursive: true, force: true });
  }
}

test('ancres de méthode : le script résout les classes citées dans les sources du serveur', () => {
  const stdout = controlerNote('# Note\n\n`chain/ResilienceTest#reprise`,\n`#disparue` et `AbsenteTest#x`\n');
  assert.match(stdout, /docs\/note\.md:4 méthode introuvable : chain\/ResilienceTest#disparue/);
  assert.match(stdout, /docs\/note\.md:4 classe introuvable : AbsenteTest#x/);
  assert.doesNotMatch(stdout, /#reprise/);
});

test('ancres de méthode : une méthode inexistante est refusée sous les trois formes de citation', () => {
  const stdout = controlerNote([
    '# Note', '',
    `- chemin : \`${CHEMIN_CLASSE_RESILIENCE}#reprise\` et \`${CHEMIN_CLASSE_RESILIENCE}#absenteParChemin\``,
    '- classe : `ResilienceTest#reprise` et `ResilienceTest#absenteParClasse`',
    '- paquet : `chain/ResilienceTest#reprise` et `chain/ResilienceTest#absenteParPaquet`', '',
  ].join('\n'));
  assert.match(stdout, /docs\/note\.md:3 méthode introuvable : .*ResilienceTest\.java#absenteParChemin/);
  assert.match(stdout, /docs\/note\.md:4 méthode introuvable : ResilienceTest#absenteParClasse/);
  assert.match(stdout, /docs\/note\.md:5 méthode introuvable : chain\/ResilienceTest#absenteParPaquet/);
  assert.doesNotMatch(stdout, /#reprise/);
});
