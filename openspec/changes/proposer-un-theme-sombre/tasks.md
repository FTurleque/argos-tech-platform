# Tâches : proposer un thème clair ou sombre

Le bouton se pose dans la barre du changement `refondre-navigation-et-pages`. Migration réservée : V56, à revérifier par `node .claude/scripts/numeros-libres.mjs` avant le développement.

## 1. Serveur

- [x] 1.1 Migration V56 : colonne `theme` des préférences — couvre AFF-12 — vérification : migration appliquée par les tests d'intégration ; `MigrationV56Test` passe
- [x] 1.2 `theme`, `themeChoisi`, `PUT /api/v1/preferences/theme`, refus d'une valeur inconnue — couvre AFF-12-S1, AFF-12-S5 — vérification : test de la ressource des préférences ; `ContratClientIhmTest` passe — `PreferencesThemeTest`, `MatriceRolesTest`, `ContratClientIhmTest` passent

## 2. IHM

- [x] 2.1 Variables CSS du cadre, attribut `data-theme`, script de démarrage, suivi de `prefers-color-scheme` — couvre AFF-12-S2 — vérification : Vitest — `argos-ui/tests/vues/theme.spec.ts`, `argos-ui/tests/demarrage.test.mjs`, `argos-ui/tests/theme-cadre.test.mjs` passent
- [x] 2.2 Palettes sombres des quatre mises en page et contrôle de contraste des deux variantes — couvre AFF-12-S3 — vérification : test de `contraste.ts`, E2E axe en sombre — `argos-ui/tests/contrastes.test.mjs` et banc `e2e/accessibilite/mises-en-page.spec.ts` (« AFF-12-S3 », quatre mises en page) passent
- [x] 2.3 Bouton de la barre et choix dans « Mise en page » — couvre AFF-12-S1, AFF-12-S4 — vérification : Vitest — `argos-ui/tests/vues/bouton-theme.spec.ts` et `argos-ui/tests/vues/affichage.spec.ts` passent

## 3. Desktop

- [x] 3.1 Couleur de fond et `nativeTheme` au démarrage selon le dernier thème connu — couvre AFF-12-S1 — vérification : `npm --prefix argos-desktop run check` — passe (`test/main.test.js`, `test/fenetre.test.js`, `test/canaux.test.js`, `test/preload.test.js`, `test/preferences.test.js`)

## 4. Documentation

- [x] 4.1 Fiche `affichage-personnalise`, arc42 §8.7, guide intégré — vérification : `node scripts/verifier-docs.mjs` passe — fiche [`affichage-personnalise`](/docs/specifications/affichage-personnalise.md), arc42 §8.7 (V56), rubrique « Mise en page » de `argos-ui/src/contenu/guide-rubriques.json`

## Décisions prises pendant le développement

Session pilotée : décisions réversibles prises sans le porteur, à confirmer au coordinateur.

- D-1 — Le script de démarrage est un fichier de l'origine (`argos-ui/public/theme-initial.js`), chargé de façon bloquante dans l'en-tête de `argos-ui/index.html`, et non un script en ligne : la politique de sécurité du contenu du desktop (`script-src 'self'`, `argos-desktop/src/ui-protocol.js`) refuse tout script en ligne. Même effet : l'attribut est posé avant le premier rendu.
- D-2 — Les variables des palettes valent `light-dark(claire, sombre)` (`couleursSelonTheme` de `argos-ui/src/mises-en-page/contraste.ts`) : la propriété `color-scheme`, posée par l'attribut `data-theme` dans `argos-ui/src/assets/theme.css`, choisit la variante, sans toucher aux composants des mises en page.
- D-3 — Le desktop garde le dernier thème transmis par l'IHM (`theme` de `reglages-poste.json`) et l'applique au thème natif (`nativeTheme.themeSource`) et au fond de la fenêtre ; la fin de session ne le transmet pas : sans session, le desktop suit ce dernier thème connu, que le thème natif fait voir à l'IHM comme celui du système.
- D-4 — Valeur refusée : seules les valeurs exactes `SYSTEME`, `CLAIR` et `SOMBRE` sont admises (une minuscule est refusée, AFF-12-S5), à la différence de `contenu` et `presentation` qui ignorent la casse.
- D-5 — Le cadre reçoit des variables de plus (`--barre`, `--sur-barre`, `--accent-fond`, `--sur-accent`, `--code-fond`, `--etat-fond`) pour séparer les couleurs que le thème clair confond (titre et fond de barre, bouton et texte d'accent) ; `argos-ui/src/assets/main.css` les emploie à la place de ses couleurs en dur.
- D-6 — Le bouton de thème ne paraît qu'avec une session ouverte : le thème est une préférence du compte, et sans session l'IHM suit le système (AFF-12). Son nom accessible est « Thème appliqué : Sombre », ou « Thème appliqué : Clair (Système) » en mode « Système ».
- D-7 — `argos-ui/src/theme.ts` lit les préférences du compte à l'ouverture de la session, en plus des lectures des vues : le thème doit s'appliquer quelle que soit la vue ouverte. Le design prévoyait que le thème arrive avec les préférences déjà lues ; aucune lecture commune n'existe dans le cadre. Lectures et choix forment une même suite (`suiteDeLectures`) : la réponse dépassée par une demande plus récente est ignorée.
- D-8 — [DÉCISION — porteur, 2026-12-12] Le client desktop sans session suit le dernier thème du compte (D-3) ; le portail web sans session suit le système. AFF-12 et son scénario AFF-12-S6 le disent.
- D-9 — [DÉCISION — porteur, 2026-12-12] Navigateurs pris en charge par le portail web : versions de 2024 et après (Chrome et Edge 123, Firefox 120, Safari 17.5), qui comprennent la fonction CSS `light-dark()` des palettes ; le client desktop embarque son propre Chromium (Electron). Écrit dans AFF-12, dans la fiche `affichage-personnalise` et dans arc42 §2.1.
- D-10 — [DÉCISION — porteur, 2026-12-12] Migration V56 : le premier changement fusionné prend le premier numéro libre ; `afficher-un-profil-a-la-fois` passe à V57, `ranger-les-sources-automatiquement` garde V58.

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AFF-12 | S1 à S6 | Palettes ; Persistance | 1.1, 1.2, 2.1 à 2.3, 3.1 | `PreferencesThemeTest` (S1, S5), `MigrationV56Test`, `ContratClientIhmTest`, `MatriceRolesTest` ; `argos-ui/tests/vues/theme.spec.ts` (S1, S2, S5), `argos-ui/tests/vues/bouton-theme.spec.ts` (S1, S4, S5), `argos-ui/tests/vues/affichage.spec.ts` (S1, S5), `argos-ui/tests/demarrage.test.mjs` (S2), `argos-ui/tests/contrastes.test.mjs` et `argos-ui/tests/theme-cadre.test.mjs` (S3), banc `e2e/accessibilite/mises-en-page.spec.ts` (S3) ; `argos-desktop/test/main.test.js` (S1, S6) | exécutée en local le 2026-12-11 : passe |
