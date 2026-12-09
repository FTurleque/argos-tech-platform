# Fiche capacité : `passerelle-ia`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `IAG` |
| Spec de référence | [`/openspec/specs/passerelle-ia/spec.md`](/openspec/specs/passerelle-ia/spec.md) |
| Changements archivés | [`2026-11-17-encadrer-appels-ia`](/openspec/changes/archive/2026-11-17-encadrer-appels-ia/proposal.md) |
| Changements en cours | [`enrichir-ma-veille`](/openspec/changes/enrichir-ma-veille/proposal.md) (IAG-06, [PROPOSITION]) |
| Statut de la capacité | livrée |
| Composants (arc42 §5) | `ai-gateway` (`io.argos.aigateway`), `audit` (`JournalAppelsIa`), modules appelants `alerting`, `signal.web`, `impact`, `regintel` |

## Objectif

[EXISTANT — `aigateway/PasserelleIaUnitaireTest`, `chain/ParcoursIaTest`] Utiliser l'IA là où elle apporte de la valeur, sans fuite de données, sans dérive de charge et sans jamais lui laisser une décision. [EXISTANT] Le fournisseur est un modèle local servi par Ollama (licence MIT), coût nul ; ce fournisseur remplace celui d'ADR-0004 (Claude) : [ADR-0029](../architecture/adr/0029-passerelle-ia-ollama-local.md) (Accepté) remplace ADR-0004 ([DÉCISION] — porteur du projet, 2026-11-18).

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Module `alerting` | demande le résumé d'un avis public pour une alerte (`ResumeIaPasserelle`, tâche `resume-alerte`) | [EXISTANT] — `chain/ParcoursIaTest#iag01S1EtIag05S1AlerteAvecResumeIaTraceMentionEtSources` |
| Module `signal.web` | demande le résumé d'une actualité web à la demande de l'utilisateur (tâche `resume-actualite`) | [EXISTANT] — `chain/ParcoursIaTest#iag05S1ResumeIaDUneActualiteWebAvecMentionEtSources` |
| Module `impact` | demande des suggestions de projets après la corrélation (tâche `analyse-correlation`), désactivé par défaut | [EXISTANT] — `chain/ParcoursIaTest#analyseDeCorrelationNeTransmetQueLesProjetsDeLEspaceEtNeCreeAucunImpact` |
| Module `impact` | à la tâche quotidienne du radar, demande s'il faut suggérer de passer à `HOLD` une version recommandée arrivée en fin de support (tâche `suggestion-standard`, [radar-standards](radar-standards.md)) | [EXISTANT] — `impact/SuggestionsRadarTest#rad08S1VersionRecommandeeEnFinDeSupport`, `#rad08S3PasserelleIndisponibleOuAvisContraire` |
| Module `regintel` | à la collecte réglementaire, propose le domaine d'un texte officiel que les règles ne rattachent pas (tâche `domaine-reglementaire`) et le résumé et la date d'effet d'une fiche (tâche `fiche-reglementaire`) | [EXISTANT] — `chain/VeilleReglementaireTest#reg02S1Reg02S2Reg04S1QualificationPuisFichesPrepareesParLIa` |
| Exploitant (porteur du projet) | fixe le plafond, les quotas et le modèle par tâche ; active Ollama (profil `ia`) | [DÉCISION] — Q-1 à Q-3, répondues le 2026-11-16 |
| Fournisseur de modèles (Ollama local) | exécute les requêtes sur le NAS | [DÉCISION] — ADR-0029 (Accepté) |

## Périmètre et exclusions

Inclus :

- [EXISTANT] Passerelle, registre de prompts versionnés, classes de données, filtrage des secrets et des données personnelles, plafond et quotas journaliers, validation des sorties, journal des appels, mention IA.

Exclus :

- Les embeddings et la recherche sémantique (ADR-0015 : différés).
- Un fournisseur distant ou payant.

## Préconditions et déclencheurs

