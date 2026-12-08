# Conception : ranger les règles dans les modules métier

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — déplacement de code entre modules existants et une décision de dérivation ; seules les sections utiles sont remplies.

## Contexte technique

- `execution.SignalEnAttente` (signal, tentatives, date de la demande) est lu par `impact.FileCorrelation` et `vulnintel.FileEnrichissement` à partir de leurs requêtes, colonnes dans l'ordre signal, tentatives, date [EXISTANT — `execution/SignalEnAttente.java:11-16`]. `ModuleBoundariesTest` autorise un module transverse à dépendre d'un autre (`TRANSVERSES`, `:89`) : l'import de `commun.Conversions` passe, et aucune règle ne refuse un accès JDBC dans un module transverse [EXISTANT].
- `api.veille.CompositionVeille.completerAvis` construit les projets d'un avis (niveau de chaque impact visible) puis appelle `FaitsSource.avis` avec les versions des composants impactés ; `FaitsSource` relève les paquets de la source, calcule l'atteinte par `MatchRules.versionAffected` sur l'avis courant et rédige l'action [EXISTANT — `CompositionVeille.java:226-247`, `FaitsSource.java:72-168`].
- Le niveau d'un impact vient de `MatchRules.evaluate` à la corrélation : `A_VERIFIER` si la plage ne conclut pas ou si le PURL n'est pas déclaré par la source, sinon `EXACT` ou `PROBABLE` selon la fraîcheur de l'inventaire ; aucun impact si la version est hors plage [EXISTANT — `impact/MatchRules.java:56-65`]. La corrélation d'un avis modifié est différée par la file `correlation_attente` (COR-14) [EXISTANT — arc42 §5.3, `05-vue-blocs.md:146`].

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-ARC-27 et AUD-ARC-29. La règle d'action (PRF-11-S8, S10, S11, changement `enrichir-ma-veille`) est conservée à l'identique dans le cas courant.

## Objectifs et non-objectifs

**Objectifs :**
- Plus aucune lecture de ligne SQL ni notion métier dans les modules transverses autres que `commun`, et une règle d'architecture qui le garde.
- Une seule écriture de la règle « version utilisée touchée → consigne », dans `impact-engine`, lisible par `api` (et plus tard par `mcp` ou `alerting`).
- Consigne et niveau affiché toujours tirés du même verdict.

**Non-objectifs :**
- Changer la forme de la réponse de `GET /api/v1/me/veille` ou des faits (`FaitsVue`).
- Faire employer le contrat par `mcp` ou `alerting` (possible, non demandé).
- Rendre générique le signal en attente (D1, alternative écartée).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `signal` (`io.argos.signal`) | porte l'enregistrement du signal en attente et sa lecture de ligne | connaître les tables des files d'`impact` ou de `vulnintel` (chaque file garde sa requête) | modifié |
| `impact-engine` (`io.argos.impact`) | contrat d'action de mise à jour d'un avis : atteinte dérivée des impacts, consigne rédigée | contrôler un rôle ; lire la base dans ce contrat (fonction pure sur des données reçues) | modifié |
| API & Security (`io.argos.api.veille`) | présentation des faits : bornes d'affichage, extrait, plages ; appel du contrat | calculer une atteinte ou rédiger une consigne | modifié |
| `execution` (technique, transverse) | exécuteurs bornés, publication asynchrone, délai croissant | lire une ligne SQL ; porter une notion du domaine | modifié |
| `vuln-intel` (`io.argos.vulnintel`) | lit sa file avec l'enregistrement déplacé | — | modifié (imports) |

### DC-1 — Dépendances avant et après

Question : quelles arêtes entre modules changent ? Type : organigramme (flowchart, vue de modules). Existant (traits pleins) et cible. Concerne AUD-ARC-27, AUD-ARC-29.

```mermaid
flowchart LR
    API[api.veille] -->|avant : MatchRules.versionAffected| IMP[impact]
    API -->|cible : contrat d'action| IMP
    IMP --> SIG[signal]
    VUL[vulnintel] --> SIG
    IMP -.->|avant : SignalEnAttente| EXE[execution]
    VUL -.->|avant : SignalEnAttente| EXE
    EXE -.->|avant : Conversions| COM[commun]
    SIG -->|cible : lecture du signal en attente par Conversions| COM
```

Explication : les arêtes pointillées disparaissent ; `api` → `impact` existe déjà (table `ALLOWED`) et change seulement d'objet ; `impact` → `signal`, `vulnintel` → `signal` et `signal` → `commun` existent déjà. Aucune entrée de `ALLOWED` n'est ajoutée.

## Modèle de domaine et invariants

