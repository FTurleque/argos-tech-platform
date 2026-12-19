'use strict';
// Configuration de sécurité de la fenêtre principale du client desktop (ARCH-0061) : options de
// BrowserWindow, permissions accordées à la page, navigation et ouverture de liens.
// Module sans dépendance à Electron pour pouvoir être testé avec « node --test ».

// Taille de la fenêtre principale, en pixels : à l'ouverture, puis minimale pour garder l'IHM lisible.
const FENETRE_LARGEUR = 1200;
const FENETRE_HAUTEUR = 820;
const FENETRE_LARGEUR_MIN = 820;
const FENETRE_HAUTEUR_MIN = 560;
const TITRE_FENETRE = 'ARGOS';
// Seule permission que la page peut obtenir, en demande comme en vérification : les notifications système des alertes.
const PERMISSIONS_ACCEPTEES = new Set(['notifications']);
const SCHEMA_SECURISE = 'https:';
const SCHEMA_CLAIR = 'http:';
// Hôtes de l'interface de bouclage, lus dans `URL.hostname` (l'adresse IPv6 garde ses crochets) : seuls admis en `http`.
const HOTES_BOUCLAGE = new Set(['localhost', '127.0.0.1', '[::1]']);
const ACTION_REFUS = 'deny';
// Arguments ajoutés au processus de la page, lus par le preload sandboxé (process.argv) pour exposer à l'IHM, de façon
// synchrone, les adresses résolues par le processus principal (NOT-07, design.md D1). Le preload ne pouvant charger
// aucun module, il écrit ces préfixes lui-même : test/preload.test.js vérifie qu'ils restent identiques.
const ARGUMENT_API_URL = '--argos-api-url=';
const ARGUMENT_OIDC_URL = '--argos-oidc-url=';
// Fond de la fenêtre avant le premier rendu de l'IHM, celui du cadre dans chaque thème (variable `--bg` de
// argos-ui/src/assets/theme.css, comparée par test/fenetre.test.js) : aucun éclair de couleur à l'ouverture (AFF-12).
const FONDS_THEMES = Object.freeze({ clair: '#f4f6f9', sombre: '#11161d' });
/** Source du thème natif d'Electron (`nativeTheme.themeSource`) pour chaque thème du compte. */
const SOURCES_THEME_NATIF = Object.freeze({ SYSTEME: 'system', CLAIR: 'light', SOMBRE: 'dark' });

/**
 * Arguments de la page portant les adresses du serveur et de l'émetteur.
 * @param {{apiUrl: string, oidcUrl: string}} adresses
 * @returns {string[]}
 */
function argumentsAdresses({ apiUrl, oidcUrl }) {
  return [`${ARGUMENT_API_URL}${apiUrl}`, `${ARGUMENT_OIDC_URL}${oidcUrl}`];
}

/**
 * Source du thème natif pour le dernier thème connu du compte ; sans thème connu, celle du système. Elle règle aussi
 * `prefers-color-scheme` dans la page, que l'IHM suit avant de lire la préférence du compte.
 * @param {import('./preferences').ThemeCompte | undefined} theme
 * @returns {'system' | 'light' | 'dark'}
 */
function sourceThemeNatif(theme) {
  return SOURCES_THEME_NATIF[theme ?? 'SYSTEME'];
}

/**
 * Couleur de fond de la fenêtre pour le dernier thème connu ; « Système » prend celui du système.
 * @param {import('./preferences').ThemeCompte | undefined} theme
 * @param {boolean} systemeSombre le système est réglé en sombre
 * @returns {string}
 */
function couleurFond(theme, systemeSombre) {
  const sombre = theme === 'SOMBRE' || ((theme ?? 'SYSTEME') === 'SYSTEME' && systemeSombre);
  return sombre ? FONDS_THEMES.sombre : FONDS_THEMES.clair;
}

/**
 * Options de la fenêtre principale : page isolée du processus principal (pas de Node, bac à sable,
 * contexte isolé), seul le preload fait le pont, qui reçoit les adresses du serveur et de l'émetteur.
 * @param {{preload: string, icone: string, adresses: {apiUrl: string, oidcUrl: string}, fond?: string}} reglages chemin
 *   du preload, de l'icône, adresses résolues par le processus principal et fond du dernier thème connu (clair à défaut)
 */
