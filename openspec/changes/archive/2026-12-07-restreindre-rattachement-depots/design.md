# Conception : Restreindre les dépôts rattachables aux propriétaires admis par l'exploitant

**Niveau de conception** : complète. Correction de sécurité qui touche quatre composants ; le choix entre les options de l'audit est tranché par le porteur du projet le 2026-11-29 (proposal.md, Q-1 à Q-4).

## Contexte technique

- [EXISTANT] `api/SaisieProjet.depot` valide la forge (`GITHUB`, `GITLAB`) et la forme de l'identifiant (`RepositoryRef.identifiantValide` : `owner/repo` pour GitHub, non vide pour GitLab, identifiant numérique admis). Aucun contrôle du propriétaire.
- [EXISTANT] `ProjectResource.creer` et `rattacher` n'exigent que `Access.administrator(espace)` ; tout compte devient administrateur d'un espace qu'il crée (`EspacesResource.creer`).
- [EXISTANT] scm-connector : `AccesForges` porte les adresses et les jetons (`ParametresForges`, `argos.scm.*`), partagés par `RepositoryFiles` (fichiers, SBOM) et `RepositoryActivity` (activité). Le jeton est joint à chaque requête quand il est configuré (`RepositoryFiles.fetch`).
- [EXISTANT] inventory lit les dépôts rattachés à l'import planifié (`ARGOS_INVENTORY_IMPORT_CRON`) et à la relance (`InventoryResource.relancer`) ; project-intel les lit pour la collecte planifiée et immédiate (`CollecteActivite`, issues `A_JOUR`, `REPORTEE_QUOTA`, `ECHEC`, `SANS_DEPOT`).
- [EXISTANT] reg-intel : `ExpertiseFiches.associerDemande` reconnaît l'adresse (`DemandesEvolution.reconnaitre` : forge, dépôt `owner/repo` ou chemin GitLab `groupe/.../projet`, jamais numérique), applique `controlerAvantForge` (visibilité, expertise, état « impact produit », REG-09), puis lit l'état par `DemandesEvolution.etat`, qui joint `githubToken` ou `gitlabToken` de `ParametresForges` à la requête. Codes de refus existants : `DEMANDE_INVALIDE`, `DEMANDE_INTROUVABLE` (400, attribut `adresse`).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| INV-15 | D1, D2, D3, D4 ; Traitements ; Compatibilité | DC-1 |
| PIN-07 | D1, D2, D4 ; Traitements | DC-1 |
| REG-10 | D1, D4, D5 ; Traitements | DC-2 |

## Objectifs et non-objectifs

**Objectifs :**
- Un seul contrôle, dans scm-connector, appliqué avant toute requête sortante, et répété au rattachement pour un refus immédiat.
- Aucun envoi du jeton du serveur pour un dépôt hors liste, y compris pour un dépôt rattaché avant la mise à jour et pour une demande d'évolution.

**Non-objectifs :**
- Vérifier que l'appelant a des droits sur le dépôt dans la forge : Argos ne connaît pas l'identité de forge de ses utilisateurs.
- Restreindre la création d'espace (proposal.md, Exclu).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| scm-connector | Lire au démarrage les propriétaires admis par forge, extraire le propriétaire d'une référence de dépôt ou d'une demande d'évolution, refuser toute lecture hors liste (`ProprietaireNonAdmis`) avant d'émettre une requête, exempter une forge sans jeton | Joindre un jeton à une requête vers un dépôt non admis ; journaliser le jeton ; révéler la liste admise | modifié |
| API & Security | Appeler `inventory.ControleProprietaires` à la saisie du dépôt (création de projet, rattachement) et rendre 400 `DONNEE_INVALIDE`, attribut `depot` | Interroger la forge pour valider la saisie ; dépendre de `scm` | modifié |
| inventory | Porter `ControleProprietaires`, qui applique à la saisie la règle de scm-connector ; traduire le refus de lecture en issue `REJECTED`, motif « propriétaire non admis », inventaire conservé, dépôt suivant importé | Arrêter le passage | modifié |
| project-intel | Traduire le refus en issue `NON_ADMIS`, indicateurs conservés | Compter le refus comme un échec de forge | modifié |
| reg-intel | Appeler le contrôle après `controlerAvantForge` et avant `DemandesEvolution.etat` ; traduire le refus en 400 `DEMANDE_NON_ADMISE`, attribut `adresse`, fiche inchangée | Enregistrer le lien sans état ; précéder les refus de REG-09 | modifié |