Invariants vérifiables :
- RM-1 : aucune classe d'un module transverse autre que `commun` ne dépend de `java.sql`.
- RM-2 : aucune classe d'`api` n'appelle une méthode de `impact.MatchRules` ; le type `MatchRules.Level` reste lisible (champ de vues existantes : `VeilleProfilsResource.ProjetVue`, `WatchResource.WatchImpact`).
- RM-3 : pour un avis et un projet visible, une consigne « Mettre … à jour » n'est jamais rendue pour un paquet dont aucun impact visible n'a le niveau `EXACT` ou `PROBABLE`, sauf le cas `A_VERIFIER` à PURL non déclaré dont la version est établie touchée (comportement actuel conservé, D2) ; une consigne « Vérifier » n'est rendue que pour un paquet dont tous les impacts visibles sont `A_VERIFIER` (règle cible ; dans le cas transitoire, la consigne suit l'impact enregistré [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1]).

## Traitements et interactions

### DC-2 — Composition d'un avis de « Ma veille » (cible)

Question : qui calcule quoi pour l'action d'un avis ? Type : UML, séquence. Cible. Concerne AUD-ARC-29, PRF-11-S8, S10, S11.

```mermaid
sequenceDiagram
    participant C as api.veille.CompositionVeille
    participant Q as impact.ImpactQueries
    participant A as impact contrat d'action
    participant F as api.veille.FaitsSource
    C->>Q: impacts visibles des avis de la page
    Q-->>C: impacts avec niveau et version du composant
    C->>A: paquets affectés de l'avis et impacts de l'avis
    A-->>C: atteinte et consigne par paquet utilisé
    C->>F: texte, paquets affectés, actions, bornes
    F-->>C: faits bornés pour l'affichage
```

Explication : la lecture des impacts est déjà faite (`impactsDesMembres`, une requête groupée) ; le contrat est une fonction pure d'`impact`, sans accès base. `FaitsSource` ne garde que les relevés de la source et les bornes.

## États et transitions

Non applicable — aucun cycle de vie modifié.

## Contrats d'interface

Contrat REST inchangé (`GET /api/v1/me/veille`, instantané `argos-ui/src/api/openapi.json`, `ContratClientIhmTest`). Contrat Java nouveau dans `io.argos.impact` [PROPOSITION, nom indicatif `ActionMiseAJour`] : entrée = paquets affectés de l'avis (`signal.AffectedPackage`) et impacts visibles de l'avis (`ImpactQueries.ImpactView`) ; sortie = pour chaque clé de paquet utilisé, l'atteinte (`TOUCHEE`, `INDETERMINEE`, `HORS_D_ATTEINTE`) et la phrase de consigne, ou rien. Les bornes d'affichage des versions corrigées restent un paramètre (valeur de `BornesFaits`, inchangée).

## Persistance et intégrité

Non applicable — aucune requête ni table modifiée ; `FileCorrelation` et `FileEnrichissement` gardent leurs requêtes, seul l'import de l'enregistrement change.

## Transactions, concurrence et idempotence

Non applicable — fonctions pures et déplacement de type.

## Sécurité et isolation

Inchangées : le contrat ne reçoit que les impacts déjà filtrés par `impactsDesMembres` (membre de l'espace).

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable — aucune lecture ajoutée ; le calcul porte sur les mêmes données en mémoire.

## Compatibilité, migration et retour arrière

Déploiement simple, sans migration. Retour arrière : `git revert`. Le déplacement de `SignalEnAttente` est à refaire sur la branche de `garantir-correlation-signaux` si celle-ci n'est pas fusionnée avant (conflit d'import attendu).

## Décisions, alternatives et compromis

### D1 — Signal en attente dans `signal`

- **Statut** : [PROPOSITION] — action d'AUD-ARC-27, option recommandée.
- **Choix** : déplacer l'enregistrement et sa lecture de ligne vers `io.argos.signal` (même nom) ; mettre à jour les quatre utilisateurs et `execution/package-info.java` ; ajouter la règle RM-1.
- **Justification** : ses deux utilisateurs dépendent déjà de `signal` ; aucune arête nouvelle ; `execution` redevient sans notion métier et sans JDBC, ce que la règle RM-1 garde.
- **Alternatives écartées** : rendre l'enregistrement générique dans `execution` (identifiant d'unité sans notion de signal) — la lecture `ResultSet` et l'ordre des colonnes resteraient dans le socle, que RM-1 refuserait ; écrire l'exception en arc42 §5.6 — documente l'écart au lieu de le supprimer et laisse la règle testée aveugle.
- **Compromis** : `signal` porte un type de file qu'il ne lit pas lui-même ; il est le domaine commun des deux files.
- **ADR** : non : décision locale.

### D2 — Action de mise à jour dans `impact-engine`, atteinte dérivée de l'impact

