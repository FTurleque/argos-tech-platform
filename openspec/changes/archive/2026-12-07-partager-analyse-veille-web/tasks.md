# Tâches : Partager la capacité d'analyse de la veille web entre les comptes et borner la mémoire d'une récupération

## 0. Inscription du changement

- [x] 0.1 Inscrire le changement dès sa création dans l'en-tête de `/docs/specifications/veille-rss-web.md` (« Changements en cours »), dans la ligne de la capacité `veille-rss-web` et dans la liste « Changements actifs » de `/docs/specifications/README.md` — vérification : `node scripts/verifier-docs.mjs` ne signale plus `partager-analyse-veille-web`.

## 1. Préalables

- [x] 1.1 Faire trancher Q-1 (statut et code du refus d'une seconde demande simultanée) avant la tâche 2.3 — couvre WEB-09-S2 — vérification : décision du porteur du projet, 2026-12-05 (409, code `ANALYSE_EN_COURS`, sans `Retry-After`) consignée dans proposal.md (« Questions ouvertes »), design.md (« Contrats d'interface », D1) et WEB-09-S2.
- [x] 1.2 Mesurer avant correction le pic de tas d'une récupération seule, puis d'une récupération suivie de l'analyse, pour un contenu de 8 Mio non compressé et gzip, selon le protocole de R-19 (design.md, « Performance et stratégie de mesure ») — couvre AUD-PER-42 — vérification : résultats bruts conservés pour la comparaison de la tâche 3.3. Preuve : `e2e/resultats/performance/memoire-recuperation-web-2026-12-07.json`, rubrique `avant` (octets alloués par `MemoireRecuperationTest` sur le code d'`origin/main` à e0142355) ; la mesure porte sur les octets alloués, non sur le pic du tas.

## 2. Capacité d'analyse partagée entre les comptes (AUD-SEC-41)

