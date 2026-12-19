'use strict';
// Client desktop ARGOS (ARCH-0061) : emballe l'IHM argos-ui sans y ajouter de logique métier.
// Apports propres au desktop : icône et compteur dans la zone de notification, notifications
// système des alertes, réglages du poste (changement notifier-sur-le-poste), annonce des nouvelles versions
// (mise-a-jour.js), adresses du serveur et de l'émetteur résolues pour le poste (reglages-emballes.js, NOT-07).
// Fermer la fenêtre la masque seulement, pour que les alertes continuent d'arriver ; quitter
// l'application arrête tout : aucun service ne tourne en arrière-plan (Q-1).

const path = require('node:path');
const { pathToFileURL } = require('node:url');
const systemeFichiers = require('node:fs');
const http = require('node:http');
const {
  app, BrowserWindow, Menu, Notification, Tray, dialog, ipcMain, nativeImage, nativeTheme, net, protocol, session, shell,
} = require('electron');
const { SCHEME, ORIGIN, contentSecurityPolicy, resolveUiFile, mimeType } = require('./ui-protocol');
const { libelleCompteur } = require('./notifications');
const preferences = require('./preferences');
const { creerPoste } = require('./poste');
const canaux = require('./canaux');
const { creerConnexion } = require('./connexion');
const { resoudreReglages } = require('./reglages-emballes');
const {
  optionsFenetre, sourceThemeNatif, couleurFond, gestionnaireNavigation, gestionnaireOuverture, gestionnairePermissions,
  verificationPermission,
  adresseExterneAutorisee, decrireAdresse, contenuLienRefuse, contenuEmetteurRefuse,
} = require('./fenetre');
const { creerMiseAJour } = require('./mise-a-jour');

const APP_ID = 'io.argos.desktop';
const DEV = process.argv.includes('--dev');
const DEV_URL = process.env.ARGOS_UI_DEV_URL || 'http://localhost:5173';
// Champ `argos` du package.json livré (`apiUrl`, `oidcUrl`), renseigné à l'emballage par
// `electron-builder -c.extraMetadata.argos.apiUrl=…` ; absent d'un installeur publié.
const EMBALLES = /** @type {{argos?: {apiUrl?: string, oidcUrl?: string}}} */ (require('../package.json')).argos;
const UI_DIR = app.isPackaged
  ? path.join(process.resourcesPath, 'ui')
  : path.join(__dirname, '..', '..', 'argos-ui', 'dist');
const ASSETS = path.join(__dirname, '..', 'assets');
// Argument ajouté au lancement automatique avec la session : la fenêtre reste alors masquée.
const ARG_DEMARRAGE = '--demarrage-session';
// Le démarrage avec la session n'est proposé que là où Electron sait le configurer.
const DEMARRAGE_DISPONIBLE = process.platform === 'win32' || process.platform === 'darwin';

/** @type {import('electron').BrowserWindow | null} */
let mainWindow = null;
/** @type {import('electron').Tray | null} */
let tray = null;
let quitting = false;
// État de l'instance, posé par demarrerInstance() une fois le verrou d'instance unique obtenu.
/** @type {string} */
let fichierReglages;
/** @type {import('./preferences').ReglagesPoste} */
let reglages;
/** @type {string} */
let API_URL;
/** @type {string} */
let OIDC_URL;
/** @type {ReturnType<typeof creerPoste>} */
let poste;
/** @type {ReturnType<typeof creerConnexion>} */
let connexion;
/** @type {ReturnType<typeof creerMiseAJour>} */
let miseAJour;

/**
 * Réglages du poste, avec les adresses de l'emballage recopiées pour survivre à une version publiée sans adresse
 * (NOT-07-S3).
 */
function lireReglagesPoste() {
  const lus = preferences.lire(systemeFichiers, fichierReglages);
  const avecAdresses = preferences.conserverAdresses(lus, EMBALLES);
  if (avecAdresses === undefined) return lus;
  try {
    preferences.ecrire(systemeFichiers, fichierReglages, avecAdresses);
  } catch (error) {
    console.error('Adresses de l’emballage non conservées :', messageErreur(error));
  }
  return avecAdresses;
}

function afficherFenetrePrincipale() {
  canaux.afficherFenetre(mainWindow);
}

function enregistrerProtocoleIhm() {
  const csp = contentSecurityPolicy(API_URL, OIDC_URL);
  protocol.handle(SCHEME, async (request) => {
    const file = resolveUiFile(request.url, UI_DIR);
    if (!file || !systemeFichiers.existsSync(file)) {
      return new Response('Introuvable', { status: 404 });
    }
    const response = await net.fetch(pathToFileURL(file).toString());
    return new Response(response.body, {
      status: 200,
      headers: { 'Content-Type': mimeType(file), 'Content-Security-Policy': csp },
    });
  });
}

