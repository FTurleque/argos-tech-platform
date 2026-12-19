'use strict';
// Processus principal (main.js, ARCH-0061, AUD-TST-10) : le fichier livré est chargé avec un
// Electron factice qui enregistre la configuration de sécurité posée au démarrage.
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const systemeExploitation = require('node:os');
const systemeFichiers = require('node:fs');
const { contentSecurityPolicy, SCHEME, ORIGIN } = require('../src/ui-protocol');
const { API_URL_PAR_DEFAUT, OIDC_URL_PAR_DEFAUT } = require('../src/reglages-emballes');
const { argumentsAdresses } = require('../src/fenetre');
const { chargerMain, VERSION_FACTICE } = require('./electron-principal-factice');

const EMBALLES = { apiUrl: 'https://argos.exemple.fr', oidcUrl: 'https://auth.exemple.fr/realms/argos' };
const ENVIRONNEMENT = { ARGOS_API_URL: 'http://nas:8080', ARGOS_OIDC_URL: 'http://nas:8180/realms/argos' };
const DEV_URL = 'http://localhost:5173';
const STATUT_OK = 200;
const STATUT_INTROUVABLE = 404;
const CONTENU_INDEX = '<!doctype html><title>ARGOS</title>';

/** Appelle le gestionnaire de permissions retenu et renvoie la réponse transmise au rappel. */
function repondre(journal, permission) {
  let reponse;
  journal.gestionnairePermissions({}, permission, (accordee) => { reponse = accordee; });
  return reponse;
}

/**
 * Simule une navigation de la fenêtre principale (`will-navigate`) ou une redirection serveur en cours de navigation
 * (`will-redirect`) ; renvoie vrai si elle a été empêchée.
 */
function naviguer(fenetre, url, evenement = 'will-navigate') {
  const ecouteur = fenetre.webContents.ecouteurs[evenement];
  assert.equal(typeof ecouteur, 'function', `aucun écouteur ${evenement} sur la fenêtre principale`);
  let empechee = false;
  ecouteur({ url, preventDefault: () => { empechee = true; } }, url);
  return empechee;
}

/** Simule une redirection serveur pendant une navigation de la fenêtre principale. */
function rediriger(fenetre, url) {
  return naviguer(fenetre, url, 'will-redirect');
}

/** Dossier de données de l'application, supprimé à la fin du test. */
function creerDossierUtilisateur(contexte) {
  const dossier = systemeFichiers.mkdtempSync(path.join(systemeExploitation.tmpdir(), 'argos-desktop-donnees-'));
  contexte.after(() => systemeFichiers.rmSync(dossier, { recursive: true, force: true }));
  return dossier;
}

/** CSP servie pour l'index par une application empaquetée chargée avec `options`. */
async function cspServie(contexte, options) {
  const journal = await chargerMain({
    ...options,
    empaquetee: true,
    dossierRessources: creerRessources(contexte),
    lireFichier: () => ({ body: CONTENU_INDEX }),
  });
  const reponse = await journal.protocoles.get(SCHEME)({ url: `${ORIGIN}/index.html` });
  return { journal, csp: reponse.headers.get('Content-Security-Policy') };
}

/** Dossier de ressources d'une application empaquetée contenant `ui/index.html`. */
function creerRessources(contexte) {
  const dossier = systemeFichiers.mkdtempSync(path.join(systemeExploitation.tmpdir(), 'argos-desktop-ressources-'));
  systemeFichiers.mkdirSync(path.join(dossier, 'ui'));
  systemeFichiers.writeFileSync(path.join(dossier, 'ui', 'index.html'), CONTENU_INDEX, 'utf8');
  contexte.after(() => systemeFichiers.rmSync(dossier, { recursive: true, force: true }));
  return dossier;
}

