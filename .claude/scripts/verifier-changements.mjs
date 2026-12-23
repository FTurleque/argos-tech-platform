#!/usr/bin/env node
// Contrôles de non-régression des zones touchées : reprend les commandes de l'intégration continue et ne lance que
// celles que les fichiers modifiés rendent utiles.
// Usage : node .claude/scripts/verifier-changements.mjs [--liste] [--tout] [--rapide] [--verbeux] [--base <référence>]
//   --liste    affiche les commandes retenues sans les exécuter
//   --tout     retient tous les contrôles, quels que soient les fichiers modifiés
//   --rapide   serveur : tests sans Docker (profil sans-docker), sans seuils de couverture
//   --verbeux  affiche la sortie complète des commandes (sinon : fin de sortie des seules commandes en échec)
//   --base     référence de comparaison (par défaut : origin/main, sinon main)
// Code de sortie : 0 si tous les contrôles réussissent, 1 sinon.

import { spawnSync } from 'node:child_process';
import { resolve } from 'node:path';
import { pathToFileURL } from 'node:url';
import { RACINE, branchePrincipale, git, lignesGit } from '../lib/depot.mjs';

const MIGRATIONS = 'argos-server/src/main/resources/db/migration/';
// Documentation, NOTICE et sources des versions qu'ils recopient.
const SOURCES_DOCUMENTAIRES = /^(docs|openspec)\/|(^|\/)(README\.md|NOTICE|Dockerfile|package-lock\.json|pom\.xml|compose[.\w]*\.yaml)$/;
// Configuration de Claude (skills cités), migrations et adresses sortantes que la documentation inventorie.
const SOURCES_INVENTORIEES =
  /^(CLAUDE\.md|\.claude\/(settings\.json|(agents|commands|rules|skills)\/.*)|argos-server\/src\/main\/resources\/(application\.properties|db\/migration\/.*))$/;
const LIGNES_AFFICHEES = 80;
const TAMPON_MAXIMAL = 256 * 1024 * 1024;

const MAVEN = 'mvn -B -f argos-server/pom.xml';

/** Contrôles dans l'ordre d'exécution : les plus rapides d'abord. `concerne` reçoit un chemin relatif. */
export const CONTROLES = [
  { nom: 'nommage', concerne: (chemin) => /\.(java|ts|vue|js|mjs)$/.test(chemin),
    commandes: ['node scripts/verifier-nommage.mjs'] },
  // Signale sans échouer (AUD-QUA-18) : la longueur d'un fichier est une alerte de lecture.
  { nom: 'fichiers-longs', concerne: (chemin) => /^argos-server\/src\/main\/java\/.*\.java$/.test(chemin),
    commandes: ['node scripts/signaler-fichiers-longs.mjs'] },
  { nom: 'configuration', concerne: (chemin) => /(application\.properties|compose\.yaml|\.env\.example|docs\/deploiement\/)/.test(chemin),
    commandes: ['node scripts/verifier-configuration.mjs'] },
  { nom: 'version-base', concerne: (chemin) => /^(compose\.yaml|deploiement\/postgres\/|scripts\/essai-garde-version-base\.sh)/.test(chemin),
    commandes: ['sh scripts/essai-garde-version-base.sh'] },
  { nom: 'sauvegarde',
    concerne: (chemin) => /^(compose\.yaml|deploiement\/(postgres|age)\/|scripts\/(sauvegarde-commun|sauvegarder-base|restaurer-base|essai-sauvegarde-restauration)\.sh$)/.test(chemin),
    commandes: ['sh scripts/essai-sauvegarde-restauration.sh'] },
  { nom: 'royaume', concerne: (chemin) => chemin.startsWith('deploiement/keycloak/'),
    commandes: ['node scripts/verifier-royaume.mjs'] },
  { nom: 'documentation', concerne: (chemin) => SOURCES_DOCUMENTAIRES.test(chemin) || SOURCES_INVENTORIEES.test(chemin),
    commandes: ['node scripts/verifier-docs.mjs'] },
  { nom: 'openspec', concerne: (chemin) => chemin.startsWith('openspec/'),
    commandes: ['openspec validate --all --strict'] },
  { nom: 'outils-claude',
    concerne: (chemin) => /^(\.claude\/(hooks|scripts|lib)|scripts\/nommage)\/.*\.mjs$|^scripts\/verifier-nommage\.mjs$/.test(chemin),
    commandes: ['node --test ".claude/hooks/*.test.mjs"'] },
  { nom: 'scripts', concerne: (chemin) => chemin.startsWith('scripts/') || chemin.startsWith('e2e/performance/'),
    commandes: ['node --test "scripts/*.test.mjs" "e2e/performance/*.test.mjs"'] },
  { nom: 'e2e-types', concerne: (chemin) => chemin.startsWith('e2e/'),
    commandes: ['npm --prefix e2e run typecheck'] },
  { nom: 'ihm', concerne: (chemin) => chemin.startsWith('argos-ui/'),
    commandes: ['npm --prefix argos-ui test', 'npm --prefix argos-ui run typecheck', 'npm --prefix argos-ui run build',
      'node scripts/verifier-budget-ihm.mjs argos-ui/dist'] },
  { nom: 'desktop', concerne: (chemin) => chemin.startsWith('argos-desktop/'),
    commandes: ['npm --prefix argos-desktop run check'] },
  { nom: 'licences-npm', concerne: (chemin) => /^argos-(ui|desktop)\/package(-lock)?\.json$/.test(chemin),
    commandes: [
      'node scripts/verifier-licences-npm.mjs --paquet argos-ui --paquet argos-desktop',
      'npm --prefix argos-ui audit --omit=dev --audit-level=moderate',
      'npm --prefix argos-desktop audit --omit=dev --audit-level=moderate',
      'npm --prefix argos-ui audit --audit-level=high',
      'npm --prefix argos-desktop audit --audit-level=high',
    ] },
  { nom: 'audit-e2e', concerne: (chemin) => /^e2e\/package(-lock)?\.json$/.test(chemin),
    commandes: ['npm --prefix e2e audit --audit-level=high'] },
  { nom: 'serveur', concerne: (chemin) => chemin.startsWith('argos-server/') || chemin === 'argos-ui/src/api/openapi.json' ||
    chemin.startsWith('argos-ui/public/'),
    commandes: [`${MAVEN} clean verify`, 'node scripts/verifier-couverture-modules.mjs'],
    rapides: [`${MAVEN} -P sans-docker clean test`] },
  { nom: 'licences-serveur', concerne: (chemin) => chemin === 'argos-server/pom.xml' || chemin === 'scripts/verifier-licences-serveur.mjs',
    commandes: [`${MAVEN} -P licences validate`] },
];

