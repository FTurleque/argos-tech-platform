# Tâches : consolider les décisions et la description des modules

<!--
Changement de gouvernance et de documentation du sprint 5 (AUD-ARC-14, AUD-DEP-33, AUD-ARC-25), skip_specs: true.
Aucune migration Flyway. Statuts d'ADR, archivages et règle d'acceptation décidés par le porteur le 2026-11-29 (proposal.md, Q-1 à Q-9) ; Q-10 : recommandation de design.md D3 appliquée sans objection.
Constats : /docs/audit/2026-11-28/findings.md.
-->

## 1. Décisions du porteur

- [x] 1.1 Faire trancher par le porteur Q-1 à Q-6 (statut d'ADR-0034, 0035, 0038, 0039, 0040, 0041), Q-7 et Q-8 (archivage de chacun des deux changements actifs) et Q-9 (règle d'acceptation) — tranchées le 2026-11-29 : ADR-0034, 0035, 0038, 0040, 0041 « Accepté » ; ADR-0039 maintenu « Proposé », écart consigné ; archivage des deux changements, recette NAS reportée à la recette R-8 ; règle d'acceptation à la fusion adoptée ; Q-10 : recommandation de D3 appliquée sans objection (design.md, D1, D2, D3, D5, DC-1) — couvre AUD-ARC-14, AUD-DEP-33 — vérification : réponses datées dans proposal.md et sous « Décisions du porteur »
- [x] 1.2 Consigner l'écart d'ADR-0039 (Q-4) sans réécrire la décision : dans `docs/architecture/adr/0039-*.md`, section de notes ajoutée en fin de fichier (le gabarit n'en prévoit pas) : « Conséquences neutres / compromis » écrit « sans limiteur par jeton » pour les appels sortants, contredit par le limiteur NVD décidé le 2026-11-29 dans `openspec/changes/debloquer-file-enrichissement/` (COL-16 : 5 requêtes par 30 s sans clé, 50 avec clé) ; une acceptation ultérieure suppose d'abord de réviser ce point ; même écart, avec renvoi, dans la ligne d'ADR-0039 de `/docs/architecture/arc42/09-decisions.md` (§9.1) — couvre AUD-ARC-14 (design.md D1) — vérification : `grep -n "debloquer-file-enrichissement" docs/architecture/adr/0039-*.md docs/architecture/arc42/09-decisions.md` renvoie une ligne par fichier ; ligne Statut d'ADR-0039 toujours « Proposé » ; sections « Décision » et « Conséquences » inchangées — preuve : section « Notes » d'ADR-0039 et colonne Statut de §9.1 ; la commande `grep` renvoie une ligne par fichier ; ligne Statut « Proposé » ; `git diff` d'ADR-0039 : 4 lignes ajoutées en fin de fichier, aucune modifiée

## 2. Statuts des ADR

- [x] 2.1 Relire à la révision courante les preuves de design.md D1, puis passer ADR-0034, 0035, 0038, 0040 et 0041 en « Accepté » (acceptés par le porteur le 2026-11-29) : ligne Statut, champ « Décideurs » (porteur du projet) et date 2026-11-29 ; ADR-0039 inchangé (« Proposé ») — couvre AUD-ARC-14 (design.md D1, RD-1) — vérification : `grep -m1 Statut docs/architecture/adr/00{34,35,38,40,41}-*.md` renvoie « Accepté » ; `grep -m1 Statut docs/architecture/adr/0039-*.md` renvoie « Proposé » — preuve : preuves de D1 présentes au 2026-11-30 (workflow, `renovate.json`, `V22__roles_connexion_et_technique.sql`, `configuration.ts`, `Pagination.java`, `DemandePage.java`, module `conservation`, `ConservationCompleteTest`) ; `grep -m1 Statut` : « Accepté » pour 0034, 0035, 0038, 0040, 0041, « Proposé » pour 0039
- [x] 2.2 Basculer en « Accepté » les cinq ADR acceptés dans `/docs/architecture/adr/README.md` (lignes de l'index, sections de l'index) et `/docs/architecture/arc42/09-decisions.md` (§9.1, colonne Statut) ; ADR-0039 reste « Proposé » dans les deux ; sur la même révision que la tâche d'ajout d'ADR-0042 de `actualiser-arc42-et-points-entree` — couvre AUD-ARC-14 (RD-2) — vérification : statut identique dans les trois emplacements pour chacun des six ADR (cinq « Accepté », ADR-0039 « Proposé ») ; `node scripts/verifier-docs.mjs` sans erreur — preuve : comparaison fichier, index et §9.1 des 44 ADR : même statut pour les six (ADR-0007, 0012 et 0039 seuls « Proposé ») ; `node scripts/verifier-docs.mjs` : aucune erreur
- [x] 2.3 Mettre à jour les mentions de statut de ces ADR dans le corps de la documentation (`grep -rnE "ADR-00(34|35|38|39|40|41)[^|]{0,40}Proposé" docs` hors `docs/audit`, dont `/docs/architecture/arc42/08-concepts-transverses.md:108` et `/docs/specifications/exploitation-plateforme.md:68`, `:80`) — couvre AUD-ARC-14 (RD-2) — vérification : la même commande ne renvoie plus que des mentions d'ADR-0039 — preuve : mentions d'arc42 §2, §7, §8, D-11, D-12, des fiches et de leur index à jour ; la commande ne renvoie que des mentions d'ADR-0039, hormis `inventaire-sbom.md` qui qualifie ADR-0016 et non ADR-0035
- [x] 2.4 Écrire dans la section « Règles » de `/docs/architecture/adr/README.md` la règle « un ADR appliqué passe en Accepté, ou son écart est consigné, à la fusion du changement qui l'applique » [DÉCISION — porteur du projet, 2026-11-29, Q-9] — couvre AUD-ARC-14 (réserve ; design.md D5) — vérification : `grep -n "à la fusion du changement qui l'applique" docs/architecture/adr/README.md` renvoie la règle ; `node scripts/verifier-docs.mjs` sans erreur — preuve : règle 7 de la section « Règles » ; `grep` la renvoie ; `node scripts/verifier-docs.mjs` : aucune erreur

## 3. Changements actifs déjà fusionnés

- [x] 3.1 Relire à la révision courante les preuves du code d'EXP-07 à EXP-12 (`compose.yaml`, `Dockerfile`, `deploiement/keycloak/Dockerfile`, `scripts/verifier-configuration.mjs`) et d'EXP-16 ; dans `/docs/specifications/exploitation-plateforme.md`, passer ces exigences de [PROPOSITION] à [EXISTANT] avec la preuve et la réserve « non vérifié sur le NAS (recette R-8 de `/docs/deploiement/recette-poste.md`) » — couvre AUD-DEP-33 (design.md D2) — vérification : `grep -n "PROPOSITION — \`completer-configuration-conteneurs\`\|PROPOSITION — \`durcir-conteneurs-de-service\`" docs/specifications/exploitation-plateforme.md` vide ; `node scripts/verifier-docs.mjs` sans erreur — preuve : preuves relues au 2026-11-30 (`compose.yaml`, `Dockerfile`, `deploiement/keycloak/Dockerfile`, `api/CompressionReponsesTest` présent) ; `node scripts/verifier-configuration.mjs` en succès et ses 18 tests verts ; la commande `grep` de la vérification ne renvoie rien ; `node scripts/verifier-docs.mjs` : aucune erreur ; e-mail réel (EXP-07-S1) et NAS laissés en réserve
- [x] 3.2 Archiver `completer-configuration-conteneurs` [DÉCISION — porteur du projet, 2026-11-29, Q-7] : annoter sa tâche 5.1 « reportée à la recette R-8 de la fiche `exploitation-plateforme` », lancer `openspec archive completer-configuration-conteneurs`, puis appliquer `operations.archive.guidance` d'`openspec/config.yaml` : vérifier le lien vers la fiche durable dans Purpose de `openspec/specs/exploitation-plateforme/spec.md`, basculer les statuts de la fiche selon les preuves, repointer les liens de la fiche vers le dossier du changement sur la spec principale — couvre AUD-DEP-33 (DC-1) — vérification : `openspec/specs/exploitation-plateforme/spec.md` contient EXP-07 à EXP-12 ; dossier présent sous `openspec/changes/archive/` ; `node scripts/verifier-docs.mjs` sans lien cassé — preuve : tâche 5.1 annotée puis `openspec archive completer-configuration-conteneurs -y` : `openspec/changes/archive/2026-11-30-completer-configuration-conteneurs/` ; spec principale : EXP-07 à EXP-12 ajoutées, lien vers la fiche dans Purpose ; fiche et registre repointés ; `node scripts/verifier-docs.mjs` : aucune erreur
- [x] 3.3 Archiver `durcir-conteneurs-de-service` [DÉCISION — porteur du projet, 2026-11-29, Q-8] : même démarche (tâche 5.2 annotée « reportée à la recette R-8 », `openspec archive durcir-conteneurs-de-service`, vérifications de `operations.archive.guidance`, liens repointés) — couvre AUD-DEP-33 (DC-1) — vérification : la spec principale contient EXP-16 ; dossier présent sous `openspec/changes/archive/` ; `node scripts/verifier-docs.mjs` sans lien cassé — preuve : tâche 5.2 annotée puis `openspec archive durcir-conteneurs-de-service -y` : `openspec/changes/archive/2026-11-30-durcir-conteneurs-de-service/` ; spec principale : EXP-16 ajoutée, lien vers la fiche dans Purpose ; fiche et registre repointés ; `node scripts/verifier-docs.mjs` : aucune erreur
- [x] 3.4 Ajouter la réserve NAS d'EXP-07 à EXP-12 et EXP-16 à la ligne R-8 de `/docs/deploiement/recette-poste.md` si elle n'y figure pas — couvre AUD-DEP-33 — vérification : relecture ; R-8 cite les deux preuves attendues (`docker compose ps`, `docker inspect`, durée de démarrage de Keycloak) — preuve : ligne R-8 de `recette-poste.md` : `docker compose ps`, `docker stats`, `docker inspect` et durée de démarrage de Keycloak

## 4. Description des modules

- [ ] 4.1 Écrire dans le test des frontières le contrôle de concordance de design.md D3 (RD-3, RD-4) et constater qu'il échoue sur les sept `package-info` en écart (`catalog`, `mcp`, `projectintel`, `regintel`, `releaseradar`, `vulnintel`, `workspace`) et les quatre absents — couvre AUD-ARC-25 — vérification : `mvn -f argos-server/pom.xml test -Dtest=ModuleBoundariesTest` rouge, messages nommant chaque module en écart
- [ ] 4.2 Aligner les sept `package-info` sur la table selon design.md D4, en retirant la mention de la règle supprimée `catalogNEmprunteQueRlsEtErreurs` — couvre AUD-ARC-25 — vérification : le test de la tâche 4.1 ne signale plus que les modules sans `package-info`
- [ ] 4.3 Créer `package-info.java` pour `commun` (rôle selon ADR-0037, « aucun module »), `execution`, `horloge` et `observabilite` (rôle repris des commentaires de la table, « modules techniques transverses seulement ») — couvre AUD-ARC-25 — vérification : `mvn -f argos-server/pom.xml test -Dtest=ModuleBoundariesTest` vert ; aucun écart avec arc42 §5.6 (`/docs/architecture/arc42/05-vue-blocs.md:272-288`, inchangé)
- [ ] 4.4 Citer le nouveau contrôle dans arc42 §5.6 (paragraphe sur la table `TRANSVERSES`) et, si la règle n'y figure pas, dans `/docs/architecture/arc42/08-concepts-transverses.md` §8.11 (tests d'architecture) — couvre AUD-ARC-25 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 5. Vérifications d'intégration

