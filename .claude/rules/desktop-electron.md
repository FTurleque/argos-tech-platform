---
paths:
  - "argos-desktop/**"
  - ".github/workflows/publication-desktop.yml"
---

# Client desktop Electron (argos-desktop)

Références : ADR-0022, ADR-0042, ADR-0047, ADR-0048.

- Frontière de sécurité : `contextIsolation` et `sandbox` actifs, `nodeIntegration` désactivé ; le préchargement n'expose que des fonctions précises, jamais `ipcRenderer`.
- Le processus principal traite tout argument reçu par IPC comme non fiable et le valide ; les noms de canaux sont partagés avec `src/preload.js` (`src/canaux.js`).
- La CSP n'ajoute que le serveur et l'émetteur résolus à l'exécution ; la même valeur sert aux appels et à la CSP.
- `shell.openExternal` : adresses construites ou contrôlées par le processus principal. Lien ouvert par la page (navigation ou nouvelle fenêtre) : tout `http` ou `https`, sans restriction d'hôte (`isExternalWebUrl`, `src/fenetre.js`). Autorisation OIDC : adresse reconstruite depuis l'émetteur configuré, `http` admis, PKCE et redirection locale contrôlés (`urlAutorisationSure`, `src/connexion.js`). Annonce de version : adresse `https` de la release (`adresseRelease`, `src/mise-a-jour.js`).
- Mise à jour : annonce seulement, sans téléchargement ni installation (ADR-0048).
- Pas de `return null` interne : collection vide, objet explicite (`{ trouvee: false }`) ou `undefined`. Le contrat IPC vers l'IHM garde `null`, converti au point d'envoi.
- JavaScript CommonJS annoté en JSDoc, `tsc --checkJs` strict, sans `// @ts-ignore`.
- Une notification du poste ne reprend ni titre de signal ni nom de projet.
- Les tests remplacent `electron` par un double (`test/electron-factice.js`).
- Vérification : `npm --prefix argos-desktop run check`.
