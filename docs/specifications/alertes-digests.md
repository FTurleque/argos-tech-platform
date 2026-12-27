# Fiche capacité : `alertes-digests`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `ALR` |
| Spec de référence | [`/openspec/specs/alertes-digests/spec.md`](/openspec/specs/alertes-digests/spec.md) |
| Changements archivés | [`2026-11-16-diffuser-alertes-et-digests`](/openspec/changes/archive/2026-11-16-diffuser-alertes-et-digests/proposal.md) ; [`durcir-autorisations-et-debits`](/openspec/changes/archive/2026-11-25-durcir-autorisations-et-debits/proposal.md) (ALR-08) ; [`2026-11-26-alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md) (ALR-09) ; [`2026-11-20-automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/specs/alertes-digests/spec.md) (ALR-07) ; [`2026-11-27-accelerer-requetes-chaudes`](/openspec/changes/archive/2026-11-27-accelerer-requetes-chaudes/proposal.md) (ALR-10) |
| Changement archivé du 2026-12-22 | [`limiter-alertes-aux-profils-actifs`](/openspec/changes/archive/2026-12-22-limiter-alertes-aux-profils-actifs/proposal.md) (ALR-11, ALR-12) |
| Changement archivé du 2026-12-27 | [`borner-envoi-et-liens-des-alertes`](/openspec/changes/archive/2026-12-27-borner-envoi-et-liens-des-alertes/proposal.md) (ALR-05, ALR-06, ALR-07 et ALR-09 modifiées, ALR-13 à ALR-15) ; [`preciser-lien-des-rappels-et-priorite-de-la-sbom`](/openspec/changes/archive/2026-12-27-preciser-lien-des-rappels-et-priorite-de-la-sbom/proposal.md) (ALR-09 modifiée) |
| Statut de la capacité | livrée ; implémentation et tests dans `argos-server` |
| Composants (arc42 §5) | `alerting`, `workspace`, `impact-engine` |

## Objectif

[EXIGENCE — ALR-01 à ALR-15, `diffuser-alertes-et-digests` et changements suivants] Prévenir chaque utilisateur des éléments qui le concernent, immédiatement quand c'est grave et établi, sinon dans un résumé, sans bruit inutile.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur | reçoit alertes et résumés selon ses abonnements | [EXISTANT] — `MoteurAlertes`, `ResumesPeriodiques` |
| Administrateur d'espace | définit les règles du socle d'équipe (abonnements `TEAM`) | [EXISTANT] — ABO-03, ABO-06 |
| Serveur de messagerie | relais SMTP du Synology (DSM) qui achemine les e-mails | [DÉCISION] du 2026-11-16 (Q-1) ; [EXISTANT] — `CanalEmail` |
| Client desktop | lit les alertes `DESKTOP` et confirme leur remise | [EXISTANT] — contrat `/api/v1/alertes` ; client : changement `notifier-sur-le-poste` |

## Périmètre et exclusions

Inclus :

- évaluation des règles, regroupement, résumés quotidiens et hebdomadaires, envoi par e-mail avec nouvelles tentatives, mise à disposition des alertes au client desktop (contrat utilisé par `notifier-sur-le-poste`).

Exclus :

- les canaux de messagerie d'équipe (Teams, Slack, Matrix) : aucun pour l'instant [DÉCISION] du 2026-11-16 (Q-2) ;
- le statut d'action d'un impact (corrigé, risque accepté) : relève de `correlation-impact` ;
- la notification système du poste : relève de `notifications-poste`.
- les baromètres du profil `emploi` : ni alerte, ni résumé, ni courriel, ni notification du poste (EMP-08, [PROPOSITION — `barometres-emploi`] ; `argos-server/src/test/java/io/argos/alerting/BarometresHorsDigestsTest.java`), leur abonnement ne portant aucun critère qui s'applique à un impact.

## Préconditions et déclencheurs

Impacts calculés (`correlation-impact`) : `impact-engine` publie l'événement `ImpactsRecorded` après une corrélation qui porte au moins un impact nouveau, rouvert, de niveau changé ou porté par une nouvelle version de l'avis, et ne publie rien sinon ; abonnements définis (`abonnements-veille`) ; comptes et appartenances (`comptes-acces`). Les résumés partent à heure fixe (tâches planifiées Quarkus Scheduler).

### Configuration d'exploitation

Configuration par variables d'environnement (aucun secret versionné) :

