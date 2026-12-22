---
id: BE-0028
title: "Collecter les flux RSS/Atom et les pages surveillées dans le serveur Argos"
domain: backend
rules: false
---

# Collecter les flux RSS/Atom et les pages surveillées dans le serveur Argos

## Context

Argos lit des flux RSS/Atom et surveille des pages web. N'importe quel utilisateur peut proposer une adresse : la requête sortante peut viser un réseau interne (SSRF, risque R-12) et le contenu reçu peut porter des instructions hostiles (risque R-11).

Chaque conteneur ajouté au NAS consomme une mémoire partagée et demande une sauvegarde ([GEN-0026](GEN-0026-hebergement-synology.md)). Une licence copyleft livrée gênerait une offre commerciale ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)). Le porteur a demandé le 2026-11-16 un collecteur intégré, aux bibliothèques permissives, avec une collecte toutes les heures et 50 sources personnelles au plus par utilisateur.

### Critères de décision

1. Contrôle SSRF à la saisie, à chaque collecte et à chaque redirection (critère décisif).
2. Licences permissives seulement.
3. Aucun conteneur supplémentaire.
4. Contenu collecté traité comme une donnée, jamais comme une instruction.
5. Tests sans requête réseau réelle.

### Alternatives

- **FreshRSS et changedetection.io en services séparés** — éprouvés et peu de code à écrire, mais AGPL-3.0 pour FreshRSS, deux conteneurs et leurs bases, et un contrôle SSRF délégué. Étudiée à l'époque (2026-11-16).
- **Écrire aussi la lecture RSS/Atom et l'analyse HTML** — aucune dépendance, mais un analyseur maison à sécuriser pour quatre formats. Étudiée à l'époque (2026-11-16).

## Decision

**Statut : acceptée (2026-11-18).** Porteur du projet ; taille maximale fixée le 2026-12-03.

Le serveur collecte lui-même les flux et les pages, seule option qui garde le contrôle SSRF dans Argos sans conteneur ni licence copyleft.

1. **Bibliothèques.** ROME (Apache-2.0) lit les flux, jsoup (MIT) lit les pages et nettoie le texte.
2. **Garde d'adresses.** Une adresse est refusée si son port n'est pas autorisé ou si une adresse IP de son hôte appartient à une plage refusée. Le contrôle est refait à chaque collecte et à chaque redirection, et la connexion vise l'adresse IP contrôlée, sans seconde résolution DNS.
3. **Bornes.** Une récupération dure 10 s au plus, rend 8 Mio au plus et suit 5 redirections au plus. Les DOCTYPE sont refusés.
4. **Refus muets.** Un message de refus ne nomme ni hôte ni adresse IP ; le détail va au journal.
5. **Cloisonnement.** Une actualité appartient au périmètre de la source qui la reçoit, et la déduplication se fait dans ce périmètre.
6. **Contenu.** Le texte est conservé brut et restitué comme une citation non fiable. La collecte n'appelle aucune IA ; un résumé demandé par l'utilisateur passe par [BE-0029](BE-0029-passerelle-ia-ollama-local.md) comme donnée non fiable.
7. **Cadence.** Une source est collectée toutes les heures par défaut, une seule fois à la fois. Un utilisateur a 50 sources personnelles au plus.

[Arc42 §8.3](../arc42/08-concepts-transverses.md#veille-rssatom-et-pages-surveillées-be-0028-accepté) tient les plages refusées, les bornes de mémoire et la planification.

Périmètre : `source-ingestion`, `signal` et `impact-engine` pour les flux et les pages. Hors périmètre : rendu JavaScript et sélecteurs visuels.

## Do's and Don'ts

### Do
- Passer toute adresse par `GardeAdresses`, puis se connecter à l'adresse qu'elle rend.
- Simuler le réseau dans les tests.

### Don't
- Ne pas ouvrir une connexion vers une adresse d'utilisateur par un autre client HTTP.
- Ne pas récupérer un lien trouvé dans un contenu collecté.
- Ne pas ajouter de conteneur, de base ni de composant copyleft pour la collecte.

## Consequences

### Positive
- La protection SSRF et le marquage du contenu sont dans le code d'Argos, sous ses tests.
- Aucune licence copyleft ni base de plus à exploiter.
- Les sources sont cloisonnées par la RLS comme le reste de la veille.

### Negative
- Le code de collecte est à maintenir : planification, détection de changement, déduplication.
- Un article suivi dans plusieurs périmètres est stocké une fois par périmètre.
- Une page construite par JavaScript n'est pas surveillable.
- Le limiteur de débit, en mémoire, suppose une seule instance.

### Risks
- Aucun filtrage de sortie n'existe au niveau du réseau : un défaut de la garde n'aurait pas de second rempart. Un hébergement en ligne demande un mandataire de sortie filtrant.
- La mémoire consommée sur le NAS reste à mesurer.

### Réversibilité
Un service externe peut remplacer la récupération et la lecture derrière `source-ingestion`. Les sources et les actualités en base ne changent pas.

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/ingestion/web/` : garde et plages (`GardeAdressesTest`, `PlagesAdressesTest`), adresse épinglée (`TransportEpingleTest`), réponses hostiles (`TransportEpingleReponsesHostilesTest`), récupération, redirections et bornes (`RecuperateurWebTest`, `ContenuVolumineuxTest`, `MemoireRecuperationTest`), causes tronquées au journal (`DefensesReponseTest`), lecteurs (`LecteursTest`).
- `argos-server/src/test/java/io/argos/chain/` : parcours par l'API et RLS (`VeilleWebTest`, `ParcoursVeilleWebTest`), débit (`LimiteDebitVeilleWebTest`).

### Manual Enforcement
- La revue de sécurité vérifie les plages refusées et l'absence d'appel sortant qui contourne la garde.

## References

- Changement OpenSpec : [`collecter-veille-rss-web`](/openspec/changes/archive/2026-11-16-collecter-veille-rss-web/proposal.md), [`epingler-adresse-veille-web`](/openspec/changes/archive/2026-11-25-epingler-adresse-veille-web/proposal.md) ; fiche [`veille-rss-web`](../../specifications/veille-rss-web.md)
- Vues arc42 : [§8.3 Sécurité](../arc42/08-concepts-transverses.md#83-sécurité)
- Étude ou PR : risques R-11 et R-12 ([registre](../risks/register.md))
- Remplace : [ADR-0006](../../project/history/adr/0006-collecteurs-separes.md), pour la veille RSS/Atom et web · Remplacé par : —