## Modèle de domaine et invariants

- **INV-1** Le propriétaire d'un dépôt GitHub est le premier segment de `owner/repo` ; celui d'un dépôt GitLab est son chemin d'espace de noms (`groupe` ou `groupe/sous-groupe`). Comparaison insensible à la casse, sans espace.
- **INV-2** Un groupe GitLab admis couvre ses sous-groupes : `groupe` admet `groupe/sous/projet`, pas `groupe-bis/projet` (comparaison par segments entiers).
- **INV-3** Aucune requête vers une forge dotée d'un jeton n'est émise pour une référence dont le propriétaire n'est pas admis (contrôle dans `AccesForges` ou à l'entrée de `RepositoryFiles.depot`, de `RepositoryActivity` et de `DemandesEvolution.etat`, avant `ForgeHttp.get`).
- **INV-4** La liste s'applique à une forge si et seulement si un jeton non vide est configuré pour elle ; avec un jeton, une liste vide n'admet aucun propriétaire (D4).

## Traitements et interactions

```mermaid
sequenceDiagram
    participant Api as API et Security
    participant Saisie as inventory (ControleProprietaires)
    participant Inv as inventory ou project-intel
    participant Scm as scm-connector
    participant Forge as GitHub ou GitLab
    Api->>Saisie: proprietaireRefuse(depot) à la saisie
    Saisie->>Scm: proprietaireRefuse(forge, identifiant)
    Scm-->>Saisie: propriétaire refusé, ou rien
    Saisie-->>Api: propriétaire refusé, ou rien
    alt propriétaire non admis ou indéterminable
        Api-->>Api: 400 DONNEE_INVALIDE, attribut depot, rien enregistré
    else admis
        Api-->>Api: dépôt enregistré, 201
    end
    Inv->>Scm: lire fichier, SBOM ou activité d'un dépôt rattaché
    alt propriétaire non admis
        Scm-->>Inv: ProprietaireNonAdmis, aucune requête émise
        Inv-->>Inv: REJECTED (inventaire) ou NON_ADMIS (activité), données conservées
    else admis
        Scm->>Forge: GET avec le jeton du serveur
        Forge-->>Scm: réponse bornée
    end
```

**DC-1** — Diagramme de séquence UML, cible. Question : où le jeton du serveur cesse-t-il d'être envoyé pour un dépôt non admis ? Exigences : INV-15-S2, S3, S5, S7 ; PIN-07-S1, S2. Explication : le contrôle de saisie donne un refus immédiat et lisible ; le contrôle de lecture, dans scm-connector, couvre les dépôts déjà rattachés et tout appelant futur, puisque c'est le seul module qui parle aux forges. Une forge sans jeton n'entre dans aucune des deux branches de refus (INV-4).

```mermaid
sequenceDiagram
    participant Api as API et Security
    participant Reg as reg-intel (ExpertiseFiches)
    participant Scm as scm-connector (DemandesEvolution)
    participant Forge as GitHub ou GitLab
    Api->>Reg: associerDemande(fiche, adresse)
    Reg->>Scm: reconnaitre(adresse)
    Reg->>Reg: controlerAvantForge (REG-09)
    alt fiche invisible, non expert ou pas impact produit
        Reg-->>Api: refus de REG-09, aucune requête
    else autorisé
        Reg->>Scm: verifier(forge, dépôt de la demande)
        alt propriétaire non admis (forge dotée d'un jeton)
            Scm-->>Reg: exception de refus
            Reg-->>Api: 400 DEMANDE_NON_ADMISE, attribut adresse, fiche inchangée
        else admis ou forge sans jeton
            Reg->>Scm: etat(demande)
            Scm->>Forge: GET, jeton joint s'il existe
            Forge-->>Scm: état
            Reg-->>Api: association historisée
        end
    end
```