| Variable | Rôle | Défaut |
|---|---|---|
| `ARGOS_SMTP_HOST`, `ARGOS_SMTP_PORT` | relais SMTP du Synology | `localhost`, `587` |
| `ARGOS_SMTP_USER`, `ARGOS_SMTP_PASSWORD` | authentification au relais | aucune |
| `ARGOS_SMTP_STARTTLS` | `DISABLED`, `OPTIONAL` ou `REQUIRED` | `REQUIRED` |
| `ARGOS_MAIL_FROM` | expéditeur | `argos@localhost` |
| `ARGOS_PUBLIC_URL` | adresse publique de l'IHM, base des liens des alertes, résumés et rappels (`argos.alerting.lien-base`, ALR-09) | `http://localhost:5173` (serveur seul) ; `http://localhost:${ARGOS_PORT}` dans `compose.yaml` |
| `ARGOS_RESUME_QUOTIDIEN_CRON`, `ARGOS_RESUME_HEBDOMADAIRE_CRON`, `ARGOS_ALERTES_FUSEAU` | horaires des résumés | `0 0 8 * * ?`, `0 0 8 ? * MON`, `Europe/Paris` |

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Impact | signal (titre, gravité, source), projet, espace, niveau, paquet | niveau `EXACT`, `PROBABLE` ou `A_VERIFIER` | [EXISTANT] — `ImpactsRecorded` |
| Règle | abonnement actif, hors abonnement `PERSONAL` d'un profil inactif (ALR-11) : canal, fréquence, critères `PROJECT`, `PACKAGE`, `SOURCE`, `TECHNOLOGY`, `SEVERITY` | canal `EMAIL` ou `DESKTOP` ; fréquence `IMMEDIATE`, `DAILY` ou `WEEKLY` ; gravité `LOW`, `MODERATE`, `MEDIUM`, `HIGH` ou `CRITICAL` | [EXISTANT] — `RegleAlerte` |
| Alerte | titre, gravité, projets autorisés du destinataire, sources, lien vers l'élément, résumé IA éventuel et son état | données autorisées du destinataire seulement (ALR-06) | [EXISTANT] — table `alerte` (V8) |
| Résumé | éléments non alertés de la période, avec projets, sources et liens | aucun résumé vide (ALR-04-S2) | [EXISTANT] — table `alerte`, éléments `resume_element` |
| Contrat desktop | `GET /api/v1/alertes?canal=&etat=`, `GET /api/v1/alertes/{id}`, `POST /api/v1/alertes/{id}/remise` | alertes de l'appelant seulement | [EXISTANT] — `AlertesResource` |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Alerte immédiate quand une règle `IMMEDIATE` concerne l'impact et que la gravité minimale est atteinte | ALR-01 | ABO-02 | [EXISTANT] |
| Pas d'alerte immédiate sur un impact à vérifier ; l'élément reste dans le fil et entre dans le prochain résumé | ALR-02 | BE-0058 | [EXISTANT] |
| Une alerte par signal, utilisateur et canal, qui cite tous les projets concernés ; un rejeu n'en crée pas d'autre | ALR-03 | porteur du projet, 2026-12-25 ; décision D2 | [EXISTANT] |
| Résumés quotidien (08:00) et hebdomadaire (lundi 08:00), Europe/Paris, paramétrables ; aucun résumé sans élément nouveau | ALR-04 | ABO-02 (fréquence) ; [DÉCISION] du 2026-11-16 (Q-3) | [EXISTANT] |
| Résumé IA demandé avec un délai borné ; alerte envoyée sans lui s'il est indisponible, refusé ou au-delà du plafond journalier de la passerelle (instance ou espace, IAG-03), avec mention dans le message | ALR-05 | baseline v2.3 §6 ; QS-10 ; [DÉCISION] du porteur, 2026-12-08 (plafond journalier) | [EXISTANT] — `io.argos.aigateway.QuotasIa` ; `alerting/AlertesTest` (`alr05S1…` à `alr05S3…`) |
| Diffusion par e-mail (relais SMTP du Synology) et vers le client desktop ; un compte ne lit que ses alertes, celle d'un autre compte répond 404 et le refus est journalisé | ALR-06 | ARCH-0061 ; ACC-06 ; [DÉCISION] du 2026-11-16 (Q-1) | [EXISTANT] |
| Cinq tentatives d'envoi par e-mail au plus pour tout message (alerte, résumé, rappel, annonce) ; à l'échec de la cinquième, le message passe `EN_ECHEC`, n'est plus retenté et reste consultable | ALR-13 | [DÉCISION] du porteur, 2026-12-24 (Q-9) | [EXIGENCE] — ALR-13 ; `alerting/TentativesEnvoiTest` (`alr13…`) |
| Après un échec passager, aucune nouvelle tentative avant 1, 2, 4 puis 8 minutes selon le rang de l'échec, comptées depuis le passage de la tâche d'envoi | ALR-14 | [DÉCISION] du porteur, 2026-12-24 (Q-7) | [EXIGENCE] — ALR-14 ; `alerting/TentativesEnvoiTest` (`alr14…`) |
| La confirmation de remise marque `ENVOYEE` une alerte du poste `EN_ATTENTE` ; dans tout autre état, l'alerte est rendue inchangée ; refus sans effet pour un autre canal (409, `CANAL_NON_DESKTOP`) ou un autre compte (404) | ALR-15 | [DÉCISION] du porteur, 2026-12-24 ; ALR-06 ; ACC-06 | [EXIGENCE] — ALR-15 ; `ConsultationAlertes#remettre` ; `alerting/AlertesTest` (`alr15…`) |
| Aucune alerte immédiate ni mention dans un résumé pour un impact `écarté` ou `résolu` ; un impact rouvert redevient éligible et la même alerte repasse en attente ; une alerte annulée le reste quand le poste confirme sa remise ; un abonnement suspendu ne produit aucune notification (ABO-07) | ALR-07 | décisions J5 et J7 du porteur du projet, 2026-11-19 ; [DÉCISION] du porteur, 2026-12-24 (remise d'une alerte annulée) | [EXIGENCE] — ALR-07 ; changement [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/specs/alertes-digests/spec.md) |
| Chaque lien d'une alerte, d'un résumé ou d'un rappel est l'adresse publique de la plateforme suivie d'un gabarit de l'historique « hash » de l'IHM vers une vue existante : `/#/signaux/{id}` (signal), `/#/espaces/{id}/radar` (radar de l'espace), `/#/profils/artiste/opportunites/{id}` (opportunité), `/#/espaces/{id}?partie=reglementaire&fiche={fiche}` (fiche réglementaire, REG-14) ; aucun lien vers l'IHM ne vise un chemin qu'elle ne sert pas ; exception : le rappel d'une opportunité mène à l'adresse officielle de l'appel quand elle est connue, à l'opportunité dans l'IHM sinon | ALR-09 | AUD-ARC-22 ; ALR-06 ; REG-14 (fiche réglementaire) ; décision D5 de `alimenter-inventaire-et-completer-ihm` (gabarits `LiensIhm`, historique « hash » de `argos-ui/src/router.ts`) ; l'adresse publique est une donnée d'instance (SEC-0057, Accepté) | [EXIGENCE] — ALR-09 ; [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md) ; vérifiée par `alerting/LiensIhmTest`, `alerting/AlertesTest`, `argos-ui/tests/liens-alertes.test.mjs` |
| E-mail (alerte, résumé, rappel) seulement vers l'adresse que le fournisseur d'identité déclare vérifiée, enregistrée normalisée à la création du compte et tenue à jour à chaque connexion ; sans adresse vérifiée connue, aucun e-mail et l'élément reste visible dans Argos et sur le poste | ALR-08 | AUD-SEC-04 ; ALR-06 ; SEC-0057 (Accepté) ; décision du porteur, 2026-11-24 (comptes existants) | [EXIGENCE] — `durcir-autorisations-et-debits` (archivé) ; `alerting/AdresseVerifieeTest` |
| L'évaluation des règles d'un signal lit en une transaction les membres des espaces touchés et leurs espaces, les impacts actifs du signal, leurs abonnements actifs, leurs profils actifs et leurs alertes immédiates existantes (lecture technique filtrée par appartenance : chaque destinataire ne voit que les impacts de ses espaces), puis écrit alertes et éléments de résumé par lot : un nombre de requêtes indépendant du nombre de membres et de canaux ; les alertes créées restent en attente et la tâche planifiée d'envoi les diffuse | ALR-10 | AUD-PER-04 ; décision du porteur du projet, 2026-11-26 | [EXIGENCE] — ALR-10 ; `2026-11-27-accelerer-requetes-chaudes` |
| Aucune alerte immédiate ni élément de résumé au titre d'un abonnement `PERSONAL` dont le profil est inactif ; réactiver le profil les rétablit, sans rejouer la période ; un abonnement `TEAM` s'applique quel que soit le profil. Les profils sont ceux que l'API applique : enregistrés et publiés, sinon ceux par défaut | ALR-11 | ARCH-0060 (Accepté) ; ABO-14, ABO-15 ; [DÉCISION] du porteur, 2026-12-22 | [EXISTANT] — `AbonnementsDesProfils` ; `alerting/AlertesProfilsActifsTest` |
| À la composition d'un résumé, un élément en attente que seuls retiennent des abonnements d'un profil inactif est retiré | ALR-12 | ARCH-0060 (Accepté) ; ALR-04 ; [DÉCISION] du porteur, 2026-12-22 | [EXISTANT] — `ResumesPeriodiques` ; `alerting/AlertesProfilsActifsTest` |
| Conservation (`argos.conservation.alertes`, 180 jours) : les résumés envoyés ou annulés sont supprimés avec leurs éléments, qui ne sont pas renvoyés, et les alertes immédiates annulées ; les alertes immédiates envoyées, les rappels et les annonces restent ; un avis cité dans un résumé supprimé peut reparaître dans un résumé après un nouvel événement | EXP-26, ALR-03 | AUD-PER-35 ; décisions du porteur du projet, 2026-11-29 | [EXIGENCE] — EXP-26 de la capacité `exploitation-plateforme` ; [`completer-conservation-donnees`](/openspec/changes/archive/2026-12-02-completer-conservation-donnees/proposal.md), `alerting/ConservationAlertesTest` ; les résumés annulés, les rappels et les annonces : [EXISTANT] — `ConservationAlertes` |

