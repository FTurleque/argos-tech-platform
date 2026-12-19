# Conception : baromètres du marché du travail (profil emploi)

**Niveau de conception** : complète — nouvelle capacité ; nouveau module et nouveau connecteur externe authentifié ; nouveau filtre interprété ; exclusion d'un profil des canaux de diffusion existants.

## Contexte technique

- [PROPOSITION] Lot 1 (changement `suivre-des-sujets`) : page « Découvrir », comptage avec seuil de 5 par fonction privilégiée (SUJ-06). Ce changement s'appuie sur ces mécanismes.
- [EXISTANT] Abonnements `PERSONAL` sous RLS ; `SignauxAbonnements` ; « Ma veille » par profils (`VeilleProfilsResource`).
- [EXISTANT] Digests et alertes par courriel (`alerting`, capacité `alertes-digests`) ; notifications du poste (capacité `notifications-poste`).
- [EXISTANT] API Marché du travail : accès sur demande via francetravail.io, sept ressources, mise à jour trimestrielle, 10 appels par seconde (fiche data.gouv.fr consultée le 2026-11-29).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| EMP-01 | Composants | DC-7 |
| EMP-02 | Modèle de domaine ; Persistance | DC-8 |
| EMP-03 | Traitements et interactions ; Contrats d'interface | DC-7 |
| EMP-04 | Traitements et interactions ; Performance | DC-7 |
| EMP-05 | Traitements et interactions ; D8 | DC-8 |
| EMP-06 | D8 | — |
| EMP-07 | Sécurité et isolation | — |
| EMP-08 | Traitements et interactions ; D9 | DC-7 |
| EMP-09 | Sécurité et isolation ; Observabilité | — |
| ABO-12 | Contrats d'interface | DC-7 |

## Objectifs et non-objectifs

**Objectifs :**
- suivre l'évolution d'un métier sur un territoire de France à partir des seuls chiffres officiels ;
- ne jamais révéler qu'une personne s'intéresse au marché de l'emploi.

**Non-objectifs :**
- offres d'emploi et employeurs (M2, M3) ; territoires étrangers ; courriel ; événements emploi.

## Composants impactés, responsabilités et frontières

**DC-7 — Type : C4, diagramme de composants. Question : quels modules participent au suivi et à la restitution d'un baromètre ? Statut : cible. Exigences : EMP-01, EMP-03, EMP-04, EMP-08, ABO-12.**

```mermaid
flowchart LR
    UI["IHM : Découvrir, vignette de baromètre"] -->|"métiers, suivi"| API["api : BarometresResource"]
    UI -->|"GET /api/v1/me/actualites"| ACTU["api : ActualitesResource"]
    API --> ROME["emploi : ReferentielMetiers"]
    API --> SUB["workspace : SubscriptionService"]
    ACTU --> SA["api : SignauxAbonnements"]
    SA --> IND["emploi : IndicateursMarche"]
    TACHE["tâche planifiée"] --> COL["emploi : CollecteIndicateurs"]
    COL --> FT["ingestion : ClientMarcheTravail"]
    COL --> IND
    DIG["alerting : digests"] -.->|"exclut le profil emploi"| SA
```

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `ingestion` — `ClientMarcheTravail` | jeton d'accès, appels aux sept ressources, débit borné, santé | journaliser un métier ou un territoire | nouveau |
| `emploi` — `ReferentielMetiers` | copie versionnée du ROME, recherche par intitulé ou appellation | — | nouveau module |
| `emploi` — `CollecteIndicateurs` | collecter une fois par couple suivi ; conserver chaque publication | restituer à un compte | nouveau |
| `emploi` — `IndicateursMarche` | dernière publication et période précédente comparable | calculer une statistique propre | nouveau |
| `workspace` — `SubscriptionService` | accepter `BAROMETRE` dans un abonnement personnel ; refus pour une équipe | interpréter un baromètre | modifié |
| `api` — `BarometresResource` | recherche de métiers, vignettes, suivre, ne plus suivre | — | nouveau |
| `api` — `SignauxAbonnements`, `ActualitesResource` | déplier `BAROMETRE` ; restituer la rubrique « Marché du travail » dans « Actualités », thème « Emploi » | restituer un baromètre dans « Ma veille » (PRF-21) | modifié |
| `alerting` | exclure les éléments du profil `emploi` des digests et alertes | — | modifié |
| IHM | choix du métier et du territoire, vignette, mention France Travail | — | nouveau |

