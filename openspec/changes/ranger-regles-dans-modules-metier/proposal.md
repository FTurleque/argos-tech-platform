# Proposition : ranger les règles dans les modules métier

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Deux règles métier vivent hors de leur module, contre les frontières d'arc42 §5 [EXISTANT — `/docs/audit/2026-12-05/README.md`, constats AUD-ARC-27 et AUD-ARC-29, sprint 4].

- Le module technique transverse `execution`, accessible à tous les modules, porte l'enregistrement d'un signal en file de traitement différé et sa lecture JDBC (ordre des colonnes de tables métier) ; arc42 §5.6 dit pourtant que les modules transverses ne portent aucun code métier, et la règle ArchUnit en place (aucune dépendance Java vers un module métier) ne le voit pas (AUD-ARC-27).
- La couche `api` recalcule l'atteinte des versions utilisées par la règle de corrélation et rédige la consigne de mise à jour de « Ma veille », alors qu'arc42 §5.3 lui interdit de « contenir les règles métier » ; le niveau affiché vient, lui, de l'impact enregistré : les deux peuvent se contredire tant qu'un avis modifié n'est pas recorrélé, et la règle n'est pas réutilisable par MCP ou les alertes (AUD-ARC-29, divergence non reproduite).

Le sprint 4 place AUD-ARC-27 après les corrections de la file de corrélation du sprint 2 et AUD-ARC-29 après AUD-PER-43 [EXISTANT — `/docs/audit/2026-12-05/sprints.md`, « Sprint 4 »].

## What Changes — Changements

- Déplacer l'enregistrement du signal en attente et sa lecture de ligne du module `execution` vers le module `signal`, dont dépendent déjà ses deux seuls utilisateurs (`impact`, `vulnintel`) ; `execution` ne lit plus aucune ligne SQL et sa dépendance à `commun` disparaît [PROPOSITION — action d'AUD-ARC-27, option recommandée].
- Placer dans `impact-engine`, derrière un contrat lu par `api`, le calcul de l'atteinte des versions utilisées et la rédaction de la consigne de mise à jour ; `api` ne garde que la présentation (bornes d'affichage, extrait) [PROPOSITION — action d'AUD-ARC-29, option recommandée].
- Dériver l'atteinte du verdict de l'impact enregistré (son niveau) au lieu de la recalculer sur l'avis courant, pour que la consigne et le niveau affiché ne se contredisent jamais ; tester cette cohérence [PROPOSITION — action d'AUD-ARC-29]. Quand un avis a été modifié et que l'impact n'est pas encore recorrélé, la consigne suit l'impact enregistré, cohérente avec le niveau affiché [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].
- Ajouter deux règles d'architecture : aucun module transverse autre que `commun` n'emploie l'accès JDBC ; aucune classe d'`api` n'appelle les règles de rapprochement d'`impact-engine` (seul leur type de niveau reste lisible) [PROPOSITION].
- Mettre à jour arc42 §5.3 et §5.6, les `package-info.java` des modules touchés et la fiche `profils-veille` [PROPOSITION].
- Alternative écartée pour les deux constats : écrire l'exception en arc42 §5 (§5.6 pour AUD-ARC-27, §5.3 pour AUD-ARC-29) et la tester ; elle laisse une règle métier dans le socle ou dans `api` et ne supprime pas la double application de la règle de corrélation (design.md D1, D2).
- Aucun comportement spécifié ne change dans le cas courant ; **BREAKING** : aucun (contrat REST `GET /api/v1/me/veille` inchangé). Aucune migration Flyway.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — refactoring entre modules sans changement de contrat (`skip_specs: true` dans `.openspec.yaml`). La règle d'action de PRF-11 est portée par le changement actif `enrichir-ma-veille` ; la fiche ne traite pas le cas transitoire, que la décision de Q-1 complète (la consigne suit l'impact enregistré) [DÉCISION — décision du porteur du projet, 2026-12-05] : la fiche est complétée et le complément signalé à ce changement (tâche 3.3).

## Périmètre

### Inclus

