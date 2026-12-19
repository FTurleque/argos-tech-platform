---
id: GEN-0026
title: "Héberger Argos sur le serveur Synology du porteur avant toute offre en ligne"
domain: general
rules: false
---

# Héberger Argos sur le serveur Synology du porteur avant toute offre en ligne

- **Statut** : Accepté
- **Date** : 2026-11-18 (acceptation ; proposition du 2026-11-16)
- **Décideurs** : porteur du projet (acceptation du 2026-11-18)
- **Remplace** : [ADR-0017](archive/0017-deploiement-vm-conteneurs.md), pour la cible d'hébergement (VM interne de Ciril)
- **Remplacé par** : —

## Context

[ADR-0017](archive/0017-deploiement-vm-conteneurs.md) prévoyait un POC local sous Docker Compose, puis une VM Linux interne de Ciril. Argos est un produit ouvert porté à titre personnel ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)) : la VM interne n'est pas la cible.

Le porteur du projet a décidé le 2026-11-16 de déployer Argos **sur son serveur Synology**. Une version en ligne hébergée viendra plus tard.

Matériel : **Synology DS1522+**, processeur AMD Ryzen R1600 (x86-64, 2 cœurs, 4 threads), 8 Go de mémoire extensibles à 32 Go. **Hypothèse à valider** : version de DSM (7.2 ou plus pour Container Manager et ses projets Compose). Argos doit aussi pouvoir tourner sous Docker sur le PC du porteur.

### Critères de décision

1. Déployer sans infrastructure d'entreprise ni coût d'hébergement.
2. Réutiliser l'assemblage Docker Compose du POC local.
3. Pouvoir passer plus tard à un hébergement en ligne sans refonte.
4. Ne pas exposer le NAS sur Internet sans protection.

### Alternatives

- **Option A — Conteneurs sur le Synology (Container Manager)** (retenue) : matériel déjà disponible ; Docker Compose pris en charge par Container Manager (DSM 7.2 et plus) ; reverse proxy, certificats Let's Encrypt et sauvegardes (Hyper Backup) fournis par DSM. Inconvénients : ressources limitées selon le modèle ; disponibilité liée à la connexion et à l'alimentation du domicile. Risques : exposition d'un NAS personnel sur Internet ; processeur ARM sur certains modèles.
- **Option B — Hébergement en ligne dès maintenant (VPS, cloud)** — écartée : disponibilité, bande passante et isolation du réseau domestique, mais coût récurrent et exploitation à prévoir avant d'avoir validé le produit.
- **Option C — VM interne de Ciril** ([ADR-0017](archive/0017-deploiement-vm-conteneurs.md)) — écartée : incompatible avec [GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md).

## Decision

Option A.

1. Argos est déployé sur le Synology du porteur, avec **Docker Compose** via Container Manager : PostgreSQL et Argos dans des conteneurs, données sur des volumes persistants du NAS.
2. Le poste de développement garde le POC local d'[ADR-0017](archive/0017-deploiement-vm-conteneurs.md) (inchangé) ; le même assemblage est déployé sur le NAS.
3. Une seule image applicative sert l'API, le serveur MCP et l'IHM web, pour limiter la mémoire consommée et supprimer le besoin de CORS côté web. Elle est construite pour x86-64, ce qui couvre le DS1522+ et les PC. Le même `compose.yaml` sert sur le PC et sur le NAS.
4. (Proposé) Accès extérieur : par défaut, **aucun port ouvert** ; accès distant par VPN (VPN Server de DSM ou réseau privé de type WireGuard). Si une exposition publique est souhaitée : reverse proxy de DSM, HTTPS avec certificat Let's Encrypt, authentification obligatoire.
5. Authentification : OIDC est conservé ([SEC-0057](SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)), avec un fournisseur d'identité auto-hébergé : un Keycloak.
6. Sauvegardes : export PostgreSQL quotidien déposé sur un dossier du NAS, puis copié hors site par Hyper Backup ; restauration testée.
7. L'hébergement en ligne fera l'objet d'un ADR distinct ; l'image et le Compose doivent rester déployables ailleurs sans modification du code.

Périmètre : déploiement sur le NAS Synology et sur le PC du porteur. Hors périmètre : l'hébergement en ligne.