test('la fenêtre principale est créée avec les options de sécurité et charge l’IHM emballée', async () => {
  const journal = await chargerMain();
  assert.equal(journal.fenetres.length, 1);
  const [fenetre] = journal.fenetres;
  const { webPreferences } = fenetre.options;
  assert.equal(webPreferences.contextIsolation, true);
  assert.equal(webPreferences.nodeIntegration, false);
  assert.equal(webPreferences.sandbox, true);
  assert.equal(webPreferences.backgroundThrottling, false);
  assert.equal(webPreferences.preload, path.join(__dirname, '..', 'src', 'preload.js'));
  assert.equal(fenetre.options.show, false);
  assert.equal(fenetre.urlChargee, `${ORIGIN}/index.html`);
});

test('le schéma de l’IHM est déclaré privilégié et servi avec la CSP par défaut', async () => {
  const journal = await chargerMain();
  assert.deepEqual(journal.schemasPrivilegies.map((schema) => schema.scheme), [SCHEME]);
  assert.ok(journal.protocoles.has(SCHEME));
});

test('la CSP servie suit les réglages emballés du package.json', async (contexte) => {
  const dossierRessources = creerRessources(contexte);
  const journal = await chargerMain({
    emballes: EMBALLES,
    empaquetee: true,
    dossierRessources,
    lireFichier: () => ({ body: CONTENU_INDEX }),
  });
  const reponse = await journal.protocoles.get(SCHEME)({ url: `${ORIGIN}/index.html` });
  assert.equal(reponse.status, STATUT_OK);
  assert.equal(reponse.headers.get('Content-Security-Policy'), contentSecurityPolicy(EMBALLES.apiUrl, EMBALLES.oidcUrl));
  assert.match(reponse.headers.get('Content-Type'), /^text\/html/);
  assert.equal(await reponse.text(), CONTENU_INDEX);
});

test('la variable d’environnement l’emporte sur le réglage emballé dans la CSP', async (contexte) => {
  const dossierRessources = creerRessources(contexte);
  const journal = await chargerMain({
    environnement: ENVIRONNEMENT,
    emballes: EMBALLES,
    empaquetee: true,
    dossierRessources,
    lireFichier: () => ({ body: CONTENU_INDEX }),
  });
  const reponse = await journal.protocoles.get(SCHEME)({ url: `${ORIGIN}/index.html` });
  const attendue = contentSecurityPolicy(ENVIRONNEMENT.ARGOS_API_URL, ENVIRONNEMENT.ARGOS_OIDC_URL);
  assert.equal(reponse.headers.get('Content-Security-Policy'), attendue);
  assert.notEqual(attendue, contentSecurityPolicy(EMBALLES.apiUrl, EMBALLES.oidcUrl));
});

test('sans réglage, la CSP vise le serveur et l’émetteur par défaut ; un fichier absent répond 404', async (contexte) => {
  const dossierRessources = creerRessources(contexte);
  const journal = await chargerMain({ empaquetee: true, dossierRessources, lireFichier: () => ({ body: CONTENU_INDEX }) });
  const gestionnaire = journal.protocoles.get(SCHEME);
  const reponse = await gestionnaire({ url: `${ORIGIN}/index.html` });
  assert.equal(reponse.headers.get('Content-Security-Policy'), contentSecurityPolicy(API_URL_PAR_DEFAUT, OIDC_URL_PAR_DEFAUT));
  assert.equal((await gestionnaire({ url: `${ORIGIN}/absent.js` })).status, STATUT_INTROUVABLE);
  assert.equal((await gestionnaire({ url: `${ORIGIN}/../secret.txt` })).status, STATUT_INTROUVABLE);
});

test('le gestionnaire de permissions n’accorde que les notifications', async () => {
  const journal = await chargerMain();
  assert.equal(typeof journal.gestionnairePermissions, 'function');
  assert.equal(repondre(journal, 'notifications'), true);
  for (const permission of ['media', 'geolocation', 'clipboard-read', 'openExternal']) {
    assert.equal(repondre(journal, permission), false, permission);
  }
});

