# Inventaire des diagrammes ARGOS

Tous les diagrammes d’architecture sont écrits en **Mermaid** et versionnés directement dans les fichiers Markdown qui les expliquent. Ce dossier sert d’index ; aucune image binaire n’est la source de vérité.

## Convention visuelle

Les vues utilisent des stéréotypes explicites dans les libellés :

- `«Person»`
- `«Software System»`
- `«Container»`
- `«Component»`
- `«interface»`
- `«adapter»`
- `«node»`
- `«database»`
- `«Application»` (client installé sur un poste)
- `«volume»` (volume nommé de conteneurs)
- `«dossier»` (répertoire du serveur)
- `«artifact»` (fichier ou secret conservé hors du système décrit)

Chaque relation doit porter une action et le protocole lorsqu’il est architecturalement significatif.

## Inventaire

| ID | Type | Portée | Source |
|---|---|---|---|
| D-01 | C4 Context | ARGOS et systèmes externes | `arc42/03-contexte-perimetre.md` |
| D-02 | UML-style composants | style ports/adapters | `arc42/04-strategie-solution.md` |
| D-03 | C4 Container | ARGOS | `arc42/05-vue-blocs.md` |
| D-04 | C4 Component | ARGOS Backend | `arc42/05-vue-blocs.md` |
| D-05 | UML classDiagram | modèle métier conceptuel | `arc42/05-vue-blocs.md` §5.7 |
| D-06 | UML sequenceDiagram | signal techno → impact projet | `arc42/06-vue-execution.md` |
| D-07 | UML sequenceDiagram | collecte planifiée de l’activité d’un projet GitHub/GitLab, report sur quota, consultation sous RLS | `arc42/06-vue-execution.md` §6.2 |
| D-08 | UML sequenceDiagram | erreur API/retry | `arc42/06-vue-execution.md` |
| D-09 | UML sequenceDiagram | redémarrage/reprise | `arc42/06-vue-execution.md` |
| D-10 | UML-style deployment | deux vues : poste de développement, serveur Synology (GEN-0026) | `arc42/07-vue-deploiement.md` §7.2 et §7.3 |
| D-11 | UML-style deployment | cible Synology (GEN-0026) : conteneurs de `compose.yaml` (Keycloak du profil `idp-local` compris), plafonds, santé et durcissement, comptes de base, accès, identité, messagerie, sauvegarde et restauration des deux bases | [`d-11-deploiement-cible.md`](d-11-deploiement-cible.md), cité en `arc42/07-vue-deploiement.md` §7.3 |
| D-12 | UML-style trust boundaries | zones de confiance, franchissements et contrôles (B1 à B15), comptes de base d'Argos et de Keycloak (SEC-0055) | [`d-12-frontieres-confiance.md`](d-12-frontieres-confiance.md), cité en `arc42/08-concepts-transverses.md` §8.3 |
| D-13 | Mermaid erDiagram | modèle physique produit par les migrations V1 à V60 du dépôt (V29, V32, V38, V39, V45 et V52 n'existent pas ; V54 ne règle que le chemin de recherche des fonctions `SECURITY DEFINER` ; V59 n'ajoute que la politique `appartenance_depart` et la fonction `argos_nom_espace_invite` ; V60 ajoute les noms normalisés d'`entite` et leurs index), en huit blocs (D-13.1 à D-13.8) | [`d-13-modele-physique.md`](d-13-modele-physique.md), cité en `arc42/08-concepts-transverses.md` §8.7 |
| D-14 | UML sequenceDiagram | authentification OIDC, autorisation et cloisonnement d’une requête | `arc42/08-concepts-transverses.md` §8.1 |
| D-15 | C4 Component | préférences d’affichage et de veille, couches contenu et mise en page de l’IHM | `arc42/05-vue-blocs.md` §5.4.1 |
| D-16 | UML sequenceDiagram | impact → alerte immédiate ou résumé périodique, e-mail et client desktop | `arc42/06-vue-execution.md` §6.1.1 |
| D-17 | UML sequenceDiagram | alerte `DESKTOP` → notification système, clic, reprise après coupure | `arc42/06-vue-execution.md` §6.1.2 |
| D-18 | UML sequenceDiagram | tâche quotidienne du radar : calendrier endoflife.date, dette de version, rappels | `arc42/08-concepts-transverses.md` §8.15 |
| D-19 | UML sequenceDiagram | texte officiel JORF → qualification, fiche, validation par l'expert, rappel ; source indisponible | `arc42/06-vue-execution.md` §6.6 |
| D-20 | flowchart | adresses de l'instance : adresse publique d'Argos, émetteur public, adresse interne du royaume, publication des ports | `arc42/07-vue-deploiement.md` §7.3 |
| D-21 | UML sequenceDiagram | import manuel d'une SBOM par l'API : contrôle de rôle, limite de débit par compte, import par `inventory`, recorrélation | `arc42/06-vue-execution.md` §6.8 |
| D-22 | UML sequenceDiagram | suggestions de l'IA sur le référentiel des standards par la tâche quotidienne du radar | `arc42/06-vue-execution.md` §6.9 |
| D-23 | UML classDiagram | hiérarchie des erreurs reconnues aux frontières : panne d'accès aux données et erreur imprévue | `arc42/08-concepts-transverses.md` §8.5 |
| D-24 | UML sequenceDiagram | import quotidien des inventaires depuis les forges et recorrélation | `arc42/06-vue-execution.md` §6.7 |
| D-25 | UML sequenceDiagram | résumé en français d'un élément de veille : lecture de la page, demande idempotente, production en arrière-plan par la passerelle IA | `arc42/06-vue-execution.md` §6.10 |

Les diagrammes de séquence de `arc42/06-vue-execution.md` (D-06 à D-09, D-16, D-17, D-19, D-21, D-22, D-24, D-25) nomment leurs participants comme les composants de la section 5.

Le collecteur RSS/Atom et web intégré (BE-0028) n'ajoute aucun diagramme d'architecture : DF-WEB-1 ([`veille-rss-web`](../../specifications/veille-rss-web.md#df-web-1--acceptation-dune-adresse)) et DC-1 du changement `collecter-veille-rss-web` décrivent l'acceptation d'une adresse et la collecte ; DF-WEB-2 ([`veille-rss-web`](../../specifications/veille-rss-web.md#df-web-2--ordre-dune-collecte-à-la-demande)) décrit l'ordre de la borne du compte, de la place d'analyse et de l'enregistrement.

La recherche plein texte et les vues enregistrées (changement `rechercher-et-filtrer`) n'ajoutent aucun diagramme d'architecture : DF-RCH-1 ([`recherche-veille`](../../specifications/recherche-veille.md#df-rch-1--une-recherche-filtrée)) décrit l'ordre des droits, des mots et des filtres.

La passerelle IA (changement `encadrer-appels-ia`, BE-0029 accepté) n'ajoute aucun diagramme d'architecture : DC-1 du changement décrit les vérifications qui précèdent et suivent un appel, DF-IAG-1 ([`passerelle-ia`](../../specifications/passerelle-ia.md#df-iag-1--un-résumé-est-il-produit-)) les cas où un élément reçoit un résumé ; les flèches `alerting`, `signal` et `impact-engine` vers `ai-gateway` figurent en arc42 §5.2.

Le profil de veille `artiste` (changement `ajouter-profil-artiste`) n'ajoute aucun diagramme d'architecture : ses composants sont décrits par le tableau de `arc42/05-vue-blocs.md` §5.4.2, DF-ART-1 ([`profil-artiste`](../../specifications/profil-artiste.md#df-art-1--un-appel-est-il-proposé-à-lartiste-)) et DC-1 du changement décrivent le rapprochement d'un appel.

La veille réglementaire (changement `suivre-veille-reglementaire`, BE-0030 accepté) ajoute D-19 ; ses composants sont décrits par le tableau de `arc42/05-vue-blocs.md` §5.4.3, DF-REG-1 ([`veille-reglementaire`](../../specifications/veille-reglementaire.md#df-reg-1--parcours-dun-texte-officiel)), DC-1 et DC-2 du changement décrivent le parcours d'un texte et le cycle de vie de son suivi.

La navigation regroupée et la page « Actualités » (changement `regrouper-navigation-et-actualites`, archivé le 2026-12-08) n'ajoutent aucun diagramme d'architecture : leurs composants sont décrits par le texte de `arc42/05-vue-blocs.md` §5.4.1 et DC-1 du changement décrit ce que montre la barre.

Les sujets suivables (changement `suivre-des-sujets`, ARCH-0060 `Accepté`) n'ajoutent aucun diagramme d'architecture : leurs composants sont décrits par le tableau de `arc42/05-vue-blocs.md` §5.4.4, DF-SUJ-1 et DF-SUJ-2 ([`catalogue-sujets`](../../specifications/catalogue-sujets.md#df-suj-1--état-dun-sujet-pour-lappelant-et-effet-du-bouton)) décrivent l'état d'une vignette et le dépliage du filtre `SUJET`, et DC-1 à DC-3 restent dans la [conception du changement](/openspec/changes/archive/2026-12-11-suivre-des-sujets/design.md).

Les entités suivies du cinéma et des séries (changement archivé `2026-12-10-suivre-des-entites-cinema`, ADR-0045 `Accepté`) n'ajoutent aucun diagramme d'architecture : leurs composants sont décrits par le tableau de `arc42/05-vue-blocs.md` §5.4.5 et leurs tables par D-13 (migration V43) ; DF-ENT-1, DF-ENT-2 et DF-ENT-3 ([`entites-suivies`](../../specifications/entites-suivies.md#df-ent-1--suivre-une-entité-avec-ses-options)) décrivent le suivi, l'état d'un événement de sortie et le rattachement d'un article, et la frontière B13 vers TMDB figure dans D-12. Les entités de la musique (changement `suivre-des-entites-musique`) ajoutent la frontière B14 vers MusicBrainz à D-12 et la migration V44 à D-13.7 ; leurs diagrammes de conception DC-5 (classes) et DC-6 (activité de la collecte) restent dans le `design.md` du changement tant qu'il n'est pas archivé. Les baromètres du marché du travail (changement `barometres-emploi`) ajoutent la frontière B15 vers France Travail à D-12.

L'enrichissement de « Ma veille » (changement `enrichir-ma-veille`, archivé le 2026-12-11) ajoute D-25 (production du résumé en français, `arc42/06-vue-execution.md` §6.10) ; ses migrations V47 à V50 figurent dans D-13 (D-13.3 pour `ia_resume`), les politiques de lecture des actualités (V48) dans la liste des politiques de D-13 et dans arc42 §8.7, et DF-IAG-2 ([`passerelle-ia`](../../specifications/passerelle-ia.md#df-iag-2--un-résumé-délément-de-veille-paraît-il-sur-la-page-)) décrit ce que l'utilisateur voit selon le contenu choisi.

Les diagrammes métier par capacité (`DF-*`) sont inventoriés dans [`../../specifications/README.md`](../../specifications/README.md#inventaire-des-diagrammes-métier) ; les diagrammes de conception propres à un changement OpenSpec (`DC-*`) restent dans son `design.md`.

## Diagrammes absents de l’inventaire

[PROPOSITION] Diagrammes qu'aucun fichier du dépôt ne porte et qui restent à écrire si le besoin se confirme :

- C4 Component focalisé `Ingestion`, si le module devient complexe ;
- C4 Component focalisé `AI Gateway` ;
- pipeline CI/CD (le workflow est `.github/workflows/integration-continue.yml`, sans diagramme) ;
- niveau C4 Code, pour des zones critiques justifiées.

[EXISTANT] L'état de traitement d'un impact est le `stateDiagram-v2` DF-COR-4 de [`correlation-impact`](../../specifications/correlation-impact.md#df-cor-4--état-de-traitement-dun-impact) ; le déploiement issu de `compose.yaml` est D-11. `IntelligenceItem` et `ProjectImpact` sont des noms du diagramme conceptuel D-05, qui n'existent pas dans le code (`argos-server/src/main`) : le cycle de vie d'un signal n'a pas de diagramme d'états, faute de colonne d'état dans la table `signal` (migrations).

## Validation CI

[EXISTANT] `node scripts/verifier-docs.mjs --rendu` (`.github/workflows/integration-continue.yml`, étape « Contrôle documentaire ») rend chaque bloc `mermaid` avec Mermaid CLI et échoue sur une erreur de rendu, vérifie les liens et les ancres Markdown, et refuse les blocs `plantuml` et `puml` (`scripts/verifier-docs.mjs`). Sans `--rendu`, le script ne rend rien. Un diagramme ne doit pas exiger la couleur pour être compris : convention de relecture, sans contrôle automatique.

## Preuve

La conformité de cet inventaire doit être contrôlée lors de chaque PR modifiant `docs/architecture/`.
