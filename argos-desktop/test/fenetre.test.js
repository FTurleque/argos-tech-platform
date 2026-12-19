'use strict';
// Configuration de sécurité de la fenêtre principale (fenetre.js, ARCH-0061, AUD-TST-10).
const test = require('node:test');
const assert = require('node:assert/strict');
const {
  optionsFenetre, permissionAccordee, adresseExterneAutorisee, decrireAdresse, navigationAutorisee, contenuEmetteurRefuse,
  gestionnaireNavigation, gestionnaireOuverture, gestionnairePermissions, verificationPermission,
  FENETRE_LARGEUR, FENETRE_HAUTEUR, FENETRE_LARGEUR_MIN, FENETRE_HAUTEUR_MIN, ARGUMENT_API_URL, ARGUMENT_OIDC_URL,
  FONDS_THEMES, sourceThemeNatif, couleurFond,
} = require('../src/fenetre');
const systemeFichiers = require('node:fs');
const path = require('node:path');

const ORIGINE = 'app://argos';
const DEV_URL = 'http://localhost:5173';
const ADRESSES = { apiUrl: 'https://argos.exemple.fr', oidcUrl: 'https://auth.exemple.fr/realms/argos' };
const CHEMINS = { preload: '/opt/argos/src/preload.js', icone: '/opt/argos/assets/icon.png', adresses: ADRESSES };
const CONTEXTE_EMBALLE = { dev: false, devUrl: DEV_URL, origine: ORIGINE };
const CONTEXTE_DEV = { dev: true, devUrl: DEV_URL, origine: ORIGINE };

/** Événement de navigation factice qui retient s'il a été empêché. */
function evenement() {
  return { empeche: false, preventDefault() { this.empeche = true; } };
}

/** Ouverture externe factice qui retient les URL ouvertes, et refus factice qui retient les URL refusées. */
function ouvertures() {
  const urls = [];
  const refus = [];
  return { urls, refus, ouvrir: (url) => { urls.push(url); }, refuser: (url) => { refus.push(url); } };
}

const ADRESSES_OUVERTES = [
  'https://exemple.test/avis', 'HTTPS://EXEMPLE.TEST/avis',
  'http://localhost:8180/', 'http://127.0.0.1:8180/', 'http://[::1]:8180/', 'http://LOCALHOST/',
  'http://127.1/', 'http://[0:0:0:0:0:0:0:1]/',
];
const ADRESSES_REFUSEES = [
  'http://exemple.test/avis', 'http://nas.exemple.test:8180/realms/argos',
  'http://localhost.exemple.test/', 'http://127.0.0.1.exemple.test/', 'http://exemple.test/?h=localhost',
  'http://localhost@exemple.test/', 'http://localhost./', 'http://[::ffff:127.0.0.1]/',
  'http://127.0.0.2:8180/', 'http://[::2]:8180/', 'http://0.0.0.0/',
  'http://jean:secret@localhost:8180/', 'http://jean@127.0.0.1/', 'http://:secret@[::1]:8180/',
  'file:///etc/passwd', 'mailto:a@b.fr', 'javascript:alert(1)', 'app://argos/index.html', 'ftp://exemple.test/', 'pas une url', '',
];

test('la fenêtre isole la page : contexte isolé, sans Node, en bac à sable, avec le preload et les adresses', () => {
  const { webPreferences } = optionsFenetre(CHEMINS);
  assert.deepEqual(webPreferences, {
    preload: CHEMINS.preload,
    additionalArguments: [
      `${ARGUMENT_API_URL}${ADRESSES.apiUrl}`,
      `${ARGUMENT_OIDC_URL}${ADRESSES.oidcUrl}`,
    ],
    contextIsolation: true,
    nodeIntegration: false,
    sandbox: true,
    backgroundThrottling: false,
  });
});

test('la fenêtre s’ouvre masquée, à la taille prévue, avec l’icône et le titre ARGOS', () => {
  const options = optionsFenetre(CHEMINS);
  assert.equal(options.show, false);
  assert.equal(options.title, 'ARGOS');
  assert.equal(options.icon, CHEMINS.icone);
  assert.equal(options.autoHideMenuBar, true);
  assert.deepEqual(
    [options.width, options.height, options.minWidth, options.minHeight],
    [FENETRE_LARGEUR, FENETRE_HAUTEUR, FENETRE_LARGEUR_MIN, FENETRE_HAUTEUR_MIN],
  );
  assert.ok(options.minWidth <= options.width && options.minHeight <= options.height);
});

