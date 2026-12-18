'use strict';
// Contrôle des fusibles du binaire publié (scripts/verifier-fusibles.mjs, NOT-11-S4, S5, INV-2) sur des binaires
// factices : une sentinelle de fusibles suivie de la version du fil, de sa longueur et d'un octet d'état par fusible.
const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const systemeExploitation = require('node:os');
const systemeFichiers = require('node:fs');
const { spawnSync } = require('node:child_process');

const SCRIPT = path.join(__dirname, '..', 'scripts', 'verifier-fusibles.mjs');
const SENTINELLE = 'dL7pKGdnNz796PbbjQWNKmHXBZaB9tsX';
const DESACTIVE = 48;
const ACTIVE = 49;
const SUPPRIME = 114;
const VERSION_FIL = 1;
// Ordre du fil V1 : RunAsNode, EnableCookieEncryption, EnableNodeOptionsEnvironmentVariable, EnableNodeCliInspectArguments,
// puis les quatre fusibles que le changement ne touche pas.
const FIL_DESACTIVE = [DESACTIVE, ACTIVE, DESACTIVE, DESACTIVE, DESACTIVE, DESACTIVE, DESACTIVE, DESACTIVE];
const CODE_SUCCES = 0;
const CODE_ECHEC = 1;
const CODE_USAGE = 2;

const dossier = systemeFichiers.mkdtempSync(path.join(systemeExploitation.tmpdir(), 'argos-fusibles-'));
test.after(() => systemeFichiers.rmSync(dossier, { recursive: true, force: true }));

/** Écrit un binaire factice : du bruit, la sentinelle, la version du fil, sa longueur et les états ; renvoie son chemin. */
function binaire(nom, etats, { sentinelle = true } = {}) {
  const chemin = path.join(dossier, nom);
  const corps = sentinelle
    ? Buffer.concat([Buffer.from('MZ-bruit-'), Buffer.from(SENTINELLE), Buffer.from([VERSION_FIL, etats.length, ...etats]), Buffer.from('-suite')])
    : Buffer.from('MZ-bruit-sans-fusibles');
  systemeFichiers.writeFileSync(chemin, corps);
  return chemin;
}

/** Remplace l'état d'un fusible du fil. */
function avec(etats, index, etat) {
  return etats.map((courant, position) => (position === index ? etat : courant));
}

function lancer(...arguments_) {
  const resultat = spawnSync(process.execPath, [SCRIPT, ...arguments_], { encoding: 'utf8' });
  return { code: resultat.status, sortie: resultat.stdout, erreur: resultat.stderr };
}

test('NOT-11-S5 : trois fusibles désactivés, succès sans sortie', () => {
  const resultat = lancer(binaire('sain.bin', FIL_DESACTIVE));
  assert.equal(resultat.code, CODE_SUCCES);
  assert.equal(resultat.sortie, '');
  assert.equal(resultat.erreur, '');
});

test('NOT-11-S5 : un fusible actif fait échouer le contrôle et nomme le binaire et le fusible', () => {
  const cas = [['RunAsNode', 0], ['EnableNodeOptionsEnvironmentVariable', 2], ['EnableNodeCliInspectArguments', 3]];
  for (const [fusible, index] of cas) {
    const chemin = binaire(`actif-${fusible}.bin`, avec(FIL_DESACTIVE, index, ACTIVE));
    const resultat = lancer(chemin);
    assert.equal(resultat.code, CODE_ECHEC, fusible);
    assert.match(resultat.erreur, new RegExp(fusible), fusible);
    assert.ok(resultat.erreur.includes(path.basename(chemin)), fusible);
    assert.equal(resultat.sortie, '');
  }
});

test('NOT-11-S5 : un fusible que ces trois ne couvrent pas n’influence pas le résultat', () => {
  assert.equal(lancer(binaire('cookies.bin', avec(FIL_DESACTIVE, 1, ACTIVE))).code, CODE_SUCCES);
});

test('NOT-11-S5 : un fusible supprimé ou d’état inconnu est refusé comme un fusible actif', () => {
  for (const etat of [SUPPRIME, 7]) {
    const resultat = lancer(binaire(`etat-${etat}.bin`, avec(FIL_DESACTIVE, 0, etat)));
    assert.equal(resultat.code, CODE_ECHEC, `état ${etat}`);
    assert.match(resultat.erreur, /RunAsNode/);
  }
});

test('NOT-11-S5 : sans sentinelle, les fusibles sont illisibles et le contrôle échoue', () => {
  const chemin = binaire('sans-sentinelle.bin', [], { sentinelle: false });
  const resultat = lancer(chemin);
  assert.equal(resultat.code, CODE_ECHEC);
  assert.ok(resultat.erreur.includes(path.basename(chemin)));
  assert.match(resultat.erreur, /illisibles/);
});

test('NOT-11-S5 : un fil trop court pour porter les trois fusibles est illisible', () => {
  const resultat = lancer(binaire('fil-court.bin', [DESACTIVE, DESACTIVE]));
  assert.equal(resultat.code, CODE_ECHEC);
  assert.match(resultat.erreur, /illisibles/);
});

test('NOT-11-S5 : un binaire absent fait échouer le contrôle', () => {
  const resultat = lancer(path.join(dossier, 'absent.bin'));
  assert.equal(resultat.code, CODE_ECHEC);
  assert.match(resultat.erreur, /absent\.bin/);
});

test('plusieurs binaires : tous sont contrôlés et chaque échec est nommé', () => {
  const sain = binaire('sain-2.bin', FIL_DESACTIVE);
  const fautif = binaire('fautif.bin', avec(FIL_DESACTIVE, 3, ACTIVE));
  const resultat = lancer(fautif, sain, binaire('sans-sentinelle-2.bin', [], { sentinelle: false }));
  assert.equal(resultat.code, CODE_ECHEC);
  assert.match(resultat.erreur, /fautif\.bin.*EnableNodeCliInspectArguments/);
  assert.match(resultat.erreur, /sans-sentinelle-2\.bin/);
  assert.equal(resultat.erreur.includes('sain-2.bin'), false);
});

test('aucun binaire donné : erreur d’usage', () => {
  const resultat = lancer();
  assert.equal(resultat.code, CODE_USAGE);
  assert.match(resultat.erreur, /Usage/);
});