**DC-2** — Diagramme de séquence UML, cible. Question : où se place le contrôle des propriétaires dans l'association d'une demande d'évolution ? Exigences : REG-10-S1, S2, S3, S4 ; REG-09-S1. Explication : le contrôle vient après ceux de REG-09, pour qu'un appelant non autorisé reçoive toujours la même réponse, et avant la seule requête vers la forge.

## États et transitions

Non applicable : aucun cycle de vie nouveau ; `REJECTED` et les issues de collecte existent, `NON_ADMIS` s'ajoute à l'énumération `CollecteActivite.Issue`.

## Contrats d'interface

Le contrat exécutable reste `/q/openapi`.

| Opération | Changement |
|---|---|
| `POST /api/v1/projects` | 400 `DONNEE_INVALIDE`, attribut `depot`, si le premier dépôt a un propriétaire non admis ou indéterminable |
| `POST /api/v1/projects/{projectId}/repositories` | idem |
| `POST /api/v1/projects/{projectId}/inventory/refresh` | issue du dépôt non admis : `REJECTED`, motif « propriétaire non admis » |
| `POST /api/v1/projects/{projectId}/activite/collecte` | nouvelle issue `NON_ADMIS` |
| `POST /api/v1/reglementaire/fiches/{id}/demande-evolution` | 400 `DEMANDE_NON_ADMISE`, attribut `adresse`, si le propriétaire du dépôt de la demande n'est pas admis (après les refus de REG-09) |

Réglage : `argos.scm.github.proprietaires-admis` et `argos.scm.gitlab.proprietaires-admis`, listes séparées par des virgules, lues au démarrage depuis les variables d'environnement `ARGOS_GITHUB_PROPRIETAIRES_ADMIS` et `ARGOS_GITLAB_PROPRIETAIRES_ADMIS`, vides par défaut, transmises par `compose.yaml` et déclarées dans `.env.example` [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; noms de propriétés et de variables : PROPOSITION, l'audit suggère `argos.scm.proprietaires-admis`].

## Persistance et intégrité

Aucune migration : la liste est un réglage de configuration [DÉCISION — porteur du projet, 2026-11-29, Q-1]. Le numéro `V29`, réservé à ce changement pour une éventuelle table gérée en base, est rendu. Un dépôt hors liste garde sa ligne `project_repository` (D2).

## Transactions, concurrence et idempotence

Le contrôle est une fonction pure de la référence et de la configuration ; aucun verrou. Le retrait d'un propriétaire prend effet au redémarrage (configuration) : un import en cours n'est pas interrompu.

## Sécurité et isolation

- Supprime la délégation confuse : un compte ne peut plus faire lire par le serveur un dépôt privé hors du périmètre déclaré par l'exploitant.
- Un refus ne révèle pas l'existence du dépôt : aucune requête n'est émise, donc aucune différence entre dépôt existant et inexistant.
- Le message de refus nomme le propriétaire saisi, jamais la liste admise.
- Une forge sans jeton n'est lue que sans authentification : elle ne voit que des dépôts publics, d'où son exemption (D4).
- Pour une demande d'évolution, les refus de REG-09 précèdent le contrôle des propriétaires : un non-membre ne peut pas sonder la liste admise.

## Gestion des erreurs et reprise

Refus permanent, sans nouvelle tentative. Le passage planifié poursuit les autres dépôts (INV-11).

## Observabilité

Journal `WARN` par refus de lecture (forge, propriétaire, projet), sans jeton (EXP-13). Pas de nouvelle métrique [PROPOSITION].

## Performance et stratégie de mesure

Non applicable : comparaison en mémoire sur une liste courte.

## Compatibilité, migration et retour arrière

- **BREAKING** (exploitation) : un déploiement avec jeton et sans liste ne rattache ni ne lit plus aucun dépôt de cette forge et n'y associe plus de demande d'évolution [DÉCISION — porteur du projet, 2026-11-29, Q-2]. Le guide de déploiement, `.env.example` et la note de version l'annoncent ; le journal de démarrage signale une forge dotée d'un jeton sans propriétaire admis.
- Migration de données : aucune ; `V29` rendue.
- Dépôts déjà rattachés hors liste : conservés, non lus, issue `REJECTED` avec motif visible ; pas de détachement automatique (D2). Les demandes d'évolution déjà associées gardent leur lien et leur dernier état lu.
- Retour arrière : supprimer le contrôle et les variables ; aucune donnée à migrer.

