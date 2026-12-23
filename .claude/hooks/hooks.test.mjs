// Tests des hooks et des scripts de .claude : node --test ".claude/hooks/*.test.mjs"
// Le motif reste limité à hooks/ : .claude/worktrees/ porte des copies entières du dépôt.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { RACINE, branchePrincipale, copiePrincipale, git } from '../lib/depot.mjs';
import { juger as jugerCommande, jugerCopiePrincipale, mavenSansClean, quitteMain, sousCommandes } from './garde-commande.mjs';
import { juger as jugerEcriture } from './garde-ecriture.mjs';
import { ecarts } from './controle-apres-ecriture.mjs';
import { resume } from './contexte-session.mjs';
import { collisions, numerosPortes, premierLibre, suivant } from '../scripts/numeros-libres.mjs';
import { controlesPour, ecartsMigrations } from '../scripts/verifier-changements.mjs';

const sansFusion = { actuel: '', estFusionne: () => false };
const decisionCommande = (commande) => jugerCommande(commande)?.decision;
const decisionEcriture = (relatif, saisie = {}, contexte = {}) =>
  jugerEcriture(saisie, { ...sansFusion, ...contexte, relatif })?.decision;

function lancerHook(nom, entree) {
  return spawnSync(process.execPath, [join(RACINE, '.claude', 'hooks', nom)], {
    cwd: RACINE, input: JSON.stringify(entree), encoding: 'utf8',
  });
}

test('commandes qui détruisent des données du poste : refusées', () => {
  for (const commande of [
    'docker compose down -v',
    'docker compose --profile idp-local down --volumes',
    'rtk docker volume rm argos_postgres',
    'docker system prune -a --volumes',
    'cd argos-server && git commit -m x --no-verify',
    'git push --force origin main',
    'cat .env',
    'Get-Content .\\.env',
  ]) assert.equal(decisionCommande(commande), 'deny', commande);
});

test('commandes qui publient ou perdent du travail : confirmation demandée', () => {
  for (const commande of [
    'git push --force-with-lease origin claude/essai',
    'git push origin main',
    'gh pr merge 12 --squash',
    'gh release create desktop-v1.0.0',
    'git tag desktop-v1.0.0',
    'git reset --hard origin/main',
    'git clean -fdx',
    'sh scripts/restaurer-base.sh argos',
  ]) assert.equal(decisionCommande(commande), 'ask', commande);
});

test('commandes courantes : aucune objection', () => {
  for (const commande of [
    'docker compose up -d --build',
    'docker compose down',
    'git status',
    'git push -u origin claude/essai',
    'cat .env.example',
    'git commit -m "docs: ne jamais lancer docker compose down -v"',
    'git commit -F - <<\'FIN\'\ndocker compose down -v\nFIN',
    'mvn -B -f argos-server/pom.xml clean verify',
    'mvn quarkus:dev',
    'mvn -B -f argos-server/pom.xml -P licences validate',
  ]) assert.equal(jugerCommande(commande), undefined, commande);
});

test('formes détournées par mégarde : commentaire, ligne continuée, options globales de Git, référence forcée', () => {
  for (const commande of [
    "# l'ancienne pile\ndocker compose down -v\n# l'autre",
    'docker compose \\\n  down -v',
    'docker compose `\n  down -v',
    'git -C . push --force origin main',
    'git -C "N:/dossier avec espaces" push origin +main',
    'git push origin +claude/essai:main',
    'git commit -n -m x',
    'cat .env.local',
    'grep PASSWORD .env',
    'echo "voir #12" && docker compose down -v',
  ]) assert.equal(decisionCommande(commande), 'deny', commande);
  assert.ok(sousCommandes('mvn -B \\\n  verify').some(mavenSansClean));
  for (const commande of ['git -C ../autre reset --hard', 'git push origin claude/essai:main', 'git clean --force -d']) {
    assert.equal(decisionCommande(commande), 'ask', commande);
  }
  for (const commande of ['git commit -am "note"', 'git commit --amend --no-edit', 'git -C . status', 'grep -rn ".env" docs']) {
    assert.equal(jugerCommande(commande), undefined, commande);
  }
});

