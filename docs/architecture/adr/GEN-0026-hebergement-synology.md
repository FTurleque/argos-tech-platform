---
id: GEN-0026
title: "Héberger Argos sur le serveur Synology du porteur avant toute offre en ligne"
domain: general
rules: false
---

# Héberger Argos sur le serveur Synology du porteur avant toute offre en ligne

## Context

Argos est un produit ouvert porté à titre personnel ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)) : il ne peut pas compter sur la machine virtuelle d'une entreprise. Le porteur a décidé le 2026-11-16 de le déployer sur son serveur Synology ; une version en ligne viendra plus tard. Argos doit aussi tourner sous Docker sur son PC.

Le serveur est un DS1522+ : processeur AMD Ryzen R1600 (x86-64, 2 cœurs, 4 threads), 8 Go de mémoire extensibles à 32 Go. **Hypothèse à valider** : version 7.2 ou plus de DSM, nécessaire à Container Manager et à ses projets Compose.

### Critères de décision

1. Aucune infrastructure d'entreprise ni coût d'hébergement (critère décisif).
2. Même assemblage Docker Compose que le poste de développement.
3. Passage ultérieur à un hébergement en ligne sans refonte.
4. Aucune exposition du NAS sur Internet sans protection.

### Alternatives

- **Hébergement en ligne immédiat (VPS, cloud)** — meilleure disponibilité, réseau domestique isolé, mais coût récurrent avant la validation du produit. Étudiée à l'époque (2026-11-16).
- **Machine virtuelle interne de Ciril** — contraire à [GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md). Étudiée à l'époque ([ADR-0017](../../project/history/adr/0017-deploiement-vm-conteneurs.md)).

## Decision

**Statut : acceptée (2026-11-18), sauf le point 4, qui reste proposé.** Porteur du projet.

Argos s'exécute en conteneurs sur le Synology, seule option sans coût ni infrastructure d'entreprise :

1. **Assemblage.** Docker Compose, par Container Manager : PostgreSQL et Argos en conteneurs, données sur des volumes persistants du NAS.
2. **Poste de développement.** Le même assemblage tourne sur le PC du porteur.
3. **Image unique.** Une seule image, construite pour x86-64, sert l'API, le serveur MCP et l'IHM web. Le même `compose.yaml` sert sur le PC et sur le NAS.
4. **(Proposé) Accès extérieur.** Aucun port ouvert par défaut ; accès distant par VPN. Une exposition publique exige le reverse proxy de DSM, HTTPS avec un certificat Let's Encrypt et l'authentification.
5. **Authentification.** OIDC, par un Keycloak auto-hébergé ([SEC-0057](SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)).
6. **Sauvegardes.** Export quotidien des bases dans un dossier du NAS, copie hors site par Hyper Backup, restauration testée.
7. **Portabilité.** L'image et le Compose restent déployables ailleurs sans modifier le code. L'hébergement en ligne fera l'objet d'un autre ADR.

Périmètre : déploiement sur le NAS et sur le PC du porteur. Hors périmètre : l'hébergement en ligne.

## Do's and Don'ts

### Do
- Garder un seul `compose.yaml` et une seule image pour le PC et le NAS.
- Mettre toute différence entre deux instances dans `.env`.
- Compter la mémoire de chaque service : elle est partagée sur 8 Go.
- Tester la restauration, pas seulement la sauvegarde.

### Don't
- Ne pas exposer le NAS sur Internet sans protection, ni ouvrir de port par défaut (point 4, proposé).
- Ne pas écrire dans le code une hypothèse propre à DSM.

## Consequences

### Positive
- Déploiement immédiat et sans coût, proche de ce que serait un petit hébergement en ligne.
- L'IHM et l'API ont la même origine : aucun CORS à configurer pour le portail web.

### Negative
- Disponibilité et performances limitées par le NAS, la connexion et l'alimentation du domicile.
- Le porteur assure seul les mises à jour, les sauvegardes et la sécurité.
- Les comptes de tiers font de l'instance un traitement de données personnelles ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)).

### Risks
- Les fonctions de DSM citées dépendent du modèle et de la version : à vérifier sur le NAS réel.
- La copie hors site par Hyper Backup et la restauration sur le NAS restent à éprouver ; la restauration est essayée sur PC ([recette](../../project/validation/recette-poste.md), R-6 et R-6b).
- Une mémoire saturée au repos ou un besoin d'accès public rouvre la décision.

### Réversibilité
Changer d'hôte revient à restaurer une sauvegarde ailleurs avec la même image et un autre `.env`. Le code ne change pas.

## Compliance and Enforcement

### Automated Enforcement
- `scripts/essai-sauvegarde-restauration.sh`, lancé par l'intégration continue et chaque semaine par `.github/workflows/essai-sauvegarde-hebdomadaire.yml` : sauvegarde chiffrée, puis restauration sur des bases d'essai.
- `scripts/verifier-configuration.mjs` : variables, versions d'image et durcissement de `compose.yaml`.
- Aucun contrôle automatique de l'absence de port exposé, du VPN, d'Hyper Backup ni du fonctionnement sur le NAS.

### Manual Enforcement
- La revue vérifie que `Dockerfile` et `compose.yaml` restent déployables sans modification sur le PC, sur le NAS et ailleurs.
- Sur le NAS : version de DSM, démarrage complet, mémoire au repos, accès par VPN sans port exposé, sauvegarde puis restauration.

## References

- Changement OpenSpec : —
- Vues arc42 : [§7.3 Serveur Synology](../arc42/07-vue-deploiement.md#73-serveur-synology-gen-0026), [§7.6 Preuves](../arc42/07-vue-deploiement.md#76-preuves), [§8.12](../arc42/08-concepts-transverses.md#812-déploiement) ; [guide de déploiement](../../user/deploiement/synology-et-pc.md)
- Étude ou PR : —
- Remplace : [ADR-0017](../../project/history/adr/0017-deploiement-vm-conteneurs.md), pour la cible d'hébergement · Remplacé par : —
