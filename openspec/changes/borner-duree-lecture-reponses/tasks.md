# Tâches : borner la durée de lecture des réponses externes

<!--
Sprint 1 de l'audit du 2026-12-22 (AUD-PER-47). Aucune migration, aucun ADR, aucun réglage nouveau.
Tests d'abord : chaque test échoue sur le code actuel avant la correction.
-->

## 1. Noyau commun

- [ ] 1.1 Écrire dans `LectureBorneeTest` les cas des formes `lignes` et `copier` : flux figé abandonné et fermé, copie plus longue que le délai qui avance, consommateur plus lent que le délai, taille maximale toujours refusée — couvre EXP-30-S3, S4, S5, INV-2, INV-3 — vérification : les cas échouent avant 1.2
- [ ] 1.2 Ajouter l'échéance d'inactivité à `lignes` et `copier` (design.md D2), retirer leurs formes sans délai, mettre à jour la Javadoc — vérification : `LectureBorneeTest` vert

## 2. Appelants

- [ ] 2.1 `AppelBorne` : test d'un serveur local qui envoie les en-têtes puis se tait, et d'un serveur qui distille ; puis garder le délai, le passer à la lecture et classer `LectureTropLongue` en `Defaillance.DELAI` — couvre EXP-30-S1, S2 (TMDB, MusicBrainz, France Travail) — vérification : `AppelBorneTest` en échec puis vert
- [ ] 2.2 `HttpSourceClient` : mêmes cas pour `telecharger`, `lignes` et `telechargerVers` ; dépassement en erreur transitoire de délai — couvre EXP-30-S1 à S4 — vérification : `HttpSourceClientTest` en échec puis vert
- [ ] 2.3 `ArchivesJorf`, `ClientEndoflife`, `EnrichmentHttp`, `ForgeHttp` : test du serveur muet, puis délai passé à la lecture et message de délai — couvre EXP-30-S1 — vérification : `ArchivesJorfTest`, `ClientEndoflifeTest`, `EnrichmentHttpTest` et un test de `ForgeHttp` (à créer) en échec puis verts
- [ ] 2.4 Test d'une collecte planifiée dont la source reste muette : l'exécution se termine et le passage suivant s'exécute — couvre EXP-30-S6 — vérification : test en échec avant 2.1 ou 2.2, vert après
- [ ] 2.5 Test d'architecture de design.md D3 et sa classe d'exemple fautive — couvre INV-1 — vérification : le test refuse l'exemple et accepte le code de production

## 3. Documentation durable et mesure

- [ ] 3.1 Fiche `/docs/specifications/exploitation-plateforme.md` (règle EXP-30, preuves, traçabilité) et registre — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.2 arc42 §8.3 « Appels sortants » : échéance de lecture, ses deux formes et le contrôle ; Javadoc de `ParametresForges` et `RepositoryFiles` — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.3 Relever la durée de lecture de la plus grosse archive JORF d'une semaine courante (Q-1) — vérification : date, taille et durée sous « Preuves » ; au-delà de la moitié du délai, prévenir le porteur du projet avant de livrer

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate borner-duree-lecture-reponses --strict` réussit
- [ ] 4.2 Contrôles du serveur et du dépôt — vérification : `mvn -B -f argos-server/pom.xml clean verify`, `node .claude/scripts/verifier-changements.mjs` et `archgate check` sans erreur

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| EXP-30 | EXP-30-S1 | D1, D4, DC-1 | 2.1, 2.2, 2.3 | `AppelBorneTest`, `HttpSourceClientTest`, `ArchivesJorfTest`, `ClientEndoflifeTest`, `EnrichmentHttpTest`, test de `ForgeHttp` | à écrire |
| EXP-30 | EXP-30-S2 | D1 | 2.1, 2.2 | `AppelBorneTest`, `HttpSourceClientTest` | à écrire |
| EXP-30 | EXP-30-S3 | D2 | 1.1, 1.2, 2.2 | `LectureBorneeTest`, `HttpSourceClientTest` | à écrire |
| EXP-30 | EXP-30-S4 | D2, DC-1 | 1.1, 1.2, 2.2 | `LectureBorneeTest`, `HttpSourceClientTest` | à écrire |
| EXP-30 | EXP-30-S5 | D2, INV-2 | 1.1, 1.2 | `LectureBorneeTest` | à écrire |
| EXP-30 | EXP-30-S6 | DC-1 | 2.4 | test de collecte | à écrire |

## Preuves

Aucune à ce jour.

## Workflow follow-up

- Basculer EXP-30 en [EXIGENCE] ou [EXISTANT] dans la fiche selon les preuves.
- Mettre à jour le statut d'AUD-PER-47 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive borner-duree-lecture-reponses`), puis repointer les liens de la fiche.
