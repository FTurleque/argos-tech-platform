---
id: BE-0030
title: "Veille réglementaire validée par l'expert métier, domaines propres à chaque espace et données ouvertes JORF"
domain: backend
rules: false
---

# Veille réglementaire validée par l'expert métier, domaines propres à chaque espace et données ouvertes JORF

## Context

ARGOS suit les textes officiels et les rattache aux domaines métier d'une équipe. Il sert des publics différents ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)) : les domaines ne peuvent pas être ceux d'un éditeur. Une analyse fausse, diffusée sans relecture, engage ses lecteurs.

Le porteur a tranché le 2026-11-17 : données ouvertes de la DILA sans l'API PISTE de Légifrance, rappels à 90, 30 et 7 jours, demandes d'évolution sur GitHub et GitLab sans Jira, et aucun dictionnaire type.

### Critères de décision

1. Aucune analyse diffusée au-delà des experts avant une validation humaine (critère décisif).
2. Domaines et règles propres à chaque espace.
3. Source gratuite, réutilisable dans un produit diffusé.
4. Fonctionnement complet sans IA.
5. Cloisonnement garanti par la base.

### Alternatives

- **Dictionnaire global et validation par un rôle de plateforme** — configuration unique, mais inadaptée à des publics différents, et un accès implicite aux espaces, contraire à [SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md). Étudiée à l'époque (2026-11-17).
- **API PISTE de Légifrance** — recherche ciblée et données à jour, mais conditions d'usage non vérifiées pour un produit diffusé, compte et jeton à gérer. Étudiée à l'époque (2026-11-17).

## Decision

**Statut : acceptée (2026-11-18).** Porteur du projet.

Chaque espace a ses domaines, son dictionnaire et ses experts. La source est l'archive JORF de la DILA, et rien ne sort du cercle des experts sans leur validation.

1. **Source.** `reg-intel` lit chaque jour les archives JORF, sous Licence Ouverte. Un texte est enregistré une fois par identifiant officiel ; un jour manqué est repris.
2. **Dictionnaire.** Un espace définit ses domaines, leurs règles déterministes et leurs experts, désignés parmi ses contributeurs et ses administrateurs.
3. **Qualification.** Les règles d'abord. L'IA ne propose un domaine, avec sa confiance, que si aucune règle ne s'applique.
4. **Validation.** Une fiche reste visible des seuls experts de ses domaines jusqu'à sa validation. Corrections et décisions sont historisées, et la fiche rappelle qu'elle n'est pas un avis juridique.
5. **Suivi.** Un texte passe de nouveau à en analyse, puis à sans impact ou impact produit, spécifié et livré. « Spécifié » exige une demande d'évolution GitHub ou GitLab.
6. **Liens.** La version consolidée s'ouvre sur Légifrance ; les archives LEGI ne sont pas lues.
7. **Rattrapage.** Chaque collecte relit les trois derniers jours. Un jour qui échoue cinq fois de suite est abandonné, pour ne pas bloquer les suivants, et se rejoue à la demande.

Périmètre : `reg-intel` et le dictionnaire de `catalog`. Hors périmètre : API PISTE, archives LEGI, Jira.

## Do's and Don'ts

### Do
- Faire porter par la RLS la restriction d'une fiche non validée à ses experts.
- Mentionner la source et la date de mise à jour des données sur chaque fiche.
- Préparer la fiche sans résumé quand l'IA est indisponible : l'expert le rédige.

### Don't
- Ne pas diffuser une fiche non validée par l'API, le MCP ou un rappel.
- Ne pas créer de rôle de validation ni de dictionnaire valables pour tous les espaces.
- Ne pas laisser l'IA proposer un domaine quand une règle s'applique.

## Consequences

### Positive
- Aucune fiche non validée ne sort du cercle des experts.
- Aucun coût, aucune clé, aucun compte externe.
- La veille fonctionne sans IA.

### Negative
- Chaque espace construit son dictionnaire ; sans lui, il ne reçoit aucune fiche.
- Un espace sans expert ne valide rien.
- Une archive publiée après la fenêtre de trois jours attend un rejeu de l'administrateur de la plateforme.

### Risks
- La durée d'une collecte sur le NAS et la qualité des propositions de l'IA restent à mesurer.
- Un changement de format ou de licence des archives de la DILA rouvre le choix de la source.

### Réversibilité
La source est isolée dans `ingestion.legi` : en changer ne touche ni les fiches ni leur validation. Les fiches validées restent en base.

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/ingestion/legi/LecteurJorfTest.java`, `argos-server/src/test/java/io/argos/regintel/CollecteReglementaireTest.java` : lecture des archives.
- `argos-server/src/test/java/io/argos/chain/VeilleReglementaireTest.java`, `argos-server/src/test/java/io/argos/chain/ParcoursReglementaireTest.java` : qualification, validation, RLS, rappels, parcours complet.

### Manual Enforcement
- La revue vérifie la mention de la source et de la date des données, exigée par la Licence Ouverte.
- Reste à faire : mesure de la durée d'une collecte sur le NAS.

## References

- Changement OpenSpec : [`suivre-veille-reglementaire`](/openspec/changes/archive/2026-11-17-suivre-veille-reglementaire/proposal.md) ; exigences REG-01 à REG-08 ([`veille-reglementaire`](../../specifications/veille-reglementaire.md))
- Vues arc42 : [§5.4 Personnalisation](../arc42/05-vue-blocs.md#54-personnalisation), [§6.6 Texte officiel vers fiche validée](../arc42/06-vue-execution.md#66-scénario-nominal--texte-officiel-vers-fiche-validée)
- Étude ou PR : —
- Remplace : [ADR-0018](../../project/history/adr/0018-veille-reglementaire-mkp.md) · Remplacé par : —