/** Contrôles retenus pour une liste de fichiers modifiés. */
export function controlesPour(fichiers, { tout = false, rapide = false } = {}) {
  return CONTROLES
    .filter((controle) => tout || fichiers.some((chemin) => controle.concerne(chemin)))
    .map((controle) => ({ nom: controle.nom, commandes: rapide && controle.rapides ? controle.rapides : controle.commandes }));
}

/** Écarts à DATA-0054 dans une sortie « git diff --name-status » : tout statut autre qu'un ajout. */
export function ecartsMigrations(statuts) {
  return statuts.filter((ligne) => !ligne.startsWith('A'));
}

function fichiersModifies(base) {
  const depuisBase = base ? lignesGit(['diff', '--name-only', '--no-renames', `${base}...HEAD`]) : [];
  const nonValides = lignesGit(['diff', '--name-only', '--no-renames', 'HEAD']);
  const nonSuivis = lignesGit(['ls-files', '--others', '--exclude-standard']);
  return [...new Set([...depuisBase, ...nonValides, ...nonSuivis])];
}

/** Migrations présentes sur la base et modifiées ou supprimées dans la copie de travail. */
function migrationsAlterees(base) {
  const ancetre = git(['merge-base', base, 'HEAD'])?.trim();
  if (!ancetre) return [`référence ${base} sans ancêtre commun : garde des migrations non exécutée`];
  return ecartsMigrations(lignesGit(['diff', '--no-renames', '--name-status', ancetre, '--', MIGRATIONS]));
}

function executer(commande, verbeux) {
  console.log(`\n▶ ${commande}`);
  const resultat = spawnSync(commande, {
    cwd: RACINE, shell: true, encoding: 'utf8', maxBuffer: TAMPON_MAXIMAL, stdio: verbeux ? 'inherit' : 'pipe',
  });
  const reussie = resultat.status === 0;
  if (!reussie && !verbeux) {
    const sortie = `${resultat.stdout ?? ''}\n${resultat.stderr ?? ''}`.trim().split('\n');
    console.log(sortie.slice(-LIGNES_AFFICHEES).join('\n'));
  }
  console.log(reussie ? '✔ réussi' : `✘ échec (code ${resultat.status ?? resultat.signal})`);
  return reussie;
}

function lireOptions(arguments_) {
  const rang = arguments_.indexOf('--base');
  return {
    liste: arguments_.includes('--liste'),
    tout: arguments_.includes('--tout'),
    rapide: arguments_.includes('--rapide'),
    verbeux: arguments_.includes('--verbeux'),
    base: rang >= 0 ? arguments_[rang + 1] : branchePrincipale(),
  };
}

function principal(arguments_) {
  const options = lireOptions(arguments_);
  if (!options.base && !options.tout) {
    console.error('Aucune référence de comparaison trouvée : préciser --base <référence> ou --tout.');
    return 1;
  }
  const fichiers = fichiersModifies(options.base);
  const controles = controlesPour(fichiers, options);
  const alterees = options.base ? migrationsAlterees(options.base) : [];
  console.log(`${fichiers.length} fichier(s) modifié(s) depuis ${options.base ?? '(aucune base)'}.`);
  console.log(`Contrôles retenus : ${controles.map((controle) => controle.nom).join(', ') || 'aucun'}.`);
  for (const ecart of alterees) console.error(`ERREUR migration fusionnée modifiée (DATA-0054) : ${ecart}`);
  if (options.liste) {
    for (const controle of controles) controle.commandes.forEach((commande) => console.log(`  [${controle.nom}] ${commande}`));
    return alterees.length === 0 ? 0 : 1;
  }
  const echecs = controles.flatMap((controle) => controle.commandes.filter((commande) => !executer(commande, options.verbeux)));
  console.log(`\nBilan : ${echecs.length} commande(s) en échec${alterees.length ? `, ${alterees.length} migration(s) altérée(s)` : ''}.`);
  for (const commande of echecs) console.log(`  ✘ ${commande}`);
  if (controles.some((controle) => controle.nom === 'serveur') && options.rapide) {
    console.log('Mode rapide : les tests qui exigent Docker et les seuils de couverture restent à exécuter.');
  }
  return echecs.length === 0 && alterees.length === 0 ? 0 : 1;
}

if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  process.exit(principal(process.argv.slice(2)));
}
