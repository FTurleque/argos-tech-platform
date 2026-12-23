// Tests des contrôles d'inventaire (scripts/inventaires-docs.mjs) : textes construits, aucun accès au dépôt.
// Exécution : node --test scripts/*.test.mjs
import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  ecartsInterfacesSortantes, ecartsMigrations, ecartsPlageMigrations, ecartsRegistre, ecartsSkillsCites, ecartsStatutsAdr,
  ecartsTachesPlanifiees, ecartsTagsPostgres, identifiantDeFichierAdr, identitesPlanifiees, lignesDesFrontieres, pluginsActives,
  proprietesAdresse, proprietesAdresseInjectees, sectionDe, skillsDuPoste, statutDeFichierAdr, statutsDeIndex,
  statutsDeSection91, versionPostgresDeCompose,
} from './inventaires-docs.mjs';

test("le statut d'un fichier d'ADR est le premier mot de sa ligne Statut", () => {
  assert.equal(statutDeFichierAdr('# ADR\n- **Statut** : Accepté ; décisions 2 et 3 remplacées par ADR-0048\n'), 'Accepté');
  assert.equal(statutDeFichierAdr('- **Statut** : Remplacé pour la cible (VM)'), 'Remplacé');
  assert.equal(statutDeFichierAdr('sans ligne de statut'), null);
});

test("le statut d'un ADR au gabarit se lit au féminin en tête de la décision", () => {
  assert.equal(statutDeFichierAdr('## Decision\n\n**Statut : acceptée (2026-12-19).** Porteur du projet.\n'), 'Accepté');
  assert.equal(statutDeFichierAdr('## Decision\n\n**Statut : proposée (2026-12-15).**\n'), 'Proposé');
  assert.equal(statutDeFichierAdr('## Decision\n\n**Statut : inconnue (2026-12-15).**\n'), null);
});

test("un ADR historique n'est comparé qu'à l'index de l'historique", () => {
  const entrees = [['ADR-0001', 'Remplacé']];
  assert.deepEqual(ecartsStatutsAdr({ fichiers: entrees, index: entrees }), []);
  assert.deepEqual(ecartsStatutsAdr({ fichiers: entrees, index: [] }), ["ADR-0001 absent de l'index des ADR"]);
});

test("l'identifiant d'un ADR se lit dans le nom de son fichier, avec ou sans préfixe de domaine", () => {
  assert.equal(identifiantDeFichierAdr('SEC-0055-isolation.md'), 'SEC-0055');
  assert.equal(identifiantDeFichierAdr('docs/project/history/adr/0016-workspace-rbac-rls.md'), 'ADR-0016');
  assert.equal(identifiantDeFichierAdr('README.md'), null);
});

test("l'index lit le statut en gras ou non, la section 9.1 la troisième colonne", () => {
  const index = '- [ADR-0001 — Titre](0001-a.md) — **Accepté** ; précise ADR-0002\n- [ADR-0007 — n8n](0007-b.md) — Proposé\n'
    + '- [ADR-0017 — VM](0017-c.md) — cible remplacée\ntexte libre\n';
  assert.deepEqual(statutsDeIndex(index), [['ADR-0001', 'Accepté'], ['ADR-0007', 'Proposé'], ['ADR-0017', null]]);
  const section = '| ID | Titre | Statut |\n|---|---|---|\n| ADR-0001 | Titre | Accepté | 2026-09-24 | — |\n'
    + '| ADR-0004 | Titre | Remplacé par ADR-0029 | 2026-09-24 | — |\n';
  assert.deepEqual(statutsDeSection91(section), [['ADR-0001', 'Accepté'], ['ADR-0004', 'Remplacé']]);
  const actifs = '- [SEC-0055 — Isolation](SEC-0055-a.md) — **Accepté**\n';
  assert.deepEqual(statutsDeIndex(actifs), [['SEC-0055', 'Accepté']]);
  assert.deepEqual(statutsDeSection91('| SEC-0055 | Isolation | Accepté | 2026-12-19 | ADR-0016 |\n'), [['SEC-0055', 'Accepté']]);
});

const trois = (statut) => [['ADR-0001', statut]];

