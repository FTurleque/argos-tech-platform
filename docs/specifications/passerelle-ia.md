# Fiche capacité : `passerelle-ia`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `IAG` |
| Spec de référence | [`/openspec/specs/passerelle-ia/spec.md`](/openspec/specs/passerelle-ia/spec.md) |
| Changements archivés | [`2026-11-17-encadrer-appels-ia`](/openspec/changes/archive/2026-11-17-encadrer-appels-ia/proposal.md) |
| Changement archivé du 2026-12-11 | [`enrichir-ma-veille`](/openspec/changes/archive/2026-12-11-enrichir-ma-veille/proposal.md) (IAG-06) |
| Changement archivé du 2026-12-13 | [`fiabiliser-resumes-ia`](/openspec/changes/archive/2026-12-13-fiabiliser-resumes-ia/proposal.md) (IAG-07, IAG-08) |
| Changement archivé du 2026-12-13 | [`motiver-les-rejets-ia`](/openspec/changes/archive/2026-12-13-motiver-les-rejets-ia/proposal.md) (IAG-09) |
| Changement en cours | [`fournisseur-heimdall`](/openspec/changes/fournisseur-heimdall/proposal.md) (IAG-10 à IAG-12) ; [`heimdall-reseau-interne`](/openspec/changes/heimdall-reseau-interne/proposal.md) (IAG-13 à IAG-15) |
| Changement en cours | [`inscrire-quotas-et-refus-de-la-passerelle-ia`](/openspec/changes/inscrire-quotas-et-refus-de-la-passerelle-ia/proposal.md) (IAG-01 à IAG-08 modifiées, IAG-16 à IAG-19) |
| Statut de la capacité | livrée |
| Composants (arc42 §5) | `ai-gateway` (`io.argos.aigateway`), `audit` (`JournalAppelsIa`), modules appelants `alerting`, `signal.web`, `impact`, `regintel`, `api` (« Ma veille » et « Actualités », par `signal.web`) |

## Objectif

[EXISTANT — `aigateway/PasserelleIaUnitaireTest`, `chain/ParcoursIaTest`] Utiliser l'IA là où elle apporte de la valeur, sans fuite de données, sans dérive de charge et sans jamais lui laisser une décision. [EXISTANT] Le fournisseur est un modèle local servi par Ollama (licence MIT), coût nul ; ce fournisseur remplace celui d'ADR-0004 (Claude) : [BE-0029](../architecture/adr/BE-0029-passerelle-ia-ollama-local.md) (Accepté) remplace ADR-0004 ([DÉCISION] — porteur du projet, 2026-11-18).

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Module `alerting` | demande le résumé d'un avis public pour une alerte (`ResumeIaPasserelle`, tâche `resume-alerte`) | [EXISTANT] — `chain/ParcoursIaTest#iag01S1EtIag05S1AlerteAvecResumeIaTraceMentionEtSources` |
| Module `signal.web` | demande le résumé d'une actualité web à la demande de l'utilisateur (tâche `resume-actualite`) | [EXISTANT] — `chain/ParcoursIaTest#iag05S1ResumeIaDUneActualiteWebAvecMentionEtSources` |
| Module `signal.web` | à la lecture de « Ma veille » et d'« Actualités » par un utilisateur qui a choisi « faits et résumé », demande en arrière-plan le résumé des actualités et des avis de sécurité qui n'en ont pas (tâches `resume-actualite` et `resume-avis`, `ResumesVeille`, `ProductionResumes`) | [EXIGENCE] — `enrichir-ma-veille` (archivé) ; `aigateway/ProductionResumesTest`, `api/veille/ResumesVeilleTest` |
| Module `impact` | demande des suggestions de projets après la corrélation (tâche `analyse-correlation`), désactivé par défaut | [EXISTANT] — `chain/ParcoursIaTest#analyseDeCorrelationNeTransmetQueLesProjetsDeLEspaceEtNeCreeAucunImpact` |
| Module `impact` | à la tâche quotidienne du radar, demande s'il faut suggérer de passer à `HOLD` une version recommandée arrivée en fin de support (tâche `suggestion-standard`, [radar-standards](radar-standards.md)) | [EXISTANT] — `impact/SuggestionsRadarTest#rad08S1VersionRecommandeeEnFinDeSupport`, `#rad08S3PasserelleIndisponibleOuAvisContraire` |
| Module `regintel` | à la collecte réglementaire, propose le domaine d'un texte officiel que les règles ne rattachent pas (tâche `domaine-reglementaire`) et le résumé et la date d'effet d'une fiche (tâche `fiche-reglementaire`) | [EXISTANT] — `chain/VeilleReglementaireTest#reg02S1Reg02S2Reg04S1QualificationPuisFichesPrepareesParLIa` |
| Exploitant (porteur du projet) | fixe le plafond, les quotas et le modèle par tâche ; active Ollama (profil `ia`) | [DÉCISION] — Q-1 à Q-3, répondues le 2026-11-16 |
| Fournisseur de modèles (Ollama local) | exécute les requêtes sur le NAS | [DÉCISION] — BE-0029 (Accepté) |

## Périmètre et exclusions

Inclus :

- [EXISTANT] Passerelle, registre de prompts versionnés, classes de données, filtrage des secrets et des données personnelles, plafond et quotas journaliers, validation des sorties, journal des appels, mention IA.

Exclus :

- Les embeddings et la recherche sémantique (DATA-0054 : différés).
- Un fournisseur distant ou payant.

## Préconditions et déclencheurs