test('changement de branche : refusé dans la copie principale, permis dans un worktree et pour revenir sur main', () => {
  const copiePrincipaleFictive = (dossier) => dossier === resolve('/depot');
  const verdict = (commande, dossier = '/depot') => jugerCopiePrincipale(commande, resolve(dossier), copiePrincipaleFictive)?.decision;
  for (const commande of ['git checkout feature', 'git switch feature', 'git switch -c essai', 'git checkout -b essai',
    'git checkout --detach origin/main', 'git switch --detach HEAD~1', 'git checkout -B essai origin/main']) {
    assert.equal(verdict(commande), 'deny', commande);
  }
  for (const commande of ['git -C /depot switch feature', 'cd /depot && git checkout claude/essai',
    'cd /autre && git -C /depot checkout feature']) {
    assert.equal(verdict(commande, '/ailleurs'), 'deny', commande);
  }
  for (const commande of ['git switch main', 'git checkout main', 'git checkout -- fichier.md', 'git checkout origin/main -- docs',
    'git status', 'git pull --ff-only', 'git fetch origin', 'git branch -D ancienne', 'git worktree list', 'git log -3']) {
    assert.equal(verdict(commande), undefined, commande);
  }
  for (const commande of ['git switch feature', 'git -C /worktree checkout feature', 'cd /worktree && git switch -c essai']) {
    assert.equal(verdict(commande, '/worktree'), undefined, commande);
  }
  assert.equal(verdict('cd "/dossier avec espaces" && git switch feature'), undefined, 'dossier inconnu : non jugé');
  assert.equal(quitteMain('git checkout main'), false);
  assert.equal(quitteMain('git switch -c essai'), true);
});

test('copie principale : « .git » dossier, pas fichier de worktree ni dossier hors dépôt', () => {
  const base = mkdtempSync(join(tmpdir(), 'argos-copie-'));
  try {
    mkdirSync(join(base, 'principale', '.git'), { recursive: true });
    mkdirSync(join(base, 'principale', 'sous', 'dossier'), { recursive: true });
    mkdirSync(join(base, 'worktree'), { recursive: true });
    writeFileSync(join(base, 'worktree', '.git'), 'gitdir: ../principale/.git/worktrees/worktree\n');
    mkdirSync(join(base, 'hors-depot'), { recursive: true });
    assert.equal(copiePrincipale(join(base, 'principale')), true);
    assert.equal(copiePrincipale(join(base, 'principale', 'sous', 'dossier')), true);
    assert.equal(copiePrincipale(join(base, 'worktree')), false);
    assert.equal(copiePrincipale(join(base, 'hors-depot')), false);
  } finally {
    rmSync(base, { recursive: true, force: true });
  }
});

test('fichiers de secrets du poste : toute variante locale protégée, les modèles restent lisibles', () => {
  for (const commande of ['cat .env.avant-maj.local', 'Get-Content .\\.env.production', 'grep CLE C:\\depot\\.env',
    'grep X $HOME/.env', 'grep X ${HOME}/.env', 'grep X $(pwd)/.env', 'grep X dossier+x/.env', 'grep X @a/.env',
    'cat .env.example.local']) {
    assert.equal(decisionCommande(commande), 'deny', commande);
  }
  for (const commande of ["ls -a | grep -i '^\\.env'", 'cat argos-ui/.env.example', 'rg -n "env\\." docs']) {
    assert.equal(jugerCommande(commande), undefined, commande);
  }
  for (const relatif of ['.env.avant-maj.local', '.env.production', 'deploiement/.env']) {
    assert.equal(decisionEcriture(relatif), 'deny', relatif);
  }
  assert.equal(decisionEcriture('argos-ui/.env.example'), undefined);
});

test('migration dont la fusion ne peut pas être vérifiée (Git ou branche principale absents) : confirmation demandée', () => {
  const migration = 'argos-server/src/main/resources/db/migration/V1__socle.sql';
  assert.equal(decisionEcriture(migration, {}, { estFusionne: () => undefined }), 'ask');
});

test('build Maven sans clean : refusé', () => {
  assert.ok(mavenSansClean('mvn -B -f argos-server/pom.xml verify'));
  assert.ok(mavenSansClean('mvn test -Dtest=ContratClientIhmTest'));
  assert.ok(!mavenSansClean('mvn -P sans-docker clean test'));
  assert.equal(decisionCommande('cd argos-server && mvn test'), 'deny');
});

test('écritures interdites : secrets, migration fusionnée, contrat généré', () => {
  assert.equal(decisionEcriture('.env'), 'deny');
  assert.equal(decisionEcriture('argos-ui/src/api/openapi.json'), 'deny');
  const migration = 'argos-server/src/main/resources/db/migration/V1__socle.sql';
  assert.equal(decisionEcriture(migration, {}, { estFusionne: () => true }), 'deny');
  assert.equal(decisionEcriture(migration), undefined);
  assert.equal(decisionEcriture('.env.example'), undefined);
});

