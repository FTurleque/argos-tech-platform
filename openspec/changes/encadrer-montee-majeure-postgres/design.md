# Conception : Épingler la version majeure de PostgreSQL et encadrer sa montée

**Niveau de conception** : complète. Démarrage du service de données, procédure d'exploitation et outillage de dépendances ; les choix sont tranchés par le porteur du projet le 2026-11-30 (proposal.md, Q-1 à Q-4).

## Contexte technique

- [EXISTANT] `compose.yaml:37-80` : service `postgres`, `image: postgres:19`, `user: postgres` (999), ancre `*durcissement`, `command` qui commence par `postgres` (point d'entrée de l'image conservé), volume `argos-pgdata:/var/lib/postgresql`, script `initialiser-bases.sh` monté dans `/docker-entrypoint-initdb.d`, contrôle de santé `pg_isready`.
- [EXISTANT] Le point d'entrée de l'image initialise `PGDATA` quand il ne contient pas de `PG_VERSION`, puis exécute `/docker-entrypoint-initdb.d` ; à partir de PostgreSQL 18, `PGDATA` vaut `/var/lib/postgresql/<majeure>/docker` (AUD-DEP-35).
- [EXISTANT] `e2e/compose.yaml:14` : `image: postgres:19`, données en `tmpfs`.
- [EXISTANT] `application.properties:29-37` : Dev Services de test sans `image-name` ; image par défaut de Quarkus (`postgres:18` au journal du 2026-11-30).
- [EXISTANT] `renovate.json:45-50` : majeures désactivées pour `node`, `maven`, `eclipse-temurin`.
- [EXISTANT] `scripts/verifier-configuration.mjs` : contrôles de cohérence entre `compose.yaml`, `.env.example` et les Dockerfile, exécutés par la CI.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| EXP-27 (S1, S3) | D2 ; Traitements et interactions | DC-1 |
| EXP-27 (S2) | D2 ; Gestion des erreurs | DC-1 |
| EXP-27 (S4) | D3 | DC-2 |
| EXP-27 (S5) | D1 | — |
| Renovate (sans exigence) | D4 | — |

## Objectifs et non-objectifs

**Objectifs :**
- Rendre impossible un démarrage silencieux sur une base vide après un changement de version majeure.
- Tester la version qui est déployée.

**Non-objectifs :**
- Monter en PostgreSQL 19 (Q-1) ; documenter `pg_upgrade` (Q-2).
- Changer les scripts de sauvegarde ou de restauration : la procédure les emploie tels quels.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| PostgreSQL (service `postgres`) | Image `postgres:18` ; garde de version au démarrage avant le point d'entrée de l'image | Créer une base sur un volume qui porte les données d'une autre majeure ; demander une capacité ou l'utilisateur root | modifié |
| Outillage d'exploitation (`deploiement/postgres/`) | Nouveau script de garde, monté en lecture seule | Modifier les fichiers du volume | nouveau |
| Quarkus Backend (configuration de test) | Dev Services épinglés sur `postgres:18` | — | modifié |
| Outillage du dépôt (`renovate.json`, `scripts/verifier-configuration.mjs`) | Majeures de `postgres` désactivées ; même majeure exigée aux trois emplacements | — | modifié |

## Modèle de domaine et invariants

- **INV-1** La version majeure de l'image de base est la même dans `compose.yaml`, `e2e/compose.yaml` et les Dev Services de test (EXP-27-S5).
- **INV-2** Le point d'entrée de l'image n'est appelé que si `PGDATA` contient un `PG_VERSION` égal à la majeure de l'image, ou si aucun dossier de données d'une autre majeure n'existe dans le volume (EXP-27-S1 à S3).
- **INV-3** La garde ne lit que le volume ; elle n'écrit, ne déplace et ne supprime rien.

## Traitements et interactions

```mermaid
sequenceDiagram
    participant Compose as docker compose up
    participant Garde as verifier-version-donnees.sh
    participant Volume as volume argos-pgdata
    participant Entree as docker-entrypoint.sh (image)
    Compose->>Garde: démarrage du conteneur postgres
    Garde->>Volume: PG_VERSION dans PGDATA ?
    alt même majeure que l'image
        Garde->>Entree: exec, arguments inchangés
        Entree-->>Compose: base démarrée sur les données existantes (S1)
    else PGDATA vide
        Garde->>Volume: autre dossier <majeure>/docker ou data avec PG_VERSION ?
        alt trouvé
            Garde-->>Compose: code 1, message (version trouvée, version de l'image, procédure) (S2)
        else aucun
            Garde->>Entree: exec, puis initialisation et initialiser-bases.sh (S3)
        end
    end
```

**DC-1** — Diagramme de séquence UML, cible. Question : à quel moment le démarrage est-il refusé, et sans quel effet ? Exigences : EXP-27-S1, S2, S3. Explication : la garde s'exécute à chaque démarrage, avant le point d'entrée de l'image. Elle ne laisse l'image initialiser un dossier vide que si le volume ne porte aucune donnée d'une autre majeure ; sinon le conteneur s'arrête, son contrôle de santé n'aboutit jamais, et `argos` et `keycloak`, qui attendent `service_healthy`, restent arrêtés. Existant : point d'entrée de l'image appelé directement.

