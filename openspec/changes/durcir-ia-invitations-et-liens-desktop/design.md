# Conception : isoler le modèle d'IA local, réserver la lecture des invitations et borner les liens du client desktop

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : complète — réseau des conteneurs, politique RLS par migration et frontière de sécurité du client desktop, avec une rupture de comportement.

## Contexte technique

- `compose.yaml` ne déclare aucun réseau : tous les services, dont `ollama` (profil `ia`), partagent le réseau par défaut du projet, qui sort vers l'extérieur ; le modèle se télécharge par `docker compose exec ollama ollama pull …` ; seul `age` est sans réseau [EXISTANT — `compose.yaml:8`, `:275-299`, `:309`].
- La politique `invitation_lecture` admet tout membre de l'espace courant (`argos_espace_autorise`) ou le destinataire (`lower(email) = argos_email_courant()`) ; l'émission et la révocation exigent déjà le rôle `ADMINISTRATEUR` [EXISTANT — `V2__comptes_et_acces.sql:232-241`]. Le service exige ce rôle pour lister les invitations d'un espace [EXISTANT — `EspacesService.java:177-178`]. Les traitements techniques passent par `argos_technique` et ses politiques propres [EXISTANT — `V22__roles_connexion_et_technique.sql:1-16`].
- Le client desktop ouvre par `shell.openExternal` toute URL `http:` ou `https:` reçue par `will-navigate` ou `setWindowOpenHandler` (`fenetre.js:14`, `:72-78`, `:100`, `:112` ; `main.js:117-118`, `:134-136`) et la page d'autorisation construite depuis l'émetteur configuré (`main.js:268` ; `connexion.js:98-133`), émetteur `http` admis (`reglages-emballes.js:11`) [EXISTANT].

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| EXP-29 | D1 ; Sécurité et isolation ; Compatibilité | DC-1 |
| ACC-19 | D2 ; Persistance et intégrité | — |
| NOT-10 | D3, D4 ; Traitements et interactions | DC-2 |

## Objectifs et non-objectifs

**Objectifs :**
- Une exfiltration par le modèle local devient impossible par le réseau une fois le modèle téléchargé.
- La RLS refait, pour la lecture des invitations, le contrôle de rôle que fait le service.
- Le desktop n'ouvre aucune adresse `http` distante.

**Non-objectifs :**
- Isoler du réseau les autres conteneurs (`argos`, `keycloak`, `postgres`).
- Changer la conservation des invitations closes.
- Changer le contrat IPC entre le client desktop et l'IHM (le message de refus est affiché par le processus principal, D4).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Ollama, modèle d'IA local | servir le modèle sur le seul réseau interne | joindre l'extérieur une fois le modèle téléchargé | modifié (déploiement) |
| Quarkus Backend | joindre Ollama par le réseau interne et les sources par le réseau par défaut | — | modifié (déploiement) |
| PostgreSQL (`Workspace`, table `invitation`) | réserver la lecture des invitations | changer l'émission, la révocation, l'acceptation | modifié (RLS) |
| Client desktop Electron | filtrer toute adresse passée à `shell.openExternal` | ouvrir une adresse `http` distante | modifié |

## Modèle de domaine et invariants

Non applicable pour le modèle (aucune entité nouvelle). Invariants testables :
- INV-1 : aucun réseau auquel est relié le conteneur `ollama` démarré par `docker compose --profile ia up` n'a de passerelle vers l'extérieur (`internal: true`).
- INV-2 : sous `argos_app`, `SELECT` sur `invitation` ne rend une ligne que si le compte courant est administrateur de son espace (espace courant) ou si son adresse est celle du compte courant.
- INV-2 bis : `argos_compte_visible(p)` n'est vrai par une invitation que si `p` en est l'auteur et que le compte courant en est le destinataire ou administrateur de son espace ; l'appartenance commune reste inchangée.
- INV-3 : toute adresse passée à `shell.openExternal` passe par une seule fonction pure de filtrage (D3).

## Traitements et interactions

### DC-1 — Réseaux du profil `ia`

Question : par quels réseaux le modèle local est-il joignable, et lequel sort vers l'extérieur ? Type : flowchart à stéréotypes C4 (vue de déploiement). Vue cible. Concerne EXP-29.

```mermaid
flowchart LR
    EXT["«External» Sources, forges, fournisseur d'identité"]
    subgraph DEF["«Network» réseau par défaut du projet (sortie vers l'extérieur)"]
        ARGOS["«Container» argos"]
        DL["«Container» téléchargement du modèle\nprofil outils, ponctuel"]
    end
    subgraph IA["«Network» réseau interne IA (internal: true)"]
        OLLAMA["«Container» ollama\nprofil ia"]
    end
    VOL[("«Volume» argos-ollama")]
    ARGOS -->|HTTPS| EXT
    ARGOS -->|HTTP API Ollama| OLLAMA
    OLLAMA --- VOL
    DL -->|télécharge le modèle| EXT
    DL --- VOL
```