- **Statut** : [PROPOSITION] — action d'AUD-ARC-29, option recommandée ; dérivation de l'atteinte de l'impact enregistré : [DÉCISION — décision du porteur du projet, 2026-12-05] (Q-1).
- **Choix** : (a) déplacer dans un contrat d'`impact` le calcul de l'atteinte et la rédaction de la consigne (`Atteinte`, `action`, `consigne`, `autresCorrigees`, `entierementCorrige`) à comportement constant ; (b) dériver ensuite l'atteinte des impacts visibles du paquet : un impact `EXACT` ou `PROBABLE` → touchée ; des impacts tous `A_VERIFIER` → la règle de rapprochement, appliquée dans `impact`, départage « touchée » (PURL non déclaré mais version dans la plage, comportement actuel conservé) et « indéterminée » ; aucun impact visible → pas d'action (PRF-11-S10, inchangé). Règle RM-2 ajoutée.
- **Justification** : la règle de corrélation n'est plus appliquée à deux endroits ; la consigne et le niveau affiché viennent du même verdict, y compris tant qu'un avis modifié attend sa recorrélation ; le contrat devient réutilisable par `mcp` et `alerting`.
- **Alternatives écartées** : écrire l'exception en arc42 §5.3 et tester la cohérence consigne/niveau — la double application demeure et le test ne peut qu'observer la contradiction transitoire ; recalculer le niveau dans `api` — aggrave l'écart ; déplacer aussi les bornes d'affichage — c'est de la présentation, qui reste à `api`.
- **Compromis** : dans le cas transitoire, la consigne suit l'impact enregistré et non l'avis courant [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1] ; elle redevient conforme à l'avis à la recorrélation.
- **ADR** : non : décision locale de rangement, conforme à arc42 §5.3.

## Risques

- Collision avec `garantir-correlation-signaux` sur `FileCorrelation` et `TraitementCorrelations` → appliquer ce changement après lui (ordre du sprint 4).
- Collision avec les tâches 2.x d'`enrichir-ma-veille` et `fiabiliser-ma-veille` (AUD-PER-43) sur `CompositionVeille` → rebaser avant la tâche 2.1.
- Changement de consigne involontaire dans le cas courant → la tâche 2.1 garde tous les tests de `FaitsSourceTest` et `VeilleFaitsTest` sans modification d'assertion.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » (lignes déplacées, versions tirées des impacts, arc42 §5.6 contradictoire).

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| RM-1 (AUD-ARC-27) | architecture | règle ArchUnit nouvelle, prouvée contre une classe factice (`architecture/exemples`) | réalisé : `architecture/ModuleBoundariesTest` (tâche 1.1, matrice de `tasks.md`) |
| D1 comportement des files inchangé | intégration | tests existants des files de corrélation et d'enrichissement (`chain/CorrelationTest`, tests de `vulnintel`) | réalisé : relancés, verts (matrice de `tasks.md`, 2026-12-07) |
| RM-2 (AUD-ARC-29) | architecture | règle ArchUnit nouvelle, prouvée contre une classe factice | réalisé : `architecture/ModuleBoundariesTest` (tâche 2.2, matrice de `tasks.md`) |
| PRF-11-S8, S10, S11 inchangés | unitaire et intégration | `api/veille/FaitsSourceTest` (cas d'atteinte et de consigne repris dans un test d'`impact`), `api/veille/VeilleFaitsTest` | réalisé : verts sans modification d'assertion sur les consignes (matrice de `tasks.md`) |
| RM-3 cohérence consigne/niveau | unitaire et intégration | test du contrat d'`impact` (un cas par niveau) et test d'intégration : avis modifié, corrélation non encore exécutée, consigne cohérente avec le niveau affiché | réalisé (tâche 2.3, matrice de `tasks.md`) |

## Documentation durable impactée

- `/docs/architecture/arc42/05-vue-blocs.md` : §5.3 (ligne `impact-engine` : action de mise à jour ; ligne API & Security inchangée), §5.6 (paragraphe des modules transverses sans « signal en attente », règles RM-1 et RM-2, liste des paquets).
- `/docs/specifications/profils-veille.md:203-210` : classe qui porte la règle et source de l'atteinte.
- `package-info.java` d'`execution`, `signal`, `impact`.
- Aucun diagramme d'arc42 ne montre ces classes ; DC-1 et DC-2 restent dans ce document (inventaire `/docs/architecture/diagrams/README.md` inchangé).

## Questions ouvertes

Aucune. Q-1 (proposal.md) est tranchée [DÉCISION — décision du porteur du projet, 2026-12-05] : dans le cas transitoire, la consigne suit l'impact enregistré ; l'étape (b) de D2 (tâche 2.3) s'applique.