test('NOT-11-S1, S2 : la vérification de permission suit la règle des demandes, contenu web nul compris', async () => {
  const journal = await chargerMain();
  assert.equal(typeof journal.gestionnaireVerification, 'function');
  assert.equal(journal.gestionnaireVerification(null, 'notifications', 'app://argos', {}), true);
  for (const permission of ['media', 'geolocation', 'clipboard-read', 'openExternal']) {
    assert.equal(journal.gestionnaireVerification(null, permission, 'app://argos', {}), false, permission);
    assert.equal(journal.gestionnaireVerification(null, permission, 'app://argos', {}), repondre(journal, permission), permission);
  }
});

const MESSAGE_LIEN_REFUSE = 'Lien non ouvert : seules les adresses https sont autorisées.';

/** Laisse la boîte de message affichée se refermer (sa promesse résolue et son indicateur remis à zéro). */
function boiteFermee() {
  return new Promise((resoudre) => setImmediate(resoudre));
}

/** Journal des erreurs du processus principal pendant le test. */
function espionnerJournal(contexte) {
  return contexte.mock.method(console, 'error', () => {});
}

test('toute ouverture de fenêtre est refusée ; un lien https part dans le navigateur du système sans message', async (contexte) => {
  espionnerJournal(contexte);
  const journal = await chargerMain();
  const { gestionnaireOuverture } = journal.fenetres[0].webContents;
  assert.deepEqual(gestionnaireOuverture({ url: 'https://exemple.fr/doc' }), { action: 'deny' });
  assert.deepEqual(gestionnaireOuverture({ url: 'http://localhost:8180/' }), { action: 'deny' });
  assert.deepEqual(journal.ouverturesExternes, ['https://exemple.fr/doc', 'http://localhost:8180/']);
  assert.deepEqual(journal.messages, []);
});

test(
  'NOT-10-S2, S5, S7 : un lien refusé n’ouvre rien, affiche un message explicite et s’écrit au journal sans la requête',
  async (contexte) => {
    const erreurs = espionnerJournal(contexte);
    const journal = await chargerMain();
    const [fenetre] = journal.fenetres;
    const refuses = ['http://exemple.test/avis?jeton=secret', 'file:///etc/passwd', 'javascript:alert(1)'];
    for (const url of refuses) {
      assert.deepEqual(fenetre.webContents.gestionnaireOuverture({ url }), { action: 'deny' }, url);
      await boiteFermee();
    }
    assert.equal(naviguer(fenetre, 'http://exemple.test/doc'), true);
    await boiteFermee();
    assert.deepEqual(journal.ouverturesExternes, []);
    assert.equal(journal.messages.length, refuses.length + 1, 'une boîte par refus quand chacune est fermée');
    for (const { options } of journal.messages) {
      assert.equal(options.message, MESSAGE_LIEN_REFUSE);
      assert.match(options.detail, /localhost, 127\.0\.0\.1 et \[::1\]/);
      assert.ok(!`${options.message}${options.detail}`.includes('jeton'), options.detail);
    }
    const ecrit = erreurs.mock.calls.map((appel) => appel.arguments.join(' ')).join(' | ');
    assert.match(ecrit, /schéma http:, hôte exemple\.test/);
    assert.match(ecrit, /schéma file:/);
    assert.ok(!ecrit.includes('jeton') && !ecrit.includes('secret'), ecrit);
  },
);

test(
  'NOT-10-S7 : plusieurs refus pendant qu’une boîte est ouverte n’en empilent pas d’autre, tous sont journalisés',
  async (contexte) => {
    const erreurs = espionnerJournal(contexte);
    const journal = await chargerMain();
    const { gestionnaireOuverture } = journal.fenetres[0].webContents;
    let fermer = () => {};
    journal.reponseMessage = () => new Promise((resoudre) => { fermer = () => resoudre({ response: 0 }); });
    for (const url of ['http://a.exemple.test/', 'http://b.exemple.test/', 'http://c.exemple.test/']) gestionnaireOuverture({ url });
    assert.equal(journal.messages.length, 1);
    const refus = erreurs.mock.calls.filter((appel) => String(appel.arguments[0]).startsWith('Adresse non ouverte'));
    assert.equal(refus.length, 3);
    fermer();
    await boiteFermee();
    gestionnaireOuverture({ url: 'http://d.exemple.test/' });
    assert.equal(journal.messages.length, 2, 'une nouvelle boîte s’ouvre une fois la précédente fermée');
  },
);

