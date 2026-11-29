'use strict';
// Annonce des nouvelles versions du client desktop (NOT-08 ; AUD-SEC-33, AUD-DEP-15).
const test = require('node:test');
const assert = require('node:assert/strict');
const {
  creerMiseAJour, texteVersionDisponible, adresseRelease, DEPOT_PUBLICATION, VARIABLE_DESACTIVATION,
} = require('../src/mise-a-jour');

const ADRESSE_RELEASE_0_2_0 = 'https://github.com/FTurleque/argos-tech-platform/releases/tag/desktop-v0.2.0';

/** autoUpdater factice : réglages, écouteurs, recherches, téléchargements et installations retenus. */
function creerMiseAJourFactice(recherche = () => Promise.resolve(undefined)) {
  return {
    ecouteurs: {},
    recherches: 0,
    telechargements: 0,
    installations: 0,
    autoDownload: true,
    autoInstallOnAppQuit: true,
    on(evenement, ecouteur) { this.ecouteurs[evenement] = ecouteur; },
    checkForUpdates() {
      this.recherches += 1;
      return recherche();
    },
    downloadUpdate() { this.telechargements += 1; },
    quitAndInstall() { this.installations += 1; },
  };
}

function creerJournal() {
  return {
    erreurs: [],
    infos: [],
    consignerErreur(...valeurs) { this.erreurs.push(valeurs.join(' ')); },
    consignerInformation(...valeurs) { this.infos.push(valeurs.join(' ')); },
  };
}

function creer({ estEmpaquete = true, plateforme = 'win32', env = {}, miseAJour = creerMiseAJourFactice() } = {}) {
  const notifications = [];
  const ouvertures = [];
  const journal = creerJournal();
  let chargements = 0;
  const instance = creerMiseAJour({
    estEmpaquete,
    plateforme,
    env,
    chargerMiseAJour: () => { chargements += 1; return miseAJour; },
    notifier: (texte, surClic) => notifications.push({ texte, surClic }),
    ouvrirExterne: (adresse) => ouvertures.push(adresse),
    journal,
  });
  return { instance, notifications, ouvertures, journal, miseAJour, chargements: () => chargements };
}

test('NOT-08-S1 : application empaquetée sous Windows ou Linux, recherche seule, sans téléchargement ni installation', async () => {
  for (const plateforme of ['win32', 'linux']) {
    const { instance, miseAJour } = creer({ plateforme });
    assert.equal(instance.demarrer(), true, plateforme);
    await new Promise((resolve) => setImmediate(resolve));
    assert.equal(miseAJour.recherches, 1);
    assert.equal(miseAJour.autoDownload, false);
    assert.equal(miseAJour.autoInstallOnAppQuit, false);
    assert.equal(miseAJour.ecouteurs['update-downloaded'], undefined, 'aucun écouteur de version téléchargée');
  }
});

test('NOT-08-S1 : une version disponible est annoncée et journalisée, sans rien télécharger ni installer', () => {
  const { instance, miseAJour, notifications, ouvertures, journal } = creer();
  instance.demarrer();
  miseAJour.ecouteurs['update-available']({ version: '0.2.0', path: 'https://piege.exemple/ARGOS.exe' });
  assert.equal(notifications.length, 1);
  assert.deepEqual(notifications[0].texte, texteVersionDisponible('0.2.0'));
  assert.match(notifications[0].texte.body, /0\.2\.0/);
  assert.deepEqual(journal.infos, [`Version 0.2.0 d’ARGOS disponible : ${ADRESSE_RELEASE_0_2_0}`]);
  assert.deepEqual(ouvertures, [], 'rien n’est ouvert avant le clic');
  assert.equal(miseAJour.telechargements, 0);
  assert.equal(miseAJour.installations, 0);
});

