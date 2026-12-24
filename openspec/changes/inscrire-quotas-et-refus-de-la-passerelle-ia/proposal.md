# Proposition : inscrire les quotas et les refus de la passerelle IA

Type de changement : documentaire (exigences et scénarios), suivi de tests et d'un correctif (IAG-07-S5, tâche 3.2). Aucun autre code de production n'est modifié. Partie touchée, selon la carte de `/openspec/config.yaml` : Passerelle IA (`aigateway`). Un chemin sans préfixe est relatif à `argos-server/src/main/java/io/argos/`.

## Why — Pourquoi

[EXISTANT] La [revue des spécifications du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md) relève, pour `passerelle-ia`, deux limites que le code applique sans exigence (quota par compte, sous-budget des résumés de veille, `aigateway/QuotasIa.java:39`), un filtrage des secrets et des données personnelles sans exigence, des bornes sans scénario à la valeur exacte et des exigences sans scénario de refus ou sans cas nominal. [DÉCISION — porteur du projet, 2026-12-24] Les deux limites sont validées à leur valeur actuelle comme exigences, et la suite de la revue se fait par un changement OpenSpec par capacité, contradictions et écarts avec le code d'abord. [DÉCISION — porteur du projet, 2026-12-24] IAG-02 vaut pour un modèle local ou distant ; les seuils du contrôle de langue sont validés à leur valeur ; une demande refusée IA désactivée ou quotas illisibles ne laisse aucune ligne au journal des appels ; une sortie arrêtée à la borne de jetons n'est pas diffusée, même complète : c'est un défaut à corriger.

## What Changes — Changements

Chaque scénario décrit un comportement que le code a déjà, sauf IAG-07-S5 ; la preuve `chemin:ligne` est dans `design.md`.

- [DÉCISION] IAG-18 (nouvelle) : quota de 20 appels par jour et par compte pour le résumé d'actualité demandé explicitement.
- [DÉCISION] IAG-19 (nouvelle) : sous-budget de 50 résumés de veille par jour et par espace, et de 50 pour l'ensemble des éléments sans espace.
- [EXIGENCE] IAG-16 et IAG-17 (nouvelles) : secrets et jetons refusés, données personnelles masquées (Q-4, répondue le 2026-11-16).
- [EXISTANT] IAG-03 : scénarios à la borne exacte et juste au-delà pour 100 et 1 000, refus du plafond de l'instance, refus qui ne compte rien.
- [EXISTANT] IAG-01, IAG-04, IAG-05 : scénario de refus tracé, cas nominal d'une sortie conforme, extrait sans IA non marqué.
- [DÉCISION] IAG-01 : IAG-01-S3 inscrit le refus sans ligne au journal des appels (IA désactivée, compteurs de quota illisibles) ; IAG-01-S4, la ligne unique d'un résumé de veille demandé IA désactivée (décision du porteur du projet, 2026-12-24, Q-2).
- [DÉCISION] IAG-02 : l'interdit vaut pour « un modèle, local ou distant, » (décision du porteur du projet, 2026-12-24, Q-4 ; BE-0029) ; scénarios RESTRICTED et INTERNAL.
- [EXISTANT] IAG-06 : IAG-06-S2 reçoit le GIVEN qui lui manquait ; IAG-06-S6 décrit la file pleine.
- [EXISTANT] IAG-07 : la borne non positive quitte IAG-07-S1 pour IAG-07-S4, avec IAG-07-S3 à la borne d'un jeton.
- [DÉCISION] IAG-07 : IAG-07-S5, une sortie que le fournisseur signale arrêtée à la borne est rejetée même quand son JSON est complet et conforme (décision du porteur du projet, 2026-12-24, Q-3) ; le code la diffuse, le correctif est la tâche 3.2.
- [EXISTANT] IAG-08 : IAG-08-S2 énonce les consignes sans récit de version ; le texte de l'exigence ne change pas.
- [DÉCISION] IAG-08 : scénarios IAG-08-S4 à IAG-08-S8 aux bornes du contrôle de langue, validées à leur valeur (6 mots, 1 marqueur français, 3 marqueurs anglais ; décision du porteur du projet, 2026-12-24, Q-1).

Aucune rupture : ni route, ni champ, ni valeur de configuration ne change. Le correctif d'IAG-07-S5 retire un résumé que le code diffuse à tort.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité nouvelle.

### Modified Capabilities — Capacités modifiées

- `passerelle-ia` (préfixe `IAG`) : IAG-01 à IAG-08 modifiées ; IAG-16 à IAG-19 ajoutées. Les numéros IAG-10 à IAG-15 sont pris par les changements actifs `fournisseur-heimdall` et `heimdall-reseau-interne`.

## Périmètre

### Inclus

- Le delta de la spec `passerelle-ia` et les tests qui nomment chaque scénario nouveau.
- La mise à jour de la fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md) et du [registre](/docs/specifications/README.md).

