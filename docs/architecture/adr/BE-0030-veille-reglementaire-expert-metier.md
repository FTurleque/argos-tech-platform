---
id: BE-0030
title: "Veille réglementaire validée par l'expert métier, domaines propres à chaque espace et données ouvertes JORF"
domain: backend
rules: false
---

# Veille réglementaire validée par l'expert métier, domaines propres à chaque espace et données ouvertes JORF

- **Statut** : Accepté
- **Date** : 2026-11-18 (acceptation ; proposition du 2026-11-17)
- **Décideurs** : porteur du projet (acceptation du 2026-11-18)
- **Remplace** : [ADR-0018](archive/0018-veille-reglementaire-mkp.md)
- **Remplacé par** : —

## Context

- Argos est un produit ouvert à tous les publics ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md), Accepté) : le rôle de validation s'appelle « expert métier » et les domaines ne sont pas ceux d'un éditeur.
- Le porteur a tranché le 2026-11-17 (changement [`suivre-veille-reglementaire`](/openspec/changes/archive/2026-11-17-suivre-veille-reglementaire/proposal.md)) : source principale = jeux de données LEGI et JORF de la DILA sous Licence Ouverte, sans l'API PISTE de Légifrance (Q-1) ; rappels J-90, J-30 et J-7 paramétrables (Q-2) ; suivi externe GitHub et GitLab par les adapters `scm`, sans Jira (Q-3) ; aucun dictionnaire type (Q-4).
- [GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md) (double licence) impose des composants gratuits sous licence permissive ; [BE-0029](BE-0029-passerelle-ia-ollama-local.md) (Accepté) rend l'IA facultative.

### Critères de décision

1. Aucune analyse diffusée au-delà des experts avant validation humaine (PRF-06).
2. Domaines et règles de rattachement configurables par chaque espace ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)).
3. Source gratuite, réutilisable dans un produit diffusé, avec mention de la source.
4. Fonctionnement complet sans IA (mode dégradé de [BE-0029](BE-0029-passerelle-ia-ollama-local.md)).
5. Cloisonnement par espace garanti par la base ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)).

### Alternatives

- **Dictionnaire global et validation par un rôle de plateforme** — inadapté à des publics différents ; un rôle de plateforme donnerait un accès implicite aux espaces, contraire à [SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md). Avantage : configuration unique. Étudiée à la proposition du 2026-11-17.
- **Source : API PISTE de Légifrance** — conditions d'usage non vérifiées pour un produit diffusé ; compte et jeton à gérer. Avantages : recherche ciblée, données à jour. Étudiée à la proposition du 2026-11-17.

## Decision

**Domaines, dictionnaire et experts propres à chaque espace, validation par un expert du domaine, données ouvertes JORF de la DILA.** Avantages : chaque espace qualifie selon ses propres domaines ; l'expert est un membre désigné de l'espace, sans nouveau rôle global ; la RLS restreint la fiche non validée aux experts de ses domaines. Inconvénients : chaque espace construit son dictionnaire ; un espace sans expert ne valide aucune fiche.

