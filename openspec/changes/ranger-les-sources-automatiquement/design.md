# Conception : ranger automatiquement les sources dans un thème

**Niveau de conception** : allégée — une règle déterministe, une colonne de provenance et une reprise.

## Contexte technique

- [EXISTANT] Le thème d'une source est porté par `SourceWeb` et changé par `SourcesWeb` (`argos-server/src/main/java/io/argos/signal/web/`), sous les droits de WEB-08.
- [EXISTANT] Les sources éditoriales des sujets sont des sources web du catalogue (ADR-0050, SUJ-12).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| WEB-11 | Règle d'attribution ; Persistance | DC-1 |

## Objectifs et non-objectifs

**Objectifs :**
- Une règle pure, testable sans base ni réseau.

**Non-objectifs :**
- Recalcul périodique, proposition par l'IA.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `ingestion` | relever la première catégorie déclarée au niveau du flux (RSS `channel/category`, Atom `feed/category@term`), hors de l'arbre de ROME (R-19) | interpréter le contenu | modifié |
| `signal` | règle d'attribution, provenance, reprise | écraser un choix manuel | modifié |
| `catalog` | adresses des sources éditoriales désignées par les sujets publiés, actives ou non | connaître les sources web | modifié |
| `api` | champ `themeAutomatique` | — | modifié |
| Vue.js 3 SPA | thème et provenance dans « Sources », changement et retrait | — | modifié |

## Règle d'attribution

```mermaid
flowchart TD
    A["Source sans choix manuel"] --> B{"Source éditoriale\nd'un sujet ?"}
    B -- oui --> C["Thème = libellé du sujet"]
    B -- non --> D{"Catégorie du flux\nadmise par WEB-08 ?"}
    D -- oui --> E["Thème = catégorie nettoyée"]
    D -- non --> F["Aucun thème"]
```

**DC-1 — Organigramme de la règle (WEB-11).** Nettoyage : espaces normalisés, caractères de contrôle retirés, longueur bornée par WEB-08 ; un nom réservé (« Emploi », EMP-01-S2 du changement `barometres-emploi`) est refusé. Une source éditoriale de plusieurs sujets prend le libellé du premier sujet dans l'ordre alphabétique.

- **Source d'un sujet** : une source d'utilisateur ou d'espace est une source éditoriale d'un sujet quand son adresse canonique est celle d'une source de `catalog/sources-editoriales.json` désignée par un sujet publié, même si le catalogue ne la collecte pas (`active` à faux). Le validateur du catalogue interdit qu'une source soit désignée par deux fiches ; la règle alphabétique vaut pour deux entrées de même adresse canonique.
- **Source du catalogue** (ADR-0050) : elle prend le libellé de son premier sujet, réécrit à chaque synchronisation ; personne ne la range à la main. Ses articles entrent donc sous ce thème dans le filtre d'« Actualités ».
- **Catégorie** : la première déclarée, dans l'ordre du document et dans l'espace de noms du flux (une catégorie `itunes:` ou `media:` est ignorée) ; au-delà de 200 caractères bruts elle est écartée sans être gardée en mémoire ; au-delà de 40 caractères nettoyés elle est refusée, jamais tronquée. Un balisage y reste du texte. « Cinéma et séries » et « Musique » sont écartés aussi : sous ces noms, le filtre d'« Actualités » rend les éléments des entités suivies, et l'article de la source n'y paraîtrait pas. La saisie manuelle de ces noms relève de la question E-Q41 de la fiche `entites-suivies`.

## Persistance et intégrité

Un booléen ne distingue pas une source jamais rangée d'un thème retiré à la main. [DÉCISION — implémentation, 2026-12-12] La migration V58 ajoute donc une provenance à trois états, `source_web.theme_provenance` :

| Provenance | Thème nul | Thème renseigné |
|---|---|---|
| `A_RANGER` (défaut) | règle à appliquer | écrit par un serveur antérieur à V58 : tenu pour choisi |
| `AUTOMATIQUE` | règle appliquée, aucun thème | thème attribué |
| `CHOISI` | thème retiré à la main | thème choisi à la main |

La migration marque `CHOISI` toute source déjà rangée. L'API expose `themeAutomatique`, vrai pour un thème renseigné de provenance `AUTOMATIQUE`. Limite : un thème retiré à la main avant V58 n'a laissé aucune trace et la source est à ranger.

La reprise n'émet aucune requête de plus :

1. au démarrage (`RepriseDesThemes`), les sources d'un sujet prennent son libellé et les pages, qui n'ont pas de catégorie, sont soldées sans thème ;
2. un autre flux attend sa collecte suivante réussie, au plus une fréquence plus tard pour une source active, qui lit sa catégorie (`RangementAutomatique.completer`).

Chaque écriture porte la condition « `A_RANGER` et sans thème » : la reprise est rejouable, et un choix manuel concurrent l'emporte.

## Sécurité et isolation

La catégorie vient d'un tiers (WEB-04) : texte nettoyé, jamais rendu comme HTML, jamais utilisé dans une requête autrement que paramétré. La reprise s'exécute hors contexte utilisateur, par écritures groupées qui ne touchent que le thème et sa provenance, sans changer de propriétaire. `argos_app` reçoit le droit d'écrire la seule colonne `theme_provenance`, sous la politique `source_web_modification` (V41).

## Gestion des erreurs et reprise

La règle est pure et ne lève pas d'erreur : une catégorie refusée donne une source sans thème. Une collecte en échec laisse la source à ranger. Une panne de la base au démarrage est journalisée sans bloquer le serveur, et la reprise est rejouée au démarrage suivant (WEB-11-S4).

## Observabilité

Une ligne de journal au démarrage (sources rangées par sujet, pages sans thème, flux en attente de collecte) et une à la fin d'un passage de collecte qui a rangé des sources (rangées, laissées sans thème). Des nombres seulement : ni nom, ni adresse, ni thème d'une source personnelle.