## Droits d'accès et restrictions

Une alerte ne cite que les projets que le destinataire est autorisé à voir (ACC-04). Pour les alertes immédiates, les impacts actifs du signal sont lus en une fois par une lecture technique, hors rôle applicatif (`ImpactQueries#actifsDuSignal`), puis filtrés pour chaque destinataire sur les espaces dont il est membre (`MoteurAlertes`). Pour les résumés, les impacts sont relus sous le compte du destinataire, rôle `argos_app` et RLS de `project_impact` (`ImpactQueries#forSignals`). Les destinataires possibles sont les membres des espaces touchés ; une règle n'élargit aucun droit (ABO-05). Sous `argos_app`, un compte ne lit que ses alertes et ses éléments de résumé, et ne modifie que l'état et la date de remise de ses alertes `DESKTOP`. Une alerte d'un autre compte est introuvable via l'API et la tentative est journalisée (ACC-06).

## Effets de bord observables

- enregistrement des alertes et résumés, avec leur état d'envoi par canal (`EN_ATTENTE`, `ENVOYEE`, `EN_ECHEC`, `ANNULEE`), le nombre de tentatives et l'échéance de la suivante ;
- envoi d'e-mails ;
- migration `V24__adresse_verifiee_des_comptes.sql` : les adresses déjà enregistrées sont effacées ; aucun e-mail ne part vers un compte tant qu'il ne s'est pas reconnecté avec un jeton qui déclare son adresse vérifiée, les alertes restant visibles dans Argos et sur le poste. Les alertes au canal e-mail d'un compte sans adresse passent en échec sans envoi (ALR-06).

## Qualités mesurables

[QUESTION] La cible « alerte en moins d'une heure » (Q-4) n'est pas validée. Le parcours de test mesure le délai entre la collecte et l'envoi (moins d'une seconde avec les services de test) ; en exploitation, la diffusion des messages en attente a lieu toutes les minutes.

## Diagrammes

### DF-ALR-1 — Alerte immédiate ou résumé

- **Question** : un élément part-il en alerte immédiate ou dans le résumé ?
- **Type** : organigramme
- **Portée** : comportement implémenté
- **Exigences** : ALR-01, ALR-02, ALR-03, ALR-04, ALR-11

```mermaid
flowchart TD
    A["Nouvel impact visible<br/>par l'utilisateur"] --> R{"Une de ses règles, hors<br/>profil inactif, concerne<br/>l'impact ?"}
    R -- "non" --> Z["Rien"]
    R -- "oui" --> B{"Règle immédiate, gravité<br/>minimale atteinte et impact<br/>exact ou probable ?"}
    B -- "non" --> F["Fil de veille<br/>et prochain résumé"]
    B -- "oui" --> D{"Alerte déjà enregistrée pour ce<br/>signal, cet utilisateur et ce canal ?"}
    D -- "oui" --> E["Rien de plus"]
    D -- "non" --> G["Alerte immédiate<br/>avec ou sans résumé IA"]
```

Seuls les impacts établis qui satisfont une règle immédiate déclenchent une alerte, une seule fois par canal. Un élément alerté immédiatement n'est pas repris dans un résumé.

### DF-ALR-2 — État d'envoi d'un message

