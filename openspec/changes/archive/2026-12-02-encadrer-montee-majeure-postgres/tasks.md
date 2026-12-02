# Tâches : Épingler la version majeure de PostgreSQL et encadrer sa montée

## 1. Décisions préalables

- [x] 1.1 Faire trancher Q-1 (version épinglée), Q-2 (méthode de montée), Q-3 (Renovate) et Q-4 (état du NAS) par le porteur. Tranchées le 2026-11-30 : retour à 18 (design.md, D1) ; sauvegarde, volume neuf et restauration (D3) ; majeures désactivées (D4) ; aucun déploiement durable en 19. Couvre AUD-DEP-35 et EXP-27. Vérification : réponses datées dans proposal.md.

## 2. Version épinglée et garde au démarrage (AUD-DEP-35)

- [x] 2.1 `compose.yaml` et `e2e/compose.yaml` passent à `image: postgres:18`. `%test.quarkus.datasource.devservices.image-name=postgres:18` est ajouté dans `application.properties`. Le commentaire `compose.yaml:73` dit que le sous-dossier de données dépend de la version majeure (D1, INV-1). Couvre AUD-DEP-35 et EXP-27-S5. Vérification : `mvn -B -f argos-server/pom.xml verify` passe et son journal Testcontainers montre `postgres:18` ; la pile e2e démarre. — `mvn -B clean verify` du 2026-11-30 : Testcontainers démarre `postgres:18` ; les tests qui passent par le Keycloak des Dev Services n'ont pas pu tourner sur le poste (conteneur Keycloak hors délai), la CI en fait foi
- [x] 2.2 Ajouter `verifier-version-donnees.sh` (dossier `deploiement/postgres/`), déclaré comme `entrypoint` du service `postgres` et monté en lecture seule. Il compare `PGDATA/PG_VERSION` à `PG_MAJOR`, refuse si un autre dossier de données (`<n>/docker` ou `data`) porte un `PG_VERSION`, puis appelle `exec docker-entrypoint.sh "$@"` (D2, INV-2, INV-3). Ajouter un script d'essai, exécuté par la CI, qui démarre l'image sur trois volumes jetables : vide, de la même majeure et d'une autre majeure. Couvre AUD-DEP-35 et EXP-27-S1, S2, S3. Vérification : le script d'essai passe (volume vide initialisé ; volume de la même majeure démarré ; autre majeure refusée avec un code non nul, un message qui nomme les deux versions et aucun fichier créé) ; `node scripts/verifier-configuration.mjs` est sans erreur ; `docker compose up -d` met `postgres` à `healthy`. — script `deploiement/postgres/verifier-version-donnees.sh` monté sur `/usr/local/lib/argos/` et lancé par `sh` ; `scripts/essai-garde-version-base.sh` réussi le 2026-11-30 sur un PC Windows (Docker 29.9.3, image `postgres:18`, volumes vide, de même majeure, `17/docker` et `data`), étape « Garde de version de la base » du job outils de la CI
- [x] 2.3 `scripts/verifier-configuration.mjs` : exiger la même majeure de `postgres` dans `compose.yaml`, `e2e/compose.yaml` et `application.properties` (Dev Services), avec un cas d'écart dans `scripts/verifier-configuration.test.mjs` (D1). Couvre EXP-27-S5. Vérification : `node --test scripts/verifier-configuration.test.mjs` passe ; un écart volontaire fait échouer `node scripts/verifier-configuration.mjs`. — `ecartsVersionBase` et `versionMajeureBase` ; `node --test scripts/verifier-configuration.test.mjs` : 21 tests passent le 2026-11-30

## 3. Procédure de montée majeure et documentation

