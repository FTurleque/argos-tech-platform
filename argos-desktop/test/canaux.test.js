'use strict';
// Canaux du processus principal (canaux.js, notifier-sur-le-poste) : seuls les messages de la
// fenêtre principale sont traités ; les valeurs reçues sont bornées.
const test = require('node:test');
const assert = require('node:assert/strict');
const {
  CANAUX, bornerNotification, depuisFenetre, afficherFenetre, ouvrirAlerte, enregistrerCanaux,
} = require('../src/canaux');
const { creerBus, creerFenetre } = require('./electron-factice');

const ID_ALERTE = '3f2b8c1e-4d5a-4b6c-8d7e-9f0a1b2c3d4e';

function installer() {
  const bus = creerBus();
  const fenetre = creerFenetre(bus.webContents);
  const etat = { alertes: [], compteurs: [], demandes: [], notifications: [], connexions: [], themes: [] };
  const connexion = {
    preparer: async () => { etat.connexions.push('preparer'); return 'http://127.0.0.1:50123/argos/retour'; },
    autoriser: async (url) => { etat.connexions.push(url); return '?code=c&state=s'; },
  };
  const poste = {
    alerte: (alerte) => { etat.alertes.push(alerte); return { affichee: true }; },
    definirCompteur: (nombre) => { etat.compteurs.push(nombre); return Number.isInteger(nombre) && nombre >= 0; },
    changerReglages: (demande) => { etat.demandes.push(demande); return demande?.notificationsPoste === false ? demande : undefined; },
  };
  enregistrerCanaux(bus.ipcMain, {
    connexion,
    fenetre: () => fenetre,
    poste,
    notifier: (notification) => { etat.notifications.push(notification); return true; },
    vueReglages: () => ({ notificationsPoste: true, demarrageSession: false, demarrageSessionDisponible: true }),
    changerTheme: (theme) => { etat.themes.push(theme); return theme === 'SOMBRE'; },
  });
  return { bus, fenetre, etat };
}

test('les huit canaux d’appel de l’IHM sont déclarés', () => {
  const { bus } = installer();
  assert.deepEqual([...bus.gestionnaires.keys()].sort(), [
    CANAUX.ALERTE, CANAUX.COMPTEUR, CANAUX.NOTIFIER, CANAUX.REGLAGES_ECRIRE, CANAUX.REGLAGES_LIRE,
    CANAUX.CONNEXION_PREPARER, CANAUX.CONNEXION_AUTORISER, CANAUX.THEME,
  ].sort());
});

test('AFF-12 : le thème n’est transmis au poste que depuis la fenêtre principale', async () => {
  const { bus, etat } = installer();
  assert.equal(await bus.invoquer(CANAUX.THEME, 'SOMBRE', {}), false);
  assert.deepEqual(etat.themes, []);
  assert.equal(await bus.invoquer(CANAUX.THEME, 'SOMBRE'), true);
  assert.equal(await bus.invoquer(CANAUX.THEME, 'NOIR'), false);
  assert.deepEqual(etat.themes, ['SOMBRE', 'NOIR']);
});

test('ACC-10 : la connexion n’est ouverte que pour la fenêtre principale, avec une URL texte', async () => {
  const { bus, etat } = installer();
  const intrus = {};
  assert.equal(await bus.invoquer(CANAUX.CONNEXION_PREPARER, undefined, intrus), null);
  assert.equal(await bus.invoquer(CANAUX.CONNEXION_AUTORISER, 'http://kc/auth', intrus), null);
  assert.equal(await bus.invoquer(CANAUX.CONNEXION_AUTORISER, { url: 'x' }), null);
  assert.deepEqual(etat.connexions, []);
  assert.equal(await bus.invoquer(CANAUX.CONNEXION_PREPARER), 'http://127.0.0.1:50123/argos/retour');
  assert.equal(await bus.invoquer(CANAUX.CONNEXION_AUTORISER, 'http://kc/auth'), '?code=c&state=s');
  assert.deepEqual(etat.connexions, ['preparer', 'http://kc/auth']);
});

