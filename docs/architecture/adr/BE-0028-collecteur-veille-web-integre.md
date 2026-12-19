---
id: BE-0028
title: "Collecter les flux RSS/Atom et les pages surveillées dans le serveur Argos"
domain: backend
rules: false
---

# Collecter les flux RSS/Atom et les pages surveillées dans le serveur Argos

- **Statut** : Accepté
- **Date** : 2026-11-18 (acceptation ; proposition du 2026-11-16)
- **Décideurs** : porteur du projet (acceptation du 2026-11-18)
- **Remplace** : [ADR-0006](archive/0006-collecteurs-separes.md) pour la veille RSS/Atom et web
- **Remplacé par** : —

## Context

- Argos collecte des flux RSS/Atom et des pages surveillées. FreshRSS est sous AGPL-3.0 ; [GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md) (double licence, point 5) impose ses obligations à tout composant livré, ce qui gêne une future licence commerciale.
- Argos est un produit ouvert ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md), Accepté) hébergé sur le Synology du porteur ([GEN-0026](GEN-0026-hebergement-synology.md), Accepté) : chaque conteneur supplémentaire consomme une mémoire partagée et demande une sauvegarde.
- N'importe quel utilisateur peut proposer une adresse : la protection contre la falsification de requête côté serveur (R-12) et l'injection d'instructions par contenu externe (R-11) s'appliquent à toutes les sources, sans dépendre d'un service tiers.
- Le porteur a tranché le 2026-11-16 (questions du changement [`collecter-veille-rss-web`](/openspec/changes/archive/2026-11-16-collecter-veille-rss-web/proposal.md)) : collecteur intégré au serveur, bibliothèques sous licence permissive seulement (Q-1) ; collecte toutes les heures, paramétrable (Q-2) ; 50 sources personnelles par utilisateur au plus, paramétrable (Q-3).

### Critères de décision

1. Gratuit et sous licence permissive ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md), point 4) : ni AGPL ni GPL ni licence « source available ».
2. Aucun conteneur supplémentaire sur le Synology ([GEN-0026](GEN-0026-hebergement-synology.md)).
3. Contrôle SSRF appliqué à l'adresse saisie et à chaque redirection, délai et taille bornés (R-12).
4. Contenu collecté traité comme donnée, jamais comme instruction (R-11).
5. Tests automatisés sans requête réseau réelle.

### Alternatives

- **FreshRSS et changedetection.io en services séparés** — AGPL-3.0 pour FreshRSS ; deux conteneurs et leurs bases à exploiter ; contrôle SSRF délégué à des services tiers ; contrats d'API à maintenir et à simuler. Avantages : outils éprouvés, peu de code Argos. Étudiée à la proposition du 2026-11-16.
- **Réécrire aussi la lecture RSS/Atom et l'analyse HTML** — formats RSS 0.9x, 1.0, 2.0 et Atom à couvrir, analyse HTML robuste à écrire ; risque de défauts de sécurité dans un analyseur maison. Avantage : aucune dépendance. Étudiée à la proposition du 2026-11-16.

## Decision

**Le serveur Argos collecte lui-même les flux et les pages surveillées**, avec des bibliothèques permissives.

