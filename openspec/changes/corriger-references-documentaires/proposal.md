# Proposition : corriger les références documentaires

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Trois écarts de la documentation ont la même cause : une référence (méthode de test, statut de tâche, diagramme) a suivi le code ou la livraison sans que le contrôle documentaire ne le voie [EXISTANT — `/docs/audit/2026-11-28/sprints.md`, « Sprint 6 — Documentation alignée »].

- La fiche `comptes-acces` cite comme preuve de QS-02 une méthode de test supprimée par la PR #79, et `scripts/verifier-docs.mjs` retire l'ancre des chemins cités sans la contrôler [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-DOC-27].
- Le registre des spécifications (paragraphe du lot 18) et la fiche `profils-veille` contredisent encore la livraison : « Tâche 3.1 décochée … P-13 à valider » contre une tâche cochée et une décision K1, « pas de capacité `regintel` » contre une veille réglementaire livrée qui sert le profil `expert-metier` [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-DOC-07, vérification du 28/11 : trois passages sur cinq corrigés].
- Quatre diagrammes de conception de changements archivés les 25-27 novembre ne se rendent pas à cause d'un « ; » dans un message ou une note de séquence, et le contrôle exclut les archives [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-DOC-28].

L'ordre interne du sprint 6 commence par AUD-DOC-27 [EXISTANT — `/docs/audit/2026-11-28/sprints.md`].

## What Changes — Changements

