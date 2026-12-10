# Conception : Réserver le détail de santé, chiffrer les sauvegardes et construire l'IHM sans scripts d'installation

**Niveau de conception** : complète. Accès aux contrôles de santé, format des sauvegardes et procédure de restauration ; les choix sont tranchés par le porteur du projet le 2026-11-29 (proposal.md, Q-1 à Q-3).

## Contexte technique

- [EXISTANT] `application.properties:432` : chemins publics `/q/health`, `/q/health/*` ; `:436-437` : `/q/metrics` sous la politique `admin-plateforme`.
- [EXISTANT] Contrôles `@Readiness` porteurs de données : `ingestion.SanteSources` (`<source>.etat`, `<source>.derniere-synchronisation-reussie`), `alerting.SanteEnvoiAlertes` (`en-attente`, `en-echec-24h`), `aigateway.SantePasserelleIa` (`etat`, `fournisseur`), `observabilite.SanteTaches` (`etat`, `derniere-execution`, `derniere-issue`) ; contrôle de la base fourni par l'extension de santé de la source de données ; `alerting.EnvoiAlertes:71` déclare aussi un `@Readiness`. Seule la base renvoie `DOWN` (fiche `exploitation-plateforme`, l. 179).
- [EXISTANT] Consommateurs anonymes de `/q/health/ready` : `HEALTHCHECK` du `Dockerfile:65` (code HTTP seul), `e2e/playwright.config.ts`, `e2e/compose.image.yaml`, `e2e/performance/mesurer-p95.mjs`.
- [EXISTANT] Sauvegarde : `pg_dump --compress` dans le conteneur `postgres` (`docker compose exec`), flux chiffré par age vers `$DEST/<base>-<horodatage>.sql.gz.age.partiel` et contrôlé en clair par `flux_valide` (gzip intègre, fin d'export), renommage, somme SHA-256, rotation des archives `*.sql.gz` et `*.sql.gz.age` ensemble (`scripts/sauvegarder-base.sh:75-113`) ; restauration par `lire_archive` puis `gzip -dc` (`scripts/restaurer-base.sh:96`, `:127`).
- [EXISTANT] `Dockerfile:11` : `RUN npm ci --no-audit --no-fund`.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| EXP-19 | D1 ; Contrats d'interface ; Sécurité | DC-1 |
| EXP-15 (modifiée) | D1 | DC-1 |
| EXP-20 | D2, D3, D5 ; Gestion des erreurs ; Compatibilité | DC-2 |
| AUD-DEP-32 (sans exigence) | D4 | — |

## Objectifs et non-objectifs

**Objectifs :**
- Garder intacts le contrôle de santé du conteneur et la supervision de l'e2e, qui ne lisent que le code HTTP.
- Ne jamais écrire d'archive de sauvegarde en clair sur le disque du NAS.

**Non-objectifs :**
- Déplacer `/q/metrics` (décision Q-1 d'`instrumenter-observabilite`).
- Copie hors site (Hyper Backup) et rotation des clés.
- Chiffrer après coup les anciennes archives en clair (D5).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| API & Security | Chemins publics réduits à `/q/health/live` et `/q/health/ready` ; groupe détaillé sous la politique `admin-plateforme` | Rendre public un chemin de santé détaillé | modifié |
| observabilité et modules propriétaires des contrôles (`observabilite`, `ingestion`, `alerting`, `aigateway`) | Déclarer leurs contrôles dans le groupe détaillé d'exploitation au lieu de la disponibilité | Rendre le serveur indisponible pour une dépendance facultative | modifié |
| Scripts de sauvegarde (`scripts/`) | Chiffrer par age à l'écriture, vérifier, déchiffrer à la restauration, tourner ensemble archives en clair et chiffrées | Écrire un fichier en clair dans `$DEST` ; lire une clé privée sur le NAS | modifié |
| Image (`Dockerfile`) | `npm ci --ignore-scripts` | — | modifié |

```mermaid
flowchart LR
    anon["Appelant anonyme, HEALTHCHECK, e2e"] -- "/q/health/live, /q/health/ready : état global" --> pub["Contrôles de vie et de disponibilité (base)"]
    admin["Administrateur plateforme (jeton OIDC)"] -- "groupe détaillé, politique admin-plateforme" --> det["Contrôles d'exploitation : sources, alertes, IA, tâches"]
    anon -. "401" .-> det
```

**DC-1** — Organigramme, cible. Question : qui lit quoi dans les contrôles de santé ? Exigences : EXP-19-S1 à S4, EXP-15. Explication : la disponibilité ne garde que la base, seule dépendance qui la fait passer à `DOWN` ; les contrôles d'exploitation, qui ne la changent jamais, passent dans un groupe réservé. Les consommateurs anonymes ne lisent que le code HTTP et ne voient aucune différence.

## Modèle de domaine et invariants

- **INV-1** La réponse anonyme d'un chemin de santé ne contient aucune donnée d'un contrôle d'exploitation (source, alertes, IA, tâche).
- **INV-2** Le code de `/q/health/ready` reste 503 si et seulement si la base est injoignable (EXP-15-S4, EXP-19-S2).
- **INV-3** Aucun octet d'un export en clair n'est écrit dans `$DEST` : le chiffrement se fait dans le tube, avant la redirection vers le fichier partiel.
- **INV-4** Le NAS ne détient que la clé publique (destinataire age) ; la clé privée n'est fournie qu'à la restauration, jamais lue depuis `.env` ni écrite dans `$DEST`.
- **INV-5** La rotation d'une base porte sur ses archives `*.sql.gz` et `*.sql.gz.age` ensemble, ordonnées par l'horodatage du nom (D5).

## Traitements et interactions

```mermaid
sequenceDiagram
    participant Script as sauvegarder-base.sh
    participant PG as conteneur postgres
    participant Chiffre as age (clé publique)
    participant Disque as dossier DEST (0700)
    Script->>Script: clé publique configurée et age disponible ?
    alt non
        Script-->>Script: code 1, message nommant le réglage ou l'outil, rien écrit
    else oui
        PG->>Chiffre: pg_dump compressé (tube)
        PG->>Script: copie du flux en clair (tee, tube nommé hors de DEST)
        Chiffre->>Disque: archive chiffrée .partiel (0600)
        Script->>Script: intégrité gzip et fin d'export du flux en clair (D3)
        Script->>Disque: renommage, somme SHA-256 de l'archive chiffrée, rotation après toutes les bases
    end
```

**DC-2** — Diagramme de séquence UML, cible. Question : à quel moment l'export est-il chiffré, et comment l'intégrité reste-t-elle vérifiée ? Exigences : EXP-20-S1, S2, S5 ; EXP-01. Explication : l'export ne touche le disque que chiffré par age ; le contrôle d'intégrité d'EXP-01 porte sur le flux en clair (D3) ; la rotation retire peu à peu les anciennes archives en clair (D5).

## États et transitions

Non applicable : aucun cycle de vie.

## Contrats d'interface

| Chemin | Avant | Après |
|---|---|---|
| `/q/health/live`, `/q/health/ready` | publics, tous les contrôles et leurs données | publics ; disponibilité réduite au contrôle de la base, aucune donnée d'exploitation |
| `/q/health`, `/q/health/started` | publics | réservés à `admin-plateforme` (ou retirés des chemins publics) |
| groupe détaillé (`/q/health/group/exploitation`, nom proposé) | — | sur le port publié, politique `admin-plateforme` comme `/q/metrics` ; 401 sans jeton, 403 autre compte [DÉCISION — porteur du projet, 2026-11-29, Q-2] |

Réglages de la sauvegarde : `ARGOS_BACKUP_CLE_PUBLIQUE`, destinataire age (`age1…`) lu par `scripts/sauvegarder-base.sh` ; à la restauration, chemin du fichier d'identité age (clé privée) passé en argument ou variable d'environnement de la session, jamais stocké dans `.env` du NAS [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; noms : PROPOSITION].

## Persistance et intégrité

Format des archives : `<base>-<horodatage>.sql.gz.age` ; restauration capable de lire encore les anciennes archives `.sql.gz` en clair tant que la rotation ne les a pas retirées [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; D5].

## Transactions, concurrence et idempotence

Non applicable : scripts séquentiels ; aucun état partagé nouveau.

## Sécurité et isolation

- EXP-19 retire de la surface publique l'inventaire des sources et leurs pannes ; la politique `admin-plateforme` est celle de `/q/metrics`.
- Chiffrement à clé publique par age [DÉCISION — porteur du projet, 2026-11-29, Q-1] : le NAS ne détient que la clé publique, une compromission du NAS ne permet pas de lire les archives, sur le NAS ou copiées hors site.
- Jusqu'à leur retrait par la rotation, les anciennes archives en clair restent lisibles par qui lit le NAS (D5) ; la procédure documentée le signale.

## Gestion des erreurs et reprise

- Clé absente : arrêt avant tout export (EXP-20-S2), aucune rotation.
- Échec du chiffrement dans le tube : code non nul de la chaîne (`set -eu` ne suffit pas pour un tube ; vérifier chaque étape comme `exporter` le fait pour `docker compose exec`), fichier partiel supprimé (EXP-01).
- Restauration sans la bonne clé : age échoue au déchiffrement, arrêt avant toute recréation de la base (EXP-20-S4).
- age absent là où le script chiffre : arrêt avant tout export, message qui nomme l'outil, aucune rotation.

## Observabilité

Messages des scripts sur la sortie d'erreur, comme aujourd'hui. Aucun changement des métriques.

## Performance et stratégie de mesure

Non applicable : durée de chiffrement négligeable devant `pg_dump` ; non mesurée ici.

## Compatibilité, migration et retour arrière

- **BREAKING** (exploitation) : une supervision qui lisait le détail de `/q/health` sans jeton doit s'authentifier comme administrateur plateforme.
- **BREAKING** (exploitation) : la sauvegarde exige une clé publique age configurée et l'outil age disponible ; la restauration d'une archive chiffrée exige la clé privée.
- Migration des archives : aucune réécriture ; les anciennes archives en clair restent restaurables et sont retirées par la rotation (`ARGOS_BACKUP_KEEP`, 14 par défaut) au fil des sauvegardes chiffrées, ce que la procédure du guide de déploiement signale (D5).
- Retour arrière : rétablir les chemins publics ; restaurer les archives chiffrées avec la clé privée.

## Décisions, alternatives et compromis

### D1 — Groupe de santé détaillé réservé, sur le port publié

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-2]
- **Choix** : contrôles d'exploitation déplacés de la disponibilité vers un groupe nommé, servi sur le port publié et protégé par la politique `admin-plateforme`, comme `/q/metrics` ; publics : `/q/health/live` et `/q/health/ready` seulement.
- **Justification** : même modèle que `/q/metrics` ; consommateurs anonymes inchangés (code HTTP seul) ; EXP-15 conservée pour l'administrateur.
- **Alternatives écartées** : interface de gestion sur un port séparé, non publié — écartée par le porteur (Q-2) ; elle y déplacerait aussi `/q/metrics`, contraire à la décision Q-1 d'`instrumenter-observabilite`. Écartés aussi : filtrer le corps des réponses anonymes — code propre à maintenir pour un gain nul ; tout réserver — casse le `HEALTHCHECK` et l'e2e.
- **Compromis** : le nom du contrôle de la base reste visible anonymement.
- **ADR** : amendement en place d'ADR-0036 (Accepté), Décision point 3 et conséquences, qui décrivait des contrôles `@Readiness` publics [DÉCISION — porteur du projet, 2026-11-29] ; arc42 §8.6.

### D2 — Chiffrement par age à clé publique dans le script

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1]
- **Choix** : age (licence BSD-3-Clause, gratuit) appliqué dans le tube de `pg_dump` avec la clé publique `ARGOS_BACKUP_CLE_PUBLIQUE` ; clé publique sur le NAS, clé privée gardée hors du NAS et utilisée seulement pour restaurer ; restauration qui s'arrête sans clé. age tourne dans un conteneur dédié (service `age` de `compose.yaml`, image `argos-age`, profil `outils`, sans réseau), l'image `postgres` restant inchangée (tâche 3.1) [EXISTANT — `compose.yaml`, `deploiement/age/Dockerfile`].
- **Justification** : archives illisibles même pour qui lit le NAS ; indépendant de la destination de copie ; outil simple, sans trousseau à gérer.
- **Alternatives écartées** (porteur, 2026-11-29) : GnuPG — trousseau et options plus lourds à exploiter pour le même résultat ; chiffrement par Hyper Backup — ne protège pas les archives sur le NAS ni une autre copie, et sort du dépôt. Écarté aussi : chiffrement symétrique par mot de passe — le secret doit être sur le NAS.
- **Compromis** : une image d'outil de plus à construire ; perte de la clé privée = perte des sauvegardes.
- **ADR** : décision candidate à un ADR « Chiffrement et garde de la clé des sauvegardes », complément d'ADR-0026 (point 6) ; proposée au porteur le 2026-11-29 : pas d'ADR pour l'instant (tâche 3.6).

