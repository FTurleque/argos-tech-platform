# Conception : consolider les décisions et la description des modules

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — gouvernance, documentation et test de structure ; aucune section technique (contrats, persistance, transactions) n'est concernée.

## Contexte technique

- Les ADR sont dans `docs/architecture/adr/` (ligne `- **Statut** :`) ; leur statut figure aussi dans l'index `docs/architecture/adr/README.md` et dans le tableau d'arc42 §9.1 `docs/architecture/arc42/09-decisions.md`, qui doivent rester synchronisés [EXIGENCE — `/docs/architecture/adr/README.md`, règle 5]. Le précédent circuit de décision (DC-1 de `ecrire-decisions-architecture-socle`) reste la référence [EXISTANT — `/openspec/changes/archive/2026-11-26-ecrire-decisions-architecture-socle/design.md`].
- L'archivage OpenSpec (`openspec archive <change>`) fusionne les deltas `ADDED` du changement dans la spec principale et déplace le dossier sous `openspec/changes/archive/` ; il signale les tâches non cochées [EXISTANT — CLI openspec 1.14.3].
- Le test des frontières tient la table `ALLOWED` (module → modules autorisés) et l'ensemble `TRANSVERSES` (`observabilite`, `horloge`, `execution`, `conservation`, `commun`) [EXISTANT — `argos-server/src/test/java/io/argos/architecture/ModuleBoundariesTest.java:41-85`]. Chaque `package-info.java` de module porte une ligne `<p>Dépendances autorisées : …` suivie de « Vérifiées par {@code ModuleBoundariesTest} », sans que rien ne le vérifie [EXISTANT — AUD-ARC-25].

- [DÉCISION — porteur du projet, 2026-11-29, Q-1 à Q-9] ADR-0034, 0035, 0038, 0040 et 0041 passent « Accepté » ; ADR-0039 reste « Proposé », écart consigné (D1) ; archivage de `completer-configuration-conteneurs` et `durcir-conteneurs-de-service`, recette NAS reportée à la recette R-8 (DC-1, D2) ; règle d'acceptation à la fusion (D5). Q-10 : recommandation de D3 appliquée sans objection du porteur, 2026-11-29.

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-ARC-14, AUD-DEP-33 et AUD-ARC-25, sans exigence de capacité.

## Objectifs et non-objectifs

**Objectifs :**
- Un statut écrit qui reflète la décision du porteur du 2026-11-29, et seulement elle : cinq ADR « Accepté », ADR-0039 « Proposé » avec écart consigné.
- Deux changements actifs fusionnés archivés (décision du porteur, Q-7, Q-8), avec une réserve NAS visible dans la fiche.
- Une règle de gouvernance qui empêche la réapparition d'ADR appliqués restés « Proposé » (D5).
- Une description de paquet qui ne peut plus diverger de la table vérifiée sans faire échouer la construction.

**Non-objectifs :**
- Trancher un statut d'ADR ou un archivage à la place du porteur.
- Modifier la table `ALLOWED`, arc42 §5.6 ou une frontière de module.
- Exécuter la recette NAS.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Modules de §5.6 (`api`, `mcp`, `alerting`, `impact`, `regintel`, `signal`, `inventory`, `projectintel`, `vulnintel`, `releaseradar`, `catalog`, `aigateway`, `workspace`, `ingestion`, `scm`, `audit`) | `package-info.java` aligné sur la table | changer de dépendances | modifié (documentation de paquet) |
| Modules techniques transverses `observabilite`, `horloge`, `execution`, `commun` | `package-info.java` créé | porter du code métier | modifié (documentation de paquet) |
| Test des frontières (`ModuleBoundariesTest`) | contrôle de concordance `package-info` / table (D3) | assouplir une règle | modifié |
| Registre des ADR (`docs/architecture/adr/`, index, arc42 §9.1) | statuts décidés ; écart d'ADR-0039 ; règle d'acceptation (D5) | réécrire la décision d'un ADR | modifié (documentation) |

## Modèle de domaine et invariants

Non applicable — aucun modèle. Invariants documentaires vérifiables :
- RD-1 : un ADR ne change de statut que sur décision du porteur, datée dans le champ « Décideurs » ou une note.
- RD-2 : le statut d'un ADR est identique dans son fichier, dans `adr/README.md`, dans arc42 §9.1 et dans toute mention « ADR-NNNN, <statut> » de `docs/`.
- RD-3 : pour chaque module de `ALLOWED`, l'ensemble des modules cités dans la ligne « Dépendances autorisées » de son `package-info` est égal à l'ensemble de la table ; un module transverse dit « modules techniques transverses seulement » (et `commun` : « aucun module »).
- RD-4 : tout module de `ALLOWED` a un `package-info.java`.

