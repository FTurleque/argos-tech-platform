#!/usr/bin/env node
// Contrôle documentaire ARGOS : liens internes et ancres, chemins du dépôt cités en code en ligne, blocs Mermaid,
// identifiants d'exigences OpenSpec cités dans la documentation, ancres de méthode Java citées (`Classe.java#methode`,
// `Classe#methode`, `paquet/Classe#methode` et les `#methode` qui les prolongent ; scripts/citations-docs.mjs), statut
// des tâches que le registre des spécifications cite cochées ou décochées, « ; » des messages et notes de
// sequenceDiagram, inventaires d'arc42 (statut des ADR, migrations §8.7, tâches planifiées §8.5, interfaces sortantes
// §3.5 et D-12, plage de migrations de l'inventaire des diagrammes, skills cités par CLAUDE.md et .claude/ ;
// scripts/inventaires-docs.mjs), tag d'image PostgreSQL cité par le README racine et docs/ (même version que
// compose.yaml), registre des spécifications (changements actifs, archivés et specs de référence du dépôt), statuts
// d'ADR et de changements recopiés, en-têtes des fiches de capacité (scripts/statuts-docs.mjs), versions de composants
// et d'images recopiées, entrées de version des NOTICE (scripts/versions-docs.mjs ; les ADR, les baselines et les
// documents d'un changement actif gardent les versions de leur date).
// Fichiers contrôlés : README.md de la racine et de chaque sous-projet (dossier de premier niveau qui en a un),
// Markdown de docs/ et openspec/ (hors modèles du schéma, audits datés, rapports du superviseur et changements
// archivés). Des changements archivés, seuls les blocs de code (type Mermaid, clôture, rendu) et le « ; » de séquence
// sont contrôlés.
// Usage : node scripts/verifier-docs.mjs [--rendu]
//   --rendu : rend chaque bloc Mermaid avec Mermaid CLI (mmdc) ; mmdc absent est une erreur. La configuration de
//   Puppeteer (scripts/mermaid-puppeteer.json) lance le navigateur sans bac à sable, ce qu'exigent les exécuteurs Linux
//   de l'intégration continue ; PUPPETEER_EXECUTABLE_PATH désigne un navigateur déjà installé.
// Code de sortie : 0 sans erreur, 1 en cas d'erreur.

import { readFileSync, readdirSync, statSync, existsSync, writeFileSync, mkdtempSync, rmSync } from 'node:fs';
import { join, dirname, resolve, relative, sep } from 'node:path';
import { tmpdir } from 'node:os';
import { spawnSync } from 'node:child_process';
import { fileURLToPath, pathToFileURL } from 'node:url';
import {
  ecartsInterfacesSortantes, ecartsMigrations, ecartsPlageMigrations, ecartsRegistre, ecartsSkillsCites, ecartsStatutsAdr,
  ecartsTachesPlanifiees, ecartsTagsPostgres, identitesPlanifiees, identifiantDeFichierAdr, lignesDesFrontieres, pluginsActives,
  proprietesAdresse, proprietesAdresseInjectees, sectionDe, skillsDuPoste, statutDeFichierAdr, statutsDeIndex,
  statutsDeSection91, versionPostgresDeCompose,
} from './inventaires-docs.mjs';
import {
  changementsSansDate, ecartsChangementsCites, ecartsDecisionProposee, ecartsEnteteFiche, ecartsStatutsAdrCites,
} from './statuts-docs.mjs';
import { ancresDeMethodes, cheminsCites, ecartAncreDeClasse, methodeDeclaree } from './citations-docs.mjs';
import {
  ecartsTagsImages, ecartsVersionsComposants, ecartsVersionsNotice, imagesEmployees, versionsDuVerrou,
  versionsEmployees,
} from './versions-docs.mjs';

const RACINE = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const AVEC_RENDU = process.argv.includes('--rendu');
const CONFIGURATION_PUPPETEER = join(RACINE, 'scripts', 'mermaid-puppeteer.json');

// Dossiers parcourus et exclusions. Les modèles du schéma contiennent des
// liens fictifs (<capability-path>) et la copie officielle est en anglais.
const DOSSIERS = ['docs', 'openspec'];
const FICHIERS_RACINE = ['README.md'];
// Dossiers de premier niveau sans README de sous-projet à contrôler.
const HORS_SOUS_PROJETS = new Set(['docs', 'openspec', 'node_modules']);
// Les audits datés et les changements archivés décrivent le dépôt à leur date : leurs liens et chemins cités ne
// suivent pas les renommages ultérieurs, ils ne sont donc pas parcourus. Les rapports du superviseur de code (plugin
// code-supervisor, non versionnés) sont des sorties d'outil, pas de la documentation. Le préfixe « 2 » vise les dossiers
// d'audit nommés par leur date : l'index docs/project/audits/README.md est contrôlé.
const ARCHIVES = join('openspec', 'changes', 'archive');
const EXCLUS = [
  join('openspec', 'schemas'),
  ARCHIVES,
  join('docs', 'project', 'audits', '2'),
  join('docs', 'project', 'rapport-supervisor'),
];
const TYPES_MERMAID = [
  'flowchart', 'graph', 'sequenceDiagram', 'classDiagram', 'stateDiagram-v2',
  'stateDiagram', 'erDiagram', 'C4Context', 'C4Container', 'C4Component',
  'C4Dynamic', 'C4Deployment', 'gantt', 'timeline', 'mindmap', 'journey',
  'pie', 'gitGraph', 'quadrantChart', 'requirementDiagram', 'xychart-beta',
  'block-beta', 'architecture-beta', 'kanban',
];
const CLOTURE = /^\s*(```|~~~)\s*([\w-]*)/;

const erreurs = [];
const avertissements = [];
const rel = (fichier) => relative(RACINE, fichier).split(sep).join('/');

function listerMarkdown(dossier, exclus = EXCLUS) {
  const resultat = [];
  if (!existsSync(dossier)) return resultat;
  for (const nom of readdirSync(dossier)) {
    const chemin = join(dossier, nom);
    if (exclus.some((exclu) => relative(RACINE, chemin).startsWith(exclu))) continue;
    if (statSync(chemin).isDirectory()) resultat.push(...listerMarkdown(chemin, exclus));
    else if (nom.endsWith('.md')) resultat.push(chemin);
  }
  return resultat;
}

// Lignes hors blocs de code, numéros de ligne conservés. Avec `sansCodeEnLigne`,
// le code entre accents graves est aussi retiré (liens d'exemple non contrôlés).
function lignesHorsCode(texte, sansCodeEnLigne) {
  let dansBloc = false;
  return texte.split('\n').map((ligne) => {
    if (CLOTURE.test(ligne)) { dansBloc = !dansBloc; return ''; }
    if (dansBloc) return '';
    return sansCodeEnLigne ? ligne.replace(/`[^`]*`/g, '') : ligne;
  });
}

