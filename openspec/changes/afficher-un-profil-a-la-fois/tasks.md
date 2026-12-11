# Tâches : afficher un profil de veille à la fois

Q-1 répondue le 2026-12-11 : ADR-0051 accepté par le porteur. La liste déroulante se pose dans la barre du changement `refondre-navigation-et-pages`. Numéros réservés : ADR-0051, migration V56, à revérifier par `node .claude/scripts/numeros-libres.mjs` avant le développement.

## 1. Décision

- [ ] 1.1 Rédiger ADR-0051, accepté par le porteur le 2026-12-11, qui remplace ADR-0024 sur le point 2 ; statut `Accepté` à la fusion du changement ; `adr/README.md`, arc42 §9 — vérification : `node scripts/verifier-docs.mjs` passe

## 2. Serveur

- [ ] 2.1 Migration V56 : profil des abonnements, préférence `profil_affiche`, reprise, contrainte — couvre ABO-14-S4 — vérification : test de migration sur une base remplie
- [ ] 2.2 `SubscriptionService` : profil déduit ou choisi, changement de profil — couvre ABO-14 — vérification : `SubscriptionTest` passe
- [ ] 2.3 Paramètre `profil` des lectures de « Ma veille » et d'« Actualités » — couvre PRF-02-S5, PRF-02-S6 — vérification : tests des ressources, test de nombre de lectures (PRF-17)
- [ ] 2.4 Préférence `profilAffiche` et sa route ; repli sur le premier profil actif — couvre PRF-22 — vérification : test de la ressource des préférences ; `ContratClientIhmTest` passe

## 3. IHM

- [ ] 3.1 Liste déroulante des profils dans la barre, absente avec un profil — couvre PRF-22 — vérification : Vitest
- [ ] 3.2 Choix du profil d'un abonnement dans « Mes abonnements » — couvre ABO-14-S2 — vérification : Vitest

## 4. Documentation

- [ ] 4.1 Fiches `profils-veille` et `abonnements-veille`, arc42 §8.7, guide intégré — vérification : `node scripts/verifier-docs.mjs` passe

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| PRF-02 | S1 à S6 | Traitements / DC-2 | 2.3 | à écrire | non exécutée |
| PRF-22 | S1 à S4 | Modèle / DC-1 | 2.4, 3.1 | à écrire | non exécutée |
| ABO-14 | S1 à S5 | Persistance / DC-3 | 2.1, 2.2, 3.2 | à écrire | non exécutée |