1. Le module `reg-intel` collecte chaque jour les archives JORF de la DILA (Licence Ouverte), sans l'API PISTE. Un texte est enregistré une seule fois par identifiant officiel ; un jour manqué est repris au retour de la source.
2. Chaque espace définit ses domaines métier, leurs règles déterministes (nature, ministère, préfixe NOR, code modifié, mot-clé) et leurs experts, désignés par un administrateur parmi les membres contributeurs ou administrateurs (module `catalog`, paquetage `dictionnaire`).
3. La qualification est déterministe d'abord ; l'IA ne propose un domaine, marqué avec sa confiance, que si aucune règle ne s'applique, dans une limite par espace et par collecte.
4. La fiche (résumé, articles modifiés, dates de publication et d'effet, domaines, liens officiels) reste visible des seuls experts de ses domaines jusqu'à sa validation. Corrections et décisions sont historisées. Toute fiche rappelle qu'elle ne constitue pas un avis juridique.
5. Le suivi d'un texte suit le cycle nouveau → en analyse → sans impact / impact produit → spécifié → livré ; le passage à « spécifié » exige une demande d'évolution GitHub ou GitLab associée.
6. Les liens vers la version consolidée pointent vers Légifrance ; les archives LEGI (codes consolidés) ne sont pas lues. Les jours de rappel se règlent par espace.
7. Chaque collecte relit les trois derniers jours (`argos.reglementaire.relecture-jours`) et ne télécharge que les archives encore non lues : les archives JORF quotidiennes sont volumineuses et publiées en soirée, après le passage de la collecte du matin. Une archive publiée au-delà de cette fenêtre n'est lue que par un rejeu de l'administrateur plateforme.
8. Un jour dont les archives échouent cinq fois de suite (`argos.reglementaire.tentatives-max`) est abandonné pour ne pas bloquer les jours suivants ; il se rejoue à la demande.

Périmètre : modules `reg-intel` et `catalog` (dictionnaire), collecte JORF. Hors périmètre : API PISTE, archives LEGI, Jira.

## Do's and Don'ts

### Do
- Collecter les archives JORF de la DILA chaque jour et enregistrer un texte une seule fois par identifiant officiel.
- Définir domaines, règles et experts par espace ; désigner les experts parmi les membres contributeurs ou administrateurs.
- Qualifier par les règles déterministes d'abord ; marquer la proposition IA avec sa confiance.
- Réserver la fiche non validée aux experts de ses domaines, par la RLS.
- Historiser corrections et décisions ; rappeler sur chaque fiche qu'elle n'est pas un avis juridique.
- Mentionner la source et la date de dernière mise à jour des données sur chaque fiche (Licence Ouverte).
- Exiger une demande d'évolution GitHub ou GitLab associée pour passer à « spécifié ».
- Préparer la fiche sans résumé quand l'IA est indisponible ; l'expert le rédige.

### Don't
- Ne pas diffuser une fiche non validée hors du cercle des experts, ni par l'API, ni par le serveur MCP, ni par un rappel.
- Ne pas créer de rôle global de validation ni de dictionnaire global.
- Ne pas utiliser l'API PISTE de Légifrance.
- Ne pas laisser l'IA proposer un domaine quand une règle s'applique.
- Ne pas laisser un jour en échec bloquer les jours suivants.

## Consequences

### Positive
- Aucune fiche non validée ne sort du cercle des experts, ni par l'API, ni par le serveur MCP, ni par un rappel.
- Coût nul, aucune clé ni aucun compte externe.
- La veille fonctionne sans IA : fiche préparée sans résumé, rédigé par l'expert.

### Negative
- Une archive publiée au-delà de la fenêtre de relecture n'est lue que par un rejeu de l'administrateur plateforme.
- Un jour dont les archives échouent cinq fois de suite est abandonné jusqu'à un rejeu à la demande.
- Un espace sans dictionnaire ne reçoit aucune fiche.
- Les archives LEGI (codes consolidés) ne sont pas lues.

### Risks
- La qualité des propositions IA d'un petit modèle local reste à mesurer.
- La durée d'une collecte réelle sur le NAS reste à mesurer.

## Compliance and Enforcement

### Automated Enforcement
- Tests de contrat sur des archives JORF composées au format DILA : `argos-server/src/test/java/io/argos/ingestion/legi/LecteurJorfTest.java`, `argos-server/src/test/java/io/argos/regintel/CollecteReglementaireTest.java`.
- Tests d'intégration de la qualification, de la fiche, de la validation, de la RLS et des rappels : `argos-server/src/test/java/io/argos/chain/VeilleReglementaireTest.java` ; parcours de bout en bout : `argos-server/src/test/java/io/argos/chain/ParcoursReglementaireTest.java`.
- Aucune règle Archgate ni ArchUnit propre à ce choix.

### Manual Enforcement
- La revue vérifie les conditions de la Licence Ouverte : mention de la source et de la date de dernière mise à jour des données sur chaque fiche.
- La mesure, sur le NAS, de la durée d'une collecte réelle est à réaliser.

## References

- Exigences : REG-01 à REG-08 ([fiche `veille-reglementaire`](../../specifications/veille-reglementaire.md)) ; PRF-06 ; MCP-07
- Scénarios qualité : aucune diffusion avant validation ; fonctionnement sans IA ([BE-0029](BE-0029-passerelle-ia-ollama-local.md))
- Diagrammes : DC-1, DC-2 du changement `suivre-veille-reglementaire` ; DF-REG-1 ; arc42 §6.6
- Fichiers source : `argos-server/src/main/java/io/argos/regintel/`, `argos-server/src/main/java/io/argos/ingestion/legi/`, `argos-server/src/main/java/io/argos/catalog/dictionnaire/`, `argos-server/src/main/resources/db/migration/V16__veille_reglementaire.sql`
- Remplace : [ADR-0018](archive/0018-veille-reglementaire-mkp.md)