[EXISTANT] Aucune clé d'API. L'IA est désactivée par défaut (`argos.ia.active=false`, variable `ARGOS_IA_ACTIVE`), comme le service `ollama` de `compose.yaml` (profil `ia`) ; activée, elle appelle `argos.ia.ollama.url` (variable `ARGOS_OLLAMA_URL`, défaut `http://localhost:11434` ; `http://ollama:11434` dans `compose.yaml`). Désactivée, aucune demande n'est tracée ni comptée, sauf la demande d'un résumé d'élément de veille, tracée `DESACTIVEE` (IAG-06-S3, voir les limites). Activée sans Ollama joignable, chaque demande est refusée comme indisponible et tracée, sa réservation de quota est rendue, et Argos fonctionne en mode déterministe. Déclencheurs : création d'une alerte immédiate, `POST /api/v1/veille-web/actualites/{id}/resume-ia`, lecture de « Ma veille » ou d'« Actualités » avec le contenu « faits et résumé » (IAG-06), corrélation d'un signal (si `argos.ia.analyse-correlation.active=true`), préparation des fiches à la collecte réglementaire, tâche quotidienne du radar.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Demande (`DemandeIa`) | tâche (prompt du registre), espace imputé, entrées nommées et classées, sources | classes PUBLIC ou INTERNAL seulement (IAG-02) ; secrets refusés, données personnelles masquées ; chaque entrée bornée à 8 000 caractères | [EXISTANT] |
| Message au modèle | consignes système du prompt versionné ; entrées entre balises `<donnees>` dans le message utilisateur, chevrons neutralisés | le contenu externe ne peut ni fermer sa balise ni rejoindre les consignes (R-11) | [EXISTANT] |
| Réponse (`ReponseIa`) | issue, champs validés, mention « produit par l'IA », sources, modèle, version du prompt | objet JSON conforme au schéma de la tâche, champs hors schéma ignorés (IAG-04) | [EXISTANT] |
| Résumé d'actualité (API) | `etat`, `methode` (`IA_V<version>`, version du prompt `resume-actualite`, ou `EXTRAIT_V1`), `texte`, `mention`, `sources` | sans résultat IA : extrait déterministe, sans mention | [EXISTANT] |
| Résumé d'un élément de veille (IAG-06, API) | `resume` et `mentionIa` de chaque actualité de `GET /api/v1/me/actualites` et de chaque avis de sécurité de `GET /api/v1/me/veille`, présents seulement avec le contenu `FAITS_ET_RESUME` et si le résumé est produit ; contenu choisi par `PUT /api/v1/preferences/contenu` (`FAITS` par défaut, `FAITS_ET_RESUME`), relu par `GET /api/v1/preferences` (`contenu`, `contenuChoisi`) ; valeur inconnue : 400 `CONTENU_INCONNU` | [EXIGENCE] — `enrichir-ma-veille` (archivé) ; `api/preference/PreferencesContenuTest`, `api/veille/ResumesVeilleTest` |
| Contenu d'alerte (API, e-mail, IHM) | `resumeIa`, `etatResumeIa`, `mentionResumeIa` et les sources des éléments ; l'e-mail écrit « Résumé (produit par l'IA, à vérifier sur les sources) » à partir de `mentionResumeIa` | mention présente dès qu'un résumé l'est (IAG-05) | [EXISTANT] |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Appel tracé par la passerelle : modèle, version du prompt, jetons, coût (0 €), empreinte SHA-256 des entrées après filtrage (données personnelles masquées), issue ; aucune copie des données | IAG-01 | BE-0029 (Accepté, remplace ADR-0004) ; décision D2 | [EXISTANT] — `aigateway/PasserelleIaUnitaireTest#iag01S1ResumeDAlerteTraceAvecModelePromptJetonsCoutEtEmpreinte`, `#empreinteCalculeeApresFiltrageSansDonneePersonnelleBrute` |
| Seules PUBLIC et INTERNAL sortent ; jamais de secrets, de jetons ni de données personnelles | IAG-02 | Q-4, répondue le 2026-11-16 | [EXISTANT] — `aigateway/PasserelleIaUnitaireTest#iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee`, `#iag02S2DonneesPubliquesTransmises`, `#secretsRefusesEtDonneesPersonnellesMasquees` ; `aigateway/FiltreDonneesTest#secretsEtJetonsSontRefuses`, `#donneesPersonnellesMasquees` |
| Plafond de 1 000 appels par jour pour l'instance et de 100 par jour et par espace, paramétrables ; au-delà, aucun appel et traitement poursuivi sans IA | IAG-03 | Q-1, Q-2, répondues le 2026-11-16 | [EXISTANT] — `aigateway/PasserelleIaUnitaireTest#iag03S1QuotaDEspaceEpuiseRefuseSansAppel`, `#plafondDeLInstanceAtteintRefuseToutAppel` ; `aigateway/PasserelleIaTest#iag03S1ReservationRefuseeAnnuleLIncrementDeLInstance` ; `chain/ParcoursIaTest#iag03S1QuotaDEspaceEpuiseAlerteDiffuseeSansResume` ; valeurs : `application.properties` (`argos.ia.plafond-instance-jour`, `argos.ia.quota-espace-jour`) |
| Modèle `qwen2.5:1.5b` par défaut, remplaçable par tâche (`argos.ia.modeles.<tâche>`) | IAG-01 | Q-3, répondue le 2026-11-16 | [EXISTANT] — `aigateway/PasserelleIaUnitaireTest#modeleRemplacableParTache` ; défaut : `application.properties` (`argos.ia.modele`) |
| Sortie validée par schéma, rejetée et journalisée sinon | IAG-04 | BE-0029 (Accepté, remplace ADR-0004) ; QS-15 | [EXISTANT] — `aigateway/PasserelleIaUnitaireTest#iag04S1FicheSansDateDEffetRejeteeEtJournalisee`, `#qs15SortiesNonConformesRejetees` |
| Mention « produit par l'IA » et sources avec tout contenu produit | IAG-05 | BE-0029 (Accepté, remplace ADR-0004) ; AFF-02 | [EXISTANT], sauf la justification d'une suggestion de standard servie par MCP (écart ci-dessous) — `chain/ParcoursIaTest#iag01S1EtIag05S1AlerteAvecResumeIaTraceMentionEtSources`, `#iag05S1ResumeIaDUneActualiteWebAvecMentionEtSources`, `mcp/ReglementaireMcpTest#iag05S1ResumeIaParMcpPorteLaMentionEtSesSources`, `argos-ui/tests/resume-ia.test.mjs` |
| Résumé d'un élément de veille : la lecture de la page ne fait jamais d'appel au modèle ; elle ne fait que demander le résumé, produit en arrière-plan par un exécuteur borné (un fil, 64 demandes en file), idempotent par sa clé (nature, élément, version du prompt), conservé dans `ia_resume` tant que la règle `resumes-ia` le permet (365 jours) ; un refus, un quota épuisé, une panne ou une file pleine laissent les faits seuls, la clé en échec n'est redemandée qu'après `argos.ia.resumes.nouvel-essai` (15 min), un refus de quota ne retarde que l'espace imputé et le plafond de l'instance diffère la clé pour tous les espaces, sauf le sous-budget des éléments sans espace, rendu comme plafond de l'instance, qui ne diffère que les demandes sans espace | IAG-06 | `enrichir-ma-veille` D1 ; décision du porteur du 2026-12-03 | [EXIGENCE] — `enrichir-ma-veille` (archivé) ; `aigateway/ProductionResumesTest#iag06S2DemandeRendueSansAttendreLeModele`, `#demandeIdempotenteParSaCle`, `#resumeDejaConserveParUneAutreInstance`, `#iag06S3QuotaDEspaceEpuise`, `#iag06S3ModeleEnPanneNouvelEssaiApresLeDelai`, `#quotaEpuiseDUnEspaceNeBloquePasLesAutresEspaces`, `#plafondDeLInstanceDiffereLaCleSansRejouerLeRefusPourUnAutreEspace`, `#sousBudgetSansEspaceEpuiseNeDifferePasLaClePourUnEspace`, `#filePleineRefuseSansBloquerLAppelant`, `#erreurImprevueCompteeSansPropagationNiResumeConserve` ; `api/veille/ResumesVeilleTest#iag06S2ResumeAbsentPuisS1ResumeDisponible`, `#iag06S3PlafondDeLInstanceAtteint`, `#iag06S3ModeleEnPanneFaitsSeuls` |
| Avec « faits seuls » (défaut), aucun résumé n'est lu ni demandé ; la préférence ne se lit qu'une fois par requête et le résumé d'une page se lit en une requête sous RLS, jamais par élément | IAG-06 | décision du porteur du 2026-12-03 ; mesure 3.4 de `enrichir-ma-veille` | [EXIGENCE] — `enrichir-ma-veille` (archivé) ; `api/veille/ResumesVeilleTest#iag06S4FaitsSeulsAucuneLectureNiAppel`, `api/preference/PreferencesContenuTest#iag06S4ChoixRetrouveParTousLesClients` |
| Un contenu piégé dans un article ne modifie aucune donnée d'impact, de droit ni de préférence : le modèle ne reçoit que des entrées publiques entre balises et le résumé est conservé comme texte | IAG-06 | WEB-04 | [EXIGENCE] — `enrichir-ma-veille` (archivé) ; `aigateway/ProductionResumesTest#iag06S5ContenuPiegeNeModifieAucuneDonneeMetier` |
| Sortie du modèle bornée à `argos.ia.jetons-sortie-max` jetons (400), remplaçable par tâche (`argos.ia.jetons-sortie-max.<tâche>`) et transmise à Ollama (`num_predict`) ; borne nulle ou négative : démarrage refusé ; une sortie qu'Ollama signale arrêtée à la borne (`done_reason` à `length`) est rejetée (`SORTIE_INVALIDE`), JSON complet ou non | IAG-07 | recette R-9 du 2026-12-11 ; `fiabiliser-resumes-ia` D1, D2 ; [DÉCISION — porteur du projet, 2026-12-11] Q-1 (400 jetons), Q-2 (valeur fixe, sans variable `ARGOS_*`) | [EXIGENCE] — `fiabiliser-resumes-ia` (archivé) ; recette R-10 ; `aigateway/ollama/FournisseurOllamaTest#iag07S1SortieBorneeEnJetonsDansLaRequete`, `#iag07S2SortieCoupeeALaBorneRendueTelleQuelleEtSignalee`, `#iag07S2ArretALaBorneSignaleMemeAvecUnJsonComplet` ; `aigateway/PasserelleIaUnitaireTest#iag07S1BorneDeSortieTransmiseEtRemplacableParTache`, `#iag07S1BorneNonPositiveRefuseeAuDemarrage`, `#iag07S2SortieCoupeeALaBorneRejetee`, `#iag07S2SortieCoupeeALaBorneRejeteeMemeAvecUnJsonComplet` |
| Résumés d'alerte, d'actualité et d'avis (prompts en version 4) : français imposé même pour une source anglaise, aucune recommandation ni action absente des données ; tout champ texte qui contient une lettre hors alphabet latin (hors lettres grecques) ou rédigé pour l'essentiel en anglais est rejeté (`SORTIE_INVALIDE`) par un contrôle heuristique, de même qu'un résumé d'au moins six mots sans marqueur français ou qui recopie l'essentiel d'une entrée ; les étiquettes « Titre : » et « Texte : » recopiées des entrées sont retirées du résumé, et un résumé qui ne contient qu’elles est rejeté ; un résumé de veille dont la sortie est rejetée n'est redemandé qu'après `argos.ia.resumes.nouvel-essai-sortie-invalide` (un jour) ; la fidélité au sens de la source n'est vérifiée par aucun contrôle | IAG-08 | recette R-9 du 2026-12-11 ; `fiabiliser-resumes-ia` D3, D4, D5, D6, D7 ; [DÉCISION — porteur du projet, 2026-12-11] Q-3 (un jour) | [EXIGENCE] — `fiabiliser-resumes-ia` (archivé) ; recette R-10 ; `aigateway/LangueSortieTest` ; `aigateway/CopieEntreeTest` ; `aigateway/PasserelleIaUnitaireTest#iag08S1ResumeEnAnglaisRejete`, `#iag08S1ResumeFrancaisCitantUnTitreAnglaisAdmis`, `#iag08S1ResumeEnChinoisRejete`, `#iag08S1ResumeQuiRecopieLeTitreRejete`, `#iag08S1ResumeFrancaisReformulantLeTitreAdmis`, `#iag08S2ConsignesDesResumesImposentLeFrancaisSansRecommandationAjoutee`, `#iag08S3EtiquettesDesEntreesRetirees` ; `aigateway/ProductionResumesTest#sortieRejeteeRedemandeeSeulementApresSonDelaiPropre` |
| Chaque sortie rejetée est comptée par tâche et par motif dans `argos_ia_sorties_rejetees_total{tache, motif}` et son motif écrit au journal (INFO) avec les jetons de sortie et leur borne : `COUPEE_A_LA_BORNE` (arrêt à la borne signalé par le fournisseur), `JSON_ILLISIBLE`, `SCHEMA`, `HORS_BORNE`, `LANGUE`, `COPIE_ENTREE`, `LIEN_INCONNU`, le premier contrôle qui échoue donnant le motif ; ni la métrique ni le journal ne portent le texte du modèle ou les entrées | IAG-09 | recette R-10 du 2026-12-13 ; IAG-01 ; ADR-0036 ; `motiver-les-rejets-ia` D1, D2 | [EXIGENCE] — `motiver-les-rejets-ia` (archivé) ; recette R-14 ; `aigateway/PasserelleIaUnitaireTest#iag09S1ChaqueRejetCompteParTacheEtMotif`, `#iag09S2MotifJournaliseSansTexteDuModeleNiEntrees` |
| Prompt modifié sans nouvelle version : démarrage refusé | IAG-01 | décision locale | [EXISTANT] — `aigateway/RegistrePrompts.java` (`verifier`, refus au démarrage) ; `aigateway/PasserelleIaTest#registreDesPromptsVersionnesInscritAuDemarrage` prouve l'inscription des empreintes, aucun test ne prouve le refus (voir « Écarts constatés ») |
| HEIMDALL, passerelle locale, sert les seules tâches `resume-alerte`, `resume-actualite` et `resume-avis` quand `argos.ia.heimdall.active` vaut `true` (`false` par défaut) ; les autres tâches restent sur Ollama, sans repli d'un fournisseur sur l'autre ; démarrage refusé sans jeton, avec une adresse non http(s) ou un délai d'au plus 30 s | IAG-10 | décision du porteur du 2026-12-14 ; BE-0052 (Proposé) | [PROPOSITION — `fournisseur-heimdall`] — `aigateway/FournisseurModeleParTacheTest`, `aigateway/heimdall/FournisseurHeimdallTest#configurationIncompleteOuDangereuseRefuseeAuDemarrage`, `aigateway/ParcoursHeimdallTest` |
| Panne de HEIMDALL : absence de résumé, une seule émission ; quota rendu pour les refus 400, 401, 403, 413, 415, 422 et 429, compté pour toute autre issue ; ni jeton ni texte au journal | IAG-11 | dépôt HEIMDALL, adaptateur H-08 ; T05 | [PROPOSITION — `fournisseur-heimdall`] — `aigateway/ParcoursHeimdallTest#t05MoteurIndisponibleDonneUneAbsenceSansRepli`, `#refusAvantInferenceRendLeQuota`, `aigateway/heimdall/FournisseurHeimdallTest#aucuneRepetitionAutomatique` |
| `argos.ia.heimdall.active` à `false` : toutes les tâches repassent par Ollama | IAG-12 | décision du porteur du 2026-12-14 ; BE-0052 ; T10 | [PROPOSITION — `fournisseur-heimdall`] — `aigateway/RetourOllamaTest`, `aigateway/FournisseurModeleParTacheTest#retourArriereParLaSeuleActivation` |
| HEIMDALL est joint en `http` hors de la boucle locale seulement vers un hôte déclaré par `argos.ia.heimdall.hotes-http` (vide par défaut) : nom de service sans point ou `host.docker.internal` ; toute autre entrée refuse le démarrage | IAG-13 | rapports H-10 du dépôt HEIMDALL (2026-12-15) ; BE-0052 | [PROPOSITION — `heimdall-reseau-interne`] — `aigateway/heimdall/FournisseurHeimdallTest#httpVersUnHoteDeclareAccepte`, `#httpVersUnHoteNonDeclareRefuse`, `#declarationTropLargeRefuseeAuDemarrage` |
| La lecture de la réponse d'un fournisseur (HEIMDALL, Ollama) est interrompue à l'échéance du délai de la demande : panne ordinaire, quota compté, aucune répétition | IAG-14 | rapports H-10 du dépôt HEIMDALL (2026-12-15) ; ARCH-0053 | [PROPOSITION — `heimdall-reseau-interne`] — `commun/http/LectureBorneeTest#uneLectureFigeeEstInterrompueALEcheanceEtLeFluxFerme`, `aigateway/heimdall/FournisseurHeimdallTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai`, `aigateway/ollama/FournisseurOllamaTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai` |
| Un résumé qui contient un lien absent de toutes les entrées est rejeté, motif `LIEN_INCONNU` (adresse en http, https ou www., casse et ponctuation finale ignorées) | IAG-15 | décision du porteur du 2026-12-15 ; rapports H-10 du dépôt HEIMDALL | [PROPOSITION — `heimdall-reseau-interne`] — `aigateway/ValidationSortieAvisHostilesTest#lienAjouteParLAvisRejete`, `#lienSansSchemaAjouteParLAvisRejete`, `#lienDeLAvisConservePasse` |

## Droits d'accès et restrictions

[EXISTANT] Seuls les modules d'Argos appellent la passerelle, par son contrat (`PasserelleIa`, `DemandeIa`, `ReponseIa`) ; l'adaptateur Ollama et les quotas restent internes (règle ArchUnit `seuleLaPasserelleConnaitLeFournisseur`). Le résumé d'une actualité n'est produit que pour une actualité visible de l'appelant sous le rôle `argos_app` (404 et refus journalisé sinon), partage la limite de débit de la veille web et est imputé au quota journalier du compte demandeur (`argos.ia.quota-compte-jour`, 20 par défaut) ; un résumé produit est gardé en mémoire (500 au plus, 24 h) pour la même actualité, le même contenu, la même version de prompt et le même modèle, et sert sans nouvel appel tout compte qui voit l'actualité. Les tables `ia_appel`, `ia_quota_jour` et `ia_prompt` ne sont accessibles qu'à l'utilisateur de connexion : `argos_app` n'y a aucun droit (vérifié par `aigateway/PasserelleIaTest#roleApplicatifSansAucunDroitSurLesTablesDeLaPasserelle`).

[EXISTANT — `enrichir-ma-veille` (archivé)] La table `ia_resume`, propriétaire `aigateway`, n'est écrite que par l'utilisateur de connexion (la production se fait hors requête) ; `argos_app` la lit sous une politique alignée sur l'élément : le résumé d'une actualité n'est lisible que par un compte qui voit l'actualité, celui d'un avis de sécurité l'est comme l'avis, donnée publique (`chain/MigrationV49Test`, `api/veille/ResumesVeilleTest#resumeLuSeulementParUnCompteQuiVoitLActualite`). Le résumé n'est jamais imputé au quota du compte qui consulte : il l'est au quota de l'espace de l'élément (le premier espace concerné pour un avis) et au plafond de l'instance, une actualité personnelle au seul plafond de l'instance.

## Effets de bord observables

[EXISTANT] Appels HTTP au serveur Ollama configuré (aucune redirection suivie, aucun mandataire, réponse bornée à 1 Mio et au délai `argos.ia.delai`) ; lignes du journal `ia_appel` ; compteurs journaliers `ia_quota_jour` ; empreintes des prompts dans `ia_prompt` ; [EXISTANT — `enrichir-ma-veille` (archivé)] lignes de `ia_resume` et compteurs `argos_ia_resumes_total{nature, issue}` (`PRODUIT`, `REFUSE`, `ECHEC`, `DIFFEREE`, `FILE_PLEINE`, `DEJA_CONSERVE`, `DESACTIVEE`) ; [PROPOSITION — `motiver-les-rejets-ia`] compteurs `argos_ia_sorties_rejetees_total{tache, motif}` et motif de chaque rejet au journal du serveur.

## Qualités mesurables

- [EXISTANT] QS-08 : plafond et quotas vérifiés par compteurs atomiques (`aigateway/PasserelleIaTest#iag03S1ReservationRefuseeAnnuleLIncrementDeLInstance`, `#restitutionRetireUnAppelAChaquePortee` ; `chain/ParcoursIaTest#iag03S1QuotaDEspaceEpuiseAlerteDiffuseeSansResume`).
- [EXISTANT] QS-09 : aucune entrée CONFIDENTIAL, RESTRICTED ou contenant un secret ne parvient au fournisseur simulé (`aigateway/PasserelleIaUnitaireTest#iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee`, `#secretsRefusesEtDonneesPersonnellesMasquees`).
- [EXISTANT] QS-15 : sorties non JSON, hors schéma, vides, trop longues ou de date non ISO rejetées (`aigateway/PasserelleIaUnitaireTest#qs15SortiesNonConformesRejetees`).
- [QUESTION] Latence et mémoire de `qwen2.5:1.5b` sur le DS1522+ : non mesurées (BE-0029, méthode de validation).
- [EXISTANT — `enrichir-ma-veille` (archivé)] Lecture d'« Actualités » et de « Ma veille » : une lecture de préférence par requête, et avec « faits et résumé » une seule lecture groupée de `ia_resume`, bornée par la taille de page ; aucune lecture par actualité sur le chemin de la politique RLS d'`actualite` (mesure 3.4 : la cible de 500 ms est dépassée au-delà d'environ 4 000 actualités visibles).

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

### DF-IAG-2 — Un résumé d'élément de veille paraît-il sur la page ?

- **Question** : que voit l'utilisateur d'un élément de « Ma veille » ou d'« Actualités », et quand le résumé est-il produit ?
- **Type** : organigramme
- **Portée** : comportement implémenté (changement `enrichir-ma-veille`, archivé le 2026-12-11)
- **Exigences** : IAG-06, IAG-03, IAG-05

```mermaid
flowchart TD
    A["Page de la veille lue"] --> B{"Contenu choisi :<br/>faits et résumé ?"}
    B -- "non, faits seuls" --> F["Faits seuls<br/>aucune lecture ni demande de résumé"]
    B -- "oui" --> C{"Résumé déjà<br/>conservé ?"}
    C -- "oui" --> D["Faits, puis résumé<br/>marqué IA, avec ses sources"]
    C -- "non" --> E["Faits et avis<br/>résumé non disponible"]
    E --> G["Demande asynchrone idempotente<br/>sans attendre le modèle"]
    G --> H{"IA active, quotas disponibles,<br/>modèle joignable, sortie conforme ?"}
    H -- "oui" --> I["Résumé conservé<br/>visible à la consultation suivante"]
    H -- "non" --> J["Issue journalisée<br/>nouvel essai après le délai de reprise"]
```

La page part toujours avant l'appel au modèle ; le résumé produit paraît à la consultation suivante, et à chaque refus les faits restent affichés.

### DF-IAG-3 — Que fait la passerelle d'une demande, étape par étape ?

- **Question** : dans quel ordre la passerelle contrôle, appelle et trace une demande, et que rend-elle à chaque refus ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `io.argos.aigateway.PasserelleIa` (`demander`, `appelerModele`, `conclure`), `QuotasIa`, `ValidationSortie`, `io.argos.audit.JournalAppelsIa` ; `aigateway/PasserelleIaUnitaireTest` (`iag01S1ResumeDAlerteTraceAvecModelePromptJetonsCoutEtEmpreinte`, `iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee`, `iag03S1QuotaDEspaceEpuiseRefuseSansAppel`, `reservationRendueQuandLeFournisseurNEstPasJoint`, `iag04S1FicheSansDateDEffetRejeteeEtJournalisee`). L'entrée est un module du serveur : la passerelle n'a ni route ni outil MCP. Les classes sont en D-29, la production des résumés de veille autour de cet appel en D-25.
- **Exigences** : IAG-01, IAG-02, IAG-03, IAG-04, IAG-05, IAG-07, IAG-09

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant App as module appelant
    participant Pass as PasserelleIa
    participant Filtre as FiltreDonnees
    participant Quotas as QuotasIa (ia_quota_jour)
    participant Four as FournisseurModele
    participant Valid as ValidationSortie
    participant Journal as JournalAppelsIa (ia_appel)

    App->>Pass: demander(DemandeIa)
    alt entrée CONFIDENTIAL ou RESTRICTED
        Pass->>Journal: enregistrer REFUS_CLASSE
        Pass-->>App: refus, rien n'est transmis
    else classes PUBLIC et INTERNAL
        Pass->>Filtre: filtrer chaque entrée
        Filtre-->>Pass: texte masqué et borné
        Pass->>Quotas: reserver(espace, compte, sous-budget)
        alt un compteur est à sa limite
            Quotas-->>Pass: plafond ou quota atteint
            Pass->>Journal: enregistrer l'issue du quota
            Pass-->>App: refus, aucun appel au modèle
        else ACCORDEE
            Pass->>Four: executer(Requete) avec la borne de jetons
            alt panne ou refus du fournisseur
                Pass->>Quotas: liberer si la demande n'est pas partie
                Pass->>Journal: enregistrer INDISPONIBLE
                Pass-->>App: refus
            else réponse reçue
                Pass->>Valid: valider(prompt, texte, entrées)
                alt sortie rejetée
                    Pass->>Journal: enregistrer SORTIE_INVALIDE
                    Pass-->>App: refus, motif compté
                else sortie conforme
                    Pass->>Journal: enregistrer PRODUIT
                    Pass-->>App: champs, mention et sources
                end
            end
        end
    end
```

Chaque branche rend une `ReponseIa` : l'appelant lit son `Issue` et poursuit sans IA dès qu'elle n'est pas `PRODUIT`. Le tableau reprend chaque refus ; les trois premiers ne figurent pas dans le diagramme.

| Refus | Issue rendue | Ligne dans `ia_appel` | Compteur de quota |
|---|---|---|---|
| IA désactivée (`argos.ia.active=false`) | `DESACTIVEE` | aucune, sauf la trace demandée par `ProductionResumes` (`tracerDesactivee`) | intact |
| Secret ou jeton dans une entrée | `REFUS_DONNEE_SENSIBLE` | oui | intact |
| Compteurs de quota illisibles (panne de la base) | `INDISPONIBLE` | aucune | intact |
| Classe interdite | `REFUS_CLASSE` | oui | intact |
| Plafond ou quota atteint | `PLAFOND_INSTANCE`, `QUOTA_ESPACE`, `QUOTA_COMPTE` | oui | réservation annulée |
| Fournisseur injoignable ou refus avant l'inférence | `INDISPONIBLE` | oui | rendu |
| Fournisseur en erreur, trop lent ou appel interrompu | `INDISPONIBLE` | oui | compté |
| Sortie rejetée par `ValidationSortie` | `SORTIE_INVALIDE` | oui, avec les jetons | compté |

La ligne écrite porte la tâche, la version du prompt, le fournisseur, le modèle, l'espace, l'issue, les jetons, le coût, l'empreinte des entrées filtrées et le nombre de valeurs masquées (IAG-01). Un rejet incrémente en plus `argos_ia_sorties_rejetees_total` sous son motif (IAG-09). Le sous-budget des résumés de veille épuisé est rendu comme `QUOTA_ESPACE`, ou comme `PLAFOND_INSTANCE` pour un élément sans espace.

### DF-IAG-4 — Par quels états passe la clé d'un résumé de veille ?

- **Question** : que devient la demande de résumé d'un élément de veille, de la première lecture de la page à la purge, échecs compris ?
- **Type** : UML états
- **Portée** : [EXISTANT] — `io.argos.aigateway.ProductionResumes` (`demander`, `produire`, `cleADifferer`), `ResumesConserves`, `ConservationResumesIa`, migration `V49__resumes_ia_des_elements_de_veille.sql` ; `aigateway/ProductionResumesTest` (`demandeIdempotenteParSaCle`, `iag06S3ModeleEnPanneNouvelEssaiApresLeDelai`, `sortieRejeteeRedemandeeSeulementApresSonDelaiPropre`, `filePleineRefuseSansBloquerLAppelant`, `resumeDejaConserveParUneAutreInstance`)
- **Exigences** : IAG-06, IAG-03, IAG-07, IAG-08

```mermaid
stateDiagram-v2
    [*] --> SansResume
    SansResume --> EnProduction : demande, file libre
    SansResume --> SansResume : file pleine
    EnProduction --> EnProduction : même clé redemandée
    EnProduction --> Conserve : sortie validée
    EnProduction --> Differe : refus, panne ou rejet
    Differe --> Differe : demande avant le délai
    Differe --> SansResume : délai de reprise écoulé
    Conserve --> [*] : purge à 365 jours
```

La clé est le triplet nature, élément et version du prompt (`CleResume`) : une version nouvelle du prompt ouvre une clé neuve, sans résumé. Seul `Conserve` est écrit en base, dans `ia_resume` ; les états `EnProduction` et `Differe` vivent dans la mémoire du serveur et se perdent au redémarrage, la clé redevenant demandable. Aucune transition ne ramène un résumé conservé en production : `ResumesConserves#conserver` n'écrase jamais une ligne (`ON CONFLICT DO NOTHING`).

| Transition | Suite rendue par `demander` | Compteur `argos_ia_resumes_total` | Précision |
|---|---|---|---|
| demande, file libre | `DEMANDEE` | selon l'issue de la production | la page est rendue sans attendre |
| file pleine | `FILE_PLEINE` | `FILE_PLEINE` | file de `argos.ia.resumes.file` demandes (64) |
| même clé redemandée | `DEJA_EN_COURS` | aucun | une seule production par clé |
| sortie validée | sans objet | `PRODUIT`, ou `DEJA_CONSERVE` si une autre instance l'a écrit | résumé visible à la lecture suivante |
| refus, panne ou rejet | sans objet | `REFUSE`, ou `ECHEC` pour une erreur imprévue | le motif fixe la portée et le délai du report |
| demande avant le délai | `DIFFEREE` | `DIFFEREE` | aucun appel à la passerelle |
| IA désactivée | `INACTIVE` | `DESACTIVEE` | la clé reste sans résumé, tracée une fois par délai |

| Motif du report | Portée | Délai de reprise |
|---|---|---|
| Quota de l'espace, ou sous-budget des éléments sans espace | l'espace imputé seul, les autres espaces gardent la clé demandable | `argos.ia.resumes.nouvel-essai` (15 minutes) |
| Plafond de l'instance, panne du fournisseur, refus de classe ou de secret, erreur imprévue | la clé, pour tous les espaces | `argos.ia.resumes.nouvel-essai` (15 minutes) |
| Sortie rejetée (`SORTIE_INVALIDE`) | la clé, pour tous les espaces | `argos.ia.resumes.nouvel-essai-sortie-invalide` (24 heures) |

## Critères d'acceptation

Scénarios IAG-01-S1 à IAG-05-S1 du changement ; IAG-06-S1 à S5 du changement `enrichir-ma-veille` ; IAG-07-S1 à IAG-08-S3 du changement `fiabiliser-resumes-ia` ; IAG-09-S1 et S2 du changement `motiver-les-rejets-ia` ; IAG-10-S1 à IAG-12-S1 du changement `fournisseur-heimdall` ; QS-08, QS-09, QS-15. Preuves : matrice de [`tasks.md`](/openspec/changes/archive/2026-11-17-encadrer-appels-ia/tasks.md#matrice-de-traçabilité).

## Interprétations introduites par un changement

- [EXISTANT] Refus au-delà du plafond plutôt que bascule vers un autre modèle (décision D1 de `encadrer-appels-ia`) — `aigateway/PasserelleIaUnitaireTest#plafondDeLInstanceAtteintRefuseToutAppel`.
- Le résumé d'une alerte est imputé au premier espace concerné dont le quota n'est pas épuisé ; une actualité personnelle n'est imputée qu'au plafond de l'instance. [EXISTANT — `alerting/ResumeIaPasserelle.java` (`resumer`), `signal/web/ResumesIaActualites.java` ; aucun test ne vise le choix du premier espace]
- [EXISTANT] Les secrets font refuser toute la demande ; les données personnelles (adresses électroniques, numéros de téléphone, IBAN) sont masquées, leur nombre seul étant tracé — `aigateway/PasserelleIaUnitaireTest#secretsRefusesEtDonneesPersonnellesMasquees`.
- L'analyse complémentaire de la corrélation, qui transmet des noms de projets (INTERNAL), est désactivée par défaut ; elle ne mêle jamais deux espaces dans un appel. [EXISTANT — `chain/ParcoursIaTest#analyseDeCorrelationNeTransmetQueLesProjetsDeLEspaceEtNeCreeAucunImpact`, `application.properties` (`argos.ia.analyse-correlation.active`)]
- [EXISTANT] Aucun nouvel essai automatique après une panne du modèle : l'élément reste sans résumé (le résumé d'un élément de veille, IAG-06, est redemandé à une consultation ultérieure après `argos.ia.resumes.nouvel-essai`) — `aigateway/PasserelleIaUnitaireTest#fournisseurIndisponibleOuTropLentDonneUnRefusSansException`.
- [EXISTANT] L'IA est désactivée par défaut (`application.properties`, `argos.ia.active`), comme le service `ollama` ; une réservation est rendue quand le fournisseur n'a pas pu être joint (connexion refusée ou impossible, adresse introuvable), pas quand il a répondu en erreur ou trop tard — `aigateway/PasserelleIaUnitaireTest#reservationRendueQuandLeFournisseurNEstPasJoint`.
- [EXISTANT] Une demande explicite d'un utilisateur (résumé d'une actualité) est aussi imputée à un quota journalier par compte (20 par défaut, issue `QUOTA_COMPTE`), et un résumé d'actualité produit est gardé en mémoire : un compte ne peut pas épuiser seul le plafond de l'instance — `aigateway/PasserelleIaUnitaireTest#quotaDuCompteDemandeurEpuiseRefuseSansAppel`, `chain/ParcoursIaTest#resumeIaDUneActualiteSansIaOuAuDelaDuQuotaDuCompte`.
- [EXISTANT — `fiabiliser-resumes-ia` D4, D6, D7] Le contrôle de langue rejette toute lettre hors alphabet latin, exige, pour un résumé de six mots ou plus (passages cités compris pour le nombre de mots), un marqueur français, compte les marqueurs anglais et français hors passages cités entre guillemets ou accents graves et hors identifiants à trait d'union ou à deux-points (`is-glob`, `node:fs`), et rejette un résumé qui recopie l'essentiel d'une entrée (les justifications n'ont ni minimum de français ni refus de copie) : un texte anglais de moins de six mots et de moins de trois marqueurs passe, un texte en lettres grecques passe, un texte rédigé dans une autre langue à l'alphabet latin et pourvu d'un marqueur français passe, et un résumé français très chargé de termes anglais hors guillemets peut être rejeté — `aigateway/LangueSortieTest#limitesDeLHeuristique`, `aigateway/CopieEntreeTest`. Seuls l'alphabet, la langue et la copie sont contrôlés, jamais la fidélité.
- [EXISTANT] L'empreinte des entrées est calculée après filtrage : deux entrées qui ne diffèrent que par une donnée personnelle masquée ont la même empreinte — `aigateway/PasserelleIaUnitaireTest#empreinteCalculeeApresFiltrageSansDonneePersonnelleBrute`.

