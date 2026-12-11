# Tâches : proposer un thème clair ou sombre

Le bouton se pose dans la barre du changement `refondre-navigation-et-pages`. Migration réservée : V57, à revérifier par `node .claude/scripts/numeros-libres.mjs` avant le développement.

## 1. Serveur

- [ ] 1.1 Migration V57 : colonne `theme` des préférences — couvre AFF-12 — vérification : migration appliquée par les tests d'intégration
- [ ] 1.2 `theme`, `themeChoisi`, `PUT /api/v1/preferences/theme`, refus d'une valeur inconnue — couvre AFF-12-S1, AFF-12-S5 — vérification : test de la ressource des préférences ; `ContratClientIhmTest` passe

## 2. IHM

- [ ] 2.1 Variables CSS du cadre, attribut `data-theme`, script de démarrage, suivi de `prefers-color-scheme` — couvre AFF-12-S2 — vérification : Vitest
- [ ] 2.2 Palettes sombres des quatre mises en page et contrôle de contraste des deux variantes — couvre AFF-12-S3 — vérification : test de `contraste.ts`, E2E axe en sombre
- [ ] 2.3 Bouton de la barre et choix dans « Mise en page » — couvre AFF-12-S1, AFF-12-S4 — vérification : Vitest

## 3. Desktop

- [ ] 3.1 Couleur de fond et `nativeTheme` au démarrage selon le dernier thème connu — couvre AFF-12-S1 — vérification : `npm --prefix argos-desktop run check`

## 4. Documentation

- [ ] 4.1 Fiche `affichage-personnalise`, arc42 §8.7, guide intégré — vérification : `node scripts/verifier-docs.mjs` passe

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AFF-12 | S1 à S5 | Palettes ; Persistance | 1.1, 1.2, 2.1 à 2.3, 3.1 | à écrire | non exécutée |
