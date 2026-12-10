# Conception : enrichir « Ma veille »

**Niveau de conception** : complète — données nouvelles, composition modifiée, performance à mesurer.

## Contexte technique

- [EXISTANT] `CompositionVeille` compose l'union des avis impactants, des avis d'abonnements personnels et des fiches validées, triée par date ; le contenu d'un avis n'est lu que pour la page demandée.
- [EXISTANT] Le signal porte `summary` (texte de la source, balisé) et `affected` (paquets, plages, versions corrigées) : `SignalQueries.SignalView`.
- [EXISTANT] Les actualités (`actualite`, texte compris) et leurs sources se lisent sous RLS ; `/api/v1/veille-web` offre un résumé extractif et un résumé IA à la demande.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| PRF-11, PRF-12 | Composants ; Contrats | DC-1 |
| PRF-13, PRF-14 | Contrats ; Performance | DC-1 |
| WEB-08 | Persistance ; Sécurité | — |
| IAG-06 | Traitements | DC-1 |
| AFF-06, AFF-07 | Composants | — |

## Objectifs et non-objectifs

**Objectifs :** une page de veille lisible sans ouvrir la source ; aucune attente du modèle à l'affichage ; contrat compatible.

**Non-objectifs :** traduire les faits ; détecter la langue ; classer automatiquement les sources.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `API & Security` (veille) | joindre les faits et l'ordre demandé à « Ma veille » ; lire les actualités par thème pour « Actualités » (`ActualitesResource`, livré par `regrouper-navigation-et-actualites`) | écrire les tables d'autrui ; appeler le modèle dans la requête ; mêler une actualité à « Ma veille » | modifié |
| `signal` (web) | thème d'une source ; lecture paginée des actualités pour « Actualités » | décider d'un impact | modifié |
| `ai` | produire et conserver les résumés en arrière-plan | recevoir une donnée `CONFIDENTIAL` ou `RESTRICTED` | modifié |
| `workspace` | préférences de contenu et de présentation | accorder un droit | modifié |
| `argos-ui`, couche contenu | construire les faits, le menu et les mentions | calculer un impact | modifié |
| `argos-ui`, couche mises en page | présenter ; composition de `gazette` | appeler l'API ; réordonner | modifié |

## Modèle de domaine et invariants

- INV-1 : un élément paraît dans « Ma veille » ou dans « Actualités », jamais dans les deux (PRF-21), et une fois, dans un seul thème d'« Actualités ».
- INV-2 : le total d'un thème est le nombre d'éléments atteignables par ses pages ; le total par priorité est celui de PRF-10.
- INV-3 : un résumé IA ne remplace jamais un fait.
- INV-4 : une action sur un paquet n'existe que si un projet visible l'utilise et si la source donne une version corrigée pour tout ce qu'elle en déclare touché. Elle demande la mise à jour si la règle de corrélation établit qu'une version utilisée est touchée ; à défaut, la vérification de la version si cette règle ne peut pas conclure pour l'une d'elles ; aucune action si toutes les versions utilisées sont hors d'atteinte.

## Traitements et interactions

### DC-1 — Une page de veille avec résumés

Question : comment la page paraît-elle sans attendre le modèle ? Type : séquence. État : cible. Exigences : PRF-11, PRF-12, IAG-06.

```mermaid
sequenceDiagram
    participant IHM as argos-ui
    participant API as API veille
    participant BD as PostgreSQL
    participant IA as module ai
    IHM->>API: GET /api/v1/me/veille ou GET /api/v1/me/actualites (ordre ou theme, page)
    API->>BD: éléments de la page, faits, résumés déjà produits
    API-->>IHM: page, thèmes et totaux
    alt résumé demandé et absent
        API-)IA: demande asynchrone
        IA->>IA: quotas puis modèle local
        IA->>BD: résumé conservé, ou issue de refus journalisée
    end
```

La réponse part avant tout appel au modèle ; le résumé paraît à une consultation suivante.

## États et transitions

Non applicable — aucun cycle de vie nouveau : un résumé existe ou n'existe pas.

## Contrats d'interface

| Élément | Valeur |
|---|---|
| `GET /api/v1/me/veille` | paramètre facultatif `ordre` (`date`, défaut ; `priorite`) ; réponse enrichie, par élément, de `faits`, `resume`, `mentionIa` |
| `GET /api/v1/me/actualites` et `GET /api/v1/me/actualites/themes` | paramètre `theme` ; livrés par `regrouper-navigation-et-actualites` (PRF-20) ; `faits`, `resume` et `mentionIa` des actualités s'y ajoutent |
| Types d'élément | `ACTUALITE` ne s'ajoute pas à `AVIS_SECURITE` et `FICHE_REGLEMENTAIRE` dans `GET /api/v1/me/veille` : une actualité relève d'« Actualités » (PRF-21) |
| `PUT /api/v1/preferences/contenu` (contenu) et `PUT /api/v1/preferences/presentation` (présentation) | `contenu` : `FAITS` (défaut) ou `FAITS_ET_RESUME` ; `presentation` : `DATE` (défaut, PRF-09) ou `PRIORITE` (PRF-14) ; [DÉCISION] porteur, 2026-12-08 (question Q-10 de la proposition, `THEMES` n'ayant plus d'objet pour « Ma veille ») |
| `PATCH /api/v1/veille-web/sources/{id}` | `theme` ; 400, 403, 404 selon WEB-08 |
| Compatibilité | sans paramètre, ordre et pagination de PRF-09 ; champs ajoutés seulement |