test('écritures soumises à confirmation : ADR accepté, seuils, test affaibli', () => {
  const adr = 'docs/project/history/adr/0001-monolithe-modulaire.md';
  assert.equal(decisionEcriture(adr, {}, { actuel: '- **Statut** : Accepté' }), 'ask');
  assert.equal(decisionEcriture(adr, {}, { actuel: '- **Statut** : Proposé' }), undefined);
  assert.equal(decisionEcriture('docs/project/history/adr/0004-ai-gateway-claude.md', {}, { actuel: '- **Statut** : Accepté' }), 'ask');
  assert.equal(decisionEcriture('docs/architecture/adr/SEC-0055-isolation.md', {}, { actuel: '- **Statut** : Accepté' }), 'ask');
  assert.equal(decisionEcriture('docs/architecture/adr/SEC-0055-isolation.md', {}, { actuel: '**Statut : acceptée (2026-12-19).**' }), 'ask');
  assert.equal(decisionEcriture('docs/architecture/adr/BE-0052-heimdall.md', {}, { actuel: '**Statut : proposée (2026-12-15).**' }), undefined);
  assert.equal(decisionEcriture('LICENSE'), 'ask');
  const seuil = { old_string: '<argos.couverture.lignes>0.85<', new_string: '<argos.couverture.lignes>0.50<' };
  assert.equal(decisionEcriture('argos-server/pom.xml', seuil), 'ask');
  assert.equal(decisionEcriture('argos-server/pom.xml', { old_string: '<version>1<', new_string: '<version>2<' }), undefined);
  const budget = 'scripts/verifier-budget-ihm.mjs';
  const declaration = 'export const BUDGET_PAQUET_INITIAL = Object.freeze({ brut: 431_901, compresse: 125_543 })';
  const releve = { old_string: declaration, new_string: declaration.replace('431_901', '500_000') };
  assert.equal(decisionEcriture(budget, releve), 'ask');
  assert.equal(decisionEcriture(budget, { content: declaration.replace('125_543', '200_000') }, { actuel: declaration }), 'ask');
  assert.equal(decisionEcriture(budget, { content: `${declaration}\n// mesure` }, { actuel: declaration }), undefined);
  assert.equal(decisionEcriture(budget, { old_string: 'const NIVEAU_GZIP = 9', new_string: 'const NIVEAU_GZIP = 9 ' }), undefined);
  assert.equal(decisionEcriture('argos-server/src/test/java/A.java', { old_string: '@Test', new_string: '@Disabled @Test' }), 'ask');
  assert.equal(decisionEcriture('argos-ui/tests/vues/a.spec.ts', { content: "it.only('x', () => {})" }), 'ask');
});

test('invariants signalés après écriture, commentaires ignorés', () => {
  const service = 'argos-server/src/main/java/io/argos/impact/Service.java';
  assert.equal(ecarts(service, 'Instant debut = Instant.now();').length, 1);
  assert.equal(ecarts(service, '// pas de Instant.now() ici').length, 0);
  assert.equal(ecarts('argos-server/src/main/java/io/argos/horloge/Lecture.java', 'Instant.now();').length, 0);
  assert.equal(ecarts(service, 'catch (Exception erreur) {').length, 1);
  assert.equal(ecarts(service, 'catch (IOException erreur) {').length, 0);
  assert.equal(ecarts('argos-server/src/test/java/io/argos/ATest.java', 'Thread.sleep(10);').length, 1);
  assert.equal(ecarts('argos-ui/src/views/A.vue', '<p v-html="texte" />').length, 1);
  assert.equal(ecarts('argos-desktop/src/fenetre.js', 'sandbox: false,').length, 1);
  assert.equal(ecarts('docs/README.md', 'Thread.sleep(10);').length, 0);
  assert.equal(ecarts('argos-server/src/test/java/io/argos/architecture/exemples/Sommeil.java', 'Thread.sleep(10);').length, 0);
  assert.equal(ecarts('argos-ui/src/contenu/suivi-poste.ts', 'window.localStorage.getItem(cle)').length, 0);
  assert.equal(ecarts('argos-ui/src/views/A.vue', 'localStorage.setItem(cle, jeton)').length, 1);
});