```mermaid
flowchart TD
    A["Sauvegarde complète sous l'ancienne majeure (sauvegarder-base.sh)"] --> B["Arrêt de la pile"]
    B --> C["Copie de l'ancien volume (retour arrière)"]
    C --> D["Suppression du volume, image de la nouvelle majeure"]
    D --> E["docker compose up -d --wait postgres : volume neuf initialisé"]
    E --> F["restaurer-base.sh horodatage"]
    F --> G["Démarrage de Keycloak puis d'Argos, contrôle : compte et espaces retrouvés"]
    G -- "échec" --> H["Retour arrière : ancienne image, volume copié"]
```

**DC-2** — Organigramme, cible. Question : dans quel ordre l'exploitant monte-t-il de version majeure ? Exigence : EXP-27-S4. Explication : la procédure reprend celle de « Passer aux comptes de base distincts » du guide (sauvegarde, copie du volume, volume neuf, restauration). Le dump SQL est portable d'une majeure à l'autre, et l'ancien volume copié sert au retour arrière.

## États et transitions

Non applicable : aucun cycle de vie applicatif.

## Contrats d'interface

| Élément | Avant | Après |
|---|---|---|
| Image du service `postgres` | `postgres:19` | `postgres:18` |
| Point d'entrée du conteneur `postgres` | celui de l'image | `verifier-version-donnees.sh` (dossier `deploiement/postgres/`) (nom proposé), qui finit par `exec docker-entrypoint.sh "$@"` ; `command` inchangé |
| Démarrage sur les données d'une autre majeure | base vide créée, code 0 | code 1, message sur la sortie d'erreur, aucune écriture |
| Dev Services de test | image par défaut de Quarkus | `%test.quarkus.datasource.devservices.image-name=postgres:18` |
| `renovate.json` | majeures `postgres` proposées | `postgres` ajouté à la règle des majeures désactivées |

## Persistance et intégrité

- Aucune migration Flyway. Le retour à 18 ne touche aucune donnée : aucun déploiement durable n'a démarré l'image 19 [DÉCISION — porteur du projet, 2026-11-30, Q-4].
- Dossiers reconnus par la garde : `/var/lib/postgresql/<n>/docker/PG_VERSION` (disposition 18 et suivantes) et `/var/lib/postgresql/data/PG_VERSION` (disposition antérieure).

## Transactions, concurrence et idempotence

Non applicable : script de démarrage séquentiel, en lecture seule ; un nouveau démarrage refait la même vérification.

## Sécurité et isolation

- La garde tourne sous l'utilisateur `postgres` (999), sans capacité ni écriture hors du volume (EXP-16) ; le script est monté en lecture seule, comme `initialiser-bases.sh`.
- Elle ne lit ni mot de passe ni variable secrète.

## Gestion des erreurs et reprise

- Données d'une autre majeure : code 1 avant tout appel au point d'entrée ; `restart: unless-stopped` relance le conteneur, qui échoue de nouveau sans écrire. L'exploitant suit la procédure (D3) ou revient à l'image précédente.
- `PG_VERSION` illisible : même refus, avec un message qui nomme le fichier.

## Observabilité

Message de refus dans le journal du conteneur `postgres` (`docker compose logs postgres`) ; service `postgres` non sain dans `docker compose ps`. Aucun changement des métriques.

## Performance et stratégie de mesure

Non applicable : quelques lectures de fichiers au démarrage.

## Compatibilité, migration et retour arrière

- Une installation en 18 redémarre sans changement (EXP-27-S1).
- Retour arrière : rétablir le point d'entrée de l'image ; la garde n'a rien écrit.
- La future montée en 19 change l'image aux trois emplacements dans le même commit (INV-1), puis suit D3 sur chaque déploiement.

## Décisions, alternatives et compromis

### D1 — Retour à PostgreSQL 18, même majeure aux trois emplacements

- **Statut** : [DÉCISION — porteur du projet, 2026-11-30, Q-1] ; contrôle par `verifier-configuration.mjs` : [PROPOSITION]
- **Choix** : `postgres:18` dans `compose.yaml` et `e2e/compose.yaml` ; `image-name=postgres:18` pour les Dev Services de test ; `scripts/verifier-configuration.mjs` compare la majeure des trois déclarations et échoue en cas d'écart.
- **Justification** : supprime le risque tout de suite ; les tests vérifient la version déployée ; la documentation écrite pour 18 redevient exacte.
- **Alternatives écartées** : rester en 19 avec la procédure (porteur, Q-1) : la montée du NAS deviendrait une étape de ce changement. Épingler une version mineure (`18.x`) : Renovate suit déjà les mineures, et l'épinglage d'une majeure suffit au critère de sortie.
- **Compromis** : la montée en 19 est reportée.
- **ADR** : non : décision de version, couverte par ADR-0019 (PostgreSQL) et ADR-0034.

### D2 — Garde de version avant le point d'entrée de l'image

