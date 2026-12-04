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
| `API & Security` (veille) | joindre faits, actualités, thèmes et ordre demandé | écrire les tables d'autrui ; appeler le modèle dans la requête | modifié |
| `signal` (web) | thème d'une source ; lecture paginée des actualités pour la veille | décider d'un impact | modifié |
| `ai` | produire et conserver les résumés en arrière-plan | recevoir une donnée `CONFIDENTIAL` ou `RESTRICTED` | modifié |
| `workspace` | préférences de contenu et de présentation | accorder un droit | modifié |
| `argos-ui`, couche contenu | construire les faits, le menu et les mentions | calculer un impact | modifié |
| `argos-ui`, couche mises en page | présenter ; composition de `gazette` | appeler l'API ; réordonner | modifié |

## Modèle de domaine et invariants

- INV-1 : un élément paraît une fois dans la veille, et dans un seul thème.
- INV-2 : le total d'un thème est le nombre d'éléments atteignables par ses pages ; le total par priorité est celui de PRF-10.
- INV-3 : un résumé IA ne remplace jamais un fait.
- INV-4 : l'action « mettre à jour » n'existe que si la source donne une version corrigée.

## Traitements et interactions

### DC-1 — Une page de veille avec résumés

Question : comment la page paraît-elle sans attendre le modèle ? Type : séquence. État : cible. Exigences : PRF-11, PRF-12, IAG-06.

```mermaid
sequenceDiagram
    participant IHM as argos-ui
    participant API as API veille
    participant BD as PostgreSQL
    participant IA as module ai
    IHM->>API: GET /api/v1/me/veille (theme ou ordre, page)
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
| `GET /api/v1/me/veille` | paramètres facultatifs `theme` et `ordre` (`date`, défaut ; `priorite`) ; réponse enrichie de `themes` et, par élément, `theme`, `faits`, `resume`, `mentionIa` |
| Types d'élément | `ACTUALITE` s'ajoute à `AVIS_SECURITE` et `FICHE_REGLEMENTAIRE` |
| `PUT /api/v1/preferences/veille` | `contenu` : `FAITS` (défaut) ou `FAITS_ET_RESUME` ; `presentation` : `THEMES` (défaut) ou `PRIORITE` |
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

La cible est celle de PRF-07. Elle est mesurée de nouveau avec actualités, ordre par priorité et totaux par thème, sur le jeu de référence : l'ordre par gravité demande une lecture que la composition par date ne fait pas, et la politique RLS se paie par ligne lue.

## Compatibilité, migration et retour arrière

Migrations additives. Un retour à l'image précédente ignore les colonnes et la table ajoutées. Le client desktop publié embarque son IHM : il reçoit les actualités et les affiche sous le libellé de type brut jusqu'à sa mise à jour.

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
- **Choix** : la présentation choisie est traduite par l'IHM en paramètres `theme` ou `ordre`.
- **Justification** : aucun client existant ne change de comportement.
- **Alternatives écartées** : le serveur applique la préférence en silence — contrat implicite.
- **Compromis** : l'IHM lit la préférence avant la page.
- **ADR** : non : décision locale

### D3 — Bornes des faits en configuration

- **Statut** : [DÉCISION] porteur, 2026-12-04
- **Choix** : extrait de 400 caractères, 5 paquets détaillés, 10 versions énumérées (`argos.veille.faits.*`).
- **Justification** : une page reste lisible quand un avis touche des dizaines de paquets ou des centaines de versions.
- **Alternatives écartées** : tout montrer — vignettes interminables.
- **Compromis** : la liste complète se lit à la source.
- **ADR** : non : décision locale

### D4 — Texte de source réduit par le serveur

- **Statut** : [PROPOSITION]
- **Choix** : le serveur retire le balisage HTML et Markdown (`ExtraitSource`, jsoup) ; un code cité reste du texte ; l'IHM échappe l'extrait. L'action est rédigée par le serveur, les versions touchées sont mises en phrases par l'IHM.
- **Justification** : tous les clients reçoivent le même texte, borné.
- **Alternatives écartées** : dépendance d'analyse Markdown — une bibliothèque de plus pour un extrait ; rendu du balisage — contraire à PRF-11-S4.
- **Compromis** : une balise non fermée hors d'un code cité tronque l'extrait.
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
| PRF-11 à PRF-14 | intégration, IHM, E2E | tests Quarkus, vitest, `e2e/tests/veille.spec.ts` | à écrire |
| WEB-08 | intégration, matrices de rôles et d'isolation | tests Quarkus | à écrire |
| IAG-06 | intégration avec modèle simulé | tests Quarkus | à écrire |
| AFF-06, AFF-07 | IHM, banc d'accessibilité | `mises-en-page.test.mjs`, `e2e/accessibilite/` | à écrire |

## Documentation durable impactée

- Fiches `profils-veille`, `veille-rss-web`, `passerelle-ia`, `affichage-personnalise`, `docs/specifications/README.md`
- arc42 §5, §6, §8 ; inventaire des diagrammes ; `docs/deploiement/` pour l'activation de l'IA

## Questions ouvertes

Voir `proposal.md`, Q-2 et Q-3 : valeurs de configuration, sans effet sur l'approche.