## Do's and Don'ts

### Do
- Déployer PostgreSQL et Argos par Docker Compose (Container Manager), données sur des volumes persistants.
- Servir l'API, le serveur MCP et l'IHM web par une seule image applicative construite pour x86-64.
- Utiliser le même `compose.yaml` sur le PC et sur le NAS.
- N'ouvrir aucun port par défaut ; passer par un VPN pour l'accès distant (point 4, proposé).
- En cas d'exposition publique : reverse proxy de DSM, HTTPS avec certificat Let's Encrypt, authentification obligatoire.
- Garder l'image et le Compose déployables ailleurs sans modification du code.
- Sauvegarder les bases chaque jour sur un dossier du NAS, copier hors site par Hyper Backup et tester la restauration.

### Don't
- Ne pas déployer sur la VM interne de Ciril.
- Ne pas exposer le NAS sur Internet sans protection.
- Ne pas traiter l'hébergement en ligne dans cette décision : il fait l'objet d'un ADR distinct.

## Consequences

### Positive
- Déploiement immédiat, sans coût.
- Environnement proche de ce que serait un petit hébergement en ligne.

### Negative
- Disponibilité et performances limitées par le NAS et la connexion domestique.
- Le porteur assure seul l'exploitation : mises à jour, sauvegardes, sécurité.
- Les comptes de tiers hébergés sur le NAS en font un traitement de données personnelles ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)).

### Risks
- Exposition d'un NAS personnel sur Internet : aucun port ouvert par défaut, accès distant par VPN.
- Processeur ARM sur certains modèles : l'image est construite pour x86-64.
- Les fonctions de DSM citées (Container Manager, reverse proxy, VPN Server, SSO Server, Hyper Backup) dépendent du modèle et de la version : à vérifier sur le NAS réel.

## Mise en œuvre

- Le fournisseur d'identité du point 5 est un Keycloak auto-hébergé ([SEC-0057](SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)).
- La sauvegarde du point 6 est en place : `scripts/sauvegarder-base.sh` exporte les bases `argos` et `keycloak` et les chiffre par age ; `scripts/restaurer-base.sh` les restaure ; la restauration est essayée sur PC (recettes R-6 et R-6b de [`recette-poste.md`](../../deploiement/recette-poste.md)).
- Restent à vérifier : la copie hors site par Hyper Backup et la restauration sur le NAS.

## Compliance and Enforcement

### Automated Enforcement
- `scripts/essai-sauvegarde-restauration.sh`, lancé par le workflow `.github/workflows/essai-sauvegarde-hebdomadaire.yml` et par un job de `.github/workflows/integration-continue.yml` : sauvegarde chiffrée puis restauration sur des bases d'essai.
- `scripts/essai-sauvegarde-restauration.test.mjs` (lancé avec `node --test scripts/*.test.mjs` par l'intégration continue) : une préparation de sauvegarde en échec ne laisse aucun dossier temporaire, Docker étant remplacé par un double.
- Aucun contrôle automatique ne vérifie l'absence de port exposé, l'accès par VPN, la copie par Hyper Backup ni le fonctionnement sur le NAS.

### Manual Enforcement
- La revue vérifie que `Dockerfile` et `compose.yaml` restent déployables sans modification sur le PC, sur le NAS et ailleurs, et qu'aucun port n'est ouvert par défaut.
- Validation de la décision : relevé de la version de DSM ; construction de l'image et démarrage complet sur le PC, puis sur le NAS ; mesure de la mémoire au repos du Compose sur le NAS ; accès distant par VPN vérifié, aucun port exposé par défaut ; sauvegarde puis restauration PostgreSQL réussies.

## References

- Scénarios qualité : sauvegarde et reprise (arc42 §7.6)
- Diagrammes : arc42 §7.3
- Fichiers source : `Dockerfile`, `compose.yaml`, `.env.example`, `scripts/sauvegarder-base.sh` ; guide [`/docs/deploiement/synology-et-pc.md`](../../deploiement/synology-et-pc.md)
- Remplace : [ADR-0017](archive/0017-deploiement-vm-conteneurs.md) (cible d'hébergement)
- Décisions liées : [GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md), [SEC-0057](SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)
