// Contrôle des statuts recopiés dans la documentation, appelé par scripts/verifier-docs.mjs. Le statut d'un ADR se lit
// dans son fichier, celui d'un changement OpenSpec dans l'emplacement de son dossier ; toute recopie les suit :
//   RI-7  statut cité à côté d'un identifiant d'ADR (« ADR-0016 (Accepté) », « ADR-0008, Accepté », « ADR-0011 accepté »,
//         « ADR-0016 — accepté », « ADR-0016 est `Accepté` », « … sont acceptés »), ou placé dans une
//         cellule de tableau avant l'ADR (« | Proposé, non utilisé | ADR-0007 | », « Décision acceptée ») ;
//   RI-8  un ADR accepté n'écrit pas sa décision « Proposition » ;
//   RI-9  un changement cité « non archivé », « actif », « en cours » ou « archivé » ;
//   RI-10 l'en-tête d'une fiche de capacité cite chaque changement qui porte un delta de sa spec.
// Les fonctions sont pures (texte en entrée, écarts en sortie) ; la lecture des fichiers est dans scripts/verifier-docs.mjs.
// RI-7 lit la ligne sans son habillage Markdown (liens, accents graves, emphase) ; l'intitulé d'un lien « ADR-0016 — Titre »
// est réduit à l'identifiant quand il ne nomme aucun autre ADR. RI-8 lit « Proposition » et « [PROPOSITION] » en tête de
// ligne ou d'item de liste.
// Limites : seuls les statuts écrits juste après l'identifiant (parenthèse, virgule, espace, tiret, « est » ou « sont »)
// sont lus, et « ADR-0016 est proposé comme modèle » se lit comme un statut ; le statut d'un point d'ADR (« point 6
// [Proposé] », « (point 6, Proposé) ») n'est pas celui de l'ADR et n'est pas contrôlé.
// Dans un tableau, une ligne qui cite plusieurs ADR hors parenthèses n'est pas lue, la cellule de statut non plus quand elle
// suit celle de l'ADR. Une cellule qui commence par un statut est attribuée au seul ADR de la ligne, même si elle qualifie
// autre chose ; « [Proposé] », « Statut : Proposé », un ADR cité seulement entre parenthèses et un tableau indenté ne sont
// pas lus.

import { IDENTIFIANT_ADR as IDENTIFIANT_SEUL, sectionDe, statutDeFichierAdr } from './inventaires-docs.mjs';

// Identifiant d'ADR, points cités compris.
const IDENTIFIANT_ADR = String.raw`${IDENTIFIANT_SEUL}(?: points? \d+(?: (?:et|à) \d+)?)?`;
const LISTE_ADR = `${IDENTIFIANT_ADR}(?:(?:, | et )${IDENTIFIANT_ADR})*`;
const MOT_STATUT = String.raw`(?:proposée?|acceptée?|remplacée?|dépréciée?|rejetée?)s?(?![\p{L}])`;
const STATUT_CITE = new RegExp(String.raw`(${LISTE_ADR})(?:\s*\(|,?\s|\s+[—–-]\s+|\s+(?:est|sont)\s+)(${MOT_STATUT})`, 'giu');
const STATUT_DE_CELLULE = new RegExp(String.raw`^(?:décision\s+)?(${MOT_STATUT})`, 'iu');
// Lien Markdown, cible à parenthèses (titre entre guillemets) comprise.
const LIEN_MARKDOWN = /\[([^[\]]*)\]\((?:[^()]|\([^()]*\))*\)/g;
// Intitulé qui ne nomme aucun autre ADR, et cible d'un lien dont le libellé est coupé sur la ligne précédente.
const INTITULE_ADR = new RegExp(String.raw`(${IDENTIFIANT_SEUL})\s+[—–:-]\s(?!.*${IDENTIFIANT_SEUL}).*$`);
const CIBLE_ORPHELINE = /\]\([^()\s]*\)/g;
const STATUTS_PAR_DEBUT = [
  ['propos', 'Proposé'], ['accept', 'Accepté'], ['rempla', 'Remplacé'], ['dépréc', 'Déprécié'], ['rejet', 'Rejeté'],
];