// Ancre GitHub : minuscules, ponctuation retirée, espaces remplacés par des tirets.
function ancre(titre) {
  return titre
    .replace(/<[^>]+>/g, '')
    .replace(/\[([^\]]*)\]\([^)]*\)/g, '$1')
    .toLowerCase()
    .replace(/[^\p{L}\p{N}\p{M}\s_-]/gu, '')
    .replace(/\s/g, '-');
}

const cacheAncres = new Map();
function ancresDe(fichier) {
  if (cacheAncres.has(fichier)) return cacheAncres.get(fichier);
  const occurrences = new Map();
  const ancres = new Set();
  for (const ligne of lignesHorsCode(readFileSync(fichier, 'utf8'), false)) {
    const titre = /^#{1,6}\s+(.*?)\s*#*\s*$/.exec(ligne);
    if (!titre) continue;
    const base = ancre(titre[1]);
    const rang = occurrences.get(base) ?? 0;
    ancres.add(rang === 0 ? base : `${base}-${rang}`);
    occurrences.set(base, rang + 1);
  }
  cacheAncres.set(fichier, ancres);
  return ancres;
}

// Décode un segment d'URL ; un encodage invalide est signalé et lève une erreur.
function decoder(valeur, emplacement, cible) {
  try {
    return decodeURIComponent(valeur);
  } catch {
    erreurs.push(`${emplacement} lien illisible (encodage) : ${cible}`);
    throw new URIError(cible);
  }
}

function resoudreCible(fichier, chemin) {
  if (!chemin) return fichier;
  return chemin.startsWith('/') ? join(RACINE, chemin) : resolve(dirname(fichier), chemin);
}

function verifierAncre(cibleFichier, fragment, emplacement, cible) {
  if (!cibleFichier.endsWith('.md') || !statSync(cibleFichier).isFile()) return;
  if (!ancresDe(cibleFichier).has(fragment)) erreurs.push(`${emplacement} ancre introuvable : ${cible}`);
}

function verifierLien(fichier, emplacement, cible) {
  if (/^(https?:|mailto:)/.test(cible)) return;
  const [cheminBrut, fragmentBrut] = cible.split('#');
  try {
    const cibleFichier = resoudreCible(fichier, decoder(cheminBrut, emplacement, cible));
    if (!existsSync(cibleFichier)) {
      erreurs.push(`${emplacement} lien cassé : ${cible}`);
      return;
    }
    if (fragmentBrut) verifierAncre(cibleFichier, decoder(fragmentBrut, emplacement, cible), emplacement, cible);
  } catch (erreur) {
    if (!(erreur instanceof URIError)) throw erreur;
  }
}

function verifierLiens(fichier, texte) {
  lignesHorsCode(texte, true).forEach((ligne, index) => {
    for (const lien of ligne.matchAll(/!?\[[^\]]*\]\(([^)\s]+)(?:\s+"[^"]*")?\)/g)) {
      verifierLien(fichier, `${rel(fichier)}:${index + 1}`, lien[1]);
    }
  });
}

function verifierAncreDeChemin(fichier, { chemin, methode }, emplacement) {
  const fichierJava = existsSync(join(RACINE, chemin)) ? join(RACINE, chemin) : join(dirname(fichier), chemin);
  if (existsSync(fichierJava) && !methodeDeclaree(readFileSync(fichierJava, 'utf8'), methode)) {
    erreurs.push(`${emplacement} méthode introuvable : ${chemin}#${methode}`);
  }
}

// Une ancre citée par chemin vise ce fichier ; une ancre citée par classe vise les sources Java du serveur.
function verifierAncresDeMethodes(fichier, texte, sources) {
  for (const unite of unitesDeLecture(texte)) {
    for (const ancre of ancresDeMethodes(unite.texte)) {
      const emplacement = `${rel(fichier)}:${unite.ligne + ancre.rang}`;
      if (ancre.chemin) {
        verifierAncreDeChemin(fichier, ancre, emplacement);
        continue;
      }
      const ecart = ecartAncreDeClasse(ancre, sources, (source) => readFileSync(join(RACINE, source), 'utf8'));
      if (ecart) erreurs.push(`${emplacement} ${ecart}`);
    }
  }
}