## Traitements et interactions

### DC-1 — Archivage d'un changement actif déjà fusionné

Question : dans quel ordre basculer les statuts de la fiche et archiver, et que faire de la recette NAS ? Type : organigramme (flowchart). Vue cible. Concerne AUD-DEP-33.

```mermaid
flowchart TD
    A[Changement actif fusionné, tâche NAS non cochée] --> B[Relire les preuves du code à la révision courante]
    B --> C[Fiche : EXP en EXISTANT avec réserve NAS, recette R-8]
    C --> D[Décision du porteur 2026-11-29, Q-7 et Q-8 : archiver]
    D --> E[Tâche NAS annotée : reportée à R-8]
    E --> F[openspec archive]
    F --> G[Spec principale exploitation-plateforme enrichie]
    G --> V[Lien Purpose vers la fiche vérifié, statuts de la fiche selon les preuves]
    V --> H[Fiche : liens repointés vers la spec principale]
    H --> I[node scripts/verifier-docs.mjs]
```

Explication : la bascule en [EXISTANT] repose sur le code fusionné et ne dépend pas de l'archivage. L'archivage des deux changements est décidé [DÉCISION — porteur du projet, 2026-11-29, Q-7, Q-8] ; « attendre la recette » est écarté ; la recette sur le NAS (tâches 5.1 et 5.2) est reportée à la recette R-8 de la fiche `exploitation-plateforme`. L'archivage reste une tâche à exécuter (`openspec archive`), suivie des vérifications d'`openspec/config.yaml` (`operations.archive.guidance`) : lien vers la fiche durable dans Purpose, statuts de la fiche selon les preuves, liens des fiches repointés vers les specs principales, `node scripts/verifier-docs.mjs`.

## États et transitions

Non applicable — statuts d'ADR définis par `/docs/architecture/adr/README.md` ; aucun ajouté.

## Contrats d'interface

Non applicable — aucun contrat.

## Persistance et intégrité

Non applicable — aucune migration.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Non applicable — aucun changement du code ; ADR-0035 passe « Accepté » [DÉCISION — porteur du projet, 2026-11-29, Q-2].

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Retour arrière : un statut appliqué par erreur se corrige par un nouveau commit (règle 1 du README des ADR) ; un archivage se défait par `git revert` du commit d'archivage. Le contrôle D3 ne change rien à l'exécution du serveur.

## Décisions, alternatives et compromis

### D1 — Recommandation par ADR « Proposé » appliqué

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1 à Q-6]
- **Choix** : statuts appliqués selon le tableau ci-dessous, preuves relues à la révision d'application.

