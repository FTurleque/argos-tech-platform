# Conception : suivre des entités de la musique

**Niveau de conception** : complète — nouveau connecteur externe soumis à une limite de débit stricte ; règles de détection d'événements propres à la musique.

## Contexte technique

- [PROPOSITION] Socle des entités (section 1 des tâches du changement `suivre-des-entites-cinema`) : module `entites`, tables `entite` et `entite_evenement`, filtre `ENTITE`, rattachement des articles, médias par flux ; profil `culture` (PRF-16). Ce changement ne peut être implémenté qu'après ce socle.
- [EXISTANT] Collecte : `ingestion` (`HttpSourceClient`, `RetryPolicy`, `SanteSources`) ; appels sortants encadrés (ADR-0039, Accepté).
- [EXISTANT] API MusicBrainz : artistes, labels, groupes de parutions (release groups), parutions (releases) avec formats et labels, relations de crédits ; une requête par seconde par adresse IP ; User-Agent obligatoire.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| ENT-12 | Contrats d'interface ; Modèle de domaine | DC-5 |
| ENT-13 | Traitements et interactions ; D5 | DC-5, DC-6 |
| ENT-14 | Traitements et interactions ; D5 | DC-6 |
| ENT-15 | Traitements et interactions | DC-6 |
| ENT-16 | Traitements et interactions ; D6 | — |
| ENT-17 | Performance ; Gestion des erreurs ; D7 | DC-6 |
| ENT-18 | Composants | — |

## Objectifs et non-objectifs

**Objectifs :**
- une alerte par nouvel album, pas une par édition ;
- respect strict du débit de MusicBrainz, quel que soit le nombre d'abonnés ;
- options claires pour les collectionneurs (formats, rééditions) et pour qui suit un producteur (crédits).

**Non-objectifs :**
- tournées et concerts (E3) ; écoute ; pochettes.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `ingestion` — `ClientMusicBrainz` | requêtes sérialisées à une par seconde pour l'instance, User-Agent, cache par MBID, reprise sur 503 | décider d'un événement | nouveau |
| `entites` — `CollecteEntites` | détecter nouveaux groupes de parutions, éditions, crédits ; écrire les événements | appeler MusicBrainz en parallèle | modifié |
| `entites` — `RegistreEntites` | recherche et résolution des MBID | — | modifié |
| `catalog` — manifeste `culture`, médias | rubrique `parutions` ; fiches des médias musicaux | — | modifié |
| IHM — panneau d'options | options propres aux artistes et labels | — | modifié |

Aucune arête nouvelle dans `ModuleBoundariesTest` au-delà de celles du socle.

## Modèle de domaine et invariants

**DC-5 — Type : UML, diagramme de classes. Question : comment se rattachent artiste, groupe de parutions, édition et crédit ? Statut : cible. Exigences : ENT-12, ENT-13.**

```mermaid
classDiagram
    class Artiste {
      mbid
      type
      pays
    }
    class GroupeParutions {
      mbid
      type : album, EP, single
      premiereDate
    }
    class Edition {
      mbid
      format
      label
      date
    }
    class Credit {
      role
    }
    Artiste "1" --> "0..*" GroupeParutions : artiste principal
    GroupeParutions "1" --> "1..*" Edition
    Artiste "0..*" --> "0..*" GroupeParutions : crédité
    Credit .. Artiste
```

- INV-5 : un groupe de parutions produit au plus un événement « nouvelle parution » par artiste principal (ENT-13).
- INV-6 : une édition produit au plus un événement « édition », restitué seulement selon les options (ENT-14).
- INV-7 : deux requêtes à MusicBrainz sont espacées d'au moins une seconde pour toute l'instance (ENT-17).

## Traitements et interactions

**DC-6 — Type : UML, diagramme d'activité. Question : comment une collecte transforme-t-elle les réponses de MusicBrainz en événements ? Statut : cible. Exigences : ENT-13 à ENT-15, ENT-17.**

```mermaid
flowchart TD
    A["Entités musicales suivies (fonction privilégiée)"] --> B["File séquentielle, une requête par seconde"]
    B --> C{"Groupe de parutions inconnu ?"}
    C -- oui --> D["Événement nouvelle parution"]
    C -- non --> E{"Édition inconnue ?"}
    E -- oui --> F["Événement édition (format, label)"]
    E -- non --> G["Rien"]
    B --> H{"Nouveau crédit ?"}
    H -- oui --> I["Événement participation (rôle)"]
```

- Restitution : `EvenementsEntites` filtre par les options (parutions, rééditions, formats, participations) puis le socle regroupe par élément avec ses motifs.
- Label : les parutions retenues sont celles dont une édition porte le MBID du label suivi ; une relation de sous-label datée n'est suivie que si elle couvre la date de l'édition (ENT-16).
- Première collecte d'une entité : les parutions existantes sont enregistrées sans être restituées, pour ne pas inonder « Actualités » d'un nouvel abonné.