- Retirer de `/docs/specifications/comptes-acces.md:198` la référence `ParcoursIaTest.java#iag02S1DonneeConfidentielleRefuseeEtJournalisee` (ou la repointer vers un test existant qui prouve la même chose), en gardant la référence valide à `PasserelleIaUnitaireTest.java#iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee` [PROPOSITION — action d'AUD-DOC-27].
- Faire échouer `scripts/verifier-docs.mjs` sur un chemin cité `*.java#nom` dont le fichier ne déclare pas de méthode `nom` [PROPOSITION — action d'AUD-DOC-27].
- Corriger dans `/docs/specifications/README.md` le paragraphe du lot 18 (tâche 3.1 cochée, P-13 et P-18 décidées par K1 et K2) et dans `/docs/specifications/profils-veille.md` les deux mentions « pas de capacité `regintel` », selon les preuves du code [PROPOSITION — action d'AUD-DOC-07].
- Faire contrôler par `scripts/verifier-docs.mjs` qu'une tâche citée comme cochée ou décochée dans le registre des spécifications l'est dans le `tasks.md` du changement nommé [PROPOSITION — action d'AUD-DOC-07].
- Remplacer, dans les quatre `design.md` archivés, le « ; » des messages et notes de séquence (correction de forme, sans changement de sens) [PROPOSITION — action d'AUD-DOC-28].
- Faire refuser par `scripts/verifier-docs.mjs` un « ; » dans un message ou une note de `sequenceDiagram`, dans tous les blocs Mermaid du dépôt, archives de changements comprises [PROPOSITION — action d'AUD-DOC-28].
- Aucun comportement du système ne change (**BREAKING** : aucun). Aucune migration Flyway.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — documentation et outillage de contrôle documentaire, sans comportement contractuel (`skip_specs: true` dans `.openspec.yaml`).

## Périmètre

### Inclus

- `/docs/specifications/comptes-acces.md` (ligne 198), `/docs/specifications/README.md` (paragraphe du lot 18), `/docs/specifications/profils-veille.md` (lignes 10 et 90).
- `openspec/changes/archive/2026-11-25-durcir-autorisations-et-debits/design.md`, `2026-11-26-extraire-noyau-commun/design.md`, `2026-11-27-accelerer-requetes-chaudes/design.md`, `2026-11-27-retenir-importer-et-paginer/design.md` (blocs Mermaid seulement).
- `scripts/verifier-docs.mjs` et `scripts/verifier-docs.test.mjs` : ancres de méthode, statut de tâche cité, « ; » de séquence (archives comprises).

### Exclu

- Le contrôle des liens et des chemins cités dans les archives : elles décrivent le dépôt à leur date et ne suivent pas les renommages (`scripts/verifier-docs.mjs:35-40`) ; seule la règle de syntaxe Mermaid s'y étend.
- Le rendu `mmdc` des archives (`--rendu`) : non retenu (design.md D3).
- Les contrôles d'inventaire d'arc42 (statuts d'ADR, migrations, tâches planifiées, versions) : changement `actualiser-arc42-et-points-entree`.
- La documentation du client desktop (AUD-DOC-04) : changement `securiser-publication-desktop`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Développeur, agent de codage | corrige les références, écrit les règles et leurs tests | [PROPOSITION] |
| Lecteur des fiches et du registre | lit une preuve de couverture qui existe et un état conforme aux tâches | [PROPOSITION] |
| Intégration continue | exécute `node scripts/verifier-docs.mjs --rendu` et les tests `node --test scripts/*.test.mjs` | [EXISTANT] — `.github/workflows/integration-continue.yml:132`, `:141` |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Référence à une méthode supprimée dans la fiche `comptes-acces` | [EXISTANT] | `/docs/specifications/comptes-acces.md:198` ; `grep -n "void " argos-server/src/test/java/io/argos/chain/ParcoursIaTest.java` : aucune méthode `iag02S1…` ; méthode retirée par `b29e815` (AUD-DOC-27) |
| Référence valide voisine | [EXISTANT] | `argos-server/src/test/java/io/argos/aigateway/PasserelleIaUnitaireTest.java:219` |
| Ancre retirée sans contrôle | [EXISTANT] | `scripts/verifier-docs.mjs:157-171` (`cheminsCites`, « ancre et numéro de ligne retirés ») |
| Paragraphe du lot 18 contraire aux tâches | [EXISTANT] | `/docs/specifications/README.md:206` (« Tâche 3.1 décochée … [PROPOSITION] P-13, à valider », « [PROPOSITION] P-18 ») contre `openspec/changes/archive/2026-11-20-automatiser-chaine-veille/tasks.md:62` (« - [x] 3.1 ») et `proposal.md:161`, `:166` (P-13 [DÉCISION] K1, P-18 [DÉCISION] K2) |
| « pas de capacité `regintel` » | [EXISTANT] | `/docs/specifications/profils-veille.md:10`, `:90` contre `/docs/specifications/veille-reglementaire.md:9` (« livrée ») et `argos-server/src/main/java/io/argos/alerting/RappelsReglementaires.java:43` (`PROFIL = "expert-metier"`, rappels aux membres dont le profil est actif, PRF-06) |
| Quatre blocs Mermaid archivés en échec | [EXISTANT] | `durcir-autorisations-et-debits/design.md:66`, `extraire-noyau-commun/design.md:146`, `retenir-importer-et-paginer/design.md:118` (« ; » dans un message), `accelerer-requetes-chaudes/design.md:98` (« ; » dans une note) — relevé du 2026-11-29 |
| Archives exclues du contrôle | [EXISTANT] | `scripts/verifier-docs.mjs:37-40` (`EXCLUS`) |
| Les diagrammes DC d'un changement restent dans son `design.md` | [EXIGENCE] | `/docs/architecture/diagrams/README.md:59` |
| Mermaid seul format de diagramme | [EXIGENCE] | ADR-0005 (Accepté) |

## Écarts constatés

- **Lignes citées qui ont bougé (AUD-DOC-28)** : l'audit cite la ligne d'ouverture de chaque bloc (`design.md:57`, `:137`, `:89`, `:102`) ; les lignes fautives sont `:66`, `:146`, `:98` et `:118`. Pour `accelerer-requetes-chaudes`, le « ; » est dans une **note** (`Note over MA: plans calculés en mémoire ; résumé IA …`), pas dans un message : la règle doit couvrir les deux.
- **Nom de la méthode valide (AUD-DOC-27)** : l'audit cite `PasserelleIaUnitaireTest.java:219` sans nom ; la méthode s'appelle `iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee`, nom différent de celui de la méthode supprimée de `ParcoursIaTest`.
- **Ligne citée (AUD-DOC-07)** : `/docs/specifications/veille-reglementaire.md` porte « livrée » à la ligne 9 (l'audit cite `:10`).
- Le modèle de fiche (`/docs/specifications/_modele-fiche-capacite.md:17`) n'a pas reçu le statut « implémentée, non archivée » proposé par l'action d'AUD-DOC-07 ; les statuts du registre ont été passés à « livrée » par `1e96b80`, ce qui rend ce statut inutile pour les cinq capacités visées. Non repris.

## Impact

- **Composants** (arc42 §5) : aucun composant du système ; outillage de contrôle documentaire (`scripts/verifier-docs.mjs`).
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune ; aucune migration.
- **Sécurité, confidentialité, droits** : aucune.
- **Exploitation et observabilité** : la construction (étape `verifier-docs` de l'intégration continue) échoue sur trois nouvelles classes d'erreur.
- **Documentation durable à mettre à jour** : `/docs/specifications/comptes-acces.md`, `/docs/specifications/README.md`, `/docs/specifications/profils-veille.md` ; description du contrôle documentaire dans arc42 §8.11 (`/docs/architecture/arc42/08-concepts-transverses.md`, « Intégration continue ») ; quatre `design.md` archivés (forme des blocs Mermaid).
- **ADR** : aucun nouvel ADR ; ADR-0005 inchangé.
- **Dépendances entre changements** : `actualiser-arc42-et-points-entree` ajoute lui aussi des contrôles à `scripts/verifier-docs.mjs` ; appliquer ce changement d'abord (ordre du sprint 6 : AUD-DOC-27 en tête).

## Conception requise

allégée — outillage documentaire local ; la conception fixe la forme de trois règles et la correction des quatre blocs.

## Questions ouvertes

Aucune question bloquante. Les corrections sont des corrections de forme ou de concordance avec des faits versionnés ; aucune décision du porteur n'est modifiée.