test('NOT-10-S7 : une boîte de message qui échoue est journalisée et n’empêche pas la suivante', async (contexte) => {
  const erreurs = espionnerJournal(contexte);
  const journal = await chargerMain();
  const { gestionnaireOuverture } = journal.fenetres[0].webContents;
  journal.reponseMessage = async () => { throw new Error('affichage impossible'); };
  gestionnaireOuverture({ url: 'http://a.exemple.test/' });
  await boiteFermee();
  const ecrit = erreurs.mock.calls.map((appel) => appel.arguments.join(' ')).join(' | ');
  assert.match(ecrit, /Message de refus non affiché : affichage impossible/);
  gestionnaireOuverture({ url: 'http://b.exemple.test/' });
  assert.equal(journal.messages.length, 2);
});

test('NOT-10 : un navigateur du système qui n’ouvre pas l’adresse est journalisé sans rejet non géré', async (contexte) => {
  const erreurs = espionnerJournal(contexte);
  const journal = await chargerMain();
  journal.echecOuverture = new Error('aucun navigateur');
  journal.fenetres[0].webContents.gestionnaireOuverture({ url: 'https://exemple.fr/doc' });
  await boiteFermee();
  const ecrit = erreurs.mock.calls.map((appel) => appel.arguments.join(' ')).join(' | ');
  assert.match(ecrit, /Adresse non ouverte : aucun navigateur/);
  assert.deepEqual(journal.messages, []);
});

test('une navigation hors de l’origine de l’IHM est empêchée', async (contexte) => {
  espionnerJournal(contexte);
  const journal = await chargerMain();
  const [fenetre] = journal.fenetres;
  assert.equal(naviguer(fenetre, `${ORIGIN}/projets`), false);
  assert.equal(naviguer(fenetre, 'https://exemple.fr'), true);
  assert.equal(naviguer(fenetre, `${DEV_URL}/`), true);
  assert.equal(naviguer(fenetre, 'file:///etc/passwd'), true);
  assert.deepEqual(journal.ouverturesExternes, ['https://exemple.fr', `${DEV_URL}/`]);
  assert.equal(journal.messages.length, 1);
});

test('une redirection serveur hors de l’origine de l’IHM est empêchée comme une navigation', async (contexte) => {
  espionnerJournal(contexte);
  const journal = await chargerMain();
  const [fenetre] = journal.fenetres;
  assert.equal(rediriger(fenetre, `${ORIGIN}/projets`), false);
  assert.equal(rediriger(fenetre, 'https://exemple.fr/'), true);
  assert.equal(rediriger(fenetre, 'http://exemple.test/'), true);
  assert.equal(rediriger(fenetre, 'file:///etc/passwd'), true);
  assert.deepEqual(journal.ouverturesExternes, ['https://exemple.fr/']);
  assert.equal(journal.messages.length, 1);
});

test('en mode développement, une redirection hors du serveur de développement est empêchée', async (contexte) => {
  espionnerJournal(contexte);
  const journal = await chargerMain({ dev: true });
  const [fenetre] = journal.fenetres;
  assert.equal(rediriger(fenetre, `${DEV_URL}/projets`), false);
  assert.equal(rediriger(fenetre, 'http://localhost:5173.exemple.test/'), true);
  assert.equal(rediriger(fenetre, `${ORIGIN}/index.html`), true);
  assert.deepEqual(journal.ouverturesExternes, []);
});

test('en mode développement, l’IHM vient du serveur de développement et le protocole interne n’est pas servi', async () => {
  const journal = await chargerMain({ dev: true });
  const [fenetre] = journal.fenetres;
  assert.equal(fenetre.urlChargee, DEV_URL);
  assert.equal(journal.protocoles.size, 0);
  assert.equal(naviguer(fenetre, `${DEV_URL}/projets`), false);
  assert.equal(naviguer(fenetre, `${ORIGIN}/index.html`), true);
});