### Exclu

- IAG-09-S1 et le motif `LIEN_INCONNU` : ils relèvent du changement actif `heimdall-reseau-interne` (IAG-15). Aucune exigence IAG-10 à IAG-15 n'est modifiée.
- La scission d'IAG-06 (affichage, production en arrière-plan, mode dégradé) et d'IAG-08 (consignes, langue, copie) : elle toucherait cinq et trois scénarios et les préférences d'affichage ; IAG-08 tient en 500 caractères, ses seuils sont portés par ses scénarios.
- Le motif de rejet d'une sortie complète arrêtée à la borne : `COUPEE_A_LA_BORNE` (Q-5).
- Le jour de comptage (fuseau `argos.ia.fuseau`) et la restitution d'une réservation quand le fournisseur n'est pas joint : comportements existants que la revue ne relève pas.
- Toute modification du code de production autre que le correctif d'IAG-07-S5 (tâche 3.2, skill `corriger-bug`).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Porteur du projet | valide les deux limites ; a répondu à Q-1 à Q-4 ; Q-5 est close par le correctif | [DÉCISION] — 2026-12-24 |
| Utilisateur qui demande le résumé d'une actualité | reçoit l'extrait au-delà de 20 appels par jour | [EXISTANT] — `signal/web/ResumesIaActualites.java:96-111` |
| Modules appelants (`alerting`, `signal.web`, `impact`, `regintel`) | poursuivent sans IA à chaque refus | [EXISTANT] — `aigateway/PasserelleIa.java:132-166` |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| 20 appels par jour et par compte, 50 résumés de veille par jour et par espace | [DÉCISION] | porteur, 2026-12-24, [revue](/docs/specifications/revue-2026-12-24.md#décisions-du-porteur) ; `argos-server/src/main/resources/application.properties` lignes 268 et 285 |
| Une limite de N accepte le N-ième appel et refuse le suivant | [EXISTANT] | `aigateway/QuotasIa.java:162-171` (`appels < limite`) |
| Portée commune de 50 résumés pour les éléments sans espace, refus rendu comme plafond de l'instance | [DÉCISION] | porteur, `enrichir-ma-veille` (fiche, « Écarts constatés ») ; `aigateway/QuotasIa.java:143-145`, `aigateway/PasserelleIa.java:210` |
| Ni secret, ni jeton, ni donnée personnelle ne sort | [DÉCISION] | Q-4, répondue le 2026-11-16 (`encadrer-appels-ia`, archivé) ; `aigateway/FiltreDonnees.java:27-58` |
| 1 000 appels par jour pour l'instance, 100 par espace | [EXIGENCE] | IAG-03 ; `application.properties` lignes 265 et 266 |
| Borne de sortie positive | [EXIGENCE] | IAG-07 ; `aigateway/BornesSortieIa.java:42` (`borne < 1`) |
| IAG-02 vaut pour un modèle local ou distant | [DÉCISION] | décision du porteur du projet, 2026-12-24 (Q-4) ; BE-0029 ; `aigateway/PasserelleIa.java:141-143` |
| Seuils du contrôle de langue : jugement à partir de 6 mots, 1 marqueur français au moins, 3 marqueurs anglais au moins et plus nombreux que les français | [DÉCISION] | décision du porteur du projet, 2026-12-24 (Q-1) ; `aigateway/LangueSortie.java:34-38`, `:78` et `:91` |
| Demande refusée IA désactivée ou quotas illisibles : aucune ligne au journal des appels, sauf le résumé de veille demandé IA désactivée | [DÉCISION] | décision du porteur du projet, 2026-12-24 (Q-2) ; `aigateway/PasserelleIa.java:136-138` et `:150-155`, `aigateway/ProductionResumes.java:133-139` et `:155-166` |
| Sortie arrêtée à la borne de jetons jamais diffusée, même complète et conforme | [DÉCISION] | décision du porteur du projet, 2026-12-24 (Q-3) ; défaut du code : `aigateway/ollama/FournisseurOllama.java:103-105` |

## Écarts constatés

- [EXISTANT] IA désactivée (`aigateway/PasserelleIa.java:136-138`) ou compteurs de quota illisibles (`aigateway/PasserelleIa.java:150-155`) : la demande est refusée sans ligne au journal des appels ; seule la panne des quotas est écrite au journal du serveur. La demande d'un résumé de veille reçue IA désactivée est tracée une fois par clé (`aigateway/ProductionResumes.java:133-139`). Ce comportement est gardé et inscrit par IAG-01-S3 et IAG-01-S4 (décision du porteur du projet, 2026-12-24, Q-2) : l'écart est levé.
- [EXISTANT] Une sortie arrêtée à la borne est signalée par le fournisseur à la passerelle (`aigateway/ollama/FournisseurOllamaTest#iag07S2SortieCoupeeALaBorneRendueTelleQuelleEtSignalee`), qui la rejette sous le motif `COUPEE_A_LA_BORNE` même quand son JSON est complet (`aigateway/PasserelleIaUnitaireTest#iag07S2SortieCoupeeALaBorneRejeteeMemeAvecUnJsonComplet`) : c'est ce qu'exige IAG-07 et que décrit IAG-07-S5 (décision du porteur du projet, 2026-12-24, Q-3). HEIMDALL ne transmet aucun signal d'arrêt à la borne : pour lui, seule la validation du JSON écarte une sortie coupée.
- [DÉCISION] Les seuils du contrôle de langue (`aigateway/LangueSortie.java:34-38`) sont validés à leur valeur (décision du porteur du projet, 2026-12-24, Q-1) ; aucun test ne nomme leurs bornes (IAG-08-S4 à IAG-08-S8, tâche 1.15).
- [EXISTANT] Le refus du sous-budget des résumés de veille est journalisé `QUOTA_ESPACE` ou `PLAFOND_INSTANCE` alors que ces compteurs ne sont pas à leur limite : IAG-19 le décrit tel quel.

## Impact

- **Composants** (noms de arc42 §5) : `ai-gateway` ; seul le correctif d'IAG-07-S5 modifie le code de production (`aigateway/ollama/FournisseurOllama.java` et la validation de la passerelle).
- **Contrats d'interface** : aucun changement. Surfaces : la route `POST /api/v1/veille-web/actualites/{id}/resume-ia` (API REST, donc IHM et desktop) est la seule où un quota est visible (IAG-18) ; le MCP ne déclenche aucun appel à un modèle.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : IAG-16 et IAG-17 inscrivent le filtrage existant.
- **Exploitation et observabilité** : une sortie complète arrêtée à la borne est comptée parmi les sorties rejetées (IAG-09) une fois le correctif livré, sous le motif `COUPEE_A_LA_BORNE`.
- **Documentation durable à mettre à jour** : fiche `passerelle-ia` (en-tête, règles métier, critères d'acceptation, diagramme reporté), registre des spécifications.
- **ADR** : aucun ; BE-0029 (Accepté) reste la décision en vigueur.
- **Effets coûteux à inverser** : aucun.

## Conception requise

Allégée — le changement n'écrit aucun code de production, mais il rend opposables des règles de décision de la partie Passerelle IA et fait écrire des tests ; la seule vue dessinée est l'activité de la réservation.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Les seuils du contrôle de langue d'IAG-08 (jugement à partir de 6 mots, 3 marqueurs anglais au moins, 1 marqueur français au moins) sont-ils validés à leur valeur actuelle ? Recommandation : oui, puis scinder IAG-08 avec des scénarios aux bornes. | non — répondue le 2026-12-24 : oui, validés à leur valeur ; scénarios IAG-08-S4 à IAG-08-S8, sans scission (l'exigence tient en 500 caractères) | porteur du projet |
| Q-2 | Une demande refusée parce que l'IA est désactivée ou que les compteurs de quota sont illisibles doit-elle laisser une ligne au journal des appels ? Aujourd'hui non, sauf la demande d'un résumé de veille IA désactivée. Recommandation : garder ce comportement et l'inscrire dans IAG-01 par un scénario. | non — répondue le 2026-12-24 : comportement gardé, inscrit par IAG-01-S3 et IAG-01-S4 | porteur du projet |
| Q-3 | Une sortie arrêtée à la borne de jetons mais dont le JSON est complet et conforme doit-elle être rejetée ? Aujourd'hui elle est diffusée. Recommandation : la rejeter, par un correctif avec test (skill `corriger-bug`). | non — répondue le 2026-12-24 : c'est un défaut à corriger ; IAG-07-S5, tâche 3.2 | porteur du projet |
| Q-4 | IAG-02 interdit de transmettre une donnée CONFIDENTIAL ou RESTRICTED à un « modèle externe », alors que le fournisseur en vigueur est local (BE-0029) et que le code refuse quel que soit le fournisseur (`aigateway/PasserelleIa.java:141-143`). Faut-il écrire « modèle, local ou distant » ? Recommandation : oui. | non — répondue le 2026-12-24 : oui, IAG-02 s'écrit « à un modèle, local ou distant, » | porteur du projet |
| Q-5 | [QUESTION] Sous quel motif de rejet (IAG-09) compter une sortie complète arrêtée à la borne ? Répondue le 2026-12-24 par le correctif : motif propre `COUPEE_A_LA_BORNE`, parce que `JSON_ILLISIBLE` décrirait à tort un JSON lisible ; IAG-09 ne nomme aucun motif dans son énoncé, et IAG-09-S1 reste à compléter par ce cas dans un changement ultérieur. | non | porteur du projet |
