# Tâches : borner le nombre de contenus web tenus en mémoire

<!--
Constat source : AUD-SEC-43 (/docs/audit/2026-12-14/findings.md). Décision du porteur du projet du 2026-12-15 : au plus 3 contenus web reçus en mémoire au total, refus comme occupé au-delà, reprise plus tard ; mesure du tas avec 20 comptes et des sources de 8 Mio.
Aucune migration.
-->

## 1. Mesure de départ

- [ ] 1.1 Écrire le banc de mesure (test Quarkus étiqueté hors intégration continue, ou script de `e2e/performance/`, sur le modèle de `argos-server/src/test/java/io/argos/ingestion/web/MemoireRecuperationTest.java`) : 20 comptes ajoutent en même temps une source simulée servant 8 Mio, réponses retenues pour que les demandes se chevauchent ; relevés : nombre maximal de contenus tenus en même temps, demandes refusées, pic du tas utilisé (JRE 17, collecteur série, tas maximal de 616 Mio), `OutOfMemoryError` éventuel — couvre WEB-12-S7 (design.md « Performance et stratégie de mesure ») — vérification : le banc s'exécute par une commande documentée dans son en-tête
- [ ] 1.2 Exécuter le banc sur la branche de base (avant tout changement du code de production) et versionner le résultat dans `e2e/resultats/performance/` (`memoire-contenus-web-<date>-avant.json`) — couvre WEB-12-S7 — vérification : rapport versionné, nombre maximal de contenus tenus supérieur à 3 consigné

## 2. Jeton de contenu (WEB-12)