[EXISTANT] Aucune clé d'API. L'IA est désactivée par défaut (`argos.ia.active=false`, variable `ARGOS_IA_ACTIVE`), comme le service `ollama` de `compose.yaml` (profil `ia`) ; activée, elle appelle `argos.ia.ollama.url` (variable `ARGOS_OLLAMA_URL`, défaut `http://localhost:11434` ; `http://ollama:11434` dans `compose.yaml`). Désactivée, aucune demande n'est tracée ni comptée. Activée sans Ollama joignable, chaque demande est refusée comme indisponible et tracée, sa réservation de quota est rendue, et Argos fonctionne en mode déterministe. Déclencheurs : création d'une alerte immédiate, `POST /api/v1/veille-web/actualites/{id}/resume-ia`, corrélation d'un signal (si `argos.ia.analyse-correlation.active=true`), préparation des fiches à la collecte réglementaire, tâche quotidienne du radar.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Demande (`DemandeIa`) | tâche (prompt du registre), espace imputé, entrées nommées et classées, sources | classes PUBLIC ou INTERNAL seulement (IAG-02) ; secrets refusés, données personnelles masquées ; chaque entrée bornée à 8 000 caractères | [EXISTANT] |
| Message au modèle | consignes système du prompt versionné ; entrées entre balises `<donnees>` dans le message utilisateur, chevrons neutralisés | le contenu externe ne peut ni fermer sa balise ni rejoindre les consignes (R-11) | [EXISTANT] |
| Réponse (`ReponseIa`) | issue, champs validés, mention « produit par l'IA », sources, modèle, version du prompt | objet JSON conforme au schéma de la tâche, champs hors schéma ignorés (IAG-04) | [EXISTANT] |
| Résumé d'actualité (API) | `etat`, `methode` (`IA_V1` ou `EXTRAIT_V1`), `texte`, `mention`, `sources` | sans résultat IA : extrait déterministe, sans mention | [EXISTANT] |
| Contenu d'alerte (API, e-mail, IHM) | `resumeIa`, `etatResumeIa`, `mentionResumeIa` et les sources des éléments ; l'e-mail écrit « Résumé (produit par l'IA, à vérifier sur les sources) » à partir de `mentionResumeIa` | mention présente dès qu'un résumé l'est (IAG-05) | [EXISTANT] |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Appel tracé par la passerelle : modèle, version du prompt, jetons, coût (0 €), empreinte SHA-256 des entrées après filtrage (données personnelles masquées), issue ; aucune copie des données | IAG-01 | ADR-0029 (Accepté, remplace ADR-0004) ; décision D2 | [EXISTANT] — `aigateway/PasserelleIaUnitaireTest#iag01S1ResumeDAlerteTraceAvecModelePromptJetonsCoutEtEmpreinte`, `#empreinteCalculeeApresFiltrageSansDonneePersonnelleBrute` |
| Seules PUBLIC et INTERNAL sortent ; jamais de secrets, de jetons ni de données personnelles | IAG-02 | Q-4, répondue le 2026-11-16 | [EXISTANT] — `aigateway/PasserelleIaUnitaireTest#iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee`, `#iag02S2DonneesPubliquesTransmises`, `#secretsRefusesEtDonneesPersonnellesMasquees` ; `aigateway/FiltreDonneesTest#secretsEtJetonsSontRefuses`, `#donneesPersonnellesMasquees` |
| Plafond de 1 000 appels par jour pour l'instance et de 100 par jour et par espace, paramétrables ; au-delà, aucun appel et traitement poursuivi sans IA | IAG-03 | Q-1, Q-2, répondues le 2026-11-16 | [EXISTANT] — `aigateway/PasserelleIaUnitaireTest#iag03S1QuotaDEspaceEpuiseRefuseSansAppel`, `#plafondDeLInstanceAtteintRefuseToutAppel` ; `aigateway/PasserelleIaTest#iag03S1ReservationRefuseeAnnuleLIncrementDeLInstance` ; `chain/ParcoursIaTest#iag03S1QuotaDEspaceEpuiseAlerteDiffuseeSansResume` ; valeurs : `application.properties` (`argos.ia.plafond-instance-jour`, `argos.ia.quota-espace-jour`) |
| Modèle `qwen2.5:1.5b` par défaut, remplaçable par tâche (`argos.ia.modeles.<tâche>`) | IAG-01 | Q-3, répondue le 2026-11-16 | [EXISTANT] — `aigateway/PasserelleIaUnitaireTest#modeleRemplacableParTache` ; défaut : `application.properties` (`argos.ia.modele`) |
| Sortie validée par schéma, rejetée et journalisée sinon | IAG-04 | ADR-0029 (Accepté, remplace ADR-0004) ; QS-15 | [EXISTANT] — `aigateway/PasserelleIaUnitaireTest#iag04S1FicheSansDateDEffetRejeteeEtJournalisee`, `#qs15SortiesNonConformesRejetees` |
| Mention « produit par l'IA » et sources avec tout contenu produit | IAG-05 | ADR-0029 (Accepté, remplace ADR-0004) ; AFF-02 | [EXISTANT], sauf la justification d'une suggestion de standard servie par MCP (écart ci-dessous) — `chain/ParcoursIaTest#iag01S1EtIag05S1AlerteAvecResumeIaTraceMentionEtSources`, `#iag05S1ResumeIaDUneActualiteWebAvecMentionEtSources`, `mcp/ReglementaireMcpTest#iag05S1ResumeIaParMcpPorteLaMentionEtSesSources`, `argos-ui/tests/resume-ia.test.mjs` |
| Prompt modifié sans nouvelle version : démarrage refusé | IAG-01 | décision locale | [EXISTANT] — `aigateway/RegistrePrompts.java` (`verifier`, refus au démarrage) ; `aigateway/PasserelleIaTest#registreDesPromptsVersionnesInscritAuDemarrage` prouve l'inscription des empreintes, aucun test ne prouve le refus (voir « Écarts constatés ») |

## Droits d'accès et restrictions

[EXISTANT] Seuls les modules d'Argos appellent la passerelle, par son contrat (`PasserelleIa`, `DemandeIa`, `ReponseIa`) ; l'adaptateur Ollama et les quotas restent internes (règle ArchUnit `seuleLaPasserelleConnaitLeFournisseur`). Le résumé d'une actualité n'est produit que pour une actualité visible de l'appelant sous le rôle `argos_app` (404 et refus journalisé sinon), partage la limite de débit de la veille web et est imputé au quota journalier du compte demandeur (`argos.ia.quota-compte-jour`, 20 par défaut) ; un résumé produit est gardé en mémoire (500 au plus, 24 h) pour la même actualité, le même contenu, la même version de prompt et le même modèle, et sert sans nouvel appel tout compte qui voit l'actualité. Les tables `ia_appel`, `ia_quota_jour` et `ia_prompt` ne sont accessibles qu'à l'utilisateur de connexion : `argos_app` n'y a aucun droit (vérifié par `aigateway/PasserelleIaTest#roleApplicatifSansAucunDroitSurLesTablesDeLaPasserelle`).

## Effets de bord observables

[EXISTANT] Appels HTTP au serveur Ollama configuré (aucune redirection suivie, aucun mandataire, réponse bornée à 1 Mio et au délai `argos.ia.delai`) ; lignes du journal `ia_appel` ; compteurs journaliers `ia_quota_jour` ; empreintes des prompts dans `ia_prompt`.

## Qualités mesurables

- [EXISTANT] QS-08 : plafond et quotas vérifiés par compteurs atomiques (`aigateway/PasserelleIaTest#iag03S1ReservationRefuseeAnnuleLIncrementDeLInstance`, `#restitutionRetireUnAppelAChaquePortee` ; `chain/ParcoursIaTest#iag03S1QuotaDEspaceEpuiseAlerteDiffuseeSansResume`).
- [EXISTANT] QS-09 : aucune entrée CONFIDENTIAL, RESTRICTED ou contenant un secret ne parvient au fournisseur simulé (`aigateway/PasserelleIaUnitaireTest#iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee`, `#secretsRefusesEtDonneesPersonnellesMasquees`).
- [EXISTANT] QS-15 : sorties non JSON, hors schéma, vides, trop longues ou de date non ISO rejetées (`aigateway/PasserelleIaUnitaireTest#qs15SortiesNonConformesRejetees`).
- [QUESTION] Latence et mémoire de `qwen2.5:1.5b` sur le DS1522+ : non mesurées (ADR-0029, méthode de validation).

## Diagrammes

### DF-IAG-1 — Un résumé est-il produit ?

- **Question** : dans quels cas un élément reçoit-il un résumé produit par l'IA ?
- **Type** : organigramme
- **Portée** : comportement implémenté
- **Exigences** : IAG-02, IAG-03, IAG-04

```mermaid
flowchart TD
    A["Résumé demandé"] --> B{"Données PUBLIC<br/>ou INTERNAL, sans secret ?"}
    B -- "non" --> X["Pas de résumé<br/>refus journalisé"]
    B -- "oui" --> C{"Plafond de l'instance et<br/>quota de l'espace disponibles ?"}
    C -- "non" --> X
    C -- "oui" --> D["Appel au modèle local"]
    D --> E{"Sortie conforme<br/>au schéma ?"}
    E -- "non ou modèle injoignable" --> X
    E -- "oui" --> F["Résumé diffusé<br/>marqué IA, avec sources"]
```

À chaque refus, l'élément est diffusé sans résumé : l'IA n'est jamais bloquante.

## Critères d'acceptation

Scénarios IAG-01-S1 à IAG-05-S1 du changement ; QS-08, QS-09, QS-15. Preuves : matrice de [`tasks.md`](/openspec/changes/archive/2026-11-17-encadrer-appels-ia/tasks.md#matrice-de-traçabilité).

## Interprétations introduites par un changement

- [EXISTANT] Refus au-delà du plafond plutôt que bascule vers un autre modèle (décision D1 de `encadrer-appels-ia`) — `aigateway/PasserelleIaUnitaireTest#plafondDeLInstanceAtteintRefuseToutAppel`.
- Le résumé d'une alerte est imputé au premier espace concerné dont le quota n'est pas épuisé ; une actualité personnelle n'est imputée qu'au plafond de l'instance. [EXISTANT — `alerting/ResumeIaPasserelle.java` (`resumer`), `signal/web/ResumesIaActualites.java` ; aucun test ne vise le choix du premier espace]
- [EXISTANT] Les secrets font refuser toute la demande ; les données personnelles (adresses électroniques, numéros de téléphone, IBAN) sont masquées, leur nombre seul étant tracé — `aigateway/PasserelleIaUnitaireTest#secretsRefusesEtDonneesPersonnellesMasquees`.
- L'analyse complémentaire de la corrélation, qui transmet des noms de projets (INTERNAL), est désactivée par défaut ; elle ne mêle jamais deux espaces dans un appel. [EXISTANT — `chain/ParcoursIaTest#analyseDeCorrelationNeTransmetQueLesProjetsDeLEspaceEtNeCreeAucunImpact`, `application.properties` (`argos.ia.analyse-correlation.active`)]
- [EXISTANT] Aucun nouvel essai automatique après une panne du modèle : l'élément reste sans résumé — `aigateway/PasserelleIaUnitaireTest#fournisseurIndisponibleOuTropLentDonneUnRefusSansException`.
- [EXISTANT] L'IA est désactivée par défaut (`application.properties`, `argos.ia.active`), comme le service `ollama` ; une réservation est rendue quand le fournisseur n'a pas pu être joint (connexion refusée ou impossible, adresse introuvable), pas quand il a répondu en erreur ou trop tard — `aigateway/PasserelleIaUnitaireTest#reservationRendueQuandLeFournisseurNEstPasJoint`.
- [EXISTANT] Une demande explicite d'un utilisateur (résumé d'une actualité) est aussi imputée à un quota journalier par compte (20 par défaut, issue `QUOTA_COMPTE`), et un résumé d'actualité produit est gardé en mémoire : un compte ne peut pas épuiser seul le plafond de l'instance — `aigateway/PasserelleIaUnitaireTest#quotaDuCompteDemandeurEpuiseRefuseSansAppel`, `chain/ParcoursIaTest#resumeIaDUneActualiteSansIaOuAuDelaDuQuotaDuCompte`.
- [EXISTANT] L'empreinte des entrées est calculée après filtrage : deux entrées qui ne diffèrent que par une donnée personnelle masquée ont la même empreinte — `aigateway/PasserelleIaUnitaireTest#empreinteCalculeeApresFiltrageSansDonneePersonnelleBrute`.

## Écarts constatés

- Le refus de démarrage d'un prompt modifié sans nouvelle version (`aigateway/RegistrePrompts.java`, `exigerEmpreinteInchangee`) n'a aucun test : seule l'inscription des empreintes est prouvée (`aigateway/PasserelleIaTest#registreDesPromptsVersionnesInscritAuDemarrage`).
- Le mode dégradé, la mention et les sources sont vérifiés par l'API REST et des tests unitaires de l'IHM. Les parcours Playwright vérifient la mention « produit par l'IA » d'une fiche réglementaire, sur des données préparées, dans les quatre mises en page du portail (`e2e/tests/veille.spec.ts`) et dans la mise en page « gazette » du client desktop (`e2e/desktop/affichage.spec.ts`) ; aucun test n'appelle un modèle réel.
- Par MCP, un résumé de fiche venu du modèle porte la mention (`mentionIa`) et ses sources (`sourcesResumeIa`, l'adresse du texte officiel) dans `get_regulatory_changes`, et il est rendu dans `resumeIa`, balisé et tronqué comme contenu externe, jamais dans `resumeValide`, réservé au résumé de l'expert. [EXISTANT — `mcp/ReglementaireMcpTest#iag05S1ResumeIaParMcpPorteLaMentionEtSesSources`, `mcp/ReglementaireMcpTest#mcp05S2ResumeIaBaliseEtAbsentDuResumeValide`, `mcp/OutilsReglementaires.java` ; changement archivé le 2026-12-09, [`mentionner-ia-dans-mcp`](/openspec/changes/archive/2026-12-09-mentionner-ia-dans-mcp/proposal.md)]
- La justification d'une suggestion de standard rédigée par le modèle, une fois la suggestion acceptée par un administrateur, devient la justification de l'entrée du référentiel (`catalog/standard/ReferentielEspace#decider`) : `get_technology_standard` et `check_dependency` la restituent sans la mention « produit par l'IA » ni ses sources (IAG-05).
- Les suggestions de l'analyse complémentaire de la corrélation ne sont restituées ni par l'API ni par l'IHM, et ne portent pas la mention IAG-05 : activée, l'analyse consomme les quotas des espaces sans résultat visible. Ses appels se font à la suite, un par espace, dans le fil de la corrélation, chacun borné par `argos.ia.delai`.
- L'alerte attend son résumé au plus `argos.alerting.resume-ia.delai-max` (10 s), alors qu'un appel à Ollama peut durer `argos.ia.delai` (60 s) et que le service traite une requête à la fois : sur un NAS, un résumé tardif est abandonné (état `INDISPONIBLE`) alors que l'appel, qui se poursuit, est compté et peut être tracé `PRODUIT`. La mesure sur le DS1522+ prévue par ADR-0029 fixera ces délais.
- Les motifs de secrets (`token|secret|jeton` suivis de `:` ou `=`), de téléphone et d'IBAN peuvent refuser ou masquer un contenu public légitime ; le traitement continue alors sans IA.