- `argos-server/src/main/java/io/argos/execution/SignalEnAttente.java` (déplacé), `execution/package-info.java`, ses utilisateurs `impact/FileCorrelation.java`, `impact/TraitementCorrelations.java`, `vulnintel/FileEnrichissement.java`, `vulnintel/TraitementEnrichissements.java`.
- `argos-server/src/main/java/io/argos/api/veille/FaitsSource.java` et `CompositionVeille.java` ; nouveau contrat dans `io.argos.impact`.
- `argos-server/src/test/java/io/argos/architecture/ModuleBoundariesTest.java` (ou une classe voisine) : deux règles ; tests de `FaitsSourceTest` répartis entre `api` et `impact`.
- `/docs/architecture/arc42/05-vue-blocs.md` (§5.3, §5.6), `/docs/specifications/profils-veille.md` (règle de l'action).

### Exclu

- Le coût d'analyse du Markdown de « Ma veille » (AUD-PER-43) : changement du sprint 2, préalable.
- L'outil MCP `check_dependency`, qui applique la règle de rapprochement à une version donnée par l'assistant, sans impact enregistré : usage légitime du module propriétaire (`mcp/OutilsSecurite.java:234`) ; ses bornes relèvent de `borner-listes-mcp-et-invitations`.
- Toute modification du comportement de la file de corrélation (tentatives, abandon) : changement `garantir-correlation-signaux`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Développeur, agent de codage | déplace le code, écrit les règles d'architecture et les tests | [PROPOSITION] |
| Utilisateur de « Ma veille » | lit une consigne toujours cohérente avec le niveau affiché du projet | [PROPOSITION] |
| Porteur du projet | a tranché Q-1 : dans le cas transitoire, la consigne suit l'impact enregistré | [DÉCISION — décision du porteur du projet, 2026-12-05] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Enregistrement métier dans `execution` | [EXISTANT] | `argos-server/src/main/java/io/argos/execution/SignalEnAttente.java:11-16` (`record SignalEnAttente(UUID signalId, int tentatives, Instant demandeLe)`, `lire(ResultSet)`) |
| Seuls utilisateurs : `impact` et `vulnintel`, qui dépendent déjà de `signal` | [EXISTANT] | `impact/FileCorrelation.java:13`, `impact/TraitementCorrelations.java:24`, `vulnintel/FileEnrichissement.java:13`, `vulnintel/TraitementEnrichissements.java:23` ; `ModuleBoundariesTest.java` table `ALLOWED` (`vulnintel` → `signal`, `impact` → `signal`) |
| Seule dépendance d'`execution` vers `commun` | [EXISTANT] | `execution/SignalEnAttente.java:8` (`import io.argos.commun.Conversions`) ; aucun autre import `io.argos.commun` dans `execution` |
| Seul usage de `java.sql` dans les modules transverses hors `commun` | [EXISTANT] | `grep -rl java.sql` sur `execution`, `observabilite`, `horloge`, `conservation` : `execution/SignalEnAttente.java` seulement |
| Les modules transverses ne portent aucun code métier | [EXIGENCE] | `/docs/architecture/arc42/05-vue-blocs.md:302` (qui cite pourtant « le signal en attente ») |
| `api` ne doit pas contenir les règles métier | [EXIGENCE] | `/docs/architecture/arc42/05-vue-blocs.md:139` (§5.3, ligne API & Security) |
| Atteinte recalculée et consigne rédigée dans `api` | [EXISTANT] | `api/veille/FaitsSource.java:108-116` (`MatchRules.versionAffected`), `:150-168` (« Mettre … à la version … », « Vérifier la version de … ») |
| Niveau affiché issu de l'impact enregistré | [EXISTANT] | `api/veille/CompositionVeille.java:226-236` (`impact.level()`) ; versions utilisées tirées des seuls impacts de l'avis (`:238-247`) |
| Règle de l'action décidée par le porteur | [DÉCISION] | `/docs/specifications/profils-veille.md:208-210` (porteur du projet, 2026-12-04) ; PRF-11-S8, S10, S11 dans `openspec/changes/enrichir-ma-veille/specs/profils-veille/spec.md` |
| Niveaux de l'impact | [EXISTANT] | `impact/MatchRules.java:27` (`EXACT`, `PROBABLE`, `A_VERIFIER`), `:56-65` (`A_VERIFIER` si la plage ne conclut pas ou si le PURL n'est pas déclaré) |
| Corrélation différée par une file | [EXISTANT] | `/docs/architecture/arc42/05-vue-blocs.md:146` (COR-14, `TraitementCorrelations`) |