### D3 — Contrôle d'intégrité d'une archive chiffrée

- **Statut** : [PROPOSITION]
- **Choix** : contrôler le flux en clair au passage (intégrité gzip et fin d'export, copie par `tee` vers un tube nommé hors du dossier des sauvegardes), puis écrire à côté de l'archive la somme SHA-256 de l'archive chiffrée, vérifiable sans la clé ; la restauration déchiffre et contrôle l'archive entière avant d'arrêter les services, et l'exercice `essai-sauvegarde-restauration.sh` prouve le déchiffrement.
- **Justification** : le NAS n'a pas la clé privée et ne peut pas déchiffrer pour vérifier.
- **Alternatives écartées** : déchiffrer pour vérifier — exige la clé privée sur le NAS, ce que D2 évite.
- **Compromis** : la vérification d'EXP-01 porte sur le flux en clair, pas sur le fichier chiffré ; la somme SHA-256 détecte une altération ultérieure de l'archive, sans prouver qu'elle se déchiffre.
- **ADR** : non : décision locale.

### D4 — `npm ci --ignore-scripts` dans l'image (AUD-DEP-32)

- **Statut** : [PROPOSITION]
- **Choix** : `RUN npm ci --ignore-scripts --no-audit --no-fund`, commentaire aligné sur `integration-continue.yml:24`.
- **Justification** : rejeu de l'audit sans effet sur le build ; même règle que la CI.
- **Alternatives écartées** : aucune.
- **Compromis** : un futur paquet qui exige son script d'installation devra être traité explicitement.
- **ADR** : non : outillage, sans exigence.

### D5 — Anciennes archives en clair laissées à la rotation

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-3] ; rotation commune aux deux formats : [PROPOSITION]
- **Choix** : aucune réécriture des archives en clair ; la rotation d'une base compte ensemble `*.sql.gz` et `*.sql.gz.age`, ordonnés par l'horodatage du nom, et garde les `ARGOS_BACKUP_KEEP` plus récentes (14 par défaut) ; la restauration lit encore une archive `.sql.gz` en clair ; la procédure du guide de déploiement signale que des archives en clair subsistent jusqu'à ce retrait.
- **Justification** : la rotation (`tourner`, `scripts/sauvegarder-base.sh:105-113`) compte les deux extensions ensemble : les archives chiffrées sont tournées et les archives en clair sortent des `ARGOS_BACKUP_KEEP` plus récentes au fil des sauvegardes chiffrées.
- **Alternatives écartées** (porteur, 2026-11-29) : chiffrer après coup les anciennes archives — opération ponctuelle de plus, inutile au regard d'une rotation de 14 jours.
- **Compromis** : des archives en clair restent sur le NAS jusqu'à 14 sauvegardes après la mise à jour.
- **ADR** : non : décision locale.

