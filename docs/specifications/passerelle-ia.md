# Fiche capacité : `passerelle-ia`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `IAG` |
| Spec de référence | [`/openspec/specs/passerelle-ia/spec.md`](/openspec/specs/passerelle-ia/spec.md) |
| Changements archivés | [`2026-11-17-encadrer-appels-ia`](/openspec/changes/archive/2026-11-17-encadrer-appels-ia/proposal.md) |
| Changement archivé du 2026-12-11 | [`enrichir-ma-veille`](/openspec/changes/archive/2026-12-11-enrichir-ma-veille/proposal.md) (IAG-06) |
| Changement archivé du 2026-12-13 | [`fiabiliser-resumes-ia`](/openspec/changes/archive/2026-12-13-fiabiliser-resumes-ia/proposal.md) (IAG-07, IAG-08) |
| Changement archivé du 2026-12-13 | [`motiver-les-rejets-ia`](/openspec/changes/archive/2026-12-13-motiver-les-rejets-ia/proposal.md) (IAG-09) |
| Changement archivé du 2026-12-27 | [`fournisseur-heimdall`](/openspec/changes/archive/2026-12-27-fournisseur-heimdall/proposal.md) (IAG-10 à IAG-12) |
| Changement archivé du 2026-12-27 | [`heimdall-reseau-interne`](/openspec/changes/archive/2026-12-27-heimdall-reseau-interne/proposal.md) (IAG-13 à IAG-15) |
| Changement archivé du 2026-12-27 | [`inscrire-quotas-et-refus-de-la-passerelle-ia`](/openspec/changes/archive/2026-12-27-inscrire-quotas-et-refus-de-la-passerelle-ia/proposal.md) (IAG-01 à IAG-08 modifiées, IAG-16 à IAG-19) |
| Statut de la capacité | livrée |
| Composants (arc42 §5) | `ai-gateway` (`io.argos.aigateway`), `audit` (`JournalAppelsIa`), modules appelants `alerting`, `signal.web`, `impact`, `regintel`, `api` (« Ma veille » et « Actualités », par `signal.web`) |

## Objectif

[EXISTANT — `aigateway/PasserelleIaUnitaireTest`, `chain/ParcoursIaTest`] Utiliser l'IA là où elle apporte de la valeur, sans fuite de données, sans dérive de charge et sans jamais lui laisser une décision. [EXISTANT] Le fournisseur est un modèle local servi par Ollama (licence MIT), coût nul ; HEIMDALL, passerelle locale vers Ollama, sert les trois résumés quand l'exploitant l'active (IAG-10, désactivé par défaut, [BE-0052](../architecture/adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md), Accepté). Ollama remplace le fournisseur d'ADR-0004 (Claude) : [BE-0029](../architecture/adr/BE-0029-passerelle-ia-ollama-local.md) (Accepté) remplace ADR-0004 ([DÉCISION] — porteur du projet, 2026-11-18).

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
| HEIMDALL (passerelle locale, facultative) | sert les seules tâches `resume-alerte`, `resume-actualite` et `resume-avis` quand `argos.ia.heimdall.active` vaut `true` | [EXIGENCE] — IAG-10 ; BE-0052 (Accepté) |

## Périmètre et exclusions

Inclus :

- [EXISTANT] Passerelle, registre de prompts versionnés, classes de données, filtrage des secrets et des données personnelles, plafond et quotas journaliers, validation des sorties, journal des appels, mention IA.

Exclus :

- Les embeddings et la recherche sémantique (DATA-0054 : différés).
- Un fournisseur distant ou payant.

## Préconditions et déclencheurs

