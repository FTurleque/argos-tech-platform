# Conception : inscrire les quotas et les refus de la passerelle IA

**Niveau de conception** : allégée — évolution locale à la partie Passerelle IA. Aucun comportement exécutable de production ne change ; le changement inscrit des règles existantes et fait écrire ou renommer des tests. « Non applicable » est écarté parce que des tests sont écrits et qu'une règle de décision devient opposable.

Un chemin sans préfixe est relatif à `argos-server/src/main/java/io/argos/` ; un test l'est à `argos-server/src/test/java/io/argos/`.

## Contexte technique

Motivation : voir `proposal.md`. État du code, relevé le 2026-12-24 par lecture, sans exécution.

| Comportement | Statut | Preuve |
|---|---|---|
| IA désactivée : refus `DESACTIVEE` sans ligne au journal des appels | [EXISTANT] | `aigateway/PasserelleIa.java:136-138` |
| Classe CONFIDENTIAL ou RESTRICTED : refus `REFUS_CLASSE`, avant tout filtrage et toute réservation | [EXISTANT] | `aigateway/PasserelleIa.java:141-143`, `aigateway/ClasseDonnee.java:14-16` |
| Secret ou jeton : refus `REFUS_DONNEE_SENSIBLE` avant la réservation | [EXISTANT] | `aigateway/PasserelleIa.java:144-147`, `aigateway/FiltreDonnees.java:27-38` et `:48-53` |
| Adresses électroniques, IBAN, téléphones masqués, nombre compté | [EXISTANT] | `aigateway/FiltreDonnees.java:40-43` et `:54-58`, `aigateway/PasserelleIa.java:190-202` |
| Compteurs illisibles : refus `INDISPONIBLE` sans ligne au journal des appels | [EXISTANT] | `aigateway/PasserelleIa.java:150-155` |
| Réservation dans l'ordre instance, espace, compte, sous-budget ; le premier compteur à sa limite annule la transaction | [EXISTANT] | `aigateway/QuotasIa.java:103-119` et `:94-99` |
| Incrément accordé seulement si `appels < limite` : le N-ième appel passe, le suivant est refusé ; une limite nulle ou négative refuse tout | [EXISTANT] | `aigateway/QuotasIa.java:162-171` |
| Valeurs : 1 000, 100, 20, 50 | [EXISTANT] | `argos-server/src/main/resources/application.properties` lignes 265, 266, 268, 285 |
| Sous-budget refusé rendu `QUOTA_ESPACE`, ou `PLAFOND_INSTANCE` sans espace | [EXISTANT] | `aigateway/PasserelleIa.java:205-213` |
| Portée du sous-budget : une par espace, une commune sans espace | [EXISTANT] | `aigateway/QuotasIa.java:143-145` |
| Seul le résumé d'actualité demandé par un utilisateur impute un compte | [EXISTANT] | `signal/web/ResumesIaActualites.java:96-100` ; les autres appelants construisent `DemandeIa` sans compte |
| Seule la production des résumés de veille impute le sous-budget | [EXISTANT] | `aigateway/ProductionResumes.java:217-218` |
| Refus tracé : ligne au journal avec l'issue, zéro jeton, coût nul | [EXISTANT] | `aigateway/PasserelleIa.java:341-347` et `:359-371` |
| Résumé d'actualité non produit : extrait, méthode de l'extrait, mention absente, état `PLAFOND_ATTEINT`, `INDISPONIBLE` ou `REFUSE` | [EXISTANT] | `signal/web/ResumesIaActualites.java:107-111` |
| File pleine : clé libérée, compteur `FILE_PLEINE`, aucun report, aucun appel à la passerelle | [EXISTANT] | `aigateway/ProductionResumes.java:147-151` |
| Borne de sortie inférieure à 1 : démarrage refusé, message qui nomme la propriété et la tâche | [EXISTANT] | `aigateway/BornesSortieIa.java:39-46` |
| Sortie arrêtée à la borne : signalée au journal du serveur, rendue telle quelle ; défaut au regard d'IAG-07-S5 (D5) | [EXISTANT] | `aigateway/ollama/FournisseurOllama.java:103-105` |
| Sortie rejetée par la validation : issue `SORTIE_INVALIDE`, ligne au journal avec les jetons produits, compteur par motif | [EXISTANT] | `aigateway/PasserelleIa.java:168-180` et `:350-357` |
| Résumé d'au moins 6 mots sans marqueur français : rejeté sous le motif `LANGUE` | [EXISTANT] | `aigateway/LangueSortie.java:36-38` et `:78`, `aigateway/ValidationSortie.java:119` |
| Champ texte d'au moins 3 marqueurs anglais, plus nombreux que les marqueurs français : rejeté sous le motif `LANGUE` | [EXISTANT] | `aigateway/LangueSortie.java:34` et `:90-92` |
| Résumé de veille demandé IA désactivée : une ligne `DESACTIVEE` par clé jusqu'au délai de reprise | [EXISTANT] | `aigateway/ProductionResumes.java:133-139` et `:155-166`, `aigateway/PasserelleIa.java:126-130` |

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| IAG-01, IAG-02, IAG-04, IAG-05 | Contexte technique, D3, D4 | DF-IAG-3 de la fiche, inchangé |
| IAG-03, IAG-18, IAG-19 | Règles de décision, D1, D2 | DC-1 |
| IAG-06, IAG-07, IAG-08 | Contexte technique, D4, D5 | DF-IAG-4 de la fiche, inchangé |
| IAG-16, IAG-17 | Contexte technique, Sécurité et isolation | DF-IAG-3 de la fiche, inchangé |