- [ ] 2.1 Écrire d'abord le test `signal/analyse/ContenusEnMemoireTest` (nom proposé, sous `argos-server/src/test/java/io/argos/`) : trois prises admises, quatrième refusée aussitôt par `AnalysesOccupees` (délai conseillé : `analyses-attente-max`), jeton rendu après un succès, un `RecuperationRefusee`, une `AnalysesOccupees` et une erreur imprévue ; démarrage refusé si `contenus-en-memoire-max` est inférieur à `analyses-simultanees-max` — couvre WEB-12 (INV-1, INV-3, INV-5) — vérification : le test ne compile pas ou échoue avant 2.2
- [ ] 2.2 Implémenter `ContenusEnMemoire` dans `io.argos.signal.analyse` (design.md D1, D2, D4) et le réglage `argos.veille-web.contenus-en-memoire-max=3` dans `application.properties`, avec son commentaire (R-19, décision du 2026-12-15) — couvre WEB-12 — vérification : 2.1 passe ; `PlacesAnalyseTest` vert
- [ ] 2.3 Écrire d'abord le test `signal/web/ContenusEnMemoireVeilleWebTest` (nom proposé, modèle `CapaciteAnalyseParCompteTest`) : trois collectes à la demande lentes puis un ajout (503, aucune requête reçue par le stub, aucune source créée) ; une collecte à la demande refusée (source inchangée) ; passage planifié avec trois jetons tenus (sources échues inchangées, passage arrêté, collectées au passage suivant) ; jeton rendu après succès, `CONTENU_TROP_VOLUMINEUX` et attente de place dépassée ; deux récupérations lentes n'empêchent pas un troisième ajout — couvre WEB-12-S1 à S4, S6 (INV-2, INV-4) — vérification : S1, S2, S3 échouent avant 2.4
- [ ] 2.4 Prendre le jeton dans `CollecteWeb` (après la réservation de la source, avant `stock.reporter`, rendu après la lecture ; arrêt du passage planifié au premier refus, D3) et dans `SourcesWeb` (après la borne du compte et la validation, avant `recuperateur.recuperer`) ; mettre à jour la Javadoc de `CollecteWeb` et de `PlacesAnalyse` — couvre WEB-12-S1 à S4, S6 — vérification : 2.3 passe ; `CapaciteAnalyseParCompteTest`, `CollecteSimultaneeTest`, `DemandesParCompteTest`, `CollecteWebTest` verts
- [ ] 2.5 Écrire d'abord, dans `argos-server/src/test/java/io/argos/entites/CollecteEntitesTest.java` et `argos-server/src/test/java/io/argos/chain/ProfilArtisteTest.java`, le cas de trois jetons tenus : rapport au motif `ANALYSES_OCCUPEES`, aucune requête, état de la source ou articles du média inchangés ; puis prendre le jeton dans `CollecteOpportunites` et `CollecteEntites` — couvre WEB-12-S5 — vérification : les cas échouent avant, passent après
- [ ] 2.6 Exécuter le banc de 1.1 sur la branche et versionner `memoire-contenus-web-<date>-apres.json` dans `e2e/resultats/performance/` — couvre WEB-12-S7 — vérification : au plus 3 contenus tenus à tout instant, aucun `OutOfMemoryError`, pic consigné (critère [DÉCISION — porteur du projet, 2026-12-15, Q-1])
- [ ] 2.7 Mettre à jour la fiche `/docs/specifications/veille-rss-web.md` (en-tête : changement `borner-contenus-web-en-attente` ; « Interprétations introduites » : jeton de contenu, WEB-12 [PROPOSITION — `borner-contenus-web-en-attente`] ; DF-WEB-2 : ordre limite de débit, borne du compte, source, jeton, place, verrou ; critères d'acceptation) et les mentions de la place d'analyse des fiches `/docs/specifications/profil-artiste.md` et `/docs/specifications/entites-suivies.md` — couvre WEB-12 — vérification : `node scripts/verifier-docs.mjs` sans erreur ; DF-WEB-2 validé par l'outil Mermaid

## 3. Documentation durable et décisions

- [ ] 3.1 Mettre à jour arc42 §8 (`docs/architecture/arc42/08-concepts-transverses.md` : concept « tas », tableau des frontières d'erreur des collectes de la veille web, du profil et des médias) et le risque R-19 de `docs/architecture/risks/register.md` (mesure : jeton de contenu ; restes : retrait de « sans borne globale » ; tests ; mesures avant et après) ; inventaire des diagrammes inchangé (DF-WEB-2 modifié, aucun ajout) — couvre WEB-12 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.2 Aucun ADR : décision locale au module `signal` (design.md D1 à D4) — vérification : revue

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate borner-contenus-web-en-attente --strict` réussit ; `node scripts/verifier-docs.mjs`, `node scripts/verifier-nommage.mjs`, `node scripts/verifier-configuration.mjs` sans erreur
- [ ] 4.2 Rejouer les contrôles de non-régression — vérification : `mvn -B -f argos-server/pom.xml clean verify` vert (intégration continue, JDK 17) ; `archgate check` sans erreur ; revues `relecteur-serveur` et `relecteur-securite`

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| WEB-12 | WEB-12-S1 | D1 ; DC-1 ; INV-2, INV-4 | 2.3, 2.4 | `signal/web/ContenusEnMemoireVeilleWebTest` (nom proposé) | à écrire |
| WEB-12 | WEB-12-S2 | D1 ; DC-1 ; INV-4 | 2.3, 2.4 | `signal/web/ContenusEnMemoireVeilleWebTest` | à écrire |
| WEB-12 | WEB-12-S3 | D3 ; DC-2 | 2.3, 2.4 | `signal/web/ContenusEnMemoireVeilleWebTest` | à écrire |
| WEB-12 | WEB-12-S4 | D2 ; INV-3 | 2.1, 2.3 | `signal/analyse/ContenusEnMemoireTest`, `signal/web/ContenusEnMemoireVeilleWebTest` | à écrire |
| WEB-12 | WEB-12-S5 | D1 | 2.5 | `entites/CollecteEntitesTest`, `chain/ProfilArtisteTest` | à écrire |
| WEB-12 | WEB-12-S6 | D1 | 2.3 | `signal/web/ContenusEnMemoireVeilleWebTest` | à écrire |
| WEB-12 | WEB-12-S7 | « Performance et stratégie de mesure » ; INV-1 | 1.1, 1.2, 2.6 | rapports `memoire-contenus-web-<date>-avant.json` et `-apres.json` sous `e2e/resultats/performance/` | non réalisée |

## Workflow follow-up

- Basculer dans la fiche `veille-rss-web` le statut [PROPOSITION] de WEB-12 en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive borner-contenus-web-en-attente`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/borner-contenus-web-en-attente/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
- Mettre à jour le statut d'AUD-SEC-43 dans le prochain état d'audit.
