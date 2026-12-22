// Tests des chemins et des ancres de méthode cités par la documentation (scripts/citations-docs.mjs).
// Exécution : node --test scripts/*.test.mjs (aucune dépendance, aucun accès réseau).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { ancresDeMethodes, cheminsCites, ecartAncreDeClasse, methodeDeclaree } from './citations-docs.mjs';

test('un chemin de fichier ou de dossier du dépôt cité en code est relevé, ancre et ligne retirées', () => {
  const ligne = 'voir `/openspec/specs/comptes-acces/spec.md#acc-01`, `scripts/verifier-docs.mjs:12` et `docs/user/deploiement/`';
  assert.deepEqual(cheminsCites(ligne),
    ['openspec/specs/comptes-acces/spec.md', 'scripts/verifier-docs.mjs', 'docs/user/deploiement']);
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
  assert.deepEqual(cheminsCites('voir `docs/project/audits/2026-11-21/findings.md`'), ['docs/project/audits/2026-11-21/findings.md']);
});

const CLASSE_TEST = 'argos-server/src/test/java/io/argos/chain/ParcoursIaTest.java';
const citees = (unite) => ancresDeMethodes(unite).map(({ chemin, classe, methode }) => `${chemin ?? classe}#${methode}`);

test("une ancre de méthode d'un chemin Java cité est relevée, un chemin sans ancre ou non Java est ignoré", () => {
  const ligne = `voir \`${CLASSE_TEST}#iag02S1Refuse\`, \`scripts/verifier-docs.mjs#fonction\` et \`${CLASSE_TEST}\``;
  assert.deepEqual(ancresDeMethodes(ligne), [{ rang: 0, chemin: CLASSE_TEST, methode: 'iag02S1Refuse' }]);
});

test("les formes Classe#methode, paquet/Classe#methode et paquet.Classe#methode sont relevées avec leur classe", () => {
  const ligne = '`MatchRulesTest#a`, `api/comptes/PremiereConnexionTest#b`, `io.argos.impact.CorrelationEngine#c` et '
    + '`scm/RepositoryActivityTest.java#d`';
  assert.deepEqual(citees(ligne), ['MatchRulesTest#a', 'api/comptes/PremiereConnexionTest#b',
    'io/argos/impact/CorrelationEngine#c', 'scm/RepositoryActivityTest#d']);
});

test("une ancre sans classe prolonge la dernière classe citée dans l'unité, ligne suivante comprise", () => {
  const unite = '`chain/EnrichmentTest#premiere`, `#seconde`\nsuite : `#troisieme()`';
  assert.deepEqual(ancresDeMethodes(unite).map(({ rang, classe, methode }) => [rang, classe, methode]),
    [[0, 'chain/EnrichmentTest', 'premiere'], [0, 'chain/EnrichmentTest', 'seconde'], [1, 'chain/EnrichmentTest', 'troisieme']]);
});

test("une couleur, une route de l'IHM, une issue de forge ou une ancre sans classe précédente ne sont pas des ancres", () => {
  const ligne = '`#f7d9d2`, `/#/signaux/{id}`, `FTurleque/argos-tech-platform#12`, `#methode` et `<fichier>.java#<méthode>`';
  assert.deepEqual(ancresDeMethodes(ligne), []);
  assert.deepEqual(citees('`FooTest#a`, `scripts/x.mjs#fonction` puis `#orpheline`'), ['FooTest#a']);
});

test("les formes #methode(), #methode(String) et #methode:12 désignent la même méthode", () => {
  for (const forme of ['m', 'm()', 'm(String, int)', 'm:12']) {
    assert.deepEqual(citees(`\`${CLASSE_TEST}#${forme}\``), [`${CLASSE_TEST}#m`], forme);
    assert.deepEqual(citees(`\`ParcoursIaTest#${forme}\``), ['ParcoursIaTest#m'], forme);
  }
});

