# Tâches : isoler le modèle d'IA local, réserver la lecture des invitations et borner les liens du client desktop

<!--
Constat source : AUD-DOC-41 (/docs/audit/2026-12-05/findings.md). Décision du porteur du projet du 2026-12-05 (trois durcissements ; Q-1 et Q-2 de ce changement).
Migration : prochain numéro libre vérifié sur toutes les branches, réservé au démarrage du développement (ADR-0032) ; aucun numéro fixé ici.
-->

## 1. Modèle d'IA local sans accès au réseau extérieur (EXP-29)

- [x] 1.1 Déclarer dans `compose.yaml` un réseau `ia` `internal: true`, y relier `ollama` (seul réseau) et `argos` (en plus du réseau par défaut), et ajouter le service ponctuel de téléchargement du modèle (profil `outils`, image et volume d'`ollama`, réseau par défaut), design.md D1 — couvre EXP-29-S2, EXP-29-S3 (INV-1) — vérification : `docker compose --profile ia --profile outils config` valide ; `node scripts/verifier-configuration.mjs` sans erreur ; `docker network inspect` du réseau `ia` : `Internal: true`, seuls `argos` et `ollama` reliés
- [x] 1.2 Vérifier sur le poste, dans un projet Compose jetable (jamais la pile du port 8088), l'isolement et la procédure : téléchargement par le service ponctuel, requête sortante depuis `ollama` qui échoue, appel du modèle par Argos (résumé d'actualité ou d'alerte), recréation du conteneur `ollama` — couvre EXP-29-S1 à S4 — vérification : commandes et sorties consignées sous « Preuves »
- [x] 1.3 Documenter la procédure de téléchargement et de mise à jour du modèle dans `/docs/deploiement/synology-et-pc.md` et l'en-tête de `compose.yaml` (`:7-8`), et mettre à jour la fiche `/docs/specifications/exploitation-plateforme.md` (règle, critères d'acceptation, traçabilité EXP-29 [PROPOSITION — `durcir-ia-invitations-et-liens-desktop`]), D-11, D-12 (B8 : isolement réseau réel) et arc42 §7 (`07-vue-deploiement.md:75`) — couvre EXP-29 — vérification : `node scripts/verifier-docs.mjs` et `node scripts/verifier-configuration.mjs` sans erreur ; blocs Mermaid modifiés validés
- [x] 1.4 Inscrire EXP-29-S1 et S2 à la recette sur le NAS (R-8, `/docs/deploiement/recette-poste.md`) — couvre EXP-29 (risque Container Manager, design.md « Risques ») — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur

## 2. Lecture des invitations réservée en base (ACC-19)