## Écarts constatés

- Le refus de démarrage d'un prompt modifié sans nouvelle version (`aigateway/RegistrePrompts.java`, `exigerEmpreinteInchangee`) n'a aucun test : seule l'inscription des empreintes est prouvée (`aigateway/PasserelleIaTest#registreDesPromptsVersionnesInscritAuDemarrage`).
- Le mode dégradé, la mention et les sources sont vérifiés par l'API REST et des tests unitaires de l'IHM. Les parcours Playwright vérifient la mention « produit par l'IA » d'une fiche réglementaire, sur des données préparées, dans les quatre mises en page du portail (`e2e/tests/veille.spec.ts`) et dans la mise en page « gazette » du client desktop (`e2e/desktop/affichage.spec.ts`) ; aucun test n'appelle un modèle réel.
- Par MCP, un résumé de fiche venu du modèle porte la mention (`mentionIa`) et ses sources (`sourcesResumeIa`, l'adresse du texte officiel) dans `get_regulatory_changes`, et il est rendu dans `resumeIa`, balisé et tronqué comme contenu externe, jamais dans `resumeValide`, réservé au résumé de l'expert. [EXISTANT — `mcp/ReglementaireMcpTest#iag05S1ResumeIaParMcpPorteLaMentionEtSesSources`, `mcp/ReglementaireMcpTest#mcp05S2ResumeIaBaliseEtAbsentDuResumeValide`, `mcp/OutilsReglementaires.java` ; changement archivé le 2026-12-09, [`mentionner-ia-dans-mcp`](/openspec/changes/archive/2026-12-09-mentionner-ia-dans-mcp/proposal.md)]
- La justification d'une suggestion de standard rédigée par le modèle, une fois la suggestion acceptée par un administrateur, devient la justification de l'entrée du référentiel (`catalog/standard/ReferentielEspace#decider`) : `get_technology_standard` et `check_dependency` la restituent sans la mention « produit par l'IA » ni ses sources (IAG-05).
- Les suggestions de l'analyse complémentaire de la corrélation ne sont restituées ni par l'API ni par l'IHM, et ne portent pas la mention IAG-05 : activée, l'analyse consomme les quotas des espaces sans résultat visible. Ses appels se font à la suite, un par espace, dans le fil de la corrélation, chacun borné par `argos.ia.delai`.
- L'alerte attend son résumé au plus `argos.alerting.resume-ia.delai-max` (10 s), alors qu'un appel à Ollama peut durer `argos.ia.delai` (60 s) et que le service traite une requête à la fois : sur un NAS, un résumé tardif est abandonné (état `INDISPONIBLE`) alors que l'appel, qui se poursuit, est compté et peut être tracé `PRODUIT`. La mesure sur le DS1522+ prévue par BE-0029 fixera ces délais.
- [DÉCISION — porteur, `enrichir-ma-veille`] Avec l'IA désactivée, la demande d'un résumé d'élément est comptée (`argos_ia_resumes_total`, issue `DESACTIVEE`) et tracée dans `ia_appel` par `PasserelleIa#tracerDesactivee` (issue `DESACTIVEE`, aucun appel, aucun quota consommé), en arrière-plan et une seule fois par clé jusqu'au délai de reprise `argos.ia.resumes.nouvel-essai` (`aigateway/ProductionResumesTest#iaDesactiveeTraceeUneFoisParCleDansLeJournal`) : le journal ne grossit pas à chaque consultation.
- [DÉCISION — porteur, `enrichir-ma-veille`] Un élément dont le texte est vide n'est pas résumé : aucune demande n'est faite et la page n'annonce pas « Résumé non disponible pour le moment », que l'IHM réserve aux éléments résumables, c'est-à-dire porteurs d'un texte (`api/veille/ResumesVeilleTest#elementSansTexteAucuneDemande`, `argos-ui/tests/veille-affichee.test.mjs`).
- [DÉCISION — porteur, `enrichir-ma-veille`] Les résumés produits en arrière-plan sont imputés à l'espace de l'élément et à l'instance, jamais au compte qui consulte, et bornés par un sous-budget de résumés de veille (`argos.ia.resumes.quota-jour`, 50 par jour et par espace, une portée commune pour les éléments sans espace) : une consultation en « faits et résumé » ne peut pas priver les alertes ni les fiches du quota d'espace (`aigateway/ProductionResumesTest#sousBudgetDesResumesDeVeilleNePriveAucuneAutreTache`). Le refus est tracé `QUOTA_ESPACE` (ou `PLAFOND_INSTANCE` sans espace).
- [DÉCISION — porteur, `enrichir-ma-veille`] La clé d'un résumé (nature, élément, version du prompt) ne contient pas l'empreinte du contenu : le résumé d'un avis révisé par sa source reste servi jusqu'à sa purge à 365 jours, avec la mention « produit par l'IA, à vérifier à la source ».
- [DÉCISION — porteur, `enrichir-ma-veille`] Dans les quatre mises en page, les faits (« À savoir ») précèdent le résumé de tout élément, fiches réglementaires et échéances comprises (INV-3 : un résumé IA ne remplace jamais un fait).
- [PROPOSITION — `enrichir-ma-veille`] Les fiches réglementaires de « Ma veille » ne reçoivent pas de résumé par ce mécanisme : leur résumé vient de la préparation des fiches (`fiche-reglementaire`) et se restitue quel que soit le contenu choisi.
- Les motifs de secrets (`token|secret|jeton` suivis de `:` ou `=`), de téléphone et d'IBAN peuvent refuser ou masquer un contenu public légitime ; le traitement continue alors sans IA.
- [PROPOSITION — `fournisseur-heimdall`, Q-1 répondue par le porteur le 2026-12-15] HEIMDALL se règle par `ARGOS_IA_HEIMDALL_ACTIVE`, `ARGOS_IA_HEIMDALL_URL`, `ARGOS_IA_HEIMDALL_JETON` et `ARGOS_IA_HEIMDALL_DELAI` (`application.properties`, `compose.yaml`, `.env.example`) ; `ARGOS_IA_HEIMDALL_HOTES_HTTP` déclare les hôtes joints en clair depuis un conteneur (`heimdall-reseau-interne`) ; la passerelle HEIMDALL est jointe par `host.docker.internal` et par le réseau interne de son profil Compose, essai du dépôt HEIMDALL, non rejoué depuis ARGOS.
- [EXISTANT — `fournisseur-heimdall`] Avec HEIMDALL, la consigne d'ARGOS n'est pas transmise : HEIMDALL applique la sienne, qui limite à trois phrases ; les deux phrases de `resume-alerte` ne sont pas garanties, seule la borne de 600 caractères de la validation de sortie les arrête.