function verifierCheminsCites(fichier, texte) {
  lignesHorsCode(texte, false).forEach((ligne, index) => {
    const emplacement = `${rel(fichier)}:${index + 1}`;
    for (const chemin of cheminsCites(ligne)) {
      // Un README de sous-projet cite aussi ses fichiers depuis son propre dossier (`scripts/lancer.mjs` dans e2e/).
      const trouve = existsSync(join(RACINE, chemin)) || existsSync(join(dirname(fichier), chemin));
      if (!trouve) erreurs.push(`${emplacement} chemin cité introuvable : ${chemin}`);
    }
  });
}

/** README.md des dossiers de premier niveau (sous-projets), triés. */
export function readmeSousProjets(racine) {
  return readdirSync(racine, { withFileTypes: true })
    .filter((entree) => entree.isDirectory() && !entree.name.startsWith('.') && !HORS_SOUS_PROJETS.has(entree.name))
    .map((entree) => join(racine, entree.name, 'README.md'))
    .filter(existsSync)
    .sort();
}

/** Type d'un bloc Mermaid : premier mot de la première ligne utile, hors commentaires `%%` et en-tête YAML `---`. */
export function typeMermaid(corps) {
  const lignes = corps.map((ligne) => ligne.trim());
  const apresEntete = lignes[lignes.findIndex(Boolean)] === '---'
    ? lignes.slice(lignes.indexOf('---', lignes.indexOf('---') + 1) + 1)
    : lignes;
  return apresEntete.find((ligne) => ligne && !ligne.startsWith('%%'))?.split(/\s+/)[0];
}

const blocsMermaid = [];
function controlerBloc(fichier, langage, ligneDebut, corps) {
  const emplacement = `${rel(fichier)}:${ligneDebut + 1}`;
  if (['plantuml', 'puml'].includes(langage)) {
    erreurs.push(`${emplacement} bloc PlantUML interdit (ADR-0005)`);
    return;
  }
  if (langage !== 'mermaid') return;
  const type = typeMermaid(corps);
  if (!type) erreurs.push(`${emplacement} bloc Mermaid vide`);
  else if (!TYPES_MERMAID.includes(type)) erreurs.push(`${emplacement} type Mermaid inconnu : ${type}`);
  else blocsMermaid.push({ emplacement, type, source: corps.join('\n') });
}

/** Blocs de code d'un texte (langage, ligne d'ouverture à partir de 0, lignes du corps) et ligne d'un bloc non fermé. */
export function blocsDeCode(texte) {
  const lignes = texte.split('\n');
  const blocs = [];
  let debut = -1;
  let langage = null;
  lignes.forEach((ligne, index) => {
    const cloture = CLOTURE.exec(ligne);
    if (!cloture) return;
    if (debut < 0) { debut = index; langage = cloture[2]; return; }
    blocs.push({ langage, ligneDebut: debut, corps: lignes.slice(debut + 1, index) });
    debut = -1;
    langage = null;
  });
  return { blocs, ligneNonFermee: debut };
}

function verifierBlocs(fichier, texte) {
  const { blocs, ligneNonFermee } = blocsDeCode(texte);
  for (const bloc of blocs) controlerBloc(fichier, bloc.langage, bloc.ligneDebut, bloc.corps);
  if (ligneNonFermee >= 0) erreurs.push(`${rel(fichier)}:${ligneNonFermee + 1} bloc de code non fermé`);
}

// Message (`A->>B: texte`) ou note (`Note over A: texte`) d'un diagramme de séquence : le texte suit le premier « : ».
const DEBUT_NOTE_SEQUENCE = /^\s*Note\s+(?:over|left of|right of)\s/;
const FLECHE_SEQUENCE = /-->>|->>|-->|->|--x|-x|--\)|-\)/;

/** Texte d'un message ou d'une note de séquence (ce qui suit le premier « : »), ou null pour toute autre ligne. */
function texteDeSequence(ligne) {
  const deuxPoints = ligne.indexOf(':');
  if (deuxPoints < 0) return null;
  const avant = ligne.slice(0, deuxPoints);
  return DEBUT_NOTE_SEQUENCE.test(avant) || FLECHE_SEQUENCE.test(avant) ? ligne.slice(deuxPoints + 1) : null;
}

/**
 * Rangs (à partir de 0) des lignes d'un bloc Mermaid `sequenceDiagram` dont le texte de message ou de note contient
 * « ; » : Mermaid y lit une fin d'instruction et le rendu échoue.
 */
export function pointsVirgulesDeSequence(corps) {
  if (typeMermaid(corps) !== 'sequenceDiagram') return [];
  const rangs = [];
  corps.forEach((ligne, rang) => {
    if (ligne.trim().startsWith('%%')) return;
    if (texteDeSequence(ligne.trimEnd())?.includes(';')) rangs.push(rang);
  });
  return rangs;
}

function verifierSequences(fichier, texte) {
  for (const bloc of blocsDeCode(texte).blocs.filter((candidat) => candidat.langage === 'mermaid')) {
    for (const rang of pointsVirgulesDeSequence(bloc.corps)) {
      erreurs.push(`${rel(fichier)}:${bloc.ligneDebut + rang + 2} « ; » dans un message ou une note de sequenceDiagram`);
    }
  }
}

// Préfixes déclarés dans le registre des capacités de docs/specifications/README.md.
function prefixesDeclares() {
  const registre = join(RACINE, 'docs', 'specifications', 'README.md');
  if (!existsSync(registre)) return [];
  const lignes = readFileSync(registre, 'utf8').matchAll(/^\|\s*`[a-z0-9/-]+`\s*\|\s*`([A-Z]{2,5})`\s*\|/gm);
  return [...lignes].map((ligne) => ligne[1]);
}