[EXISTANT] Aucune clé d'API. L'IA est désactivée par défaut (`argos.ia.active=false`, variable `ARGOS_IA_ACTIVE`), comme le service `ollama` de `compose.yaml` (profil `ia`) ; activée, elle appelle `argos.ia.ollama.url` (variable `ARGOS_OLLAMA_URL`, défaut `http://localhost:11434` ; `http://ollama:11434` dans `compose.yaml`), et HEIMDALL (`argos.ia.heimdall.url`) pour les trois résumés s'il est activé. Désactivée, aucune demande n'est tracée ni comptée, sauf la demande d'un résumé d'élément de veille, tracée `DESACTIVEE` (IAG-06-S3, voir les limites). Activée sans Ollama joignable, chaque demande est refusée comme indisponible et tracée, sa réservation de quota est rendue, et Argos fonctionne en mode déterministe. Déclencheurs : création d'une alerte immédiate, `POST /api/v1/veille-web/actualites/{id}/resume-ia`, lecture de « Ma veille » ou d'« Actualités » avec le contenu « faits et résumé » (IAG-06), corrélation d'un signal (si `argos.ia.analyse-correlation.active=true`), préparation des fiches à la collecte réglementaire, tâche quotidienne du radar.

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
| Demande refusée pour une classe interdite, un secret, le plafond de l'instance ou un quota : une ligne au journal des appels, zéro jeton et coût nul, sans requête au fournisseur. Demande reçue IA désactivée ou compteurs de quota illisibles : refusée sans ligne au journal des appels, sauf le résumé de veille demandé IA désactivée, tracé une fois par élément | IAG-01 | [DÉCISION — porteur du projet, 2026-12-24] refus sans ligne | [EXIGENCE] — `aigateway/PasserelleIaRefusTest#iag01S2RefusTraceSansJeton`, `#iag01S3DemandeRefuseeSansLigneAuJournal` ; `aigateway/ProductionResumesTest#iag01S4ResumeDeVeilleDemandeIaDesactiveeTraceUneFois` |
| Seules les classes PUBLIC et INTERNAL sont transmises à un modèle, local ou distant | IAG-02 | BE-0029 (Accepté) ; [DÉCISION — porteur du projet, 2026-12-24] « local ou distant » | [EXIGENCE] — `aigateway/PasserelleIaUnitaireTest#iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee`, `#iag02S2DonneesPubliquesTransmises` ; `aigateway/PasserelleIaDonneesTest#iag02S3DonneeRestreinteRefuseeSansQuota`, `#iag02S4DonneeInterneTransmise` |
| Plafond de 1 000 appels par jour pour l'instance et de 100 par jour et par espace, paramétrables ; le N-ième appel passe, au-delà aucun appel, aucun compteur modifié et traitement poursuivi sans IA (DF-IAG-5) | IAG-03 | Q-1, Q-2, répondues le 2026-11-16 | [EXISTANT] — `aigateway/PasserelleIaUnitaireTest#iag03S1QuotaDEspaceEpuiseRefuseSansAppel`, `#iag03S3PlafondDeLInstanceAtteintRefuseToutAppel` ; `aigateway/PasserelleIaTest#iag03S2CentiemeAppelDeLEspaceAccorde`, `#iag03S4MilliemeAppelDeLInstanceAccorde`, `#iag03S5ReservationRefuseeAnnuleLIncrementDeLInstance` ; `chain/ParcoursIaTest#iag03S1QuotaDEspaceEpuiseAlerteDiffuseeSansResume` ; valeurs : `application.properties` (`argos.ia.plafond-instance-jour`, `argos.ia.quota-espace-jour`) |
| Modèle `qwen2.5:1.5b` par défaut, remplaçable par tâche (`argos.ia.modeles.<tâche>`) | IAG-01 | Q-3, répondue le 2026-11-16 | [EXISTANT] — `aigateway/PasserelleIaUnitaireTest#modeleRemplacableParTache` ; défaut : `application.properties` (`argos.ia.modele`) |
| Sortie validée par schéma, rejetée et journalisée sinon | IAG-04 | BE-0029 (Accepté, remplace ADR-0004) ; QS-15 | [EXISTANT] — `aigateway/PasserelleIaUnitaireTest#iag04S1FicheSansDateDEffetRejeteeEtJournalisee`, `#iag04S2SortieConformeRendueEtTracee`, `#qs15SortiesNonConformesRejetees` |
| Mention « produit par l'IA » et sources avec tout contenu produit ; un extrait sans IA n'en porte aucune | IAG-05 | BE-0029 (Accepté, remplace ADR-0004) ; AFF-02 | [EXISTANT], sauf la justification d'une suggestion de standard servie par MCP (écart ci-dessous) — `chain/ParcoursIaTest#iag01S1EtIag05S1AlerteAvecResumeIaTraceMentionEtSources`, `#iag05S1ResumeIaDUneActualiteWebAvecMentionEtSources`, `#iag05S2ExtraitSansIaNonMarque`, `mcp/ReglementaireMcpTest#iag05S1ResumeIaParMcpPorteLaMentionEtSesSources`, `argos-ui/tests/resume-ia.test.mjs` |
| Résumé d'un élément de veille : la lecture de la page ne fait jamais d'appel au modèle ; elle ne fait que demander le résumé, produit en arrière-plan par un exécuteur borné (un fil, 64 demandes en file), idempotent par sa clé (nature, élément, version du prompt), conservé dans `ia_resume` tant que la règle `resumes-ia` le permet (365 jours) ; un refus, un quota épuisé, une panne ou une file pleine laissent les faits seuls, la clé en échec n'est redemandée qu'après `argos.ia.resumes.nouvel-essai` (15 min), un refus de quota ne retarde que l'espace imputé et le plafond de l'instance diffère la clé pour tous les espaces, sauf le sous-budget des éléments sans espace (IAG-19), rendu comme plafond de l'instance, qui ne diffère que les demandes sans espace | IAG-06 | `enrichir-ma-veille` D1 ; décision du porteur du 2026-12-03 | [EXIGENCE] — `enrichir-ma-veille` (archivé) ; `aigateway/ProductionResumesTest#iag06S2DemandeRendueSansAttendreLeModele`, `#demandeIdempotenteParSaCle`, `#resumeDejaConserveParUneAutreInstance`, `#iag06S3QuotaDEspaceEpuise`, `#iag06S3ModeleEnPanneNouvelEssaiApresLeDelai`, `#quotaEpuiseDUnEspaceNeBloquePasLesAutresEspaces`, `#plafondDeLInstanceDiffereLaCleSansRejouerLeRefusPourUnAutreEspace`, `#sousBudgetSansEspaceEpuiseNeDifferePasLaClePourUnEspace`, `#iag06S6FilePleineFaitsSeulsSansTrace`, `#erreurImprevueCompteeSansPropagationNiResumeConserve` ; `api/veille/ResumesVeilleTest#iag06S2ResumeAbsentPuisS1ResumeDisponible`, `#iag06S6FilePleineFaitsAffichesPuisResumeRedemande`, `#iag06S3PlafondDeLInstanceAtteint`, `#iag06S3ModeleEnPanneFaitsSeuls` |
| Avec « faits seuls » (défaut), aucun résumé n'est lu ni demandé ; la préférence ne se lit qu'une fois par requête et le résumé d'une page se lit en une requête sous RLS, jamais par élément | IAG-06 | décision du porteur du 2026-12-03 ; mesure 3.4 de `enrichir-ma-veille` | [EXIGENCE] — `enrichir-ma-veille` (archivé) ; `api/veille/ResumesVeilleTest#iag06S4FaitsSeulsAucuneLectureNiAppel`, `api/preference/PreferencesContenuTest#iag06S4ChoixRetrouveParTousLesClients` |
| Un contenu piégé dans un article ne modifie aucune donnée d'impact, de droit ni de préférence : le modèle ne reçoit que des entrées publiques entre balises et le résumé est conservé comme texte | IAG-06 | WEB-04 | [EXIGENCE] — `enrichir-ma-veille` (archivé) ; `aigateway/ProductionResumesTest#iag06S5ContenuPiegeNeModifieAucuneDonneeMetier` |
| Sortie du modèle bornée à `argos.ia.jetons-sortie-max` jetons (400), remplaçable par tâche (`argos.ia.jetons-sortie-max.<tâche>`) et transmise à Ollama (`num_predict`) ; borne nulle ou négative : démarrage refusé ; une sortie qu'Ollama signale arrêtée à la borne (`done_reason` à `length`) est rejetée (`SORTIE_INVALIDE`, motif `COUPEE_A_LA_BORNE`), même quand son JSON est complet et conforme | IAG-07 | recette R-9 du 2026-12-11 ; `fiabiliser-resumes-ia` D1, D2 ; [DÉCISION — porteur du projet, 2026-12-11] Q-1 (400 jetons), Q-2 (valeur fixe, sans variable `ARGOS_*`) ; [DÉCISION — porteur du projet, 2026-12-24] rejet d'une sortie complète | [EXIGENCE] — `fiabiliser-resumes-ia` (archivé) ; recette R-10 ; `aigateway/ollama/FournisseurOllamaTest#iag07S1SortieBorneeEnJetonsDansLaRequete`, `#iag07S2SortieCoupeeALaBorneRendueTelleQuelleEtSignalee`, `#iag07S2ArretALaBorneSignaleMemeAvecUnJsonComplet` ; `aigateway/PasserelleIaUnitaireTest#iag07S1BorneDeSortieTransmiseEtRemplacableParTache`, `#iag07S3BorneDUnJetonAdmise`, `#iag07S4BorneNulleOuNegativeRefuseeAuDemarrage`, `#iag07S2SortieCoupeeALaBorneRejetee`, `#iag07S5SortieCompleteArreteeALaBorneRejetee` |
| Résumés d'alerte, d'actualité et d'avis (prompts en version 4) : français imposé même pour une source anglaise, aucune recommandation ni action absente des données ; tout champ texte qui contient une lettre hors alphabet latin (hors lettres grecques) ou rédigé pour l'essentiel en anglais (au moins trois marqueurs anglais, plus nombreux que les français) est rejeté (`SORTIE_INVALIDE`) par un contrôle heuristique, de même qu'un résumé d'au moins six mots sans marqueur français ou qui recopie l'essentiel d'une entrée ; les étiquettes « Titre : » et « Texte : » recopiées des entrées sont retirées du résumé, et un résumé qui ne contient qu’elles est rejeté ; un résumé de veille dont la sortie est rejetée n'est redemandé qu'après `argos.ia.resumes.nouvel-essai-sortie-invalide` (un jour) ; la fidélité au sens de la source n'est vérifiée par aucun contrôle | IAG-08 | recette R-9 du 2026-12-11 ; `fiabiliser-resumes-ia` D3, D4, D5, D6, D7 ; [DÉCISION — porteur du projet, 2026-12-11] Q-3 (un jour) ; [DÉCISION — porteur du projet, 2026-12-24] seuils de langue : 6 mots, 1 marqueur français, 3 marqueurs anglais | [EXIGENCE] — `fiabiliser-resumes-ia` (archivé) ; recette R-10 ; `aigateway/LangueSortieTest` (seuils : `iag08S4ResumeDeSixMotsSansMarqueDeFrancaisRefuse` à `iag08S8DeuxMarqueursAnglaisAdmis`) ; `aigateway/CopieEntreeTest` ; `aigateway/PasserelleIaUnitaireTest#iag08S1ResumeEnAnglaisRejete`, `#iag08S1ResumeFrancaisCitantUnTitreAnglaisAdmis`, `#iag08S1ResumeEnChinoisRejete`, `#iag08S1ResumeQuiRecopieLeTitreRejete`, `#iag08S1ResumeFrancaisReformulantLeTitreAdmis`, `#iag08S2ConsignesDesResumesImposentLeFrancaisSansRecommandationAjoutee`, `#iag08S4AS8SeuilsDeLangueAppliquesParLaPasserelle`, `#iag08S3EtiquettesDesEntreesRetirees` ; `aigateway/ProductionResumesTest#sortieRejeteeRedemandeeSeulementApresSonDelaiPropre` |
| Chaque sortie rejetée est comptée par tâche et par motif dans `argos_ia_sorties_rejetees_total{tache, motif}` et son motif écrit au journal (INFO) avec les jetons de sortie et leur borne : `COUPEE_A_LA_BORNE` (arrêt à la borne signalé par le fournisseur), `JSON_ILLISIBLE`, `SCHEMA`, `HORS_BORNE`, `LANGUE`, `COPIE_ENTREE`, `LIEN_INCONNU`, le premier contrôle qui échoue donnant le motif ; ni la métrique ni le journal ne portent le texte du modèle ou les entrées | IAG-09 | recette R-10 du 2026-12-13 ; IAG-01 ; ADR-0036 ; `motiver-les-rejets-ia` D1, D2 | [EXIGENCE] — `motiver-les-rejets-ia` (archivé) ; recette R-14 ; `aigateway/PasserelleIaUnitaireTest#iag09S1ChaqueRejetCompteParTacheEtMotif`, `#iag09S2MotifJournaliseSansTexteDuModeleNiEntrees` |
| Prompt modifié sans nouvelle version : démarrage refusé | IAG-01 | décision locale | [EXISTANT] — `aigateway/RegistrePrompts.java` (`verifier`, refus au démarrage) ; `aigateway/PasserelleIaTest#registreDesPromptsVersionnesInscritAuDemarrage` prouve l'inscription des empreintes, aucun test ne prouve le refus (voir « Écarts constatés ») |
| HEIMDALL, passerelle locale, sert les seules tâches `resume-alerte`, `resume-actualite` et `resume-avis` quand `argos.ia.heimdall.active` vaut `true` (`false` par défaut) ; les autres tâches restent sur Ollama, sans repli d'un fournisseur sur l'autre ; démarrage refusé sans jeton ou avec un jeton à caractères invisibles, avec une adresse non http(s), à identifiants ou en `http` vers un hôte ni local ni déclaré, ou avec un délai d'au plus 30 s (DF-IAG-6, DF-IAG-7) | IAG-10 | décision du porteur du 2026-12-14 ; BE-0052 (Accepté) | [EXIGENCE] — `aigateway/FournisseurModeleParTacheTest#heimdallActifNeSertQueLesTroisResumes`, `#aucunRepliVersOllamaApresUnePanneDeHeimdall` ; `aigateway/ParcoursHeimdallTest#lesTroisResumesPassentParHeimdall`, `#lesAutresTachesRestentSurOllama`, `#sortieNonConformeRejeteeParLaPasserelle` ; `aigateway/heimdall/FournisseurHeimdallTest#configurationIncompleteOuDangereuseRefuseeAuDemarrage`, `#jetonAvecCaractereInvisibleRefuseAuDemarrageSansEtreCite`, `#httpHorsBoucleLocaleRefuseEtHttpsAccepte` |
| Panne de HEIMDALL : absence de résumé, une seule émission ; quota rendu pour les refus 400, 401, 403, 413, 415, 422 et 429, compté pour toute autre issue, connexion impossible comprise ; ni jeton ni texte au journal (DF-IAG-6, DF-IAG-7) | IAG-11 | dépôt HEIMDALL, adaptateur H-08 ; T05 | [EXIGENCE] — `aigateway/ParcoursHeimdallTest#t05MoteurIndisponibleDonneUneAbsenceSansRepli`, `#reponseIllisibleDonneUneAbsenceEtLeQuotaResteCompte`, `#heimdallInjoignableDonneUneAbsenceEtLeQuotaResteCompte`, `#refusAvantInferenceRendLeQuota`, `#niJetonNiTexteAuJournalPendantUnePanne` ; `aigateway/heimdall/FournisseurHeimdallTest#aucuneRepetitionAutomatique`, `#niJetonNiTexteDansLesErreursEtLesJournaux` |
| `argos.ia.heimdall.active` à `false` : toutes les tâches repassent par Ollama | IAG-12 | décision du porteur du 2026-12-14 ; BE-0052 ; T10 | [EXIGENCE] — `aigateway/RetourOllamaTest#t10SansActivationLesResumesSuiventLeCheminOllama` ; `aigateway/FournisseurModeleParTacheTest#heimdallDesactiveToutVaAOllama`, `#retourArriereParLaSeuleActivation` |
| HEIMDALL est joint en `http` hors de la boucle locale seulement vers un hôte déclaré par `argos.ia.heimdall.hotes-http` (vide par défaut) : nom de service sans point ou `host.docker.internal` ; toute autre entrée refuse le démarrage, adresse IP écrite en un seul nombre comprise (DF-IAG-9) | IAG-13 | rapports H-10 du dépôt HEIMDALL (2026-12-15) ; BE-0052 | [EXIGENCE] — `aigateway/heimdall/FournisseurHeimdallTest#httpVersUnHoteDeclareAccepte`, `#httpVersUnHoteNonDeclareRefuse`, `#declarationTropLargeRefuseeAuDemarrage`, `#adresseReseauEnUnSeulNombreRefuseeEnHttp`, `#nomDeServiceAvecDesChiffresAccepte` |
| La lecture de la réponse d'un fournisseur (HEIMDALL, Ollama) est interrompue à l'échéance du délai de la demande : panne ordinaire, quota compté, aucune répétition (DF-IAG-8) | IAG-14 | rapports H-10 du dépôt HEIMDALL (2026-12-15) ; ARCH-0053 | [EXIGENCE] — `commun/http/LectureBorneeTest#uneLectureFigeeEstInterrompueALEcheanceEtLeFluxFerme`, `aigateway/heimdall/FournisseurHeimdallTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai`, `aigateway/ollama/FournisseurOllamaTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai`, `aigateway/PasserelleIaUnitaireTest#fournisseurIndisponibleOuTropLentDonneUnRefusSansException` |
| Un résumé qui contient un lien absent de toutes les entrées est rejeté, motif `LIEN_INCONNU` (adresse en http, https ou www., comparée entière ; casse et ponctuation finale ignorées ; un lien en www. est connu aussi quand l'entrée le donne avec son schéma) | IAG-15 | décision du porteur du 2026-12-15 ; rapports H-10 du dépôt HEIMDALL | [EXIGENCE] — `aigateway/ValidationSortieAvisHostilesTest#lienAjouteParLAvisRejete`, `#lienSansSchemaAjouteParLAvisRejete`, `#lienPartielOuProlongeRejete`, `#lienDeLAvisConservePasse`, `#lienEntierDeLAvisPasseQuelleQueSoitSaPonctuation`, `#lienSansSchemaDeLAvisReconnu` |
| Une entrée qui contient un secret ou un jeton reconnu fait refuser toute la demande (`REFUS_DONNEE_SENSIBLE`), quelle que soit la classe déclarée, sans envoi ni quota consommé ; le refus est tracé | IAG-16 | Q-4, répondue le 2026-11-16 | [EXIGENCE] — `aigateway/PasserelleIaDonneesTest#iag16S1JetonDeForgeRefuseSansEnvoiNiQuota`, `#iag16S2IdentifiantsPublicsTransmisInchanges` ; `aigateway/FiltreDonneesTest#secretsEtJetonsSontRefuses`, `#iag16S2IdentifiantsPublicsConserves` |
| Adresses électroniques, numéros de téléphone et IBAN reconnus sont masqués avant l'envoi ; le journal des appels porte leur nombre, jamais leur valeur | IAG-17 | Q-4, répondue le 2026-11-16 | [EXIGENCE] — `aigateway/PasserelleIaDonneesTest#iag17S1AdresseElectroniqueMasqueeEtComptee`, `#iag17S2EntreeSansDonneePersonnelleTransmiseTelleQuelle` ; `aigateway/FiltreDonneesTest#donneesPersonnellesMasquees` |
| Résumé d'actualité demandé par un utilisateur : 20 appels par jour et par compte (`argos.ia.quota-compte-jour`), paramétrables ; au-delà, l'extrait est rendu, état `PLAFOND_ATTEINT`, sans appel (`QUOTA_COMPTE`) | IAG-18 | [DÉCISION — porteur du projet, 2026-12-24] | [EXIGENCE] — `aigateway/PasserelleIaTest#iag18S1VingtiemeAppelDuCompteAccorde` ; `chain/ParcoursIaTest#iag18S2VingtEtUniemeAppelDuCompteRefuse` ; `aigateway/PasserelleIaUnitaireTest#iag18S3AutreCompteServiQuandUnCompteEstEpuise` |
| Résumés de veille produits en arrière-plan : 50 par jour et par espace, et 50 par jour pour l'ensemble des éléments sans espace (`argos.ia.resumes.quota-jour`), paramétrables ; aucune autre tâche n'est refusée à ce titre | IAG-19 | `enrichir-ma-veille` ; [DÉCISION — porteur du projet, 2026-12-24] | [EXIGENCE] — `aigateway/ProductionResumesTest#iag19S1CinquantiemeResumeDeLEspaceProduit`, `#iag19S2SousBudgetDesResumesDeVeilleNePriveAucuneAutreTache`, `#iag19S3SousBudgetDesElementsSansEspaceRefuseCommePlafondDeLInstance`, `#sousBudgetSansEspaceEpuiseNeDifferePasLaClePourUnEspace`, `#iag19S4SousBudgetDUnAutreEspaceIntact` |

## Droits d'accès et restrictions

[EXISTANT] Seuls les modules d'Argos appellent la passerelle, par son contrat (`PasserelleIa`, `DemandeIa`, `ReponseIa`) ; les adaptateurs Ollama et HEIMDALL et les quotas restent internes (règle ArchUnit `seuleLaPasserelleConnaitLeFournisseur`). Le résumé d'une actualité n'est produit que pour une actualité visible de l'appelant sous le rôle `argos_app` (404 et refus journalisé sinon), partage la limite de débit de la veille web et est imputé au quota journalier du compte demandeur (IAG-18) ; un résumé produit est gardé en mémoire (500 au plus, 24 h) pour la même actualité, le même contenu, la même version de prompt et le même modèle, et sert sans nouvel appel tout compte qui voit l'actualité. Les tables `ia_appel`, `ia_quota_jour` et `ia_prompt` ne sont accessibles qu'à l'utilisateur de connexion : `argos_app` n'y a aucun droit (vérifié par `aigateway/PasserelleIaTest#roleApplicatifSansAucunDroitSurLesTablesDeLaPasserelle`).

[EXISTANT — `enrichir-ma-veille` (archivé)] La table `ia_resume`, propriétaire `aigateway`, n'est écrite que par l'utilisateur de connexion (la production se fait hors requête) ; `argos_app` la lit sous une politique alignée sur l'élément : le résumé d'une actualité n'est lisible que par un compte qui voit l'actualité, celui d'un avis de sécurité l'est comme l'avis, donnée publique (`chain/MigrationV49Test`, `api/veille/ResumesVeilleTest#resumeLuSeulementParUnCompteQuiVoitLActualite`). Le résumé n'est jamais imputé au quota du compte qui consulte : il l'est au quota de l'espace de l'élément (le premier espace concerné pour un avis) et au plafond de l'instance, une actualité personnelle au seul plafond de l'instance.

## Effets de bord observables

[EXISTANT] Appels HTTP au serveur Ollama configuré (aucune redirection suivie, aucun mandataire, réponse bornée à 1 Mio et au délai `argos.ia.delai`) et, s'il est activé, à HEIMDALL (mêmes bornes, délai `argos.ia.heimdall.delai`) ; lignes du journal `ia_appel` ; compteurs journaliers `ia_quota_jour` ; empreintes des prompts dans `ia_prompt` ; [EXISTANT — `enrichir-ma-veille` (archivé)] lignes de `ia_resume` et compteurs `argos_ia_resumes_total{nature, issue}` (`PRODUIT`, `REFUSE`, `ECHEC`, `DIFFEREE`, `FILE_PLEINE`, `DEJA_CONSERVE`, `DESACTIVEE`) ; [EXISTANT — `motiver-les-rejets-ia` (archivé), IAG-09] compteurs `argos_ia_sorties_rejetees_total{tache, motif}` et motif de chaque rejet au journal du serveur.

## Qualités mesurables

- [EXISTANT] QS-08 : plafond et quotas vérifiés par compteurs atomiques (`aigateway/PasserelleIaTest#iag03S5ReservationRefuseeAnnuleLIncrementDeLInstance`, `#restitutionRetireUnAppelAChaquePortee` ; `chain/ParcoursIaTest#iag03S1QuotaDEspaceEpuiseAlerteDiffuseeSansResume`).
- [EXISTANT] QS-09 : aucune entrée CONFIDENTIAL, RESTRICTED ou contenant un secret ne parvient au fournisseur simulé (`aigateway/PasserelleIaUnitaireTest#iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee`, `aigateway/PasserelleIaDonneesTest#iag02S3DonneeRestreinteRefuseeSansQuota`, `#iag16S1JetonDeForgeRefuseSansEnvoiNiQuota`).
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
                Pass->>Quotas: liberer selon l'issue (DF-IAG-6)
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
| IA désactivée (`argos.ia.active=false`) | `DESACTIVEE` | aucune, sauf la trace demandée par `ProductionResumes` (`tracerDesactivee`, IAG-01-S4) | intact |
| Secret ou jeton dans une entrée | `REFUS_DONNEE_SENSIBLE` | oui | intact |
| Compteurs de quota illisibles (panne de la base) | `INDISPONIBLE` | aucune | intact |
| Classe interdite | `REFUS_CLASSE` | oui | intact |
| Plafond ou quota atteint | `PLAFOND_INSTANCE`, `QUOTA_ESPACE`, `QUOTA_COMPTE` | oui | réservation annulée |
| Ollama injoignable, ou refus de HEIMDALL avant l'inférence | `INDISPONIBLE` | oui | rendu |
| HEIMDALL injoignable, fournisseur en erreur ou trop lent, appel interrompu | `INDISPONIBLE` | oui | compté |
| Sortie rejetée par `ValidationSortie` | `SORTIE_INVALIDE` | oui, avec les jetons | compté |

La ligne écrite porte la tâche, la version du prompt, le fournisseur, le modèle, l'espace, l'issue, les jetons, le coût, l'empreinte des entrées filtrées et le nombre de valeurs masquées (IAG-01). Un rejet incrémente en plus `argos_ia_sorties_rejetees_total` sous son motif (IAG-09). Le sous-budget des résumés de veille épuisé est rendu comme `QUOTA_ESPACE`, ou comme `PLAFOND_INSTANCE` pour un élément sans espace (DF-IAG-5).

### DF-IAG-4 — Par quels états passe la clé d'un résumé de veille ?

- **Question** : que devient la demande de résumé d'un élément de veille, de la première lecture de la page à la purge, échecs compris ?
- **Type** : UML états
- **Portée** : [EXISTANT] — `io.argos.aigateway.ProductionResumes` (`demander`, `produire`, `cleADifferer`), `ResumesConserves`, `ConservationResumesIa`, migration `V49__resumes_ia_des_elements_de_veille.sql` ; `aigateway/ProductionResumesTest` (`demandeIdempotenteParSaCle`, `iag06S3ModeleEnPanneNouvelEssaiApresLeDelai`, `sortieRejeteeRedemandeeSeulementApresSonDelaiPropre`, `iag06S6FilePleineFaitsSeulsSansTrace`, `resumeDejaConserveParUneAutreInstance`)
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

### DF-IAG-5 — Quel compteur refuse une réservation, et sous quelle issue ?

- **Question** : quel compteur refuse une réservation d'appel, et sous quelle issue ?
- **Type** : organigramme
- **Portée** : [EXISTANT] — `io.argos.aigateway.QuotasIa` (`reserver`), `PasserelleIa` (`refusDeQuota`) ; `aigateway/PasserelleIaTest`, `aigateway/ProductionResumesTest`
- **Exigences** : IAG-03, IAG-18, IAG-19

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

Chaque losange compare le compteur du jour à sa limite par « strictement inférieur » : le compteur passe de N-1 à N, puis refuse. Les quatre incréments partagent une transaction, annulée au premier refus. Le diagramme ne montre ni la restitution d'une réservation (DF-IAG-6), ni la panne de lecture des compteurs (IAG-01-S3).

| Limite | Propriété | Valeur par défaut | Demandes qui l'imputent | Exigence |
|---|---|---|---|---|
| Plafond de l'instance | `argos.ia.plafond-instance-jour` | 1 000 | toutes | IAG-03 |
| Quota de l'espace | `argos.ia.quota-espace-jour` | 100 | celles qui portent un espace | IAG-03 |
| Quota du compte | `argos.ia.quota-compte-jour` | 20 | le résumé d'actualité demandé par un utilisateur | IAG-18 |
| Sous-budget des résumés de veille | `argos.ia.resumes.quota-jour` | 50, par espace et pour l'ensemble des éléments sans espace | les résumés produits en arrière-plan | IAG-19 |

### DF-IAG-6 — Quel fournisseur sert une demande, et que devient son quota ?

- **Question** : quel fournisseur sert une demande, et le quota réservé est-il rendu ou compté ?
- **Type** : organigramme
- **Portée** : [EXISTANT] — `io.argos.aigateway.FournisseurModeleParTache` (`choisir`), `PasserelleIa` (`appelerModele`, `nonTransmis`), `heimdall.FournisseurHeimdall` (`executer`) ; tests cités aux « Règles métier » (IAG-10 à IAG-12) et `aigateway/PasserelleIaUnitaireTest#reservationRendueQuandLeFournisseurNEstPasJoint`, `#reservationRendueApresUnRefusAvantInference`, `#reservationGardeeApresUnePanneComptee`, `#fournisseurIndisponibleOuTropLentDonneUnRefusSansException`
- **Exigences** : IAG-10, IAG-11, IAG-12

```mermaid
flowchart TB
    debut(["Demande filtrée,<br/>quota réservé"]) --> choix{"Résumé demandé,<br/>HEIMDALL actif ?"}
    choix -->|oui| longueur{"Message trop long<br/>pour HEIMDALL ?"}
    choix -->|non| ollama["Émission unique<br/>vers Ollama"]
    longueur -->|"oui, rien n'est envoyé"| rendu["Quota rendu"]
    longueur -->|non| heimdall["Émission unique<br/>vers HEIMDALL"]
    heimdall --> retourHeimdall{"Issue chez<br/>HEIMDALL ?"}
    ollama --> retourOllama{"Issue chez<br/>Ollama ?"}
    retourHeimdall -->|"refus avant<br/>l'inférence"| rendu
    retourHeimdall -->|"non joint<br/>ou panne"| compte["Quota compté"]
    retourHeimdall -->|"réponse<br/>lisible"| validation["Quota compté,<br/>sortie validée ou rejetée"]
    retourOllama -->|"non joint"| rendu
    retourOllama -->|"panne"| compte
    retourOllama -->|"réponse<br/>lisible"| validation
    rendu --> absence(["INDISPONIBLE,<br/>aucun repli"])
    compte --> absence
    validation --> issue(["PRODUIT ou<br/>SORTIE_INVALIDE"])
```

Le diagramme part d'une réservation accordée (DF-IAG-5). « Résumé demandé » vise les trois tâches `resume-alerte`, `resume-actualite` et `resume-avis` ; HEIMDALL est inactif par défaut et tout passe alors par Ollama. Aucune flèche ne relie un fournisseur à l'autre : une panne de HEIMDALL laisse l'élément sans résumé. Seul un refus de HEIMDALL antérieur à l'inférence rend le quota (BE-0052, point 4) : HEIMDALL non joint, le quota reste compté, alors qu'Ollama non joint le rend.

| Issue de l'appel | Fournisseur | Quota | Joignabilité retenue pour le contrôle de santé |
|---|---|---|---|
| Message de plus de 12 000 caractères, non envoyé | HEIMDALL | rendu | inchangée |
| Refus 400, 401, 403, 413, 415, 422 ou 429 | HEIMDALL | rendu | inchangée |
| Connexion refusée ou trop lente, adresse introuvable | HEIMDALL | compté | `INJOIGNABLE` |
| Connexion refusée ou trop lente, adresse introuvable | Ollama | rendu | `INJOIGNABLE` |
| Autre statut que 200, délai dépassé, réponse illisible ou de plus de 1 Mio | les deux | compté | `INJOIGNABLE` |
| Appel interrompu | les deux | compté | inchangée |
| Réponse lisible, sortie conforme ou rejetée | les deux | compté | `JOIGNABLE` |

Pour Ollama, 400 à 429 sont des statuts comme les autres : le quota reste compté.

### DF-IAG-7 — Comment un résumé passe-t-il par HEIMDALL ?

- **Question** : qu'échangent ARGOS et HEIMDALL pour un résumé, et sous quelle forme chaque réponse revient-elle à la passerelle ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `io.argos.aigateway.heimdall.FournisseurHeimdall` (`executer`, `envoyer`, `sortie`, `refus`), `FournisseurModeleParTache` ; `aigateway/heimdall/FournisseurHeimdallTest#demandeAuFormatDeHeimdall`, `#sortieResérialiseeEnTexteJson`, `#refusAvantInferenceTypeParStatut`, `#autresStatutsSontDesPannesOrdinaires`, `#reponseIllisibleOuSansOutputEstUnePanne`, `#heimdallArreteDonneUneConnexionRefusee` ; `aigateway/ParcoursHeimdallTest`
- **Exigences** : IAG-10, IAG-11

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Quotas as QuotasIa
    participant Pass as PasserelleIa
    participant Aig as Fournisseur<br/>ModeleParTache
    participant Adapt as Fournisseur<br/>Heimdall
    participant Ext as HEIMDALL

    Pass->>Aig: executer(Requete d'un résumé)
    Aig->>Adapt: executer(Requete), HEIMDALL actif
    Adapt->>Ext: POST /v1/summaries, text et responseSchema
    alt 200, objet output lu avant le délai
        Ext-->>Adapt: objet output
        Adapt-->>Aig: Reponse, modèle heimdall
        Aig-->>Pass: Reponse
        Pass->>Pass: valider la sortie comme celle d'Ollama
    else 400, 401, 403, 413, 415, 422 ou 429
        Ext-->>Adapt: refus avant l'inférence
        Adapt-->>Aig: RefusAvantInference
        Aig-->>Pass: RefusAvantInference
        Pass->>Quotas: liberer(espace, compte, sous-budget)
    else HEIMDALL non joint, autre statut, délai dépassé ou réponse illisible
        Adapt-->>Aig: IOException
        Aig-->>Pass: IOException, quota compté
    end
```

La séquence détaille l'étape « executer » de DF-IAG-3 quand HEIMDALL est actif ; les contrôles qui précèdent, la trace et la réponse à l'appelant n'y sont pas repris. L'aiguillage transmet réponses et exceptions telles quelles. Un message trop long ne donne aucun échange (DF-IAG-6).

| Échange | Contenu | Précision |
|---|---|---|
| Corps de la demande | `text` : message de la tâche ; `responseSchema` : schéma de sa sortie | ni modèle, ni consignes, ni borne de jetons |
| En-têtes | `Authorization` : jeton porteur ; `X-Correlation-Id` : identifiant aléatoire par demande | le jeton n'est écrit dans aucun journal ni message d'erreur |
| Réponse 200 | seul l'objet `output` est lu, puis remis en texte JSON pour `ValidationSortie` | modèle tracé `heimdall`, zéro jeton, coût nul |
| Autre réponse | seul le statut est lu | le message d'erreur porte le statut et la corrélation |
| Aucune réponse | connexion impossible ou délai dépassé avant les en-têtes | `PanneComptee`, une `IOException` qui garde l'erreur du client HTTP en cause |
| Durée | `argos.ia.heimdall.delai` (`PT40S`) couvre l'attente des en-têtes et la lecture du corps | plus long que l'échéance de HEIMDALL (30 s), exigé au démarrage |

### DF-IAG-8 — Que se passe-t-il quand un fournisseur répond ses en-têtes puis se fige ?

- **Question** : combien de temps ARGOS attend-il une réponse commencée, et quelle issue rend-il ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `io.argos.commun.http.LectureBornee` (`octets` avec échéance), `heimdall.FournisseurHeimdall` et `ollama.FournisseurOllama` (`executer`) ; `commun/http/LectureBorneeTest#uneLectureFigeeEstInterrompueALEcheanceEtLeFluxFerme`, `aigateway/heimdall/FournisseurHeimdallTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai`, `aigateway/ollama/FournisseurOllamaTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai`, `aigateway/PasserelleIaUnitaireTest#fournisseurIndisponibleOuTropLentDonneUnRefusSansException`
- **Exigences** : IAG-14

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Pass as PasserelleIa
    participant Adapt as Fournisseur<br/>Heimdall<br/>ou Ollama
    participant Lect as LectureBornee
    participant Ext as fournisseur<br/>de modèle

    Pass->>Adapt: executer(Requete)
    Adapt->>Ext: POST sous le délai de la demande
    Ext-->>Adapt: statut 200 et en-têtes
    Adapt->>Lect: octets(flux, 1 Mio, reste du délai)
    alt corps complet avant l'échéance
        Ext-->>Lect: corps de la réponse
        Lect-->>Adapt: octets
        Adapt-->>Pass: Reponse
    else corps figé, échéance atteinte
        Lect-xExt: flux fermé, connexion coupée
        Lect-->>Adapt: LectureTropLongue
        Adapt-->>Pass: LectureTropLongue
        Pass->>Pass: INDISPONIBLE, quota compté
    end
```

L'échéance de lecture est le délai de la demande moins le temps passé jusqu'aux en-têtes : le délai (`argos.ia.heimdall.delai` ou `argos.ia.delai`) borne la demande entière, que le fournisseur ne reçoit qu'une fois. La séquence part d'une connexion établie ; DF-IAG-6 donne le sort du quota pour chaque issue, connexion impossible comprise, et DF-IAG-7 l'échange avec HEIMDALL.

| Échec d'une demande transmise | Exception | Moment |
|---|---|---|
| En-têtes absents au délai | `HttpTimeoutException`, portée par `PanneComptee` pour HEIMDALL | avant la lecture |
| Corps de plus de 1 Mio | `ReponseTropVolumineuse` | dès l'octet en trop |
| Corps figé ou trop lent | `LectureTropLongue` | à l'échéance, flux fermé |

Les trois sont des pannes ordinaires (`IOException`) : issue `INDISPONIBLE`, quota compté, aucune répétition.

### DF-IAG-9 — À quelles conditions le serveur démarre-t-il avec HEIMDALL actif ?

- **Question** : quelle configuration de HEIMDALL fait refuser le démarrage, et vers quels hôtes le jeton peut-il partir en clair ?
- **Type** : organigramme (activité)
- **Portée** : [EXISTANT] — `io.argos.aigateway.heimdall.FournisseurHeimdall` (`initialiser`, `hotesEnClairValides`, `adresseValide`, `jetonValide`) ; tests cités aux « Règles métier » (IAG-10, IAG-13) et `aigateway/heimdall/FournisseurHeimdallTest#declarationIgnoreeTantQueHeimdallEstDesactive`
- **Exigences** : IAG-13, IAG-10

```mermaid
flowchart TB
    debut(["Démarrage du serveur"]) --> actif{"HEIMDALL actif ?"}
    actif -->|non| inerte(["Démarre sans rien vérifier"])
    actif -->|oui| hotes{"Chaque hôte déclaré<br/>a un motif admis ?"}
    hotes -->|non| refus(["Démarrage refusé"])
    hotes -->|oui| adresse{"Adresse http(s)<br/>sans identifiants ?"}
    adresse -->|non| refus
    adresse -->|oui| clair{"https, boucle locale<br/>ou hôte déclaré ?"}
    clair -->|non| refus
    clair -->|oui| reste{"Jeton visible et délai<br/>de plus de 30 s ?"}
    reste -->|non| refus
    reste -->|oui| pret(["Démarre, client HEIMDALL créé"])
```

L'ordre est celui des contrôles du code : une déclaration invalide refuse le démarrage même quand l'adresse est en `https`. Le message de refus nomme la propriété en cause, jamais le jeton.

| Contrôle | Règle | Exigence |
|---|---|---|
| Hôte de `argos.ia.heimdall.hotes-http` | un libellé de lettres sans accent, chiffres et tirets, de 63 caractères au plus, sans point, ou `host.docker.internal` ; un nombre seul, décimal ou hexadécimal (`0x…`), est refusé car il peut désigner une adresse IPv4 ; casse et espaces autour ignorés, entrée vide ignorée | IAG-13-S3 |
| Adresse en clair | `http` admis vers `127.0.0.1`, `localhost`, `[::1]` ou un hôte déclaré ; `https` toujours admis | IAG-13-S1, IAG-13-S2 |
| Jeton et délai | jeton en caractères visibles, délai au-dessus de l'échéance de HEIMDALL | IAG-10-S3 |

## Critères d'acceptation

Scénarios IAG-01-S1 à IAG-05-S1 du changement `encadrer-appels-ia` ; IAG-06-S1 à S5 du changement `enrichir-ma-veille` ; IAG-07-S1 à IAG-08-S3 du changement `fiabiliser-resumes-ia` ; IAG-09-S1 et S2 du changement `motiver-les-rejets-ia` ; IAG-10-S1 à IAG-12-S1 du changement `fournisseur-heimdall` ; IAG-13-S1 à IAG-15-S2 du changement `heimdall-reseau-interne` ; IAG-01-S2 à S4, IAG-02-S3 et S4, IAG-03-S2 à S5, IAG-04-S2, IAG-05-S2, IAG-06-S6, IAG-07-S3 à S5, IAG-08-S4 à S8 et IAG-16-S1 à IAG-19-S4 du changement `inscrire-quotas-et-refus-de-la-passerelle-ia` ; QS-08, QS-09, QS-15. Preuves : tests cités aux « Règles métier » et, pour `encadrer-appels-ia`, matrice de [`tasks.md`](/openspec/changes/archive/2026-11-17-encadrer-appels-ia/tasks.md#matrice-de-traçabilité).

## Interprétations introduites par un changement

- [EXISTANT] Refus au-delà du plafond plutôt que bascule vers un autre modèle (décision D1 de `encadrer-appels-ia`) — `aigateway/PasserelleIaUnitaireTest#iag03S3PlafondDeLInstanceAtteintRefuseToutAppel`.
- Le résumé d'une alerte est imputé au premier espace concerné dont le quota n'est pas épuisé ; une actualité personnelle n'est imputée qu'au plafond de l'instance. [EXISTANT — `alerting/ResumeIaPasserelle.java` (`resumer`), `signal/web/ResumesIaActualites.java` ; aucun test ne vise le choix du premier espace]
- L'analyse complémentaire de la corrélation, qui transmet des noms de projets (INTERNAL), est désactivée par défaut ; elle ne mêle jamais deux espaces dans un appel. [EXISTANT — `chain/ParcoursIaTest#analyseDeCorrelationNeTransmetQueLesProjetsDeLEspaceEtNeCreeAucunImpact`, `application.properties` (`argos.ia.analyse-correlation.active`)]
- [EXISTANT] Aucun nouvel essai automatique après une panne du modèle : l'élément reste sans résumé (le résumé d'un élément de veille, IAG-06, est redemandé à une consultation ultérieure après `argos.ia.resumes.nouvel-essai`) — `aigateway/PasserelleIaUnitaireTest#fournisseurIndisponibleOuTropLentDonneUnRefusSansException`.
- [EXISTANT] L'IA est désactivée par défaut (`application.properties`, `argos.ia.active`), comme le service `ollama` ; une réservation est rendue quand Ollama n'a pas pu être joint (connexion refusée ou impossible, adresse introuvable), pas quand il a répondu en erreur ou trop tard — `aigateway/PasserelleIaUnitaireTest#reservationRendueQuandLeFournisseurNEstPasJoint`.
- [EXISTANT] Un résumé d'actualité produit est gardé en mémoire et resservi sans nouvel appel ni quota consommé — `chain/ParcoursIaTest#iag05S1ResumeIaDUneActualiteWebAvecMentionEtSources`.
- [EXISTANT — `fiabiliser-resumes-ia` D4, D6, D7 ; seuils en exigence, IAG-08-S4 à IAG-08-S8] Le contrôle de langue rejette toute lettre hors alphabet latin, exige, pour un résumé de six mots ou plus (passages cités compris pour le nombre de mots), un marqueur français, compte les marqueurs anglais et français hors passages cités entre guillemets ou accents graves et hors identifiants à trait d'union ou à deux-points (`is-glob`, `node:fs`), et rejette un résumé qui recopie l'essentiel d'une entrée (les justifications n'ont ni minimum de français ni refus de copie) : un texte anglais de moins de six mots et de moins de trois marqueurs passe, un texte en lettres grecques passe, un texte rédigé dans une autre langue à l'alphabet latin et pourvu d'un marqueur français passe, et un résumé français très chargé de termes anglais hors guillemets peut être rejeté — `aigateway/LangueSortieTest#limitesDeLHeuristique`, `aigateway/CopieEntreeTest`. Seuls l'alphabet, la langue et la copie sont contrôlés, jamais la fidélité.
- [EXISTANT] L'empreinte des entrées est calculée après filtrage : deux entrées qui ne diffèrent que par une donnée personnelle masquée ont la même empreinte — `aigateway/PasserelleIaUnitaireTest#empreinteCalculeeApresFiltrageSansDonneePersonnelleBrute`.

## Écarts constatés

- Le refus de démarrage d'un prompt modifié sans nouvelle version (`aigateway/RegistrePrompts.java`, `exigerEmpreinteInchangee`) n'a aucun test : seule l'inscription des empreintes est prouvée (`aigateway/PasserelleIaTest#registreDesPromptsVersionnesInscritAuDemarrage`).
- Le mode dégradé, la mention et les sources sont vérifiés par l'API REST et des tests unitaires de l'IHM. Les parcours Playwright vérifient la mention « produit par l'IA » d'une fiche réglementaire, sur des données préparées, dans les quatre mises en page du portail (`e2e/tests/veille.spec.ts`) et dans la mise en page « gazette » du client desktop (`e2e/desktop/affichage.spec.ts`) ; aucun test n'appelle un modèle réel.
- Par MCP, un résumé de fiche venu du modèle porte la mention (`mentionIa`) et ses sources (`sourcesResumeIa`, l'adresse du texte officiel) dans `get_regulatory_changes`, et il est rendu dans `resumeIa`, balisé et tronqué comme contenu externe, jamais dans `resumeValide`, réservé au résumé de l'expert. [EXISTANT — `mcp/ReglementaireMcpTest#iag05S1ResumeIaParMcpPorteLaMentionEtSesSources`, `mcp/ReglementaireMcpTest#mcp05S2ResumeIaBaliseEtAbsentDuResumeValide`, `mcp/OutilsReglementaires.java` ; changement archivé le 2026-12-09, [`mentionner-ia-dans-mcp`](/openspec/changes/archive/2026-12-09-mentionner-ia-dans-mcp/proposal.md)]
- La justification d'une suggestion de standard rédigée par le modèle, une fois la suggestion acceptée par un administrateur, devient la justification de l'entrée du référentiel (`catalog/standard/ReferentielEspace#decider`) : `get_technology_standard` et `check_dependency` la restituent sans la mention « produit par l'IA » ni ses sources (IAG-05).
- Les suggestions de l'analyse complémentaire de la corrélation ne sont restituées ni par l'API ni par l'IHM, et ne portent pas la mention IAG-05 : activée, l'analyse consomme les quotas des espaces sans résultat visible. Ses appels se font à la suite, un par espace, dans le fil de la corrélation, chacun borné par `argos.ia.delai`.
- L'alerte attend son résumé au plus `argos.alerting.resume-ia.delai-max` (10 s), alors qu'un appel à Ollama peut durer `argos.ia.delai` (60 s) et que le service traite une requête à la fois : sur un NAS, un résumé tardif est abandonné (état `INDISPONIBLE`) alors que l'appel, qui se poursuit, est compté et peut être tracé `PRODUIT`. La mesure sur le DS1522+ prévue par BE-0029 fixera ces délais.
- [DÉCISION — porteur, `enrichir-ma-veille` ; confirmée le 2026-12-24, IAG-01-S4] Avec l'IA désactivée, la demande d'un résumé d'élément est comptée (`argos_ia_resumes_total`, issue `DESACTIVEE`) et tracée dans `ia_appel` par `PasserelleIa#tracerDesactivee` (issue `DESACTIVEE`, aucun appel, aucun quota consommé), en arrière-plan et une seule fois par clé jusqu'au délai de reprise `argos.ia.resumes.nouvel-essai` (`aigateway/ProductionResumesTest#iag01S4ResumeDeVeilleDemandeIaDesactiveeTraceUneFois`) : le journal ne grossit pas à chaque consultation.
- [DÉCISION — porteur, `enrichir-ma-veille`] Un élément dont le texte est vide n'est pas résumé : aucune demande n'est faite et la page n'annonce pas « Résumé non disponible pour le moment », que l'IHM réserve aux éléments résumables, c'est-à-dire porteurs d'un texte (`api/veille/ResumesVeilleTest#elementSansTexteAucuneDemande`, `argos-ui/tests/veille-affichee.test.mjs`).
- [EXISTANT] Le sous-budget des résumés de veille (IAG-19) n'a pas d'issue propre : épuisé, il est tracé `QUOTA_ESPACE`, ou `PLAFOND_INSTANCE` pour un élément sans espace, alors que ces compteurs ne sont pas à leur limite. Le journal des appels ne distingue donc pas un quota d'espace épuisé d'un sous-budget épuisé (`aigateway/ProductionResumesTest#iag19S2SousBudgetDesResumesDeVeilleNePriveAucuneAutreTache`, `#iag19S3SousBudgetDesElementsSansEspaceRefuseCommePlafondDeLInstance`).
- [EXISTANT] HEIMDALL ne transmet aucun signal d'arrêt à la borne de jetons : pour lui, une sortie coupée n'est écartée que par la validation du JSON (IAG-07-S2), et IAG-07-S5 ne s'applique qu'à un fournisseur qui signale l'arrêt (`aigateway/heimdall/FournisseurHeimdall.java`).
- [DÉCISION — porteur, `enrichir-ma-veille`] La clé d'un résumé (nature, élément, version du prompt) ne contient pas l'empreinte du contenu : le résumé d'un avis révisé par sa source reste servi jusqu'à sa purge à 365 jours, avec la mention « produit par l'IA, à vérifier à la source ».
- [DÉCISION — porteur, `enrichir-ma-veille`] Dans les quatre mises en page, les faits (« À savoir ») précèdent le résumé de tout élément, fiches réglementaires et échéances comprises (INV-3 : un résumé IA ne remplace jamais un fait).
- [PROPOSITION — `enrichir-ma-veille`] Les fiches réglementaires de « Ma veille » ne reçoivent pas de résumé par ce mécanisme : leur résumé vient de la préparation des fiches (`fiche-reglementaire`) et se restitue quel que soit le contenu choisi.
- Les motifs de secrets (`token|secret|jeton` suivis de `:` ou `=`), de téléphone et d'IBAN peuvent refuser ou masquer un contenu public légitime ; le traitement continue alors sans IA.
- [DÉCISION — porteur, 2026-12-15, Q-1 de `fournisseur-heimdall`] HEIMDALL se règle par `ARGOS_IA_HEIMDALL_ACTIVE`, `ARGOS_IA_HEIMDALL_URL`, `ARGOS_IA_HEIMDALL_JETON` et `ARGOS_IA_HEIMDALL_DELAI` (`application.properties`, `compose.yaml`, `.env.example`) ; `ARGOS_IA_HEIMDALL_HOTES_HTTP` déclare les hôtes joints en clair depuis un conteneur (`heimdall-reseau-interne`) ; la passerelle HEIMDALL est jointe par `host.docker.internal` et par le réseau interne de son profil Compose, essai du dépôt HEIMDALL, non rejoué depuis ARGOS.
- [QUESTION] La recette de HEIMDALL sur l'installation du porteur (passerelle et modèle réels, ARGOS en conteneur, collecte avec HEIMDALL arrêté) n'est pas faite : tâche 2.4 de [`recetter-deploiement-nas-et-postes`](/openspec/changes/recetter-deploiement-nas-et-postes/tasks.md). Les preuves d'IAG-10 à IAG-15 sont des tests, contre un faux HEIMDALL local pour les échanges ; HEIMDALL reste désactivé par défaut.
- [EXISTANT — `fournisseur-heimdall`] Avec HEIMDALL, la consigne d'ARGOS n'est pas transmise : HEIMDALL applique la sienne, qui limite à trois phrases ; les deux phrases de `resume-alerte` ne sont pas garanties, seule la borne de 600 caractères de la validation de sortie les arrête.
- [EXISTANT] La validation de sortie ne contrôle ni les phrases ni les ordres injectés : une phrase d'un avis hostile recopiée dans un résumé français est acceptée, seuls les liens absents des entrées sont rejetés (IAG-15). Limite connue, acceptée avec [BE-0052](../architecture/adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md) — `aigateway/ValidationSortieAvisHostilesTest#phraseAnglaiseInjecteeDansUnResumeFrancaisTraverseLaValidation`.

## Questions ouvertes

Aucune. Questions du changement [`inscrire-quotas-et-refus-de-la-passerelle-ia`](/openspec/changes/archive/2026-12-27-inscrire-quotas-et-refus-de-la-passerelle-ia/proposal.md), répondues le 2026-12-24, Q-1 à Q-4 par le porteur du projet [DÉCISION], Q-5 par le code livré [EXISTANT] :

| ID | Question | Réponse |
|---|---|---|
| Q-1 | Les seuils du contrôle de langue sont-ils validés à leur valeur ? | oui : 6 mots, 1 marqueur français, 3 marqueurs anglais (IAG-08-S4 à IAG-08-S8) |
| Q-2 | Une demande refusée IA désactivée ou quotas illisibles laisse-t-elle une ligne au journal des appels ? | non, sauf le résumé de veille demandé IA désactivée (IAG-01-S3, IAG-01-S4) |
| Q-3 | Une sortie arrêtée à la borne, au JSON complet et conforme, est-elle rejetée ? | oui (IAG-07-S5) |
| Q-4 | IAG-02 vaut-elle pour un modèle local ? | oui : « à un modèle, local ou distant » |
| Q-5 | Sous quel motif compter cette sortie complète arrêtée à la borne ? | `COUPEE_A_LA_BORNE`, motif propre : le JSON est lisible |
