# Proposition : borner l'envoi et les liens des alertes

Type de changement : documentaire (spécification), avec des tests écrits, scindés ou renommés. Partie touchée, selon la carte de `/openspec/config.yaml` : « Alertes et diffusion » (`alerting`, capacité `alertes-digests`) ; la surface « Client desktop » est concernée par son contrat de remise, sans modification.

## Why — Pourquoi

La [revue des spécifications du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md) relève, pour `alertes-digests`, une contradiction entre deux exigences, un défaut de code (la remise d'une alerte annulée, corrigé par la pull request #397) et des bornes que le code applique sans que la spec les énonce. ALR-09 donne une liste fermée de trois liens alors que REG-14 et le code en produisent un quatrième ; ALR-06-S2 dit « retenté » sans borne ; aucun scénario ne décrit le contrat du poste ni ses refus. Le porteur du projet a tranché le 24 décembre 2026 : la limite de 5 tentatives et les délais de 1, 2, 4 et 8 minutes entre deux envois sont des exigences, pour tout e-mail, et la confirmation de remise n'agit que sur une alerte en attente.

## What Changes — Changements

- ALR-09 : la fiche réglementaire rejoint la liste des vues visées par un lien (REG-14) ; deux scénarios ajoutés (fiche réglementaire, adresse publique terminée par une barre oblique).
- ALR-13 (nouvelle) : cinq tentatives d'envoi par e-mail au plus, puis `EN_ECHEC` ; scénarios à la quatrième, à la cinquième et après la cinquième tentative.
- ALR-14 (nouvelle, [EXIGENCE]) : délai avant une nouvelle tentative, 1, 2, 4 puis 8 minutes, validé à la valeur du code (décision du porteur du projet, 2026-12-24, Q-1).
- ALR-15 (nouvelle) : confirmation de remise par le poste, limitée à une alerte en attente du canal du poste, avec ses refus (autre canal, autre compte).
- ALR-06 : le scénario d'échec d'envoi renvoie à la borne d'ALR-13 ; deux scénarios ajoutés (alerte mise à disposition du poste, alerte d'un autre compte).
- ALR-07 : deux scénarios ajoutés (remise confirmée après l'annulation, impact rouvert).
- ALR-05 : deux scénarios ajoutés (résumé IA indisponible ou trop lent, résumé IA refusé).

Aucune rupture de contrat : le changement n'écrit aucun code de production. Le comportement décidé pour la remise d'une alerte annulée est déjà dans le code (`ConsultationAlertes#remettre`, commit `37b34bb6`, pull request #397 fusionnée) ; ce changement l'inscrit dans la spec et le prouve.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité créée.

### Modified Capabilities — Capacités modifiées

- `alertes-digests` : ALR-05, ALR-06, ALR-07, ALR-09 modifiées ; ALR-13, ALR-14, ALR-15 ajoutées.

## Périmètre

### Inclus

- La contradiction entre ALR-09 et REG-14 (constat de type d).
- La borne des tentatives d'envoi et les délais entre tentatives (ALR-06-S2, types b et c).
- Les scénarios du contrat du poste et leurs refus (ALR-06, type a) et la remise d'une alerte annulée (ALR-07, type g).
- Le scénario de l'impact rouvert (ALR-07, type a) et ceux du résumé IA indisponible ou refusé (ALR-05, type a).

### Exclu

- ALR-02-S1 (type g, « article » dans le scénario, avis sans PURL dans le test) et le mot « actualité » d'ALR-04-S1 : ils dépendent de la question Q-5 de la fiche, qui reste ouverte.
- Le plafond de 30 minutes du délai entre deux tentatives (`argos.alerting.envoi.delai-max`) : simple réglage, sans exigence (décision du porteur du projet, 2026-12-24, Q-2).
- Les lignes Source d'ALR-02 et d'ALR-03, type f : elles citent la décision du porteur du projet du 2026-12-25 (Q-4), écrite dans la spec en vigueur hors de ce delta.
- ALR-10 (type c, deux « DOIT ») : la scinder déplace le scénario ALR-10-S2 sous un nouvel identifiant, par REMOVED puis ADDED, pour un gain de forme seulement.
- ALR-06 reste non atomique (deux canaux, lien, cloisonnement) : les scénarios ajoutés la couvrent sans la scinder.
- Le délai d'envoi de 10 s, le bail de 5 minutes d'une tentative, l'intervalle d'une minute de la tâche d'envoi et les échecs définitifs (adresse absente, contenu illisible) : décrits par la fiche, non relevés par la revue.
- Le code de production, les migrations, le contrat OpenAPI et le client desktop.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur | destinataire des alertes ; consulte une alerte en échec d'envoi | [EXISTANT] — `argos-server/src/main/java/io/argos/api/AlertesResource.java` |
| Client desktop | lit les alertes du canal du poste et confirme leur remise | [EXISTANT] — `argos-server/src/main/java/io/argos/alerting/ConsultationAlertes.java#remettre` |
| Serveur de messagerie | relais SMTP dont l'indisponibilité déclenche les nouvelles tentatives | [EXISTANT] — `argos-server/src/main/java/io/argos/alerting/CanalEmail.java` |
| Porteur du projet | valide les bornes ; a répondu aux questions Q-1 à Q-3, puis à Q-4 | [DÉCISION] du 2026-12-24 et du 2026-12-25 |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Cinq tentatives d'envoi au plus, validées à leur valeur | [DÉCISION] | porteur du projet, 2026-12-24 (`/docs/specifications/revue-2026-12-24.md`, « Décisions du porteur ») ; `argos.alerting.envoi.tentatives-max=5`, `argos-server/src/main/resources/application.properties` ligne 158 |
| Abandon à la tentative de rang 5 | [EXISTANT] | `argos-server/src/main/java/io/argos/alerting/EnvoiAlertes.java` ligne 182 |
| Délais de 1, 2, 4 et 8 minutes entre deux envois, validés à leur valeur | [DÉCISION] | décision du porteur du projet, 2026-12-24 (Q-1) ; `EnvoiAlertes#delai` (lignes 238 à 244) ; `application.properties` ligne 159 |
| La limite de 5 tentatives vaut pour tout e-mail (alerte, résumé, rappel, annonce) | [DÉCISION] | décision du porteur du projet, 2026-12-24 (Q-3) |
| Plafond de 30 minutes du délai, simple réglage sans exigence | [DÉCISION] | décision du porteur du projet, 2026-12-24 (Q-2) ; `application.properties` ligne 160 |
| La remise n'agit que sur une alerte en attente ; une alerte annulée reste annulée | [DÉCISION] | porteur du projet, 2026-12-24 ; [EXISTANT] dans `ConsultationAlertes#remettre` (condition `etat = 'EN_ATTENTE'`) ; `AlertesImpactsTraitesTest#alr07S3RemiseConfirmeeApresLAnnulation` |
| Refus de la remise : autre canal (409, `CANAL_NON_DESKTOP`), autre compte (404, refus journalisé) | [EXISTANT] | `AlertesResource#remettre` et `#introuvable` ; `AlertesTest#alr15S3AlerteDuCanalEmail`, `AlertesTest#alr15S4AlerteDUnAutreCompte` |
| Quatrième gabarit de lien, la fiche réglementaire | [EXISTANT] | `argos-server/src/main/java/io/argos/alerting/LiensIhm.java` ligne 23 ; `LiensIhmTest#reg14S1LienDUneFicheReglementaire` ; `argos-ui/tests/liens-alertes.test.mjs` |
| Le lien d'un rappel réglementaire ouvre la fiche dans son espace | [EXIGENCE] | REG-14 (`/openspec/specs/veille-reglementaire/spec.md`) |
| Une alerte annulée repasse en attente quand son impact est de nouveau publié | [EXISTANT] | `argos-server/src/main/java/io/argos/alerting/MoteurAlertes.java` lignes 381 à 386 ; `AlertesImpactsTraitesTest#alr07S4ImpactRouvert` |
| Alerte envoyée quand le résumé IA est indisponible, trop lent ou refusé | [EXISTANT] | `AlertesTest#alr05S2ResumeIaIndisponibleOuTropLent`, `AlertesTest#alr05S3ResumeIaRefuse` ; mention de l'e-mail : `CanalEmail#ajouterResumeIa` |

## Écarts constatés

- ALR-09 et REG-14 : la spec de référence ferme la liste des liens à trois vues, REG-14 et `LiensIhm` en produisent une quatrième. Ce changement lève la contradiction dans ALR-09.
- Remise d'une alerte annulée : le défaut relevé par la revue du 24 décembre 2026 (`ENVOYEE` écrit sur une alerte `ANNULEE`) est corrigé dans `main` par la pull request #397. ALR-07-S3 et ALR-15 décrivent le comportement du code ; aucun écart ne reste.
- Plafond de 30 minutes : avec cinq tentatives, le plus long délai appliqué est de 8 minutes ; `argos.alerting.envoi.delai-max` n'est jamais atteint. ALR-14 n'énonce pas ce plafond, qui reste un simple réglage (décision du porteur du projet, 2026-12-24, Q-2).
- `EchecSmtpTest` règle la limite de tentatives à 3 et `RelaisMuetTest` à 2 : `TentativesEnvoiTest` prouve la limite livrée, 5 (tâche 2.1).
- La fiche rangeait la limite et les délais parmi les interprétations sans validation du porteur et disait que la remise écrit `ENVOYEE` sans lire l'état de départ : les deux passages suivent la décision du 24 décembre et le code (tâches 5.1 et 5.2).

## Impact

- **Composants** (noms de arc42 §5) : `alerting` ; `api` (`AlertesResource`) pour le contrat du poste. Aucun n'est modifié.
- **Contrats d'interface** (OpenAPI, MCP, webhooks, événements) : aucun changement ; `POST /api/v1/alertes/{id}/remise` garde ses codes (200, 404, 409). Le MCP n'expose pas les alertes en écriture (ARCH-0059).
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : les scénarios ALR-06-S4 et ALR-15-S4 écrivent le refus opposé à un autre compte, déjà appliqué (ACC-06).
- **Exploitation et observabilité** : aucun changement.
- **Surfaces** : API REST et client desktop (contrat de remise) ; e-mail (tentatives). L'IHM lit les mêmes routes en lecture seule et ne confirme aucune remise ; le MCP n'est pas concerné.
- **Documentation durable à mettre à jour** : fiche `/docs/specifications/alertes-digests.md` (règles métier, DF-ALR-2, nouveau DF-ALR-5, interprétations, écarts, questions, traçabilité) ; registre `/docs/specifications/README.md` (ligne de la capacité, inventaire OpenSpec, inventaire des diagrammes).
- **ADR** : aucun ADR à écrire ni à remplacer ; ARCH-0059, ARCH-0061 et SEC-0055 s'appliquent sans changement.
- **Effets coûteux à inverser** : aucun (ni migration, ni contrat, ni format conservé, ni appel sortant, ni dépendance).

## Conception requise

Allégée — le changement est local à la partie « Alertes et diffusion » et n'écrit aucun code de production, mais il fixe un cycle de vie (états d'un message) et ajoute des tests : la séquence de la remise et la vue d'états sont dessinées.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | [QUESTION] Les délais entre deux tentatives d'envoi lus dans le code (1 minute après le premier échec, doublée à chaque échec : 1, 2, 4, 8 minutes) sont-ils validés comme exigence ? | non — répondue le 2026-12-24 : oui, les délais de 1, 2, 4 et 8 minutes sont validés à leur valeur ; ALR-14 est une [EXIGENCE] | porteur du projet |
| Q-2 | [QUESTION] Le plafond de 30 minutes (`argos.alerting.envoi.delai-max`), jamais atteint avec cinq tentatives, est-il à exiger, à garder comme simple réglage ou à retirer ? | non — répondue le 2026-12-24 : il reste un simple réglage, sans exigence | porteur du projet |
| Q-3 | [QUESTION] La limite de cinq tentatives est écrite pour tout message envoyé par e-mail (alerte, résumé, rappel, annonce), comme le code l'applique, alors que la décision nomme « l'envoi d'une alerte » : cette portée est-elle confirmée ? | non — répondue le 2026-12-24 : oui, la limite vaut pour tout e-mail (alerte, résumé, rappel, annonce) ; ALR-13 inchangée | porteur du projet |
| Q-4 | [QUESTION] Par quelles sources du dépôt remplacer « arc42 §11 (bruit) » (ALR-02) et « dossier v2.4 §8.4 » (ALR-03) ? | non ; répondue le 2026-12-25 : la décision du porteur de ce jour, qui confirme les deux exigences | porteur du projet |