test('AFF-12 : la fenêtre s’ouvre sur le fond du dernier thème connu, clair à défaut', () => {
  assert.equal(optionsFenetre(CHEMINS).backgroundColor, FONDS_THEMES.clair);
  assert.equal(optionsFenetre({ ...CHEMINS, fond: FONDS_THEMES.sombre }).backgroundColor, FONDS_THEMES.sombre);
});

test('AFF-12 : thème natif et fond selon le dernier thème du compte, « Système » suivant le système', () => {
  assert.deepEqual(['SYSTEME', 'CLAIR', 'SOMBRE', undefined].map(sourceThemeNatif), ['system', 'light', 'dark', 'system']);
  assert.equal(couleurFond('SOMBRE', false), FONDS_THEMES.sombre);
  assert.equal(couleurFond('CLAIR', true), FONDS_THEMES.clair);
  assert.equal(couleurFond('SYSTEME', true), FONDS_THEMES.sombre);
  assert.equal(couleurFond(undefined, true), FONDS_THEMES.sombre);
  assert.equal(couleurFond(undefined, false), FONDS_THEMES.clair);
});

test('AFF-12 : le fond de chaque thème est celui du cadre de l’IHM', () => {
  const feuille = systemeFichiers.readFileSync(path.join(__dirname, '..', '..', 'argos-ui', 'src', 'assets', 'theme.css'), 'utf8');
  const fond = (selecteur) => new RegExp(`${selecteur}\\s*\\{[^}]*--bg:\\s*(#[0-9a-f]+);`, 'i').exec(feuille)?.[1];
  assert.equal(fond(':root'), FONDS_THEMES.clair);
  assert.equal(fond(":root\\[data-theme='sombre'\\]"), FONDS_THEMES.sombre);
});

test('seule la permission notifications est accordée', () => {
  assert.equal(permissionAccordee('notifications'), true);
  for (const permission of ['media', 'geolocation', 'clipboard-read', 'openExternal', 'fullscreen', '', undefined]) {
    assert.equal(permissionAccordee(permission), false, `permission ${permission}`);
  }
});

test('le gestionnaire de permissions répond par le rappel d’Electron', () => {
  const reponses = [];
  gestionnairePermissions({}, 'notifications', (accordee) => reponses.push(accordee));
  gestionnairePermissions({}, 'media', (accordee) => reponses.push(accordee));
  assert.deepEqual(reponses, [true, false]);
});

const TYPES_PERMISSION = ['notifications', 'media', 'geolocation', 'clipboard-read', 'openExternal', 'fullscreen', 'local-network', ''];

test('NOT-11-S1 : la vérification de permission accorde les notifications', () => {
  assert.equal(verificationPermission({}, 'notifications', ORIGINE, {}), true);
});

test('NOT-11-S2 : la vérification de permission refuse toute autre permission', () => {
  for (const permission of ['geolocation', 'media', 'clipboard-read', 'fullscreen', 'openExternal']) {
    assert.equal(verificationPermission({}, permission, ORIGINE, {}), false, `permission ${permission}`);
  }
});

test('NOT-11-S3 : la vérification refuse sans contenu web, avec un type inconnu ou une chaîne vide', () => {
  assert.equal(verificationPermission(null, 'media', ORIGINE, {}), false);
  assert.equal(verificationPermission(null, 'local-network', ORIGINE, {}), false);
  assert.equal(verificationPermission({}, 'local-network', ORIGINE, {}), false);
  assert.equal(verificationPermission({}, '', ORIGINE, {}), false);
});

test('INV-1 : la vérification répond comme le gestionnaire de demandes pour chaque type, contenu web nul compris', () => {
  for (const permission of TYPES_PERMISSION) {
    let reponseDemande;
    gestionnairePermissions({}, permission, (accordee) => { reponseDemande = accordee; });
    for (const contenuWeb of [null, undefined, {}]) {
      assert.equal(verificationPermission(contenuWeb, permission, 'https://autre.exemple', { securityOrigin: 'x' }), reponseDemande, permission);
    }
  }
});