| ADR | Décision du porteur (2026-11-29) | Preuve dans le dépôt (relue le 2026-11-29) |
|---|---|---|
| 0034 Intégration continue, Renovate | Accepté (Q-1) | `.github/workflows/integration-continue.yml` ; `renovate.json` |
| 0035 Comptes et isolation des bases | Accepté (Q-2) | `db/migration/V22__roles_connexion_et_technique.sql` ; règle EXP-05 déjà [DÉCISION] du porteur du 2026-11-24 (`/docs/specifications/exploitation-plateforme.md:68`) |
| 0038 Configuration de l'IHM à l'exécution | Accepté (Q-3) | `argos-ui/src/session/configuration.ts` |
| 0039 Traitements de fond, événements, appels sortants | Proposé, écart consigné (Q-4) | `ClientsHttpCommunsTest`, `ObservateursEvenementsTest`, `AppelsReseauHorsTransactionTest` (21 fichiers citent l'ADR) ; écart : « Conséquences neutres / compromis » écrit « sans limiteur par jeton », contredit par le limiteur NVD de `debloquer-file-enrichissement` (COL-16 : 5 requêtes par 30 s sans clé, 50 avec clé) |
| 0040 Pagination des listes | Accepté (Q-5) | `argos-server/src/main/java/io/argos/commun/Pagination.java`, `api/DemandePage.java` (14 fichiers) |
| 0041 Conservation des données journalisées | Accepté (Q-6) | module `io.argos.conservation` ; `ConservationCompleteTest` (17 fichiers) |

- **Justification** : un ADR appliqué par le code et vérifié par un test versionné remplit le critère « décision validée » retenu le 2026-11-24 pour les ADR fondateurs ; ADR-0039 ne le remplit pas tant que son texte contredit une décision postérieure du porteur.
- **Écart d'ADR-0039** : consigné dans le fichier de l'ADR, dans une section de notes ajoutée en fin de fichier (le gabarit n'en prévoit pas), sans réécrire « Décision » ni « Conséquences », et dans la ligne d'ADR-0039 d'arc42 §9.1, avec renvoi à `debloquer-file-enrichissement` ; une acceptation ultérieure suppose d'abord de réviser la phrase « sans limiteur par jeton ».
- **Alternatives écartées** : appliquer les statuts sans décision — contraire à RD-1 ; laisser les six ADR « Proposé » sans écart consigné — maintient AUD-ARC-14 ; accepter ADR-0039 en l'état — écarté par le porteur (Q-4) : le texte accepté contredirait COL-16.
- **Compromis** : AUD-ARC-14 reste Partiel pour ADR-0039 jusqu'à la révision de son texte.
- **ADR** : sans objet (décision sur les statuts).

### D2 — Bascule de la fiche avant l'archivage

- **Statut** : [PROPOSITION] — action d'AUD-DEP-33 ; archivage et report de la recette NAS : [DÉCISION — porteur du projet, 2026-11-29, Q-7, Q-8]
- **Choix** : EXP-07 à EXP-12 et EXP-16 passent en [EXISTANT — code fusionné, preuve] avec la réserve « non vérifié sur le NAS (recette R-8) », avant et indépendamment de l'archivage (DC-1) ; les deux changements sont ensuite archivés, leur recette sur le NAS étant reportée à la recette R-8.
- **Justification** : le code est livré (`compose.yaml`, `Dockerfile`, `deploiement/keycloak/Dockerfile`, `scripts/verifier-configuration.mjs`, cités par AUD-DEP-33) ; la seule réserve réelle est la recette sur le matériel cible.
- **Alternatives écartées** : [EXIGENCE] — le comportement n'est pas qu'attendu, il est observé ; attendre l'archivage — laisse la fiche fausse jusqu'à l'archivage ; attendre la recette NAS avant d'archiver — écarté [DÉCISION — porteur du projet, 2026-11-29, Q-7, Q-8].
- **Compromis** : la fiche cite encore le dossier du changement actif jusqu'à l'archivage ; la réserve NAS reste ouverte jusqu'à la recette R-8.
- **ADR** : non : décision locale.

### D3 — Contrôle de concordance `package-info` / table

- **Statut** : [DÉCISION — recommandation appliquée sans objection du porteur, 2026-11-29, Q-10] pour l'emplacement ; forme du contrôle : [PROPOSITION]
- **Choix** : un test de plus dans le test des frontières, qui, pour chaque module de `ALLOWED`, lit `argos-server/src/main/java/io/argos/<module>/package-info.java`, extrait de la phrase « Dépendances autorisées » les modules nommés (`{@code x}`, `{@code x.paquet}`, `{@link io.argos.x.Classe}`) et compare l'ensemble obtenu, restreint aux modules de la table, à `ALLOWED.get(module)` (le module lui-même et les modules de `TRANSVERSES`, accessibles à tous, peuvent s'y citer en plus) ; un module de `TRANSVERSES` écrit exactement « modules techniques transverses seulement. » (`commun` : « aucun module. »), un module sans dépendance « aucune. ». Fichier absent = échec (RD-4).
- **Justification** : la table vit dans ce test ; le contrôle échoue dans la même construction Maven que la règle qu'il décrit, sans dupliquer la table dans un script Node.
- **Alternatives écartées** : contrôle dans `scripts/verifier-docs.mjs` — écarté (Q-10) : devrait relire la table Java par expression régulière ; supprimer la ligne des `package-info` et renvoyer à arc42 §5.6 — perd l'information au plus près du code.
- **Compromis** : le format de la phrase devient contraint ; les précisions entre parenthèses (classe empruntée) restent permises tant qu'elles ne citent pas un module hors table.
- **ADR** : non : décision locale.

### D4 — Cible de chaque `package-info`

- **Statut** : [PROPOSITION] — dérivée de la table, qui fait foi.

| Module | Écrit aujourd'hui | Cible (table `ALLOWED`) |
|---|---|---|
| `catalog` | `audit` ; `workspace` « règle `catalogNEmprunteQueRlsEtErreurs` » | `workspace` (`LectureMembres`) |
| `mcp` | … `alerting`, `projectintel`, `audit` | sans `projectintel` |
| `projectintel` | `inventory`, `scm`, `workspace` | `inventory`, `scm` |
| `regintel` | `signal`, `catalog`, `aigateway`, `ingestion`, `scm`, `workspace` | `catalog`, `aigateway`, `ingestion`, `scm` |
| `releaseradar` | `signal`, `catalog` | `catalog` |
| `vulnintel` | `signal`, `catalog` | `signal` |
| `workspace` | `audit` | aucune |
| `commun` | absent | à créer : rôle (ADR-0037), « aucun module » |
| `execution`, `horloge`, `observabilite` | absents | à créer : rôle (commentaires de `ALLOWED`), « modules techniques transverses seulement » |

Les autres `package-info` (dont `impact` et `signal`, alignés par `468bf74`) concordent à la révision du 2026-11-29 ; le contrôle D3 le confirmera.

### D5 — Règle d'acceptation à la fusion

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-9]
- **Choix** : la section « Règles » de `/docs/architecture/adr/README.md` porte la règle « un ADR appliqué passe en Accepté, ou son écart est consigné, à la fusion du changement qui l'applique ».
- **Justification** : AUD-ARC-14 résulte d'ADR appliqués dont le statut n'a pas suivi la fusion ; la règle attache la bascule à l'événement qui la rend vraie.
- **Alternatives écartées** : revue périodique des statuts — laisse l'écart ouvert entre deux revues ; aucune règle — reproduit AUD-ARC-14.
- **Compromis** : la revue de chaque changement qui applique un ADR vérifie son statut ; le contrôle automatique fichier = index = §9.1 reste porté par `actualiser-arc42-et-points-entree` (AUD-DOC-24).
- **ADR** : non : règle de gouvernance du registre.

