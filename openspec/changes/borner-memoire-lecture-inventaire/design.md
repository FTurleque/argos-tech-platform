# Conception : Refuser un document d'inventaire trop riche avant de le charger en mémoire

**Niveau de conception** : allégée. Évolution locale de la lecture des documents dans le module `inventory`, sans changement de contrat ni de réglage.

## Contexte technique

- [EXISTANT] `inventory/PlafondsLecture` : `ObjectMapper` dont le lecteur borne la profondeur (`StreamReadConstraints.maxNestingDepth`) ; `lireJson` appelle `readTree` sur le document entier ; `verifierComposants(lus)` lève `PlafondDepasse` au-delà de `composantsMax`.
- [EXISTANT] `inventory/CycloneDxParser.parse` : taille contrôlée (`max-document-bytes`), puis `racine` → `lireJson`, puis `Lecture.lire` qui parcourt en largeur `components` et leurs `components` imbriqués, en appelant `verifierComposants` à chaque composant.
- [EXISTANT] `inventory/ManifestParser.packageJson` : `lireJson`, puis compte des entrées de `dependencies` ; `lireTous` cumule les dépendances des manifestes d'un même import ; `requirements` lit ligne à ligne, sans arbre.
- [EXISTANT] Tests : `inventory/PlafondsLectureTest` (lecteurs, plafonds réduits), `chain/BornesImportsTest` (profil de test aux plafonds réduits, imports manuel et planifié).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| INV-18 (S1 à S4) | D1 ; Traitements et interactions ; Gestion des erreurs | DC-1 |
| INV-18 (S5) | D1, INV-2 | DC-1 |
| AUD-PER-38 (Javadoc) | D2 | — |

## Objectifs et non-objectifs

**Objectifs :**
- Qu'un refus de plafond de composants n'alloue pas plus que le document reçu.
- Garder le même ensemble de composants comptés qu'INV-17 (imbriqués et écartés compris).

**Non-objectifs :**
- Réécrire la lecture CycloneDX entièrement en flux.
- Changer les tailles maximales (Q-4 de `borner-imports-inventaire`).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| inventory (`PlafondsLecture`, `CycloneDxParser`, `ManifestParser`) | Pré-lecture en flux qui compte les composants et refuse au premier dépassement, avant l'arbre | Changer les plafonds, le motif ou l'ensemble des composants comptés | modifié |

## Modèle de domaine et invariants

- **INV-1** Aucun arbre JSON n'est construit pour un document dont la pré-lecture dépasse le plafond de composants.
- **INV-2** Pour un document sous le plafond, l'inventaire obtenu est identique à celui d'aujourd'hui : la pré-lecture ne fait que compter.
- **INV-3** La pré-lecture compte le même ensemble que `Lecture.lire` : chaque élément du tableau `components` de la racine, puis, récursivement, de chaque tableau `components` d'un composant compté. `metadata.component` n'est pas compté. Pour le `package.json`, chaque entrée de l'objet `dependencies` de la racine est comptée.

## Traitements et interactions

```mermaid
sequenceDiagram
    participant Parseur as CycloneDxParser / ManifestParser
    participant Plafonds as PlafondsLecture
    participant Flux as lecteur JSON en flux
    Parseur->>Plafonds: taille du document déjà contrôlée
    Plafonds->>Flux: pré-lecture des jetons (profondeur bornée)
    loop chaque élément compté (INV-3)
        Flux-->>Plafonds: composant ou dépendance
        alt compte > plafond
            Plafonds-->>Parseur: PlafondDepasse (motif du plafond), lecture arrêtée
        end
    end
    Plafonds->>Plafonds: readTree, sous le plafond seulement
    Plafonds-->>Parseur: arbre, puis lecture actuelle inchangée
```

**DC-1** — Diagramme de séquence UML, cible. Question : à quel moment un document trop riche est-il refusé ? Exigences : INV-18-S1 à S5. Explication : la pré-lecture parcourt les jetons sans rien retenir d'autre qu'un compteur et la pile des contextes (taille bornée par la profondeur maximale de 64) ; elle s'arrête au composant de trop. Un JSON mal formé après ce point n'est donc jamais atteint, ce que le test exploite (S1, S3). Existant : `readTree` d'abord, compte ensuite.

## États et transitions

Non applicable : aucun cycle de vie.

## Contrats d'interface

Non applicable : statut `REJECTED`, motif « plus de N composants (plafond argos.inventory.composants-max) » et codes HTTP inchangés (INV-17).

## Persistance et intégrité

Non applicable : aucune écriture nouvelle ; un refus n'écrit rien de plus qu'aujourd'hui (INV-17, INV-05).

## Transactions, concurrence et idempotence

Non applicable : lecture pure, sans état partagé.

## Sécurité et isolation