/**
 * Notification du système portant l'icône d'ARGOS ; l'appelant branche le clic et l'affiche.
 * @param {{title: string, body: string}} contenu
 */
function creerNotificationSysteme({ title, body }) {
  return new Notification({ title, body, icon: path.join(ASSETS, 'icon.png') });
}

/**
 * Affiche une notification du système dont le clic appelle `surClic` ; rien quand le système ne les prend pas en charge.
 * @param {{title: string, body: string}} contenu
 * @param {() => void} surClic
 * @returns {boolean} vrai si la notification est affichée
 */
function afficherNotificationSysteme({ title, body }, surClic) {
  if (!Notification.isSupported()) return false;
  const notification = creerNotificationSysteme({ title, body });
  notification.on('click', surClic);
  notification.show();
  return true;
}

/**
 * Message d'une erreur, quelle que soit sa forme.
 * @param {unknown} erreur
 */
function messageErreur(erreur) {
  return erreur instanceof Error ? erreur.message : String(erreur);
}

/** Vrai tant qu'une boîte de refus est à l'écran : un refus de plus s'écrit au journal sans en empiler une autre. */
let boiteRefusOuverte = false;

/**
 * Signale un refus à l'utilisateur par une boîte de message sans fenêtre parente (ni modale, ni liée à une fenêtre
 * masquée ou détruite), une seule à la fois (NOT-10-S7), et l'écrit au journal sans la requête complète : schéma et
 * hôte seulement.
 * @param {string} url adresse refusée
 * @param {import('./fenetre').ContenuRefus} contenu texte affiché
 */
async function signalerRefus(url, { message, detail }) {
  console.error(`Adresse non ouverte (${decrireAdresse(url)}).`);
  if (boiteRefusOuverte) return;
  boiteRefusOuverte = true;
  /** @type {import('electron').MessageBoxOptions} */
  const options = { type: 'warning', title: 'ARGOS', message, detail, buttons: ['OK'], defaultId: 0, cancelId: 0 };
  try {
    await dialog.showMessageBox(options);
  } catch (error) {
    console.error('Message de refus non affiché :', messageErreur(error));
  } finally {
    boiteRefusOuverte = false;
  }
}

/** Refus d'un lien de la page ; `signalerRefus` ne rejette jamais, son résultat est donc ignoré. @param {string} url */
function refuserLien(url) {
  void signalerRefus(url, contenuLienRefuse());
}

/**
 * Ouvre une adresse dans le navigateur du système si `adresseExterneAutorisee` l'admet ; sinon la refuse et le signale.
 * Seul appelant de `shell.openExternal`.
 * @param {string} url
 * @param {(url: string) => void} refuser signalement du refus
 * @returns {Promise<boolean>} vrai si l'adresse est ouverte
 */
async function ouvrirSiAutorisee(url, refuser) {
  if (!adresseExterneAutorisee(url)) {
    refuser(url);
    return false;
  }
  await shell.openExternal(url);
  return true;
}

/**
 * Ouvre un lien web dans le navigateur du système (NOT-10).
 * @param {string} url
 */
async function ouvrirExterne(url) {
  try {
    await ouvrirSiAutorisee(url, refuserLien);
  } catch (error) {
    console.error('Adresse non ouverte :', messageErreur(error));
  }
}

/**
 * Ouvre la page d'autorisation de l'émetteur (NOT-10-S6) ; un refus est une erreur, que la connexion traite comme
 * un échec : aucune session n'est ouverte.
 * @param {string} url
 */
async function ouvrirAutorisation(url) {
  const ouverte = await ouvrirSiAutorisee(url, (adresse) => signalerRefus(adresse, contenuEmetteurRefuse(adresse)));
  if (!ouverte) throw new Error('Adresse d’autorisation non autorisée');
}

function creerFenetre() {
  // Dernier thème connu du compte (AFF-12) : la page s'ouvre dans ce thème, fond compris, avant de lire la préférence.
  nativeTheme.themeSource = sourceThemeNatif(reglages.theme);
  const fenetre = new BrowserWindow(optionsFenetre({
    preload: path.join(__dirname, 'preload.js'),
    icone: path.join(ASSETS, 'icon.png'),
    adresses: { apiUrl: API_URL, oidcUrl: OIDC_URL },
    fond: couleurFond(reglages.theme, nativeTheme.shouldUseDarkColors),
  }));
  mainWindow = fenetre;

  fenetre.once('ready-to-show', () => {
    if (!lanceAvecLaSession()) fenetre.show();
  });

  // Les liens externes s'ouvrent dans le navigateur du système, jamais dans l'application.
  fenetre.webContents.setWindowOpenHandler(gestionnaireOuverture(ouvrirExterne, refuserLien));
  // Une redirection serveur ne passe pas par will-navigate : elle suit la même règle que la navigation.
  const gardeNavigation = gestionnaireNavigation({
    dev: DEV, devUrl: DEV_URL, origine: ORIGIN, ouvrirExterne, refuserExterne: refuserLien,
  });
  fenetre.webContents.on('will-navigate', gardeNavigation);
  fenetre.webContents.on('will-redirect', gardeNavigation);

  fenetre.on('close', (event) => {
    if (!quitting) {
      event.preventDefault();
      fenetre.hide();
    }
  });

  fenetre.loadURL(DEV ? DEV_URL : `${ORIGIN}/index.html`);
}

