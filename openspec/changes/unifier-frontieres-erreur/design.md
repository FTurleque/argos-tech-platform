# Conception : Classer les pannes aux frontières écrites à la main et journaliser chaque pile une seule fois hors du planificateur

**Niveau de conception** : allégée — la règle (arc42 §8.5) et ses méthodes (`observabilite.ErreursImprevues`) existent ; ce changement les applique à cinq points identifiés et garde une cause perdue.

## Contexte technique

- [EXISTANT] `ErreursImprevues.isolerHorsTransaction` et `isolerAvecRepli` journalisent la panne prévue et l'erreur imprévue avec leur cause, remettent l'erreur au repli et ne retiennent que l'erreur imprévue (`argos-server/src/main/java/io/argos/observabilite/ErreursImprevues.java:51-76`) ; `journaliser` n'écrit la pile que si `dejaJournalisee` est faux (`:159-165`) ; `relancer` attache les erreurs suivantes en erreurs supprimées et marque la première journalisée (`:133-141`).
- [EXISTANT] Frontières manuelles sans capture de la panne : `CollecteReglementaire.collecterJourIsole` (`regintel/CollecteReglementaire.java:209-217`), `CollecteWeb.collecterOuReporter` (`signal/web/CollecteWeb.java:146-156`, avec une capture préalable d'`AnalysesOccupees`), `CollecteOpportunites.collecterOuMarquer` (`signal/opportunite/CollecteOpportunites.java:136-144`).
- [EXISTANT] `LancementSynchronisation.poursuivre` journalise avec la pile une erreur déjà journalisée et marquée par `SourceSynchronizer` (`ingestion/LancementSynchronisation.java:44-51`, `ingestion/SourceSynchronizer.java:131-136`).
- [EXISTANT] `PublicationAsynchrone.publier` déballe la `CompletionException` puis journalise la cause avec sa pile, sans consulter `dejaJournalisee` (`execution/PublicationAsynchrone.java:34-44`) ; l'impression d'une pile reprend ses erreurs supprimées, déjà journalisées une à une par la frontière de l'observateur.
- [EXISTANT] `ManifesteInvalideException` n'a pas de constructeur avec cause (`catalog/profil/ManifesteInvalideException.java:12-15`).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| EXP-24-S4 (inchangé, rétabli pour trois boucles) | D1 | DC-1 |
| EXP-28-S1 | D2 | — |
| EXP-28-S2, EXP-28-S3 | D3 | — |
| arc42 §8.5 « pile et causes » (sans exigence fonctionnelle) | D4 | — |

## Objectifs et non-objectifs

**Objectifs :**
- Une seule écriture de la règle de classement : les trois boucles passent par `isoler…`.
- Une pile par erreur sur les chemins sans appelant.

**Non-objectifs :**
- Réécrire les boucles manuelles qui classent déjà bien (proposal.md, « Exclu ») : refactoring séparé.
- Changer l'état écrit pour une unité en échec (motif, report), ni les métriques.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| regulatory-intelligence (`regintel`) | Jour collecté isolé par `isoler…` | Relancer une panne d'accès aux données | modifié |
| signal (`signal.web`, `signal.opportunite`) | Source isolée par `isoler…` ; repli inchangé (`EN_ERREUR`, report) | Retenir une panne d'accès aux données | modifié |
| source-ingestion | `LancementSynchronisation` journalise par `ErreursImprevues.journaliser` | Réécrire une pile marquée | modifié |
| `execution` | `PublicationAsynchrone` journalise une fois la cause, erreurs supprimées comprises | Dépendre d'un module métier | modifié |
| observabilité | `journaliser` accepte tout `Throwable` (cause d'une étape asynchrone) et ne réimprime pas une erreur supprimée déjà journalisée ; `isolerHorsTransactionAvecRepli` calcule le résultat en échec par un repli | — | modifié |
| regulatory-intelligence (`PreparationFiches`), release-radar (`CyclesDeVie`) | Texte et produit isolés par `isolerAvecRepli` : leur unité valide sa propre transaction | Retenir une panne de transaction | modifié |
| catalogue des profils (`catalog`) | Garder l'`IOException` en cause | — | modifié |

## Modèle de domaine et invariants

- INV-1 : dans une boucle de tâche planifiée, une panne d'accès aux données n'est jamais retenue ni relancée.
- INV-2 : une erreur porte au plus un événement de journal avec sa pile ; une erreur supprimée journalisée par sa frontière n'est pas réimprimée avec l'erreur qui la porte.

## Traitements et interactions

DC-1 — Question : comment une unité d'une boucle planifiée classe-t-elle son erreur ? Type : organigramme. Portée : cible (règle existante appliquée aux trois boucles citées). Exigences : EXP-24-S1, EXP-24-S4, EXP-24-S5.

```mermaid
flowchart TD
    A["Unité : jour, source web ou source du profil"] --> B{"Erreur ?"}
    B -- "non" --> OK["Résultat de l'unité"]
    B -- "panne d'accès aux données" --> P["Journalisée avec sa cause<br/>repli : unité en échec"]
    B -- "erreur imprévue" --> I["Journalisée avec sa pile<br/>repli : unité en échec<br/>erreur retenue"]
    P --> S["Unités suivantes traitées"]
    I --> S
    OK --> S
    S --> F{"Erreur retenue ?"}
    F -- "non" --> FIN["Exécution sans échec"]
    F -- "oui" --> ECHEC["Première relancée au planificateur<br/>exécution en échec visible"]
```

Explication : le repli de chaque boucle reste celui d'aujourd'hui (jour consigné en échec, source web `EN_ERREUR` et reportée, source du profil `EN_ERREUR`) ; seule la retenue distingue la panne de l'erreur imprévue.

## États et transitions

Non applicable — les états d'une source ou d'un jour ne changent pas.

## Contrats d'interface

Non applicable — aucun contrat exposé.

## Persistance et intégrité

Non applicable — aucune donnée nouvelle.

## Transactions, concurrence et idempotence

- Le choix de la méthode suit arc42 §8.5 : `isolerAvecRepli` si l'unité ouvre ou valide elle-même une transaction (la panne de transaction est alors prévue), `isolerHorsTransaction` sinon. Les trois boucles citées n'ouvrent ni ne valident de transaction (appels à des méthodes `@Transactional` d'autres beans, sans `QuarkusTransaction`) : elles passent par `isolerHorsTransactionAvecRepli`, variante dont le repli écrit l'échec de l'unité. `PreparationFiches.preparerPourEspace` et `CyclesDeVie.synchroniser` valident leur propre transaction (`QuarkusTransaction.requiringNew`) et ne capturaient que `ErreurBase` : elles passent par `isolerAvecRepli` (conclusion de la tâche 1.1). Le choix est consigné dans la javadoc de chaque frontière.
- `CollecteWeb` : `AnalysesOccupees` reste capturée à l'intérieur de l'action isolée (source remise, ni échec ni retenue).

## Sécurité et isolation

Non applicable — aucune donnée, aucun droit modifiés ; le motif générique « ERREUR_INTERNE » reste sans message interne (EXP-24).

## Gestion des erreurs et reprise

Voir DC-1. Le repli de `CollecteReglementaire` (`consignerJourInterrompu`) garde sa capture d'une panne de l'écriture de l'échec, qui arrête l'exécution à ce jour.

## Observabilité

- D2, D3 : l'événement d'échec sans pile porte le contexte et le type de l'erreur, comme EXP-25-S1.
- Métriques inchangées : `argos_traitements_fond_echecs_total{traitement}`, `argos_evenements_asynchrones_echecs_total{evenement}`.

## Performance et stratégie de mesure

Non applicable — aucun effet de performance attendu.

## Compatibilité, migration et retour arrière

Aucune migration ; retour arrière par reversion du code.

## Décisions, alternatives et compromis

### D1 — Les trois boucles passent par `ErreursImprevues.isoler…`

- **Statut** : [PROPOSITION]
- **Choix** : remplacer chaque `catch (RuntimeException)` manuel par la méthode de frontière, avec le repli actuel en fonction de repli ; `isolerHorsTransactionAvecRepli` porte le repli calculé hors transaction, `isolerHorsTransaction` à résultat fixe lui délègue.
- **Justification** : action d'AUD-QUA-33 ; une seule écriture du classement (arc42 §8.5, « Méthodes de frontière »).
- **Alternatives écartées** : ajouter une capture `ErreurBase` avant chaque `RuntimeException` — corrige le classement mais garde la duplication relevée.
- **Compromis** : le repli reçoit aussi la panne ; il doit rester valable pour les deux cas (c'est déjà le cas : même état écrit).
- **ADR** : non : décision locale.

### D2 — `LancementSynchronisation` journalise par `ErreursImprevues.journaliser`

- **Statut** : [PROPOSITION]
- **Choix** : `ErreursImprevues.journaliser(LOG, imprevue, …)` : sans pile quand `SourceSynchronizer` l'a déjà écrite.
- **Justification** : action d'AUD-QUA-34 ; EXP-28-S1.
- **Alternatives écartées** : supprimer la journalisation de `SourceSynchronizer` — elle sert aussi au chemin planifié.
- **Compromis** : aucun.
- **ADR** : non : décision locale.

### D3 — `PublicationAsynchrone` consulte la marque de journalisation, erreurs supprimées comprises

- **Statut** : [PROPOSITION]
- **Choix** : après déballage de la `CompletionException` (cause pour un seul observateur ; erreurs supprimées quand plusieurs observateurs échouent, forme rendue par ArC), journaliser chaque erreur d'observateur par `ErreursImprevues.journaliser`, dont le paramètre devient un `Throwable` ; une erreur marquée est écrite sans pile ; une erreur non marquée est écrite avec sa pile, et chacune de ses erreurs supprimées déjà marquée n'est pas réimprimée (copie de l'erreur sans ces supprimées, dont les types sont cités dans le message).
- **Justification** : action d'AUD-QUA-34 (« tester aussi les exceptions supprimées de la CompletionException ») ; EXP-28-S2, S3.
- **Alternatives écartées** : retirer la journalisation de `PublicationAsynchrone` — l'observateur sans frontière (EXP-28-S3) ne serait plus journalisé.
- **Compromis** : la journalisation d'une cause non marquée portant des supprimées marquées demande une écriture dédiée : une copie de l'erreur (type `ErreursImprevues$PileSansSupprimeesJournalisees`, le type d'origine figurant dans son message) avec sa pile, sa cause et ses seules supprimées non journalisées ; les supprimées de ses causes ne sont pas filtrées. Aucun chemin connu ne produit aujourd'hui cette forme (`relancer` marque l'erreur relancée) ; cas couvert par `observabilite/ErreursImprevuesTest#erreurSupprimeeDejaJournaliseeNonReimprimee`. Les erreurs de plusieurs observateurs d'un même événement sont couvertes par `execution/PublicationAsynchroneTest`.
- **ADR** : non : décision locale.

### D4 — L'`IOException` devient la cause de `ManifesteInvalideException`

- **Statut** : [PROPOSITION]
- **Choix** : constructeur `ManifesteInvalideException(String, List<String>, Throwable)` ; `CatalogueProfils` le passe à la lecture.
- **Justification** : action d'AUD-QUA-34 ; règle « pile et causes » d'arc42 §8.5.
- **Alternatives écartées** : aucune sérieuse.
- **Compromis** : aucun.
- **ADR** : non : décision locale.

## Risques

- Une boucle dont le repli suppose une erreur imprévue (motif « ERREUR_INTERNE ») l'écrit aussi pour une panne → conforme à EXP-24-S5 (« comme après une panne d'accès aux données ») ; vérifié par les tests de panne.

## Écarts code / tests / specs / documentation

- AUD-QUA-33 : code contre EXP-24-S4 ; corrigé par D1.
- Inventaire des frontières d'arc42 §8.5 : `PublicationAsynchrone` et `LancementSynchronisation` y figurent par la règle 3 ; aucune ligne nouvelle, la colonne « Test » reçoit les tests EXP-28.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| EXP-24-S4, collecte réglementaire | intégration | `chain/VeilleReglementaireTest#exp24S4JourEnPanneConsigneEnEchecSansErreurRelancee` : panne d'accès aux données sur l'enregistrement d'un texte ; jour consigné en échec, exécution sans échec, jour repris à l'exécution suivante. Le repli inchangé arrête l'exécution à un jour en échec non abandonné, comme tout échec de jour : « unité suivante traitée » se vérifie à l'exécution suivante | écrit, échouait avant D1 |
| EXP-24-S4, préparation des fiches | intégration | `chain/VeilleReglementaireTest#exp24S4TexteEnPanneDeTransactionSansErreurRelancee` | écrit, échouait avant D1 |
| EXP-24-S4, cycles de vie | intégration | `releaseradar/CalendrierCyclesDeVieTest#panneDeTransactionPasseLeProduitEnErreurSansEtreRelancee` | écrit, échouait avant D1 |
| EXP-24-S4, veille web | intégration | `signal/web/CollecteWebTest#exp24S4SourceEnPanneReporteeSansErreurRetenue` : panne à la prise du verrou de la première source ; seconde collectée ; bilan sans erreur retenue | écrit, échouait avant D1 |
| EXP-24-S4, profil artiste | intégration | `chain/ProfilArtisteTest#exp24S4SourceEnPanneCompteeEnEchecSansErreurRetenue` : base injoignable pendant la première source ; seconde collectée ; bilan sans erreur retenue | écrit, échouait avant D1 |
| EXP-28-S1 | intégration | `observabilite/JournauxJsonTest#exp28S1…` : une seule pile pour l'erreur imprévue d'une synchronisation de fond | écrit, échouait avant D2 |
| EXP-28-S2 | intégration | `observabilite/JournauxJsonTest#exp28S2…` : observateur asynchrone à deux unités en erreur ; chaque pile une fois | écrit, échouait avant D3 |
| EXP-28-S3 | intégration | `observabilite/JournauxJsonTest#exp28S3…` : observateur sans frontière ; une pile | écrit (passait déjà) |
| D4 | unitaire | `catalog/profil/CatalogueProfilsTest#unManifesteIllisibleEstRefuseAvecSaCause` : manifeste illisible, `getCause()` est l'`IOException` | écrit, échouait avant D4 |

## Documentation durable impactée

- `/docs/specifications/exploitation-plateforme.md` (règle et traçabilité EXP-28 ; EXP-24-S4 prouvé pour trois boucles).
- arc42 §8.5 (méthodes de frontière : boucles concernées ; colonne « Test » de l'inventaire) ; §8.6 (journaux : pile unique hors planificateur).

## Questions ouvertes

Aucune.