- **Question** : quels états un message (alerte, résumé, rappel ou annonce) traverse-t-il entre son enregistrement et sa diffusion, échecs et annulation compris ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : [EXISTANT] — colonne `alerte.etat` (migrations `V8__alertes_et_resumes.sql` et `V20__etat_traitement_impacts.sql`), `argos-server/src/main/java/io/argos/alerting/EnvoiAlertes.java`, `argos-server/src/main/java/io/argos/alerting/AlertesSansObjet.java`, `argos-server/src/main/java/io/argos/alerting/MoteurAlertes.java` (`creerImmediates`), `argos-server/src/main/java/io/argos/alerting/ConsultationAlertes.java` (`remettre`) ; `alerting/TentativesEnvoiTest`, `alerting/EchecSmtpTest`, `alerting/AlertesTest`, `alerting/AlertesImpactsTraitesTest`, `alerting/AdresseVerifieeTest`
- **Exigences** : ALR-03, ALR-06, ALR-07, ALR-08, ALR-10, ALR-13, ALR-14, ALR-15

```mermaid
stateDiagram-v2
    state "EN_ATTENTE" as Attente
    state "ENVOYEE" as Envoyee
    state "EN_ECHEC" as Echec
    state "ANNULEE" as Annulee

    [*] --> Attente: message enregistré
    Attente --> Envoyee: e-mail accepté par le relais
    Attente --> Envoyee: remise confirmée par le poste
    Attente --> Attente: échec passager, tentatives 1 à 4
    Attente --> Echec: cinquième tentative en échec
    Attente --> Echec: échec définitif
    Attente --> Annulee: plus aucun impact actif visible
    Annulee --> Attente: impact de nouveau publié
    Annulee --> Annulee: remise confirmée, sans effet
    Envoyee --> Envoyee: remise confirmée, sans effet
    Envoyee --> [*]
    Echec --> [*]
```

| Transition | Règle | Preuve |
|---|---|---|
| Enregistrement | toute alerte, tout résumé, tout rappel et toute annonce naît `EN_ATTENTE` ; la tâche `argos-envoi-alertes` le diffuse (ALR-10-S2) | `MoteurAlertes#creerImmediates`, `ResumesPeriodiques`, `RappelsRadar` |
| E-mail accepté | réservation du message (`FOR UPDATE SKIP LOCKED`, bail de 5 minutes), envoi hors transaction, puis enregistrement | `EnvoiAlertes#tenter` |
| Remise par le poste | aucun canal `DESKTOP` n'est implémenté côté serveur : le message attend `POST /api/v1/alertes/{id}/remise` ; seule une alerte `EN_ATTENTE` change d'état (ALR-15, DF-ALR-5) | `CanalDiffusion`, `ConsultationAlertes#remettre` |
| Échec passager | relais injoignable ou panne d'accès aux données : prochain essai après 1, 2, 4 puis 8 minutes (ALR-14) | `EnvoiAlertes#delai`, `argos.alerting.envoi.delai-initial`, `delai-max` |
| Cinquième tentative en échec | le message passe `EN_ECHEC` sans nouvelle échéance (`argos.alerting.envoi.tentatives-max`) et reste consultable (ALR-13, ALR-06-S2) | `EnvoiAlertes#tenter`, `alerting/TentativesEnvoiTest` |
| Échec définitif | adresse vérifiée absente (ALR-08) ou contenu illisible : `EN_ECHEC` dès la première tentative ; le message reste consultable | `CanalEmail#diffuser`, `EnvoiAlertes#tenter` |
| Annulation | alerte immédiate seulement : le destinataire voit des impacts du signal et aucun n'est `ouvert` ou `confirmé` ; contrôlée à l'événement `ImpactsTraites` et à chaque réservation (ALR-07-S1) | `AlertesSansObjet#annuler`, `AlertesSansObjet#annulerSiSansObjet` |
| Rétablissement | la même ligne repasse `EN_ATTENTE`, tentatives à zéro ; une alerte dans un autre état n'est pas réécrite (ALR-03) | `MoteurAlertes#creerImmediates` |

Un message `ENVOYEE` ou `EN_ECHEC` ne change plus d'état par l'envoi : un rejeu de l'évaluation ne recrée ni ne réécrit une alerte immédiate déjà enregistrée, la clé (signal, compte, canal) étant unique (ALR-03). `ANNULEE` ne concerne que les alertes immédiates ; un résumé dont tous les éléments ont perdu leur objet n'est pas créé (DF-ALR-3). La confirmation de remise n'écrit `ENVOYEE` que sur une alerte `EN_ATTENTE`, condition portée par la mise à jour elle-même : une alerte `ANNULEE` entre sa lecture par le poste et sa confirmation reste `ANNULEE`, sans date d'envoi (ALR-07-S3).

### DF-ALR-3 — Composition d'un résumé périodique

- **Question** : comment un résumé est-il composé à l'heure dite, et quand n'en part-il aucun ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `argos-server/src/main/java/io/argos/alerting/ResumesPeriodiques.java` (`composer`, `trier`, `enregistrerResume`), `argos-server/src/main/java/io/argos/alerting/AbonnementsDesProfils.java`, `argos-server/src/main/java/io/argos/impact/ImpactQueries.java` (`forSignals`) ; `alerting/AlertesTest`, `alerting/AlertesImpactsTraitesTest`, `alerting/AlertesProfilsActifsTest`
- **Exigences** : ALR-04, ALR-07, ALR-12

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Plan as Quarkus Scheduler
    participant Res as ResumesPeriodiques
    participant DB as PostgreSQL
    participant Imp as ImpactQueries
    participant Prof as AbonnementsDesProfils
    participant Env as EnvoiAlertes
    participant Mail as Relais SMTP

    Plan->>Res: argos-resume-quotidien ou argos-resume-hebdomadaire
    Res->>DB: destinataires et canaux ayant des resume_element en attente
    loop chaque destinataire et canal
        Res->>DB: retirer les éléments déjà alertés immédiatement, lire les autres
        Res->>Imp: forSignals sous le compte du destinataire (RLS, impacts actifs)
        Res->>Prof: repartir les abonnements selon les profils actifs
        Res->>DB: supprimer les éléments sans impact visible ou retenus par un seul profil inactif
        alt aucun élément restant
            Note over Res: aucun résumé (ALR-04-S2, ALR-07-S2, ALR-12-S1)
        else au moins un élément
            Res->>DB: INSERT alerte DAILY ou WEEKLY, EN_ATTENTE, éléments rattachés
        end
    end
    Res->>Env: envoyer(résumés créés)
    Env->>Mail: e-mail du résumé (canal EMAIL)