1. `source-ingestion` (`io.argos.ingestion.web`) vérifie les adresses (`GardeAdresses`), récupère le contenu (`RecuperateurWeb`) et le lit avec **ROME** (Apache-2.0 ; dépendances jdom2 sous licence JDOM, de type Apache/BSD, et slf4j-api MIT) pour les flux et **jsoup** (MIT) pour les pages et le nettoyage du texte. Les versions sont les propriétés `rome.version` et `jsoup.version` de `argos-server/pom.xml`. La planification utilise l'extension **quarkus-scheduler** (Apache-2.0).
2. Une adresse est refusée si son port n'est pas autorisé (80 et 443 par défaut, `argos.veille-web.ports-autorises`) ou si l'une des adresses IP de son hôte, après résolution DNS, appartient à une plage refusée (liste en arc42 §8.3 : réseaux privés, bouclage, lien local, partage d'adresses, multidiffusion, documentation, réservées, et IPv4 refusée embarquée dans une adresse IPv6 compatible, mappée, NAT64 ou 6to4 ; Teredo, 100::/64 et 64:ff9b::/32 hors du préfixe NAT64 bien connu). Un hôte introuvable reçoit le même refus.
3. Le contrôle est refait à chaque collecte et à chaque redirection, suivie une à une (5 au plus). La connexion vise l'adresse IP contrôlée, sans seconde résolution DNS (WEB-07, changement `epingler-adresse-veille-web`).
4. Chaque récupération est bornée en durée (10 s, lecture du contenu comprise) et en taille : 8 Mio de contenu décompressé (`argos.veille-web.taille-max-octets`), pour les flux comme pour les pages, ainsi que pour les sources d'opportunités du profil artiste lues par le même récupérateur. Les flux `https://quarkus.io/feed.xml` (4 840 709 octets) et `https://www.keycloak.org/rss.xml` (3 235 235 octets), mesurés le 2026-12-03, entrent dans cette borne.
5. Les DOCTYPE des flux sont refusés. Les messages de refus ne nomment ni hôte ni adresse IP ; le détail va au journal applicatif.
6. `signal` (`io.argos.signal.web`) enregistre les sources sous la forme canonique de leur adresse, déduplique les actualités par empreinte dans le périmètre de la source (propriétaire ou espace) et conserve le contenu en texte brut, restitué comme citation non fiable. Un article reçu dans plusieurs périmètres visibles est restitué une fois. `impact-engine` rapproche les actualités d'un espace des projets de cet espace par nom de technologie, au niveau « à vérifier » seulement.
7. Chaque source est collectée toutes les heures (`argos.veille-web.frequence`), avec des tentatives espacées après un échec. Un passage du planificateur traite au plus 200 sources et n'en commence plus après 4 minutes. La collecte d'une source est sérialisée par un verrou consultatif PostgreSQL.
8. Un utilisateur possède au plus 50 sources personnelles (`argos.veille-web.sources-personnelles-max`). L'ajout d'une source et la collecte à la demande sont limités ensemble à 10 requêtes par minute et par compte (`argos.veille-web.debit.requetes-par-minute`), au-delà réponse 429 journalisée.
9. Aucune IA n'est appelée par la collecte. Le résumé IA d'une actualité, demandé par l'utilisateur, transmet à la passerelle IA ([BE-0029](BE-0029-passerelle-ia-ollama-local.md)) le titre et le texte collecté comme données non fiables (`ResumesIaActualites`).

Périmètre : modules `source-ingestion`, `signal` et `impact-engine` pour les flux RSS/Atom et les pages surveillées. Hors périmètre : rendu JavaScript, sélecteurs visuels.

## Do's and Don'ts

### Do
- Passer toute adresse saisie et toute redirection par `GardeAdresses`, à chaque collecte.
- Connecter la requête à l'adresse IP contrôlée.
- Borner chaque récupération à 10 s et à `argos.veille-web.taille-max-octets`.
- Refuser les DOCTYPE des flux.
- Enregistrer les sources sous la forme canonique de leur adresse et dédupliquer les actualités par empreinte dans le périmètre de la source.
- Conserver le contenu collecté en texte brut et le restituer comme citation non fiable.
- Transmettre le contenu collecté à la passerelle IA comme donnée non fiable.
- Sérialiser la collecte d'une source par un verrou consultatif PostgreSQL.

### Don't
- Ne pas nommer l'hôte ni l'adresse IP dans un message de refus.
- Ne pas suivre plus de 5 redirections.
- Ne pas introduire de composant copyleft (AGPL, GPL) ni de licence « source available » dans le produit livré.
- Ne pas ajouter de conteneur ni de base pour la collecte.
- Ne pas faire dépendre les tests d'une requête réseau réelle.
- Ne pas appeler d'IA depuis la collecte.

## Consequences

### Positive
- Aucune licence copyleft dans le produit livré ; aucune base ni conteneur de plus.
- Protection SSRF et marquage du contenu sous le contrôle d'Argos, couverts par des tests.
- Sources et actualités cloisonnées par la RLS comme les autres données de veille ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)) ; une source ne fixe ni ne révèle le contenu d'un autre périmètre.