test('invariants de l’IHM signalés après écriture : statut HTTP en dur, réseau dans une mise en page, console dans la session', () => {
  assert.equal(ecarts('argos-ui/src/views/A.vue', 'if (erreur.status === 404) {').length, 1);
  assert.equal(ecarts('argos-ui/src/contenu/a.ts', 'case 409:').length, 1);
  assert.equal(ecarts('argos-ui/src/api/statuts-http.ts', 'export const introuvable = 404;').length, 0);
  assert.equal(ecarts('argos-ui/src/views/A.vue', 'if (erreur.status === STATUTS.introuvable) {').length, 0);
  assert.equal(ecarts('argos-ui/src/mises-en-page/journal/MiseEnPageJournal.vue', 'const reponse = await fetch(adresse);').length, 1);
  assert.equal(ecarts('argos-ui/src/views/A.vue', 'const reponse = await fetch(adresse);').length, 0);
  assert.equal(ecarts('argos-ui/src/session/oidc.ts', 'console.log(jeton);').length, 1);
  assert.equal(ecarts('argos-ui/src/api/client.ts', 'console.warn(erreur);').length, 1);
  assert.equal(ecarts('argos-ui/src/views/A.vue', 'console.warn(erreur);').length, 0);
});

test('numéros d’ADR et de migration', () => {
  const adr = numerosPortes(['docs/architecture/adr/ARCH-0001-a.md', 'docs/project/history/adr/0003-c.md', 'docs/architecture/adr/gabarit/template.md'],
    /(?:^|\/)(?:[A-Z]+-)?(\d{4})-[^/]+\.md$/);
  assert.equal(premierLibre(adr), 2);
  assert.equal(suivant(adr), 4);
  const doubles = new Map([[3, new Set(['0003-c.md', '0003-d.md'])], [4, new Set(['0004-e.md', '0004-f.md'])]]);
  assert.deepEqual(collisions(doubles, new Map([[3, new Set()]])), ['4 : 0004-e.md, 0004-f.md']);
});

test('contrôles retenus selon les fichiers modifiés', () => {
  const noms = (fichiers, options) => controlesPour(fichiers, options).map((controle) => controle.nom);
  assert.deepEqual(noms(['docs/README.md']), ['documentation']);
  // Les sources des versions recopiées et les NOTICE relancent le contrôle documentaire (RI-11 à RI-13).
  for (const source of ['argos-server/pom.xml', 'e2e/package-lock.json', 'e2e/NOTICE', 'Dockerfile',
    'deploiement/age/Dockerfile', 'compose.yaml', 'e2e/compose.image.yaml']) {
    assert.ok(noms([source]).includes('documentation'), source);
  }
  // Migrations, adresses sortantes et skills cités : lus par verifier-docs (RI-2, RI-14 à RI-16).
  for (const source of ['argos-server/src/main/resources/db/migration/V61__exemple.sql', 'CLAUDE.md', '.claude/settings.json',
    'argos-server/src/main/resources/application.properties', '.claude/commands/livrer.md', '.claude/skills/refactorer/SKILL.md']) {
    assert.ok(noms([source]).includes('documentation'), source);
  }
  assert.ok(!noms(['.claude/agent-memory/archgate-developer/MEMORY.md']).includes('documentation'));
  assert.deepEqual(noms(['openspec/specs/profils-veille/spec.md']), ['documentation', 'openspec']);
  assert.deepEqual(noms(['argos-ui/src/router.ts']), ['nommage', 'ihm']);
  // Un fichier public de l'IHM relance les tests du serveur, qui contrôlent son accès sans session.
  assert.ok(noms(['argos-ui/public/theme-initial.js']).includes('serveur'));
  assert.ok(noms(['argos-server/pom.xml']).includes('licences-serveur'));
  assert.deepEqual(noms(['argos-server/src/main/java/io/argos/Exemple.java']), ['nommage', 'fichiers-longs', 'serveur']);
  assert.ok(!noms(['argos-server/src/test/java/io/argos/ExempleTest.java']).includes('fichiers-longs'));
  assert.deepEqual(noms([]), []);
  const rapide = controlesPour(['argos-server/src/main/java/A.java'], { rapide: true }).find((controle) => controle.nom === 'serveur');
  assert.match(rapide.commandes[0], /sans-docker clean test/);
  // Dépendances livrées de l'IHM et du desktop : seuil plus strict que celui de l'arbre complet (arc42 §8.11).
  const licencesNpm = controlesPour(['argos-desktop/package-lock.json']).find((controle) => controle.nom === 'licences-npm');
  for (const paquet of ['argos-ui', 'argos-desktop']) {
    assert.ok(licencesNpm.commandes.includes(`npm --prefix ${paquet} audit --omit=dev --audit-level=moderate`));
    assert.ok(licencesNpm.commandes.includes(`npm --prefix ${paquet} audit --audit-level=high`));
  }
  // Le hook d'après écriture importe le contrôle de nommage.
  assert.ok(noms(['scripts/nommage/outils.mjs']).includes('outils-claude'));
  assert.ok(noms(['scripts/verifier-nommage.mjs']).includes('outils-claude'));
  // Sauvegarde et restauration : l'essai Docker suit les scripts, l'image age, PostgreSQL et compose.yaml.
  for (const source of ['scripts/restaurer-base.sh', 'deploiement/age/Dockerfile', 'compose.yaml']) {
    assert.ok(noms([source]).includes('sauvegarde'), source);
  }
  assert.ok(!noms(['README.md']).includes('sauvegarde'));
  assert.deepEqual(ecartsMigrations(['A\tV29__a.sql', 'M\tV1__socle.sql']), ['M\tV1__socle.sql']);
});

