# Tâches : borner le nombre de contenus web tenus en mémoire

<!--
Constat source : AUD-SEC-43 (/docs/audit/2026-12-14/findings.md). Décision du porteur du projet du 2026-12-15 : au plus 3 contenus web reçus en mémoire au total, refus comme occupé au-delà, reprise plus tard ; mesure du tas avec 20 comptes et des sources de 8 Mio.
Aucune migration.
-->

## 1. Mesure de départ

- [x] 1.1 Écrire le banc de mesure (test Quarkus étiqueté hors intégration continue, ou script de `e2e/performance/`, sur le modèle de `argos-server/src/test/java/io/argos/ingestion/web/MemoireRecuperationTest.java`) : 20 comptes ajoutent en même temps une source simulée servant 8 Mio, réponses retenues pour que les demandes se chevauchent ; relevés : nombre maximal de contenus tenus en même temps, demandes refusées, pic du tas utilisé (JRE 17, collecteur série, tas maximal de 616 Mio), `OutOfMemoryError` éventuel — couvre WEB-12-S7 (design.md « Performance et stratégie de mesure ») — vérification : le banc s'exécute par une commande documentée dans son en-tête — preuve : `signal/web/MesureMemoireContenusWebTest` (`@EnabledIfSystemProperty` `argos.performance`, commande dans sa Javadoc) ; 20 serveurs simulés, un par compte, voir « Preuves »
- [x] 1.2 Exécuter le banc sur la branche de base (avant tout changement du code de production) et versionner le résultat dans `e2e/resultats/performance/` (`memoire-contenus-web-<date>-avant.json`) — couvre WEB-12-S7 — vérification : rapport versionné, nombre maximal de contenus tenus supérieur à 3 consigné — preuve : `e2e/resultats/performance/memoire-contenus-web-2026-12-15-avant.json` : 20 récupérations simultanées, 20 ajouts en 201, tas plein (pic 624 426 720 octets sur 624 427 008), sans `OutOfMemoryError`

## 2. Jeton de contenu (WEB-12)

