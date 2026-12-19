'use strict';
// Pont minimal entre l'IHM et le processus principal (ARCH-0061, changement notifier-sur-le-poste).
// L'IHM n'a pas accès à Node.js : elle ne voit que window.argosDesktop, limité aux notifications,
// au compteur de la zone de notification, aux réglages du poste, à l'ouverture de la connexion
// OIDC dans le navigateur du système (connecter-ihm-oidc) et au thème du compte (AFF-12). Seules des valeurs simples
// traversent le pont ; aucun objet de l'IHM n'est transmis tel quel.
// Preload sandboxé : seul le module electron peut être chargé ; les noms de canaux et les préfixes
// des arguments d'adresse sont donc écrits ici et doivent rester ceux de canaux.js et de fenetre.js
// (vérifié par test/preload.test.js).

const { contextBridge, ipcRenderer } = require('electron');

/**
 * Formes attendues de l'IHM (argos-ui/src/env.d.ts) ; toute valeur est quand même convertie en type simple.
 * @typedef {{id?: string, gravite?: string | null, projets?: number} | null | undefined} AlerteTransmise
 * @typedef {{notificationsPoste?: unknown, demarrageSession?: unknown} | null | undefined} ReglagesTransmis
 */

/**
 * Valeur d'un argument `--prefixe=valeur` ajouté au processus de la page par le processus principal,
 * ou chaîne vide s'il est absent.
 * @param {string} prefixe
 */
function argumentDeLancement(prefixe) {
  const trouve = process.argv.find((argument) => argument.startsWith(prefixe));
  return trouve === undefined ? '' : trouve.slice(prefixe.length);
}

/**
 * Abonne `callback` au canal et renvoie de quoi se désabonner.
 * @param {string} canal
 * @param {((valeur: any) => void) | null | undefined} callback
 * @returns {() => void}
 */
function ecouter(canal, callback) {
  if (typeof callback !== 'function') return () => {};
  /** @type {(event: unknown, valeur: unknown) => void} */
  const listener = (_event, valeur) => callback(valeur);
  ipcRenderer.on(canal, listener);
  return () => ipcRenderer.removeListener(canal, listener);
}

contextBridge.exposeInMainWorld('argosDesktop', {
  platform: process.platform,
  /**
   * Adresses du serveur ARGOS et de l'émetteur OIDC résolues par le processus principal pour ce poste,
   * les mêmes que celles de la politique de sécurité du contenu (NOT-07). Lecture seule.
   */
  serveur: Object.freeze({
    apiUrl: argumentDeLancement('--argos-api-url='),
    oidcUrl: argumentDeLancement('--argos-oidc-url='),
  }),
  /** Affiche une notification système. Renvoie true si elle a pu être affichée. */
  notify: (/** @type {unknown} */ title, /** @type {unknown} */ body) => ipcRenderer.invoke('argos:notify', { title, body }),
  /**
   * Notifie une alerte : seuls son identifiant, sa gravité et son nombre de projets sont transmis ;
   * le processus principal construit le texte affiché, sous un titre générique (NOT-05).
   */
  notifyAlert: (/** @type {AlerteTransmise} */ alerte) => ipcRenderer.invoke('argos:alert', {
    id: String(alerte?.id ?? ''),
    gravite: alerte?.gravite == null ? null : String(alerte.gravite),
    projets: Number(alerte?.projets),
  }),
  /** Nombre d'alertes ouvertes affiché dans la zone de notification (NOT-03). */
  setAlertCount: (/** @type {unknown} */ nombre) => ipcRenderer.invoke('argos:alert-count', Number(nombre)),
  /** Appelé avec l'identifiant de l'alerte quand l'utilisateur clique sur sa notification (NOT-02). */
  onOpenAlert: (/** @type {unknown} */ callback) => ecouter(
    'argos:open-alert',
    typeof callback === 'function' ? (/** @type {unknown} */ id) => callback(String(id)) : null,
  ),
  /** Réglages du poste : notifications du poste (NOT-04) et démarrage avec la session (Q-2). */
  getSettings: () => ipcRenderer.invoke('argos:settings-get'),
  setSettings: (/** @type {ReglagesTransmis} */ reglages) => ipcRenderer.invoke('argos:settings-set', {
    notificationsPoste: reglages?.notificationsPoste,
    demarrageSession: reglages?.demarrageSession,
  }),
  /** Appelé quand les réglages changent depuis le menu de la zone de notification. */
  onSettingsChanged: (/** @type {unknown} */ callback) => ecouter(
    'argos:settings',
    typeof callback === 'function' ? /** @type {(valeur: unknown) => void} */ (callback) : null,
  ),
  /**
   * Connexion OIDC (connecter-ihm-oidc, ACC-10) : ouvre l'écoute locale 127.0.0.1 et renvoie
   * l'adresse de redirection, puis ouvre l'URL d'autorisation dans le navigateur du système et
   * renvoie la chaîne de requête du retour. Aucun jeton ne traverse le pont.
   */
  preparerConnexion: () => ipcRenderer.invoke('argos:login-prepare'),
  autoriserConnexion: (/** @type {string | null | undefined} */ url) => ipcRenderer.invoke('argos:login-authorize', String(url ?? '')),
  /**
   * Thème du compte (AFF-12) : `SYSTEME`, `CLAIR` ou `SOMBRE`, gardé par le poste pour ouvrir sa prochaine fenêtre dans
   * ce thème. Renvoie true s'il est admis ; une valeur qui n'est pas une chaîne part vide et se voit refusée.
   */
  setTheme: (/** @type {unknown} */ theme) => ipcRenderer.invoke('argos:theme', typeof theme === 'string' ? theme : ''),
});