Les formes exactes sont fixées par `argos-ui/src/api/openapi.json`, généré par le serveur.

## Persistance et intégrité

- `source_web.theme` : texte facultatif, borné.
- `workspace_preference_utilisateur` : deux colonnes avec valeur par défaut.
- Résumés produits : table du module `ai`, clé (nature, élément, version du prompt), politique RLS alignée sur l'élément, règle de conservation déclarée.
- Numéros de migration : à réserver avec `node .claude/scripts/numeros-libres.mjs` au démarrage de chaque tranche.

## Transactions, concurrence et idempotence

La demande de résumé est idempotente par sa clé : deux consultations simultanées produisent au plus un résumé conservé. Aucun appel au modèle transaction ouverte.

## Sécurité et isolation

- Actualités lues sous RLS ; membre d'espace ou propriétaire seulement (PRF-12-S2).
- Textes de source échappés, jamais en HTML (WEB-04, PRF-11-S4).
- Seule la passerelle appelle le modèle ; matrices de rôles et d'isolation complétées pour chaque opération ajoutée.

## Gestion des erreurs et reprise

Refus de quota, IA inactive ou panne : faits seuls, issue journalisée, nouvelle demande à une consultation ultérieure.

## Observabilité

Appels tracés par la passerelle (IAG-01) ; compteurs des résumés produits, refusés et en échec.

## Performance et stratégie de mesure

La cible est celle de PRF-07. Elle est mesurée de nouveau, sur le jeu de référence, pour « Ma veille » avec ordre par priorité et pour « Actualités » avec lecture par thème et totaux par thème : l'ordre par gravité demande une lecture que la composition par date ne fait pas, et la politique RLS se paie par ligne lue.

## Compatibilité, migration et retour arrière

Migrations additives. Un retour à l'image précédente ignore les colonnes et la table ajoutées. Le client desktop publié embarque son IHM : il ne reçoit aucune actualité dans `GET /api/v1/me/veille` et n'a pas la page « Actualités » avant sa mise à jour.

## Décisions, alternatives et compromis

### D1 — Résumés produits en arrière-plan et conservés

- **Statut** : [PROPOSITION]
- **Choix** : la page ne déclenche qu'une demande asynchrone.
- **Justification** : le modèle local est lent et soumis à quotas.
- **Alternatives écartées** : appel pendant la requête — attente et délai dépassé ; résumé à la collecte — consomme les quotas pour des éléments jamais lus.
- **Compromis** : le premier affichage n'a pas de résumé.
- **ADR** : ADR-0029 ; non : décision locale

### D2 — Ordre par défaut de l'API inchangé

- **Statut** : [PROPOSITION]
- **Choix** : la présentation choisie pour « Ma veille » est traduite par l'IHM en paramètre `ordre` ; le thème d'« Actualités » vient de l'adresse de la page (`?theme=`).
- **Justification** : aucun client existant ne change de comportement.
- **Alternatives écartées** : le serveur applique la préférence en silence — contrat implicite.
- **Compromis** : l'IHM lit la préférence avant la page.
- **ADR** : non : décision locale

### D3 — Bornes des faits en configuration

- **Statut** : [DÉCISION] porteur, 2026-12-04
- **Choix** : extrait de 400 caractères, 5 paquets détaillés ; par paquet, 10 versions énumérées, 10 intervalles et 10 versions corrigées (`argos.veille.faits.*`).
- **Justification** : une page reste lisible quand un avis touche des dizaines de paquets ou des centaines de versions.
- **Alternatives écartées** : tout montrer — vignettes interminables.
- **Compromis** : la liste complète se lit à la source.
- **ADR** : non : décision locale

### D4 — Texte de source réduit par le serveur

