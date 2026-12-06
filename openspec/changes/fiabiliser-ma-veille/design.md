# Conception : fiabiliser « Ma veille » (fiches au-delà de 200, coût des textes longs, nombre de lectures)

**Niveau de conception** : complète — composition d'une page réécrite pour les fiches, contrat REST modifié, extrait calculé à l'enregistrement par une migration (proposal.md, « Conception requise »).

## Contexte technique

- [EXISTANT] `CompositionVeille.page` fusionne trois préfixes triés selon `VeilleProfilsResource.ORDRE` : avis impactants lus jusqu'à la fin de la page (`AvisImpactants.premiers`), avis des abonnements `PERSONAL` (bornés par abonnement), fiches validées (`FichesReglementaires.fiches`) ; le total ajoute au décompte en base des avis impactants les éléments non impactants de la liste fusionnée (`argos-server/src/main/java/io/argos/api/veille/CompositionVeille.java:93-130`).
- [EXISTANT] `FichesEnBase.fiches` lit, espace par espace, au plus `LIMITE_MAX` = 200 fiches validées, puis trie et garde 200 au total (`regintel/FichesEnBase.java:46`, `:106-128`). Ce point d'extension sert aussi l'outil MCP `get_regulatory_changes` (limite 1 à 100, `mcp/OutilsReglementaires.java:70`).
- [EXISTANT] `FichesEnBase.calendrier` lit au plus 200 fiches validées, ordre `date_effet, identifiant` ; la route rend `List<FicheAnalyse>` (`FichesEnBase.java:87-90`, `ReglementaireResource.java:327-342`).
- [EXISTANT] `ExtraitSource.extraire` borne le texte à 20 000 caractères puis `TexteSansBalisage.reduire` l'analyse en CommonMark avec positions de source, pour chaque avis de la page (`ExtraitSource.java:12`, `:22-28` ; `TexteSansBalisage.java:39` ; `CompositionVeille.java:235`) ; l'extrait rendu fait 400 caractères.
- [EXISTANT] `testsupport/CompteurInstructions` compte les instructions JDBC d'un fil ; `chain/RequetesConstantesTest` l'emploie pour la corrélation, les alertes et le radar.

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| PRF-10 (S5) | D1 ; Traitements | DC-1 |
| PRF-17 | D1 ; Stratégie de vérification | DC-1 |
| REG-11 | D2 ; Contrats d'interface | — |
| PRF-07 (S4) | D3 ; Performance ; Persistance | — |

## Objectifs et non-objectifs

**Objectifs :**
- Plus aucun plafond silencieux sur les fiches de « Ma veille » ni sur le calendrier.
- Extrait des faits de la source calculé une fois, à l'enregistrement de l'avis ; coût mesuré avec des avis longs.
- Nombre de requêtes d'une page gardé par un test.

**Non-objectifs :**
- Actualités, thèmes, ordre par priorité (`enrichir-ma-veille`).
- Changer l'ordre de tri, la taille par défaut ou la taille maximale des pages (PRF-09, ADR-0040).
- Changer la réponse MCP de `get_regulatory_changes` (hors mention IA).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| API & Security | Fusion des préfixes et total par décomptes en base ; page du calendrier | Lire toutes les fiches pour compter | modifié |
| reg-intel | Préfixe trié et décompte des fiches validées visibles ; page et décompte du calendrier | Exposer une fiche non validée (ADR-0030) | modifié |
| signal | Texte réduit du résumé calculé à l'enregistrement du signal (`TexteSource`, `SignalRecorder`), reprise des signaux existants (`RepriseTextesAvis`), lecture groupée des débuts à la longueur de l'extrait (`SignalQueries.debutsDesTextesReduits`) et vues de signaux sans résumé (`SignalQueries.Resume`) | Interpréter le texte comme HTML (PRF-11-S4) | modifié |
| mcp-server | Continue d'appeler `fiches(...)`, inchangé | — | existant |

## Modèle de domaine et invariants

Aucun changement du modèle. Invariants testables :