function lanceAvecLaSession() {
  if (process.argv.includes(ARG_DEMARRAGE)) return true;
  return process.platform === 'darwin' && app.getLoginItemSettings().wasOpenedAtLogin === true;
}

function appliquerDemarrage() {
  if (!DEMARRAGE_DISPONIBLE) return;
  app.setLoginItemSettings({ openAtLogin: reglages.demarrageSession, args: [ARG_DEMARRAGE] });
}

/** @param {import('./preferences').ReglagesPoste} nouveaux */
function enregistrerReglages(nouveaux) {
  reglages = nouveaux;
  try {
    preferences.ecrire(systemeFichiers, fichierReglages, reglages);
  } catch (error) {
    console.error('Réglages du poste non enregistrés :', messageErreur(error));
  }
  appliquerDemarrage();
  construireMenu();
  if (mainWindow) mainWindow.webContents.send(canaux.CANAUX.REGLAGES_CHANGES, vueReglages());
}

/**
 * Thème du compte transmis par l'IHM (AFF-12) : appliqué au thème natif et au fond de la fenêtre, puis gardé pour la
 * prochaine ouverture. Faux si la valeur n'est pas un thème admis.
 * @param {unknown} theme
 * @returns {boolean}
 */
function changerTheme(theme) {
  if (!preferences.themeValide(theme)) return false;
  nativeTheme.themeSource = sourceThemeNatif(theme);
  if (mainWindow) mainWindow.setBackgroundColor(couleurFond(theme, nativeTheme.shouldUseDarkColors));
  const nouveaux = preferences.avecTheme(reglages, theme);
  if (nouveaux === undefined) return true;
  reglages = nouveaux;
  try {
    preferences.ecrire(systemeFichiers, fichierReglages, reglages);
  } catch (error) {
    console.error('Thème du poste non enregistré :', messageErreur(error));
  }
  return true;
}

/** Réglages présentés à l'IHM : les deux réglages modifiables, sans les adresses conservées, et la version installée. */
function vueReglages() {
  return {
    notificationsPoste: reglages.notificationsPoste,
    demarrageSession: reglages.demarrageSession,
    demarrageSessionDisponible: DEMARRAGE_DISPONIBLE,
    version: app.getVersion(),
  };
}

/** @param {string} id */
function ouvrirAlerte(id) {
  canaux.ouvrirAlerte(mainWindow, id);
}

function construireMenu() {
  if (!tray) return;
  tray.setContextMenu(Menu.buildFromTemplate([
    { label: 'Ouvrir ARGOS', click: afficherFenetrePrincipale },
    { label: libelleCompteur(poste.compteur()), enabled: false },
    { type: 'separator' },
    {
      label: 'Notifications du poste',
      type: 'checkbox',
      checked: reglages.notificationsPoste,
      click: (item) => poste.changerReglages({ notificationsPoste: item.checked }),
    },
    {
      label: 'Démarrer avec la session',
      type: 'checkbox',
      checked: reglages.demarrageSession,
      enabled: DEMARRAGE_DISPONIBLE,
      click: (item) => poste.changerReglages({ demarrageSession: item.checked }),
    },
    { type: 'separator' },
    { label: 'Quitter ARGOS', click: () => { quitting = true; app.quit(); } },
  ]));
}

function creerZoneNotification() {
  tray = new Tray(nativeImage.createFromPath(path.join(ASSETS, 'tray.png')));
  tray.setToolTip(poste.infobulle());
  construireMenu();
  tray.on('click', afficherFenetrePrincipale);
}

/**
 * Initialise l'instance : réglages du poste, adresses, schéma de l'IHM, canaux IPC, connexion, fenêtre et zone de
 * notification. N'est appelée qu'avec le verrou d'instance unique : une seconde instance ne lit ni n'écrit les
 * réglages partagés et ne crée rien.
 */
function demarrerInstance() {
  lireConfiguration();
  creerServices();
  brancherApplication();
}