test('un message qui ne vient pas de la fenêtre principale est refusé sans effet', async () => {
  const { bus, etat } = installer();
  const intrus = {};
  assert.equal(await bus.invoquer(CANAUX.ALERTE, { id: ID_ALERTE, gravite: 'HIGH', projets: 1 }, intrus), false);
  assert.equal(await bus.invoquer(CANAUX.COMPTEUR, 3, intrus), false);
  assert.equal(await bus.invoquer(CANAUX.NOTIFIER, { title: 't' }, intrus), false);
  assert.equal(await bus.invoquer(CANAUX.REGLAGES_LIRE, undefined, intrus), null);
  assert.equal(await bus.invoquer(CANAUX.REGLAGES_ECRIRE, { notificationsPoste: false }, intrus), null);
  assert.equal(await bus.invoquer(CANAUX.THEME, 'SOMBRE', intrus), false);
  assert.deepEqual(etat, { alertes: [], compteurs: [], demandes: [], notifications: [], connexions: [], themes: [] });
});

test('sans fenêtre principale, aucun message n’est accepté', () => {
  assert.equal(depuisFenetre(null, { sender: {} }), false);
  assert.equal(depuisFenetre(creerFenetre({}), undefined), false);
});

test('NOT-01 / NOT-03 : alerte et compteur sont transmis au comportement du poste', async () => {
  const { bus, etat } = installer();
  assert.equal(await bus.invoquer(CANAUX.ALERTE, { id: ID_ALERTE, gravite: 'HIGH', projets: 1 }), true);
  assert.equal(await bus.invoquer(CANAUX.COMPTEUR, 3), true);
  assert.equal(await bus.invoquer(CANAUX.COMPTEUR, -1), false);
  assert.deepEqual(etat.alertes, [{ id: ID_ALERTE, gravite: 'HIGH', projets: 1 }]);
  assert.deepEqual(etat.compteurs, [3, -1]);
});

test('NOT-04 : réglages lus, modifiés ou refusés', async () => {
  const { bus } = installer();
  assert.deepEqual(await bus.invoquer(CANAUX.REGLAGES_LIRE), {
    notificationsPoste: true, demarrageSession: false, demarrageSessionDisponible: true,
  });
  assert.ok(await bus.invoquer(CANAUX.REGLAGES_ECRIRE, { notificationsPoste: false }));
  assert.equal(await bus.invoquer(CANAUX.REGLAGES_ECRIRE, { notificationsPoste: 'oui' }), null);
});

test('notification libre : titre obligatoire, titre et corps bornés', async () => {
  const { bus, etat } = installer();
  assert.equal(await bus.invoquer(CANAUX.NOTIFIER, { title: '', body: 'x' }), false);
  assert.equal(await bus.invoquer(CANAUX.NOTIFIER, { title: 'T'.repeat(500), body: 'C'.repeat(900) }), true);
  assert.equal(etat.notifications[0].title.length, 120);
  assert.equal(etat.notifications[0].body.length, 400);
  assert.equal(bornerNotification({ title: 42 }), null);
  assert.deepEqual(bornerNotification({ title: 'T' }), { title: 'T', body: '' });
});

test('NOT-02-S1 : ouvrir une alerte remet au premier plan la fenêtre masquée ou réduite, sur cette alerte', () => {
  const bus = creerBus();
  const fenetre = creerFenetre(bus.webContents, { visible: false, reduite: true });
  ouvrirAlerte(fenetre, ID_ALERTE);
  assert.equal(fenetre.reduite, false);
  assert.equal(fenetre.visible, true);
  assert.equal(fenetre.auPremierPlan, true);
  assert.deepEqual(bus.webContents.envoyes, [{ canal: CANAUX.OUVRIR_ALERTE, valeur: ID_ALERTE }]);
  assert.doesNotThrow(() => { ouvrirAlerte(null, ID_ALERTE); afficherFenetre(null); });
});
