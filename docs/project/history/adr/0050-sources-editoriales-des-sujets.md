---
id: ADR-0050
title: "Collecter les sources éditoriales des sujets comme sources web du catalogue"
domain: architecture
rules: false
---

# ADR-0050 — Collecter les sources éditoriales des sujets comme sources web du catalogue

> **Archivé le 2026-12-19** (consolidation du registre, changement `consolider-registre-adr`). Reclassé : les exigences de `openspec/specs/catalogue-sujets/spec.md` portent la décision. Ce document est conservé pour l'historique ; Archgate ne le lit plus.

- **Statut** : Accepté
- **Date** : 2026-12-11 (proposition et acceptation)
- **Décideurs** : porteur du projet (décision Q-3 du 2026-12-10 : concevoir et brancher la collecte des sources éditoriales des sujets ; acceptation du 2026-12-11)
- **Précise** : [ADR-0044](0044-catalogue-de-sujets-suivables.md) (catalogue de sujets suivables), [ADR-0028](../../../architecture/adr/BE-0028-collecteur-veille-web-integre.md) (collecteur de veille web intégré)
- **Remplace** : —
- **Remplacé par** : —

## Contexte

- Une fiche de sujet déclare des critères ; son critère `sources` désigne des connecteurs de signaux (par exemple `OSV`), comparés à la colonne `signal.source` ([`SignalQueries`](/argos-server/src/main/java/io/argos/signal/SignalQueries.java)). Un blog ou un flux officiel de sujet n'a pas d'identifiant de ce genre (question Q-3 du changement [`suivre-des-sujets`](/openspec/changes/archive/2026-12-11-suivre-des-sujets/proposal.md)).
- Les sources web (flux RSS ou Atom, pages surveillées) existent et sont collectées par le serveur (ADR-0028) : récupération bornée, contrôle des adresses à chaque redirection, texte brut, déduplication, état `EN_ERREUR`. Chacune appartient à un espace ou à un compte (`source_web`), et la RLS n'en montre les actualités qu'à ce périmètre (ADR-0016).
- PRF-21 range les articles web dans « Actualités », jamais dans « Ma veille ».
- Les conditions de réutilisation des sources candidates du lot 1 sont lues le 2026-12-09 ([réserve](/openspec/changes/archive/2026-12-11-suivre-des-sujets/catalogue-reserve.md#sources-éditoriales-candidates-q-2)) : le blog Quarkus est sous CC BY 3.0 ; le blog Python Insider sous CC BY-NC-SA 3.0, licence non commerciale à partage à l'identique, hors des licences permissives que le projet admet sans décision du porteur (ADR-0021, ADR-0025) ; les conditions de l'OpenJS Foundation pour `node-js` sont introuvables ou ambiguës. La conception et le branchement de leur collecte sont une décision du porteur ([DÉCISION], 2026-12-10).

## Critères de décision

1. Une source éditoriale n'est lue que par les comptes qui suivent un de ses sujets, sous la même règle de visibilité en base pour toutes les lectures (page, thèmes, détail, résumés).
2. Les garde-fous de la collecte web (SSRF, taille, délai, contenu non fiable) s'appliquent sans copie.
3. Une source est collectée une fois pour toute l'instance, pas une fois par abonné.
4. L'exploitant seul publie une source, par le catalogue versionné (D-1).
5. Aucune donnée d'un espace ou d'un compte n'est exposée à un autre.

## Options considérées

### Option A — Source web de portée `CATALOGUE`, visible des abonnés aux sujets qui la déclarent

- avantages : critères 1 à 5 ; « Actualités », thèmes, détail et résumés réutilisés sans changement de lecture ;
- inconvénients : la règle des abonnements actifs (`SubscriptionService.activeFor`) est réécrite dans une fonction SQL ; troisième périmètre d'actualités ;
- risques : écart entre la fonction SQL et la règle Java, couvert par des tests qui fixent les mêmes cas des deux côtés (abonnement personnel, d'équipe, renoncement, suspension) ;
- coûts/complexité : moyens (migration, synchronisation au démarrage, validateur).

### Option B — Connecteur de signaux par source éditoriale

- avantages : critère `sources` inchangé ;
- inconvénients : un article deviendrait un signal, donc un élément de « Ma veille », de la corrélation et des alertes, contraire à PRF-21 ; collecte de flux à réécrire hors du collecteur web ;
- risques : bruit dans la corrélation et les alertes ;
- coûts/complexité : élevés.

### Option C — Source web de portée `CATALOGUE` lisible de tous les comptes, filtrée par l'application

- avantages : aucune règle d'abonnement en SQL ;
- inconvénients : chaque lecture (page, thèmes, détail, résumés) doit filtrer elle-même ; un oubli montre des articles non suivis ;
- risques : écart entre lectures ;
- coûts/complexité : moyens, répartis sur plusieurs lectures.

## Décision

**Option A proposée.** Le catalogue `catalog/sources-editoriales.json` déclare chaque source éditoriale : identifiant, libellé avec son attribution et sa licence, adresse du flux, et un indicateur `active` ; seule une source sous licence permissive, ou admise par le porteur, est active. Une fiche de sujet la désigne par son critère `sourcesEditoriales`. Le validateur refuse une source inconnue, une adresse qui n'est pas `https`, et une source déclarée par deux fiches (aucune règle de sélection ne s'applique encore aux actualités). Au démarrage, le serveur synchronise une source web de portée `CATALOGUE` par source active désignée par une fiche publiée, avec la liste de ces fiches ; les autres sources du catalogue sont supprimées. Le collecteur web les collecte comme les autres. Leurs actualités forment un périmètre sans espace ni propriétaire. En base, une source du catalogue est lisible du compte courant si l'un de ses sujets est désigné par un abonnement actif qui s'applique à lui ; ses actualités suivent la règle de citation existante. `argos_app` ne crée, ne modifie ni ne supprime une source du catalogue.

## Conséquences sur les droits

Un abonnement n'accorde aucun droit (ABO-05) : les articles d'une source éditoriale sont des contenus publics externes, et la condition d'abonnement de la politique de lecture les sélectionne par pertinence. Elle ne rend lisible aucune donnée d'un espace ni d'un compte : une source du catalogue n'en porte aucune, et ses actualités n'ont ni espace ni propriétaire.

## Conséquences positives

- suivre `quarkus` remplit « Actualités » des articles de son blog officiel ; une autre source s'active par le catalogue, sans code ;
- un article n'est collecté et stocké qu'une fois pour l'instance ;
- les sources d'espace et personnelles gardent leurs règles.

## Conséquences négatives

- la règle des abonnements actifs existe en Java et en SQL ;
- une source ajoutée ou retirée demande une nouvelle version d'Argos ;
- une source partagée entre deux sujets reste refusée tant qu'aucune règle de sélection ne s'applique aux actualités.

## Conséquences neutres / compromis

- Une source du catalogue n'apparaît pas dans la gestion des sources web d'un compte ou d'un espace.
- Les sources éditoriales ne comptent pas dans l'activité sur 30 jours d'un sujet (SUJ-06), qui reste celle des signaux et des échéances.

## Méthode de validation

- tests : validateur du catalogue des sources, synchronisation, source inactive, collecte d'un flux simulé, visibilité en base sous `argos_app` (abonné, non-abonné, abonnement d'équipe, renoncement, abonnement suspendu, sujet retiré), isolement entre espaces, migration sur base remplie ;
- performance : plan de la lecture d'« Actualités » sous RLS sur un volume significatif, la fonction `argos_sujets_suivis()` évaluée une fois par requête ;
- revue sécurité : fonction `SECURITY DEFINER`, politiques modifiées, adresse sortante ;
- critères d'acceptation : scénarios SUJ-12 de la [spec `catalogue-sujets`](/openspec/specs/catalogue-sujets/spec.md).

## Traçabilité

- **Exigences** : SUJ-12, PRF-21 ([spec `catalogue-sujets`](/openspec/specs/catalogue-sujets/spec.md))
- **Scénarios qualité** : PRF-07 (latence de « Ma veille ») inchangé ; lecture d'« Actualités » sous RLS
- **Diagrammes** : DC-4 ([conception du changement](/openspec/changes/archive/2026-12-11-suivre-des-sujets/design.md))
- **Fiche et guide** : fiche [`catalogue-sujets`](../../../specifications/catalogue-sujets.md), [guide d'exploitation des fiches](../../../user/deploiement/fiches-de-sujets.md)
- **Tickets/PR** : Non déterminé
- **Fichiers source** : `argos-server/src/main/resources/catalog/sources-editoriales.json`, `argos-server/src/main/resources/db/migration/V55__sources_editoriales_des_sujets.sql`

## Notes

Mise en œuvre au 2026-12-11 : le code applique cette décision (catalogue des sources, migration V55, synchronisation au démarrage, collecte et lecture sous RLS) ; les preuves sont dans le groupe 10 des [tâches](/openspec/changes/archive/2026-12-11-suivre-des-sujets/tasks.md) et dans la fiche [`catalogue-sujets`](../../../specifications/catalogue-sujets.md). La source de `python` reste déclarée inactive : le porteur du projet ne l'active pas, sa licence CC BY-NC-SA 3.0 n'étant pas permissive (Q-23, 2026-12-11).