/** Réglages du poste, adresses résolues et schéma privilégié de l'IHM (à déclarer avant `ready`). */
function lireConfiguration() {
  fichierReglages = path.join(app.getPath('userData'), 'reglages-poste.json');
  reglages = lireReglagesPoste();

  // Adresses du serveur ARGOS et de l'émetteur OIDC (royaume Keycloak) : variable du poste, puis emballage, puis
  // réglage conservé, puis défaut (src/reglages-emballes.js, testé). Une seule résolution sert la politique de sécurité
  // du contenu, l'IHM (pont preload, window.argosDesktop.serveur) et la connexion : l'émetteur reste la seule
  // destination acceptée pour l'autorisation ouverte dans le navigateur du système (ACC-10). L'IHM lit ensuite
  // l'émetteur dans la réponse publique du serveur (ACC-11), qui doit coïncider avec celui-ci.
  const adresses = resoudreReglages(process.env, EMBALLES, reglages);
  API_URL = adresses.apiUrl;
  OIDC_URL = adresses.oidcUrl;
  console.info(`Serveur ARGOS : ${API_URL} (${adresses.origines.apiUrl}) ; émetteur : ${OIDC_URL} (${adresses.origines.oidcUrl}).`);
  if (adresses.invalides.length > 0) console.error('Adresses ignorées, URL http(s) attendue :', adresses.invalides.join(', '));

  protocol.registerSchemesAsPrivileged([
    { scheme: SCHEME, privileges: { standard: true, secure: true, supportFetchAPI: true } },
  ]);
}

/** Poste (compteur, notifications, réglages), connexion OIDC, canaux IPC et annonce des nouvelles versions. */
function creerServices() {
  poste = creerPoste({
    notificationsSupportees: () => Notification.isSupported(),
    creerNotification: creerNotificationSysteme,
    reglages: () => reglages,
    enregistrerReglages,
    afficherCompteur: () => {
      if (tray) tray.setToolTip(poste.infobulle());
      construireMenu();
      app.setBadgeCount(poste.compteur()); // macOS et Linux (Unity) ; sans effet ailleurs
    },
    ouvrirAlerte,
    demarrageDisponible: DEMARRAGE_DISPONIBLE,
  });

  // Connexion OIDC : navigateur du système et redirection vers 127.0.0.1 (RFC 8252, ADR-0022 point 6).
  connexion = creerConnexion({
    http,
    ouvrirNavigateur: ouvrirAutorisation,
    emetteur: OIDC_URL,
    afficherFenetre: afficherFenetrePrincipale,
  });

  // Seule la fenêtre principale peut parler au processus principal (canaux.js).
  canaux.enregistrerCanaux(ipcMain, {
    connexion,
    fenetre: () => mainWindow,
    poste,
    notifier: (contenu) => afficherNotificationSysteme(contenu, afficherFenetrePrincipale),
    vueReglages,
    changerTheme,
  });

  miseAJour = creerAnnonceVersions();
}

/**
 * Nouvelle version cherchée sur GitHub Releases (electron-updater, chargé seulement dans une application empaquetée)
 * et annoncée, jamais téléchargée ni installée (NOT-08).
 */
function creerAnnonceVersions() {
  return creerMiseAJour({
    estEmpaquete: app.isPackaged,
    plateforme: process.platform,
    env: process.env,
    chargerMiseAJour: () => require('electron-updater').autoUpdater,
    notifier: afficherNotificationSysteme,
    ouvrirExterne,
    journal: {
      consignerErreur: (...valeurs) => console.error(...valeurs),
      consignerInformation: (...valeurs) => console.info(...valeurs),
    },
  });
}

/** Événements de l'application, puis fenêtre et zone de notification une fois Electron prêt. */
function brancherApplication() {
  app.on('second-instance', afficherFenetrePrincipale);
  app.on('before-quit', () => { quitting = true; connexion.fermer(); });
  // La fenêtre se masque au lieu de se fermer : l'application reste dans la zone de notification.
  app.on('window-all-closed', () => {});

  app.whenReady().then(() => {
    app.setAppUserModelId(APP_ID); // nécessaire aux notifications sous Windows
    if (!DEMARRAGE_DISPONIBLE) reglages = { ...reglages, demarrageSession: false };
    appliquerDemarrage(); // désactivé par défaut (Q-2)
    // Seules les notifications sont accordées à la page, aux demandes comme aux vérifications (fenetre.js).
    session.defaultSession.setPermissionRequestHandler(gestionnairePermissions);
    session.defaultSession.setPermissionCheckHandler(verificationPermission);
    if (!DEV) enregistrerProtocoleIhm();
    creerFenetre();
    creerZoneNotification();
    app.on('activate', afficherFenetrePrincipale);
    miseAJour.demarrer();
  });
}

// Une seule instance : un second lancement quitte sans rien initialiser et remet la fenêtre existante au premier plan
// (événement second-instance de la première).
if (app.requestSingleInstanceLock()) {
  demarrerInstance();
} else {
  app.quit();
}