Explication : `argos` est relié aux deux réseaux ; `ollama` au seul réseau interne ; le service de téléchargement, lancé à la demande, partage le volume du modèle et sort par le réseau par défaut, puis s'arrête. Aujourd'hui, tout est sur le réseau par défaut.

### DC-2 — Ouverture d'une adresse par le client desktop

Question : quelles adresses le client desktop remet-il au navigateur du système ? Type : organigramme (flowchart). Vue cible. Concerne NOT-10.

```mermaid
flowchart TD
    A["Adresse demandée : lien, nouvelle fenêtre ou page d'autorisation"] --> B{"URL lisible ?"}
    B -->|non| R["Non ouverte, refus journalisé, message à l'utilisateur"]
    B -->|oui| C{"Schéma"}
    C -->|https| O["shell.openExternal"]
    C -->|http| D{"Hôte exactement localhost, 127.0.0.1 ou [::1] ?"}
    D -->|oui| O
    D -->|non| R
    C -->|autre| R
```

Explication : une seule fonction pure décide pour les trois points d'appel (`gestionnaireNavigation`, `gestionnaireOuverture`, `ouvrirNavigateur` de la connexion) ; la comparaison porte sur `URL.hostname` (`[::1]` se lit `[::1]`), jamais sur un préfixe de chaîne.

## États et transitions

Non applicable — aucun cycle de vie introduit.

## Contrats d'interface

Non applicable — aucun contrat REST, MCP ou IPC ne change ; la liste `GET /api/v1/espaces/{espaceId}/invitations` garde ses droits.

## Persistance et intégrité

Migration Flyway au prochain numéro libre vérifié sur toutes les branches (`node .claude/scripts/numeros-libres.mjs`, changements actifs, arc42 §8.7), réservé au démarrage du développement (ADR-0032) ; aucun numéro n'est fixé ici. Contenu (D2) : `DROP POLICY invitation_lecture ON invitation` puis `CREATE POLICY invitation_lecture ON invitation FOR SELECT TO argos_app USING ((argos_espace_autorise(espace_id) AND argos_role_dans(espace_id) = 'ADMINISTRATEUR') OR lower(email) = argos_email_courant())`, puis `CREATE OR REPLACE FUNCTION argos_compte_visible(p_compte uuid)` (mêmes attributs `STABLE SECURITY DEFINER SET search_path = public` que V2 `:153-165`, droits d'exécution inchangés) dont la branche invitation devient `i.invite_par = p_compte AND (lower(i.email) = argos_email_courant() OR argos_role_dans(i.espace_id) = 'ADMINISTRATEUR')`, dans une transaction ; aucune donnée modifiée ; arc42 §8.7 inventorie la migration et son retour arrière (recréer la politique et la fonction de V2).

## Transactions, concurrence et idempotence

La politique est évaluée à chaque requête : un rôle retiré s'applique dès la requête suivante (ACC-19-S4), comme ACC-05.

## Sécurité et isolation

- Le réseau interne retire la seule voie d'exfiltration réseau du modèle (données de classe autorisée par IAG-02, mais contenu externe non fiable en entrée).
- La RLS des invitations devient une défense en profondeur réelle : une requête qui contourne `EspacesService` ne lit plus les adresses invitées.
- Le filtre du desktop vaut pour le contenu de la page, jugé non fiable, et pour l'émetteur configuré.

## Gestion des erreurs et reprise

- Téléchargement interrompu : la procédure se relance ; le service de téléchargement n'a pas d'état hors du volume.
- Adresse refusée par le desktop : non ouverte, journalisée (`console.error` du processus principal) et signalée à l'utilisateur par un message explicite (D4) [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1].

## Observabilité

Le refus d'une adresse par le desktop est écrit dans le journal du processus principal, sans la requête complète (schéma et hôte seulement).

## Performance et stratégie de mesure

Non applicable — aucune cible de performance concernée.

## Compatibilité, migration et retour arrière

- Réseaux : `docker compose --profile ia up -d` recrée `ollama` sur le réseau interne, volume conservé (EXP-29-S4) ; une installation qui télécharge par `docker compose exec ollama ollama pull` adopte la procédure dédiée (guide, en-tête de `compose.yaml`). Retour arrière : version précédente de `compose.yaml`.
- RLS : retour arrière par une migration qui recrée la politique de V2 (pas de retour automatique, ADR-0032).
- Desktop (**BREAKING**) : un émetteur `http` hors bouclage ne permet plus la connexion ; l'exploitant publie Keycloak en HTTPS (`exiger-https-portail-distant`). Retour arrière : version précédente du client.

