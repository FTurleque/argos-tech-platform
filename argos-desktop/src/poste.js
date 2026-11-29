'use strict';
// Comportement du poste pour les alertes (changement notifier-sur-le-poste : NOT-01 à NOT-05).
// Module sans dépendance directe à Electron : main.js lui fournit la fabrique de notifications,
// la zone de notification et la fenêtre ; les tests lui fournissent des doublures.
//
// Le processus principal n'appelle pas l'API et ne filtre aucune donnée : l'IHM lui transmet les
// alertes déjà reçues du serveur et le nombre d'alertes ouvertes.

const { validerAlerte, texteNotification, compteurValide, infobulle } = require('./notifications');
const { fusionner } = require('./preferences');

/**
 * @typedef {import('./preferences').ReglagesPoste} ReglagesPoste
 * @typedef {import('./notifications').AlerteValidee} AlerteValidee
 * @typedef {{on(evenement: string, ecouteur: () => void): unknown, show(): void}} NotificationPoste
 * @typedef {{
 *   notificationsSupportees: () => boolean,
 *   creerNotification: (options: {title: string, body: string}) => NotificationPoste,
 *   reglages: () => ReglagesPoste,
 *   enregistrerReglages: (reglages: ReglagesPoste) => void,
 *   afficherCompteur: (nombre: number) => void,
 *   ouvrirAlerte: (id: string) => void,
 *   demarrageDisponible?: boolean,
 * }} DependancesPoste
 */

/**
 * Raison du refus d'afficher l'alerte validée, ou undefined si elle peut être affichée.
 * @param {DependancesPoste} dependances
 */
function raisonRefus(dependances) {
  if (!dependances.reglages().notificationsPoste) return 'COUPEES';
  return dependances.notificationsSupportees() ? undefined : 'NON_SUPPORTEES';
}

/**
 * Affiche la notification de l'alerte validée et garde sa référence dans `enCours` jusqu'au clic,
 * à la fermeture ou à l'échec (sinon le ramasse-miettes peut détruire l'objet et le clic est perdu).
 * @param {DependancesPoste} dependances
 * @param {Set<NotificationPoste>} enCours
 * @param {AlerteValidee} valide
 */
function afficherNotification(dependances, enCours, valide) {
  const notification = dependances.creerNotification(texteNotification(valide));
  enCours.add(notification);
  const liberer = () => enCours.delete(notification);
  notification.on('click', () => {
    liberer();
    dependances.ouvrirAlerte(valide.id);
  });
  notification.on('close', liberer);
  notification.on('failed', liberer);
  notification.show();
}

/**
 * Demande sans la clé demarrageSession quand l'option n'existe pas sur ce système.
 * @param {unknown} demande
 * @param {boolean | undefined} demarrageDisponible
 * @returns {unknown}
 */
function sansDemarrageIndisponible(demande, demarrageDisponible) {
  if (demarrageDisponible !== false || !demande || typeof demande !== 'object') return demande;
  // Option indisponible sur ce système : la clé est ignorée et le réglage reste désactivé.
  const reste = { .../** @type {Record<string, unknown>} */ (demande) };
  delete reste.demarrageSession;
  return reste;
}

/**
 * Modification des réglages du poste ; renvoie les réglages appliqués, ou undefined si refusée.
 * Le canal IPC des réglages (canaux.js) répond alors null à l'IHM.
 * @param {DependancesPoste} dependances
 * @param {unknown} demande
 * @returns {ReglagesPoste | undefined}
 */
function appliquerReglages(dependances, demande) {
  const filtree = sansDemarrageIndisponible(demande, dependances.demarrageDisponible);
  const nouveaux = fusionner(dependances.reglages(), filtree);
  if (!nouveaux) return undefined;
  if (dependances.demarrageDisponible === false) nouveaux.demarrageSession = false;
  dependances.enregistrerReglages(nouveaux);
  return nouveaux;
}

/**
 * Comportement du poste. Dépendances : `notificationsSupportees` (le système sait afficher une notification),
 * `creerNotification`, `reglages` (réglages courants), `enregistrerReglages` (persiste et applique),
 * `afficherCompteur` (zone de notification), `ouvrirAlerte` (fenêtre au premier plan sur l'alerte),
 * `demarrageDisponible` (faux là où le démarrage avec la session n'existe pas).
 * @param {DependancesPoste} dependances
 */
function creerPoste(dependances) {
  let compteur = 0;
  /** @type {Set<NotificationPoste>} Notifications affichées qui peuvent encore être cliquées. */
  const enCours = new Set();

  /**
   * Notification d'une alerte (NOT-01, NOT-02, NOT-04, NOT-05).
   * @param {unknown} payload
   * @returns {{affichee: boolean, raison?: string}}
   */
  function alerte(payload) {
    const valide = validerAlerte(payload);
    if (!valide) return { affichee: false, raison: 'INVALIDE' };
    const raison = raisonRefus(dependances);
    if (raison) return { affichee: false, raison };
    afficherNotification(dependances, enCours, valide);
    return { affichee: true };
  }

  /**
   * Nombre d'alertes ouvertes affiché dans la zone de notification (NOT-03).
   * @param {unknown} nombre
   */
  function definirCompteur(nombre) {
    const valide = compteurValide(nombre);
    if (valide === undefined) return false;
    compteur = valide;
    dependances.afficherCompteur(compteur);
    return true;
  }

  return {
    alerte,
    definirCompteur,
    /** @param {unknown} demande */
    changerReglages: (demande) => appliquerReglages(dependances, demande),
    compteur: () => compteur,
    infobulle: () => infobulle(compteur),
    notificationsEnCours: () => enCours.size,
  };
}

module.exports = { creerPoste };