test('NOT-07-S1 : l’IHM reçoit par le pont les adresses mêmes de la CSP', async (contexte) => {
  const { journal, csp } = await cspServie(contexte, { emballes: EMBALLES });
  assert.equal(csp, contentSecurityPolicy(EMBALLES.apiUrl, EMBALLES.oidcUrl));
  assert.deepEqual(journal.fenetres[0].options.webPreferences.additionalArguments, argumentsAdresses(EMBALLES));
});

test('NOT-07-S2 : la variable du poste l’emporte, pour le pont comme pour la CSP', async (contexte) => {
  const { journal, csp } = await cspServie(contexte, { emballes: EMBALLES, environnement: ENVIRONNEMENT });
  const attendues = { apiUrl: ENVIRONNEMENT.ARGOS_API_URL, oidcUrl: ENVIRONNEMENT.ARGOS_OIDC_URL };
  assert.equal(csp, contentSecurityPolicy(attendues.apiUrl, attendues.oidcUrl));
  assert.deepEqual(journal.fenetres[0].options.webPreferences.additionalArguments, argumentsAdresses(attendues));
});

test('NOT-07-S3 : les adresses emballées survivent à une version publiée sans adresse', async (contexte) => {
  const dossierUtilisateur = creerDossierUtilisateur(contexte);
  await cspServie(contexte, { emballes: EMBALLES, dossierUtilisateur });
  const conserves = JSON.parse(systemeFichiers.readFileSync(path.join(dossierUtilisateur, 'reglages-poste.json'), 'utf8'));
  assert.equal(conserves.apiUrl, EMBALLES.apiUrl);
  assert.equal(conserves.oidcUrl, EMBALLES.oidcUrl);
  // Version publiée installée : le package.json livré ne contient aucun champ argos.
  const { journal, csp } = await cspServie(contexte, { dossierUtilisateur });
  assert.equal(csp, contentSecurityPolicy(EMBALLES.apiUrl, EMBALLES.oidcUrl));
  assert.deepEqual(journal.fenetres[0].options.webPreferences.additionalArguments, argumentsAdresses(EMBALLES));
});

test('NOT-07 : sans emballage, aucune adresse n’est écrite dans les réglages du poste', async (contexte) => {
  const dossierUtilisateur = creerDossierUtilisateur(contexte);
  const { journal } = await cspServie(contexte, { dossierUtilisateur });
  assert.equal(systemeFichiers.existsSync(path.join(dossierUtilisateur, 'reglages-poste.json')), false);
  assert.deepEqual(
    journal.fenetres[0].options.webPreferences.additionalArguments,
    argumentsAdresses({ apiUrl: API_URL_PAR_DEFAUT, oidcUrl: OIDC_URL_PAR_DEFAUT }),
  );
});

test(
  'NOT-08-S1 : application empaquetée (Windows, Linux), version recherchée sans téléchargement ni installation',
  async (contexte) => {
    for (const plateforme of ['win32', 'linux']) {
      const dossierRessources = creerRessources(contexte);
      const journal = await chargerMain({ empaquetee: true, dossierRessources, plateforme });
      assert.equal(journal.miseAJour.recherches, 1, plateforme);
      assert.equal(journal.miseAJour.autoDownload, false);
      assert.equal(journal.miseAJour.autoInstallOnAppQuit, false);
      journal.miseAJour.ecouteurs['update-available']({ version: '0.2.0' });
      assert.equal(journal.miseAJour.telechargements, undefined);
      assert.equal(journal.miseAJour.installations, undefined);
    }
  },
);

test('AUD-DEP-15 : application empaquetée sous macOS, electron-updater n’est pas chargé', async (contexte) => {
  const dossierRessources = creerRessources(contexte);
  const journal = await chargerMain({ empaquetee: true, dossierRessources, plateforme: 'darwin' });
  assert.equal(journal.miseAJour, undefined);
});

test('AUD-DEP-15 : lancée depuis les sources, l’application ne charge pas electron-updater', async () => {
  const journal = await chargerMain();
  assert.equal(journal.miseAJour, undefined);
});

