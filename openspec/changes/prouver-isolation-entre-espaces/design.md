# Conception : prouver l'isolation entre espaces

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — changement de tests sans comportement nouveau ; seules les sections utiles sont remplies.

## Contexte technique

- [DÉCISION — porteur du projet, 2026-11-29, Q-1 et Q-2] Matrice d'isolation dans le fichier distinct `matrice-isolation.tsv` (D1) ; pas d'exigence dédiée, ACC-04 suffit et le test en apporte la preuve (D3).
- `MatriceRolesTest` lit les opérations de `/q/openapi`, appelle chacune avec six rôles (`ANONYME`, `LECTEUR`, `ADMIN_ESPACE`, `EXPLOITANT`, `AUTRE_ESPACE`, `EXPERT`) et compare les codes à `securite/matrice-roles.tsv` ; les identifiants d'objet sont remplacés par `00000000-0000-0000-0000-00000000dead`, sauf les fiches réglementaires et les sources d'exploitation (`resoudre`, `MatriceRolesTest.java:285-301`) [EXISTANT].
- Les opérations à effet sont appelées sur des objets inexistants pour ne pas modifier le jeu de la matrice (`MatriceRolesTest.java:59-62`) : c'est ce qui laisse 19 opérations à 404 pour tous [EXISTANT — proposal.md].
- Les huit outils MCP sont des méthodes `@Tool` de `io.argos.mcp` servies sur `POST /mcp`, hors OpenAPI ; `CloisonnementMcpTest` vérifie MCP-04 pour un projet d'un autre espace, sous la RLS du rôle `argos_app` [EXISTANT].

## Exigences couvertes

Non applicable — `skip_specs: true` [DÉCISION — porteur du projet, 2026-11-29, Q-2]. Exigences existantes prouvées : ACC-04 (ACC-04-S1), MCP-04 (MCP-04-S1), RCH-04 (RCH-04-S2), ABO-08 (ABO-08-S2), inchangées. Constat traité : AUD-SEC-37 (matrice de `tasks.md`).

## Objectifs et non-objectifs

**Objectifs :**
- Pour chaque opération REST sur objet, un appel sur un objet réel par chaque rôle qui ne doit pas l'atteindre, refus sans donnée et objet inchangé.
- Pour chaque outil MCP qui reçoit un objet, la même preuve.
- Une opération sur objet ajoutée à l'API sans ligne dans la matrice d'isolation fait échouer le test.

**Non-objectifs :**
- Modifier un code de retour ou un contrôle de droits (un écart découvert part dans un changement correctif).
- Remplacer la matrice actuelle des rôles.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| API & Security (tests) | matrice d'isolation par objet | modifier le code de production | modifié (tests) |
| mcp-server (tests) | matrice d'isolation des outils | appeler un outil hors du flux authentifié réel | modifié (tests) |

## Traitements et interactions

### DC-1 — Appel d'une opération sur objet par un rôle non autorisé

Question : comment une ligne de la matrice d'isolation prouve-t-elle à la fois le refus et l'absence d'effet ? Type : UML sequenceDiagram. Vue cible. Exigences : ACC-04, RCH-04, ABO-08.

```mermaid
sequenceDiagram
    participant test as Matrice d'isolation (test)
    participant jeu as Jeu d'objets de l'espace E
    participant api as API REST (API & Security)
    participant base as PostgreSQL (RLS)
    test->>jeu: créer l'objet réel (impact, vue, abonnement…)
    jeu-->>test: identifiant et empreinte de l'état
    test->>api: opération sur l'identifiant, jeton du rôle non autorisé
    api->>base: requête sous argos_app et contexte du rôle
    base-->>api: aucune ligne visible
    api-->>test: 404 sans corps de donnée
    test->>jeu: relire l'état de l'objet
    jeu-->>test: empreinte identique
```

L'empreinte de l'état est lue sous le rôle propriétaire des tests (hors RLS) pour qu'une modification invisible au rôle appelant soit détectée. Pour les outils MCP, la même séquence passe par `POST /mcp` avec le jeton du compte de l'autre espace ; l'assertion porte sur l'absence de l'identifiant, du nom et des données de l'objet dans le résultat de l'outil.

## Sécurité et isolation

Rôles non autorisés par type d'objet [PROPOSITION — à confirmer à la relecture de la matrice] :