Le refus d'un document trop riche coûte au plus la taille du document reçu (20 Mio) et un compteur, au lieu d'un arbre de plusieurs fois cette taille : des imports abusifs simultanés ne peuvent plus cumuler ces arbres dans le tas.

## Gestion des erreurs et reprise

- Dépassement pendant la pré-lecture : `PlafondDepasse`, traité comme aujourd'hui (`REJECTED`, inventaire conservé, pour un manifeste : refus de l'import entier).
- JSON mal formé avant le dépassement : `InvalidDocumentException` (« JSON illisible »), comme aujourd'hui.
- Imbrication excessive : `PlafondDepasse` de profondeur, levé par la même contrainte de lecture pendant la pré-lecture.

## Observabilité

Non applicable : mêmes refus, mêmes journaux.

## Performance et stratégie de mesure

Un document accepté est lu deux fois (pré-lecture, puis arbre) : coût de l'ordre d'une analyse de jetons sans allocation de nœuds, négligeable devant l'écriture des composants. Le gain se mesure sur le refus : test unitaire qui prouve l'arrêt avant la fin du document (S1, S3). Aucune campagne de mesure de mémoire n'est prévue.

## Compatibilité, migration et retour arrière

Aucune migration. Retour arrière : retirer la pré-lecture ; INV-17 reste satisfaite.

## Décisions, alternatives et compromis

### D1 — Pré-lecture en flux avant l'arbre

- **Statut** : [PROPOSITION]
- **Choix** : `PlafondsLecture` crée un analyseur de jetons sur le même `JsonFactory` (même contrainte de profondeur). Il suit la pile des contextes pour reconnaître les tableaux `components` comptés (INV-3), ou l'objet `dependencies` de la racine d'un `package.json`, et appelle `verifierComposants` à chaque élément. Il n'appelle `readTree` que si la pré-lecture va jusqu'au bout. `CycloneDxParser` et `ManifestParser` passent la nature du document (SBOM ou `package.json`) pour choisir l'ensemble compté. Le compte pendant le parcours de l'arbre reste en place : il cumule les manifestes d'un même import.
- **Justification** : satisfait le critère de sortie avec une modification locale, sans réécrire la lecture CycloneDX ni changer le résultat d'un document accepté (INV-2).
- **Alternatives écartées** : lecture CycloneDX entière en flux, sans arbre : plus intrusive, et le document reste reçu en entier en mémoire ; abaisser `max-document-bytes` : écarté par le porteur (Q-4 de `borner-imports-inventaire`) ; corriger la seule Javadoc : ne satisfait pas le critère de sortie du sprint.
- **Compromis** : deux passes sur un document accepté ; la pré-lecture doit suivre la même définition des composants comptés que `Lecture.lire`, ce qu'un test de concordance fixe.
- **ADR** : non : décision locale.

### D2 — Documentation au plus près du code exacte

- **Statut** : [PROPOSITION]
- **Choix** : Javadoc de `PlafondsLecture` et commentaire `application.properties:103-105` : `max-document-bytes` borne la mémoire de réception ; la pré-lecture refuse un document trop riche avant l'arbre ; le plafond de composants borne aussi l'analyse et l'écriture.
- **Justification** : AUD-PER-38 relève une garantie écrite qui n'existe pas.
- **Alternatives écartées** : aucune.
- **Compromis** : aucun.
- **ADR** : non.

## Risques

- Divergence entre l'ensemble compté par la pré-lecture et celui de `Lecture.lire` → refus ou acceptation différents d'aujourd'hui ; atténuation : test de concordance sur des documents imbriqués au plafond et juste au-delà (S2, S5).

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| INV-18-S1 | unitaire | `inventory/PlafondsLectureTest` : SBOM de 10 001 composants suivie d'octets invalides, plafond de production (10 000) ; motif du plafond attendu | à écrire |
| INV-18-S2 | unitaire | `inventory/PlafondsLectureTest` : composants imbriqués au-delà du plafond refusés par la pré-lecture ; concordance avec `Lecture.lire` au plafond | à écrire |
| INV-18-S3 | unitaire | `inventory/PlafondsLectureTest` : `package.json` de 10 001 dépendances suivi d'octets invalides | à écrire |
| INV-18-S4 | intégration | `chain/BornesImportsTest` (cas `inv17S4` étendu au motif du plafond par la pré-lecture) | à adapter |
| INV-18-S5 | unitaire | `inventory/PlafondsLectureTest.inv17S5DocumentAuPlafond` et `inventory/ParseursInventaireTest` inchangés | à exécuter |

## Documentation durable impactée

- `/docs/specifications/inventaire-sbom.md` (INV-18, ligne de la matrice).
- arc42 §8.3 (entrées externes bornées : ordre taille, pré-lecture, arbre).

## Questions ouvertes

Aucune.
