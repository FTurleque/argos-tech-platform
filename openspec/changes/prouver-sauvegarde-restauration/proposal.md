# Proposition : rétablir et exécuter en continu l'essai de sauvegarde et de restauration

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

La seule preuve automatisée de la sauvegarde chiffrée et de la restauration ne démarre plus : `scripts/essai-sauvegarde-restauration.sh` copie `compose.yaml` dans un dossier jetable sans le script de garde de version `deploiement/postgres/verifier-version-donnees.sh`, que le service `postgres` prend pour point d'entrée ; Docker crée un dossier à la place du fichier monté, le point d'entrée ne lance rien et `docker compose up --wait postgres` échoue [EXISTANT — `/docs/audit/2026-12-05/README.md`, AUD-TST-34, Moyenne]. Aucun job de la CI ne lance cet essai, et le contrôle local ne déclenche que l'essai de la garde ; l'écart est passé inaperçu depuis l'introduction de la garde (`83acc73`, PR #98) [EXISTANT — AUD-TST-34]. Le reste à faire d'AUD-DEP-03 est le même : rétablir l'essai et fixer son exécution périodique [EXISTANT — `/docs/audit/2026-12-05/README.md`, AUD-DEP-03, Partiel].

L'essai est cité comme preuve par l'ADR-0035, arc42 §7.6, le registre des risques (R-10) et la règle « un changement de sauvegarde ou de restauration se prouve par cet essai » [EXISTANT — `/docs/architecture/adr/0035-comptes-et-isolation-des-bases.md:83`, `/docs/architecture/arc42/07-vue-deploiement.md:115`, `/docs/architecture/risks/register.md:16`, `.claude/rules/deploiement-configuration.md`].

## What Changes — Changements

- L'essai copie dans son dossier jetable tous les fichiers que `compose.yaml` monte pour les services qu'il démarre (`postgres`, `age`), garde de version comprise, et refuse de démarrer, avec un message qui nomme le fichier, si l'une de ces sources manque [PROPOSITION — action d'AUD-TST-34, étendue pour ne pas reproduire l'écart au prochain montage ajouté].
- Un échec du démarrage de PostgreSQL dans l'essai affiche la fin du journal du service au lieu de sortir en silence [PROPOSITION].
- Le job « outils » de l'intégration continue exécute l'essai à chaque pull request et à chaque push sur `main`, à côté de l'essai de la garde de version [PROPOSITION — action d'AUD-TST-34 ; AUD-DEP-03].
- L'essai s'exécute en outre chaque semaine sur `main` par un déclencheur planifié, pour détecter une image `postgres:18` ou `alpine` mise à jour qui le casserait sans qu'aucun fichier du dépôt ne change [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1].
- `.claude/scripts/verifier-changements.mjs` déclenche l'essai quand `compose.yaml`, `deploiement/postgres/`, `deploiement/age/` ou un script de sauvegarde ou de restauration change [PROPOSITION — action d'AUD-TST-34].
- Aucun comportement du produit ne change : ni les scripts de sauvegarde et de restauration, ni les cas EXP-01 à EXP-04 et EXP-20 de l'essai (`skip_specs: true`). Aucune migration.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — outillage de test et d'intégration continue ; les exigences EXP-01 à EXP-04 et EXP-20 d'`exploitation-plateforme` sont inchangées (`skip_specs: true` dans `.openspec.yaml`).

## Périmètre

### Inclus

- `scripts/essai-sauvegarde-restauration.sh` : préparation du dossier jetable (fichiers montés), contrôle des sources montées, journal en cas d'échec du démarrage.
- `.github/workflows/integration-continue.yml` (job `outils`), un workflow planifié hebdomadaire qui ne lance que l'essai sur `main`, `.claude/scripts/verifier-changements.mjs` et son test (`.claude/hooks/hooks.test.mjs`).
- Documentation : arc42 §7.6 et §8.11, `.claude/README.md` si la liste des contrôles y figure, registre des risques R-10.

### Exclu

