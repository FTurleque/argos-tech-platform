// Contrôle des fusibles Electron du binaire publié (NOT-11-S4, S5 ; arc42 §8.11) : RunAsNode,
// EnableNodeOptionsEnvironmentVariable et EnableNodeCliInspectArguments doivent être désactivés, sans quoi le client
// installé servirait d'interpréteur Node.js, accepterait `NODE_OPTIONS` ou ouvrirait un inspecteur.
// Un binaire dont les fusibles sont illisibles (sentinelle absente, fil trop court) échoue comme un fusible actif.
// Usage : node scripts/verifier-fusibles.mjs <binaire> [<binaire>…]
// Code de sortie : 0 sans sortie si tous les binaires sont conformes ; 1 avec la liste des écarts sur la sortie
// d'erreur ; 2 si aucun binaire n'est donné.
import { basename } from 'node:path';
import { pathToFileURL } from 'node:url';
import fusibles from '@electron/fuses';

const { FuseV1Options, getCurrentFuseWire } = fusibles;

const CODE_ECHEC = 1;
const CODE_USAGE = 2;
// États d'un fusible dans le fil (`FuseState` de @electron/fuses, non exporté par le paquet) : codes ASCII de « 0 » et « 1 ».
const ETAT_DESACTIVE = 48;
const ETAT_ACTIF = 49;
/** Fusibles qui doivent être désactivés, nommés par leur option de `@electron/fuses`. */
const FUSIBLES_A_DESACTIVER = [
  FuseV1Options.RunAsNode,
  FuseV1Options.EnableNodeOptionsEnvironmentVariable,
  FuseV1Options.EnableNodeCliInspectArguments,
];

/**
 * Écart d'un fusible : actif, ou d'un état autre que désactivé (supprimé, inconnu, absent du fil).
 * @param {string} nom
 * @param {number | undefined} etat
 * @returns {string}
 */
function ecartFusible(nom, etat) {
  return etat === ETAT_ACTIF ? `fusible ${nom} actif` : `fusible ${nom} dans un état inattendu (${etat})`;
}

/**
 * Écarts d'un binaire : un message par fusible à désactiver qui ne l'est pas, ou un seul si les fusibles sont illisibles.
 * @param {string} chemin
 * @returns {Promise<string[]>}
 */
async function ecartsDuBinaire(chemin) {
  let fil;
  try {
    fil = await getCurrentFuseWire(chemin);
  } catch (error_) {
    const cause = error_ instanceof Error ? error_.message : String(error_);
    return [`fusibles illisibles (${cause})`];
  }
  const etats = /** @type {Record<number, number | undefined>} */ (fil);
  if (FUSIBLES_A_DESACTIVER.some((fusible) => etats[fusible] === undefined)) {
    return ['fusibles illisibles (fil trop court pour porter les trois fusibles)'];
  }
  return FUSIBLES_A_DESACTIVER
    .filter((fusible) => etats[fusible] !== ETAT_DESACTIVE)
    .map((fusible) => ecartFusible(FuseV1Options[fusible], etats[fusible]));
}

/**
 * Contrôle chaque binaire et renvoie les lignes d'écart, chacune préfixée du nom du binaire.
 * @param {string[]} chemins
 * @returns {Promise<string[]>}
 */
export async function verifierFusibles(chemins) {
  const lignes = [];
  for (const chemin of chemins) {
    for (const ecart of await ecartsDuBinaire(chemin)) lignes.push(`${basename(chemin)} : ${ecart}`);
  }
  return lignes;
}

if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href) {
  const chemins = process.argv.slice(2);
  if (chemins.length === 0) {
    console.error('Usage : node scripts/verifier-fusibles.mjs <binaire> [<binaire>…]');
    process.exit(CODE_USAGE);
  }
  const ecarts = await verifierFusibles(chemins);
  for (const ecart of ecarts) console.error(ecart);
  if (ecarts.length > 0) process.exit(CODE_ECHEC);
}