- **INV-1** — `total` de « Ma veille » = décompte en base des avis impactants hors abonnements (si retenus) + avis des abonnements retenus + décompte en base des fiches validées visibles (si la catégorie `textes-officiels` est retenue) (PRF-10-S5).
- **INV-2** — La page demandée est contenue dans la fusion des préfixes de longueur `décalage + taille` de chaque source (PRF-10, PRF-09-S2).
- **INV-3** — Le nombre d'instructions d'une page ne dépend que du nombre de sources lues, pas du nombre d'éléments (PRF-17).
- **INV-4** — L'extrait d'un avis coupé dans le texte réduit stocké à l'enregistrement (D3) est identique à l'extrait coupé dans le texte analysé à la lecture, pour toute longueur d'extrait (PRF-07-S4, PRF-11-S7).

## Traitements et interactions

### DC-1 — Composition d'une page avec les fiches lues et comptées par la base (UML séquence, cible ; PRF-10, PRF-17)

Question : comment la page et le total restent-ils exacts au-delà de 200 fiches, en un nombre fixe de lectures ?

```mermaid
sequenceDiagram
    participant R as VeilleProfilsResource
    participant C as CompositionVeille
    participant Q as AvisImpactants
    participant F as FichesReglementaires
    participant A as SignauxAbonnements
    R->>C: page demandée, profils actifs
    C->>Q: premiers avis impactants, jusqu'à la fin de la page
    C->>F: premières fiches validées visibles, jusqu'à la fin de la page
    C->>A: avis des abonnements PERSONAL
    C->>C: union, garde-fous, tri, tranche de la page
    C->>Q: nombre d'avis impactants hors abonnements
    C->>F: nombre de fiches validées visibles
    C->>C: contenu des seuls éléments de la page, par lectures groupées
    C-->>R: page et total exact
```

Les fiches suivent le modèle des avis impactants : un préfixe trié lu par la base, un décompte par la base. Existant : DF-PRF-3 (`/docs/specifications/profils-veille.md`) ; cible : trois lectures de `FichesReglementaires` (préfixe des fiches datées, décompte, contenu des seules fiches de la page) remplacent la liste plafonnée.

## États et transitions

Non applicable — aucun cycle de vie modifié.

## Contrats d'interface

| Élément | Valeur |
|---|---|
| Opération et chemin | `GET /api/v1/reglementaire/calendrier` |
| Authentification / autorisations | inchangées : compte authentifié, `espace` réservé à un membre (`ReglementaireResource.java:332-335`) |
| Paramètres | `espace`, `depuis`, `jusqua` inchangés ; `page` (défaut 0), `size` (défaut 50, borné à 200) au format commun |
| Réponse | `{items: FicheAnalyse[], page, size, total}` (ADR-0040) au lieu de `FicheAnalyse[]` |
| Erreurs et codes | 400 `DONNEE_INVALIDE` pour une période invalide (inchangé) ou un paramètre de page non entier |
| Pagination, tri | ordre `date_effet`, référence du texte, identifiant de la fiche ; pages disjointes et stables |
| Compatibilité | **BREAKING** ; aucun client interne ni externe [DÉCISION — décision du porteur du projet, 2026-12-05] : rupture signalée, sans plan de migration ; OpenAPI et `argos-ui/src/api/openapi.json` régénérés |

`GET /api/v1/me/veille` : contrat inchangé, seul `total` devient exact pour les fiches.

## Persistance et intégrité

- Aucune migration pour D1 et D2 ; le préfixe et le décompte des fiches lisent `fiche_reglementaire` jointe à `texte_officiel` avec le filtre `espace_id = ANY (espaces de l'appelant) AND etat_validation = 'VALIDEE'`, sous la RLS ; le préfixe est trié par `date_publication DESC, id`, l'ordre de PRF-09 (date décroissante puis identifiant). Le calendrier réutilise le filtre de `FichesEnBase.lister`, trié par `date_effet, identifiant, id`, avec `LIMIT` et `OFFSET`. Leurs plans sont vérifiés par `EXPLAIN` sur un jeu de plus de 200 fiches par espace (tâche 2.1) ; un index manquant serait ajouté par une migration au numéro réservé selon ADR-0032.
- Extrait à l'enregistrement (D3) : migration V37 (numéro réservé au sprint 2, ADR-0032). Colonne `signal.summary_reduit` (texte, nullable, sans défaut : ajout sans réécriture de la table), à côté du résumé dont elle dérive : `signal_version` ne porte que le contenu brut de la source, pas le résumé normalisé, et un signal qui revient à une version antérieure reçoit le résumé de l'avis reçu. `SignalRecorder` l'écrit dans la transaction qui crée ou met à jour le résumé ; un avis inchangé ne la recalcule pas. Le Markdown ne s'analyse pas en SQL et les migrations Java sont exclues (règle des migrations) : la tâche planifiée `signal-reprise-textes` remplit par lots de 500 les signaux existants, sans transaction JTA, et n'écrit qu'un texte réduit encore absent ; un signal sans résumé n'est pas repris. Index partiel `signal_texte_a_reduire (id) WHERE summary_reduit IS NULL AND summary IS NOT NULL`, vide une fois la reprise faite. Tant qu'un signal n'est pas repris, « Ma veille » calcule son texte réduit à la lecture, par la même fonction.