function statutDuMot(mot) {
  return STATUTS_PAR_DEBUT.find(([debut]) => mot.toLowerCase().startsWith(debut))[1];
}

/** Applique `ecartsDeLigne` à chaque ligne : couples { ligne (à partir de 1), message }. */
function ecartsParLigne(texte, ecartsDeLigne) {
  return texte.split('\n').flatMap((ligne, rang) => ecartsDeLigne(ligne.trimEnd())
    .map((message) => ({ ligne: rang + 1, message })));
}

/** Ligne sans habillage Markdown : le libellé des liens, sans l'intitulé d'un ADR, ni accents graves ni emphase. */
function texteNu(ligne) {
  return ligne.replace(LIEN_MARKDOWN, (_lien, libelle) => libelle.replace(INTITULE_ADR, '$1'))
    .replace(CIBLE_ORPHELINE, '').replace(/[\x60*]/g, '');
}

/** Ligne de tableau dont une cellule de statut précède la cellule du seul ADR cité hors parenthèses : [, ADR, statut]. */
function citationsDeTableau(ligneNue) {
  if (!ligneNue.startsWith('|')) return [];
  const cellules = ligneNue.replace(/\([^()]*\)/g, '').split('|').map((cellule) => cellule.trim());
  const cites = new Set(cellules.join('|').match(new RegExp(IDENTIFIANT_SEUL, 'g')));
  if (cites.size !== 1) return [];
  const [identifiant] = cites;
  const avant = cellules.slice(0, cellules.findIndex((cellule) => cellule.includes(identifiant)));
  const statut = avant.map((cellule) => STATUT_DE_CELLULE.exec(cellule)?.[1]).find(Boolean);
  return statut ? [[ligneNue, identifiant, statut]] : [];
}

// Un statut au pluriel qualifie toute la liste qui le précède, au singulier le dernier ADR cité.
function ecartsDUneCitation([, liste, mot], statuts) {
  const identifiants = [...liste.matchAll(new RegExp(IDENTIFIANT_SEUL, 'g'))].map((trouve) => trouve[0]);
  const cites = mot.toLowerCase().endsWith('s') ? identifiants : identifiants.slice(-1);
  const statutCite = statutDuMot(mot);
  return cites.filter((identifiant) => statuts.has(identifiant) && statuts.get(identifiant) !== statutCite)
    .map((identifiant) => `${identifiant} cité « ${statutCite} », « ${statuts.get(identifiant)} » dans son fichier`);
}

/** RI-7 : statuts recopiés qui divergent ; `statuts` associe un identifiant (« SEC-0055 », « ADR-0042 ») au statut de son fichier. */
export function ecartsStatutsAdrCites(texte, statuts) {
  return ecartsParLigne(texte, (ligne) => {
    const nue = texteNu(ligne);
    const ecartsDe = (citations) => citations.flatMap((citation) => ecartsDUneCitation(citation, statuts));
    const accoles = ecartsDe([...nue.matchAll(STATUT_CITE)]);
    return [...accoles, ...ecartsDe(citationsDeTableau(nue)).filter((ecart) => !accoles.includes(ecart))];
  });
}