test('instance unique : un second lancement quitte sans rien initialiser ni toucher aux réglages du poste', async (contexte) => {
  const dossierUtilisateur = creerDossierUtilisateur(contexte);
  // Avec un emballage, une instance qui démarre recopie les adresses dans les réglages du poste (NOT-07-S3).
  const journal = await chargerMain({ emballes: EMBALLES, dossierUtilisateur, instanceRefusee: true });
  assert.equal(journal.quitte, true);
  assert.equal(journal.attentesPret, 0);
  assert.deepEqual(journal.fenetres, []);
  assert.deepEqual(journal.zones, []);
  assert.deepEqual(journal.canauxIpc, []);
  assert.deepEqual(journal.schemasPrivilegies, []);
  assert.deepEqual(journal.evenementsApplication, {});
  assert.equal(systemeFichiers.existsSync(path.join(dossierUtilisateur, 'reglages-poste.json')), false);
});

test('instance unique : la première instance remet sa fenêtre au premier plan à un second lancement', async () => {
  const journal = await chargerMain();
  assert.equal(journal.quitte, false);
  const [fenetre] = journal.fenetres;
  assert.equal(fenetre.affichages, undefined);
  journal.evenementsApplication['second-instance']();
  assert.equal(fenetre.affichages, 1);
});

test('APR-01-S2 : la vue des réglages porte la version installée du client', async () => {
  const journal = await chargerMain();
  const [fenetre] = journal.fenetres;
  const reglages = await journal.gestionnairesIpc.get('argos:settings-get')({ sender: fenetre.webContents });
  assert.equal(reglages.version, VERSION_FACTICE);
});

const ICONE_NOTIFICATION = path.join(__dirname, '..', 'assets', 'icon.png');

test('notification libre de l’IHM : icône d’ARGOS, affichée, un clic remet la fenêtre au premier plan', async () => {
  const journal = await chargerMain({ notificationsSupportees: true });
  const [fenetre] = journal.fenetres;
  const notifier = journal.gestionnairesIpc.get('argos:notify');
  const reponse = notifier({ sender: fenetre.webContents }, { title: 'Titre', body: 'Corps' });
  assert.equal(reponse, true);
  assert.equal(journal.notifications.length, 1);
  const [notification] = journal.notifications;
  assert.deepEqual(notification.options, { title: 'Titre', body: 'Corps', icon: ICONE_NOTIFICATION });
  assert.equal(notification.affichee, true);
  notification.ecouteurs.click();
  assert.equal(fenetre.affichages, 1);
});

test('notification libre de l’IHM : refusée sans création quand le système ne prend pas en charge les notifications', async () => {
  const journal = await chargerMain();
  const [fenetre] = journal.fenetres;
  const reponse = journal.gestionnairesIpc.get('argos:notify')({ sender: fenetre.webContents }, { title: 'Titre', body: 'Corps' });
  assert.equal(reponse, false);
  assert.deepEqual(journal.notifications, []);
});

test('NOT-08 : la nouvelle version est annoncée par une notification portant l’icône d’ARGOS', async (contexte) => {
  const dossierRessources = creerRessources(contexte);
  const journal = await chargerMain({
    empaquetee: true, dossierRessources, plateforme: 'win32', notificationsSupportees: true,
  });
  journal.miseAJour.ecouteurs['update-available']({ version: '0.2.0' });
  assert.equal(journal.notifications.length, 1);
  const [notification] = journal.notifications;
  assert.equal(notification.options.icon, ICONE_NOTIFICATION);
  assert.equal(notification.affichee, true);
  assert.equal(typeof notification.ecouteurs.click, 'function');
});