- [x] 2.1 Écrire d'abord le test `signal/analyse/ContenusEnMemoireTest` (nom proposé, sous `argos-server/src/test/java/io/argos/`) : trois prises admises, quatrième refusée aussitôt par `AnalysesOccupees` (délai conseillé : `analyses-attente-max`), jeton rendu après un succès, un `RecuperationRefusee`, une `AnalysesOccupees` et une erreur imprévue ; démarrage refusé si `contenus-en-memoire-max` est inférieur à `analyses-simultanees-max` — couvre WEB-12 (INV-1, INV-3, INV-5) — vérification : le test ne compile pas ou échoue avant 2.2 — preuve : le test ne compile pas sans la classe ; 6 cas verts après 2.2
- [x] 2.2 Implémenter `ContenusEnMemoire` dans `io.argos.signal.analyse` (design.md D1, D2, D4) et le réglage `argos.veille-web.contenus-en-memoire-max=3` dans `application.properties`, avec son commentaire (R-19, décision du 2026-12-15) — couvre WEB-12 — vérification : 2.1 passe ; `PlacesAnalyseTest` vert — preuve : `ContenusEnMemoireTest` et `PlacesAnalyseTest` verts, voir « Preuves »
- [x] 2.3 Écrire d'abord le test `signal/web/ContenusEnMemoireVeilleWebTest` (nom proposé, modèle `CapaciteAnalyseParCompteTest`) : trois collectes à la demande lentes puis un ajout (503, aucune requête reçue par le stub, aucune source créée) ; une collecte à la demande refusée (source inchangée) ; passage planifié avec trois jetons tenus (sources échues inchangées, passage arrêté, collectées au passage suivant) ; jeton rendu après succès, `CONTENU_TROP_VOLUMINEUX` et attente de place dépassée ; deux récupérations lentes n'empêchent pas un troisième ajout — couvre WEB-12-S1 à S4, S6 (INV-2, INV-4) — vérification : S1, S2, S3 échouent avant 2.4 — preuve : sur la branche de base : `Tests run: 7, Failures: 3` (S1 201 au lieu de 503, S2 200 au lieu de 503, S3 deux rapports au lieu d'aucun) ; S4 et S6 verts
- [x] 2.4 Prendre le jeton dans `CollecteWeb` (après la réservation de la source, avant `stock.reporter`, rendu après la lecture ; arrêt du passage planifié au premier refus, D3) et dans `SourcesWeb` (après la borne du compte et la validation, avant `recuperateur.recuperer`) ; mettre à jour la Javadoc de `CollecteWeb` et de `PlacesAnalyse` — couvre WEB-12-S1 à S4, S6 — vérification : 2.3 passe ; `CapaciteAnalyseParCompteTest`, `CollecteSimultaneeTest`, `DemandesParCompteTest`, `CollecteWebTest` verts — preuve : `ContenusEnMemoireVeilleWebTest` 7/7 et tests de non-régression verts, voir « Preuves »
- [x] 2.5 Écrire d'abord, dans `argos-server/src/test/java/io/argos/entites/CollecteEntitesTest.java` et `argos-server/src/test/java/io/argos/chain/ProfilArtisteTest.java`, le cas de trois jetons tenus : rapport au motif `ANALYSES_OCCUPEES`, aucune requête, état de la source ou articles du média inchangés ; puis prendre le jeton dans `CollecteOpportunites` et `CollecteEntites` — couvre WEB-12-S5 — vérification : les cas échouent avant, passent après — preuve : voir « Preuves » (échec avant la prise du jeton dans `CollecteEntites` et `CollecteOpportunites`, succès après)
- [x] 2.6 Exécuter le banc de 1.1 sur la branche et versionner `memoire-contenus-web-<date>-apres.json` dans `e2e/resultats/performance/` — couvre WEB-12-S7 — vérification : au plus 3 contenus tenus à tout instant, aucun `OutOfMemoryError`, pic consigné (critère [DÉCISION — porteur du projet, 2026-12-15, Q-1]) — preuve : `e2e/resultats/performance/memoire-contenus-web-2026-12-15-apres.json` : 3 récupérations simultanées, 3 ajouts en 201 et 17 refus 503 `ANALYSES_OCCUPEES`, pic du tas majoré à 407 402 928 octets (contre 624 426 720, tas plein, avant), 236 929 312 après collecte, sans `OutOfMemoryError`
- [x] 2.7 Mettre à jour la fiche `/docs/specifications/veille-rss-web.md` (en-tête : changement `borner-contenus-web-en-attente` ; « Interprétations introduites » : jeton de contenu, WEB-12 [PROPOSITION — `borner-contenus-web-en-attente`] ; DF-WEB-2 : ordre limite de débit, borne du compte, source, jeton, place, verrou ; critères d'acceptation) et les mentions de la place d'analyse des fiches `/docs/specifications/profil-artiste.md` et `/docs/specifications/entites-suivies.md` — couvre WEB-12 — vérification : `node scripts/verifier-docs.mjs` sans erreur ; DF-WEB-2 validé par l'outil Mermaid — preuve : fiches `veille-rss-web` (WEB-12, DF-WEB-2, critères, interprétations, traçabilité) et `profil-artiste` ; `entites-suivies` ne mentionne pas la place d'analyse, rien à y changer ; DF-WEB-2 validé par l'outil Mermaid

## 3. Documentation durable et décisions

- [x] 3.1 Mettre à jour arc42 §8 (`docs/architecture/arc42/08-concepts-transverses.md` : concept « tas », tableau des frontières d'erreur des collectes de la veille web, du profil et des médias) et le risque R-19 de `docs/architecture/risks/register.md` (mesure : jeton de contenu ; restes : retrait de « sans borne globale » ; tests ; mesures avant et après) ; inventaire des diagrammes inchangé (DF-WEB-2 modifié, aucun ajout) — couvre WEB-12 — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : arc42 §8 (concept « tas » et tableau des frontières d'erreur) et R-19 mis à jour
- [x] 3.2 Aucun ADR : décision locale au module `signal` (design.md D1 à D4) — vérification : revue — preuve : aucun ADR ajouté

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate borner-contenus-web-en-attente --strict` réussit ; `node scripts/verifier-docs.mjs`, `node scripts/verifier-nommage.mjs`, `node scripts/verifier-configuration.mjs` sans erreur — preuve : les quatre contrôles sans erreur, `openspec validate --all --strict` compris (32 éléments)
- [x] 4.2 Rejouer les contrôles de non-régression — vérification : `mvn -B -f argos-server/pom.xml clean verify` vert (intégration continue, JDK 17) ; `archgate check` sans erreur ; revues `relecteur-serveur` et `relecteur-securite` — preuve : `mvn -B -f argos-server/pom.xml clean verify` vert en local, JDK 17 (2 941 tests, 0 échec, 2 ignorés), PMD et JaCoCo passés, `node scripts/verifier-couverture-modules.mjs` conforme ; `archgate check` sans erreur ; revues `relecteur-serveur`, `relecteur-securite`, `relecteur-non-regression` sans constat bloquant, remarques traitées (voir « Décisions d'implémentation ») ; `npm --prefix argos-ui test` vert (685 tests, `openapi.json` régénéré pour la description du 503)

## Décisions d'implémentation

- `ContenusEnMemoire.tenir(String travail, Supplier)` reçoit le nom du travail, écrit au journal avec chaque refus [DÉCISION — session d'implémentation, 2026-12-15].
- Le refus faute de jeton lève `ContenusEnMemoireOccupes`, sous-classe d'`AnalysesOccupees` : même code, même message, même délai conseillé et même réponse 503 ; seul le passage planifié de la veille web la distingue, pour s'arrêter au premier refus (D3), par un drapeau `AtomicBoolean` passé à travers la frontière d'erreur [DÉCISION — session d'implémentation, 2026-12-15].
- Le banc démarre 20 serveurs simulés, un par compte : le transport Vert.x garde au plus 5 connexions par hôte et port, un serveur unique plafonnerait la mesure à 5 récupérations simultanées. Les comptes `rachel`, `sophie`, `theo` et `ugo` s'ajoutent au royaume de test (`argos-server/src/test/resources/keycloak/argos-realm.json`) [DÉCISION — session d'implémentation, 2026-12-15].
- La fiche `entites-suivies` ne mentionne pas la place d'analyse : elle reste inchangée [DÉCISION — session d'implémentation, 2026-12-15].
- Une lecture de flux ne garde que ses premiers éléments, copiés dans une liste propre (`LecteurFlux.Flux.premiers`), dès la lecture sous jeton : une vue `subList` retiendrait tout le flux lu après le rendu du jeton (relecture du serveur) [DÉCISION — session d'implémentation, 2026-12-15].
- Les réglages des places d'analyse partagent leurs noms et leurs défauts entre `PlacesAnalyse` et `ContenusEnMemoire` ; une borne inférieure à 1 refuse aussi le démarrage [DÉCISION — session d'implémentation, 2026-12-15].
- Trois comptes qui renvoient des demandes vers des serveurs lents tiennent les jetons aussi longtemps qu'ils les renvoient (relecture de sécurité) : la conséquence est consignée dans design.md et R-19 ; la réservation d'une place à la collecte planifiée relève du changement `reserver-place-collecte-planifiee` [DÉCISION — porteur du projet, 2026-12-16].

## Preuves

Exécutions locales du 2026-12-15, JDK 17.0.7, Dev Services (PostgreSQL, Keycloak).

- Branche de base, fichiers du jeton retirés : banc `MesureMemoireContenusWebTest` vert, rapport `memoire-contenus-web-2026-12-15-avant.json` ; `ContenusEnMemoireVeilleWebTest` : `Tests run: 7, Failures: 3` (S1, S2, S3).
- Avec le jeton : `ContenusEnMemoireVeilleWebTest` 7/7 et banc vert, rapport `memoire-contenus-web-2026-12-15-apres.json`.
- Avec le jeton : `ContenusEnMemoireTest` (6), `PlacesAnalyseTest` (4), `DemandesParCompteTest` (4), `CapaciteAnalyseParCompteTest` (4), `CollecteSimultaneeTest` (8), `CollecteWebTest` (13), `CollecteEntitesTest` (19), `ProfilArtisteTest` (17), `ListeTestsDockerTest` (2), `MethodesAtteintesEnProductionTest` (2) : `Tests run: 79, Failures: 0`.
- `CollecteEntites` et `CollecteOpportunites` remis à leur version de base, le reste du jeton en place : `CollecteEntitesTest.sansContenuWebLibreLeFluxNEstPasRecupere` et `ProfilArtisteTest.web12SourceNonRecupereeSansContenuWebLibre` échouent (`Tests run: 2, Errors: 2`, collecte faite malgré trois jetons tenus, rapport sans erreur) ; ils passent avec la prise du jeton.
- `CollecteWebTest.lectureDUnFluxNeGardeQueSesPremiersElements` échoue avant la copie des éléments retenus (`ImmutableCollections$SubList` rendue), passe après ; `LecteursTest.premiersElementsCopiesSansRetenirLeResteDuFlux` vert.
- `mvn -B -f argos-server/pom.xml clean verify` (JDK 17) : 2 941 tests, 0 échec, 2 ignorés, PMD et JaCoCo passés.
- `openspec validate borner-contenus-web-en-attente --strict`, `node scripts/verifier-docs.mjs`, `node scripts/verifier-nommage.mjs`, `node scripts/verifier-configuration.mjs`, `archgate check` : sans erreur. DF-WEB-2 validé par l'outil Mermaid.

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| WEB-12 | WEB-12-S1 | D1 ; DC-1 ; INV-2, INV-4 | 2.3, 2.4 | `signal/web/ContenusEnMemoireVeilleWebTest.ajoutRefuseQuandLesPlacesOuvertesSontPrisesSansRequeteNiSource` | rouge avant (201), vert après |
| WEB-12 | WEB-12-S2 | D1 ; DC-1 ; INV-4 | 2.3, 2.4 | `signal/web/ContenusEnMemoireVeilleWebTest.collecteALaDemandeRefuseeSansToucherLaSource` | rouge avant (200), vert après |
| WEB-12 | WEB-12-S3 | D3 ; DC-2 | 2.3, 2.4 | `signal/web/ContenusEnMemoireVeilleWebTest.passageSansPlaceReserveeLibreLaisseLesSourcesEchues` | rouge avant, vert après |
| WEB-12 | WEB-12-S4 | D2 ; INV-3 | 2.1, 2.3 | `signal/analyse/ContenusEnMemoireTest`, `signal/web/ContenusEnMemoireVeilleWebTest.contenuRenduApres*` (succès, `CONTENU_TROP_VOLUMINEUX`, attente de place dépassée) | vert |
| WEB-12 | WEB-12-S5 | D1 | 2.5 | `entites/CollecteEntitesTest.sansContenuWebLibreLeFluxNEstPasRecupere`, `chain/ProfilArtisteTest.web12SourceNonRecupereeSansContenuWebLibre` | rouge avant, vert après |
| WEB-12 | WEB-12-S6 | D1 | 2.3 | `signal/web/ContenusEnMemoireVeilleWebTest.uneRecuperationLenteNEmpechePasUnSecondAjout` | vert |
| WEB-12 | WEB-12-S7 | « Performance et stratégie de mesure » ; INV-1 | 1.1, 1.2, 2.6 | `e2e/resultats/performance/memoire-contenus-web-2026-12-15-avant.json` et `-apres.json` | réalisée (2026-12-15) |

## Workflow follow-up

- Basculer dans la fiche `veille-rss-web` le statut [PROPOSITION] de WEB-12 en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive borner-contenus-web-en-attente`), avant `reserver-place-collecte-planifiee`, qui modifie WEB-12.
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/borner-contenus-web-en-attente/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
- Mettre à jour le statut d'AUD-SEC-43 dans le prochain état d'audit.