```

| Étape | Précision | Preuve |
|---|---|---|
| Déclenchement | 08:00 chaque jour et le lundi, fuseau `argos.alerting.fuseau`, sans exécution concurrente | `ResumesPeriodiques#quotidien`, `#hebdomadaire` |
| Élément déjà alerté | retiré si une alerte immédiate non annulée du même signal existe pour le compte, quel que soit son canal | `ResumesPeriodiques#retirerDejaAlertes` |
| Impacts relus | sous le rôle `argos_app` et le compte du destinataire : seuls les impacts `ouvert` et `confirmé` de ses espaces | `ImpactQueries#forSignals` |
| Profil inactif | élément retiré s'il est retenu par une règle masquée et par aucune règle appliquée de même canal et de même fréquence | `ResumesPeriodiques.ReglesDuResume#masquent` |
| Unicité | un résumé par compte, canal, fréquence et échéance : un rejeu de la tâche n'en crée pas un second | index `alerte_resume_uk`, `ResumesPeriodiques#creerAlerteResume` |
| Isolation | l'échec du résumé d'un destinataire n'empêche pas les suivants ; une erreur imprévue est relancée en fin de passage | `ResumesPeriodiques#composer` |

Le tri a lieu à la composition, pas à l'enregistrement de l'élément : un impact écarté ou un profil désactivé entre-temps retire l'élément sans laisser de trace dans le résumé. L'envoi suit ensuite les états de DF-ALR-2 ; un résumé au canal `DESKTOP` attend sa remise par le poste.

### DF-ALR-4 — Messages et éléments de résumé

- **Question** : quels objets le module enregistre-t-il, et quelles règles d'unicité les tiennent ?
- **Type** : UML classes (modèle conceptuel, pas un schéma de base)
- **Portée** : [EXISTANT] — tables `alerte` et `resume_element` (migrations `V8__alertes_et_resumes.sql`, `V12__radar_et_standards.sql`, `V20__etat_traitement_impacts.sql`), `argos-server/src/main/java/io/argos/alerting/CanalDiffusion.java`, `argos-server/src/main/java/io/argos/alerting/CanalEmail.java` ; `alerting/AlertesTest#cleDIdempotenceUniqueParSignalCompteEtCanal`
- **Exigences** : ALR-03, ALR-04, ALR-06

```mermaid
classDiagram
    class Message {
        nature
        canal : EMAIL ou DESKTOP
        etat
        tentatives
        contenu
    }
    class ElementDeResume {
        frequence : DAILY ou WEEKLY
        canal
        enregistreLe
    }
    class Compte
    class Signal
    class CanalDiffusion {
        <<interface>>
        code()
        diffuser(MessageAlerte)
    }
    class CanalEmail

    Message "0..*" --> "1" Compte : destinataire
    Message "0..*" --> "0..1" Signal : alerte immédiate
    ElementDeResume "0..*" --> "1" Compte : destinataire
    ElementDeResume "0..*" --> "1" Signal : élément cité
    ElementDeResume "0..*" --> "0..1" Message : résumé qui le reprend
    CanalDiffusion <|.. CanalEmail
    CanalDiffusion ..> Message : diffuse
```

| Nature du message | Champs propres | Unicité |
|---|---|---|
| `IMMEDIATE` | signal | un message par signal, compte et canal (`alerte_immediate_uk`) |
| `DAILY`, `WEEKLY` | fin de période | un message par compte, canal, nature et fin de période (`alerte_resume_uk`) |
| `RAPPEL`, `ANNONCE` | clé `cle_radar` | un message par compte, canal et clé (`alerte_radar_uk`) |

`Message` est la table `alerte` et `ElementDeResume` la table `resume_element` ; `Compte` et `Signal` appartiennent aux modules `workspace` et `signal`. La contrainte `alerte_nature_ck` impose à chaque nature ses champs et interdit ceux des autres. Un élément de résumé est unique par compte, signal, fréquence et canal, et reste en attente tant qu'aucun résumé ne le reprend. `CanalEmail` est la seule implémentation de `CanalDiffusion` : un message `DESKTOP` n'est pas poussé par le serveur, le poste le lit et confirme sa remise.

### DF-ALR-5 — Confirmation de remise par le poste

- **Question** : que répond le serveur à une confirmation de remise, et quand la refuse-t-il ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `argos-server/src/main/java/io/argos/api/AlertesResource.java` (`remettre`), `argos-server/src/main/java/io/argos/alerting/ConsultationAlertes.java` (`remettre`) ; `alerting/AlertesTest`, `alerting/AlertesImpactsTraitesTest`
- **Exigences** : ALR-06, ALR-07, ALR-15

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 150, "actorMargin": 60}}}%%
sequenceDiagram
    autonumber
    participant Poste as Client desktop
    participant Api as AlertesResource
    participant Cons as Consultation Alertes
    participant DB as PostgreSQL
    Poste->>Api: POST .../{id}/remise
    Api->>Cons: remettre
    Cons->>DB: lire l'alerte (RLS)
    alt inconnue ou d'autrui
        Cons-->>Api: INTROUVABLE
        Api-->>Poste: 404
    else canal e-mail
        Cons-->>Api: refus du canal
        Api-->>Poste: 409, alerte inchangée
    else alerte EN_ATTENTE
        Cons->>DB: UPDATE etat ENVOYEE
        Cons-->>Api: REMISE
        Api-->>Poste: 200, alerte ENVOYEE
    else autre état
        Cons->>DB: UPDATE sans effet
        Cons-->>Api: REMISE
        Api-->>Poste: 200, état courant
    end