## Décisions, alternatives et compromis

### D1 — Réseau interne pour Ollama, téléchargement par un service ponctuel

- **Statut** : [PROPOSITION] — met en œuvre la décision du porteur du projet du 2026-12-05 (Q-1).
- **Choix** : réseau `ia` déclaré `internal: true` dans `compose.yaml`, auquel sont reliés `ollama` (seul réseau) et `argos` (en plus du réseau par défaut) ; service ponctuel de téléchargement (profil `outils`, même image `ollama/ollama`, même volume `argos-ollama`, relié au seul réseau `telechargement`, non interne et réservé à ce service, sans `postgres`, `argos` ni `keycloak`, `ollama serve` puis `ollama pull <modèle>` puis arrêt), lancé par `docker compose run --rm`, à conteneur `ollama` arrêté pour éviter deux écritures concurrentes dans le volume.
- **Justification** : l'isolement est déclaratif et vérifiable par `docker inspect` (EXP-29-S2) ; aucune commande manuelle sur le réseau ne reste à défaire.
- **Alternatives écartées** : `docker network connect` puis `disconnect` du conteneur de service — étape manuelle qu'un oubli laisse ouverte ; `network_mode: none` — le serveur ne joindrait plus le modèle ; téléchargement hors du NAS puis copie du volume — procédure plus lourde sur Container Manager.
- **Compromis** : la mise à jour d'un modèle impose un arrêt bref du service `ollama`.
- **ADR** : non : application d'ADR-0029 ; à reconsidérer si la recette sur le NAS (R-8) montre que Container Manager ne respecte pas `internal: true`.

### D2 — Politique `invitation_lecture` restreinte aux administrateurs

- **Statut** : [PROPOSITION] — met en œuvre les décisions du porteur du projet du 2026-12-05 (Q-2 de ce changement, [DÉCISION — décision du porteur du projet, 2026-12-05]).
- **Choix** : remplacer la politique par la condition de `invitation_revocation` pour l'espace (`argos_espace_autorise(espace_id) AND argos_role_dans(espace_id) = 'ADMINISTRATEUR'`), en gardant la branche du destinataire ; dans `argos_compte_visible`, remplacer `argos_est_membre(i.espace_id)` par `argos_role_dans(i.espace_id) = 'ADMINISTRATEUR'` (ACC-19-S5).
- **Justification** : même expression que les politiques d'écriture déjà en place ; le destinataire garde la lecture nécessaire à l'acceptation et à l'inscription (`ComptesService.java:127-131`) ; un membre qui ne lit plus les invitations n'a plus de raison d'en voir les auteurs (moindre privilège).
- **Alternatives écartées** : contrôle applicatif seul — c'est l'état que l'audit relève.
- **Compromis** : aucun pour l'API (le service exige déjà le rôle).
- **ADR** : non : application d'ADR-0016.

### D3 — Filtre unique des adresses externes du desktop

- **Statut** : [PROPOSITION] — met en œuvre la décision du porteur du projet du 2026-12-05 (Q-3) et `.claude/rules/desktop-electron.md:14`.
- **Choix** : une fonction pure (`fenetre.js`, remplaçant `isExternalWebUrl`) admet `https:` et `http:` sans identifiants d'hôte `localhost`, `127.0.0.1` ou `[::1]` ; `main.js` passe toute ouverture, y compris `ouvrirNavigateur` de la connexion, par une fonction qui l'applique avant `shell.openExternal`.
- **Justification** : un seul point de décision testable sans Electron (doubles de `test/electron-factice.js`).
- **Alternatives écartées** : filtrer dans chaque appelant — trois copies de la règle ; refuser l'émetteur `http` dès la lecture des réglages — refus plus tôt, mais sans régler les liens de la page (peut compléter D3).
- **Compromis** : rupture pour un émetteur `http` du réseau local (**BREAKING**).
- **ADR** : non : précision d'ADR-0022 (Décision 4), par note datée.

### D4 — Message de refus affiché par le processus principal

