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
| `ingestion` | relever la catégorie déclarée au niveau du flux (RSS `channel/category`, Atom `feed/category@term`) | interpréter le contenu | modifié |
| `signal` | règle d'attribution, provenance, reprise | écraser un choix manuel | modifié |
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

## Persistance et intégrité

Migration V58 : colonne `theme_automatique boolean NOT NULL DEFAULT false` et marque « choisi à la main » pour toute source dont le thème est déjà renseigné ; puis reprise des sources sans thème ni choix manuel par la règle, dans une tâche de démarrage idempotente du module `signal`. Un retrait manuel pose la marque « choisi » avec un thème nul.

## Sécurité et isolation

La catégorie vient d'un tiers (WEB-04) : texte nettoyé, jamais rendu comme HTML, jamais utilisé dans une requête autrement que paramétré. La reprise s'exécute sous le compte du module, source par source, sans changer de propriétaire.

## Gestion des erreurs et reprise

Une source dont la règle échoue garde son état et la reprise continue ; la reprise est rejouable (WEB-11-S4).

## Observabilité

Journal d'une ligne à la fin de la reprise : nombre de sources rangées par sujet, par catégorie, et laissées sans thème.