/** Demande de connexion de l'IHM : écoute locale, puis URL d'autorisation de l'émetteur configuré. */
async function demanderConnexion(journal, emetteur) {
  const { webContents } = journal.fenetres[0];
  const redirection = await journal.gestionnairesIpc.get('argos:login-prepare')({ sender: webContents });
  const url = new URL(`${emetteur}/protocol/openid-connect/auth`);
  const parametres = {
    response_type: 'code', client_id: 'argos-ui', redirect_uri: redirection, scope: 'openid', state: 'etat',
    code_challenge: 'defi', code_challenge_method: 'S256',
  };
  for (const [nom, valeur] of Object.entries(parametres)) url.searchParams.set(nom, valeur);
  return journal.gestionnairesIpc.get('argos:login-authorize')({ sender: webContents }, url.toString());
}

test('NOT-10-S6 : un émetteur http hors bouclage n’ouvre pas la page d’autorisation et le refus est signalé', async (contexte) => {
  espionnerJournal(contexte);
  const emetteur = 'http://nas.exemple.test:8180/realms/argos';
  const journal = await chargerMain({ environnement: { ARGOS_OIDC_URL: emetteur } });
  contexte.after(() => journal.evenementsApplication['before-quit']());
  const retour = await demanderConnexion(journal, emetteur);
  assert.equal(retour, null);
  assert.deepEqual(journal.ouverturesExternes, []);
  assert.equal(journal.messages.length, 1);
  const { message, detail } = journal.messages[0].options;
  assert.match(message, /adresse de l’émetteur d’identité/);
  assert.ok(detail.includes('nas.exemple.test'), detail);
  assert.ok(!`${message}${detail}`.includes('/realms'), detail);
});

test('NOT-10-S6 : un émetteur http de bouclage reste admis pour la connexion', async (contexte) => {
  espionnerJournal(contexte);
  const emetteur = 'http://localhost:8180/realms/argos';
  const journal = await chargerMain({ environnement: { ARGOS_OIDC_URL: emetteur } });
  contexte.after(() => journal.evenementsApplication['before-quit']());
  const attente = demanderConnexion(journal, emetteur);
  await boiteFermee();
  assert.equal(journal.ouverturesExternes.length, 1);
  assert.ok(journal.ouverturesExternes[0].startsWith(`${emetteur}/protocol/openid-connect/auth?`));
  assert.deepEqual(journal.messages, []);
  journal.evenementsApplication['before-quit']();
  assert.equal(await attente, null);
});

test('AFF-12 : sans thème connu, la fenêtre suit le système', async () => {
  const journal = await chargerMain();
  assert.equal(journal.themeNatif.themeSource, 'system');
  assert.equal(journal.fenetres[0].options.backgroundColor, '#f4f6f9');
});

const TITRE_THEME_TRANSMIS =
  'AFF-12-S1, AFF-12-S6 : le thème transmis par l’IHM s’applique, puis ouvre la fenêtre suivante dans ce thème, sans session';

test(TITRE_THEME_TRANSMIS, async (contexte) => {
  const dossierUtilisateur = creerDossierUtilisateur(contexte);
  const premier = await chargerMain({ dossierUtilisateur });
  const [fenetre] = premier.fenetres;
  const changer = premier.gestionnairesIpc.get('argos:theme');
  assert.equal(changer({ sender: {} }, 'SOMBRE'), false, 'émetteur autre que la fenêtre principale');
  assert.equal(changer({ sender: fenetre.webContents }, 'NOIR'), false);
  assert.equal(premier.themeNatif.themeSource, 'system');
  assert.equal(systemeFichiers.existsSync(path.join(dossierUtilisateur, 'reglages-poste.json')), false);

  assert.equal(changer({ sender: fenetre.webContents }, 'SOMBRE'), true);
  assert.equal(premier.themeNatif.themeSource, 'dark');
  assert.deepEqual(fenetre.fonds, ['#11161d']);
  const gardes = JSON.parse(systemeFichiers.readFileSync(path.join(dossierUtilisateur, 'reglages-poste.json'), 'utf8'));
  assert.equal(gardes.theme, 'SOMBRE');

  const suivant = await chargerMain({ dossierUtilisateur });
  assert.equal(suivant.themeNatif.themeSource, 'dark');
  assert.equal(suivant.fenetres[0].options.backgroundColor, '#11161d');
});