## Vues du changement

| Vue | Type réel | DC | Question traitée | Parties montrées | Exigences | Destination durable |
|---|---|---|---|---|---|---|
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable — DF-IAG-3 de la fiche montre déjà la demande, ses refus et la réservation, et aucun message ne change : la redessiner serait une copie d'une vue inchangée | | | | |
| Activité ou décision | flowchart (activité) | DC-1 | Quel compteur refuse une réservation, et sous quelle issue ? | Passerelle IA | IAG-03, IAG-18, IAG-19 | DF-IAG-n libre de la fiche `passerelle-ia` (tâche 2.6) |
| Composants | flowchart (composants, stéréotypes C4) | Non applicable — niveau allégé, aucune partie ni dépendance ne change | | | | |
| Domaine | classDiagram (UML) | Non applicable — ce changement n'arrête aucun type, port ni record ; si le correctif d'IAG-07-S5 ajoute un composant à `FournisseurModele.Reponse` (D5), la tâche 3.2 relit D-29 | | | | |
| États | stateDiagram-v2 (UML) | Non applicable — aucun cycle de vie ne change ; DF-IAG-4 porte déjà la transition « file pleine » | | | | |
| Persistance | erDiagram (entité-relation) | Non applicable — aucune table ni colonne ne change | | | | |
| Paquets | flowchart (paquets) | Non applicable — aucune dépendance entre modules ne change | | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable — ni acteur, ni écran, ni route, ni outil MCP nouveau | | | | |
| Déploiement | flowchart (déploiement, stéréotypes C4) | Non applicable — aucun conteneur, réseau, volume ni port ne change | | | | |
| Contexte externe | flowchart (contexte, stéréotypes C4) | Non applicable — aucun système externe nouveau | | | | |

## Objectifs et non-objectifs

**Objectifs :**
- Donner une exigence et des scénarios aux bornes à chaque limite que la réservation applique.
- Nommer, pour chaque scénario nouveau, le test qui le prouve.

**Non-objectifs :**
- Changer une valeur, un ordre de contrôle ou une issue, hors le rejet d'IAG-07-S5.
- Arrêter la forme du correctif d'IAG-07-S5 : la tâche 3.2 la conçoit par le skill `corriger-bug`.
- Trancher Q-5.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `ai-gateway` (`io.argos.aigateway`) | porte les règles inscrites ; reçoit les tests | changer de comportement | existant |
| `signal.web` (`ResumesIaActualites`) | seule surface où le quota par compte est visible | changer de contrat | existant |

## Modèle de domaine et invariants

Non applicable — aucun type ne change. Invariants que les scénarios rendent testables :

- INV-1 : pour une limite N, N appels au plus sont comptés par jour et par portée (IAG-03, IAG-18, IAG-19).
- INV-2 : une réservation refusée ne laisse aucun compteur incrémenté (IAG-03-S5).
- INV-3 : le sous-budget des résumés de veille ne refuse que les demandes qui l'imputent (IAG-19-S2).

## Traitements et interactions

Non applicable — la séquence d'une demande est DF-IAG-3 de la [fiche](/docs/specifications/passerelle-ia.md), inchangée.

## Règles de décision

### DC-1 — Quel compteur refuse une réservation, et sous quelle issue ?

