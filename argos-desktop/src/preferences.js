'use strict';
// Réglages du poste (changement notifier-sur-le-poste : NOT-04, question Q-2).
// Module sans dépendance à Electron pour pouvoir être testé avec « node --test ».
//
// Les réglages concernent ce poste seulement et restent sur lui (dossier des données de
// l'application) ; ils ne modifient aucun autre canal d'alerte côté serveur (NOT-04).
// Ils conservent aussi les adresses du serveur et de l'émetteur recopiées depuis l'emballage (NOT-07-S3) :
// l'IHM ne peut pas les modifier, seules les clés booléennes passent par `fusionner`.
// Ils gardent enfin le dernier thème d'affichage du compte (AFF-12), reçu de l'IHM par `avecTheme`, pour ouvrir la
// fenêtre suivante dans ce thème avant la lecture de la préférence.

const path = require('node:path');
const { adresseWebValide, adressesEmballees, CLES_ADRESSES } = require('./reglages-emballes');

/**
 * @typedef {{
 *   notificationsPoste: boolean, demarrageSession: boolean, apiUrl?: string, oidcUrl?: string, theme?: ThemeCompte,
 * }} ReglagesPoste réglages du poste ; adresses présentes seulement quand un emballage les a fournies, thème
 *   seulement quand l'IHM l'a transmis
 * @typedef {'SYSTEME' | 'CLAIR' | 'SOMBRE'} ThemeCompte thème d'affichage du compte (AFF-12)
 * @typedef {'notificationsPoste' | 'demarrageSession'} CleBooleenne
 * @typedef {Pick<ReglagesPoste, 'notificationsPoste' | 'demarrageSession'>} ReglagesBooleens
 * @typedef {{readFileSync: (fichier: string, encodage: 'utf8') => string,
 *   writeFileSync: (fichier: string, contenu: string, encodage: 'utf8') => void,
 *   renameSync: (source: string, destination: string) => void,
 *   mkdirSync: (dossier: string, options: {recursive: true}) => unknown}} SystemeFichiers
 */

/** Valeurs par défaut : notifications du poste actives ; démarrage avec la session désactivé (Q-2). */
const DEFAUTS = /** @type {Readonly<ReglagesBooleens>} */ (Object.freeze({ notificationsPoste: true, demarrageSession: false }));
/** Thèmes d'affichage admis, ceux de la préférence du compte (AFF-12). */
const THEMES = /** @type {readonly ThemeCompte[]} */ (Object.freeze(['SYSTEME', 'CLAIR', 'SOMBRE']));

/**
 * Vrai pour un thème d'affichage admis.
 * @param {unknown} valeur
 * @returns {valeur is ThemeCompte}
 */
function themeValide(valeur) {
  return typeof valeur === 'string' && /** @type {readonly string[]} */ (THEMES).includes(valeur);
}

/** Clés booléennes, seules modifiables par l'IHM ou le menu. */
const CLES_BOOLEENNES = /** @type {CleBooleenne[]} */ (Object.keys(DEFAUTS));

/**
 * Réglages complets à partir d'un objet quelconque : seules comptent les clés booléennes connues et les adresses
 * http(s) valides ; une adresse invalide est retirée.
 * @param {unknown} valeur
 * @returns {ReglagesPoste}
 */
function normaliser(valeur) {
  const source = /** @type {Record<string, unknown>} */ (valeur && typeof valeur === 'object' ? valeur : {});
  /** @type {ReglagesPoste} */
  const resultat = { ...DEFAUTS };
  for (const cle of CLES_BOOLEENNES) {
    const lue = source[cle];
    if (typeof lue === 'boolean') resultat[cle] = lue;
  }
  for (const cle of CLES_ADRESSES) {
    const lue = source[cle];
    if (adresseWebValide(lue)) resultat[/** @type {'apiUrl' | 'oidcUrl'} */ (cle)] = lue;
  }
  if (themeValide(source.theme)) resultat.theme = source.theme;
  return resultat;
}

/**
 * Applique une modification demandée par l'IHM ou par le menu : seules les clés connues de type
 * booléen sont prises en compte. Renvoie undefined si la demande ne contient aucune clé valide.
 * @param {ReglagesPoste} actuels
 * @param {unknown} demande
 * @returns {ReglagesPoste | undefined}
 */
function fusionner(actuels, demande) {
  if (!demande || typeof demande !== 'object') return undefined;
  const source = /** @type {Record<string, unknown>} */ (demande);
  /** @type {Partial<ReglagesBooleens>} */
  const changements = {};
  for (const cle of CLES_BOOLEENNES) {
    const demandee = source[cle];
    if (typeof demandee === 'boolean') changements[cle] = demandee;
  }
  if (Object.keys(changements).length === 0) return undefined;
  return normaliser({ ...actuels, ...changements });
}

/**
 * Recopie dans les réglages les adresses valides du champ `argos` emballé (NOT-07-S3). Renvoie undefined quand
 * rien ne change : aucune adresse emballée, ou adresses déjà conservées.
 * @param {ReglagesPoste} actuels
 * @param {import('./reglages-emballes').SourceAdresses | undefined} emballes
 * @returns {ReglagesPoste | undefined}
 */
function conserverAdresses(actuels, emballes) {
  const retenues = adressesEmballees(emballes);
  const changees = Object.entries(retenues)
    .filter(([cle, valeur]) => actuels[/** @type {'apiUrl' | 'oidcUrl'} */ (cle)] !== valeur);
  if (changees.length === 0) return undefined;
  return normaliser({ ...actuels, ...retenues });
}

/**
 * Garde le thème transmis par l'IHM (AFF-12). Renvoie undefined si la valeur n'est pas un thème admis ou si le thème
 * gardé est déjà celui-là : rien n'est à réécrire.
 * @param {ReglagesPoste} actuels
 * @param {unknown} theme
 * @returns {ReglagesPoste | undefined}
 */
function avecTheme(actuels, theme) {
  if (!themeValide(theme) || actuels.theme === theme) return undefined;
  return normaliser({ ...actuels, theme });
}

/**
 * Lit les réglages ; fichier absent ou illisible : valeurs par défaut.
 * @param {Pick<SystemeFichiers, 'readFileSync'>} systemeFichiers
 * @param {string} fichier
 * @returns {ReglagesPoste}
 */
function lire(systemeFichiers, fichier) {
  try {
    return normaliser(JSON.parse(systemeFichiers.readFileSync(fichier, 'utf8')));
  } catch {
    return { ...DEFAUTS };
  }
}

/**
 * Écrit les réglages par un fichier temporaire renommé, pour ne jamais laisser un fichier tronqué.
 * @param {SystemeFichiers} systemeFichiers
 * @param {string} fichier
 * @param {ReglagesPoste} reglages
 */
function ecrire(systemeFichiers, fichier, reglages) {
  systemeFichiers.mkdirSync(path.dirname(fichier), { recursive: true });
  const temporaire = `${fichier}.tmp`;
  systemeFichiers.writeFileSync(temporaire, JSON.stringify(normaliser(reglages), null, 2), 'utf8');
  systemeFichiers.renameSync(temporaire, fichier);
}

module.exports = {
  DEFAUTS, THEMES, themeValide, normaliser, fusionner, conserverAdresses, avecTheme, lire, ecrire,
};
