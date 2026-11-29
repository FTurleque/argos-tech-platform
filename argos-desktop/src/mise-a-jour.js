'use strict';
// Annonce des nouvelles versions du client desktop (NOT-08 ; AUD-SEC-33, AUD-DEP-15 ; décision du porteur du projet,
// 2026-11-29, Q-1 de securiser-publication-desktop). Au démarrage d'une application empaquetée sous Windows (installeur
// NSIS) ou Linux (AppImage), electron-updater cherche la dernière version publiée sur GitHub Releases. Il ne télécharge
// ni n'installe rien : les installeurs ne sont pas signés, et une empreinte servie par la même release ne prouve pas leur
// authenticité. Une version plus récente est annoncée par une notification qui ouvre, dans le navigateur, la page de sa
// release, construite ici à partir du dépôt de publication et de la version ; l'utilisateur y vérifie l'attestation de
// provenance de l'installeur (gh attestation verify) avant de l'installer lui-même. macOS : aucune recherche.
// ARGOS_MISE_A_JOUR=off désactive la recherche.

/** Variable d'environnement qui désactive la recherche de version quand elle vaut `off`. */
const VARIABLE_DESACTIVATION = 'ARGOS_MISE_A_JOUR';
const VALEUR_DESACTIVEE = 'off';
/** Plateformes où une version est publiée et donc recherchée. */
const PLATEFORMES_MISES_A_JOUR = new Set(['win32', 'linux']);
const TITRE_DISPONIBLE = 'Nouvelle version d’ARGOS disponible';
/** Dépôt et préfixe d'étiquette des releases ; identiques au bloc build.publish de package.json (vérifié par test). */
const DEPOT_PUBLICATION = Object.freeze({
  proprietaire: 'FTurleque',
  depot: 'argos-tech-platform',
  prefixeEtiquette: 'desktop-v',
});
// Version semver sans métadonnée de construction : seule forme admise dans l'adresse de la release.
const VERSION_SEMVER = /^\d+\.\d+\.\d+(?:-[0-9A-Za-z.-]+)?$/;

/**
 * @typedef {{title: string, body: string}} TexteNotification
 * @typedef {{version?: unknown}} InformationVersion
 * @typedef {{
 *   autoDownload: boolean,
 *   autoInstallOnAppQuit: boolean,
 *   on: (evenement: string, ecouteur: (valeur: any) => void) => unknown,
 *   checkForUpdates: () => unknown,
 * }} RechercheVersion partie d'electron-updater utilisée ici
 * @typedef {{
 *   consignerErreur: (...valeurs: unknown[]) => void,
 *   consignerInformation: (...valeurs: unknown[]) => void,
 * }} Journal
 */

/**
 * Texte de la notification d'une version disponible.
 * @param {string} version
 * @returns {TexteNotification}
 */
function texteVersionDisponible(version) {
  return {
    title: TITRE_DISPONIBLE,
    body: `La version ${version} est publiée. Cliquez pour ouvrir sa page et télécharger l’installeur.`,
  };
}

/**
 * Adresse de la page de release d'une version, ou undefined si la version n'a pas la forme attendue.
 * @param {unknown} version
 * @returns {string | undefined}
 */
function adresseRelease(version) {
  if (typeof version !== 'string' || !VERSION_SEMVER.test(version)) return undefined;
  const { proprietaire, depot, prefixeEtiquette } = DEPOT_PUBLICATION;
  return `https://github.com/${proprietaire}/${depot}/releases/tag/${prefixeEtiquette}${version}`;
}

/**
 * Message d'une erreur de recherche, quelle que soit sa forme.
 * @param {unknown} erreur
 */
function messageErreur(erreur) {
  return erreur instanceof Error ? erreur.message : String(erreur);
}

/**
 * Recherche et annonce des nouvelles versions.
 * @param {object} dependances
 * @param {boolean} dependances.estEmpaquete application installée (et non lancée depuis les sources)
 * @param {string} dependances.plateforme valeur de process.platform
 * @param {Record<string, string | undefined>} dependances.env variables d'environnement
 * @param {() => RechercheVersion} dependances.chargerMiseAJour renvoie l'autoUpdater d'electron-updater (chargé à la
 *   demande)
 * @param {(texte: TexteNotification, surClic: () => void) => void} dependances.notifier notification du poste
 * @param {(adresse: string) => unknown} dependances.ouvrirExterne ouverture dans le navigateur du système
 * @param {Journal} dependances.journal journal du processus principal
 */
function creerMiseAJour({ estEmpaquete, plateforme, env, chargerMiseAJour, notifier, ouvrirExterne, journal }) {
  const active = estEmpaquete && PLATEFORMES_MISES_A_JOUR.has(plateforme)
    && env[VARIABLE_DESACTIVATION] !== VALEUR_DESACTIVEE;

  /** @param {InformationVersion} information */
  function annoncer(information) {
    const adresse = adresseRelease(information?.version);
    if (adresse === undefined) {
      journal.consignerErreur('Version d’ARGOS annoncée illisible :', String(information?.version));
      return;
    }
    const version = /** @type {string} */ (information.version);
    journal.consignerInformation(`Version ${version} d’ARGOS disponible : ${adresse}`);
    notifier(texteVersionDisponible(version), () => ouvrirExterne(adresse));
  }

  return {
    active: () => active,
    /** Lance la recherche d'une version plus récente ; renvoie vrai si elle est lancée. */
    demarrer() {
      if (!active) return false;
      /** @type {RechercheVersion} */
      let miseAJour;
      try {
        miseAJour = chargerMiseAJour();
      } catch (erreur) {
        // Module absent ou incompatible : ARGOS démarre sans recherche de version.
        journal.consignerErreur('Recherche de version d’ARGOS indisponible :', messageErreur(erreur));
        return false;
      }
      // Recherche seule : aucun téléchargement, aucune installation (NOT-08-S1).
      miseAJour.autoDownload = false;
      miseAJour.autoInstallOnAppQuit = false;
      miseAJour.on('error', (erreur) => journal.consignerErreur('Recherche de version d’ARGOS impossible :', messageErreur(erreur)));
      miseAJour.on('update-available', annoncer);
      // Une erreur levée dès l'appel comme une promesse rejetée est journalisée sans interrompre ARGOS.
      Promise.resolve().then(() => miseAJour.checkForUpdates()).catch((erreur) => {
        journal.consignerErreur('Recherche de version d’ARGOS impossible :', messageErreur(erreur));
      });
      return true;
    },
  };
}

module.exports = {
  creerMiseAJour, texteVersionDisponible, adresseRelease, DEPOT_PUBLICATION, VARIABLE_DESACTIVATION,
};