## Décisions, alternatives et compromis

### D1 — Liste blanche de propriétaires par forge, réglée par l'exploitant

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1]
- **Choix** : réglage de configuration par forge, lu au démarrage depuis une variable d'environnement de l'exploitant, transmise par `compose.yaml`, déclarée dans `.env.example` et contrôlée par `scripts/verifier-configuration.mjs`.
- **Justification** : l'exploitant est celui qui fournit le jeton et connaît sa portée ; aucune migration ; testable sans IHM.
- **Alternatives écartées** (porteur, 2026-11-29) : rattachement réservé à l'administrateur plateforme — retire l'autonomie des espaces sans borner la portée du jeton ; liste gérée en base par l'administrateur plateforme dans l'IHM — plus souple, mais table, API et IHM (`V29`, rendue). Écartée aussi : jeton réservé aux dépôts déclarés par l'exploitant et lecture anonyme des autres — garde l'ouverture mais double les chemins de lecture et les quotas anonymes sont faibles.
- **Compromis** : un nouveau propriétaire demande une modification de configuration et un redémarrage.
- **ADR** : candidat à un ADR « Portée des jetons de forge du serveur » (Proposé), rédigé seulement si le porteur le demande.

### D2 — Contrôle de lecture dans scm-connector, en plus du contrôle de saisie ; dépôts hors liste conservés

- **Statut** : [PROPOSITION] ; conservation des dépôts hors liste : [DÉCISION — porteur du projet, 2026-11-29, Q-3]
- **Choix** : refus levé par scm-connector avant toute requête ; l'API appelle le même contrôle à la saisie. Un dépôt déjà rattaché hors liste reste rattaché, n'est plus lu, et son import donne `REJECTED`, motif « propriétaire non admis », écrit dans les échecs d'import du projet comme tout refus.
- **Justification** : couvre les dépôts rattachés avant la mise à jour et tout futur appelant (INV-3) ; un ajout ultérieur du propriétaire à la liste rétablit la lecture sans nouvelle saisie.
- **Alternatives écartées** : contrôle à la saisie seul — laisse lire les dépôts existants ; détacher automatiquement les dépôts hors liste — destructif et irréversible, écarté par le porteur (Q-3).
- **Compromis** : deux points d'appel d'une même règle.
- **ADR** : non : décision locale.

### D3 — Identifiant GitLab numérique refusé quand une liste s'applique

- **Statut** : [PROPOSITION]
- **Choix** : quand la liste s'applique à GitLab, un identifiant numérique est refusé à la saisie et un dépôt numérique déjà rattaché est traité comme non admis.
- **Justification** : son propriétaire ne se déduit pas sans interroger la forge, ce qui serait déjà une requête avec le jeton.
- **Alternatives écartées** : résoudre l'identifiant par l'API GitLab sans jeton — échoue pour un projet privé.
- **Compromis** : l'administrateur d'espace doit saisir le chemin `groupe/projet`.
- **ADR** : non : décision locale.

### D4 — Forge sans jeton exemptée, liste vide refusant tout

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-2]
- **Choix** : la liste ne s'applique qu'à une forge dotée d'un jeton non vide ; avec un jeton, une liste vide refuse tout dépôt et toute demande d'évolution de cette forge.
- **Justification** : sans jeton, la forge ne sert que des dépôts publics, sans délégation possible ; avec un jeton, l'absence de liste ne doit pas valoir autorisation (refus par défaut).
- **Alternatives écartées** : liste vide valant « tout admis » — rétablit la délégation confuse sur un déploiement non mis à jour ; liste exigée même sans jeton — contrainte sans gain de sécurité.
- **Compromis** : rupture d'exploitation (**BREAKING**) pour un déploiement doté d'un jeton, annoncée par l'avertissement de démarrage.
- **ADR** : non : couvert par l'ADR candidat de D1.