Nouvelles arêtes dans `ModuleBoundariesTest` : `emploi → catalog`, `emploi → ingestion`, `api → emploi`.

## Modèle de domaine et invariants

**DC-8 — Type : UML, diagramme de classes. Question : comment se rattachent métier, territoire, publication et abonnement ? Statut : cible. Exigences : EMP-02, EMP-05.**

```mermaid
classDiagram
    class Metier {
      codeRome
      intitule
      appellations
    }
    class Territoire {
      code : FR, REG-xx, DEP-xx
      libelle
    }
    class Publication {
      indicateur
      periode
      valeur
      unite
      publieLe
    }
    class Abonnement {
      filtre BAROMETRE
    }
    Metier "1" --> "0..*" Publication
    Territoire "1" --> "0..*" Publication
    Abonnement "0..*" --> "1" Metier
    Abonnement "0..*" --> "1" Territoire
```

- INV-8 : une publication est unique par métier, territoire, indicateur et période ; une nouvelle période n'efface pas les précédentes (EMP-04-S2).
- INV-9 : deux publications ne sont comparées que si elles ont même indicateur, même territoire et même durée de période (EMP-05).
- INV-10 : un abonnement `BAROMETRE` est toujours `PERSONAL` et désigne un territoire de France (EMP-03, ABO-12).

## Traitements et interactions

- Suivre : `BarometresResource` vérifie métier et territoire, crée l'abonnement `PERSONAL` et active le profil `emploi` (même enchaînement que SUJ-03).
- Collecte : la tâche planifiée obtient les couples suivis par une fonction privilégiée qui ne renvoie que des couples métier-territoire, appelle les sept ressources pour chacun, enregistre les nouvelles périodes. Fréquence hebdomadaire, suffisante pour une publication trimestrielle.
- Restitution : un élément par baromètre et par nouvelle publication, avec la valeur de la période précédente comparable (INV-9) ; regroupement avec motifs selon SUJ-10.
- Diffusion : les digests et alertes ignorent tout élément dont le motif est un abonnement `BAROMETRE` ; les notifications du poste ne le reçoivent pas (D9).

## États et transitions

Non applicable — une publication n'évolue pas ; une correction de France Travail remplace la valeur de la même période et garde la date de correction.

## Contrats d'interface

| Opération | Entrée | Sortie | Erreurs |
|---|---|---|---|
| `GET /api/v1/emploi/metiers` | `q` (2 caractères au moins), `page`, `size` | `{items, page, size, total}` ; un item : `codeRome`, `intitule`, `appellation` | 401 ; 400 |
| `GET /api/v1/emploi/territoires` | `q` | régions et départements de France, et `FR` | 401 |
| `POST /api/v1/emploi/barometres` | `{codeRome, territoire}` | 201 ou 200 si déjà suivi ; vignette avec `comptes` (absent sous 5) | 401 ; 400 métier ou territoire inconnu, territoire hors de France |
| `DELETE /api/v1/emploi/barometres/{codeRome}:{territoire}` | — | 204, y compris sans suivi | 401 |
| `POST /api/v1/subscriptions` | filtre `{"type":"BAROMETRE","value":"<code>:<territoire>"}` | inchangé | 400 (ABO-12) |

Les éléments d'« Actualités » (`GET /api/v1/me/actualites`) portent `indicateurs` (valeur, unité, période, valeur précédente) et `attribution: France Travail`. Contrat ajouté à `argos-ui/src/api/openapi.json`.

## Persistance et intégrité

- Migration Flyway : tables `rome_metier`, `rome_appellation` (version du référentiel), `emploi_publication` (unicité INV-8).
- Ces tables ne contiennent aucune donnée de compte ; seuls les abonnements sont sous RLS.
- Conservation : publications gardées deux ans pour permettre la comparaison annuelle ; règle déclarée par le module (DATA-0056, Accepté).

## Transactions, concurrence et idempotence

- Suivre : unicité par compte, métier et territoire ; second suivi renvoie 200.
- Collecte rejouée : aucune écriture sans nouvelle période (unicité).

## Sécurité et isolation

- Abonnements `PERSONAL` sous RLS, absents des vues d'administration d'espace (EMP-09-S1).
- Couples à collecter et nombre de personnes : fonctions `SECURITY DEFINER` qui ne renvoient que des couples ou des totaux, seuil de 5 appliqué en base (EMP-07).
- Journaux : aucun code ROME ni territoire associé à un compte ; la collecte journalise des totaux (EMP-09-S2).
- Identifiants de l'API France Travail : secret de configuration.
- Aucune donnée de demandeur d'emploi ; France Travail Connect écarté.

