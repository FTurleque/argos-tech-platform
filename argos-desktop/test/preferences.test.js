'use strict';
// Réglages du poste (notifier-sur-le-poste : NOT-04, Q-2).
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const preferences = require('../src/preferences');

/** Système de fichiers en mémoire : les tests n'écrivent rien sur le disque. */
function fsMemoire(initial = {}) {
  const fichiers = new Map(Object.entries(initial));
  return {
    fichiers,
    readFileSync(fichier) {
      if (!fichiers.has(fichier)) throw Object.assign(new Error('absent'), { code: 'ENOENT' });
      return fichiers.get(fichier);
    },
    writeFileSync(fichier, contenu) { fichiers.set(fichier, contenu); },
    renameSync(source, vers) { fichiers.set(vers, fichiers.get(source)); fichiers.delete(source); },
    mkdirSync() {},
  };
}

const FICHIER = path.join('donnees', 'reglages-poste.json');

test('Q-2 : par défaut, notifications du poste actives et démarrage avec la session désactivé', () => {
  assert.deepEqual(preferences.lire(fsMemoire(), FICHIER), { notificationsPoste: true, demarrageSession: false });
  assert.deepEqual(preferences.DEFAUTS, { notificationsPoste: true, demarrageSession: false });
});

test('un fichier illisible ou des valeurs inattendues redonnent les valeurs par défaut', () => {
  assert.deepEqual(preferences.lire(fsMemoire({ [FICHIER]: '{pas du json' }), FICHIER), preferences.DEFAUTS);
  const systemeFichiers = fsMemoire({ [FICHIER]: JSON.stringify({ notificationsPoste: 'non', demarrageSession: 1, autre: true }) });
  assert.deepEqual(preferences.lire(systemeFichiers, FICHIER), preferences.DEFAUTS);
});

test('NOT-04 : couper les notifications du poste est enregistré puis relu', () => {
  const systemeFichiers = fsMemoire();
  const nouveaux = preferences.fusionner(preferences.DEFAUTS, { notificationsPoste: false });
  preferences.ecrire(systemeFichiers, FICHIER, nouveaux);
  assert.deepEqual(preferences.lire(systemeFichiers, FICHIER), { notificationsPoste: false, demarrageSession: false });
  assert.ok(!systemeFichiers.fichiers.has(`${FICHIER}.tmp`));
});

test('une demande sans clé valide est refusée ; les clés inconnues sont ignorées', () => {
  assert.equal(preferences.fusionner(preferences.DEFAUTS, {}), undefined);
  assert.equal(preferences.fusionner(preferences.DEFAUTS, { notificationsPoste: 'false' }), undefined);
  assert.equal(preferences.fusionner(preferences.DEFAUTS, null), undefined);
  assert.deepEqual(
    preferences.fusionner(preferences.DEFAUTS, { demarrageSession: true, __proto__: { x: 1 }, admin: true }),
    { notificationsPoste: true, demarrageSession: true },
  );
});

const EMBALLES = { apiUrl: 'https://argos.exemple.fr', oidcUrl: 'https://auth.exemple.fr/realms/argos' };

test('NOT-07-S3 : les adresses emballées sont recopiées dans les réglages, puis relues', () => {
  const systemeFichiers = fsMemoire();
  const avecAdresses = preferences.conserverAdresses(preferences.DEFAUTS, EMBALLES);
  assert.deepEqual(avecAdresses, { ...preferences.DEFAUTS, ...EMBALLES });
  preferences.ecrire(systemeFichiers, FICHIER, avecAdresses);
  assert.deepEqual(preferences.lire(systemeFichiers, FICHIER), { ...preferences.DEFAUTS, ...EMBALLES });
});

test('NOT-07-S3 : sans emballage, ou adresses déjà conservées, rien n’est à réécrire', () => {
  assert.equal(preferences.conserverAdresses(preferences.DEFAUTS, undefined), undefined);
  assert.equal(preferences.conserverAdresses({ ...preferences.DEFAUTS, ...EMBALLES }, EMBALLES), undefined);
  assert.equal(preferences.conserverAdresses(preferences.DEFAUTS, { apiUrl: 'pas une url' }), undefined);
});

test('une adresse conservée invalide est retirée à la lecture', () => {
  const systemeFichiers = fsMemoire({ [FICHIER]: JSON.stringify({ apiUrl: 'file:///etc/passwd', oidcUrl: EMBALLES.oidcUrl }) });
  assert.deepEqual(preferences.lire(systemeFichiers, FICHIER), { ...preferences.DEFAUTS, oidcUrl: EMBALLES.oidcUrl });
});

test('l’IHM ne peut pas modifier les adresses : fusionner les garde et ignore celles demandées', () => {
  const actuels = { ...preferences.DEFAUTS, ...EMBALLES };
  assert.deepEqual(
    preferences.fusionner(actuels, { notificationsPoste: false, apiUrl: 'https://piege.exemple' }),
    { ...actuels, notificationsPoste: false },
  );
  assert.equal(preferences.fusionner(actuels, { apiUrl: 'https://piege.exemple' }), undefined);
});

test('AFF-12 : le thème du compte est gardé puis relu ; une valeur inconnue est refusée et retirée à la lecture', () => {
  const systemeFichiers = fsMemoire();
  const sombre = preferences.avecTheme(preferences.lire(systemeFichiers, FICHIER), 'SOMBRE');
  assert.equal(sombre?.theme, 'SOMBRE');
  preferences.ecrire(systemeFichiers, FICHIER, sombre);
  assert.equal(preferences.lire(systemeFichiers, FICHIER).theme, 'SOMBRE');
  assert.equal(preferences.avecTheme(sombre, 'SOMBRE'), undefined, 'thème inchangé : rien à écrire');
  for (const refuse of ['NOIR', 'sombre', '', undefined, 3]) {
    assert.equal(preferences.avecTheme(sombre, refuse), undefined);
  }
  assert.equal(preferences.normaliser({ theme: 'NOIR' }).theme, undefined);
  assert.equal(preferences.fusionner(sombre, { theme: 'CLAIR', notificationsPoste: false })?.theme, 'SOMBRE',
    'les réglages booléens ne changent pas le thème');
  assert.deepEqual(preferences.THEMES, ['SYSTEME', 'CLAIR', 'SOMBRE']);
});