## Transactions, concurrence et idempotence

Lectures seules sous le contexte RLS existant (`ContexteBase`). Le préfixe et le décompte sont lus dans des instructions distinctes : une fiche validée entre les deux peut décaler d'un élément, comme pour les avis aujourd'hui (comportement admis par PRF-09).

## Sécurité et isolation

Aucun changement de droits : la RLS et `caller.memberOf` filtrent préfixe, décompte et calendrier ; une fiche non validée n'est jamais lue (garde de la requête, ADR-0030). Tests d'isolation : REG-11-S3, PRF-10-S5 (fiches en attente).

## Gestion des erreurs et reprise

Non applicable — aucune erreur nouvelle hors 400 de pagination.

## Observabilité

Non applicable — aucune métrique nouvelle ; le rapport de campagne est versionné.

## Performance et stratégie de mesure

- Cible : p95 < 500 ms (PRF-07, PERF-01).
- Mesure : `e2e/performance/mesurer-p95.mjs` sur la pile de test, jeu de référence enrichi d'avis dont le texte dépasse 20 000 caractères de Markdown, pages 0 et profonde, tailles 50 et 200 ; résultat dans `e2e/resultats/performance/pages-profondes-<date>.json`, comparé à `pages-profondes-2026-12-01.json`.
- Extrait calculé une fois, à l'enregistrement, quelle que soit la mesure [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1 de proposal.md] ; la campagne mesure la page avec des textes longs.

## Compatibilité, migration et retour arrière

- Calendrier : rupture de forme acceptée [DÉCISION — décision du porteur du projet, 2026-12-05, Q-3], sans client interne ; IHM (contrat et client typé) et client desktop livrés ensemble, note de version au guide ; retour arrière par la version précédente de l'image.
- D1 sans migration ; D3 : migration V37 additive, retour arrière par `DROP INDEX signal_texte_a_reduire` puis suppression de la colonne, l'extrait étant alors calculé à chaque lecture (arc42 §8.7).

## Décisions, alternatives et compromis

### D1 — Fiches lues et comptées par la base