function optionsFenetre({ preload, icone, adresses, fond = FONDS_THEMES.clair }) {
  return {
    backgroundColor: fond,
    width: FENETRE_LARGEUR,
    height: FENETRE_HAUTEUR,
    minWidth: FENETRE_LARGEUR_MIN,
    minHeight: FENETRE_HAUTEUR_MIN,
    title: TITRE_FENETRE,
    icon: icone,
    show: false,
    autoHideMenuBar: true,
    webPreferences: {
      preload,
      additionalArguments: argumentsAdresses(adresses),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      // La lecture périodique des alertes tourne dans la page, même fenêtre masquée : sans cela,
      // Chromium espace les minuteries d'une page cachée et le délai de 30 s n'est plus tenu.
      backgroundThrottling: false,
    },
  };
}

/**
 * Vrai si la permission demandée par la page est accordée.
 * @param {string} permission
 */
function permissionAccordee(permission) {
  return PERMISSIONS_ACCEPTEES.has(permission);
}

/**
 * Vrai si `url` peut être remise au navigateur du système (NOT-10) : adresse `https`, ou `http` sans identifiants
 * dont l'hôte est exactement `localhost`, `127.0.0.1` ou `[::1]`. Seul point de décision de `shell.openExternal` (liens de la page,
 * autorisation de l'émetteur, annonce de version).
 * @param {unknown} url
 */
function adresseExterneAutorisee(url) {
  if (typeof url !== 'string') return false;
  const adresse = adresseAnalysee(url);
  if (adresse === undefined) return false;
  if (adresse.protocol === SCHEMA_SECURISE) return true;
  const sansIdentifiants = adresse.username === '' && adresse.password === '';
  return adresse.protocol === SCHEMA_CLAIR && HOTES_BOUCLAGE.has(adresse.hostname) && sansIdentifiants;
}

/** Précision ajoutée à chaque message de refus : la seule exception à `https`. */
const PRECISION_BOUCLAGE = 'http n’est admis que pour localhost, 127.0.0.1 et [::1], sans identifiants.';

/** Contenu d'une boîte de message de refus : phrase courte et précision. @typedef {{message: string, detail: string}} ContenuRefus */

/**
 * Contenu affiché quand un lien de la page n'est pas ouvert (NOT-10-S7).
 * @returns {ContenuRefus}
 */
function contenuLienRefuse() {
  return { message: 'Lien non ouvert : seules les adresses https sont autorisées.', detail: PRECISION_BOUCLAGE };
}

/** Valeur de `URL.origin` d'une adresse sans origine (schémas non standard, `file:`, `data:`). */
const ORIGINE_OPAQUE = 'null';

/**
 * Adresse analysée, ou `undefined` si elle ne s'analyse pas : seule analyse d'URL de ce module (filtre d'ouverture,
 * descriptions et comparaisons d'origine).
 * @param {unknown} url
 * @returns {URL | undefined}
 */
function adresseAnalysee(url) {
  try {
    return new URL(String(url));
  } catch {
    return undefined;
  }
}

/**
 * Émetteur tel qu'il est montré à la personne : son origine, sans chemin ni paramètres ; son seul schéma quand son
 * origine est opaque (`file:`, `data:`, `javascript:`) ; « illisible » quand l'adresse ne s'analyse pas.
 * @param {unknown} url adresse d'autorisation refusée
 * @returns {string}
 */
function emetteurAffiche(url) {
  const adresse = adresseAnalysee(url);
  if (adresse === undefined) return 'illisible';
  return adresse.origin === ORIGINE_OPAQUE ? `schéma ${adresse.protocol}` : adresse.origin;
}

/**
 * Contenu affiché quand la page d'autorisation de l'émetteur configuré n'est pas ouverte (NOT-10-S6).
 * @param {unknown} url adresse d'autorisation refusée
 * @returns {ContenuRefus}
 */
function contenuEmetteurRefuse(url) {
  return {
    message: 'Connexion impossible : l’adresse de l’émetteur d’identité n’est pas autorisée.',
    detail: `Émetteur : ${emetteurAffiche(url)}. Seules les adresses https sont autorisées ; ${PRECISION_BOUCLAGE}`,
  };
}

/** Longueur maximale d'un nom d'hôte DNS : l'hôte écrit au journal n'est pas plus long. */
const LONGUEUR_MAX_HOTE_JOURNAL = 253;

/**
 * Schéma et hôte d'une adresse, sans chemin, paramètres ni identifiants : seule description écrite au journal.
 * @param {unknown} url
 */