- [ ] 5.1 Valider le changement et la documentation — vérification : `openspec validate consolider-decisions-et-modules --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 5.2 Recompter les statuts et la concordance — vérification : `grep -m1 Statut docs/architecture/adr/0*.md` : seuls ADR-0007, ADR-0012 et ADR-0039 restent « Proposé » ; `mvn -f argos-server/pom.xml test -Dtest=ModuleBoundariesTest` vert

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-ARC-14 (statut des six ADR) | aucune (`skip_specs`) | design.md D1, RD-1 | 1.1, 1.2, 2.1 | décisions du porteur du 2026-11-29 (réalisées) ; écart d'ADR-0039 ; `grep -m1 Statut` | partielle (décisions prises, application à faire) |
| AUD-ARC-14 (synchronisation) | aucune | design.md RD-2 | 2.2, 2.3, 5.2 | `node scripts/verifier-docs.mjs` ; relevé des mentions | non réalisée |
| AUD-ARC-14 (règle d'acceptation) | aucune | design.md D5, proposal.md Q-9 | 2.4 | décision du porteur du 2026-11-29 ; règle dans `adr/README.md` | partielle (décision prise, règle à écrire) |
| AUD-DEP-33 (fiche) | aucune | design.md D2 | 3.1, 3.4 | fiche relue ; `verifier-docs` | non réalisée |
| AUD-DEP-33 (archivage) | aucune | design.md DC-1, D2 | 1.1, 3.2, 3.3 | décision du porteur du 2026-11-29 ; `openspec/specs/exploitation-plateforme/spec.md` ; dossiers d'archive | partielle (décision prise, archivage à faire) |
| AUD-ARC-25 | aucune | design.md D3, D4, RD-3, RD-4 | 4.1 à 4.4, 5.2 | `ModuleBoundariesTest` (contrôle de concordance) | à écrire |

## Décisions du porteur

- Q-1 — ADR-0034 « Accepté » [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1].
- Q-2 — ADR-0035 « Accepté » [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D1].
- Q-3 — ADR-0038 « Accepté » [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D1].
- Q-4 — ADR-0039 maintenu « Proposé », écart consigné : la phrase « sans limiteur par jeton » pour les appels sortants contredit le limiteur NVD décidé le 2026-11-29 dans `debloquer-file-enrichissement` (COL-16 : 5 requêtes par 30 s sans clé, 50 avec clé) ; une acceptation ultérieure suppose d'abord de réviser ce point (tâche 1.2) [DÉCISION — porteur du projet, 2026-11-29, Q-4 ; design.md, D1].
- Q-5 — ADR-0040 « Accepté » [DÉCISION — porteur du projet, 2026-11-29, Q-5 ; design.md, D1].
- Q-6 — ADR-0041 « Accepté » [DÉCISION — porteur du projet, 2026-11-29, Q-6 ; design.md, D1].
- Q-7 — archiver `completer-configuration-conteneurs`, tâche 5.1 reportée à la recette R-8 de la fiche `exploitation-plateforme` ; « attendre la recette » écarté [DÉCISION — porteur du projet, 2026-11-29, Q-7 ; design.md, DC-1, D2].
- Q-8 — archiver `durcir-conteneurs-de-service`, tâche 5.2 reportée à la recette R-8 ; « attendre la recette » écarté [DÉCISION — porteur du projet, 2026-11-29, Q-8 ; design.md, DC-1, D2].
- Q-9 — règle « un ADR appliqué passe en Accepté, ou son écart est consigné, à la fusion du changement qui l'applique », écrite dans la section « Règles » de `/docs/architecture/adr/README.md` [DÉCISION — porteur du projet, 2026-11-29, Q-9 ; design.md, D5].
- Q-10 — contrôle de concordance dans le test des frontières [DÉCISION — recommandation appliquée sans objection du porteur, 2026-11-29, Q-10 ; design.md, D3].

## Workflow follow-up

- Mettre à jour le statut d'AUD-ARC-14, AUD-DEP-33 et AUD-ARC-25 dans le prochain état d'audit selon les décisions appliquées.
- Archiver ce changement uniquement sur demande explicite, après revue (`openspec archive consolider-decisions-et-modules`).
- Rappeler au porteur la recette R-8 sur le NAS (réserve d'EXP-07 à EXP-12 et EXP-16, tâches 5.1 et 5.2 reportées des deux changements archivés).
- Rappeler au porteur la révision de la phrase « sans limiteur par jeton » d'ADR-0039, préalable à son acceptation.
