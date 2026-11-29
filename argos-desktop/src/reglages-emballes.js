'use strict';
// Résolution des adresses du serveur et de l'émetteur OIDC du client desktop (AUD-DEP-21, AUD-DEP-29, NOT-07).
// Module sans dépendance à Electron pour pouvoir être testé avec « node --test ».
// Priorité, pour chaque adresse : variable d'environnement du poste, puis champ `argos` du package.json livré
// (renseigné à l'emballage par `electron-builder -c.extraMetadata.argos.apiUrl=…`), puis réglage conservé sur le
// poste (reglages-poste.json, recopié depuis l'emballage), puis valeur par défaut du poste de développement.
// Une adresse qui n'est pas une URL http(s) est ignorée et signalée ; la source suivante s'applique.

const API_URL_PAR_DEFAUT = 'http://localhost:8080';
const OIDC_URL_PAR_DEFAUT = 'http://localhost:8180/realms/argos';
const SCHEMAS_ACCEPTES = new Set(['http:', 'https:']);

/** Clés des adresses, communes au champ `argos` emballé et au réglage conservé. */
const CLES_ADRESSES = Object.freeze(['apiUrl', 'oidcUrl']);

/** Origine d'une adresse retenue, consignée au démarrage. */
const ORIGINES = Object.freeze({
  VARIABLE: 'variable du poste',
  EMBALLAGE: 'emballage',
  REGLAGE: 'réglage conservé',
  DEFAUT: 'défaut de développement',
});

/**
 * @typedef {{apiUrl?: unknown, oidcUrl?: unknown}} SourceAdresses adresses lues dans une source (valeurs non vérifiées)
 * @typedef {'apiUrl' | 'oidcUrl'} CleAdresse
 * @typedef {{
 *   apiUrl: string, oidcUrl: string,
 *   origines: {apiUrl: string, oidcUrl: string},
 *   invalides: string[],
 * }} AdressesResolues
 */

/**
 * Vrai pour une URL http(s) absolue bien formée.
 * @param {unknown} valeur
 * @returns {valeur is string}
 */
function adresseWebValide(valeur) {
  if (typeof valeur !== 'string' || valeur === '') return false;
  try {
    return SCHEMAS_ACCEPTES.has(new URL(valeur).protocol);
  } catch {
    return false;
  }
}

/**
 * Première adresse valide parmi les sources, dans l'ordre de priorité ; les valeurs invalides sont ajoutées à
 * `invalides` (origine et clé, jamais la valeur).
 * @param {Array<[string, unknown]>} candidats couples origine, valeur
 * @param {string} parDefaut
 * @param {string} cle
 * @param {string[]} invalides
 * @returns {{valeur: string, origine: string}}
 */
function premiereAdresse(candidats, parDefaut, cle, invalides) {
  for (const [origine, valeur] of candidats) {
    if (valeur === undefined || valeur === null || valeur === '') continue;
    if (adresseWebValide(valeur)) return { valeur, origine };
    invalides.push(`${cle} (${origine})`);
  }
  return { valeur: parDefaut, origine: ORIGINES.DEFAUT };
}

/**
 * @param {Record<string, string | undefined>} environnement variables d'environnement du processus
 * @param {SourceAdresses | undefined} emballes champ `argos` du package.json livré
 * @param {SourceAdresses | undefined} [conserves] adresses conservées dans les réglages du poste
 * @returns {AdressesResolues}
 */
function resoudreReglages(environnement, emballes, conserves) {
  const livres = emballes || {};
  const poste = conserves || {};
  /** @type {string[]} */
  const invalides = [];
  const api = premiereAdresse([
    [ORIGINES.VARIABLE, environnement.ARGOS_API_URL],
    [ORIGINES.EMBALLAGE, livres.apiUrl],
    [ORIGINES.REGLAGE, poste.apiUrl],
  ], API_URL_PAR_DEFAUT, 'apiUrl', invalides);
  const oidc = premiereAdresse([
    [ORIGINES.VARIABLE, environnement.ARGOS_OIDC_URL],
    [ORIGINES.EMBALLAGE, livres.oidcUrl],
    [ORIGINES.REGLAGE, poste.oidcUrl],
  ], OIDC_URL_PAR_DEFAUT, 'oidcUrl', invalides);
  return {
    apiUrl: api.valeur,
    oidcUrl: oidc.valeur,
    origines: { apiUrl: api.origine, oidcUrl: oidc.origine },
    invalides,
  };
}

/**
 * Adresses valides du champ `argos` emballé, à recopier dans les réglages du poste pour qu'une version publiée sans
 * adresse ne les fasse pas perdre (NOT-07-S3).
 * @param {SourceAdresses | undefined} emballes
 * @returns {Partial<Record<CleAdresse, string>>}
 */
function adressesEmballees(emballes) {
  /** @type {Partial<Record<CleAdresse, string>>} */
  const retenues = {};
  if (!emballes || typeof emballes !== 'object') return retenues;
  for (const cle of CLES_ADRESSES) {
    const valeur = emballes[/** @type {CleAdresse} */ (cle)];
    if (adresseWebValide(valeur)) retenues[/** @type {CleAdresse} */ (cle)] = valeur;
  }
  return retenues;
}

module.exports = {
  resoudreReglages,
  adresseWebValide,
  adressesEmballees,
  API_URL_PAR_DEFAUT,
  OIDC_URL_PAR_DEFAUT,
  CLES_ADRESSES,
  ORIGINES,
};