### Negative
- Code de collecte à maintenir et à faire évoluer (planification, détection de changement, déduplication).
- Un même article suivi dans plusieurs périmètres est stocké une fois par périmètre.
- Compteurs du limiteur de débit tenus en mémoire de l'instance, valables pour un déploiement en une seule instance ([ADR-0017](archive/0017-deploiement-vm-conteneurs.md), [GEN-0026](GEN-0026-hebergement-synology.md)).
- Pas de rendu JavaScript : une page dont le contenu est produit côté navigateur n'est pas surveillable.

### Risks
- Aucun filtrage de sortie au niveau du réseau. La connexion vise l'adresse IP contrôlée (WEB-07) : le rebinding DNS n'est pas un risque résiduel, l'absence de filtrage de sortie en reste un. Un mandataire de sortie filtrant serait la parade complète.

## Compliance and Enforcement

### Automated Enforcement
- Garde d'adresses, plages refusées, ports, redirections, hôte introuvable : `argos-server/src/test/java/io/argos/ingestion/web/GardeAdressesTest.java` et `PlagesAdressesTest.java` (résolution DNS simulée, aucun appel réseau).
- Récupération (transport simulé), adresse épinglée contre le rebinding DNS (WEB-07), réponses hostiles, troncature des causes avant le journal, contenu plus volumineux que la taille maximale : `RecuperateurWebTest`, `TransportEpingleTest`, `TransportEpingleReponsesHostilesTest`, `DefensesReponseTest`, `ContenuVolumineuxTest`, `MemoireRecuperationTest` dans le même dossier.
- Lecteurs de flux et de pages : `LecteursTest` dans le même dossier.
- Intégration et parcours par l'API, sources simulées par un serveur HTTP local, RLS vérifiée sous `argos_app` : `argos-server/src/test/java/io/argos/chain/VeilleWebTest.java`, `ParcoursVeilleWebTest.java` ; limiteur de débit : `LimiteDebitVeilleWebTest.java` (même dossier).
- Aucune règle Archgate ni ArchUnit propre à ce collecteur.

### Manual Enforcement
- La revue de sécurité contrôle la liste des plages refusées (arc42 §8.3) et l'absence d'appel sortant qui contourne `GardeAdresses`.
- La mesure de la mémoire en exploitation sur le Synology est à réaliser.
- La revue vérifie qu'aucune dépendance copyleft n'entre dans le produit livré.

## References

- Exigences : WEB-01 à WEB-06 ([spec principale](/openspec/specs/veille-rss-web/spec.md) ; changement [`2026-11-16-collecter-veille-rss-web`](/openspec/changes/archive/2026-11-16-collecter-veille-rss-web/proposal.md)) ; WEB-07 ([`2026-11-25-epingler-adresse-veille-web`](/openspec/changes/archive/2026-11-25-epingler-adresse-veille-web/proposal.md))
- Scénarios qualité : aucun scénario du registre `docs/architecture/quality/scenarios.md` ne porte sur la SSRF ni sur le contenu externe ; risques R-11 et R-12 (`docs/architecture/risks/register.md`)
- Diagrammes : DC-1 ([`design.md`](/openspec/changes/archive/2026-11-16-collecter-veille-rss-web/design.md) du changement archivé), DF-WEB-1 (`docs/specifications/veille-rss-web.md`)
- Fichiers source : `argos-server/src/main/java/io/argos/ingestion/web/`, `argos-server/src/main/java/io/argos/signal/web/`, `argos-server/src/main/resources/db/migration/V10__veille_rss_web.sql`
- Remplace : [ADR-0006](archive/0006-collecteurs-separes.md) (veille RSS/Atom et web)
