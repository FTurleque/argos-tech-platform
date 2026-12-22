# Classement des ADR, un par un

Fichier de travail du changement `consolider-registre-adr`. Le porteur du projet a validé le classement et les décisions Q-1 à Q-5 le 2026-12-19 [DÉCISION] ; les domaines marqués « à confirmer » restent des propositions de la session.

## Lecture du tableau

- **Filtre** (celui de l'index des ADR de minos-code-intelligence, `docs/architecture/adr/README.md`, « Quand écrire un ADR ») : un ADR mémorise une décision **entre options réelles**, **durable** et **coûteuse à inverser**. Un ADR remplacé, une proposition que rien ne porte, une exigence, une description de mécanisme ou une convention de documentation n'en est pas un.
- **Citations** : nombre de fichiers suivis qui citent l'ADR, hors `docs/project/audits/`, `openspec/changes/archive/` et le dossier `docs/architecture/adr/` lui-même [EXISTANT — comptage du 2026-12-18 par `git ls-files`, motif `ADR-00nn`].
- **Actions** : *Garder* (reste un ADR actif, réécrit au format retenu) ; *Consolider* (fusionné avec d'autres dans un ADR consolidé `C1` à `C10`, l'original part dans `archive/` avec un bandeau « remplacé par ») ; *Archiver* (décision remplacée, ou proposition sans changement OpenSpec ; part dans `archive/`) ; *Reclasser* (la décision vit mieux ailleurs ; l'original part dans `archive/` avec un bandeau qui dit où).
- Un ADR consolidé reprend les décisions en vigueur sans en changer le sens. Les numéros 0053 à 0063 sont réservés par l'index des ADR ; le numéro 0043 reste réservé.

## Registre cible

Format O2 [DÉCISION — porteur du projet, 2026-12-19] : identifiant `{PRÉFIXE}-{NNNN}` (ARCH, BE, DATA, GEN, SEC), fichier `{ID}-{slug}.md`. Préfixe selon le domaine : `architecture` ARCH, `backend` BE, `data` DATA, `general` GEN, `security` SEC. Le domaine de chaque ADR est la proposition de la session ; les cinq domaines dont le choix est discutable portent « (à confirmer) ».

| Ensemble | Identifiant | Titre | Domaine | Remplace |
|---|---|---|---|---|
| C1 | ARCH-0053 | Serveur : monolithe modulaire, noyau commun, traitements de fond et planification | architecture (à confirmer : backend) | ADR-0001, 0031, 0037, 0039 |
| C2 | DATA-0054 | PostgreSQL : stockage principal, recherche plein texte, migrations Flyway | data | ADR-0002, 0015, 0032 |
| C3 | SEC-0055 | Isolation des données : rôles applicatifs, RBAC et RLS, comptes et bases | security | ADR-0016, 0035 |
| C4 | DATA-0056 | Conservation des données journalisées et purge isolée par règle | data (à confirmer : backend) | ADR-0041, 0049 |
| C5 | SEC-0057 | Authentification OIDC par Keycloak, session de l'IHM en mémoire, configuration lue à l'exécution | security | ADR-0008, 0027, 0033, 0038 |
| C6 | BE-0058 | Veille des vulnérabilités : modèle canonique, OSV, SBOM CycloneDX, corrélation déterministe | backend (à confirmer : data) | ADR-0003, 0010, 0011, 0013 |
| C7 | ARCH-0059 | Surfaces exposées : API paginée au format unique, MCP en lecture seule | architecture (à confirmer : backend) | ADR-0014, 0040 |
| C8 | ARCH-0060 | Profils de veille cumulables, un seul affiché, catalogue de sujets | architecture | ADR-0024, 0044, 0051 |
| C9 | ARCH-0061 | Client desktop Electron : emballage de l'IHM, adresses à l'exécution, distribution sans signature, annonce des versions | architecture | ADR-0022, 0042, 0047, 0048 |
| C10 | GEN-0062 | Produit ouvert, licence PolyForm et titularité | general | ADR-0009, 0021, 0025 |
| — | GEN-0019 | Java 17+, Quarkus, Vue.js 3, PostgreSQL | general | — (gardé, ex ADR-0019) |
| — | ARCH-0023 | Contenu séparé de la mise en page, mise en page au choix de l'utilisateur | architecture (à confirmer : frontend, hors des cinq préfixes de minos) | — (gardé, ex ADR-0023) |
| — | GEN-0026 | Hébergement sur le Synology du porteur | general | — (gardé, ex ADR-0026) |
| — | BE-0028 | Collecte des flux et des pages dans le serveur | backend | — (gardé, ex ADR-0028) |
| — | BE-0029 | Passerelle IA par un modèle local Ollama | backend | — (gardé, ex ADR-0029) |
| — | BE-0030 | Veille réglementaire validée par l'expert métier, données ouvertes JORF | backend | — (gardé, ex ADR-0030) |
| — | BE-0052 | Fournisseur HEIMDALL pour les résumés (Proposé, porté par `fournisseur-heimdall`) | backend | — (gardé, ex ADR-0052) |
| R | GEN-0063 | Tenir le registre d'ADR au format Archgate (critères, cycle de vie, identifiants) | general | — (nouveau) |

Total : **18 ADR actifs** (10 consolidés, 7 gardés, 1 sur le registre) contre 51 ; 19 tant que `barometres-emploi` n'est pas archivé, car ADR-0046 reste actif jusque-là.

## Classement des 51 ADR

| ADR | Titre | Statut déclaré | Citations | Action | Cible | Raison (filtre) |
|---|---|---|---|---|---|---|
| 0001 | Monolithe modulaire | Accepté | 15 | Consolider | C1 | Choix structurant, coûteux à inverser, tenu par `ModuleBoundariesTest` ; 0037 et 0039 le précisent : une seule décision de structure du serveur. |
| 0002 | PostgreSQL, stockage principal | Accepté | 10 | Consolider | C2 | Choix durable ; regroupé avec la recherche plein texte et les migrations, qui en découlent. |
| 0003 | Modèle canonique d'événements | Accepté | 11 | Consolider | C6 | Contrainte durable (les adaptateurs produisent un modèle propre) ; même sujet que OSV, SBOM et corrélation. |
| 0004 | AI Gateway Claude | Remplacé par 0029 | 15 | Archiver | `archive/` | Remplacé le 2026-11-18 ; aucune règle pour le code. |
| 0005 | Mermaid pour les diagrammes | Accepté | 11 | Reclasser | `.claude/rules/documentation.md` | Convention de documentation, déjà écrite dans la règle et contrôlée par `verifier-docs.mjs` (bloc PlantUML refusé). |
| 0006 | Collecteurs séparés (FreshRSS, changedetection.io) | Remplacé par 0028 | 8 | Archiver | `archive/` | Remplacé pour la veille RSS/Atom et web ; les deux outils cités couvrent ces deux usages (portée résiduelle à confirmer à la relecture). |
| 0007 | n8n périphérique | Proposé | 9 | Archiver | `archive/` (Rejeté) | Proposition qu'aucun changement OpenSpec ne porte ; arc42 §9.4 la dit « à confirmer par une preuve du POC » (Q-2). |
| 0008 | IAM OIDC | Accepté | 19 | Consolider | C5 | Principe OIDC repris avec Keycloak, la session de l'IHM et la configuration lue à l'exécution : une décision d'authentification. |
| 0009 | Licence PolyForm Internal Use | Accepté | 11 | Consolider | C10 | Décision durable (le fichier `LICENSE` est protégé par un hook) ; 0021 la complète sans la modifier. |
| 0010 | OSV, source principale de vulnérabilités | Accepté | 13 | Consolider | C6 | Choix de source durable ; regroupé avec la corrélation qui s'en nourrit. |
| 0011 | SBOM CycloneDX | Accepté | 15 | Consolider | C6 | Choix d'inventaire de référence ; même chaîne que OSV et la corrélation. |
| 0012 | Dependency-Track optionnel | Proposé | 6 | Archiver | `archive/` (Rejeté) | Proposition qu'aucun changement OpenSpec ne porte ; citée par les fiches `inventaire-sbom` et `profils-veille`, à repointer. |
| 0013 | Corrélation déterministe | Accepté | 48 | Consolider | C6 | Règle pour le code (l'IA ne déclenche jamais seule une alerte critique), très citée : elle garde sa règle dans C6. |
| 0014 | MCP intégré, lecture seule, Streamable HTTP | Accepté | 16 | Consolider | C7 | Surface publique à contrat stable ; regroupée avec la pagination de l'API. |
| 0015 | FTS, pgvector différé | Accepté | 13 | Consolider | C2 | Décision entre options réelles ; reste une contrainte (pas de pgvector sans preuve) dans C2. |
| 0016 | RBAC et RLS | Accepté | 95 | Consolider | C3 | Garantie de sécurité structurante ; regroupée avec les rôles de base de 0035, qui en dépendent. |
| 0017 | POC local puis VM interne | Remplacé (cible VM) par 0026 | 14 | Archiver | `archive/` | La cible VM est remplacée ; le POC local est repris par la décision 2 de 0026. |
| 0018 | Veille réglementaire avec validation MKP | Remplacé par 0030 | 23 | Archiver | `archive/` | Remplacé le 2026-11-19 ; aucune règle pour le code. |
| 0019 | Java 17+, Quarkus, Vue.js 3, PostgreSQL | Accepté | 22 | Garder | 0019 | Choix de stack coûteux à inverser, tenu par maven-enforcer et le build. |
| 0020 | OpenSpec et schéma `detailed-uml` | Accepté | 3 | Reclasser | `openspec/config.yaml`, `.claude/rules/documentation.md` | Convention d'outillage de la documentation, pas une décision d'architecture du produit. |
| 0021 | Double licence | Accepté | 47 | Consolider | C10 | Complète 0009 « sans en modifier la décision » : même sujet, un seul ADR. |
| 0022 | Client desktop Electron | Accepté (décision 3 remplacée) | 46 | Consolider | C9 | Choix durable ; 0042, 0047 et 0048 le précisent ou le remplacent en partie : un ADR amendé ne coexiste pas avec ses amendements. |
| 0023 | Mises en page sélectionnables | Accepté | 58 | Garder | 0023 | Frontière de code (aucun appel réseau ni droit dans une mise en page) tenue par `argos-ui/tests/architecture.test.mjs` et un hook. |
| 0024 | Profils de veille extensibles | Accepté (point 2 remplacé en partie) | 41 | Consolider | C8 | Amendé en partie par 0051 : ADR consolidé obligatoire. |
| 0025 | Produit ouvert, projet personnel | Accepté | 30 | Consolider | C10 | Cadre de licence et de titularité ; 0009 et 0021 le citent. |
| 0026 | Hébergement sur le Synology | Accepté | 42 | Garder | 0026 | Décision d'hébergement coûteuse à inverser, sans doublon. |
| 0027 | Keycloak auto-hébergé | Accepté | 38 | Consolider | C5 | Choix d'IdP qui complète 0008 sans en changer le protocole. |
| 0028 | Collecteur de veille web intégré | Accepté | 22 | Garder | 0028 | Choix entre options réelles, règles pour le code (garde d'adresses, ports, plages refusées), sans doublon. |
| 0029 | Passerelle IA par Ollama | Accepté | 35 | Garder | 0029 | Choix de fournisseur d'IA ; 0052 le précise et se consolide avec lui à son acceptation. |
| 0030 | Veille réglementaire par l'expert métier | Accepté | 22 | Garder | 0030 | Choix entre options réelles (données ouvertes JORF, qualification déterministe), sans doublon. |
| 0031 | Planification par `quarkus-scheduler` | Accepté | 25 | Consolider | C1 | Mécanisme de traitement de fond ; 0039 et 0041 le précisent. |
| 0032 | Migrations Flyway | Accepté | 35 | Consolider | C2 | Règles de migration (immuabilité, numérotation) tenues par un hook ; même couche que le stockage. |
| 0033 | Session OIDC en mémoire, desktop par bouclage | Accepté | 22 | Consolider | C5 | Complète 0027 pour les clients ; même décision d'authentification. |
| 0034 | GitHub Actions et Renovate | Accepté | 10 | Reclasser | arc42 §8.11, `.github/workflows/integration-continue.yml` | Description de l'intégration continue, déjà détaillée en §8.11 ; l'outil découle de l'hébergement du dépôt (Q-3). |
| 0035 | Comptes et isolation des bases | Accepté | 31 | Consolider | C3 | Précise 0016 : rôles `NOBYPASSRLS` et séparation des bases au service de l'isolation. |
| 0036 | Pile d'observabilité | Accepté | 19 | Reclasser | arc42 §8.6 | Pile décrite en §8.6, qui renvoie à l'ADR ; aucune règle pour le code au-delà de la configuration (Q-3). |
| 0037 | Noyau commun du serveur | Accepté | 34 | Consolider | C1 | Précise 0001 et 0016 ; tenu par `NoyauCommunSourceTest` et les tests voisins. |
| 0038 | Configuration de l'IHM à l'exécution | Accepté | 10 | Consolider | C5 | Complète 0033 : l'émetteur OIDC vient du serveur. |
| 0039 | Traitements de fond, événements, appels sortants | Accepté | 46 | Consolider | C1 | Précise 0031 et 0037 ; trois règles testées par ArchUnit. |
| 0040 | Pagination des listes de l'API | Accepté | 62 | Consolider | C7 | Contrat public coûteux à inverser, regroupé avec l'autre surface exposée. |
| 0041 | Conservation des données journalisées | Accepté (4ᵉ puce remplacée) | 51 | Consolider | C4 | Amendé en partie par 0049 : ADR consolidé obligatoire. |
| 0042 | Distribution du client desktop | Accepté (décisions 2 et 3 remplacées) | 16 | Consolider | C9 | Amendé en partie par 0048 : ADR consolidé obligatoire. |
| 0043 | Inscription en libre-service | Réservé (fichier non suivi, worktree `inscription-premiere-connexion.local`) | — | Hors périmètre | — | Aucun fichier suivi ; à écrire au format retenu quand sa branche arrive. |
| 0044 | Catalogue de sujets suivables | Accepté | 19 | Consolider | C8 | Précise 0024 ; même ensemble « profils et catalogue ». |
| 0045 | Entités suivies par identifiant externe | Accepté | 29 | Reclasser | `openspec/specs/entites-suivies` | La spec le cite déjà comme source de ses exigences ; c'est un comportement du produit, pas une frontière. |
| 0046 | Profil emploi et indicateurs officiels | Accepté | 23 | Reclasser | spec `profil-emploi`, à l'archivage de `barometres-emploi` | Comportement du produit porté par un changement encore actif ; l'ADR reste actif jusqu'à cet archivage. |
| 0047 | Adresses du desktop résolues à l'exécution | Accepté | 13 | Consolider | C9 | Remplace en partie 0022 : ADR consolidé obligatoire. |
| 0048 | Annonce des versions du desktop | Accepté | 16 | Consolider | C9 | Remplace en partie 0042 : ADR consolidé obligatoire. |
| 0049 | Isolement des règles de purge | Accepté | 9 | Consolider | C4 | Remplace en partie 0041 : ADR consolidé obligatoire. |
| 0050 | Sources éditoriales des sujets | Accepté | 25 | Reclasser | `openspec/specs/catalogue-sujets` | La spec le cite déjà comme source ; précise l'usage d'un mécanisme (0028) sans nouvelle frontière. |
| 0051 | Un profil affiché à la fois | Accepté | 21 | Consolider | C8 | Remplace en partie 0024 : ADR consolidé obligatoire. |
| 0052 | Fournisseur HEIMDALL | Proposé | 16 | Garder | 0052 | Proposition portée par `fournisseur-heimdall` et `heimdall-reseau-interne` ; reste `Proposé` jusqu'à l'accord du porteur. |

## Décompte

| Action | ADR | Nombre |
|---|---|---|
| Garder | 0019, 0023, 0026, 0028, 0029, 0030, 0052 | 7 |
| Consolider (dans C1 à C10) | 0001, 0002, 0003, 0008, 0009, 0010, 0011, 0013, 0014, 0015, 0016, 0021, 0022, 0024, 0025, 0027, 0031, 0032, 0033, 0035, 0037, 0038, 0039, 0040, 0041, 0042, 0044, 0047, 0048, 0049, 0051 | 31 |
| Archiver (remplacés) | 0004, 0006, 0017, 0018 | 4 |
| Archiver (Proposé non porté) | 0007, 0012 | 2 |
| Reclasser | 0005, 0020, 0034, 0036, 0045, 0046, 0050 | 7 |
| Total | | 51 |

## Contrôles automatiques qui tiennent déjà ces décisions

Un ADR consolidé n'impose pas une règle Archgate quand un contrôle existant porte la même contrainte : la section `Compliance and Enforcement` le cite.

| Ensemble | Contrôle existant [EXISTANT] |
|---|---|
| C1 | `ModuleBoundariesTest`, `NoyauCommunSourceTest`, `TransactionsJtaTest`, `AccesJdbcCommunTest`, `AppelsReseauHorsTransactionTest`, `ObservateursEvenementsTest`, `ClientsHttpCommunsTest` (`argos-server/src/test/java/io/argos/architecture/`) |
| C2 | hook `garde-ecriture` (migration fusionnée immuable), `ProprieteTablesTest` |
| C3 | `ProprieteTablesTest`, tests de cloisonnement des modules |
| C4 | `ConservationCompleteTest` |
| C5 | `scripts/verifier-configuration.mjs`, tests de session de `argos-ui` |
| 0023 | `argos-ui/tests/architecture.test.mjs`, hook `controle-apres-ecriture` |
| 0019 | maven-enforcer (JDK 17), build |
| C10 | `scripts/verifier-licences-npm.mjs`, `scripts/verifier-licences-serveur.mjs`, hook `garde-ecriture` (fichier `LICENSE`) |

Seul le registre lui-même (R) n'a aucun contrôle : c'est le candidat naturel à une règle Archgate compagnon (lecture de fichiers : identifiant égal au nom du fichier, numéro unique, ADR présent dans l'index, sections Archgate présentes).
