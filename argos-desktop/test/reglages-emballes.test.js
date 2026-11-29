'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const {
  resoudreReglages: resoudreDetail, adresseWebValide, adressesEmballees, API_URL_PAR_DEFAUT, OIDC_URL_PAR_DEFAUT, ORIGINES,
} = require('../src/reglages-emballes');

/** Adresses retenues seules, sans leur origine. */
function resoudreReglages(environnement, emballes, conserves) {
  const { apiUrl, oidcUrl } = resoudreDetail(environnement, emballes, conserves);
  return { apiUrl, oidcUrl };
}

const EMBALLES = { apiUrl: 'https://argos.exemple.fr', oidcUrl: 'https://auth.exemple.fr/realms/argos' };

test('sans variable ni réglage emballé, les valeurs par défaut du poste de développement s’appliquent', () => {
  assert.deepEqual(resoudreReglages({}, undefined), { apiUrl: API_URL_PAR_DEFAUT, oidcUrl: OIDC_URL_PAR_DEFAUT });
  assert.deepEqual(resoudreReglages({}, {}), { apiUrl: API_URL_PAR_DEFAUT, oidcUrl: OIDC_URL_PAR_DEFAUT });
});

test('les réglages emballés l’emportent sur les valeurs par défaut', () => {
  assert.deepEqual(resoudreReglages({}, EMBALLES), EMBALLES);
});

test('la variable d’environnement l’emporte sur le réglage emballé', () => {
  const environnement = { ARGOS_API_URL: 'http://nas:8080', ARGOS_OIDC_URL: 'http://nas:8180/realms/argos' };
  assert.deepEqual(resoudreReglages(environnement, EMBALLES), { apiUrl: 'http://nas:8080', oidcUrl: 'http://nas:8180/realms/argos' });
});

test('chaque réglage se résout seul : l’un emballé, l’autre par variable', () => {
  assert.deepEqual(
    resoudreReglages({ ARGOS_OIDC_URL: 'http://nas:8180/realms/argos' }, { apiUrl: EMBALLES.apiUrl }),
    { apiUrl: EMBALLES.apiUrl, oidcUrl: 'http://nas:8180/realms/argos' },
  );
});

test('une variable vide est ignorée', () => {
  assert.deepEqual(resoudreReglages({ ARGOS_API_URL: '', ARGOS_OIDC_URL: '' }, EMBALLES), EMBALLES);
});

test('le package.json livré déclare ses réglages sous le champ argos, lu par main.js', () => {
  const livre = require('../package.json');
  assert.ok(livre.argos === undefined || typeof livre.argos === 'object');
  const resolus = resoudreReglages({}, livre.argos);
  assert.match(resolus.apiUrl, /^https?:\/\//);
  assert.match(resolus.oidcUrl, /^https?:\/\//);
});

const CONSERVES = { apiUrl: 'https://argos.conserve.fr', oidcUrl: 'https://auth.conserve.fr/realms/argos' };

test('NOT-07-S3 : sans variable ni emballage, le réglage conservé sur le poste s’applique', () => {
  assert.deepEqual(resoudreReglages({}, undefined, CONSERVES), CONSERVES);
  assert.deepEqual(resoudreDetail({}, undefined, CONSERVES).origines, { apiUrl: ORIGINES.REGLAGE, oidcUrl: ORIGINES.REGLAGE });
});

test('NOT-07-S2 : variable, puis emballage, l’emportent sur le réglage conservé', () => {
  assert.deepEqual(resoudreReglages({}, EMBALLES, CONSERVES), EMBALLES);
  assert.deepEqual(resoudreReglages({ ARGOS_API_URL: 'http://nas:8080' }, undefined, CONSERVES), {
    apiUrl: 'http://nas:8080', oidcUrl: CONSERVES.oidcUrl,
  });
});

test('une adresse invalide est ignorée et signalée par sa clé et son origine, sans sa valeur', () => {
  const resultat = resoudreDetail({ ARGOS_API_URL: 'javascript:alert(1)' }, { oidcUrl: 'pas une url' }, CONSERVES);
  assert.equal(resultat.apiUrl, CONSERVES.apiUrl);
  assert.equal(resultat.oidcUrl, CONSERVES.oidcUrl);
  assert.deepEqual(resultat.invalides, [`apiUrl (${ORIGINES.VARIABLE})`, `oidcUrl (${ORIGINES.EMBALLAGE})`]);
  assert.ok(!resultat.invalides.join(' ').includes('javascript'));
});

test('l’origine de chaque adresse retenue est connue', () => {
  const resultat = resoudreDetail({ ARGOS_OIDC_URL: 'http://nas:8180/realms/argos' }, { apiUrl: EMBALLES.apiUrl });
  assert.deepEqual(resultat.origines, { apiUrl: ORIGINES.EMBALLAGE, oidcUrl: ORIGINES.VARIABLE });
  assert.deepEqual(resoudreDetail({}, undefined).origines, { apiUrl: ORIGINES.DEFAUT, oidcUrl: ORIGINES.DEFAUT });
});

test('adresses web : seules les URL http(s) absolues sont acceptées', () => {
  for (const valide of ['http://nas:8080', 'https://argos.exemple.fr/']) assert.equal(adresseWebValide(valide), true, valide);
  for (const invalide of ['', 'nas:8080', 'file:///etc/passwd', 'ftp://x', 42, null, undefined]) {
    assert.equal(adresseWebValide(invalide), false, String(invalide));
  }
});

test('adresses emballées à conserver : seules les clés connues et valides', () => {
  assert.deepEqual(adressesEmballees(undefined), {});
  assert.deepEqual(adressesEmballees({ apiUrl: EMBALLES.apiUrl, oidcUrl: 'x', autre: 'https://y' }), { apiUrl: EMBALLES.apiUrl });
});