- [x] 2.1 Écrire d'abord les tests avec un serveur local lent : compte A en récupération lente, ajout d'une source par B servi sans `ANALYSES_OCCUPEES` (WEB-09-S1) ; passage planifié pendant cette récupération (WEB-09-S4) — dans `signal/web/CollecteSimultaneeTest` — vérification : WEB-09-S1 échoue sur le code actuel (503 après 20 s ou attente de la place).
- [x] 2.2 Sortir la récupération de la place : récupération → place (lecture seule) → enregistrement sous le verrou de la source, à l'ajout (`SourcesWeb`), à la collecte (`CollecteWeb`) et à la collecte des sources d'un profil (`CollecteOpportunites`) ; mettre à jour la javadoc de `PlacesAnalyse` (design.md, D2, DC-1) — couvre WEB-09-S1, S4 — vérification : tests de 2.1 passent ; `PlacesAnalyseTest`, `CollecteSimultaneeTest`, `CollecteWebTest`, `chain/ProfilArtisteTest` passent.
- [x] 2.3 Écrire d'abord les tests REST de la borne par compte (seconde demande refusée par un 409 de code `ANALYSE_EN_COURS`, sans en-tête `Retry-After`, sans requête émise vers l'adresse, aucune écriture ; demande admise après la fin de la précédente), puis ajouter la réservation par compte autour de l'ajout et de la collecte à la demande et sa traduction par `GestionErreurs` (design.md, D1) — constat AUD-SEC-41 — couvre WEB-09-S2, S3 — vérification : tests échouent avant, passent après ; statut, code et absence de `Retry-After` vérifiés ; le refus n'est pas inscrit au journal des refus d'accès (ce n'est pas un refus d'accès, comme `ANALYSES_OCCUPEES`), il l'est au journal applicatif.
- [x] 2.4 Documenter le nouveau refus (409 `ANALYSE_EN_COURS`) dans les annotations OpenAPI de `VeilleWebResource`, régénérer l'instantané `argos-ui/src/api/openapi.json` et vérifier qu'aucun client IHM ou desktop n'appelle ces routes (skill `point-api`) — couvre WEB-09-S2 — vérification : `ContratClientIhmTest` passe ; `npm --prefix argos-ui test && npm --prefix argos-ui run typecheck` réussissent.
- [x] 2.5 Mettre à jour `/docs/specifications/veille-rss-web.md` (règle des places : récupération hors place, borne par compte ; erreurs ; ligne du changement en cours ; questions : Q-1 et Q-4 tranchées, Q-2 ouverte et rattachée à la mesure de la tâche 3.3 ; diagramme comportemental de la demande à la demande, inscrit dans `/docs/architecture/diagrams/README.md`), `/docs/specifications/profil-artiste.md` (place pour la seule analyse), arc42 §8.3 (veille RSS/Atom) et §8.5 (lignes `CollecteWeb` et `CollecteOpportunites` de l'inventaire) — statut [PROPOSITION — `partager-analyse-veille-web`] — vérification : `node scripts/verifier-docs.mjs` sans erreur ; diagramme validé par l'outil de validation Mermaid.

## 3. Corps transmis trop volumineux et mémoire d'une récupération (AUD-QUA-41, AUD-PER-42)

- [x] 3.1 Écrire d'abord dans `ingestion/web/ContenuVolumineuxTest` le cas d'un gzip de données aléatoires de plus de 8 Mio compressés (attendu `CONTENU_TROP_VOLUMINEUX`) et vérifier ou écrire le cas d'une coupure réseau sous la borne (attendu `ERREUR_RESEAU`) ; ajouter le refus à l'ajout d'une source — couvre WEB-10-S1, S2, S3 — vérification : WEB-10-S1 échoue sur le code actuel avec `ERREUR_RESEAU`.
- [x] 3.2 Porter la marque de troncature dans la réponse du transport et refuser `CONTENU_TROP_VOLUMINEUX` avant décodage (design.md, D3, DC-2) ; rendre le corps en flux sans copie et dimensionner le tampon de sortie (design.md, D4) — couvre WEB-10-S1 à S3 et le critère mémoire du sprint 3 — vérification : tests de 3.1 et `TransportEpingleTest`, `RecuperateurWebTest` (s'il existe), `LecteursTest` passent.
- [x] 3.3 Remesurer après 3.2 selon le protocole de 1.2 ; verser le résultat daté sous `e2e/resultats/performance/` ; mettre à jour R-19 dans `/docs/architecture/risks/register.md` (restes levés : place tenue par un compte, résolution DNS dans la place ; mesure ; récupérations simultanées hors place) et la section « Qualités mesurables » de la fiche `veille-rss-web` ; garder `argos.veille-web.analyses-simultanees-max` à sa valeur actuelle (Q-3, décision du porteur du projet, 2026-12-05) — couvre le critère mémoire du sprint 3 (AUD-PER-42) — vérification : fichier versé, une seule copie du contenu en plus des octets reçus constatée ou écart consigné ; `application.properties:215` inchangé ; `node scripts/verifier-docs.mjs` sans erreur.
- [x] 3.5 Soumettre au porteur, avec la mesure de la tâche 3.3 : la borne par compte dans un passage planifié (Q-2, ouverte), une hausse de `argos.veille-web.analyses-simultanees-max` seulement si la mesure la permet (Q-3) et une borne globale des récupérations hors place seulement si la mesure la justifie (Q-4) — décisions du porteur du projet, 2026-12-05 ; constats AUD-SEC-41, AUD-PER-42 ; R-19 — vérification : réponse du porteur consignée dans proposal.md (« Questions ouvertes ») et design.md ; si elle ajoute une borne ou change une valeur, exigence et tâches ajoutées avant toute modification du code.
- [x] 3.4 Mettre à jour dans la fiche `veille-rss-web` la règle de WEB-03 (borne sur le corps transmis comme sur le contenu décompressé, motif `CONTENU_TROP_VOLUMINEUX`) — couvre WEB-10 — vérification : `node scripts/verifier-docs.mjs` sans erreur.

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate partager-analyse-veille-web --strict` réussit (2026-12-07).
- [x] 4.2 Contrôles des fichiers modifiés et relectures — vérification : `node .claude/scripts/verifier-changements.mjs` et `mvn -B -f argos-server/pom.xml clean verify` réussissent ; relectures par les agents `relecteur-securite` et `relecteur-serveur`.
- [x] 4.3 Si `unifier-frontieres-erreur` est fusionné avant, rejouer ses tests d'EXP-24 sur `CollecteWeb` et `CollecteOpportunites` — vérification : `CollecteWebTest` et `chain/ProfilArtisteTest` passent.

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| WEB-09 | WEB-09-S1 | design.md D2, DC-1 | 2.1, 2.2 | `signal/web/CollecteSimultaneeTest` (serveur lent, deux comptes) ; `signal/web/CapaciteAnalyseParCompteTest.unCompteAuxSourcesLentesNePriveJamaisUnAutreCompteDeLaCapaciteDAnalyse` | passe |
| WEB-09 | WEB-09-S2 | design.md D1, DC-1, « Contrats d'interface » | 1.1, 2.3, 2.4 | test REST de `VeilleWebResource` (409 `ANALYSE_EN_COURS`, sans `Retry-After`) ; `signal/web/CapaciteAnalyseParCompteTest.secondeDemandeDuMemeCompteRefusee409SansRequeteNiEcriture` ; `signal/analyse/DemandesParCompteTest` ; `ContratClientIhmTest` | passe |
| WEB-09 | WEB-09-S3 | design.md D1 | 2.3 | `signal/web/CapaciteAnalyseParCompteTest.demandeAdmiseUneFoisLaPrecedenteTerminee` | passe |
| WEB-09 | WEB-09-S4 | design.md D2, DC-1 | 2.1, 2.2 | `signal/web/CollecteSimultaneeTest` (passage planifié) ; `signal/web/CapaciteAnalyseParCompteTest.unPassagePlanifieNEstPasPriveDeLaCapaciteParUneRecuperationLente` | passe |
| WEB-10 | WEB-10-S1 | design.md D3, DC-2 | 3.1, 3.2 | `ingestion/web/ContenuVolumineuxTest` (gzip de plus de 8 Mio compressés) ; `signal/web/CollecteWebTest.collecteDUnContenuGzipTropVolumineuxLaissePasserLaSourceEnErreurDeTaille` | passe |
| WEB-10 | WEB-10-S2 | design.md D3 | 3.1, 3.2 | `signal/web/CollecteWebTest.ajoutDUnContenuGzipTropVolumineuxRefuseSansCreerDeSource` | passe |
| WEB-10 | WEB-10-S3 | design.md D3, DC-2 | 3.1 | `ingestion/web/ContenuVolumineuxTest` (coupure sous la borne) | passe |
| — (critère mémoire, sprint 3) | — | design.md D4, « Performance et stratégie de mesure » | 1.2, 3.2, 3.3, 3.5 | mesure datée sous `e2e/resultats/performance/` ; R-19 ; `ingestion/web/MemoireRecuperationTest` | passe (octets alloués ; pic de tas non mesuré) |

## Workflow follow-up

- Basculer dans les fiches `veille-rss-web` et `profil-artiste` les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Soumission au porteur de Q-2, et d'une hausse des places ou d'une borne globale si la mesure les justifie : tâche 3.5.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive partager-analyse-veille-web`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/partager-analyse-veille-web/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
