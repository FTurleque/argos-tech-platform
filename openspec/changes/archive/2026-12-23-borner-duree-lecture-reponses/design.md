# Conception : borner la durée de lecture des réponses externes

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — évolution du noyau commun et de ses appelants, sans nouveau composant.

## Contexte technique

`LectureBornee` offre `octets(flux, tailleMax, echeance)`, dont une minuterie ferme le flux à l'échéance, ce qui lève `LectureTropLongue`. Les formes `octets(flux, tailleMax)`, `lignes` et `copier` n'ont pas d'échéance [EXISTANT — `LectureBornee.java`]. Motivation et liste des appelants : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| EXP-30 | D1 à D4 | DC-1 |

## Objectifs et non-objectifs

**Objectifs :**
- Aucun fil bloqué sans fin sur la lecture d'une réponse réseau.
- Une seule minuterie et un seul point de lecture, ceux qui existent.

**Non-objectifs :**
- Un réglage propre à la lecture, ou une durée totale pour les téléchargements de fichiers.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Noyau commun (`commun.http.LectureBornee`) | échéance totale (mémoire), échéance d'inactivité (flux, fichier) | connaître les sources ni leurs réglages | modifié |
| `source-ingestion`, `release-radar`, `scm-connector`, `vulnintel` | passer leur délai et classer le dépassement comme un délai | définir une minuterie | modifiés |

## Modèle de domaine et invariants

- **INV-1** : tout corps reçu du réseau par un client du serveur est lu sous une échéance.
- **INV-2** : le temps passé dans le consommateur d'une ligne ou dans l'écriture sur disque ne compte pas dans l'inactivité.
- **INV-3** : une échéance ne masque pas un dépassement de taille : `ReponseTropVolumineuse` reste levée quand elle survient la première.

## Traitements et interactions

DC-1 — *Comment une lecture sans octet reçu se termine-t-elle ?* Diagramme de séquence UML, cible (EXP-30-S1, S4, S6).

```mermaid
sequenceDiagram
    participant Tache as Tâche planifiée
    participant Client as Client de la source
    participant Lecture as LectureBornee
    participant Source as Source externe
    Tache->>Client: collecte
    Client->>Source: GET
    Source-->>Client: 200 et en-têtes
    Client->>Lecture: lire(flux, taille maximale, délai)
    alt corps reçu à temps
        Source-->>Lecture: octets
        Lecture-->>Client: corps
        Client-->>Tache: données
    else délai atteint
        Lecture->>Lecture: la minuterie ferme le flux
        Lecture-->>Client: LectureTropLongue
        Client-->>Tache: délai dépassé (transitoire)
    end
```

La minuterie vit sur son propre fil : elle ferme le flux, ce qui débloque la lecture du fil appelant.

## États et transitions

Non applicable — aucun cycle de vie modifié.

## Contrats d'interface

Non applicable — aucun contrat public.

## Persistance et intégrité

Non applicable — aucun schéma. Un fichier partiel est supprimé par l'appelant, comme aujourd'hui après une erreur réseau [EXISTANT — `LectureOsv.telecharger`, bloc `finally`].

## Transactions, concurrence et idempotence

Le fil de la minuterie et le fil lecteur partagent l'état « lecture en attente depuis » et « échéance dépassée » : lecture et écriture atomiques. Chaque garde est annulée à la fin de la lecture, réussie ou non.

## Sécurité et isolation

Une source compromise ou un mandataire défaillant ne retient pas un fil au-delà du délai pour un corps gardé en mémoire, ni par son silence pour un flux ou un fichier. Un flux ou un fichier distillé juste sous le délai n'est borné que par sa taille maximale (compromis de D2). Aucun message d'erreur ne contient d'adresse complète ni de jeton.

## Gestion des erreurs et reprise

| Appelant | Dépassement classé |
|---|---|
| `AppelBorne` | `Defaillance.DELAI`, avant la branche `IOException` |
| `HttpSourceClient` | `SourceException` transitoire, « délai dépassé pour … » |
| `ArchivesJorf` | `SourceException` transitoire (branche existante, message de délai) |
| `ClientEndoflife`, `ForgeHttp`, `EnrichmentHttp` | erreur de source existante, message de délai |

Les reprises restent celles de chaque source.

## Observabilité

Aucune métrique ni journal nouveau : le contrôle de santé de la tâche et les journaux d'erreur existants rendent l'échec visible (EXP-15, EXP-25).