test('RI-1 : trois statuts égaux sont acceptés', () => {
  assert.deepEqual(ecartsStatutsAdr({ fichiers: trois('Accepté'), index: trois('Accepté'), section: trois('Accepté') }), []);
});

test('RI-1 : un statut divergent, un ADR absent et une entrée sans fichier sont relevés', () => {
  const ecarts = ecartsStatutsAdr({
    fichiers: [['ADR-0001', 'Accepté'], ['ADR-0002', 'Proposé']],
    index: [['ADR-0001', 'Proposé'], ['ADR-0002', 'Proposé'], ['ADR-0009', 'Accepté']],
    section: [['ADR-0001', 'Accepté']],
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
    fichiers: trois('Accepté'), index: trois('Accepté'), section: [['ADR-0001', 'Accepté'], ['ADR-0001', 'Accepté']],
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

test("la version de PostgreSQL de compose.yaml est celle de la ligne image de son service", () => {
  assert.equal(versionPostgresDeCompose('services:\n  postgres:\n    image: postgres:18\n    mem_limit: 512m\n'), '18');
  assert.equal(versionPostgresDeCompose('services:\n  argos:\n    image: argos:latest\n'), null);
});

test('RI-4 : un tag égal à celui de compose.yaml est accepté, un autre est relevé avec sa ligne', () => {
  const texte = 'image postgres:18\n```bash\ndocker run postgres:19 psql\n```\nhôte postgres:5432 et postgres:18.2';
  assert.deepEqual(ecartsTagsPostgres(texte, '18'), [
    { ligne: 3, message: 'tag postgres:19 cité, compose.yaml porte postgres:18' },
  ]);
  assert.deepEqual(ecartsTagsPostgres('sans tag', '18'), []);
});

const REGISTRE = [
  '| Capacité | Préfixe | Fiche | Spec | Changement | Statut |',
  '| `inventaire-sbom` | `INV` | [fiche](x.md) | [spec](y.md) | `ancien` (archivé, INV-01) ; `en-cours` (en cours, INV-02) | livrée |',
  '| `exploitation-plateforme` | `EXP` | [fiche](x.md) | [spec](y.md) | `ancien` (archivé) | livrée |',
  '| Élément | Nombre | Détail |',
  '| Specs de référence | 2 | `inventaire-sbom`, `exploitation-plateforme` |',
  '| Changements actifs | 2 | `en-cours` (capacité `inventaire-sbom`), `sans-spec` (sans delta de spec) |',
  '| Changements archivés | 1 | `ancien` |',
].join('\r\n');
const DEPOT = {
  actifs: [{ nom: 'en-cours', capacites: ['inventaire-sbom'] }, { nom: 'sans-spec', capacites: [] }],
  archives: ['ancien'],
  specs: ['inventaire-sbom', 'exploitation-plateforme'],
};

test('RI-5 et RI-6 : un registre conforme au dépôt est accepté, y compris avec des fins de ligne CRLF', () => {
  assert.deepEqual(ecartsRegistre(REGISTRE, DEPOT), []);
});

test("RI-5 : un changement actif absent de la ligne de sa capacité, ou une capacité sans ligne, est relevé", () => {
  const depot = { ...DEPOT, actifs: [
    ...DEPOT.actifs.slice(0, 1),
    { nom: 'oublie', capacites: ['exploitation-plateforme', 'inconnue'] },
  ] };
  assert.deepEqual(ecartsRegistre(REGISTRE, depot).filter((ecart) => !ecart.includes('Changements actifs')), [
    'changement actif oublie absent de la ligne de la capacité exploitation-plateforme',
    'capacité inconnue sans ligne dans le registre (changement actif oublie)',
  ]);
});

test('RI-6 : un nombre faux, un nom absent et une ligne manquante du tableau d\'inventaire sont relevés', () => {
  const depot = { ...DEPOT, archives: ['ancien', 'nouveau'], specs: ['inventaire-sbom', 'exploitation-plateforme', 'neuve'] };
  assert.deepEqual(ecartsRegistre(REGISTRE, depot), [
    '« Specs de référence » annonce 2 pour 3 dans le dépôt',
    '« Specs de référence » ne cite pas `neuve`',
    '« Changements archivés » annonce 1 pour 2 dans le dépôt',
    '« Changements archivés » ne cite pas `nouveau`',
  ]);
  assert.deepEqual(ecartsRegistre(REGISTRE.replace('| Changements actifs |', '| Autre |'), DEPOT),
    ["ligne « Changements actifs » absente du tableau d'inventaire OpenSpec"]);
});

test("RI-5 : un changement « en cours » qui n'est plus actif est relevé, un archivé n'est pas concerné", () => {
  const registre = REGISTRE.replace('`ancien` (archivé, INV-01)', '`ancien` (en cours, INV-01)');
  assert.deepEqual(ecartsRegistre(registre, DEPOT), [
    '`ancien` cité « en cours » à la capacité inventaire-sbom sans être un changement actif',
  ]);
});

test('RI-5 et RI-6 : une ligne de capacité ou d\'inventaire répétée est relevée', () => {
  const lignes = REGISTRE.split('\r\n');
  const capaciteDoublee = [...lignes, lignes[2]].join('\r\n');
  assert.deepEqual(ecartsRegistre(capaciteDoublee, DEPOT), ['capacité « exploitation-plateforme » listé deux fois dans le registre']);
  const inventaireDouble = [...lignes, lignes[6]].join('\r\n');
  assert.deepEqual(ecartsRegistre(inventaireDouble, DEPOT), ['ligne « Changements archivés » listé deux fois dans le registre']);
});

test("RI-6 : un nom périmé resté dans une liste est relevé même quand le nombre est juste", () => {
  const registre = REGISTRE.replace('`sans-spec` (sans delta de spec)', '`archive-depuis` (sans delta de spec)');
  assert.deepEqual(ecartsRegistre(registre, DEPOT), [
    '« Changements actifs » ne cite pas `sans-spec`',
    '« Changements actifs » cite `archive-depuis`, absent du dépôt',
  ]);
});

test('RI-4 : seuls les tags numériques d\'image sont lus, un nom composé ou un port ne l\'est pas', () => {
  const texte = 'argos-postgres:17 et library/postgres:19 et postgres:18.2\r\nhôte postgres:5432 postgres:latest postgres:16 postgres:18';
  assert.deepEqual(ecartsTagsPostgres(texte, '18'), [
    { ligne: 1, message: 'tag postgres:19 cité, compose.yaml porte postgres:18' },
    { ligne: 2, message: 'tag postgres:16 cité, compose.yaml porte postgres:18' },
  ]);
});

test("la version de compose.yaml se lit avec une indentation quelconque et ignore un commentaire", () => {
  assert.equal(versionPostgresDeCompose('  postgres:\n      image: postgres:18\n'), '18');
  assert.equal(versionPostgresDeCompose('# image: postgres:17\nservices: {}\n'), null);
});

const TABLE_INTERFACES = new Map([
  ['argos.emploi.francetravail', { nom: 'France Travail' }],
  ['argos.entites.tmdb', { nom: 'TMDB' }],
  ['argos.alerting.lien-base', { exclusion: "adresse de l'IHM dans les liens" }],
]);
const DOCUMENTS_COMPLETS = [
  { libelle: 'arc42 §3.5', texte: '- TMDB ;\n- France\u00a0Travail (jeton\net API).' },
  { libelle: 'D-12', texte: 'T["TMDB"]\nFT["France Travail"]' },
];
const PROPRIETES = ['argos.emploi.francetravail.url', 'argos.emploi.francetravail.url-jeton', 'argos.entites.tmdb.url',
  'argos.alerting.lien-base'];

test("RI-14 : une adresse rattachée à une interface citée, ou exclue avec son motif, est acceptée", () => {
  assert.deepEqual(ecartsInterfacesSortantes(PROPRIETES, DOCUMENTS_COMPLETS, TABLE_INTERFACES), []);
});

test("RI-14 : une propriété d'adresse absente de la table est relevée, un préfixe partiel ne la couvre pas", () => {
  assert.deepEqual(ecartsInterfacesSortantes(['argos.neuve.url', 'argos.entites.tmdbis.url'], DOCUMENTS_COMPLETS, TABLE_INTERFACES), [
    "adresse sortante argos.neuve.url sans interface dans la table de scripts/inventaires-docs.mjs",
    "adresse sortante argos.entites.tmdbis.url sans interface dans la table de scripts/inventaires-docs.mjs",
  ]);
});

test('RI-14 : une interface de la table absente de §3.5 ou de D-12 est relevée pour chaque document', () => {
  const [section, diagramme] = DOCUMENTS_COMPLETS;
  assert.deepEqual(ecartsInterfacesSortantes([], [{ ...section, texte: '- TMDB' }, diagramme], TABLE_INTERFACES),
    ['interface sortante « France Travail » absente de arc42 §3.5']);
  assert.deepEqual(ecartsInterfacesSortantes([], [section, { ...diagramme, texte: 'France Travail' }], TABLE_INTERFACES),
    ['interface sortante « TMDB » absente de D-12']);
});

test("RI-14 : les propriétés d'adresse se lisent dans application.properties, avec ou sans profil, hors commentaire", () => {
  const texte = [
    'argos.sources.osv.export-url=https://exemple.test', '%prod.argos.entites.tmdb.url = https://exemple.test',
    'argos.entites.tmdb.url=https://exemple.test', '# argos.commentaire.url=x', 'argos.alerting.lien-base=${ARGOS_PUBLIC_URL}',
    'quarkus.datasource.jdbc.url=x', 'argos.entites.tmdb.delai=PT10S', 'argos.curl=x',
  ].join('\r\n');
  assert.deepEqual(proprietesAdresse(texte), ['argos.sources.osv.export-url', 'argos.entites.tmdb.url', 'argos.alerting.lien-base']);
});

test("RI-14 : les propriétés d'adresse se lisent dans les annotations @ConfigProperty d'un source Java", () => {
  const source = [
    '@ConfigProperty(name = "argos.emploi.francetravail.url-jeton") Optional<String> adresse,',
    '@ConfigProperty(', '    name = "argos.scm.github.web-url", defaultValue = "https://github.com")',
    '@ConfigProperty(name = "argos.emploi.francetravail.delai") Duration delai,', 'message("argos.message.url invalide")',
  ].join('\n');
  assert.deepEqual(proprietesAdresseInjectees(source), ['argos.emploi.francetravail.url-jeton', 'argos.scm.github.web-url']);
});

test('RI-14 : la forge GitHub ne se confond pas avec GitHub Releases', () => {
  const ecartsDe = (texte) => ecartsInterfacesSortantes(['argos.scm.github.url'], [{ libelle: 'arc42 §3.5', texte }])
    .filter((ecart) => ecart.includes('« GitHub »'));
  assert.deepEqual(ecartsDe('- API GitLab ;\n- GitHub\nReleases, depuis le client desktop.'),
    ['interface sortante « GitHub » absente de arc42 §3.5']);
  assert.deepEqual(ecartsDe('- API GitHub et GitLab ;\n- GitHub Releases.'), []);
});

test("RI-14 : de D-12, seules les lignes du tableau des frontières sont lues, pas un nœud ni la prose", () => {
  const diagramme = [
    'TMDB["«Software System» TMDB"]', 'ADP -->|"B13 GET"| TMDB', '| Frontière | Menace |', '|---|---|',
    '| B13 Argos → TMDB | fuite de la clé |', '| B15 Argos → France Travail | fuite du secret |', 'Prose sur TMDB.',
  ];
  const ecartsDe = (lignes) => ecartsInterfacesSortantes([], [{ libelle: 'D-12', texte: lignesDesFrontieres(lignes.join('\r\n')) }],
    TABLE_INTERFACES);
  assert.deepEqual(ecartsDe(diagramme), []);
  assert.deepEqual(ecartsDe(diagramme.filter((ligne) => !ligne.startsWith('| B13'))), ['interface sortante « TMDB » absente de D-12']);
});

test("RI-14 : le nom d'une propriété est lu quel que soit son rang dans l'annotation @ConfigProperty", () => {
  const source = [
    '@ConfigProperty(defaultValue = "https://exemple.test/(a)", name = "argos.neuve.url") String adresse,',
    '@ConfigProperty(defaultValue = "name = \\"argos.leurre.url\\"", name = "argos.neuve.delai") Duration delai,',
    '@ConfigProperty(name = CONSTANTE) String autre, message("argos.message.url")',
  ].join('\n');
  assert.deepEqual(proprietesAdresseInjectees(source), ['argos.neuve.url']);
});

const INVENTAIRE_DIAGRAMMES = [
  '| D-12 | frontières | V1 à V3 | x |', "| D-13 | erDiagram | migrations V1 à V9 du dépôt (V8 n'existe pas) | x |",
].join('\r\n');

test('RI-15 : la borne haute de la ligne D-13 est la dernière migration, comparée en nombre', () => {
  assert.deepEqual(ecartsPlageMigrations(INVENTAIRE_DIAGRAMMES, ['V1__a.sql', 'V9__b.sql', 'README.md']), []);
  assert.deepEqual(ecartsPlageMigrations(INVENTAIRE_DIAGRAMMES, ['V1__a.sql', 'V9__b.sql', 'V10__c.sql']),
    ['ligne D-13 : migrations « V1 à V9 », la dernière du dépôt est V10']);
});

test('RI-15 : une ligne D-13 absente ou sans plage est relevée', () => {
  const attendu = ['plage « V1 à V<n> » absente de la ligne D-13'];
  assert.deepEqual(ecartsPlageMigrations('| D-12 | frontières | V1 à V9 | x |', ['V9__b.sql']), attendu);
  assert.deepEqual(ecartsPlageMigrations('| D-13 | erDiagram | migrations du dépôt | x |', ['V9__b.sql']), attendu);
  assert.deepEqual(ecartsPlageMigrations(INVENTAIRE_DIAGRAMMES, ['README.md']),
    ['aucune migration lisible : plage de la ligne D-13 non contrôlée']);
});

const SKILLS = { locaux: ['ecrire-tests', 'point-api'], declares: ['pr-autopilot'], plugins: ['archgate'] };
const messagesSkills = (texte) => ecartsSkillsCites(texte, SKILLS).map((ecart) => `${ecart.ligne} ${ecart.message}`);

test('RI-16 : un skill du dépôt, du poste déclaré ou d’un plugin activé est accepté', () => {
  assert.deepEqual(messagesSkills('le skill `ecrire-tests`, préchargé, et `commun` ; skill `pr-autopilot` ; skill `archgate:reviewer`'), []);
});

test('RI-16 : un skill inconnu ou d’un plugin non activé est relevé avec sa ligne, liste et retour à la ligne compris', () => {
  assert.deepEqual(messagesSkills('texte\r\nskill `adr-author`'), ['2 skill `adr-author` ni défini sous .claude/skills ni déclaré dans .claude/README.md']);
  assert.deepEqual(messagesSkills('Skills `point-api`, `inconnu` et `perdu`\nskill\n`egare`').map((message) => message.split('`')[1]),
    ['inconnu', 'perdu', 'egare']);
  assert.deepEqual(messagesSkills('skill `figma:figma-use`'), ['1 skill `figma:figma-use` : plugin `figma` absent de enabledPlugins']);
});

test('RI-16 : les skills du poste se lisent dans leur seul tableau, avec leur origine', () => {
  const lisezmoi = [
    '## Agents', '', '| `relecteur` | x |', '', '### Skills du poste', '', '| Skill | Origine | Usage | Sans lui |', '|---|---|---|---|',
    '| `pr-autopilot` | `~/.claude/skills` | livrer | règles |', '| `sans-origine` | | livrer | règles |', '', '## Plugins', '', '| `autre` | y |',
  ].join('\n');
  assert.deepEqual(skillsDuPoste(lisezmoi), ['pr-autopilot']);
});

test('RI-16 : les plugins activés se lisent dans enabledPlugins, un plugin désactivé est écarté', () => {
  assert.deepEqual(pluginsActives('{"enabledPlugins": {"archgate@archgate": true, "figma@officiel": false}}'), ['archgate']);
  assert.deepEqual(pluginsActives('{}'), []);
});