```

| Cas | Réponse | Preuve |
|---|---|---|
| Alerte du poste `EN_ATTENTE` | 200, `ENVOYEE` et date d'envoi | `AlertesTest#alr15S1RemiseConfirmee` |
| Seconde confirmation | 200, alerte inchangée, date de la première | `AlertesTest#alr15S2RemiseConfirmeeUneSecondeFois` |
| Alerte `ANNULEE` | 200, alerte inchangée, sans date d'envoi | `AlertesImpactsTraitesTest#alr07S3RemiseConfirmeeApresLAnnulation` |
| Alerte du canal e-mail | 409, `CANAL_NON_DESKTOP`, alerte inchangée | `AlertesTest#alr15S3AlerteDuCanalEmail` |
| Alerte d'un autre compte | 404, refus journalisé, alerte inchangée | `AlertesTest#alr15S4AlerteDUnAutreCompte` |

La réponse 200 relit l'alerte après la mise à jour : le poste reçoit l'état courant, sans code de réponse propre à l'alerte annulée. Une alerte inconnue répond 404 comme celle d'un autre compte, mais aucun refus n'est journalisé.

## Critères d'acceptation

Scénarios ALR-01-S1 à ALR-06-S2 du changement `diffuser-alertes-et-digests` ; QS-10 (résilience sans IA) ; ALR-09-S1 à ALR-09-S3 du changement [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/specs/alertes-digests/spec.md) [EXIGENCE] ; ALR-11-S1 à ALR-12-S2 du changement [`limiter-alertes-aux-profils-actifs`](/openspec/changes/archive/2026-12-22-limiter-alertes-aux-profils-actifs/specs/alertes-digests/spec.md) [EXIGENCE] ; ALR-05-S2, ALR-05-S3, ALR-06-S2 à ALR-06-S4, ALR-07-S3, ALR-07-S4, ALR-09-S4, ALR-09-S5 et ALR-13-S1 à ALR-15-S4 du changement [`borner-envoi-et-liens-des-alertes`](/openspec/changes/archive/2026-12-27-borner-envoi-et-liens-des-alertes/specs/alertes-digests/spec.md) [EXIGENCE].

## Interprétations introduites par un changement

Interprétations du changement `diffuser-alertes-et-digests` : la spec de référence ne les énonce pas, et le code les applique [EXISTANT — `RegleAlerte`, `Gravite`, `ResumesPeriodiques`, `MoteurAlertes`, `EnvoiAlertes`, `CanalEmail`, `LiensIhm`, `application.properties`] ; aucune validation du porteur n'est consignée [QUESTION] :

- gravité minimale portée par un critère d'abonnement `SEVERITY` ; une gravité absente ou non graduée (vecteur CVSS brut) n'atteint aucun seuil ;
- critères `PROJECT`, `PACKAGE`, `SOURCE`, `TECHNOLOGY` cumulatifs entre types et alternatifs dans un type ; les critères `VENDOR`, `THEME` et `DOMAIN` ne concernent aucun impact de sécurité ; les seuls éléments diffusés sont les impacts de sécurité ;
- un élément non alerté par une règle immédiate entre dans le résumé quotidien du canal de la règle ;
- un élément alerté sur un canal n'est repris dans aucun résumé du même utilisateur ;
- aucun résumé envoyé quand il est vide (ALR-04-S2) ;
- canaux `EMAIL` et `DESKTOP` seulement ; tout autre canal d'abonnement (`IN_APP`, par exemple) ne déclenche aucune diffusion ;
- le résumé IA porte sur le seul signal ; il est produit par la passerelle IA (`ResumeIaPasserelle`, capacité [`passerelle-ia`](passerelle-ia.md)) et vaut `INDISPONIBLE` si Ollama est injoignable ;
- le lien vers l'élément vise `<ARGOS_PUBLIC_URL>/#/signaux/<id>`, la vue du signal de l'IHM (`SignalView`), affichée après connexion (ALR-09) ;
- une adresse e-mail absente est un échec définitif ;
- chaque envoi dure au plus 10 s (`quarkus.mailer.timeout`, variable `ARGOS_SMTP_TIMEOUT`) ; toute erreur, y compris un contenu illisible ou un relais qui ne répond pas, compte comme une tentative ; aucun verrou n'est tenu pendant l'envoi ;
- STARTTLS exigé par défaut (`ARGOS_SMTP_STARTTLS=REQUIRED`) : les identifiants SMTP ne circulent jamais en clair ; un avertissement est journalisé au démarrage en exploitation si `ARGOS_PUBLIC_URL` n'est pas défini ;
- l'évaluation des règles est un observateur asynchrone de la publication des impacts (ARCH-0053, `MoteurAlertes#surImpacts`) : la corrélation n'attend ni le résumé IA, borné à 10 s (`argos.alerting.resume-ia.delai-max`), ni les envois d'e-mail ; les alertes créées restent en attente et la tâche planifiée d'envoi les diffuse ;
- « l'actualité » du scénario ALR-04-S1 désigne les éléments de veille ayant un impact de sécurité ; les actualités de la veille web (`veille-rss-web`) n'entrent dans aucun résumé (Q-5).

## Écarts constatés