## Écarts constatés

- **Preuves revérifiées au HEAD 8ec6271** : toutes tiennent ; la consigne s'étend aux lignes `FaitsSource.java:150-168` (l'audit cite `:150-167`), `completerAvis` aux lignes `CompositionVeille.java:226-236` (l'audit cite `:228-235`).
- **Versions utilisées** : `api` ne passe à la règle que les versions des composants qui portent déjà un impact de l'avis (`CompositionVeille.java:238-247`). L'atteinte « hors d'atteinte » n'apparaît donc que si l'avis a changé depuis la corrélation : c'est précisément le cas où consigne et niveau se contredisent.
- **arc42 §5.6** décrit le « signal en attente » comme partie d'`execution` (`05-vue-blocs.md:302`), ce qui contredit la phrase qui le précède dans le même paragraphe.

## Impact

- **Composants** (arc42 §5) : `impact-engine` (nouveau contrat d'action de mise à jour), `API & Security` (présentation seule), `signal` (reçoit le signal en attente), `vuln-intel`, module technique `execution`.
- **Contrats d'interface** : aucun changement de contrat REST ni MCP ; nouveau contrat Java public d'`impact` lu par `api`.
- **Données et persistance** : aucune ; les tables `correlation_attente` et de la file d'enrichissement sont inchangées.
- **Sécurité, confidentialité, droits** : aucune ; la visibilité des impacts reste celle de `CompositionVeille.impactsDesMembres`.
- **Exploitation et observabilité** : aucune.
- **Documentation durable à mettre à jour** : arc42 §5.3 (ligne `impact-engine`) et §5.6 (paragraphe des modules transverses, liste des paquets) ; `/docs/specifications/profils-veille.md:203-210` ; `package-info.java` d'`execution`, `signal`, `impact`.
- **ADR** : ADR-0037 (Accepté, noyau commun) inchangé ; aucun nouvel ADR (décisions locales de rangement).
- **Dépendances entre changements** :
  - `garantir-correlation-signaux` (AUD-QUA-31, sprint 2, actif) touche les deux files qui emploient le signal en attente : `FileCorrelation` (`demander`, `echus`, abandon marqué, sa tâche 2.4) et `FileEnrichissement` (`reporter` et `differer` gardés par la date de demande, « signature à `SignalEnAttente` », sa tâche 3.2), ainsi que `TraitementCorrelations` et `TraitementEnrichissements`. Il passe avant ce changement (ordre du sprint 4) ; le déplacement reprend les signatures et tout champ qu'il ajoute à l'enregistrement.
  - `fiabiliser-ma-veille` (AUD-PER-43, sprint 2, actif) touche `CompositionVeille` et les faits de la source ; AUD-ARC-29 en dépend (`/docs/audit/2026-12-05/plan-action.md:38`).
  - `enrichir-ma-veille` (actif) porte PRF-11 et la fiche de l'action ; ses tâches 2.x touchent aussi `CompositionVeille`.

## Conception requise

allégée — déplacement de code entre modules existants et une décision de dérivation (D2) ; pas de modèle de données ni de contrat externe.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Quand un avis a été modifié et que son impact n'est pas encore recorrélé, la consigne doit-elle suivre l'impact enregistré ou l'avis courant (comportement actuel) ? La fiche ne traite pas ce cas. [DÉCISION — décision du porteur du projet, 2026-12-05] : la consigne suit l'impact enregistré, cohérente avec le niveau affiché ; la tâche 2.3 s'applique, avec un test qui échoue avant. | tranchée | — |