## Gestion des erreurs et reprise

- API indisponible ou jeton refusé : publications connues conservées, santé de la source en erreur, nouvel essai au passage suivant.
- Couple sans donnée publiée (secret statistique, petit effectif) : la vignette l'indique « aucune donnée publiée pour ce territoire » au lieu d'un zéro.

## Observabilité

- Nombre de couples collectés, de publications nouvelles, durée ; aucun lien avec un compte.
- Fraîcheur des indicateurs dans l'état des sources.

## Performance et stratégie de mesure

- Sept appels par couple suivi et par passage, sous la limite de 10 appels par seconde ; pour 300 couples, environ 3,5 minutes par semaine.
- « Actualités » : une requête de plus pour les publications des baromètres suivis ; « Ma veille », que ces éléments ne composent pas, garde la cible PRF-07.

## Compatibilité, migration et retour arrière

1. Migration additive ; aucune donnée existante modifiée.
2. Retour arrière : retirer le profil et la page ; les abonnements `BAROMETRE` restants ne retiennent plus rien.

## Décisions, alternatives et compromis

### D8 — Indicateurs officiels seulement

Argos ne collecte pas d'offres dans ce lot ; tout chiffre restitué vient de France Travail, avec sa période et son territoire. Calculer des tendances à partir d'un échantillon d'annonces donnerait une fausse précision. Détail : ARCH-0046.

### D9 — Exclusion des canaux de diffusion

Décision DM-5 : un courriel ou une notification système peut être vu par un tiers (messagerie professionnelle, écran partagé). Le profil `emploi` reste donc dans l'application, dans « Actualités » (thème « Emploi », PRF-21). L'exclusion est portée par le motif de l'élément, pour qu'un élément aussi retenu par un autre abonnement ne fuie pas par lui.

## Risques

- Fermeture ou restriction de l'API Marché du travail, comme l'API Offres → publications conservées, vignettes marquées « source indisponible ».
- Territoires trop fins sans données → message explicite, pas de zéro.

## Écarts code / tests / specs / documentation

- Aucun connecteur France Travail ni profil `emploi` n'existe.
- Le client desktop 0.3.0 publié embarque une IHM qui ignore le champ `etat` de `BarometreVue` : un baromètre suspendu y paraît « Suivi », son bouton fait « Ne plus suivre », et sa reprise passe par « Abonnements ». Accepté sans code ; la prochaine version du desktop embarque l'IHM à jour (G-Q84). [DÉCISION] porteur du projet, 2026-12-10
- La vignette d'un suivi suspendu n'a qu'un bouton, « Reprendre le suivi » : arrêter ce suivi passe par sa reprise ou par « Abonnements » (G-Q85). [DÉCISION] porteur du projet, 2026-12-10

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| EMP-01-S1 | intégration, composant | `ActualitesParThemeTest` étendu et test du filtre de la page « Actualités » | à écrire |
| EMP-02-S1 | intégration | `ReferentielMetiersTest` | à écrire |
| EMP-03-S1 à S4 | intégration | `BarometresResourceTest` | à écrire |
| EMP-04-S1 à S3 | intégration | `CollecteIndicateursTest` (API simulée, comptage des appels) | à écrire |
| EMP-05-S1, S2 | intégration | `IndicateursMarcheTest` ; `ActualitesParThemeTest` étendu | à écrire |
| EMP-06-S1 | intégration | `IndicateursMarcheTest` | à écrire |
| EMP-07-S1 | intégration | `BarometresResourceTest` (seuil en base) | à écrire |
| EMP-08-S1 | intégration | test des digests du module `alerting` | à écrire |
| EMP-09-S1, S2 | intégration | `SubscriptionTest` ; test de capture des journaux | à écrire |
| ABO-12-S1 à S4 | intégration | `SubscriptionTest` | à écrire |

## Documentation durable impactée

- Nouvelle fiche profil-emploi.md (à créer) ; registre des capacités de `/docs/specifications/README.md`.
- `/docs/specifications/abonnements-veille.md` (filtre `BAROMETRE`) ; `/docs/specifications/alertes-digests.md` (exclusion du profil).
- `/docs/architecture/arc42/05-vue-blocs.md` (module `emploi`) ; inventaire des diagrammes (DC-7, DC-8).
- Guide d'exploitation : demande d'accès francetravail.io, secrets.
- ARCH-0046 et index.

## Questions ouvertes

- Q-1 à Q-3 de la proposition.