// Une capacité peut avoir une spec principale et des deltas : même dossier de capacité.
const capaciteDe = (fichierSpec) => dirname(fichierSpec).split(sep).pop();

function identifiantsDefinis(fichiersSpec) {
  const exigences = new Map();
  const scenarios = new Set();
  for (const fichier of fichiersSpec) {
    const texte = readFileSync(fichier, 'utf8');
    for (const entete of texte.matchAll(/^###\s+Requirement:\s+([A-Z]{2,5}-\d{2})\b/gm)) {
      const id = entete[1];
      const existant = exigences.get(id);
      if (existant && capaciteDe(existant) !== capaciteDe(fichier)) {
        erreurs.push(`identifiant ${id} défini dans deux capacités : ${rel(existant)} et ${rel(fichier)}`);
      }
      exigences.set(id, fichier);
    }
    for (const entete of texte.matchAll(/^####\s+Scenario:\s+([A-Z]{2,5}-\d{2}-S\d+)\b/gm)) scenarios.add(entete[1]);
  }
  return { exigences, scenarios };
}

function verifierCitations(fichiers, prefixes, { exigences, scenarios }) {
  const motif = new RegExp(`\\b(?:${prefixes.join('|')})-\\d{2}(?:-S\\d+)?\\b`, 'g');
  for (const fichier of fichiers) {
    lignesHorsCode(readFileSync(fichier, 'utf8'), false).forEach((ligne, index) => {
      for (const citation of ligne.matchAll(motif)) {
        const id = citation[0];
        const defini = /-S\d+$/.test(id) ? scenarios.has(id) : exigences.has(id);
        if (!defini) erreurs.push(`${rel(fichier)}:${index + 1} identifiant cité mais non défini : ${id}`);
      }
    });
  }
}

function verifierPrefixesUtilises(prefixes, exigences) {
  for (const prefixe of prefixes) {
    if (![...exigences.keys()].some((id) => id.startsWith(`${prefixe}-`))) {
      avertissements.push(`préfixe ${prefixe} déclaré sans exigence définie`);
    }
  }
}

// Chaque exigence d'un changement actif figure dans la matrice de son tasks.md.
function verifierMatrices(exigences) {
  const changements = join(RACINE, 'openspec', 'changes');
  if (!existsSync(changements)) return;
  for (const nom of readdirSync(changements)) {
    const dossier = join(changements, nom);
    if (nom === 'archive' || !statSync(dossier).isDirectory()) continue;
    const ids = [...exigences.entries()].filter(([, fichier]) => fichier.startsWith(dossier + sep)).map(([id]) => id);
    if (ids.length > 0) verifierMatrice(nom, join(dossier, 'tasks.md'), ids);
  }
}

function verifierMatrice(nomChangement, taches, ids) {
  if (!existsSync(taches)) {
    avertissements.push(`${nomChangement} : tasks.md absent, traçabilité non vérifiable`);
    return;
  }
  const contenu = readFileSync(taches, 'utf8');
  for (const id of ids) {
    if (!new RegExp(`^\\|\\s*${id}\\s*\\|`, 'm').test(contenu)) {
      erreurs.push(`${rel(taches)} exigence ${id} absente de la matrice de traçabilité`);
    }
  }
}

// Une ligne de tableau, un item de liste ou un titre ouvre sa propre unité de lecture.
const DEBUT_UNITE = /^(?:\||#{1,6}\s|\s*(?:[-*+]|\d+\.)\s)/;

// Unités de lecture du registre : ligne de tableau, item de liste, titre, ou paragraphe (lignes consécutives non vides) ;
// les blocs de code sont ignorés.
function unitesDeLecture(texte) {
  const unites = [];
  let courante = null;
  lignesHorsCode(texte, false).forEach((ligne, index) => {
    if (!ligne.trim()) { courante = null; return; }
    if (courante && !DEBUT_UNITE.test(ligne)) { courante.texte += `\n${ligne}`; return; }
    courante = { ligne: index + 1, texte: ligne };
    unites.push(courante);
  });
  return unites;
}

const LIEN_CHANGEMENT = String.raw`(?<![\w.-])\/?openspec\/changes\/((?:archive\/)?[A-Za-z0-9._-]+)\/`;
const TACHE_CITEE = String.raw`[Tt]âche\s+(\d+\.\d+)\s+(cochée|décochée)`;

/**
 * Écarts entre les tâches que le registre cite « cochée » ou « décochée » et le `tasks.md` du changement nommé :
 * le changement d'une citation est le dernier chemin `openspec/changes/…` qui la précède dans sa ligne de tableau,
 * son item de liste, son titre ou son paragraphe. `lireTaches(changement)` rend le contenu du `tasks.md`, ou null
 * s'il n'existe pas.
 */
export function ecartsTachesCitees(texte, lireTaches) {
  const ecarts = [];
  for (const unite of unitesDeLecture(texte)) {
    let changement = null;
    for (const trouve of unite.texte.matchAll(new RegExp(`${LIEN_CHANGEMENT}|${TACHE_CITEE}`, 'g'))) {
      if (trouve[1] !== undefined) { changement = trouve[1]; continue; }
      const ecart = ecartTache(changement, trouve[2], trouve[3], lireTaches);
      if (ecart) ecarts.push({ ligne: unite.ligne, ...ecart });
    }
  }
  return ecarts;
}

function ecartTache(changement, numero, etatCite, lireTaches) {
  const citation = `Tâche ${numero} ${etatCite}`;
  if (!changement) return { niveau: 'avertissement', message: `« ${citation} » sans changement identifiable avant elle` };
  const taches = lireTaches(changement);
  if (taches === null) return { niveau: 'erreur', message: `« ${citation} » : tasks.md introuvable pour ${changement}` };
  const numeroEchappe = numero.replace('.', String.raw`\.`);
  const caseTache = new RegExp(String.raw`^- \[([ xX])\] ${numeroEchappe}\b`, 'm').exec(taches);
  if (!caseTache) return { niveau: 'erreur', message: `« ${citation} » : tâche absente du tasks.md de ${changement}` };
  const etatReel = caseTache[1] === ' ' ? 'décochée' : 'cochée';
  if (etatReel === etatCite) return null;
  return { niveau: 'erreur', message: `« ${citation} » : la tâche est ${etatReel} dans le tasks.md de ${changement}` };
}

function verifierTachesCitees() {
  const registre = join(RACINE, 'docs', 'specifications', 'README.md');
  if (!existsSync(registre)) return;
  const lireTaches = (changement) => {
    const chemin = join(RACINE, 'openspec', 'changes', changement, 'tasks.md');
    return existsSync(chemin) ? readFileSync(chemin, 'utf8') : null;
  };
  for (const { niveau, ligne, message } of ecartsTachesCitees(readFileSync(registre, 'utf8'), lireTaches)) {
    (niveau === 'erreur' ? erreurs : avertissements).push(`${rel(registre)}:${ligne} ${message}`);
  }
}

const DOSSIER_ADR = join(RACINE, 'docs', 'architecture', 'adr');
const DOSSIER_ADR_HISTORIQUES = join(RACINE, 'docs', 'project', 'history', 'adr');
const ARC42 = join(RACINE, 'docs', 'architecture', 'arc42');
const DOSSIER_MIGRATIONS = join(RACINE, 'argos-server', 'src', 'main', 'resources', 'db', 'migration');
const SOURCES_SERVEUR = join(RACINE, 'argos-server', 'src', 'main', 'java');
const SOURCES_DE_TEST_SERVEUR = join(RACINE, 'argos-server', 'src', 'test', 'java');

function fichiersJava(dossier) {
  return readdirSync(dossier, { withFileTypes: true }).flatMap((entree) => {
    const chemin = join(dossier, entree.name);
    if (entree.isDirectory()) return fichiersJava(chemin);
    return entree.name.endsWith('.java') ? [chemin] : [];
  });
}

// Sources Java où se résolvent les classes citées, en chemins relatifs au dépôt.
function sourcesJavaCitables() {
  return [SOURCES_DE_TEST_SERVEUR, SOURCES_SERVEUR].filter(existsSync).flatMap(fichiersJava).map(rel);
}

function signalerEcarts(fichier, ecarts) {
  for (const ecart of ecarts) erreurs.push(`${rel(fichier)} ${ecart}`);
}

// Une source d'inventaire absente (fichier ou dossier renommé) est une erreur, jamais un inventaire vide.
function sourcesPresentes(sources) {
  const absentes = sources.filter((source) => !existsSync(source));
  for (const source of absentes) erreurs.push(`source d'inventaire introuvable : ${rel(source)}`);
  return absentes.length === 0;
}

function signalerLignes(fichier, ecarts) {
  for (const { ligne, message } of ecarts) erreurs.push(`${rel(fichier)}:${ligne} ${message}`);
}

// Fichiers d'ADR d'un dossier : registre actif ou ADR historiques.
const NOM_ADR = /^(?:[A-Z]+-)?\d{4}-.+\.md$/;
const fichiersAdr = (dossier) => (existsSync(dossier)
  ? readdirSync(dossier).filter((nom) => NOM_ADR.test(nom)).map((nom) => join(dossier, nom)) : []);
const entreesDeFichiersAdr = (dossier) => fichiersAdr(dossier)
  .map((fichier) => [identifiantDeFichierAdr(rel(fichier)), statutDeFichierAdr(readFileSync(fichier, 'utf8'))]);

// Les baselines et les ADR historiques sont des documents datés ; les documents d'un changement actif disent l'état des autres
// changements à leur rédaction.
const estBaseline = (fichier) => /^docs\/project\/history\/(?:baseline-|adr\/\d)/.test(rel(fichier));
const estDocumentDeChangement = (fichier) => rel(fichier).startsWith('openspec/changes/');

// RI-7 et RI-8 : statuts d'ADR recopiés et décisions acceptées.
function verifierStatutsCites(fichiers) {
  if (!sourcesPresentes([DOSSIER_ADR])) return;
  const statuts = new Map();
  for (const fichier of [DOSSIER_ADR, DOSSIER_ADR_HISTORIQUES].flatMap(fichiersAdr)) {
    const texte = readFileSync(fichier, 'utf8');
    statuts.set(identifiantDeFichierAdr(rel(fichier)), statutDeFichierAdr(texte));
    signalerLignes(fichier, ecartsDecisionProposee(texte));
  }
  for (const fichier of fichiers.filter((candidat) => !estBaseline(candidat))) {
    signalerLignes(fichier, ecartsStatutsAdrCites(readFileSync(fichier, 'utf8'), statuts));
  }
}

// Changements actifs et archivés, avec les capacités dont chacun porte un delta de spec.
function changementsDuDepot(dossier) {
  const decrire = (parent) => sousDossiers(parent).filter((nom) => nom !== 'archive')
    .map((nom) => ({ nom, capacites: sousDossiers(join(parent, nom, 'specs')) }));
  return { actifs: decrire(dossier), archives: decrire(join(dossier, 'archive')) };
}

// RI-9 et RI-10 : statuts de changements recopiés et en-têtes des fiches de capacité.
function verifierChangementsCites(fichiers) {
  const dossier = join(RACINE, 'openspec', 'changes');
  const specs = join(RACINE, 'openspec', 'specs');
  if (!sourcesPresentes([dossier, specs])) return;
  const { actifs, archives } = changementsDuDepot(dossier);
  const depot = {
    actifs: actifs.map((changement) => changement.nom),
    archives: changementsSansDate(archives.map((changement) => changement.nom)),
  };
  for (const fichier of fichiers.filter((candidat) => !estBaseline(candidat) && !estDocumentDeChangement(candidat))) {
    signalerLignes(fichier, ecartsChangementsCites(readFileSync(fichier, 'utf8'), depot));
  }
  for (const capacite of sousDossiers(specs)) {
    const fiche = join(RACINE, 'docs', 'specifications', `${capacite}.md`);
    if (!sourcesPresentes([fiche])) continue;
    const touchants = [...actifs, ...archives].filter((changement) => changement.capacites.includes(capacite));
    const noms = [...new Set(changementsSansDate(touchants.map((changement) => changement.nom)))];
    signalerEcarts(fiche, ecartsEnteteFiche(readFileSync(fiche, 'utf8'), noms));
  }
}

// RI-1 : statut de chaque ADR actif dans son fichier, l'index et arc42 §9.1 ; de chaque ADR historique dans son fichier
// et l'index de l'historique.
function verifierStatutsAdr() {
  const index = join(DOSSIER_ADR, 'README.md');
  const indexHistorique = join(DOSSIER_ADR_HISTORIQUES, 'README.md');
  const decisions = join(ARC42, '09-decisions.md');
  if (!sourcesPresentes([DOSSIER_ADR, index, indexHistorique, decisions])) return;
  signalerEcarts(indexHistorique, ecartsStatutsAdr({
    fichiers: entreesDeFichiersAdr(DOSSIER_ADR_HISTORIQUES),
    index: statutsDeIndex(readFileSync(indexHistorique, 'utf8')),
  }));
  signalerEcarts(decisions, ecartsStatutsAdr({
    fichiers: entreesDeFichiersAdr(DOSSIER_ADR),
    index: statutsDeIndex(readFileSync(index, 'utf8')),
    section: statutsDeSection91(sectionDe(readFileSync(decisions, 'utf8'), '## 9.1 Index', 2)),
  }));
}

// RI-2 et RI-3 : migrations (arc42 §8.7) et tâches planifiées (arc42 §8.5).
function verifierInventairesServeur() {
  const concepts = join(ARC42, '08-concepts-transverses.md');
  if (!sourcesPresentes([concepts, DOSSIER_MIGRATIONS, SOURCES_SERVEUR])) return;
  const texte = readFileSync(concepts, 'utf8');
  signalerEcarts(concepts, ecartsMigrations(sectionDe(texte, '## 8.7 Persistance', 2), readdirSync(DOSSIER_MIGRATIONS)));
  const identites = fichiersJava(SOURCES_SERVEUR).flatMap((fichier) => identitesPlanifiees(readFileSync(fichier, 'utf8')));
  signalerEcarts(concepts, ecartsTachesPlanifiees(sectionDe(texte, '## 8.5 Résilience', 2), [...new Set(identites)]));
}

// RI-15 : la ligne D-13 de l'inventaire des diagrammes va jusqu'à la dernière migration.
function verifierPlageMigrations() {
  const inventaire = join(RACINE, 'docs', 'architecture', 'diagrams', 'README.md');
  if (!sourcesPresentes([inventaire, DOSSIER_MIGRATIONS])) return;
  signalerEcarts(inventaire, ecartsPlageMigrations(readFileSync(inventaire, 'utf8'), readdirSync(DOSSIER_MIGRATIONS)));
}

// RI-16 : skills cités par CLAUDE.md, les règles, commandes, agents et skills du dépôt (mémoire des agents et worktrees exclus).
function verifierSkillsCites() {
  const configuration = join(RACINE, '.claude');
  const lisezmoi = join(configuration, 'README.md');
  const reglages = join(configuration, 'settings.json');
  const consignes = join(RACINE, 'CLAUDE.md');
  const dossiers = ['agents', 'commands', 'rules', 'skills'].map((nom) => join(configuration, nom));
  if (!sourcesPresentes([lisezmoi, reglages, consignes, ...dossiers])) return;
  const skills = join(configuration, 'skills');
  const connus = {
    locaux: sousDossiers(skills).filter((nom) => existsSync(join(skills, nom, 'SKILL.md'))),
    declares: skillsDuPoste(readFileSync(lisezmoi, 'utf8')),
    plugins: pluginsActives(readFileSync(reglages, 'utf8')),
  };
  for (const fichier of [consignes, lisezmoi, ...dossiers.flatMap((dossier) => listerMarkdown(dossier))]) {
    signalerLignes(fichier, ecartsSkillsCites(readFileSync(fichier, 'utf8'), connus));
  }
}

// RI-14 : les adresses sortantes configurées du serveur ont leur interface dans arc42 §3.5 et dans le tableau des
// frontières de D-12.
function verifierInterfacesSortantes() {
  const configuration = join(RACINE, 'argos-server', 'src', 'main', 'resources', 'application.properties');
  const contexte = join(ARC42, '03-contexte-perimetre.md');
  const frontieres = join(RACINE, 'docs', 'architecture', 'diagrams', 'd-12-frontieres-confiance.md');
  if (!sourcesPresentes([configuration, SOURCES_SERVEUR, contexte, frontieres])) return;
  const proprietes = new Set([
    ...proprietesAdresse(readFileSync(configuration, 'utf8')),
    ...fichiersJava(SOURCES_SERVEUR).flatMap((fichier) => proprietesAdresseInjectees(readFileSync(fichier, 'utf8'))),
  ]);
  signalerEcarts(contexte, ecartsInterfacesSortantes([...proprietes], [
    { libelle: 'arc42 §3.5', texte: sectionDe(readFileSync(contexte, 'utf8'), '### Interfaces sortantes', 3) },
    { libelle: rel(frontieres), texte: lignesDesFrontieres(readFileSync(frontieres, 'utf8')) },
  ]));
}

// RI-4 : le tag d'image PostgreSQL cité par le README racine et par `docs/` (audits datés exclus) est celui de compose.yaml.
function verifierTagsPostgres(fichiers) {
  const compose = join(RACINE, 'compose.yaml');
  if (!sourcesPresentes([compose])) return;
  const version = versionPostgresDeCompose(readFileSync(compose, 'utf8'));
  if (version === null) {
    erreurs.push(`${rel(compose)} image postgres:<version> introuvable`);
    return;
  }
  const durables = fichiers.filter((fichier) => fichier === join(RACINE, 'README.md')
    || relative(RACINE, fichier).startsWith(`docs${sep}`));
  for (const fichier of durables) {
    for (const { ligne, message } of ecartsTagsPostgres(readFileSync(fichier, 'utf8'), version)) {
      erreurs.push(`${rel(fichier)}:${ligne} ${message}`);
    }
  }
}

const sousDossiers = (dossier) => (existsSync(dossier)
  ? readdirSync(dossier, { withFileTypes: true }).filter((entree) => entree.isDirectory()).map((entree) => entree.name)
  : []);

// RI-5 et RI-6 : le registre des spécifications suit les changements actifs, archivés et les specs de référence.
function verifierRegistre() {
  const registre = join(RACINE, 'docs', 'specifications', 'README.md');
  const changements = join(RACINE, 'openspec', 'changes');
  if (!sourcesPresentes([registre, changements, join(RACINE, 'openspec', 'specs')])) return;
  const actifs = sousDossiers(changements).filter((nom) => nom !== 'archive')
    .map((nom) => ({ nom, capacites: sousDossiers(join(changements, nom, 'specs')) }));
  const depot = {
    actifs,
    archives: sousDossiers(join(changements, 'archive')),
    specs: sousDossiers(join(RACINE, 'openspec', 'specs')),
  };
  signalerEcarts(registre, ecartsRegistre(readFileSync(registre, 'utf8'), depot));
}

const DOSSIERS_VERROUILLES = ['argos-ui', 'argos-desktop', 'e2e'];
const FICHIERS_IMAGES = ['compose.yaml', 'e2e/compose.yaml', 'e2e/compose.image.yaml', 'Dockerfile',
  'deploiement/age/Dockerfile', 'deploiement/keycloak/Dockerfile'];

/** NOTICE des sous-projets (dossier de premier niveau qui en a un), triés. */
export function noticesSousProjets(racine) {
  return sousDossiers(racine).filter((nom) => !nom.startsWith('.'))
    .map((nom) => join(racine, nom, 'NOTICE'))
    .filter(existsSync)
    .sort();
}

const gardeLesVersionsDeSaDate = (fichier) => rel(fichier).startsWith('docs/architecture/adr/')
  || estBaseline(fichier) || estDocumentDeChangement(fichier);

// Versions employées, lues dans le pom, les verrous npm, les Dockerfile et les fichiers Compose ; null si une manque.
function sourcesDesVersions() {
  const pom = join(RACINE, 'argos-server', 'pom.xml');
  const verrous = DOSSIERS_VERROUILLES.map((dossier) => [dossier, join(RACINE, dossier, 'package-lock.json')]);
  const fichiersImages = FICHIERS_IMAGES.map((fichier) => join(RACINE, fichier));
  if (!sourcesPresentes([pom, ...verrous.map(([, chemin]) => chemin), ...fichiersImages])) return null;
  const lire = (fichier) => readFileSync(fichier, 'utf8');
  const parDossier = Object.fromEntries(verrous.map(([dossier, chemin]) => [dossier, versionsDuVerrou(lire(chemin))]));
  const compose = lire(join(RACINE, 'compose.yaml'));
  return {
    verrous: parDossier,
    composants: versionsEmployees({ pom: lire(pom), verrous: parDossier, compose }),
    images: imagesEmployees(fichiersImages.map(lire)),
  };
}

// RI-11 à RI-13 : versions de composants et d'images recopiées, entrées de version des NOTICE.
function verifierVersionsRecopiees(fichiers) {
  const sources = sourcesDesVersions();
  if (sources === null) return;
  for (const { nom, origine, employees } of sources.composants) {
    if (employees.length === 0) erreurs.push(`version de ${nom} introuvable dans ${origine}`);
  }
  const notices = noticesSousProjets(RACINE);
  for (const fichier of [...fichiers.filter((candidat) => !gardeLesVersionsDeSaDate(candidat)), ...notices]) {
    const texte = readFileSync(fichier, 'utf8');
    signalerLignes(fichier, [
      ...ecartsVersionsComposants(texte, sources.composants), ...ecartsTagsImages(texte, sources.images),
    ]);
  }
  for (const notice of notices) {
    const dossier = rel(dirname(notice));
    signalerLignes(notice, ecartsVersionsNotice(readFileSync(notice, 'utf8'), sources.verrous, dossier));
  }
}

function verifierIdentifiants(fichiers) {
  const prefixes = prefixesDeclares();
  if (prefixes.length === 0) return;
  const fichiersSpec = fichiers.filter((fichier) => /[\\/]specs[\\/].+[\\/]spec\.md$/.test(fichier));
  const definis = identifiantsDefinis(fichiersSpec);
  verifierCitations(fichiers, prefixes, definis);
  verifierPrefixesUtilises(prefixes, definis.exigences);
  verifierMatrices(definis.exigences);
}

// mmdc est un script .cmd sous Windows : l'appel passe par le shell, chemins cités.
function executerMmdc(args) {
  const commande = ['mmdc', ...args.map((arg) => `"${arg}"`)].join(' ');
  return spawnSync(commande, { shell: true, encoding: 'utf8' });
}

// Un lancement de mmdc par fichier Markdown : mmdc rend tous les blocs Mermaid d'une entrée .md dans le même
// navigateur. Si le fichier échoue, ses blocs sont rendus un à un pour nommer le bloc en cause.
function rendreFichier(dossierRendu, nom, blocs) {
  const entree = join(dossierRendu, `${nom}.md`);
  writeFileSync(entree, blocs.map((bloc) => `\`\`\`mermaid\n${bloc.source}\n\`\`\`\n`).join('\n'));
  if (executerMmdc(['-q', '-p', CONFIGURATION_PUPPETEER, '-i', entree, '-o', join(dossierRendu, `${nom}-rendu.md`)]).status === 0) {
    return;
  }
  blocs.forEach((bloc, rang) => {
    const source = join(dossierRendu, `${nom}-${rang}.mmd`);
    writeFileSync(source, bloc.source);
    const rendu = executerMmdc(['-q', '-p', CONFIGURATION_PUPPETEER, '-i', source, '-o', join(dossierRendu, `${nom}-${rang}.svg`)]);
    if (rendu.status !== 0) {
      erreurs.push(`${bloc.emplacement} rendu Mermaid en échec : ${(rendu.stderr || rendu.stdout).trim().split('\n')[0]}`);
    }
  });
}

function rendreMermaid() {
  if (executerMmdc(['--version']).status !== 0) {
    erreurs.push('rendu demandé, Mermaid CLI (mmdc) introuvable — installation : npm install -g @mermaid-js/mermaid-cli');
    return;
  }
  const parFichier = new Map();
  for (const bloc of blocsMermaid) {
    const fichier = bloc.emplacement.replace(/:\d+$/, '');
    parFichier.set(fichier, [...(parFichier.get(fichier) ?? []), bloc]);
  }
  const dossierRendu = mkdtempSync(join(tmpdir(), 'argos-mermaid-'));
  try {
    [...parFichier.values()].forEach((blocs, rang) => rendreFichier(dossierRendu, `f${rang}`, blocs));
  } finally {
    rmSync(dossierRendu, { recursive: true, force: true });
  }
}

// Changements archivés : blocs de code (type Mermaid, clôture, rendu) et « ; » de séquence, sans liens ni chemins cités.
function controlerArchives(dossier) {
  for (const fichier of listerMarkdown(dossier, [])) {
    const texte = readFileSync(fichier, 'utf8');
    verifierBlocs(fichier, texte);
    verifierSequences(fichier, texte);
  }
}

// Le rapport s'écrit sur la sortie standard : c'est la sortie attendue de cet outil en ligne de commande.
function afficherRapport(nombreFichiers) {
  const types = [...new Set(blocsMermaid.map((bloc) => bloc.type))].join(', ');
  const lignes = [
    `Fichiers Markdown contrôlés : ${nombreFichiers}`,
    `Blocs Mermaid : ${blocsMermaid.length} (${types})`,
    `Rendu Mermaid : ${AVEC_RENDU ? 'demandé' : 'non demandé (option --rendu)'}`,
    ...avertissements.map((message) => `AVERTISSEMENT ${message}`),
    ...erreurs.map((message) => `ERREUR ${message}`),
    erreurs.length === 0 ? 'Résultat : aucune erreur' : `Résultat : ${erreurs.length} erreur(s)`,
  ];
  process.stdout.write(`${lignes.join('\n')}\n`);
}

function controler() {
  const fichiers = [
    ...FICHIERS_RACINE.map((fichier) => join(RACINE, fichier)).filter(existsSync),
    ...readmeSousProjets(RACINE),
    ...DOSSIERS.flatMap((dossier) => listerMarkdown(join(RACINE, dossier))),
  ];
  const sourcesJava = sourcesJavaCitables();
  for (const fichier of fichiers) {
    const texte = readFileSync(fichier, 'utf8');
    verifierLiens(fichier, texte);
    verifierCheminsCites(fichier, texte);
    verifierAncresDeMethodes(fichier, texte, sourcesJava);
    verifierBlocs(fichier, texte);
    verifierSequences(fichier, texte);
  }
  controlerArchives(join(RACINE, ARCHIVES));
  verifierIdentifiants(fichiers);
  verifierTachesCitees();
  verifierStatutsAdr();
  verifierInventairesServeur();
  verifierPlageMigrations();
  verifierInterfacesSortantes();
  verifierSkillsCites();
  verifierTagsPostgres(fichiers);
  verifierRegistre();
  verifierStatutsCites(fichiers);
  verifierChangementsCites(fichiers);
  verifierVersionsRecopiees(fichiers);
  if (AVEC_RENDU) rendreMermaid();
  afficherRapport(fichiers.length);
  process.exit(erreurs.length === 0 ? 0 : 1);
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href) controler();