### D5 — Liste appliquée aux demandes d'évolution, après les contrôles de REG-09

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-4] ; code `DEMANDE_NON_ADMISE` et ordre des contrôles : [PROPOSITION]
- **Choix** : `ExpertiseFiches.associerDemande` appelle le contrôle des propriétaires sur le dépôt de la `Demande` reconnue, après `controlerAvantForge` et avant `DemandesEvolution.etat` ; `DemandesEvolution.etat` refuse aussi par `ProprietaireNonAdmis` (INV-3). Refus : 400 `DEMANDE_NON_ADMISE`, attribut `adresse`, fiche inchangée, aucun lien enregistré.
- **Justification** : même jeton, même délégation confuse que l'import ; placer le contrôle après REG-09 garde la réponse d'un appelant non autorisé indépendante du dépôt.
- **Alternatives écartées** : enregistrer le lien sans lire l'état — laisserait associer à une fiche un ticket qu'Argos ne doit pas lire et contournerait la règle de REG-08 (demande inexistante refusée) ; contrôle avant REG-09 — permettrait à un non-membre de sonder la liste admise.
- **Compromis** : un expert ne peut pas lier un ticket d'un dépôt hors liste, même public, quand la forge est dotée d'un jeton.
- **ADR** : non : couvert par l'ADR candidat de D1.

## Risques

- Exploitant qui oublie la liste après mise à jour → plus aucun import ; atténuation : avertissement au démarrage, note de version, guide.
- Organisation GitHub admise trop large (jeton personnel voyant plusieurs organisations) → reste de la responsabilité de l'exploitant ; le guide recommande un jeton à portée fine.

## Écarts code / tests / specs / documentation

- La portée des jetons de forge et les propriétaires admis sont décrits dans `/docs/specifications/exploitation-plateforme.md` et le guide de déploiement (tâche 3.2).
- Le contrôle du propriétaire et le jeton qui lit l'état d'une demande d'évolution sont décrits dans `/docs/specifications/veille-reglementaire.md` (tâche 3.1).

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| INV-15-S1, S2, S3, S5 | intégration | `chain/ProprietairesAdmisTest`, forge simulée sans requête reçue pour un dépôt refusé | passe (2026-11-29) |
| INV-15-S4 | intégration et unitaire | `chain/ProprietairesAdmisTest.inv15S4ProprietaireIndeterminable`, `api/SaisieProjetTest.inv15S4IdentifiantGitlabNumeriqueRefuse`, `scm/ProprietairesAdmisTest` | passe (2026-11-29) |
| INV-15-S6, S7 | intégration | `chain/ForgesSansListeTest` | passe (2026-11-29) |
| PIN-07-S1, S2 | intégration | `chain/ProprietairesAdmisTest` (`pin07S1CollecteImmediateDUnDepotNonAdmis`, `pin07S2CollectePlanifiee`) | passe (2026-11-29) |
| REG-10-S1, S2, S4 | intégration REST | `chain/ProprietairesAdmisTest` (`reg10S1`, `reg10S2`, `reg10S4`) | passe (2026-11-29) |
| REG-10-S3 | intégration et unitaire | `chain/DemandeEvolutionControleeTest.reg09S4ExpertAutorise` (configuration de test sans jeton), `scm/ProprietairesAdmisTest.forgeSansJetonExemptee` | passe (2026-11-29) |
| INV-1, INV-2, INV-4 | unitaire | `scm/ProprietairesAdmisTest` | passe (2026-11-29) |

## Documentation durable impactée

- `/docs/specifications/inventaire-sbom.md` (INV-15), `/docs/specifications/activite-projets.md` (PIN-07), `/docs/specifications/veille-reglementaire.md` (REG-10).
- arc42 §5 (ligne scm-connector), §8.3 Sécurité ; `/docs/deploiement/synology-et-pc.md` ; `.env.example`, `compose.yaml`.

## Questions ouvertes

Aucune : Q-1 à Q-4 sont tranchées (proposal.md, « Questions ouvertes » ; D1, D2, D4, D5).