Type : flowchart (activité) · Portée : existant · Exigences : IAG-03, IAG-18, IAG-19

```mermaid
flowchart TB
    debut(["Demande filtrée, IA active"]) --> instance{"Instance sous<br/>son plafond ?"}
    instance -->|non| refusInstance["Issue PLAFOND_INSTANCE"]
    instance -->|oui| espace{"Espace imputé<br/>sous son quota ?"}
    espace -->|non| refusEspace["Issue QUOTA_ESPACE"]
    espace -->|oui, ou sans espace| compte{"Compte imputé<br/>sous son quota ?"}
    compte -->|non| refusCompte["Issue QUOTA_COMPTE"]
    compte -->|oui, ou sans compte| veille{"Résumé de veille<br/>sous son sous-budget ?"}
    veille -->|non, avec espace| refusEspace
    veille -->|non, sans espace| refusInstance
    veille -->|oui, ou autre tâche| accord["Compteurs imputés<br/>augmentés de un"]
    refusInstance --> annule(["Aucun compteur modifié,<br/>refus journalisé, aucun appel"])
    refusEspace --> annule
    refusCompte --> annule
    accord --> appel(["Appel du modèle"])
```

Chaque losange compare le compteur du jour à sa limite par « strictement inférieur » : le compteur passe de N-1 à N, puis refuse (`aigateway/QuotasIa.java:162-171`). Les quatre incréments partagent une transaction, annulée au premier refus (`aigateway/QuotasIa.java:94-99`). Le diagramme ne montre ni la restitution d'une réservation quand le fournisseur n'est pas joint, ni la panne de lecture des compteurs (IAG-01-S3).

| Limite | Propriété | Valeur | Demandes qui l'imputent | Exigence |
|---|---|---|---|---|
| Plafond de l'instance | `argos.ia.plafond-instance-jour` | 1 000 | toutes | IAG-03 |
| Quota de l'espace | `argos.ia.quota-espace-jour` | 100 | celles qui portent un espace | IAG-03 |
| Quota du compte | `argos.ia.quota-compte-jour` | 20 | le résumé d'actualité demandé par un utilisateur | IAG-18 |
| Sous-budget des résumés de veille | `argos.ia.resumes.quota-jour` | 50 | les résumés produits en arrière-plan (IAG-06) | IAG-19 |

## Acteurs et cas d'utilisation

Non applicable — aucun acteur ni surface nouveau.

## États et transitions

Non applicable — aucun cycle de vie modifié.

## Contrats d'interface

Aucun contrat ne change. IAG-05-S2 et IAG-18-S2 citent la route existante `POST /api/v1/veille-web/actualites/{id}/resume-ia` et ses champs `etat`, `methode` et `mention` (contrat `argos-ui/src/api/openapi.json`).

## Persistance et intégrité

Non applicable — aucune table modifiée ; les compteurs restent dans `ia_quota_jour`.

## Transactions, concurrence et idempotence

[EXISTANT] La réservation est une transaction propre ; l'incrément conditionnel en base empêche deux demandes simultanées de dépasser une limite (`aigateway/QuotasIa.java:162-171`). Aucun scénario de concurrence n'est ajouté : la revue n'en relève pas le manque.

## Sécurité et isolation

[EXISTANT] IAG-16 et IAG-17 inscrivent une défense en profondeur : le filtre s'applique quelle que soit la classe déclarée. Les motifs reconnus sont ceux de `aigateway/FiltreDonnees.java:27-43` ; ils peuvent refuser ou masquer un contenu public légitime (fiche, « Écarts constatés »). Les compteurs d'un espace ne sont lus que par la passerelle : IAG-03-S1, IAG-18-S3 et IAG-19-S4 portent sur l'autre espace ou l'autre compte.

## Gestion des erreurs et reprise

Aucune reprise modifiée. Le refus sans ligne au journal des appels d'une demande reçue IA désactivée ou quotas illisibles est inscrit par IAG-01-S3 (décision du porteur du projet, 2026-12-24) ; la panne de lecture des compteurs reste écrite au journal du serveur (`aigateway/PasserelleIa.java:152-155`).

## Observabilité

Aucun changement. IAG-06-S6 cite l'issue `FILE_PLEINE` du compteur `argos_ia_resumes_total`, existant.

## Performance et stratégie de mesure

Non applicable — aucune cible nouvelle.

## Compatibilité, migration et retour arrière

Aucune migration. Retour arrière : retirer le changement avant son archivage.

