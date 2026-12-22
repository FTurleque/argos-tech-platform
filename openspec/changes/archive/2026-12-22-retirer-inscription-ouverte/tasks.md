# Tâches : retirer le mode d'inscription `ouverte`

<!--
Décision du porteur du projet du 2026-12-19 : seul un administrateur invite des utilisateurs, une personne n'a qu'un compte.
Aucune migration Flyway, aucun ADR. Le numéro d'ADR 0043 n'est pas utilisé.
-->

## 1. Refus de l'inscription sans invitation (ACC-02-S3, S5)

- [x] 1.1 Écrire d'abord `argos-server/src/test/java/io/argos/api/comptes/InscriptionSurInvitationSeuleTest.java` : profil de test `argos.comptes.inscription=ouverte`, la personne `quentin` (sans compte ni invitation) appelle `/api/v1/moi` et reçoit 403 `INSCRIPTION_SUR_INVITATION`, aucun compte n'existe pour son adresse — couvre ACC-02-S5 — vérification : le test échoue avant 1.3 (le mode `ouverte` crée le compte)
- [x] 1.2 Retirer `InscriptionOuverteTest` et sa ligne de `argos-server/src/test/tests-docker.txt` ; ajouter celle du nouveau test ; corriger le commentaire de `MesureMemoireContenusWebTest` qui réserve `quentin` — le test retiré prouvait l'ancien ACC-02-S5
- [x] 1.3 Supprimer le champ `modeInscription` et la clause `ouverte` de `ComptesService`, la propriété d'`application.properties` et la phrase de javadoc — couvre ACC-02, ACC-02-S3, S5 — vérification : `mvn -f argos-server/pom.xml clean test -Dtest=InscriptionSurInvitationSeuleTest+PremiereConnexionTest` réussit

## 2. Un compte par sujet OIDC (ACC-27)

- [x] 2.1 Écrire `argos-server/src/test/java/io/argos/api/comptes/CompteUniqueParSujetTest.java` : une personne qui a un compte se reconnecte deux fois, un seul compte existe pour son sujet (ACC-27-S1) ; l'insertion d'un second compte au même sujet est refusée par la base et le compte existant est inchangé (ACC-27-S2) — couvre ACC-27 — vérification : le test réussit sans changer le code (comportement existant, consigné par la preuve)

## 3. Documentation durable

- [x] 3.1 Mettre à jour la fiche `/docs/specifications/comptes-acces.md` : en-tête (changement `retirer-inscription-ouverte`), règle d'inscription, diagramme DF-ACC-1, critères d'acceptation, traçabilité ACC-02 et ACC-27, Q-18 (unicité par adresse e-mail)
- [x] 3.2 Mettre à jour arc42 §8 « Comptes » et retirer l'écart de SEC-0057 (« Écarts constatés ») une fois 1.3 faite
- [x] 3.3 Vérifier que le guide de déploiement et le guide utilisateur ne citent pas `ouverte` (`git grep`) — vérification : aucune occurrence hors archives et audits datés

## 4. Vérifications d'intégration

- [x] 4.1 `openspec validate retirer-inscription-ouverte --strict` et `openspec validate --all --strict` réussissent ; `node scripts/verifier-docs.mjs`, `node scripts/verifier-nommage.mjs` et `archgate check` sans erreur
- [x] 4.2 `mvn -B -f argos-server/pom.xml -P sans-docker clean test` vert ; les classes à Docker (`InscriptionSurInvitationSeuleTest`, `CompteUniqueParSujetTest`, `PremiereConnexionTest`) passent avec Docker
- [x] 4.3 Revues `relecteur-serveur` et `relecteur-non-regression`

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ACC-02 | ACC-02-S3 | D1 ; INV-1 ; DF-ACC-1 | 1.3 | `api/comptes/PremiereConnexionTest#inscriptionSansInvitationRefusee` | prouvé le 2026-12-19 (Preuves) |
| ACC-02 | ACC-02-S4 | D1 ; INV-1 | 1.3 | `api/comptes/PremiereConnexionTest#administrateurPlateformeInitial` | prouvé le 2026-12-19 (Preuves) |
| ACC-02 | ACC-02-S5 | D1 ; INV-1 | 1.1, 1.3 | `api/comptes/InscriptionSurInvitationSeuleTest` | prouvé le 2026-12-19 (Preuves) |
| ACC-27 | ACC-27-S1 | D2 ; INV-2 | 2.1 | `api/comptes/CompteUniqueParSujetTest#reconnexionRetrouveLeMemeCompte` | prouvé le 2026-12-19 (Preuves) |
| ACC-27 | ACC-27-S2 | D2 ; INV-2 | 2.1 | `api/comptes/CompteUniqueParSujetTest#secondCompteDuMemeSujetRefuse` | prouvé le 2026-12-19 (Preuves) |

## Preuves

Consignées le 2026-12-19 sur le poste Windows (Docker disponible) :

- 1.1, avant 1.3 : `mvn -f argos-server/pom.xml clean test -Dtest=InscriptionSurInvitationSeuleTest,CompteUniqueParSujetTest` — `InscriptionSurInvitationSeuleTest` en échec (`Expected status code <403> but was <200>`, le mode `ouverte` créait le compte) ; `CompteUniqueParSujetTest` : 2 réussites sans changement de code (2.1, comportement existant).
- 1.3 : mêmes tests avec `PremiereConnexionTest`, `ListeTestsDockerTest` et `NettoyageBaseTest` : 12 tests, 0 échec ; après renforcement de l'assertion d'ACC-27-S2 (SQLState `23505`) : `CompteUniqueParSujetTest`, `InscriptionSurInvitationSeuleTest` et `PremiereConnexionTest` : 7 tests, 0 échec.
- 3.3 : `git grep` de `ouverte` (inscription), `argos.comptes.inscription` et `ARGOS_COMPTES_INSCRIPTION` : hors archives et audits datés, aucune occurrence dans `docs/user/deploiement/`, `argos-ui`, `e2e`, `scripts`, `deploiement/`. `.env.example` n'a pas été lu (lecture interdite) ; le relecteur et la recherche sur la propriété n'y ont rien trouvé.
- 4.1 : `openspec validate --all --strict` (32 réussites), `node scripts/verifier-docs.mjs`, `node scripts/verifier-nommage.mjs`, `node scripts/verifier-configuration.mjs`, `archgate check` sans erreur.
- 4.2 : `mvn -B -f argos-server/pom.xml -P sans-docker clean test` : 1433 tests, 0 échec (BUILD SUCCESS).
- 4.3 : `relecteur-serveur` et `relecteur-non-regression` : aucun bloquant ; suites données (assertion SQLState, registre indexé, Q-9 de la fiche).
