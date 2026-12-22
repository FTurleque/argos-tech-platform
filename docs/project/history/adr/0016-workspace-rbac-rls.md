---
id: ADR-0016
title: "Cloisonner les workspaces avec RBAC et PostgreSQL RLS"
domain: architecture
rules: false
---

# ADR-0016 — Cloisonner les workspaces avec RBAC et PostgreSQL RLS

> **Archivé le 2026-12-19** (consolidation du registre, changement `consolider-registre-adr`). Remplacé par [SEC-0055](../../../architecture/adr/SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md). Ce document est conservé pour l'historique ; Archgate ne le lit plus.

- **Statut** : Remplacé par SEC-0055
- **Date** : 2026-11-24 (acceptation ; proposition du 2026-09-27)
- **Décideurs** : porteur du projet (acceptation du 2026-11-24)
- **Remplace** : —
- **Remplacé par** : [SEC-0055](../../../architecture/adr/SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)

## Contexte

Les signaux sont globaux mais abonnements, impacts, vues et statuts appartiennent à un espace d’équipe. ARGOS doit empêcher toute fuite de périmètre, notamment via REST et MCP.

## Critères de décision

1. Moindre privilège.
2. Politique cohérente portail/API/MCP.
3. Défense en profondeur.
4. Administration simple des rôles.

## Options considérées

### Option A — RBAC applicatif + Row Level Security PostgreSQL

- vérification systématique de l’espace dans les services ;
- RLS comme garde-fou en base ;
- rôles lecteur, contributeur, administrateur d’espace, administrateur plateforme.

### Option B — Une instance ou base par équipe

- isolation forte ;
- coût d’exploitation et duplication disproportionnés au MVP.

## Décision

Utiliser **RBAC dans l’application**, relié aux identités OIDC, et renforcer le cloisonnement des données d’espace avec **PostgreSQL Row Level Security**.

## Conséquences positives

- défense en profondeur ;
- un modèle unique d’autorisation ;
- architecture mutualisée.

## Conséquences négatives

- politiques RLS à tester et maintenir ;
- attention particulière aux traitements batch et comptes techniques.

## Méthode de validation

Tests automatisés inter-workspaces, tests MCP/REST, revue sécurité et journalisation des refus.

## Traçabilité

- **Exigences** : F08, F10, F12
- **Scénarios qualité** : tentative d’accès à un autre espace refusée et journalisée
- **Tickets/PR** : PR d’alignement v2.3
- **Fichiers source** : `arc42/08-concepts-transverses.md`