const DECISION_PROPOSEE = /^\s*(?:(?:[-*+]|\d+\.)\s+)?\*{0,2}(?:Proposition\b|\[PROPOSITION\b)/;

/** RI-8 : lignes « Proposition » de la section Décision d'un ADR accepté. */
export function ecartsDecisionProposee(texteAdr) {
  if (statutDeFichierAdr(texteAdr) !== 'Accepté') return [];
  const titre = texteAdr.includes('\n## Decision') ? '## Decision' : '## Décision';
  const avant = texteAdr.indexOf(`\n${titre}`);
  if (avant < 0) return [];
  const premiereLigne = texteAdr.slice(0, avant + 1).split('\n').length;
  return ecartsParLigne(sectionDe(texteAdr, titre, 2), (ligne) => (DECISION_PROPOSEE.test(ligne)
    ? ['ADR accepté dont la décision se dit « Proposition »'] : []))
    .map(({ ligne, message }) => ({ ligne: premiereLigne + ligne - 1, message }));
}

const DATE_ARCHIVE = /^\d{4}-\d{2}-\d{2}-/;

/** Noms des changements sans la date que porte leur dossier d'archive. */
export function changementsSansDate(noms) {
  return noms.map((nom) => nom.replace(DATE_ARCHIVE, ''));
}

const NOM_CITE = String.raw`\x60([a-z0-9-]+)\x60`;
const LIEN_FACULTATIF = String.raw`(?:\]\([^)]*\))?`;
// Un mot d’état ne vaut statut qu’en tête de parenthèse ou après « , » et « ; », et sans complément : « (traitement en cours) »
// ou « (20 000 impacts actifs) » ne disent rien du changement.
const enPositionDeStatut = (mots) => String.raw`\s*\([^()]*?(?<=\(|[,;] )(?:${mots})(?=\)|,| ;| sous le | le \d)[^()]*\)`;
const NON_ARCHIVE = 'non archivés?|actifs?|en cours';
// Trois écritures : le nom suivi de son statut (espace, virgule ou parenthèse), « changement actif `nom` ». Après une
// virgule, « actif » et « en cours » ne valent statut que s'ils terminent la proposition (« , en cours de lecture »).
const DIT_NON_ARCHIVE = new RegExp([
  String.raw`${NOM_CITE}${LIEN_FACULTATIF}(?:\s+non archivé|,\s+non archivé|,\s+(?:actifs?|en cours)(?=\s*(?:[.,;:)|]|$))|${
    enPositionDeStatut(NON_ARCHIVE)})`,
  String.raw`[Cc]hangements? (?:${NON_ARCHIVE}) \[?${NOM_CITE}`,
].join('|'), 'gu');
const DIT_ARCHIVE = new RegExp(
  `changement archivé ${NOM_CITE}|${NOM_CITE}${LIEN_FACULTATIF}${enPositionDeStatut('archivés?')}`, 'gu');
const LIGNE_EN_COURS = /^\| Changements? (?:en cours|actifs?|non archivés?)(?:, suite)? \|(?!\s*[Aa]ucun)/;

function ecartsChangementsDeLigne(ligne, { actifs, archives }) {
  const cites = (motif) => [...ligne.matchAll(motif)]
    .map((trouve) => trouve.slice(1).find(Boolean).replace(DATE_ARCHIVE, ''));
  const ditsNonArchives = LIGNE_EN_COURS.test(ligne) ? cites(new RegExp(NOM_CITE, 'g')) : cites(DIT_NON_ARCHIVE);
  return [
    ...ditsNonArchives.filter((nom) => archives.includes(nom) && !actifs.includes(nom))
      .map((nom) => `changement \`${nom}\` archivé, cité comme non archivé`),
    ...cites(DIT_ARCHIVE).filter((nom) => actifs.includes(nom))
      .map((nom) => `changement \`${nom}\` actif, cité comme archivé`),
  ];
}

/** RI-9 : `depot` donne les noms, sans date, des changements actifs (`actifs`) et archivés (`archives`). */
export function ecartsChangementsCites(texte, depot) {
  return ecartsParLigne(texte, (ligne) => ecartsChangementsDeLigne(ligne, depot));
}

/** RI-10 : changements (noms sans date) qui portent un delta de la capacité et que l'en-tête de sa fiche ne cite pas. */
export function ecartsEnteteFiche(texteFiche, changements) {
  const entete = texteFiche.split(/\n## /)[0].split('\n').filter((ligne) => ligne.startsWith('|')).join('\n')
    .replace(/\d{4}-\d{2}-\d{2}-/g, '');
  return changements.filter((nom) => !new RegExp(`(?<![a-z0-9-])${nom}(?![a-z0-9-])`).test(entete))
    .map((nom) => `changement \`${nom}\` (delta de cette capacité) absent de l’en-tête`);
}