- Le délai entre deux tentatives est plafonné à 30 minutes (`argos.alerting.envoi.delai-max`), valeur que cinq tentatives n'atteignent jamais (8 minutes au plus) : simple réglage, sans exigence [DÉCISION] du porteur, 2026-12-24 (Q-8).
- Le code de `argos-server` implémente les règles de cette fiche : module `io.argos.alerting` (`MoteurAlertes`, `RegleAlerte`, `ResumesPeriodiques`, `EnvoiAlertes`, `CanalEmail`, `ConsultationAlertes`), `io.argos.api.AlertesResource`, événement `io.argos.impact.ImpactsRecorded`, migration `V8__alertes_et_resumes.sql`.
- L'IHM présente les alertes (`AlertesView`, `/#/alertes` et `/#/alertes/{id}`) et les vues visées par les liens des messages : signal (`SignalView`, `/#/signaux/{id}` : provenance, gravité, résumé de la source, paquets, historique, impacts dans les espaces de l'utilisateur), radar d'un espace (`RadarView`) et opportunité du profil artiste (page « Profils » : `ProfilView`, sections `profil/BlocArtiste.vue`). Les gabarits sont centralisés dans `io.argos.alerting.LiensIhm`, utilisé par `MoteurAlertes`, `RappelsRadar`, `RappelsOpportunites` et `RappelsReglementaires` ; `argos-ui/tests/liens-alertes.test.mjs` lit ces gabarits dans le source Java et échoue si l'un d'eux n'a pas de route dans `argos-ui/src/router.ts` (ALR-09-S3).
- Un lien sans le préfixe `/#/` (forme `<ARGOS_PUBLIC_URL>/signaux/<id>`) ne mène à aucune vue de l'IHM : les messages déjà remis sous cette forme gardent un lien mort (rupture visible d'ALR-09).
- ALR-07 (`automatiser-chaine-veille`, volet C, 2026-11-19) : `MoteurAlertes` et `ResumesPeriodiques` ne relisent que les impacts `ouvert` et `confirmé` (`ImpactQueries#forSignals`). Une alerte immédiate encore en attente (e-mail en nouvelle tentative, alerte du poste pas encore remise) dont tous les impacts visibles du destinataire ont été écartés ou résolus passe `ANNULEE` (`AlertesSansObjet`, sur l'événement `ImpactsTraites`, et contrôle à la réservation dans `EnvoiAlertes`) ; elle n'est plus envoyée ni remise et reste consultable. Si l'impact repasse ouvert, la même ligne d'alerte est remise en attente (clé d'idempotence ALR-03 inchangée). L'état d'alerte `ANNULEE` est porté par la contrainte `alerte_etat_check` (migration V20) [EXISTANT — `V20__etat_traitement_impacts.sql`, `AlertesSansObjet`, `alerting/AlertesImpactsTraitesTest`] ; la spec ALR-07 [EXIGENCE] exige qu'aucune alerte immédiate ne parte et qu'aucun résumé ne cite un impact écarté ou résolu ; ses scénarios ALR-07-S3 et ALR-07-S4 nomment l'état `ANNULEE`.
- Une corrélation ne publie au moteur d'alertes que les impacts nouveaux, rouverts, dont le niveau change ou portés par une nouvelle version de l'avis : une recorrélation sans changement ne produit aucune alerte (un import planifié dont le document est inchangé ne remplace pas l'inventaire et ne lance aucune recorrélation, INV-14-S1), et la réactivation d'un abonnement ne rejoue pas les signaux corrélés pendant sa suspension (ABO-07-S2, J7). La sélection des impacts publiés est un fait observé [EXISTANT — `CorrelationDeterministe#aPublier`] ; l'absence de rejeu à la réactivation est [EXIGENCE] — ABO-07-S2 ; `chain/SubscriptionTest#abo07S1EtS2SuspensionPuisReactivationSansRejeu`, parcours `e2e/tests/chaine-automatisee.spec.ts` (PI-4 de `automatiser-chaine-veille`, intégration du 2026-11-19).

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-1 | Quel serveur d'envoi d'e-mails : relais du Synology ou service externe ? | répondue le 2026-11-16 : relais SMTP du Synology (DSM), configuré par variables d'environnement ; aucun service externe payant [DÉCISION] | porteur du projet |
| Q-2 | Faut-il un canal de messagerie d'équipe (Teams, Slack, Matrix) ? | répondue le 2026-11-16 : non : aucun canal de messagerie d'équipe pour l'instant [DÉCISION] | porteur du projet |
| Q-3 | À quelle heure et quel jour partent les résumés ? | répondue le 2026-11-16 : résumé quotidien à 08:00 et hebdomadaire le lundi à 08:00 (Europe/Paris), paramétrables [DÉCISION] | Product Owner |
| Q-4 | La cible « alerte en moins d'une heure » est-elle validée ? | non : cible qualité | Product Owner |
| Q-5 | Les résumés doivent-ils reprendre les actualités de la veille web (ALR-04-S1 « résumé hebdomadaire de l'actualité ») ? | ouverte [QUESTION] : aujourd'hui seuls les éléments ayant un impact de sécurité sont diffusés [EXISTANT — `ResumesPeriodiques`, `alerting/ResumesPeriodiquesTest`] | Product Owner |
| Q-6 | Le plafond au-delà duquel le résumé IA d'une alerte est omis (ALR-05-S1) est-il mensuel ou journalier (instance et espace, IAG-03 de `passerelle-ia`) ? | répondue le 2026-12-08 : journalier (instance et espace), comme IAG-03 de `passerelle-ia` ; le scénario ALR-05-S1 de la spec de référence le dit, le code l'applique (`io.argos.aigateway.QuotasIa`, état `PLAFOND_ATTEINT` de `ResumeIa`) [DÉCISION] | porteur du projet |
| Q-7 | Les délais entre deux tentatives d'envoi (1, 2, 4 puis 8 minutes) sont-ils des exigences ? (Q-1 de `borner-envoi-et-liens-des-alertes`) | répondue le 2026-12-24 : oui, à leur valeur (ALR-14) [DÉCISION] | porteur du projet |
| Q-8 | Le plafond de 30 minutes du délai (`argos.alerting.envoi.delai-max`) est-il à exiger ? (Q-2 du même changement) | répondue le 2026-12-24 : non, simple réglage [DÉCISION] | porteur du projet |
| Q-9 | La limite de cinq tentatives vaut-elle pour tout e-mail ? (Q-3 du même changement) | répondue le 2026-12-24 : oui, alerte, résumé, rappel et annonce (ALR-13) [DÉCISION] | porteur du projet |
| Q-10 | Quelles sources pour ALR-02 et ALR-03 ? (Q-4 du même changement) | répondue le 2026-12-25 : la décision du porteur de ce jour, qui confirme les deux exigences [DÉCISION] | porteur du projet |

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| ALR-01 | ALR-01-S1, ALR-01-S2 | DC-1 | 2.2 | `alerting/AlertesTest` (`alr01S1EtAlr06S1…`, `alr01S2…`), `alerting/RegleAlerteTest` |
| ALR-02 | ALR-02-S1 | DC-1 | 2.2 | `alerting/AlertesTest#alr02S1CorrespondanceAVerifierSansAlerteEtVisibleDansLeFil` |
| ALR-03 | ALR-03-S1 | DC-1 | 2.1, 2.3 | `alerting/AlertesTest#alr03S1SignalTouchantTroisProjetsUneSeuleAlerte`, `alerting/AlertesTest#cleDIdempotenceUniqueParSignalCompteEtCanal` |
| ALR-04 | ALR-04-S1, ALR-04-S2 | DC-1 | 3.1 | `alerting/AlertesTest#alr04S1ResumeHebdomadaireAvecSources`, `alerting/AlertesTest#alr04S2RienDeNouveauAucunResume`, `alerting/ResumesPeriodiquesTest#horairesDesResumesConformesALaDecisionQ3` (signaux de sécurité ; Q-5) |
| ALR-05 | ALR-05-S1 à ALR-05-S3 | DC-1 | 2.4 | `alerting/AlertesTest#alr05S1PlafondIaAtteintAlerteEnvoyeeSansResume`, `alerting/AlertesTest#alr05S2ResumeIaIndisponibleOuTropLent`, `alerting/AlertesTest#alr05S3ResumeIaRefuse`, `alerting/AlertesTest#qs10IaIndisponibleRefuseeOuTropLenteNeRetientPasLAlerte` |
| ALR-06 | ALR-06-S1 à ALR-06-S4 | DC-1 ; DF-ALR-5 | 1.1, 3.2, 3.3 | `alerting/AlertesTest#alr01S1EtAlr06S1FailleCritiqueSurUnProjetSuiviEnvoyeeParEmail`, `alerting/EchecSmtpTest`, `alerting/RelaisMuetTest`, `alerting/AlertesTest#alr06S3AlerteMiseADispositionDuPoste`, `alerting/AlertesTest#alr06S4AlerteDUnAutreCompte`, `alerting/AlertesTest#contratOpenApiDesAlertes`, `alerting/AlertesTest#rlsUnCompteNeVoitQueSesAlertes`, `alerting/AlertesTest#cloisonnementLesProjetsCitesSontCeuxDesEspacesDuDestinataire` |
| ALR-07 | ALR-07-S1 à ALR-07-S4 | `automatiser-chaine-veille` : D5, DC-5 ; DF-ALR-2, DF-ALR-5 | 3.4 (de ce changement) | `alerting/AlertesImpactsTraitesTest` (méthodes `alr07S1…` à `alr07S4…`) |
| ALR-08 | ALR-08-S1 à ALR-08-S4 | `durcir-autorisations-et-debits` D2 | 2.1, 2.2 | `alerting/AdresseVerifieeTest` (adresse non vérifiée, vérifiée, modifiée, migration puis reconnexion) ; le nom de la méthode d'ALR-08-S4, `alr08S4CompteExistantAvantLaMigration`, diffère de l'intitulé du scénario et n'est pas renommé [DÉCISION — porteur du projet, 2026-12-08] |
| ALR-09 | ALR-09-S1 à ALR-09-S6 | `alimenter-inventaire-et-completer-ihm` D5 | 4.1 à 4.3 | `alerting/LiensIhmTest` (`alr09S1LienDUnSignal`, `alr09S2LiensDuRadarEtDesOpportunites`, `reg14S1LienDUneFicheReglementaire` pour ALR-09-S4, `alr09S5AdressePubliqueTermineeParUneBarreOblique`), `alerting/RappelsOpportunitesTest` (`alr09S2RappelSansAdresseOfficielleVersLIhm`, `alr09S6RappelVersLAdresseOfficielle`), `alerting/AlertesTest`, `argos-ui/tests/liens-alertes.test.mjs` (ALR-09-S3), `argos-ui/tests/vues/signal.spec.ts` |
| ALR-10 | ALR-10-S1 à ALR-10-S3 | `2026-11-27-accelerer-requetes-chaudes` D4, D5, DC-2 | 3.1 | `chain/RequetesConstantesTest#alr09S1EvaluationEnNombreFixeDeRequetes` (S1 ; le nom de la méthode porte le préfixe `alr09`, sa Javadoc cite ALR-10-S1 : écart de nommage consigné) ; S2 : passage de `envoi.traiterEnAttente` dans l'outil `publier` d'`alerting/AlertesTest` et d'`alerting/AlertesImpactsTraitesTest` (aucune méthode ne porte S2 dans son nom) ; S3 : `alerting/AlertesTest#cloisonnementLesProjetsCitesSontCeuxDesEspacesDuDestinataire` |
| ALR-11 | ALR-11-S1 à ALR-11-S5 | `limiter-alertes-aux-profils-actifs` D1, D2 ; DF-ALR-1 | 1.1, 1.2 | `alerting/AlertesProfilsActifsTest` (méthodes `alr11S1…` à `alr11S5…`) |
| ALR-12 | ALR-12-S1, ALR-12-S2 | `limiter-alertes-aux-profils-actifs` D3 | 1.1, 1.2 | `alerting/AlertesProfilsActifsTest` (méthodes `alr12S1…`, `alr12S2…`) |
| ALR-13 | ALR-13-S1 à ALR-13-S3 | `borner-envoi-et-liens-des-alertes` D1 ; DF-ALR-2 | 2.1 | `alerting/TentativesEnvoiTest` (méthodes `alr13S1…` à `alr13S3…`, `alr13LaLimiteVautPourChaqueNatureDeMessage`) |
| ALR-14 | ALR-14-S1 à ALR-14-S3 | `borner-envoi-et-liens-des-alertes` D2 ; DF-ALR-2 | 2.2 | `alerting/TentativesEnvoiTest` (méthodes `alr14S1…` à `alr14S3…`) |
| ALR-15 | ALR-15-S1 à ALR-15-S4 | `borner-envoi-et-liens-des-alertes` D4 ; DF-ALR-5 | 3.1, 3.2 | `alerting/AlertesTest` (méthodes `alr15S1…` à `alr15S4…`) |

Tests : `argos-server/src/test/java/io/argos/alerting/`. Matrice détaillée : [`tasks.md`](/openspec/changes/archive/2026-11-16-diffuser-alertes-et-digests/tasks.md#matrice-de-traçabilité).