test('NOT-10-S1, S3 : seules les adresses https et http de bouclage sont ouvertes dans le navigateur du système', () => {
  for (const url of ADRESSES_OUVERTES) assert.equal(adresseExterneAutorisee(url), true, url);
});

test('NOT-10-S2, S4, S5, S8 : toute autre adresse est refusée, hôte imitant le bouclage et bouclage avec identifiants compris', () => {
  for (const url of ADRESSES_REFUSEES) assert.equal(adresseExterneAutorisee(url), false, url);
  assert.equal(adresseExterneAutorisee(undefined), false);
});

test('la description d’une adresse refusée ne reprend ni chemin, ni paramètres, ni identifiants', () => {
  assert.equal(decrireAdresse('http://jean:secret@exemple.test:8080/avis?jeton=abc#x'), 'schéma http:, hôte exemple.test');
  assert.equal(decrireAdresse('mailto:a@b.fr'), 'schéma mailto:, hôte vide');
  assert.equal(decrireAdresse('pas une url'), 'adresse illisible');
  const hoteDemesure = `${'a'.repeat(300)}.test`;
  assert.equal(decrireAdresse(`http://${hoteDemesure}/`), `schéma http:, hôte ${hoteDemesure.slice(0, 253)}`);
});

test('NOT-10-S6 : l’émetteur refusé est décrit par son origine, ou par son schéma quand son origine est opaque', () => {
  assert.match(contenuEmetteurRefuse('http://idp.exemple.test:8180/realms/argos?x=1').detail,
    /^Émetteur : http:\/\/idp\.exemple\.test:8180\. /);
  for (const [url, schema] of [['file:///x', 'file:'], ['data:text/plain,x', 'data:'], ['javascript:alert(1)', 'javascript:']]) {
    const { detail } = contenuEmetteurRefuse(url);
    assert.ok(detail.startsWith(`Émetteur : schéma ${schema}. `), detail);
    assert.ok(!detail.includes('null'), detail);
  }
  assert.ok(contenuEmetteurRefuse('pas une url').detail.startsWith('Émetteur : illisible. '));
  const avecIdentifiants = contenuEmetteurRefuse('http://jean:secret@idp.exemple.test/realms/argos').detail;
  assert.ok(!avecIdentifiants.includes('secret') && !avecIdentifiants.includes('jean'), avecIdentifiants);
});

test('hors mode développement, seule l’origine de l’IHM emballée est une navigation autorisée', () => {
  assert.equal(navigationAutorisee('app://argos/index.html', CONTEXTE_EMBALLE), true);
  assert.equal(navigationAutorisee('app://argos/projets/42', CONTEXTE_EMBALLE), true);
  assert.equal(navigationAutorisee('app://argos.malveillant/index.html', CONTEXTE_EMBALLE), false);
  assert.equal(navigationAutorisee('app://argos', CONTEXTE_EMBALLE), false);
  assert.equal(navigationAutorisee(`${DEV_URL}/`, CONTEXTE_EMBALLE), false);
  assert.equal(navigationAutorisee('https://exemple.fr', CONTEXTE_EMBALLE), false);
});

test('en mode développement, seule l’URL du serveur de développement est une navigation autorisée', () => {
  assert.equal(navigationAutorisee(`${DEV_URL}/projets`, CONTEXTE_DEV), true);
  assert.equal(navigationAutorisee('app://argos/index.html', CONTEXTE_DEV), false);
  assert.equal(navigationAutorisee('https://exemple.fr', CONTEXTE_DEV), false);
});

test('en mode développement, l’adresse exacte du serveur de développement et ses sous-chemins sont admis', () => {
  assert.equal(navigationAutorisee(DEV_URL, CONTEXTE_DEV), true);
  assert.equal(navigationAutorisee(`${DEV_URL}/`, CONTEXTE_DEV), true);
  assert.equal(navigationAutorisee(`${DEV_URL}/projets/42?onglet=signaux#haut`, CONTEXTE_DEV), true);
});

test('en mode développement, une adresse dont seul le début ressemble au serveur de développement est refusée', () => {
  assert.equal(navigationAutorisee('http://localhost:5173.exemple.test/', CONTEXTE_DEV), false);
  assert.equal(navigationAutorisee('http://localhost:51730/', CONTEXTE_DEV), false);
  assert.equal(navigationAutorisee('http://localhost:5173@exemple.test/', CONTEXTE_DEV), false);
  assert.equal(navigationAutorisee('http://localhost:5173:motdepasse@exemple.test/', CONTEXTE_DEV), false);
  assert.equal(navigationAutorisee('https://localhost:5173/', CONTEXTE_DEV), false);
  assert.equal(navigationAutorisee('http://localhost:5174/', CONTEXTE_DEV), false);
});