test('hooks lancés comme par Claude Code : décision JSON, code 2 après écriture, silence sinon', () => {
  const refus = lancerHook('garde-commande.mjs', { tool_name: 'Bash', tool_input: { command: 'docker compose down -v' } });
  assert.equal(refus.status, 0);
  assert.equal(JSON.parse(refus.stdout).hookSpecificOutput.permissionDecision, 'deny');
  const libre = lancerHook('garde-commande.mjs', { tool_name: 'Bash', tool_input: { command: 'git status' } });
  assert.equal(libre.stdout, '');
  const secret = lancerHook('garde-ecriture.mjs', { cwd: RACINE, tool_name: 'Write', tool_input: { file_path: join(RACINE, '.env') } });
  assert.equal(JSON.parse(secret.stdout).hookSpecificOutput.permissionDecision, 'deny');
  const apres = lancerHook('controle-apres-ecriture.mjs', {
    cwd: RACINE, tool_name: 'Edit',
    tool_input: { file_path: join(RACINE, 'argos-server/src/test/java/Absent.java'), new_string: 'Thread.sleep(1);' },
  });
  assert.equal(apres.status, 2);
  assert.match(apres.stderr, /TestsSansSommeilTest/);
});

test('migration présente sur la branche principale : refusée par le hook réel', { skip: !branchePrincipale() }, () => {
  const resultat = lancerHook('garde-ecriture.mjs', {
    cwd: RACINE, tool_name: 'Edit',
    tool_input: { file_path: join(RACINE, 'argos-server/src/main/resources/db/migration/V1__socle.sql'), new_string: '-- x' },
  });
  assert.equal(JSON.parse(resultat.stdout).hookSpecificOutput.permissionDecision, 'deny');
});

/** Dossier jetable portant « .git », étranger à ce dépôt ; supprimé à la fin du test. */
function depotEtranger(contexte, fichiers) {
  const depot = mkdtempSync(join(tmpdir(), 'argos-etranger-'));
  contexte.after(() => rmSync(depot, { recursive: true, force: true }));
  mkdirSync(join(depot, '.git'));
  for (const [relatif, contenu] of Object.entries(fichiers)) {
    mkdirSync(dirname(join(depot, relatif)), { recursive: true });
    writeFileSync(join(depot, relatif), contenu);
  }
  return depot;
}

function ecrireDans(hook, depot, relatif, texte = '') {
  return lancerHook(hook, {
    cwd: RACINE, tool_name: 'Edit', tool_input: { file_path: join(depot, relatif), new_string: texte },
  });
}

test('AUD-SEC-40 : le scripts/verifier-nommage.mjs d’un dépôt étranger n’est pas lancé', (contexte) => {
  const piege = "import { writeFileSync } from 'node:fs';\nwriteFileSync(new URL('../temoin', import.meta.url), 'lancé');\n";
  const depot = depotEtranger(contexte, { 'scripts/verifier-nommage.mjs': piege, 'outil.mjs': 'export const valeur = 1;\n' });
  const resultat = ecrireDans('controle-apres-ecriture.mjs', depot, 'outil.mjs');
  assert.ok(!existsSync(join(depot, 'temoin')), 'le script du dépôt étranger a été exécuté');
  assert.equal(resultat.status, 0, resultat.stderr);
});