- **Statut** : [DÉCISION] porteur, 2026-12-04
- **Choix** : le texte d'un avis est lu comme du Markdown CommonMark, format du champ `details` d'OSV, avec la bibliothèque `commonmark` (`TexteSansBalisage`) : titres, emphase, listes à puces et liens web deviennent du texte ; le code et le HTML restent écrits tels quels. La source est recopiée quand un signe peut porter du sens : lien dont la cible n'est pas une adresse web, renvoi numéroté, emphase par soulignés ou au milieu d'un mot, comparaison de versions en tête de ligne, numéros de liste. Un texte officiel, déjà brut, n'est que coupé. L'IHM échappe l'extrait. L'action est rédigée par le serveur, les versions sont mises en phrases par l'IHM.
- **Justification** : un analyseur conforme à la norme ne prend pas la mention d'une balise pour du balisage ; tous les clients reçoivent le même texte, borné.
- **Alternatives écartées** : réduction par motifs propre à ARGOS — elle altère des faits (nombres, charges d'attaque, mentions de balises) ; texte recopié tel quel — signes Markdown et adresses dans les vignettes ; rendu du balisage — contraire à PRF-11-S4.
- **Compromis** : une dépendance de plus (BSD-2-Clause) ; un avis rédigé en HTML montre ses balises ; hors code, ce que CommonMark lit comme mise en forme disparaît, comme à la source.
- **ADR** : non : décision locale

### D5 — Finitions de la composition de la gazette

- **Statut** : [DÉCISION] porteur, 2026-12-09
- **Choix** : chaque colonne garde la hauteur de son contenu ; la première colonne de chaque ligne n'a pas de filet vertical et s'aligne sur la une ; l'encadré de la une prend la hauteur de son contenu. Colonnes de largeurs 1,6 / 1 / 1 dès 64 rem de conteneur, 1,4 / 1 dès 36 rem, une colonne en dessous (proportions et captures de la première composition approuvées le 2026-12-09 ; captures des finitions `gazette-320.png`, `gazette-768.png`, `gazette-1280.png` et `gazette-1920.png` approuvées par le porteur le 2026-12-09). La lettrine de la une ouvre le résumé quand il est affiché, après les faits qui restent sans lettrine ; en contenu « faits seuls », la une n'a pas de lettrine.
- **Justification** : une page de journal n'étire pas ses colonnes ; pas de grand blanc sous un élément court.
- **Alternatives écartées** : lignes de hauteur égale ; filet sur toutes les colonnes ; encadré étiré à la hauteur du texte voisin.
- **Compromis** : le filet d'une colonne s'arrête avec son contenu.
- **ADR** : non : décision locale

## Risques

- [Quotas : 100 résumés par espace et par jour, 1 000 pour l'instance (IAG-03)] → faits toujours affichés.
- [Qualité d'un résumé en français par un petit modèle] → mention IA, faits au-dessus, modèle configurable.
- [Volume d'actualités] → pagination, mesure de performance avant livraison.

## Écarts code / tests / specs / documentation

Voir `proposal.md`, « Écarts constatés ».

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| PRF-11 (hors PRF-11-S3) | intégration, IHM | `VeilleFaitsTest`, `FaitsSourceTest`, `ExtraitSourceTest`, tests d'`argos-ui` | réussie le 2026-12-04 (matrice de `tasks.md`) |
| PRF-11-S3, PRF-12 | intégration, IHM | `ActualitesFaitsTest`, `ActualitesParThemeTest`, vitest | réussie le 2026-12-09 (matrice de `tasks.md`) |
| PRF-13, PRF-14 | intégration, IHM, E2E | tests Quarkus, vitest, `e2e/tests/veille.spec.ts` (« Ma veille »), `e2e/tests/actualites.spec.ts` (« Actualités ») ; PRF-13-S2 déjà couvert par `ActualitesParThemeTest` (livré par `regrouper-navigation-et-actualites`) | à écrire |
| WEB-08 | intégration, matrices de rôles et d'isolation | tests Quarkus | à écrire |
| IAG-06 | intégration avec modèle simulé, IHM | `ProductionResumesTest`, `ResumesVeilleTest`, vitest | réussie le 2026-12-09 (matrice de `tasks.md`) |
| AFF-06 | IHM | `argos-ui/tests/vues/actualites.spec.ts` | réussie le 2026-12-09 |
| AFF-07 | IHM, banc d'accessibilité | `mises-en-page.test.mjs`, `e2e/accessibilite/composition-gazette.spec.ts` | réussie le 2026-12-09 pour le banc (matrice de `tasks.md`) ; captures approuvées par le porteur le 2026-12-09 |

## Documentation durable impactée

- Fiches `profils-veille`, `veille-rss-web`, `passerelle-ia`, `affichage-personnalise`, `docs/specifications/README.md`
- arc42 §5, §6, §8 ; inventaire des diagrammes ; `docs/deploiement/` pour l'activation de l'IA

## Complément de la règle d'action

L'action de PRF-11 est rédigée par `impact.ActionMiseAJour`. Tant qu'un avis modifié attend sa recorrélation, la consigne suit l'impact enregistré, de sorte qu'elle reste cohérente avec le niveau affiché ; l'exigence de PRF-11 n'est pas modifiée [DÉCISION — porteur du projet, 2026-12-05 ; Q-1 de [`ranger-regles-dans-modules-metier`](/openspec/changes/archive/2026-12-09-ranger-regles-dans-modules-metier/proposal.md)].

## Questions ouvertes

Voir `proposal.md`, Q-2 et Q-3 : valeurs de configuration, sans effet sur l'approche.
