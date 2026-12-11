# Tâches : ranger automatiquement les sources dans un thème

Migration réservée : V58, à revérifier par `node .claude/scripts/numeros-libres.mjs` avant le développement. L'affichage dans « Sources » complète la tâche 3.4 du changement `refondre-navigation-et-pages`.

## 1. Serveur

- [ ] 1.1 Relevé de la catégorie déclarée par un flux RSS ou Atom — couvre WEB-11-S2 — vérification : tests du lecteur de flux sur des flux enregistrés
- [ ] 1.2 Règle d'attribution pure et nettoyage — couvre WEB-11-S1 à S3 — vérification : test unitaire de la règle
- [ ] 1.3 Migration V58 et reprise idempotente — couvre WEB-11-S4 — vérification : test de migration sur une base remplie, reprise rejouée
- [ ] 1.4 Provenance mise à jour par le changement et le retrait manuels ; champ `themeAutomatique` — couvre WEB-11-S5 — vérification : `ThemeSourceWebTest` ; `ContratClientIhmTest` passe

## 2. IHM

- [ ] 2.1 Thème et provenance dans « Sources » — couvre WEB-11 — vérification : Vitest de `SourcesWebView`

## 3. Documentation

- [ ] 3.1 Fiche `veille-rss-web`, arc42 §8.7, guide intégré — vérification : `node scripts/verifier-docs.mjs` passe

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| WEB-11 | S1 à S5 | Règle d'attribution / DC-1 ; Persistance | 1.1 à 1.4, 2.1 | à écrire | non exécutée |
