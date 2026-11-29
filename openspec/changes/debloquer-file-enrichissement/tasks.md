# Tâches : débloquer la file d'enrichissement, régler son débit sur NVD et sortir la corrélation du fil d'ingestion

<!--
Sprint 3 (AUD-QUA-24, AUD-PER-31, AUD-PER-02). Prérequis : traduire-erreurs-jdbc-domaine fusionné (capture de la panne par ErreurBase).
Migration : V30__files_enrichissement_et_correlation.sql (nom proposé) : colonne abandonne_le (Q-2) et table correlation_attente (Q-4). Chaque tâche laisse mvn -B -f argos-server/pom.xml verify vert.
-->

## 1. Décisions préalables

- [x] 1.1 Faire trancher Q-2 par le porteur (abandon persistant ou rattrapage comme aujourd'hui) — tranchée le 2026-11-29 : abandon persistant (colonne `abandonne_le`, V30), repris seulement à la prochaine modification de l'avis, « le rattrapage le reprend » écarté (design.md, D2) — couvre AUD-QUA-24, COL-15-S3, COL-15-S4 — vérification : réponse datée dans proposal.md
- [x] 1.2 Faire trancher Q-3 par le porteur (critère « récent », part réservée à l'arriéré) — tranchée le 2026-11-29 : date de dernière demande décroissante, sans part réservée ; date de publication et part réservée écartées (design.md, D3) — couvre AUD-PER-31, COL-17-S2 — vérification : réponse datée dans proposal.md
- [x] 1.3 Faire trancher Q-4 par le porteur (mécanisme, cadence et lot de la corrélation différée) — tranchée le 2026-11-29 : file persistante `correlation_attente` (V30), tâche toutes les 30 s, lots de `argos.correlation.taille-lot`, reprise après redémarrage ; observateur asynchrone écarté (design.md, D6) — couvre AUD-PER-02, COR-14-S2, COR-14-S3 — vérification : réponse datée dans proposal.md
- [x] 1.4 Faire trancher Q-1 (réglages de report d'un signal en erreur) et Q-5 (clé d'API NVD facultative) — tranchées le 2026-11-29 : réglages existants (`tentatives-max=8`, `delai-initial=PT5M` doublé jusqu'à `delai-max=PT6H`), aucun nouveau réglage (design.md, D1) ; clé facultative acceptée, secret de déploiement, 50 requêtes par 30 s avec clé, 5 sans (D5, D7) — couvre AUD-QUA-24, AUD-PER-31, COL-15, COL-16 — vérification : réponses datées dans proposal.md
- [ ] 1.5 Vérifier que `traduire-erreurs-jdbc-domaine` est fusionné ; sinon s'arrêter et le signaler — vérification : `TraitementEnrichissements` capture `ErreurBase`
- [ ] 1.6 Relire la limite publique de NVD (<https://nvd.nist.gov/developers/start-here>) et consigner la citation datée dans la fiche `collecte-avis-securite` — couvre COL-16 — vérification : citation et date dans la fiche ; capacités 5 (sans clé) et 50 (avec clé) confirmées, ou écart signalé au porteur avant la tâche 4.1

## 2. Migration V30 (décisions Q-2 et Q-4)

- [ ] 2.1 Écrire `V30__files_enrichissement_et_correlation.sql` (design.md, DC-4) : colonne `abandonne_le` et index partiel d'ordre `(demande_le DESC, signal_id) WHERE abandonne_le IS NULL` sur `enrichissement_attente` (Q-2, Q-3) ; table `correlation_attente` et son index (Q-4) ; vérifier avant d'écrire que le numéro V30 est libre (dernière migration fusionnée : V28) — couvre COL-15-S3, COR-14-S3 — vérification : Flyway sur base vide et sur base à V28/V29 ; `RolesBaseTest` et `ProprieteTablesTest` verts (table rattachée à `impact`)
- [ ] 2.2 Documentation du groupe : D-13 (`/docs/architecture/diagrams/d-13-modele-physique.md`), arc42 §5.3.1 (propriété de `correlation_attente`), §8.7 (V30), inventaire `/docs/architecture/diagrams/README.md` — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. File d'enrichissement débloquée et ordonnée (AUD-QUA-24, AUD-PER-31)

- [ ] 3.1 `TraitementEnrichissements` : panne et erreur imprévue appellent `reporter()` (tentative, délai, abandon) avec les réglages existants `argos.enrichissement.tentatives-max`, `delai-initial`, `delai-max`, sans nouveau réglage ; l'erreur imprévue reste retenue et relancée (D1) ; corriger le commentaire de `application.properties` sur le débit — couvre COL-15-S1, COL-15-S2 — vérification : `EnrichmentTest` simule une erreur imprévue puis une panne sur un signal parmi six : les autres sont enrichis, le fautif a une tentative de plus et une échéance 5 min après le passage à la première tentative, l'erreur imprévue est relancée ; aucune propriété `argos.enrichissement.*` ajoutée
- [ ] 3.2 État abandonné (D2) : l'abandon pose `abandonne_le` au lieu de supprimer la ligne ; `echus` et `rattraper` ignorent les lignes abandonnées ; `demander` (modification de l'avis) réactive une ligne abandonnée avec 0 tentative ; mettre à jour la Javadoc de `TraitementEnrichissements` (« le rattrapage le replacera ») — couvre COL-15-S3, COL-15-S4 — vérification : `EnrichmentTest` : 8 échecs → abandon journalisé, ligne conservée avec `abandonne_le` ; rattrapage sans effet ; modification de l'avis → signal de nouveau échu, 0 tentative, `abandonne_le` nul
- [ ] 3.3 `demander` n'insère que les signaux à alias `CVE-%` (D4) ; tri `demande_le DESC, signal_id`, sans part réservée à l'arriéré (D3) — couvre COL-17-S1, COL-17-S2, COL-17-S3, COL-17-S4 — vérification : `EnrichmentTest` : avis sans CVE absent de la file ; arriéré puis avis nouveau enrichi au premier passage ; signal de l'arriéré modifié servi avant les autres ; CVE ajoutée par modification → mise en file
- [ ] 3.4 Jauge `argos_enrichissement_file{etat}` relevée en fin de passage — couvre AUD-PER-31 (action) — vérification : test de `/q/metrics` (appelant autorisé) : jauge présente, étiquettes bornées (EXP-14-S3)
- [ ] 3.5 Documentation du groupe : fiche `/docs/specifications/collecte-avis-securite.md` (COL-15, COL-17 [PROPOSITION], DF-COL-1 complété : report sur erreur, ordre, état abandonné ; DC-2 repris comme vue d'états si utile) ; arc42 §8.5 (frontière « file d'enrichissement » : test d'erreur imprévue cité), §8.6 (jauge) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. Limiteur de débit NVD (AUD-PER-31, AUD-PER-02)

- [ ] 4.1 `LimiteurNvd` (fenêtre glissante de 30 s, capacité 5 sans clé, 50 avec clé (D5, D7), horloge injectée, sans sommeil) ; réservation par CVE avant l'appel de `NvdSource` ; requête différée → signal reporté à la fin de la fenêtre sans tentative ; CVE déjà servies depuis la demande non réinterrogées (D5) — couvre COL-16-S1 — vérification : test unitaire du limiteur sur horloge simulée (sans clé : 6e requête refusée dans la fenêtre, acceptée après ; avec clé : 51e refusée) ; `EnrichmentTest` avec 12 CVE et NVD simulée : aucune fenêtre de 30 s avec plus de 5 appels, aucune tentative comptée pour les différées ; `HorlogeInjecteeTest`, `TestsSansSommeilTest` verts
- [ ] 4.2 Refus de NVD (429/403) traité comme indisponibilité, report selon COL-04-S3 — couvre COL-16-S2 — vérification : `EnrichmentTest` avec NVD simulée répondant 429
- [ ] 4.3 Clé d'API facultative (D7) : propriété `argos.sources.nvd.api-key=${ARGOS_NVD_API_KEY:}` (noms proposés) lue par `NvdSource` ; présente, en-tête `apiKey` et capacité 50 ; absente ou vide, capacité 5 ; jamais journalisée ni portée par un message d'exception — couvre COL-16-S3 — vérification : `EnrichmentTest` avec clé : en-tête `apiKey` présent, au plus 50 appels par fenêtre ; journaux capturés sans la valeur de la clé ; sans clé, aucun en-tête `apiKey`
- [ ] 4.4 Documentation du groupe : fiche `collecte-avis-securite` (COL-16 [PROPOSITION], clé facultative [DÉCISION], source NVD datée) ; guide `/docs/deploiement/synology-et-pc.md` (variable `ARGOS_NVD_API_KEY`, facultative, secret, effet sur le débit) ; arc42 §8.4 (ligne `vulnintel-enrichissement` : débit par requête NVD, 5 ou 50 par 30 s) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 4.5 Configuration de déploiement (D7) : `compose.yaml`, bloc `environment` du service `argos` : `ARGOS_NVD_API_KEY: ${ARGOS_NVD_API_KEY:-}` ; `.env.example` : `ARGOS_NVD_API_KEY=` sans valeur, à côté des jetons de forge, avec un commentaire « clé facultative, secret » ; `scripts/verifier-configuration.mjs` : la parité couvre la nouvelle variable (propriétés, `compose.yaml`, `.env.example`, guide) et le contrôle signale une valeur renseignée pour cette variable dans `.env.example` — couvre COL-16-S3 — vérification : `node scripts/verifier-configuration.mjs` sans écart ; un cas de test du script (variable absente de `compose.yaml`, ou valeur renseignée dans `.env.example`) produit l'écart attendu

## 5. Corrélation hors du fil d'ingestion (AUD-PER-02)

- [ ] 5.1 `CorrelationEngine.onSignalChanged` n'insère plus qu'une demande dans `correlation_attente` ; tâche `impact-correlation` (`@TacheObservee`, `SKIP`, toutes les 30 s par `argos.correlation.cadence=30s`, nom proposé) : lots de `argos.correlation.taille-lot` (500) via `correlerLot`, retrait gardé par `demande_le`, isolation signal par signal sur erreur de lot, report et abandon selon D6 (tentatives et délais : [PROPOSITION], mêmes valeurs que l'enrichissement) — couvre COR-14-S1, COR-14-S2, COR-14-S3 — vérification : test d'intégration : synchronisation OSV poursuivie pendant une corrélation ralentie, impacts publiés ensuite ; panne simulée puis reprise sans action ; file relue après redémarrage simulé ; COR-07 sans doublon ; tests de corrélation existants (COR-01 à COR-13) et `AlertesTest` verts ; `ObservateursEvenementsTest`, `TachesObserveesTest` verts
- [ ] 5.2 Mettre à jour ADR-0039 (Proposé) : limiteur par requête NVD, 5 ou 50 requêtes par 30 s selon la clé facultative (compromis « sans limiteur par jeton » remplacé), file persistante de corrélation traitée toutes les 30 s ; signaler au porteur que l'ADR reste Proposé ; index `/docs/architecture/arc42/09-decisions.md` si le titre change — couvre AUD-PER-02, AUD-PER-31 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 5.3 Documentation du groupe : fiche `/docs/specifications/correlation-impact.md` (COR-14 [PROPOSITION], DF-COR-2 : corrélation différée) ; arc42 §5.3 (impact-engine, vuln-intel), §6 (scénario d'ingestion), §8.4 (tâche `impact-correlation`), §8.5 (frontière « file de corrélation » et son test), §8.6 (jauge `argos_correlation_file`) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 5.4 Mesure : durée d'une synchronisation OSV d'amorçage sur la pile E2E avant et après ; délai entre enregistrement d'un avis et publication de ses impacts — couvre AUD-PER-02 — vérification : mesures consignées dans design.md (« Performance »)
- [ ] 5.5 Note de version : signaler qu'un signal dont la corrélation est en cours à l'arrêt de l'ancienne version n'est corrélé qu'à sa prochaine modification (risque accepté par le porteur le 2026-11-29 ; design.md, « Compatibilité ») — couvre AUD-PER-02, COR-14 — vérification : la note de version contient ce point

## 6. Vérifications d'intégration

- [ ] 6.1 Valider le changement — vérification : `openspec validate debloquer-file-enrichissement --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 6.2 Suite complète et performance — vérification : `mvn -B -f argos-server/pom.xml verify` vert ; `npm --prefix e2e run test:performance` dans la cible d'arc42 §10.2 Q-05

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| COL-15 | COL-15-S1 | D1, DC-1 | 3.1 | `EnrichmentTest` (erreur imprévue) | à écrire |
| COL-15 | COL-15-S2 | D1, DC-1 | 3.1 | `EnrichmentTest` (panne) | à écrire |
| COL-15 | COL-15-S3 | D2, DC-2, DC-4 | 1.1, 2.1, 3.2 | `EnrichmentTest` (abandon, rattrapage) | à écrire ; Q-2 tranchée |
| COL-15 | COL-15-S4 | D2, DC-2 | 1.1, 3.2 | `EnrichmentTest` (réactivation) | à écrire ; Q-2 tranchée |
| COL-16 | COL-16-S1 | D5, DC-1 | 1.6, 4.1 | test de `LimiteurNvd` ; `EnrichmentTest` (12 CVE) | à écrire ; source NVD à relire |
| COL-16 | COL-16-S2 | D5 | 4.2 | `EnrichmentTest` (429) | à écrire |
| COL-16 | COL-16-S3 | D5, D7 | 1.4, 4.1, 4.3, 4.5 | test de `LimiteurNvd` (capacité 50) ; `EnrichmentTest` (clé) ; `verifier-configuration.mjs` | à écrire ; Q-5 tranchée |
| COL-17 | COL-17-S1 | D4 | 3.3 | `EnrichmentTest` (sans CVE) | à écrire |
| COL-17 | COL-17-S2 | D3, DC-1 | 1.2, 3.3 | `EnrichmentTest` (ordre) | à écrire ; Q-3 tranchée |
| COL-17 | COL-17-S4 | D3 | 1.2, 3.3 | `EnrichmentTest` (signal de l'arriéré modifié) | à écrire |
| COL-17 | COL-17-S3 | D4 | 3.3 | `EnrichmentTest` (CVE ajoutée) | à écrire |
| COR-14 | COR-14-S1 | D6, DC-3 | 5.1, 5.4 | test de corrélation différée ; mesure E2E | à écrire |
| COR-14 | COR-14-S2 | D6, DC-3 | 1.3, 5.1 | test de reprise après panne | à écrire ; Q-4 tranchée |
| COR-14 | COR-14-S3 | D6, DC-4 | 1.3, 2.1, 5.1 | test de redémarrage simulé, COR-07 | à écrire ; Q-4 tranchée |

## Décisions du porteur

- Q-1 — report d'un signal en erreur : réglages existants (`tentatives-max=8`, `delai-initial=PT5M` doublé jusqu'à `delai-max=PT6H`), aucun nouveau réglage [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1].
- Q-2 — abandon persistant (colonne `abandonne_le`, V30), repris seulement à la prochaine modification de l'avis ; reprise par le rattrapage écartée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D2].
- Q-3 — « récent » = date de la dernière demande, décroissante, sans part réservée ; date de publication et part réservée écartées [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D3].
- Q-4 — corrélation différée par file persistante `correlation_attente` (V30), tâche toutes les 30 s, lots de `argos.correlation.taille-lot`, reprise après redémarrage ; observateur asynchrone écarté [DÉCISION — porteur du projet, 2026-11-29, Q-4 ; design.md, D6].
- Q-5 — clé d'API NVD facultative, secret de déploiement (`ARGOS_NVD_API_KEY`, nom proposé), 50 requêtes par 30 s avec clé, 5 sans [DÉCISION — porteur du projet, 2026-11-29, Q-5 ; design.md, D5, D7].

## Workflow follow-up

- Basculer dans les fiches `collecte-avis-securite` et `correlation-impact` les statuts [PROPOSITION] de COL-15 à COL-17 et COR-14 selon les preuves ; mettre à jour le statut d'AUD-QUA-24, AUD-PER-31 et AUD-PER-02.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive debloquer-file-enrichissement`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/debloquer-file-enrichissement/` par les specs principales, puis exécuter `node scripts/verifier-docs.mjs`.