## Déploiement et systèmes externes

Non applicable — aucun conteneur ni système externe touché.

## Recherche dans l'existant

Non applicable — le changement n'écrit aucun mécanisme.

## Décisions, alternatives et compromis

### D1 — Deux exigences nouvelles plutôt qu'une IAG-03 élargie

- **Statut** : [DÉCISION]
- **Choix** : le quota par compte (IAG-18) et le sous-budget (IAG-19) sont des exigences propres ; IAG-03 garde son texte.
- **Justification** : IAG-03 élargie réunirait quatre limites et dépasserait 500 caractères ; chaque limite a ses demandes, sa valeur et son issue. IAG-03 ne dit ni « seul » ni « liste fermée » : un ADDED voisin ne la contredit pas.
- **Alternatives écartées** : MODIFIED d'IAG-03 avec quatre limites — non atomique.
- **Compromis** : la règle de réservation se lit sur trois exigences ; DC-1 la rassemble.
- **ADR** : non : décision locale.

### D2 — Les issues du sous-budget décrites telles que le code les rend

- **Statut** : [DÉCISION]
- **Choix** : IAG-19-S2 et IAG-19-S3 nomment `QUOTA_ESPACE` et `PLAFOND_INSTANCE`.
- **Justification** : le porteur a validé la limite à sa valeur actuelle, sans demander d'issue propre ; l'issue est un contrat du journal des appels.
- **Alternatives écartées** : une issue propre au sous-budget — changement de comportement, hors périmètre.
- **Compromis** : le journal ne distingue pas un quota d'espace épuisé d'un sous-budget épuisé (proposition, « Écarts constatés »).
- **ADR** : non : décision locale.

### D3 — IAG-02 vaut pour un modèle local ou distant

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-24 (Q-4 de la proposition)
- **Choix** : IAG-02 s'écrit « à un modèle, local ou distant, » ; sa Source cite BE-0029 et la décision.
- **Justification** : le fournisseur en vigueur est local (BE-0029, Accepté) ; avec « modèle externe », l'exigence lue à la lettre ne s'appliquerait à aucun appel. Le code refuse avant de connaître le fournisseur (`aigateway/PasserelleIa.java:141-143`).
- **Alternatives écartées** : garder « modèle externe » — écarté par le porteur ; nommer les fournisseurs — la liste changerait à chaque fournisseur ajouté (`fournisseur-heimdall`).
- **Compromis** : aucun ; IAG-02-S1 à IAG-02-S4 ne nomment pas le fournisseur.
- **ADR** : non : BE-0029 couvre le fournisseur.

### D4 — Seuils de langue et refus sans trace inscrits par des scénarios

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-24 (Q-1 et Q-2 de la proposition)
- **Choix** : IAG-08-S4 à IAG-08-S8 portent les bornes du contrôle de langue à leur valeur du code (6 mots, 1 marqueur français, 3 marqueurs anglais plus nombreux que les français) ; IAG-01-S3 et IAG-01-S4 portent le refus sans ligne au journal des appels et son exception. Le texte d'IAG-01 et d'IAG-08 ne change pas ; IAG-08 n'est pas scindée.
- **Justification** : règle « specs » de `/openspec/config.yaml` : une borne sourcée a un scénario à la borne et un autre juste au-delà. IAG-08 tient en 500 caractères avec sa Source complétée.
- **Alternatives écartées** : écrire les trois seuils dans le texte d'IAG-08 — l'exigence dépasserait 500 caractères et sa scission toucherait trois scénarios ; tracer toute demande refusée — écarté par le porteur (Q-2).
- **Compromis** : IAG-08 reste non atomique (consignes, langue, copie) ; la valeur des seuils se lit dans ses scénarios.
- **ADR** : non.