- **Statut** : [PROPOSITION] — met en œuvre la décision du porteur du projet du 2026-12-05 (Q-1, [DÉCISION — décision du porteur du projet, 2026-12-05]).
- **Choix** : la fonction qui applique le filtre de D3 affiche, à chaque refus, une boîte de message Electron sans fenêtre parente (`dialog.showMessageBox`), donc non modale, de texte « Lien non ouvert : seules les adresses https sont autorisées. » (exemple du porteur) et d'une précision sur le bouclage, complété pour la page d'autorisation par l'origine de l'émetteur non autorisé ; une seule boîte est ouverte à la fois ; le journal reçoit le schéma et l'hôte (tronqué à 253 caractères). Une adresse ouverte n'affiche rien.
- **Justification** : le message ne dépend pas de l'IHM chargée (la page d'autorisation est refusée avant toute session) et n'ajoute aucun canal IPC.
- **Alternatives écartées** : message affiché par l'IHM par un canal IPC — contrat IPC à étendre, et inopérant pour un refus avant connexion ; notification système — détournerait NOT-01 à NOT-05.
- **Compromis** : tant qu'une boîte est ouverte, un refus de plus s'écrit au journal sans afficher d'autre boîte ; l'utilisateur ne voit pas chaque lien refusé d'une rafale.
- **ADR** : non : précision d'ADR-0022.

## Risques

- Container Manager du Synology ignore `internal: true` → EXP-29-S1 et S2 rejoués sur le NAS lors de la recette R-8 ; écart consigné sinon.
- Une installation desktop existante pointe un émetteur `http` du réseau local → **BREAKING** annoncé dans les notes de version et `argos-desktop/README.md`.
- Un test ou un parcours lit les invitations sous un rôle non administrateur → la suite complète (`mvn clean verify`) le révèle.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| EXP-29-S1, S2 | exploitation | `docker inspect` des réseaux ; requête sortante depuis le conteneur `ollama` qui échoue ; appel du modèle par Argos ; poste puis NAS (R-8) | à faire |
| EXP-29-S5 | contrôle permanent | `scripts/verifier-configuration.test.mjs` (`ecartsIsolementModeleIa`) ; `docker compose config` | réalisée |
| EXP-29-S3, S4 | exploitation | procédure de téléchargement rejouée sur une installation neuve, recréation du conteneur | à faire |
| ACC-19-S1, S4 | intégration (base) | test de défense en profondeur sous `argos_app` (`api/comptes/DefenseEnProfondeurTest`) | à écrire |
| ACC-19-S2, S3 | intégration (API) | `api/comptes/InvitationsTest` existant, rejoué ; cas S3 ajouté s'il manque | à vérifier |
| NOT-10-S1 à S5 | unitaire | `argos-desktop/test/fenetre.test.js` | à écrire |
| NOT-10-S6 | unitaire | `argos-desktop/test/main.test.js` ou `connexion.test.js` | à écrire |
| NOT-10-S7 | unitaire | `argos-desktop/test/main.test.js` (double de `dialog` et du journal) | à écrire |
| NOT-10-S8 | unitaire | `argos-desktop/test/fenetre.test.js` | réalisée |
| ACC-19-S5 | intégration (base) | `api/comptes/DefenseEnProfondeurTest` (méthode à écrire), à côté de `#moindrePrivilegeSurLesComptesEtLeJournal` | à écrire |

## Documentation durable impactée

- Fiches `/docs/specifications/exploitation-plateforme.md`, `comptes-acces.md`, `notifications-poste.md`.
- D-11 (`/docs/architecture/diagrams/d-11-deploiement-cible.md`), D-12 (B4, B8), arc42 §7 (réseaux), §8.1 (`invitation_lecture`), §8.7 (migration) ; identifiants de diagrammes inchangés.
- `/docs/deploiement/synology-et-pc.md` (procédure de téléchargement), en-tête de `compose.yaml`, `.claude/rules/desktop-electron.md`, `argos-desktop/README.md`, ADR-0022 (note datée).

## Questions ouvertes

Aucune : Q-1 et Q-2 de proposal.md sont tranchées [DÉCISION — décision du porteur du projet, 2026-12-05] ; Q-1 donne NOT-10-S7 et D4, Q-2 ACC-19-S5 et la fonction de D2. Le 2026-12-09, le porteur a de plus décidé [DÉCISION — décision du porteur du projet, 2026-12-09] : réseau dédié au service de téléchargement (EXP-29-S5, D1), refus des identifiants dans les adresses `http` de bouclage (NOT-10-S8, D3), une seule boîte de refus à la fois (D4), aucun délai ni contrôle de santé ajouté à l'attente du téléchargement ; pour un émetteur refusé, la boîte du desktop précise le refus d'adresse et le message de l'IHM (`MESSAGE_LANCEMENT_ECHOUE`, `argos-ui/src/session/gestionnaire.ts`) nomme les trois causes qu'elle ne distingue pas (adresse refusée, abandon, délai), sans canal IPC de plus.