test("une méthode déclarée est trouvée, une méthode absente ou seulement commentée ne l'est pas", () => {
  const source = ['class T {', '  // void commentee() {}', '  @Test', '  void presente() {', '  }', '}'].join('\n');
  assert.equal(methodeDeclaree(source, 'presente'), true);
  assert.equal(methodeDeclaree(source, 'absente'), false);
  assert.equal(methodeDeclaree(source, 'commentee'), false);
  assert.equal(methodeDeclaree(source, 'pres'), false);
});

test("un appel, une citation de Javadoc ou un commentaire de bloc ne valent pas déclaration d'une méthode", () => {
  const source = [
    'class T {', '  /**', '   * Voir {@link #presente()} et void citee() {}', '   */',
    '  @Test @DisplayName("x")', '  public void annotee() {', '  }',
    '  void autre() {', '    presente();', '    return appelee();', '    resultat = affectee();', '  }', '}',
  ].join('\n');
  assert.equal(methodeDeclaree(source, 'annotee'), true);
  assert.equal(methodeDeclaree(source, 'autre'), true);
  for (const nom of ['presente', 'citee', 'appelee', 'affectee']) assert.equal(methodeDeclaree(source, nom), false, nom);
});

const SOURCES = ['t/io/argos/chain/CorrelationTest.java', 't/io/argos/observabilite/CorrelationTest.java',
  't/io/argos/chain/ResilienceTest.java'];
const lire = () => 'class T {\n  void presente() {\n  }\n}';
const ecart = (classe, methode) => ecartAncreDeClasse({ classe, methode }, SOURCES, lire);

test('une classe unique ou désignée par son paquet, avec une méthode déclarée, ne donne aucun écart', () => {
  assert.equal(ecart('ResilienceTest', 'presente'), null);
  assert.equal(ecart('chain/CorrelationTest', 'presente'), null);
  assert.equal(ecart('observabilite/CorrelationTest', 'presente'), null);
});

test('une méthode absente, une classe introuvable ou un paquet faux sont refusés', () => {
  assert.equal(ecart('ResilienceTest', 'inexistante'), 'méthode introuvable : ResilienceTest#inexistante');
  assert.equal(ecart('DisparueTest', 'presente'), 'classe introuvable : DisparueTest#presente');
  assert.equal(ecart('mcp/ResilienceTest', 'presente'), 'classe introuvable : mcp/ResilienceTest#presente');
  assert.equal(ecart('rrelationTest', 'presente'), 'classe introuvable : rrelationTest#presente');
});

test('deux classes homonymes citées sans paquet sont refusées', () => {
  assert.match(ecart('CorrelationTest', 'presente'),
    /^classe homonyme, citer son paquet : CorrelationTest#presente \(.*chain.*observabilite.*\)$/);
});

test("une classe de test ou un fichier Java cité sans ancre devient la classe prolongée", () => {
  assert.deepEqual(citees('`FooTest#a` puis `chain/BarTest` (`#b`)'), ['FooTest#a', 'chain/BarTest#b']);
  assert.deepEqual(citees('`BazIT.java` : `#c`'), ['BazIT#c']);
  assert.deepEqual(citees('`FooTest#a` (`ARGOS_DB_URL`, `GET`, `COMMIT`) et `#b`'), ['FooTest#a', 'FooTest#b']);
});

test('une classe imbriquée désigne le fichier de sa classe englobante, et chaque méthode d’une même citation est lue', () => {
  assert.deepEqual(citees('`regintel/FicheAnalyse.Texte#a`'), ['regintel/FicheAnalyse#a']);
  assert.deepEqual(citees('`CorrelationTest#a, #b` et `FooTest#c(String, int)`'),
    ['CorrelationTest#a', 'CorrelationTest#b', 'FooTest#c']);
});

test("une couleur à la suite d'une classe citée n'est pas une méthode", () => {
  assert.deepEqual(citees('`FooTest#a` en `#f7d9d2`, `#B23A26` puis `#facade`'), ['FooTest#a', 'FooTest#facade']);
});