- Les cas de l'essai propres au chiffrement par age (EXP-20-S1 à S5) et `scripts/restaurer-base.sh` : changement actif `durcir-sante-et-sauvegardes` (tâche 3.4 non cochée) ; ce changement n'en modifie aucun.
- La périodicité de l'exercice manuel de restauration de bout en bout (recette R-6, Q-4 de la fiche `exploitation-plateforme`) : question ouverte qui reste au porteur.
- La restauration partielle silencieuse décrite dans la preuve d'origine d'AUD-DEP-03 (`psql` sans arrêt à la première erreur) : déjà corrigée, `scripts/restaurer-base.sh` recharge chaque base dans une seule transaction et s'arrête à la première erreur [EXISTANT — `/docs/deploiement/synology-et-pc.md:286`].

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Intégration continue (job `outils`) | exécute l'essai avec le Docker de l'exécuteur | [PROPOSITION] |
| Développeur, agent de codage | voit l'essai relancé par `verifier-changements.mjs` quand il touche la sauvegarde | [PROPOSITION] |
| Porteur du projet | a tranché l'exécution planifiée hebdomadaire sur `main` (Q-1) le 2026-12-05 ; reçoit l'avis d'échec d'une exécution planifiée | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Copie de `compose.yaml` et du seul `initialiser-bases.sh` dans `deploiement/postgres` | [EXISTANT] | `scripts/essai-sauvegarde-restauration.sh:68-73` |
| Point d'entrée et montage de la garde de version | [EXISTANT] | `compose.yaml:45`, `:81` ; `deploiement/postgres/verifier-version-donnees.sh` |
| Démarrage de PostgreSQL, sortie masquée, sous `set -eu` | [EXISTANT] | `scripts/essai-sauvegarde-restauration.sh:12`, `:169`, `:255` (`>/dev/null 2>&1`) |
| Mécanisme reproduit (dossier créé à la place du fichier, `up --wait` en échec) | [EXISTANT] | AUD-TST-34 (conteneurs jetables, 2026-12-02) ; essai complet non lancé par l'audit |
| Aucun job ne lance l'essai | [EXISTANT] | `.github/workflows/integration-continue.yml:120-167` (job `outils` : seul `essai-garde-version-base.sh`, `:154-155`) |
| Déclenchement local limité à l'essai de la garde | [EXISTANT] | `.claude/scripts/verifier-changements.mjs:30-31` (`version-base`) |
| Dernier essai réussi | [EXISTANT] | `openspec/changes/durcir-sante-et-sauvegardes/tasks.md:16-17` (2026-11-29, avant `83acc73`) |
| Protection de `main` sur les jobs existants, dont « scripts » | [DÉCISION] | `/docs/architecture/arc42/08-concepts-transverses.md:395` (porteur, 2026-12-01) |
| Docker disponible dans le job `outils` | [EXISTANT] | `.github/workflows/integration-continue.yml:155` (essai de la garde, Docker requis) |
| Aucun déclencheur planifié dans les workflows du dépôt | [EXISTANT] | `.github/workflows/*.yml` (aucun `schedule:` à HEAD `8ec6271`) |
| Essai exécuté chaque semaine sur `main`, en plus de chaque pull request | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-1) |

## Écarts constatés

- Lignes citées par l'audit : `verifier-changements.mjs:29-30` sont `:30-31` à HEAD `8ec6271` ; les autres preuves tiennent (`essai…:68-73`, `:169`, `compose.yaml:45`, `:81`).
- La preuve d'AUD-DEP-03 (restauration par `gunzip | psql`, « À tester au moins une fois ») ne correspond plus au guide : la restauration passe par `scripts/restaurer-base.sh`, transactionnelle (`/docs/deploiement/synology-et-pc.md:273-288`). Seul le reste à faire du 02/12 (essai et exécution périodique) est traité.
- arc42 §7.6 et le registre R-10 renvoient la périodicité à « Q-4 de `fiabiliser-sauvegarde-et-roles-base` », changement archivé ; la question vit dans la fiche `exploitation-plateforme` (Q-4). Les renvois sont repointés (tâche 3.2).

## Impact

- **Composants** (arc42 §5) : aucun composant du système ; outillage (scripts d'essai, intégration continue, contrôle local).
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune ; aucune migration ; l'essai ne crée que la pile jetable `argos-essai-sauvegarde`.
- **Sécurité, confidentialité, droits** : aucune ; paire de clés age générée et supprimée dans le dossier jetable, jeton de CI inchangé (lecture seule).
- **Exploitation et observabilité** : durée du job `outils` allongée par la construction de l'image `argos-age` et le démarrage de PostgreSQL (mesure à consigner, tâche 2.3).
- **Documentation durable à mettre à jour** : arc42 §7.6 et §8.11, registre des risques R-10, `.claude/README.md`.
- **ADR** : aucun nouvel ADR ; ADR-0034 et ADR-0035 (Acceptés) inchangés.
- **Dépendances entre changements** : `durcir-sante-et-sauvegardes` (EXP-20, tâche 3.4 ouverte) a besoin d'un essai qui démarre pour prouver la restauration chiffrée ; appliquer ce changement **avant** sa tâche 3.4. Les deux changements touchent `scripts/essai-sauvegarde-restauration.sh` : ce changement ne modifie que la préparation du dossier jetable (`:68-73`) et le démarrage (`:169`, `:255`), pas les cas de chiffrement.

## Conception requise

allégée — outillage ; la conception fixe la liste des fichiers copiés, le contrôle des sources et l'emplacement dans la CI.

## Questions ouvertes

Q-1 est tranchée par le porteur du projet le 2026-12-05. Q-2 (jour et heure de l'exécution hebdomadaire) reste ouverte. La périodicité de l'exercice manuel de bout en bout (Q-4 de la fiche `exploitation-plateforme`) reste ouverte, hors de ce changement.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | En plus de chaque pull request, l'essai est-il exécuté de façon planifiée (par exemple chaque semaine sur `main`, pour détecter une image `postgres:18` ou `alpine` mise à jour qui le casserait), et à quelle fréquence ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05 ; design.md, D3] : oui, chaque semaine sur `main`, par un déclencheur planifié, en plus de chaque pull request (tâches 2.4, 2.6) | porteur du projet |
| Q-2 | Quels jour et heure fixes pour l'exécution hebdomadaire ? | ouverte : le workflow porte lundi 05:00 UTC [PROPOSITION], à confirmer ou à remplacer (tâche 2.6) | porteur du projet |