## Risques

- Une preuve citée bouge avant l'application → la tâche 2.1 relit chaque preuve à la révision d'application.
- ADR-0039 maintenu « Proposé » → écart consigné (tâche 1.2), AUD-ARC-14 reste Partiel pour cet ADR jusqu'à la révision de la phrase « sans limiteur par jeton ».
- Archivage avec une tâche non cochée → la tâche NAS est annotée « reportée à la recette R-8 » avant l'archivage [DÉCISION — porteur du projet, 2026-11-29, Q-7, Q-8].
- Écriture concurrente de `09-decisions.md` par `actualiser-arc42-et-points-entree` → appliquer les deux changements sur la même révision du fichier.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » (sept `package-info` en écart au lieu de neuf, ligne arc42 déplacée, EXP-05 décidé sous ADR « Proposé », autres [PROPOSITION] de la fiche hors constat). Traitement : tâches 1.2, 2.1 à 2.3, 3.1, 4.1 à 4.3.

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-ARC-14 | revue | `grep -m1 Statut docs/architecture/adr/0*.md` comparé aux décisions (cinq « Accepté », ADR-0039 « Proposé ») ; écart d'ADR-0039 présent dans l'ADR et §9.1 ; RD-2 | réalisée |
| AUD-DEP-33 | revue, contrôle documentaire | fiche relue ; `openspec list` sans les deux changements ; vérifications post-archivage (`operations.archive.guidance`) ; `node scripts/verifier-docs.mjs` | réalisée |
| AUD-ARC-25 | architecture | test de concordance du test des frontières (D3), rouge sur un `package-info` faux, vert après alignement | réalisée |

## Documentation durable impactée

- ADR-0034, 0035, 0038, 0040, 0041 (statut) ; ADR-0039 (écart consigné) ; `/docs/architecture/adr/README.md` (index, « Règles ») ; `/docs/architecture/arc42/09-decisions.md` ; `/docs/architecture/arc42/08-concepts-transverses.md` (mentions de statut).
- `/docs/specifications/exploitation-plateforme.md`.
- `package-info.java` des modules ; aucun diagramme, aucune section d'arc42 §5 (déjà concordante).

## Questions ouvertes

Aucune : Q-1 à Q-9 tranchées par le porteur du projet le 2026-11-29 ; Q-10 : recommandation de D3 appliquée sans objection du porteur (proposal.md, « Questions ouvertes »).