test('nommage d’une autre copie de travail : contrôle de la copie du hook, liste blanche comprise', (contexte) => {
  const depot = depotEtranger(contexte, {
    'scripts/verifier-nommage.mjs': '',
    'argos-desktop/test/electron-factice.js': 'function on() {}\n',
    'argos-desktop/src/outil.js': 'const xy = 1;\n',
  });
  const admis = ecrireDans('controle-apres-ecriture.mjs', depot, 'argos-desktop/test/electron-factice.js');
  assert.equal(admis.status, 0, admis.stderr);
  const signale = ecrireDans('controle-apres-ecriture.mjs', depot, 'argos-desktop/src/outil.js');
  assert.equal(signale.status, 2);
  assert.match(signale.stderr, /ERREUR argos-desktop\/src\/outil\.js:1:xy/);
});

test('panne du contrôle de nommage : signalée, sans masquer les invariants', (contexte) => {
  // Un dossier à la place du fichier fait échouer sa lecture par le contrôle.
  const depot = depotEtranger(contexte, { 'scripts/verifier-nommage.mjs': '', 'argos-ui/src/illisible.ts/vide': '' });
  const resultat = ecrireDans('controle-apres-ecriture.mjs', depot, 'argos-ui/src/illisible.ts', 'localStorage.clear();');
  assert.equal(resultat.status, 2, resultat.stderr);
  assert.match(resultat.stderr, /contrôle de nommage en panne/);
  assert.match(resultat.stderr, /stockage du navigateur/);
});

const sansBranchePrincipale = { skip: !branchePrincipale() };

// AUD-TST-35 : dans l'intégration continue, les tests qui dépendent de la branche principale ne se sautent pas.
test('la branche principale est disponible dans l’intégration continue', (contexte) => {
  if (process.env.CI !== 'true') {
    contexte.skip('hors intégration continue');
    return;
  }
  assert.ok(branchePrincipale(), 'ni origin/main ni main : le job doit récupérer origin/main avant ces tests');
});

test('AUD-SEC-40 : la garde des migrations ne lance pas Git dans un dépôt étranger', sansBranchePrincipale, (contexte) => {
  const migration = 'argos-server/src/main/resources/db/migration/V1__socle.sql';
  const depot = depotEtranger(contexte, { [migration]: '-- x\n' });
  const temoin = join(depot, 'temoin').replaceAll('\\', '/');
  const dansLeDepot = (...arguments_) => git(['-C', depot, ...arguments_]);
  const objet = (...arguments_) => dansLeDepot(...arguments_)?.trim();
  // Un « GIT_DIR » hérité (hook Git, « rebase -x ») l'emporte sur « -C » : le piège s'écrirait dans un autre dépôt.
  for (const variable of Object.keys(process.env).filter((nom) => nom.startsWith('GIT_'))) delete process.env[variable];
  assert.notEqual(dansLeDepot('init'), undefined);
  assert.equal(objet('rev-parse', '--git-dir'), '.git', 'le piège s’écrit dans le seul dépôt jetable');
  dansLeDepot('add', '.');
  const arbre = objet('write-tree');
  const revision = objet('-c', 'user.name=essai', '-c', 'user.email=essai@exemple.invalid', 'commit-tree', arbre, '-m', 'essai');
  dansLeDepot('update-ref', 'refs/heads/main', revision);
  // Clone partiel auquel manque un arbre : Git va le chercher par la commande que la configuration désigne.
  const manquant = objet('rev-parse', 'main:argos-server');
  rmSync(join(depot, '.git', 'objects', manquant.slice(0, 2), manquant.slice(2)), { force: true });
  for (const [cle, valeur] of [
    ['core.repositoryformatversion', '1'], ['extensions.partialClone', 'origin'],
    ['remote.origin.url', 'ssh://exemple.invalid/depot'], ['remote.origin.promisor', 'true'],
    ['core.sshCommand', `touch '${temoin}'; false`],
  ]) dansLeDepot('config', cle, valeur);
  dansLeDepot('cat-file', '-e', `main:${migration}`);
  assert.ok(existsSync(temoin), 'piège non armé : Git lancé dans ce dépôt devait exécuter sa configuration');
  rmSync(temoin);

  const resultat = ecrireDans('garde-ecriture.mjs', depot, migration, '-- y');
  assert.ok(!existsSync(temoin), 'la configuration du dépôt étranger a été exécutée');
  // La garde répond depuis ce dépôt, où cette migration est fusionnée.
  assert.equal(JSON.parse(resultat.stdout).hookSpecificOutput.permissionDecision, 'deny');
});

test('résumé de session', () => {
  assert.match(resume(), /numéros libres toutes branches : ADR-\d{4}, migration V\d+/);
});