| Objet | Propriétaire dans le jeu | Rôles qui doivent recevoir le refus |
|---|---|---|
| impact, signal rattaché à un projet, actualité d'un espace, source web, invitation | espace E | `EXPLOITANT`, `AUTRE_ESPACE` |
| vue enregistrée, abonnement personnel, alerte d'un compte | compte `LECTEUR` | `ADMIN_ESPACE`, `EXPLOITANT`, `AUTRE_ESPACE`, `EXPERT` |
| signal public (sans espace) | aucun | non concerné : ligne marquée « public » avec sa justification |

Le refus attendu est 404, convention de la matrice pour un non-membre (aucune existence révélée) [EXISTANT — `matrice-roles.tsv`].

## Décisions, alternatives et compromis

### D1 — Matrice d'isolation distincte

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1] ; forme du test [PROPOSITION]
- **Choix** : nouveau test `IsolationObjetsTest` (nom indicatif) et fichier distinct `securite/matrice-isolation.tsv` : une ligne par opération sur objet, le type d'objet, les rôles non autorisés et le code attendu ; complétude vérifiée contre `/q/openapi` (toute opération dont le chemin contient un identifiant d'objet figure dans le fichier, ou dans une liste d'exclusions motivées).
- **Justification** : les opérations à effet modifient l'objet si un rôle est autorisé ; un fichier distinct n'appelle que les rôles non autorisés, avec un objet recréé par opération, sans perturber la matrice actuelle ni son mode de régénération.
- **Alternatives écartées** : colonne supplémentaire dans `matrice-roles.tsv` — écartée [DÉCISION — porteur du projet, 2026-11-29, Q-1] : mélange deux jeux d'objets (inexistants et réels) dans une même ligne ; objets réels dans la matrice actuelle — les appels autorisés modifieraient le jeu partagé.
- **Compromis** : deux fichiers à tenir ; la règle de complétude les relie.
- **ADR** : non : décision locale de test.

### D2 — Matrice MCP par outil

- **Statut** : [PROPOSITION]
- **Choix** : test paramétré par outil (fichier `securite/matrice-outils-mcp.tsv` ou tableau dans le test) : outil, argument d'objet, compte membre (résultat non vide attendu), compte d'un autre espace (aucune donnée de l'objet) ; complétude vérifiée contre la liste des outils annoncée par `tools/list`.
- **Justification** : MCP n'est pas dans OpenAPI ; `tools/list` est la source de vérité du contrat MCP.
- **Alternatives écartées** : étendre `CloisonnementMcpTest` outil par outil sans fichier — pas de règle de complétude.
- **Compromis** : les outils sans argument d'objet (`upcoming_releases`) sont listés avec la justification « sans objet ».
- **ADR** : non.

### D3 — Aucune exigence nouvelle : ACC-04 suffit

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-2]
- **Choix** : le refus sans effet d'une opération à effet sur un objet d'un autre espace est prouvé par la matrice d'isolation (empreinte inchangée, DC-1) au titre d'ACC-04 ; aucune exigence dédiée ; `skip_specs: true` maintenu.
- **Justification** : ACC-04 interdit tout accès aux données d'un autre espace ; la RLS (ADR-0016) refuse lecture et écriture de la même façon.
- **Alternatives écartées** : exigence dédiée dans un changement dédié — écartée [DÉCISION — porteur du projet, 2026-11-29, Q-2].
- **Compromis** : l'absence d'effet est une preuve de test rattachée à ACC-04, non un scénario écrit.
- **ADR** : non.

## Risques

- Durée de la suite allongée (un objet par opération et par rôle) → objets créés une fois par opération, rôles appelés en boucle ; opérations à effet en dernier.
- Un test révèle une fuite réelle → consignée dans « Écarts constatés », ligne marquée en échec attendu interdit : le changement ne fusionne pas avec un test désactivé ; correction dans un changement dédié.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » (refus sans effet non écrit dans ACC-04 : prouvé par le test au titre d'ACC-04, D3).

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ACC-04-S1 (API, objets d'espace) | intégration (Quarkus, Docker) | matrice d'isolation, lignes d'objets d'espace | à écrire |
| RCH-04-S2, ABO-08-S2 (objets personnels) | intégration | matrice d'isolation, lignes d'objets de compte | à écrire |
| ACC-04, MCP-04-S1 (MCP) | intégration | matrice des outils MCP | à écrire |
| Complétude | intégration | opération sur objet absente de la matrice → échec (contrôle par mutation locale) | à écrire |

## Documentation durable impactée

- arc42 §8.1 « Matrice des droits » et §8.11 ; fiches `comptes-acces.md` et `serveur-mcp.md` (Traçabilité).

## Questions ouvertes

Aucune : Q-1 et Q-2 sont tranchées le 2026-11-29 (D1, D3).