- **Statut** : [PROPOSITION]
- **Choix** : script `verifier-version-donnees.sh` (dossier `deploiement/postgres/`), déclaré comme `entrypoint` du service `postgres` et monté en lecture seule. Il lit la majeure de l'image (`PG_MAJOR`, variable de l'image officielle) et `PGDATA`. Si `PGDATA/PG_VERSION` existe, il vérifie qu'elle vaut `PG_MAJOR`. Si elle manque et qu'un autre dossier de données porte un `PG_VERSION`, il refuse. Sinon il appelle `exec docker-entrypoint.sh "$@"`.
- **Justification** : la garde s'exécute à chaque démarrage, y compris après un premier refus. Un script de `/docker-entrypoint-initdb.d` ne s'exécute qu'après la création du cluster vide et une seule fois : au démarrage suivant, la base vide servirait sans erreur.
- **Alternatives écartées** : garde dans `initialiser-bases.sh` (raison ci-dessus) ; `PGDATA` fixe (`/var/lib/postgresql/data`) : masque le problème au lieu de le signaler et change la disposition du volume en service ; contrôle par le serveur Argos (base vide détectée) : Keycloak démarrerait quand même.
- **Compromis** : le service ne suit plus le point d'entrée par défaut de l'image ; un changement de ce point d'entrée dans une version future de l'image est à relire à chaque montée (procédure D3).
- **ADR** : non : décision locale d'exploitation.

### D3 — Montée majeure par sauvegarde, volume neuf et restauration

- **Statut** : [DÉCISION — porteur du projet, 2026-11-30, Q-2]
- **Choix** : section « Monter de version majeure de PostgreSQL » du guide de déploiement : sauvegarde sous l'ancienne majeure, arrêt, copie de l'ancien volume (`docker run --rm -v … postgres:<ancienne> cp -a`), changement d'image aux trois emplacements, volume neuf, `restaurer-base.sh <horodatage>`, démarrage de Keycloak puis d'Argos, contrôle, retour arrière documenté. Exercée sur une pile isolée de 18 vers 19 (tâche 3.2), sans changer l'image livrée.
- **Justification** : chemin déjà exercé (R-6, EXP-04) ; le dump SQL est portable entre majeures ; aucun binaire de deux versions à réunir.
- **Alternatives écartées** (porteur, 2026-11-30) : `pg_upgrade --link` : plus rapide sur une grosse base, mais exige les binaires des deux versions et n'est pas exercé.
- **Compromis** : interruption de service le temps de la restauration ; place disque pour la copie du volume.
- **ADR** : non : procédure d'exploitation.

### D4 — Majeures de `postgres` désactivées dans Renovate

- **Statut** : [DÉCISION — porteur du projet, 2026-11-30, Q-3]
- **Choix** : `postgres` ajouté à `matchPackageNames` de la règle des majeures désactivées (`renovate.json:45-50`), description de la règle mise à jour ; ADR-0034 (Proposé), point 5, complété en place.
- **Justification** : même traitement que Java, Maven et Node.js ; une montée majeure exige la procédure D3, pas une simple fusion.
- **Alternatives écartées** (porteur, 2026-11-30) : approbation par le tableau de bord de Renovate.
- **Compromis** : la sortie d'une nouvelle majeure n'est plus signalée par Renovate ; la fin de support de la 18 (novembre 2030) reste à suivre à la main.
- **ADR** : amendement en place d'ADR-0034 (Proposé), point 5.

## Risques

- Une version future de l'image change son point d'entrée ou `PG_MAJOR` → garde inopérante ; atténuation : test de la garde dans la CI (tâche 2.2) et relecture à chaque montée (D3).
- Montée majeure lancée sans sauvegarde valide → atténuation : la procédure exige d'abord une sauvegarde réussie et la copie du volume.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| EXP-27-S1 | commande | pile isolée en 18 : sauvegarde, `docker compose pull && up -d`, compte et espace retrouvés | à exécuter |
| EXP-27-S2 | commande | script d'essai de la garde (volume portant un dossier `17/docker` ou `19/docker` avec `PG_VERSION`) : code non nul, message, aucun fichier créé ; exécuté par la CI | à écrire |
| EXP-27-S3 | commande | même script : volume vide, bases et rôles créés ; e2e inchangée | à écrire |
| EXP-27-S4 | commande | exercice de la procédure D3 de 18 vers 19 sur une pile isolée, consigné dans `/docs/deploiement/recette-poste.md` (R-6c) | à exécuter |
| EXP-27-S5 | commande | `node scripts/verifier-configuration.mjs` (cas de test d'écart dans `verifier-configuration.test.mjs`) ; journal Testcontainers de `mvn verify` : `postgres:18` | à écrire |

## Documentation durable impactée

- `/docs/specifications/exploitation-plateforme.md` (EXP-27).
- arc42 §7.3 (image et volume de la base) ; `/docs/deploiement/synology-et-pc.md` (nouvelle section de montée majeure, commentaire sur la disposition du volume) ; `/docs/deploiement/recette-poste.md` (R-6c) ; ADR-0034, point 5.

## Questions ouvertes

Aucune : Q-1 à Q-4 sont tranchées (proposal.md ; D1, D3, D4).