### D5 — Une sortie arrêtée à la borne est rejetée, même complète

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-24 (Q-3 de la proposition)
- **Choix** : IAG-07-S5 exige le rejet de toute sortie que le fournisseur signale arrêtée à la borne de jetons, avec l'issue des autres sorties coupées (`SORTIE_INVALIDE`, IAG-07-S2). Le code est corrigé par la tâche 3.2, test de reproduction d'abord.
- **Justification** : IAG-07 interdit de diffuser une sortie coupée à la borne ; le fournisseur lit `done_reason` et se borne à l'écrire au journal (`aigateway/ollama/FournisseurOllama.java:103-105`), et `FournisseurModele.Reponse` ne porte pas ce signal (`aigateway/FournisseurModele.java:26`) : un JSON complet et conforme passe la validation (`aigateway/PasserelleIa.java:168-180`).
- **Alternatives écartées** : garder la diffusion d'un JSON complet — écarté par le porteur ; laisser le fournisseur lever une `IOException` — l'issue serait `INDISPONIBLE` et les jetons produits ne seraient pas journalisés, contre IAG-07-S2.
- **Compromis** : le signal doit atteindre la passerelle ; s'il s'ajoute à `FournisseurModele.Reponse`, ses constructeurs sont à reprendre (`aigateway/ollama/FournisseurOllama.java:110`, `aigateway/heimdall/FournisseurHeimdall.java:214`, et, côté tests, `FournisseurModeleParTacheTest` (ligne 74) et `PasserelleIaUnitaireTest` (ligne 122)). Le motif de rejet est Q-5.
- **ADR** : non : décision locale.

## Risques

- Un test renommé est cité par la fiche : la tâche 2.5 met la fiche à jour, et `node scripts/verifier-docs.mjs` signale toute ancre de méthode périmée.
- Les deltas actifs `fournisseur-heimdall` et `heimdall-reseau-interne` ajoutent IAG-10 à IAG-15 : l'ordre d'archivage est indifférent, aucun bloc n'est partagé.

## Écarts code / tests / specs / documentation

- Sortie complète arrêtée à la borne : le fournisseur transmet le signal d'arrêt (`aigateway/ollama/FournisseurOllamaTest#iag07S2SortieCoupeeALaBorneRendueTelleQuelleEtSignalee`) et la passerelle rejette la sortie sous le motif `COUPEE_A_LA_BORNE` (`aigateway/PasserelleIaUnitaireTest#iag07S2SortieCoupeeALaBorneRejeteeMemeAvecUnJsonComplet`) ; D5, tâche 3.2.
- Refus sans ligne au journal des appels : comportement gardé, inscrit par IAG-01-S3 et IAG-01-S4 (D4) ; plus d'écart.
- La fiche cite le quota par compte et le sous-budget sous IAG-03 et IAG-06 : à rattacher à IAG-18 et IAG-19 (tâche 2.5).
- Plusieurs scénarios nouveaux sont déjà prouvés par un test qui ne porte pas leur identifiant : la stratégie ci-dessous dit lequel.

## Stratégie de vérification