- [x] 3.1 Guide `/docs/deploiement/synology-et-pc.md` : ajouter la section « Monter de version majeure de PostgreSQL » (DC-2 : sauvegarde, arrêt, copie du volume, changement d'image aux trois emplacements, volume neuf, restauration, démarrage de Keycloak puis d'Argos, contrôle, retour arrière), expliquer le refus de démarrage de la garde et comment en sortir, et citer la fin de support de la version épinglée (D3). Couvre EXP-27-S2 et S4. Vérification : `node scripts/verifier-docs.mjs` est sans erreur. — section ajoutée, renvoi depuis « 6. Mettre à jour » ; `node scripts/verifier-docs.mjs` sans erreur le 2026-11-30
- [x] 3.2 Exercer la procédure de 18 vers 19 sur une pile isolée, sans changer l'image livrée : un utilisateur retrouve son compte et son espace, puis le retour arrière est vérifié sur le volume copié. Consigner l'exercice R-6c dans `/docs/deploiement/recette-poste.md` (D3). Couvre EXP-27-S4. Vérification : la ligne R-6c est datée, avec son résultat. — état (2026-12-01) : exercice R-6c réussi le 2026-12-01 sur une pile isolée (18.7 vers 19.0, retour à 18.7), consigné dans `docs/deploiement/recette-poste.md`
- [x] 3.3 Fiche `/docs/specifications/exploitation-plateforme.md` : EXP-27, statut [PROPOSITION] avec lien vers ce changement, décisions du 2026-11-30, ligne de la matrice. Mettre à jour arc42 §7.3 (image épinglée, garde, procédure). Couvre EXP-27. Vérification : `node scripts/verifier-docs.mjs` est sans erreur. — fiche (EXP-27, matrice), arc42 §7.3 « Principes » ; `node scripts/verifier-docs.mjs` sans erreur le 2026-11-30

## 4. Renovate (outillage sans exigence)

- [x] 4.1 `renovate.json` : ajouter `postgres` à la règle des majeures désactivées et mettre à jour sa description. Compléter en place le point 5 d'ADR-0034 (Proposé) (D4). Couvre AUD-DEP-35. Vérification : `npx --yes --package renovate -- renovate-config-validator` réussit ; `node scripts/verifier-docs.mjs` est sans erreur. — `renovate-config-validator` : configuration validée le 2026-11-30

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement. Vérification : `openspec validate encadrer-montee-majeure-postgres --strict` réussit.
- [x] 5.2 Lancer la CI locale du serveur et des outils, l'e2e et `archgate check`. Vérification : tout est vert. — état (2026-12-01) : `mvn -B -f argos-server/pom.xml clean verify` réussit (1 551 tests, 0 échec, 1 ignoré, 4 tests d'intégration, PMD et seuils JaCoCo tenus) ; `node --test scripts/*.test.mjs "e2e/performance/*.test.mjs"` 106/106, `verifier-docs`, `verifier-nommage`, `verifier-configuration` sans erreur, `archgate check` sans violation ; e2e : projets « portail-web » et « mcp » 27 tests réussis en local (binaire d'Electron absent du poste), projet « desktop » joué par le job E2E de la CI de la pull request

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| EXP-27 | EXP-27-S1 | D2, INV-2 / DC-1 | 2.2 | script d'essai de la garde (volume de la même majeure) ; pile isolée redémarrée | réussi le 2026-11-30 (`sh scripts/essai-garde-version-base.sh`, PC Windows) ; CI à confirmer |
| EXP-27 | EXP-27-S2 | D2, INV-3 / DC-1 | 2.2, 3.1 | script d'essai de la garde (autre majeure) | réussi le 2026-11-30 (`sh scripts/essai-garde-version-base.sh`, PC Windows) ; CI à confirmer |
| EXP-27 | EXP-27-S3 | D2 / DC-1 | 2.2 | script d'essai de la garde (volume vide) ; pile e2e | réussi le 2026-11-30 (`sh scripts/essai-garde-version-base.sh`, PC Windows) ; CI à confirmer |
| EXP-27 | EXP-27-S4 | D3 / DC-2 | 3.1, 3.2 | exercice R-6c de `recette-poste.md` | non réalisée |
| EXP-27 | EXP-27-S5 | D1, INV-1 | 2.1, 2.3 | `scripts/verifier-configuration.test.mjs` (cas d'écart) ; journal Testcontainers de `mvn verify` | passe le 2026-11-30 (`node --test scripts/verifier-configuration.test.mjs`) ; journal Testcontainers : `postgres:18` |
| — (Renovate) | — | D4 | 4.1 | `renovate-config-validator` | validé le 2026-11-30 (`renovate-config-validator`) |

## Workflow follow-up

- Basculer dans la fiche `exploitation-plateforme` le statut [PROPOSITION] d'EXP-27 en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement seulement sur demande explicite, après revue (`openspec archive encadrer-montee-majeure-postgres`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/encadrer-montee-majeure-postgres/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