## Performance et stratégie de mesure

Aucune cible. Une garde par lecture en mémoire ; pour un flux, l'inactivité se contrôle sans programmer une tâche par tampon lu (D2). La durée de lecture d'une archive JORF réelle est relevée (tâche 3.3, Q-1).

## Compatibilité, migration et retour arrière

Aucune migration ni réglage. Un appel peut durer au plus deux fois le délai (en-têtes, puis corps). Retour arrière : revert du commit.

## Décisions, alternatives et compromis

### D1 — Durée totale pour un corps en mémoire

- **Statut** : [DÉCISION — porteur du projet, 2026-12-22]
- **Choix** : le délai configuré de la source borne la lecture à partir des en-têtes.
- **Justification** : couvre aussi un serveur qui distille son corps ; aucune valeur inventée.
- **Alternatives écartées** : réglage dédié par source — plus de configuration à tenir.
- **Compromis** : une grosse réponse sur une connexion lente peut être refusée (Q-1).
- **ADR** : non, application d'ARCH-0053.

### D2 — Inactivité pour les fichiers et les flux

- **Statut** : règle : [DÉCISION — porteur du projet, 2026-12-22] ; mécanisme : [PROPOSITION]
- **Choix** : `lignes` et `copier` reçoivent le délai. Le flux interne note le début de chaque lecture bloquante et l'efface à son retour ; la minuterie existante vérifie périodiquement cette attente et ferme le flux si elle atteint le délai.
- **Justification** : un export OSV peut dépasser 30 s en avançant ; seule l'attente de la source compte (INV-2).
- **Alternatives écartées** : durée totale — coupe un téléchargement sain ; une tâche programmée par lecture — coût par tampon.
- **Compromis** : un serveur qui distille un fichier n'est borné que par la taille maximale.
- **ADR** : non.

### D3 — Forme sans échéance réservée à la lecture locale

- **Statut** : [PROPOSITION]
- **Choix** : un test d'architecture, à côté de `ClientsHttpCommunsTest`, n'admet que `LectureOsv` (entrée d'une archive locale) comme appelant de `octets(flux, tailleMax)` hors de `LectureBornee`. Les formes sans délai de `lignes` et `copier` sont retirées.
- **Justification** : la lacune ne se reproduit pas à la prochaine source.
- **Alternatives écartées** : une règle écrite dans arc42 seulement — non contrôlée.
- **Compromis** : une nouvelle lecture locale s'ajoute à la liste admise ; une lecture directe du flux (`readAllBytes`) échappe au contrôle et relève de la revue.
- **ADR** : non.

### D4 — Dépassement classé comme un délai

- **Statut** : [PROPOSITION]
- **Choix** : `LectureTropLongue` est interceptée avant `IOException`.
- **Justification** : l'exploitant lit la vraie cause ; la reprise transitoire est conservée.
- **Alternatives écartées** : « source injoignable » — trompeur, la source a répondu.
- **Compromis** : chez `ArchivesJorf`, `ClientEndoflife`, `ForgeHttp` et `EnrichmentHttp`, un délai atteint à la connexion ou avant les en-têtes porte le même message « délai dépassé » que la lecture du corps, comme chez `HttpSourceClient`.
- **ADR** : non.

## Risques

- Archive JORF légitime refusée à 60 s → mesure avant livraison (tâche 3.3), réglage `argos.reglementaire.jorf.delai` existant.
- Tests sensibles à la charge du poste → échéances courtes côté serveur simulé, bornes larges côté assertion, comme `LectureBorneeTest`.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| EXP-30-S1, S2 | unitaire, intégration HTTP locale | `LectureBorneeTest`, `AppelBorneTest`, `HttpSourceClientTest`, `ArchivesJorfTest`, `ClientEndoflifeTest`, `EnrichmentHttpTest`, `ForgeHttpTest` | prouvé |
| EXP-30-S3, S4, S5 | unitaire | `LectureBorneeTest`, `HttpSourceClientTest`, `OsvAdvisoryFeedTest` | prouvé |
| EXP-30-S6 | intégration | `SynchronisationPlanifieeTest` | prouvé |
| INV-1 | architecture | `LectureSousEcheanceTest` et ses classes d'exemple fautives | prouvé |

## Documentation durable impactée

- `/docs/specifications/exploitation-plateforme.md` ; arc42 §8.3 « Appels sortants ».

## Questions ouvertes

Q-1 de proposal.md, sans effet sur l'approche.