- **Statut** : [PROPOSITION]
- **Choix** : trois lectures nouvelles du point d'extension `FichesReglementaires`, sur le modèle d'`AvisImpactants` : préfixe trié des fiches réduites à leur identifiant, leur espace et leur date (`premieres`, jusqu'à `décalage + taille`), décompte (`compter`), contenu des seules fiches de la page (`designees`) ; `fiches(...)` reste pour MCP.
- **Justification** : total exact et page atteignable sans lire toutes les fiches (PRF-10, ADR-0040).
- **Alternatives écartées** : relever `LIMITE_MAX` — plafond déplacé, pas supprimé ; lire toutes les fiches — coût proportionnel au volume.
- **Compromis** : trois lectures au lieu d'une, en nombre fixe (PRF-17).
- **ADR** : non : décision locale.

### D2 — Calendrier au format commun

- **Statut** : [EXIGENCE — ADR-0040 (Accepté)] ; rupture acceptée : [DÉCISION — décision du porteur du projet, 2026-12-05, Q-3 de proposal.md]
- **Choix** : paramètres `page` et `size`, réponse `{items, page, size, total}` ; IHM et client desktop mis à jour dans la même livraison.
- **Justification** : la route est une liste de l'API, non exemptée par ADR-0040.
- **Alternatives écartées** : tableau avec indicateur de troncature — contraire à ADR-0040, écarté par le porteur (Q-3 de proposal.md).
- **Compromis** : rupture de contrat sans client interne.
- **ADR** : ADR-0040 appliqué.

### D3 — Extrait calculé à l'enregistrement de l'avis

- **Statut** : [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1, Q-2 de proposal.md]
- **Choix** : le texte de la source d'un avis est analysé une fois, à l'enregistrement du signal ; le module `signal` stocke son **texte réduit** (début du résumé lu comme du Markdown CommonMark, ramené à du texte brut, suivi d'une suspension quand seul le début de 20 000 caractères a été lu) dans `signal.summary_reduit` (migration V37). « Ma veille » lit ces textes en une requête et n'en coupe que le début, à la longueur réglée par `argos.veille.faits.extrait-max`.
- **Justification** : critère de sortie du sprint 2 de l'audit du 2026-12-05 (« l'extrait des faits de la source est calculé une fois, à la collecte ou en cache ») ; la lecture d'une page ne dépend pas de la longueur des textes. Stocker le texte réduit plutôt que l'extrait final garde la longueur de l'extrait réglable sans reprise ; la coupe donne le même extrait que la lecture (INV-4) parce qu'une suspension finale du texte réduit joue le rôle de l'indicateur « texte lu en partie ».
- **Alternatives écartées** : déclencher la réduction selon la mesure — écarté par le porteur le 2026-12-05 (Q-1) ; préfixe analysé réduit — peut couper un bloc Markdown ouvert avant le texte visible (Q-2) ; colonne sur `signal_version` — la version ne porte pas le résumé normalisé, et la reprise des versions existantes serait impossible ; extrait final stocké — un changement de `argos.veille.faits.extrait-max` exigerait une reprise.
- **Compromis** : reprise des signaux existants par une tâche planifiée (`signal-reprise-textes`), une mise à jour par signal, un résumé dont l'analyse échoue isolé et relancé en fin de passage (arc42 §8.5) ; jusqu'à sa fin, un signal non repris est analysé à la lecture. Le texte réduit stocké dépend de la réduction : une évolution de `TexteSansBalisage` ou de `TexteSource` remet la colonne à NULL par une nouvelle migration, sans quoi INV-4 ne tient plus.
- **ADR** : non : décision locale.

## Risques

- Plan du décompte des fiches coûteux sous RLS → `EXPLAIN` sur jeu volumineux (tâche 2.1), revue `relecteur-donnees`.
- Collision avec `enrichir-ma-veille` sur `CompositionVeille` → ce changement est livré d'abord [DÉCISION — décision du porteur du projet, 2026-12-05] (proposal.md, « Dépendance »).

## Écarts code / tests / specs / documentation

- PRF-10 et la fiche `profils-veille` contre `FichesEnBase.java:115`, `:122` : fiches tronquées à 200 (traité par D1).
- `/reglementaire/calendrier` contre ADR-0040 (traité par D2).
- DF-PRF-3 montre « fiches validées des espaces » sans décompte : diagramme à mettre à jour (tâche 2.4).

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| PRF-10-S1 à S4 | intégration | `VeilleTotalExactTest` existant | existant, à relancer |
| PRF-10-S5 | intégration | `VeilleTotalExactTest` : 260 fiches validées sur deux espaces, 15 en attente | à écrire |
| PRF-17-S1, S2 | intégration | `api/veille/VeilleRequetesConstantesTest` (`CompteurInstructions` sur le fil qui compose la page) | à écrire |
| REG-11-S1 à S4 | intégration, contrat | test Quarkus de `ReglementaireResource`, contrat OpenAPI | à écrire |
| PRF-07-S4 | mesure | campagne pages profondes avec avis longs | à exécuter |
| INV-4 | unitaire, intégration | `api/veille/ExtraitSourceTest` (coupe du texte réduit contre coupe du texte analysé, toutes longueurs) ; `signal/TexteReduitEnregistreTest` (création, mise à jour, reprise) | à écrire |

## Documentation durable impactée

- `/docs/specifications/profils-veille.md` : PRF-07-S4, PRF-10-S5, PRF-17, DF-PRF-3.
- `/docs/specifications/veille-reglementaire.md` : REG-11.
- `/docs/specifications/performance-api-mcp.md` : campagne pages profondes avec avis longs.
- `/docs/specifications/README.md` : PRF-17, REG-11.
- arc42 §5.3.1 (colonne de `signal`), §8 (faits de « Ma veille », tâches planifiées, inventaire des migrations : V37) ; modèle physique D-13.

## Questions ouvertes

Aucune : Q-1 (extrait stocké quelle que soit la mesure), Q-2 (extrait stocké à l'enregistrement, migration V37) et Q-3 (calendrier paginé accepté) sont tranchées [DÉCISION — décision du porteur du projet, 2026-12-05].