## États et transitions

Non applicable — les événements de parution n'ont pas de report ; une date corrigée met à jour l'événement sans nouvelle alerte.

## Contrats d'interface

| Opération | Entrée | Sortie | Erreurs |
|---|---|---|---|
| `GET /api/v1/entites` | inchangée ; restitue aussi `mb-artiste` et `mb-label` | item enrichi de `pays`, `annees`, `desambiguisation` | inchangées |
| `POST /api/v1/entites/{id}/suivi` | `evenements` parmi `parutions`, `reeditions`, `participations` ; `formats` parmi `vinyle`, `cd`, `cassette`, `numerique` | inchangée | 400 option inconnue pour le type |

Les éléments d'« Actualités » (`GET /api/v1/me/actualites`) portent `attribution: MusicBrainz` et, pour une édition, `format` et `label`.

## Persistance et intégrité

- Migration Flyway additive : colonnes `type_evenement`, `format`, `role` dans `entite_evenement` ; unicité par entité, MBID de groupe ou d'édition et type d'événement (INV-5, INV-6).
- Cache des réponses MusicBrainz : table `cache_musicbrainz (mbid, ressource, reponse, lu_le)`, purgée après 30 jours (ADR-0041, Accepté).

## Transactions, concurrence et idempotence

- Une seule collecte MusicBrainz à la fois pour l'instance (verrou de planification) ; rejouer une collecte n'écrit aucun doublon (unicité).

## Sécurité et isolation

- Inchangée par rapport au socle : abonnements `PERSONAL`, aucune image, contenu non fiable (WEB-04).
- Le contact du User-Agent est une donnée de configuration de l'exploitant, jamais celle d'un utilisateur.

## Gestion des erreurs et reprise

- 503 de MusicBrainz : attente croissante, reprise à l'entité interrompue (ENT-17-S2).
- MBID fusionné ou supprimé côté MusicBrainz : redirection suivie et copie locale mise à jour ; sinon abonnement signalé « entité indisponible ».

## Observabilité

- Longueur de la file, durée d'un passage complet, réponses 503 ; santé de la source dans l'état existant.

## Performance et stratégie de mesure

- Un passage complet dure environ une seconde par requête nécessaire : pour 500 artistes à deux requêtes, environ 17 minutes, une fois par jour. Le cache évite de relire les éditions inchangées.
- Mesure : test qui compte les requêtes et vérifie l'espacement avec une horloge simulée (`horloge`).

## Compatibilité, migration et retour arrière

1. Migration additive ; aucune donnée existante modifiée.
2. Retour arrière : désactiver le connecteur ; les abonnements musicaux ne retiennent plus rien et sont signalés.

## Décisions, alternatives et compromis

### D5 — Le groupe de parutions comme unité d'alerte

Un album paraît en dizaines d'éditions (pays, formats, remasters). Alerter par édition noierait la veille ; le groupe de parutions de MusicBrainz est la notion d'« album » attendue. Les éditions restent disponibles pour qui les demande.

### D6 — Pas de déduction par la maison mère

Les rattachements entre labels changent dans le temps (rachats). Sans relation datée, déduire les parutions d'un sous-label produirait des faux positifs ; mieux vaut suivre le sous-label explicitement.

### D7 — File séquentielle unique

Le débit de MusicBrainz est fixé par adresse IP : une seule file pour l'instance, plutôt qu'un limiteur par fil d'exécution, garantit l'espacement même si plusieurs tâches tournent.

## Risques

- Données MusicBrainz incomplètes pour certains artistes → restitution de ce qui existe, sans invention.
- Passage complet trop long si les abonnements croissent → priorité aux entités les plus suivies, mesure de la durée.

## Écarts code / tests / specs / documentation

- Aucun connecteur MusicBrainz n'existe.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ENT-12-S1 à S3 | intégration | `EntitesResourceTest` (MusicBrainz simulé) | à écrire |
| ENT-13-S1, S2 | intégration | `CollecteMusiqueTest` | à écrire |
| ENT-14-S1 | intégration | `CollecteMusiqueTest` ; `EvenementsEntitesTest` | à écrire |
| ENT-15-S1 | intégration | `CollecteMusiqueTest` | à écrire |
| ENT-16-S1 | intégration | `CollecteMusiqueTest` | à écrire |
| ENT-17-S1, S2 | unitaire | `ClientMusicBrainzTest` (horloge simulée, 503 simulé) | à écrire |
| ENT-18-S1 | intégration, composant | `ActualitesParThemeTest` étendu et test de la vue « Actualités » | à écrire |

## Documentation durable impactée

- Fiche entites-suivies.md (à créer par le changement cinéma) : section musique.
- Mention MusicBrainz dans la page « À propos » ; guide d'exploitation (contact du User-Agent, ajouter un média musical).
- Inventaire des diagrammes (DC-5, DC-6).

## Questions ouvertes

- Q-1 et Q-2 de la proposition.