## Risques

- Clé privée perdue → sauvegardes inutilisables ; atténuation : procédure de garde documentée, exercice de restauration (Q-4 de la fiche).
- Supervision externe qui lisait le détail anonymement → cesse de fonctionner ; atténuation : note de version.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| EXP-19-S1, S3, S4 | intégration | `observabilite/MetriquesEtSanteTest`, `api/comptes/CheminsPublicsTest` | passe (2026-11-29) |
| EXP-19-S2 | intégration | `observabilite/BaseInjoignableTest` | passe (2026-11-29) |
| EXP-15-S1 à S3 | intégration | `observabilite/MetriquesEtSanteTest` (lecture du groupe détaillé par un administrateur plateforme) | passe (2026-11-29) |
| EXP-20-S1, S2, S4 | commande | `scripts/essai-sauvegarde-restauration.sh` (paire de clés age de test générée, archive non lisible en clair, restauration sans clé ou avec une autre clé) | réussi (2026-11-29, pile isolée) |
| EXP-20-S3 | commande et recette | `scripts/essai-sauvegarde-restauration.sh` ; recette R-6b de `recette-poste.md` | réussi sur bases d'essai (2026-11-29) ; installation complète du NAS : `recetter-deploiement-nas-et-postes` (tâche 1.3) |
| EXP-20-S5 | commande | `scripts/essai-sauvegarde-restauration.sh` (archives en clair préexistantes, rotation commune, restauration d'une archive en clair) | réussi (2026-11-29, pile isolée) |
| AUD-DEP-32 | commande | `docker build .` ; ressources de l'IHM présentes dans l'application de l'image | réussi (2026-11-29) |

## Documentation durable impactée

- `/docs/specifications/exploitation-plateforme.md` (EXP-15, EXP-19, EXP-20, ligne 87, Q-2 fermée).
- arc42 §7 (sauvegarde), §8.6 (santé), §8.12 (image) ; `/docs/deploiement/synology-et-pc.md` (age, génération et garde de la clé, restauration, anciennes archives en clair laissées à la rotation, supervision) ; `/docs/deploiement/recette-poste.md` ; ADR candidat (D2), seulement si le porteur le demande.

## Questions ouvertes

Aucune : Q-1 à Q-3 sont tranchées (proposal.md ; D1, D2, D5).