function decrireAdresse(url) {
  const adresse = adresseAnalysee(url);
  if (adresse === undefined) return 'adresse illisible';
  const hote = adresse.hostname.slice(0, LONGUEUR_MAX_HOTE_JOURNAL);
  return `schéma ${adresse.protocol}, hôte ${hote || 'vide'}`;
}

/**
 * Origine d'une adresse analysée (schéma, hôte et port, sans identifiants), ou `undefined` si l'adresse est illisible
 * ou d'origine opaque (`file:`, `data:`…) : deux origines opaques ne s'identifient jamais.
 * @param {string} url
 * @returns {string | undefined}
 */
function origineAnalysee(url) {
  const origine = adresseAnalysee(url)?.origin;
  return origine === ORIGINE_OPAQUE ? undefined : origine;
}

/**
 * Vrai si la fenêtre peut naviguer vers `url` : l'origine de l'IHM emballée, ou, en mode développement, l'origine
 * analysée du serveur de développement (une adresse illisible est refusée, un préfixe de texte ne suffit pas).
 * @param {string} url destination demandée
 * @param {{dev: boolean, devUrl: string, origine: string}} contexte mode et origines admises
 */
function navigationAutorisee(url, { dev, devUrl, origine }) {
  if (!dev) return url.startsWith(origine + '/');
  const origineDev = origineAnalysee(devUrl);
  return origineDev !== undefined && origineDev === origineAnalysee(url);
}

/**
 * Gestionnaire de `will-navigate` et de `will-redirect` : bloque toute navigation ou redirection serveur hors de l'IHM,
 * ouvre dans le navigateur du système les adresses autorisées (NOT-10) et signale les autres par `refuserExterne`.
 * @param {{
 *   dev: boolean, devUrl: string, origine: string,
 *   ouvrirExterne: (url: string) => unknown, refuserExterne: (url: string) => unknown,
 * }} contexte
 * @returns {(event: {preventDefault: () => void}, url: string) => void}
 */
function gestionnaireNavigation(contexte) {
  return (event, url) => {
    if (navigationAutorisee(url, contexte)) return;
    event.preventDefault();
    if (adresseExterneAutorisee(url)) contexte.ouvrirExterne(url);
    else contexte.refuserExterne(url);
  };
}

/**
 * Gestionnaire de `setWindowOpenHandler` : aucune fenêtre secondaire ; les adresses autorisées (NOT-10) s'ouvrent dans
 * le navigateur du système, les autres sont signalées par `refuserExterne`.
 * @param {(url: string) => unknown} ouvrirExterne
 * @param {(url: string) => unknown} refuserExterne
 * @returns {(details: {url: string}) => {action: 'deny'}}
 */
function gestionnaireOuverture(ouvrirExterne, refuserExterne) {
  return ({ url }) => {
    if (adresseExterneAutorisee(url)) ouvrirExterne(url);
    else refuserExterne(url);
    return { action: ACTION_REFUS };
  };
}

/**
 * Gestionnaire de `setPermissionRequestHandler` : seules les permissions acceptées sont accordées.
 * @param {unknown} _webContents
 * @param {string} permission
 * @param {(accordee: boolean) => void} callback
 */
function gestionnairePermissions(_webContents, permission, callback) {
  callback(permissionAccordee(permission));
}

/**
 * Gestionnaire de `setPermissionCheckHandler` : répond aux vérifications d'état des permissions (sans demande) par la
 * même règle que les demandes. Le contenu web, l'origine et les détails ne sont pas lus : le contenu web peut être nul.
 * @param {unknown} _webContents
 * @param {string} permission
 * @returns {boolean}
 */
function verificationPermission(_webContents, permission) {
  return permissionAccordee(permission);
}

module.exports = {
  FENETRE_LARGEUR,
  FENETRE_HAUTEUR,
  FENETRE_LARGEUR_MIN,
  FENETRE_HAUTEUR_MIN,
  TITRE_FENETRE,
  ARGUMENT_API_URL,
  ARGUMENT_OIDC_URL,
  FONDS_THEMES,
  argumentsAdresses,
  sourceThemeNatif,
  couleurFond,
  optionsFenetre,
  permissionAccordee,
  adresseExterneAutorisee,
  decrireAdresse,
  contenuLienRefuse,
  contenuEmetteurRefuse,
  navigationAutorisee,
  gestionnaireNavigation,
  gestionnaireOuverture,
  gestionnairePermissions,
  verificationPermission,
};