test('NOT-08-S2 : le clic sur l’annonce ouvre la page de la release construite par le client, et elle seule', () => {
  const { instance, miseAJour, notifications, ouvertures } = creer();
  instance.demarrer();
  miseAJour.ecouteurs['update-available']({ version: '0.2.0', releaseNotes: '<a href="https://piege.exemple">', path: 'x' });
  notifications[0].surClic();
  assert.deepEqual(ouvertures, [ADRESSE_RELEASE_0_2_0]);
});

test('une version de forme inattendue n’est ni annoncée ni ouverte, et l’anomalie est journalisée', () => {
  const { instance, miseAJour, notifications, journal } = creer();
  instance.demarrer();
  for (const version of ['0.2.0/../../piege', '1.0', undefined, 3]) {
    miseAJour.ecouteurs['update-available']({ version });
  }
  assert.deepEqual(notifications, []);
  assert.equal(journal.erreurs.length, 4);
});

test('adresse de release : préfixe d’étiquette et dépôt de publication', () => {
  assert.equal(adresseRelease('0.2.0'), ADRESSE_RELEASE_0_2_0);
  assert.equal(adresseRelease('1.0.0-rc.1'), 'https://github.com/FTurleque/argos-tech-platform/releases/tag/desktop-v1.0.0-rc.1');
  assert.equal(adresseRelease('1.0.0+build'), undefined);
});

test('le dépôt de publication est celui du bloc build.publish de package.json', () => {
  const [publication] = require('../package.json').build.publish;
  assert.deepEqual(
    { proprietaire: publication.owner, depot: publication.repo, prefixeEtiquette: publication.tagNamePrefix },
    { ...DEPOT_PUBLICATION },
  );
});

test('NOT-08-S3 : lancement depuis les sources, macOS ou désactivation : electron-updater n’est pas même chargé', () => {
  const cas = [
    { estEmpaquete: false },
    { plateforme: 'darwin' },
    { env: { [VARIABLE_DESACTIVATION]: 'off' } },
  ];
  for (const options of cas) {
    const { instance, chargements } = creer(options);
    assert.equal(instance.active(), false, JSON.stringify(options));
    assert.equal(instance.demarrer(), false);
    assert.equal(chargements(), 0);
  }
});

test('erreur de recherche ou recherche en échec : journalisées avec leur cause, sans interrompre ARGOS', async () => {
  const miseAJour = creerMiseAJourFactice(() => Promise.reject(new Error('dépôt injoignable')));
  const { instance, journal, notifications } = creer({ miseAJour });
  assert.equal(instance.demarrer(), true);
  miseAJour.ecouteurs.error(new Error('flux latest.yml illisible'));
  await new Promise((resolve) => setImmediate(resolve));
  assert.deepEqual(journal.erreurs, [
    'Recherche de version d’ARGOS impossible : flux latest.yml illisible',
    'Recherche de version d’ARGOS impossible : dépôt injoignable',
  ]);
  assert.deepEqual(notifications, []);
});

test('electron-updater qui ne se charge pas : erreur journalisée, ARGOS démarre sans recherche', () => {
  const journal = creerJournal();
  const instance = creerMiseAJour({
    estEmpaquete: true,
    plateforme: 'linux',
    env: {},
    chargerMiseAJour: () => { throw new Error('module introuvable'); },
    notifier: () => {},
    ouvrirExterne: () => {},
    journal,
  });
  assert.equal(instance.demarrer(), false);
  assert.deepEqual(journal.erreurs, ['Recherche de version d’ARGOS indisponible : module introuvable']);
});

test('recherche qui lève dès l’appel : erreur journalisée, sans rejet non géré', async () => {
  const miseAJour = creerMiseAJourFactice(() => { throw new Error('flux illisible'); });
  const { instance, journal } = creer({ miseAJour });
  assert.equal(instance.demarrer(), true);
  await new Promise((resolve) => setImmediate(resolve));
  assert.deepEqual(journal.erreurs, ['Recherche de version d’ARGOS impossible : flux illisible']);
});