Aucun test n'a été exécuté pour ce changement. « À renommer » désigne un test existant, lu, qui prouve déjà le scénario.

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| IAG-01-S2 | unitaire | `aigateway/PasserelleIaUnitaireTest`, méthode `iag01S2RefusTraceSansJeton` | à écrire |
| IAG-01-S3 | unitaire | `aigateway/PasserelleIaUnitaireTest`, méthode `iag01S3DemandeRefuseeSansLigneAuJournal` | à écrire |
| IAG-01-S4 | application démarrée | `aigateway/ProductionResumesTest#iaDesactiveeTraceeUneFoisParCleDansLeJournal` | à renommer |
| IAG-02-S3 | unitaire | partie RESTRICTED de `aigateway/PasserelleIaUnitaireTest#iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee`, à extraire en `iag02S3DonneeRestreinteRefuseeSansQuota` | à scinder |
| IAG-02-S4 | unitaire | `aigateway/PasserelleIaUnitaireTest`, méthode `iag02S4DonneeInterneTransmise` | à écrire |
| IAG-03-S2, IAG-03-S4 | intégration, base réelle | `aigateway/PasserelleIaTest`, méthodes `iag03S2CentiemeAppelDeLEspaceAccorde` et `iag03S4MilliemeAppelDeLInstanceAccorde` | à écrire |
| IAG-03-S3 | unitaire et intégration | `aigateway/PasserelleIaUnitaireTest#plafondDeLInstanceAtteintRefuseToutAppel` | à renommer |
| IAG-03-S5 | intégration, base réelle | `aigateway/PasserelleIaTest#iag03S1ReservationRefuseeAnnuleLIncrementDeLInstance` | à renommer |
| IAG-04-S2 | unitaire | `aigateway/PasserelleIaUnitaireTest`, méthode `iag04S2SortieConformeRendueEtTracee` | à écrire |
| IAG-05-S2, IAG-18-S2 | application démarrée | `chain/ParcoursIaTest#resumeIaDUneActualiteSansIaOuAuDelaDuQuotaDuCompte`, à scinder en deux méthodes nommées | à scinder |
| IAG-06-S6 | application démarrée | `aigateway/ProductionResumesTest#filePleineRefuseSansBloquerLAppelant`, à compléter (compteur, journal, nouvelle demande) | à renommer et compléter |
| IAG-07-S3 | unitaire | `aigateway/PasserelleIaUnitaireTest`, méthode `iag07S3BorneDUnJetonAdmise` | à écrire |
| IAG-07-S4 | unitaire | `aigateway/PasserelleIaUnitaireTest#iag07S1BorneNonPositiveRefuseeAuDemarrage` | à renommer |
| IAG-07-S5 | unitaire (fournisseur simulé, passerelle) | méthode `iag07S5SortieCompleteArreteeALaBorneRejetee` dans `aigateway/PasserelleIaUnitaireTest` et test du signal dans `aigateway/ollama/FournisseurOllamaTest` | à écrire ; échoue avant le correctif |
| IAG-08-S4 à IAG-08-S8 | unitaire | `aigateway/LangueSortieTest`, méthodes `iag08S4` à `iag08S8` ; motif `LANGUE` dans `aigateway/PasserelleIaUnitaireTest` | à écrire |
| IAG-16-S1, IAG-17-S1 | unitaire | `aigateway/PasserelleIaUnitaireTest#secretsRefusesEtDonneesPersonnellesMasquees`, à scinder ; `aigateway/FiltreDonneesTest#secretsEtJetonsSontRefuses`, `#donneesPersonnellesMasquees` | à scinder |
| IAG-16-S2, IAG-17-S2 | unitaire | `aigateway/FiltreDonneesTest#identifiantsPublicsConserves` au niveau du filtre ; au niveau de la passerelle, méthode `iag17S2EntreeSansDonneePersonnelleTransmiseTelleQuelle` | à renommer ; à écrire |
| IAG-18-S1 | intégration, base réelle | `aigateway/PasserelleIaTest`, méthode `iag18S1VingtiemeAppelDuCompteAccorde` | à écrire |
| IAG-18-S3 | unitaire | `aigateway/PasserelleIaUnitaireTest#quotaDuCompteDemandeurEpuiseRefuseSansAppel` | à renommer |
| IAG-19-S1, IAG-19-S4 | application démarrée | `aigateway/ProductionResumesTest`, méthodes `iag19S1CinquantiemeResumeDeLEspaceProduit` et `iag19S4SousBudgetDUnAutreEspaceIntact` | à écrire |
| IAG-19-S2 | application démarrée | `aigateway/ProductionResumesTest#sousBudgetDesResumesDeVeilleNePriveAucuneAutreTache` | à renommer |
| IAG-19-S3 | application démarrée | `aigateway/ProductionResumesTest#sousBudgetDesElementsSansEspaceRefuseCommePlafondDeLInstance`, `#sousBudgetSansEspaceEpuiseNeDifferePasLaClePourUnEspace` | à renommer |
| IAG-03-S1, IAG-06-S2, IAG-07-S1, IAG-08-S2 (contenu précisé) | unitaire, application démarrée | `aigateway/PasserelleIaUnitaireTest#iag03S1QuotaDEspaceEpuiseRefuseSansAppel`, `aigateway/ProductionResumesTest#iag06S2DemandeRendueSansAttendreLeModele`, `aigateway/PasserelleIaUnitaireTest#iag07S1BorneDeSortieTransmiseEtRemplacableParTache`, `#iag08S2ConsignesDesResumesImposentLeFrancaisSansRecommandationAjoutee` | écrits, non rejoués |

## Documentation durable impactée

- [`/docs/specifications/passerelle-ia.md`](/docs/specifications/passerelle-ia.md) : en-tête (changement en cours), règles métier (IAG-16 à IAG-19, tests renommés), critères d'acceptation, « Écarts constatés » (sortie complète arrêtée à la borne, jusqu'au correctif), réponses datées à Q-1 à Q-4, DC-1 reporté en DF-IAG-n (tâches 2.5 et 2.6).
- [`/docs/specifications/README.md`](/docs/specifications/README.md) : ligne de la capacité, inventaire OpenSpec, inventaire des diagrammes DF (tâches 2.5 et 2.6).
- arc42 et le glossaire : aucun changement.

## Questions ouvertes

Q-5 de la proposition (motif de rejet d'IAG-07-S5), à trancher avant la tâche 3.2. Q-1 à Q-4 sont répondues le 2026-12-24.