- [x] 2.1 Écrire d'abord le test de défense en profondeur dans `argos-server/src/test/java/io/argos/api/comptes/DefenseEnProfondeurTest.java` : sous `argos_app`, contributeur de l'espace courant → aucune invitation ; administrateur → toutes ; administrateur rétrogradé lecteur → aucune à la requête suivante ; destinataire non membre → la sienne ; vérifier que les politiques `invitation_technique` de V22 ne sont pas concernées — couvre ACC-19-S1, S3, S4 (INV-2) — vérification : le test échoue sur la politique de V2 (S1 et S4 rendent des lignes)
- [x] 2.2 Écrire d'abord, dans le même test, le cas d'ACC-19-S5 : l'auteur d'une invitation de « Atelier » qui a quitté l'espace, sans autre espace commun, n'est pas rendu par `SELECT` sur `compte` sous un contributeur de « Atelier » ; il l'est sous le destinataire et sous un administrateur de « Atelier » [DÉCISION — décision du porteur du projet, 2026-12-05, Q-2] — couvre ACC-19-S5 (INV-2 bis) — vérification : le test échoue sur la fonction `argos_compte_visible` de V2 (`V2__comptes_et_acces.sql:153-165`, branche `argos_est_membre`) avant 2.3
- [x] 2.3 Réserver le prochain numéro de migration libre vérifié sur toutes les branches (`node .claude/scripts/numeros-libres.mjs`, changements actifs, arc42 §8.7 ; skill `migration-flyway`) et écrire la migration de design.md D2 (`DROP POLICY` puis `CREATE POLICY invitation_lecture`, puis `CREATE OR REPLACE FUNCTION argos_compte_visible` sans la branche des membres non administrateurs, sans modifier de donnée) — couvre ACC-19-S1 à S5 — vérification : les tests de 2.1 et 2.2 passent ; `api/comptes/InvitationsTest`, `api/comptes/MatriceRolesTest`, `api/comptes/CouvertureRlsTest` verts ; `mvn -B -f argos-server/pom.xml clean verify` vert ; revue `relecteur-donnees`
- [x] 2.4 Vérifier qu'ACC-19-S2 et S3 sont couverts par l'API (liste des invitations d'un espace par son administrateur ; liste et acceptation par le destinataire) dans `api/comptes/InvitationsTest`, sinon y ajouter les cas — couvre ACC-19-S2, S3 — vérification : méthodes de test citées dans la matrice ci-dessous sous la forme `paquet/Classe#méthode`
- [x] 2.5 Mettre à jour arc42 §8.1 (`08-concepts-transverses.md:20` : la RLS réserve la lecture des invitations aux administrateurs et au destinataire ; `:21` : `argos_compte_visible` ne rend visibles les auteurs d'invitations qu'au destinataire et aux administrateurs de l'espace), §8.7 (inventaire de la migration et retour arrière : recréer la politique de V2), D-13 si la politique y figure, et la fiche `/docs/specifications/comptes-acces.md` (règle, droits, traçabilité ACC-19 [PROPOSITION — `durcir-ia-invitations-et-liens-desktop`]) — couvre ACC-19 — vérification : `node scripts/inventaires-docs.mjs` et `node scripts/verifier-docs.mjs` sans erreur

## 3. Liens ouverts par le client desktop (NOT-10)

- [x] 3.1 Écrire d'abord dans `argos-desktop/test/fenetre.test.js` les cas de NOT-10 sur la fonction de filtrage et les deux gestionnaires : `https` ouvert ; `http://exemple.test/` refusé ; `http://localhost:8180/`, `http://127.0.0.1:8180/`, `http://[::1]:8180/` ouverts ; `http://localhost.exemple.test/` et `http://127.0.0.1.exemple.test/` refusés ; `file:`, `mailto:`, `javascript:` refusés ; aucune fenêtre secondaire ; dans `argos-desktop/test/main.test.js`, avec un double de `dialog` : chaque refus affiche un message explicite (« Lien non ouvert : seules les adresses https sont autorisées », exemple du porteur) et écrit une entrée au journal, une adresse ouverte n'affiche rien [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1] — couvre NOT-10-S1 à S5, NOT-10-S7 (INV-3) — vérification : `npm --prefix argos-desktop test` échoue sur les cas `http` distants et sur le message avant 3.2
- [x] 3.2 Implémenter design.md D3 dans `argos-desktop/src/fenetre.js` (`:14`, `:72-78`) et `src/main.js` (`:117-118`, `:268`) : toute adresse passe par la fonction de filtrage avant `shell.openExternal`, refus journalisé sans la requête complète et signalé par le message de design.md D4 (`dialog.showMessageBox`, non modal, rattaché à la fenêtre principale) — couvre NOT-10-S1 à S7 — vérification : `npm --prefix argos-desktop run check` vert
- [x] 3.3 Écrire le test d'un émetteur `http` hors bouclage (`http://nas.exemple.test:8180/realms/argos`) : la page d'autorisation n'est pas ouverte, aucune session n'est ouverte et le message de refus de l'émetteur est affiché ; un émetteur `http://localhost:8180/realms/argos` reste admis (pile E2E) — couvre NOT-10-S6 — vérification : `npm --prefix argos-desktop test` vert ; `npm --prefix e2e test` (projet desktop, `e2e/desktop/connexion.spec.ts`) vert
- [x] 3.4 Mettre à jour `.claude/rules/desktop-electron.md:14` (règle appliquée par le code, bouclage précisé), ADR-0022 (note datée qui précise la Décision 4, `:77`), `argos-desktop/README.md` (rupture pour un émetteur `http` du réseau local, message de refus) et la fiche `/docs/specifications/notifications-poste.md` (règle, effets de bord, traçabilité NOT-10 [PROPOSITION — `durcir-ia-invitations-et-liens-desktop`]) — couvre NOT-10 — vérification : `node scripts/inventaires-docs.mjs` et `node scripts/verifier-docs.mjs` sans erreur

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate durcir-ia-invitations-et-liens-desktop --strict` réussit ; `node scripts/verifier-docs.mjs`, `node scripts/inventaires-docs.mjs`, `node scripts/verifier-configuration.mjs` sans erreur
- [x] 4.2 Rejouer les contrôles de non-régression — vérification : `mvn -B -f argos-server/pom.xml clean verify`, `npm --prefix argos-desktop run check` et `npm --prefix e2e test` verts ; revue `relecteur-securite`

## 5. Décisions du porteur du 2026-12-09

- [x] 5.1 Écrire d'abord les cas de `scripts/verifier-configuration.test.mjs` (réseau du service de téléchargement : seul réseau `telechargement`, non interne, jamais partagé), puis relier `ollama-telechargement` à un réseau `telechargement` dans `compose.yaml` et l'imposer dans `ecartsIsolementModeleIa` — couvre EXP-29-S5 (D1) — vérification : `node --test scripts/verifier-configuration.test.mjs` vert ; `node scripts/verifier-configuration.mjs` sans erreur ; `docker compose --profile ia --profile outils config` valide
- [x] 5.2 Écrire d'abord dans `argos-desktop/test/fenetre.test.js` le refus de `http://jean:secret@localhost:8180/`, `http://jean@127.0.0.1/` et `http://:secret@[::1]:8180/`, puis refuser les identifiants dans `adresseExterneAutorisee` — couvre NOT-10-S8 (D3) — vérification : `npm --prefix argos-desktop run check` vert
- [x] 5.3 Aligner `compose.yaml`, `docs/deploiement/synology-et-pc.md`, la fiche `exploitation-plateforme`, D-11, arc42 §7, `.claude/rules/desktop-electron.md`, `argos-desktop/README.md`, ADR-0022 et la fiche `notifications-poste` — vérification : `node scripts/verifier-docs.mjs` sans erreur

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| EXP-29 | EXP-29-S1 | D1 ; DC-1 | 1.1, 1.2, 1.4 | requête sortante depuis `ollama` (projet Compose jetable du poste, 2026-12-09) ; NAS : `recetter-deploiement-nas-et-postes` (1.2) | réalisée sur le poste |
| EXP-29 | EXP-29-S2 | D1 ; DC-1 ; INV-1 | 1.1, 1.2, 1.4 | `docker network inspect` (poste) ; NAS : `recetter-deploiement-nas-et-postes` (1.2) | réalisée sur le poste |
| EXP-29 | EXP-29-S3 | D1 | 1.1, 1.2, 1.3 | procédure rejouée sur un projet jetable neuf | réalisée |
| EXP-29 | EXP-29-S4 | D1 | 1.2 | `up -d --force-recreate ollama` : modèle conservé | réalisée |
| EXP-29 | EXP-29-S5 | D1 | 5.1, 5.3 | `scripts/verifier-configuration.test.mjs` ; `docker compose config` | réalisée |
| ACC-19 | ACC-19-S1 | D2 ; INV-2 | 2.1, 2.3 | `api/comptes/DefenseEnProfondeurTest#lectureDesInvitationsReserveeAuxAdministrateursEtAuDestinataire` | réalisée |
| ACC-19 | ACC-19-S2 | D2 | 2.4 | `api/comptes/InvitationsTest#invitationAccepteeDonneUnAccesEnLectureSeule` | réalisée |
| ACC-19 | ACC-19-S3 | D2 | 2.1, 2.4 | `api/comptes/DefenseEnProfondeurTest#lectureDesInvitationsReserveeAuxAdministrateursEtAuDestinataire`, `api/comptes/InvitationsTest#invitationAccepteeDonneUnAccesEnLectureSeule` | réalisée |
| ACC-19 | ACC-19-S4 | D2 | 2.1, 2.3 | `api/comptes/DefenseEnProfondeurTest#lectureDesInvitationsReserveeAuxAdministrateursEtAuDestinataire` | réalisée |
| ACC-19 | ACC-19-S5 | D2 ; INV-2 bis | 2.2, 2.3 | `api/comptes/DefenseEnProfondeurTest#auteurDUneInvitationInvisibleDUnMembreNonAdministrateur` | réalisée |
| NOT-10 | NOT-10-S1 | D3 ; DC-2 | 3.1, 3.2 | `argos-desktop/test/fenetre.test.js`, `argos-desktop/test/main.test.js` | réalisée |
| NOT-10 | NOT-10-S2 | D3 ; DC-2 | 3.1, 3.2 | `argos-desktop/test/fenetre.test.js`, `argos-desktop/test/main.test.js` | réalisée |
| NOT-10 | NOT-10-S3 | D3 ; DC-2 | 3.1, 3.2 | `argos-desktop/test/fenetre.test.js`, `argos-desktop/test/main.test.js` | réalisée |
| NOT-10 | NOT-10-S4 | D3 ; DC-2 | 3.1, 3.2 | `argos-desktop/test/fenetre.test.js`, `argos-desktop/test/main.test.js` | réalisée |
| NOT-10 | NOT-10-S5 | D3 ; DC-2 | 3.1, 3.2 | `argos-desktop/test/fenetre.test.js`, `argos-desktop/test/main.test.js` | réalisée |
| NOT-10 | NOT-10-S6 | D3, D4 ; DC-2 | 3.2, 3.3 | `argos-desktop/test/main.test.js` ; `e2e/desktop/connexion.spec.ts` (intégration continue) | réalisée |
| NOT-10 | NOT-10-S7 | D4 ; DC-2 | 3.1, 3.2 | `argos-desktop/test/main.test.js` (double de `dialog`) | réalisée |
| NOT-10 | NOT-10-S8 | D3 ; DC-2 | 5.2, 5.3 | `argos-desktop/test/fenetre.test.js` | réalisée |

## Preuves

- **1.2 (2026-12-09)**, projet Compose jetable `argos-jetable-exp29`, image `ollama/ollama:0.32.0` en local, modèle d'essai `qwen2.5:0.5b` : `docker network inspect` du réseau `ia` (`Internal=true`, seul `ollama` relié) ; requête sortante depuis `ollama` refusée (`lookup registry.ollama.ai … server misbehaving`) ; modèle téléchargé par `ollama-telechargement` ; appelé depuis le réseau `ia` par un conteneur client de la même image à la place d'Argos (réponse « Bonjour! ») ; conservé après `up -d --force-recreate ollama`. Argos n'a pas été démarré : l'appel d'Argos lui-même n'est pas rejoué. Container Manager du NAS non rejoué (R-8).
- **2.1 à 2.3, 2.4** : `mvn -B -f argos-server/pom.xml clean test "-Dtest=io.argos.api.comptes.*Test" -Dquarkus.devservices.timeout=6M` : 277 tests, 0 échec (migration sous le numéro V39 à l'époque, renommée V40 après collision avec une autre branche ; rejeu sous V40 de `DefenseEnProfondeurTest`, `InvitationsTest`, `CouvertureRlsTest`, `RolesBaseTest` et `PremiereConnexionTest` : 30 tests, 0 échec).
- **1.1 (contrôle permanent)** : `ecartsIsolementModeleIa` dans `scripts/verifier-configuration.mjs` (réseau `ia` `internal: true`, `ollama` seul sur ce réseau), testé par `node --test scripts/verifier-configuration.test.mjs` (29 tests, 0 échec).
- **3.1 à 3.3 (unitaire)** : `npm --prefix argos-desktop run check` : 128 tests, 0 échec, `tsc` strict sans erreur.
- **1.3, 2.5, 3.4, 4.1** : `node scripts/verifier-docs.mjs`, `node scripts/inventaires-docs.mjs`, `node scripts/verifier-configuration.mjs`, `node scripts/verifier-nommage.mjs`, `openspec validate durcir-ia-invitations-et-liens-desktop --strict`, `archgate check` sans erreur ; D-11 validé par l'outil Mermaid.
- **3.3 (E2E) et 4.2** : intégration continue de la pull request #228, [exécution 48189510576](https://github.com/FTurleque/argos-tech-platform/actions/runs/48189510576) : `Serveur (JDK 17, mvn clean verify)`, `E2E et accessibilité sur l'image construite` (projet `desktop` compris), `Client desktop argos-desktop`, `IHM argos-ui` et `Scripts, documentation et e2e` verts, revue `relecteur-securite` faite.
- **Non exécutés sur le poste** : `npm --prefix e2e test` (pile complète), `mvn clean verify` complet (JDK local plus récent que le JDK 17 de la CI), recette R-8 sur le NAS (portée par le changement `recetter-deploiement-nas-et-postes`, tâche 1.2).

## Workflow follow-up

- Basculer dans les fiches `exploitation-plateforme`, `comptes-acces` et `notifications-poste` les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive durcir-ia-invitations-et-liens-desktop`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/durcir-ia-invitations-et-liens-desktop/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
- Mettre à jour le statut d'AUD-DOC-41 dans le prochain état d'audit.