test('en mode développement, une adresse illisible, ou un serveur de développement illisible, est refusé', () => {
  assert.equal(navigationAutorisee('pas une url', CONTEXTE_DEV), false);
  assert.equal(navigationAutorisee('', CONTEXTE_DEV), false);
  assert.equal(navigationAutorisee(`${DEV_URL}/`, { ...CONTEXTE_DEV, devUrl: 'pas une url' }), false);
});

test('en mode développement, un serveur de développement d’origine opaque n’admet aucune adresse', () => {
  const contexte = { ...CONTEXTE_DEV, devUrl: 'file:///tmp/ihm/index.html' };
  assert.equal(navigationAutorisee('file:///tmp/ihm/index.html', contexte), false);
  assert.equal(navigationAutorisee('data:text/html,x', contexte), false);
});

test('une navigation vers l’IHM n’est ni empêchée ni ouverte à l’extérieur', () => {
  const externes = ouvertures();
  const navigation = evenement();
  gestionnaireNavigation({ ...CONTEXTE_EMBALLE, ouvrirExterne: externes.ouvrir })(navigation, 'app://argos/index.html');
  assert.equal(navigation.empeche, false);
  assert.deepEqual(externes.urls, []);
});

test('une navigation vers un site https est empêchée et ouverte dans le navigateur du système', () => {
  const externes = ouvertures();
  const navigation = evenement();
  gestionnaireNavigation({ ...CONTEXTE_EMBALLE, ouvrirExterne: externes.ouvrir, refuserExterne: externes.refuser })(
    navigation, 'https://exemple.fr/doc',
  );
  assert.equal(navigation.empeche, true);
  assert.deepEqual(externes.urls, ['https://exemple.fr/doc']);
  assert.deepEqual(externes.refus, []);
});

test('NOT-10-S2, S5 : une navigation vers une adresse refusée est empêchée, signalée et n’ouvre rien', () => {
  for (const url of ['http://exemple.test/avis', 'http://localhost.exemple.test/', 'file:///etc/passwd', 'mailto:a@b.fr']) {
    const externes = ouvertures();
    const navigation = evenement();
    gestionnaireNavigation({ ...CONTEXTE_EMBALLE, ouvrirExterne: externes.ouvrir, refuserExterne: externes.refuser })(navigation, url);
    assert.equal(navigation.empeche, true, url);
    assert.deepEqual(externes.urls, [], url);
    assert.deepEqual(externes.refus, [url], url);
  }
});

test('NOT-10-S3 : une navigation vers une adresse de bouclage est ouverte à l’extérieur', () => {
  const externes = ouvertures();
  const navigation = evenement();
  gestionnaireNavigation({ ...CONTEXTE_EMBALLE, ouvrirExterne: externes.ouvrir, refuserExterne: externes.refuser })(
    navigation, 'http://127.0.0.1:8180/',
  );
  assert.equal(navigation.empeche, true);
  assert.deepEqual(externes.urls, ['http://127.0.0.1:8180/']);
});

test('toute ouverture de fenêtre est refusée ; seul un lien autorisé part dans le navigateur du système', () => {
  const externes = ouvertures();
  const ouvrir = gestionnaireOuverture(externes.ouvrir, externes.refuser);
  assert.deepEqual(ouvrir({ url: 'https://exemple.fr' }), { action: 'deny' });
  assert.deepEqual(ouvrir({ url: 'http://localhost:8180/' }), { action: 'deny' });
  assert.deepEqual(ouvrir({ url: 'http://exemple.test/avis' }), { action: 'deny' });
  assert.deepEqual(ouvrir({ url: 'file:///etc/passwd' }), { action: 'deny' });
  assert.deepEqual(ouvrir({ url: 'app://argos/autre.html' }), { action: 'deny' });
  assert.deepEqual(externes.urls, ['https://exemple.fr', 'http://localhost:8180/']);
  assert.deepEqual(externes.refus, ['http://exemple.test/avis', 'file:///etc/passwd', 'app://argos/autre.html']);
});
