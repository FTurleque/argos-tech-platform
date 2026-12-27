# Spécifications fonctionnelles ARGOS

Ce dossier contient la **documentation fonctionnelle durable** d'ARGOS : une fiche par capacité, ses diagrammes métier et le suivi de couverture des exigences. Il complète OpenSpec et arc42 sans les dupliquer.

## Répartition des responsabilités

| Support | Contenu | Emplacement |
|---|---|---|
| Specs de référence OpenSpec | exigences normatives **livrées**, scénarios | `/openspec/specs/<capability-path>/spec.md` |
| Changements OpenSpec | deltas d'exigences **proposés**, proposition, conception propre au changement, tâches, traçabilité | `/openspec/changes/<change-id>/` |
| Fiches capacité (ce dossier) | contexte fonctionnel durable : acteurs, règles, droits, diagrammes métier, questions | `/docs/specifications/<capability-path>.md` |
| Architecture consolidée | arc42, vues C4, diagrammes de conception maintenus | `/docs/architecture/` |
| ADR | décisions structurantes et leurs conséquences | `/docs/architecture/adr/` |

Règles :

- une exigence normative n'est écrite qu'une fois, dans OpenSpec ; les fiches la citent par identifiant ;
- la synchronisation ou l'archivage OpenSpec ne met à jour ni les fiches, ni arc42, ni les diagrammes : les tâches de chaque changement le prévoient ;
- un contenu introduit par un changement non archivé porte le statut [PROPOSITION] et l'identifiant du changement ;
- le guide d'utilisation du schéma est [`guide-openspec-detailed-uml.md`](guide-openspec-detailed-uml.md) ; le modèle de fiche est [`_modele-fiche-capacite.md`](_modele-fiche-capacite.md).

## Statuts des informations

| Statut | Signification | Équivalent arc42 |
|---|---|---|
| [EXIGENCE] | comportement attendu issu d'une exigence validée ou d'un ADR accepté | Accepté |
| [EXISTANT] | comportement existant vérifié par une preuve versionnée | Observé |
| [DÉCISION] | décision de conception prise | Accepté |
| [PROPOSITION] | proposition à valider, y compris ADR « Proposé » | Décision proposée / Hypothèse à valider |
| [QUESTION] | question ouverte | Non déterminé |

[DÉCISION] du porteur du projet (sprint 6 de l'audit) : une exigence d'une spec de référence dont le changement est archivé et qu'un test versionné prouve est au statut [EXIGENCE] ; une exigence d'un changement encore actif reste au statut [PROPOSITION]. Le statut d'une exigence se lit dans sa spec de référence et dans la ligne correspondante de sa fiche.

## Registre des capacités et des préfixes

Un préfixe n'est jamais réattribué ; un identifiant d'exigence retiré n'est jamais réutilisé.

Identifiants réservés : les numéros 17 et 18 du préfixe `ACC` et les numéros 21 à 23 du préfixe `EXP` ne sont attribués à aucune exigence et ne le seront jamais ; aucune spec, aucun changement ni aucune fiche ne les définit et aucune exigence n'est à y reconstituer ([DÉCISION] du porteur du projet, sprint 6 de l'audit).

| Capacité | Préfixe | Fiche | Spec de référence | Changement | Statut |
|---|---|---|---|---|---|
| `collecte-avis-securite` | `COL` | [fiche](collecte-avis-securite.md) | [spec](/openspec/specs/collecte-avis-securite/spec.md) | `2026-11-20-formaliser-chaine-securite-poc` (archivé, COL-01 à COL-08) ; `2026-11-20-automatiser-chaine-veille` (archivé, COL-09, COL-10) ; `2026-11-25-isoler-erreurs-aux-frontieres` (archivé, COL-11) ; `2026-11-26-rendre-ingestion-asynchrone` (archivé, COL-04 modifiée, COL-12) ; `2026-12-02-debloquer-file-enrichissement` (archivé, COL-15, COL-16, COL-17) ; `2026-12-02-fiabiliser-amorcage-osv` (archivé, COL-13, COL-14) ; [`2026-12-13-completer-le-parametrage`](/openspec/changes/archive/2026-12-13-completer-le-parametrage/proposal.md) (archivé, COL-18) ; [`borner-la-reprise-de-l-enrichissement`](/openspec/changes/archive/2026-12-27-borner-la-reprise-de-l-enrichissement/proposal.md) (archivé, COL-04 modifiée) | livrée |
| `inventaire-sbom` | `INV` | [fiche](inventaire-sbom.md) | [spec](/openspec/specs/inventaire-sbom/spec.md) | `2026-11-20-formaliser-chaine-securite-poc` (archivé, INV-01 à INV-06) ; `2026-11-20-automatiser-chaine-veille` (archivé, INV-07 à INV-10) ; `2026-11-25-isoler-erreurs-aux-frontieres` (archivé, INV-11) ; `2026-11-26-alimenter-inventaire-et-completer-ihm` (archivé, INV-12, INV-13) ; `2026-11-27-retenir-importer-et-paginer` (archivé, INV-14, INV-09 modifiée) ; `2026-12-07-borner-imports-inventaire` (archivé, INV-16, INV-17) ; `2026-12-02-borner-memoire-lecture-inventaire` (archivé, INV-18) ; `2026-12-07-restreindre-rattachement-depots` (archivé, INV-15) ; [`preciser-obsolescence-et-refus-de-l-inventaire`](/openspec/changes/archive/2026-12-27-preciser-obsolescence-et-refus-de-l-inventaire/proposal.md) (archivé, INV-03, INV-05, INV-06, INV-12, INV-13 et INV-17 modifiées) ; [`preciser-lien-des-rappels-et-priorite-de-la-sbom`](/openspec/changes/archive/2026-12-27-preciser-lien-des-rappels-et-priorite-de-la-sbom/proposal.md) (archivé, INV-08 modifiée) | livrée |
| `correlation-impact` | `COR` | [fiche](correlation-impact.md) | [spec](/openspec/specs/correlation-impact/spec.md) | `2026-11-20-formaliser-chaine-securite-poc` (archivé, COR-01 à COR-08) ; `2026-11-20-automatiser-chaine-veille` (archivé, COR-09 à COR-12) ; `2026-11-27-accelerer-requetes-chaudes` (archivé, COR-07 modifiée, COR-13) ; `2026-12-01-appliquer-arbitrages-sprints-2-3` (archivé, COR-15) ; `2026-12-02-completer-conservation-donnees` (archivé, COR-11 modifiée) ; `2026-12-02-debloquer-file-enrichissement` (archivé, COR-14) ; `2026-12-09-garantir-correlation-signaux` (archivé, COR-14 modifiée, COR-16) ; [`preciser-obsolescence-et-transitions-des-impacts`](/openspec/changes/archive/2026-12-27-preciser-obsolescence-et-transitions-des-impacts/proposal.md) (archivé, COR-06, COR-08, COR-11 et COR-12 modifiées, COR-17 à COR-19) | livrée |
| `abonnements-veille` | `ABO` | [fiche](abonnements-veille.md) | [spec](/openspec/specs/abonnements-veille/spec.md) | `2026-11-20-formaliser-chaine-securite-poc` (archivé, ABO-01 à ABO-06) ; `2026-11-20-automatiser-chaine-veille` (archivé, ABO-07, ABO-08) ; `2026-12-01-appliquer-arbitrages-sprints-2-3` (archivé, ABO-09) ; `2026-12-11-suivre-des-sujets` (archivé, ABO-10) ; `2026-12-10-suivre-des-entites-cinema` (archivé, ABO-11) ; `barometres-emploi` (en cours, ABO-12) ; `2026-12-07-revoir-navigation-et-veille` (archivé, ABO-13) ; `2026-12-12-afficher-un-profil-a-la-fois` (archivé, ABO-14) ; [`aligner-libelle-et-refus-des-abonnements`](/openspec/changes/archive/2026-12-27-aligner-libelle-et-refus-des-abonnements/proposal.md) (archivé, ABO-06 et ABO-13 modifiées) | livrée |
| `performance-api-mcp` | `PERF` | [fiche](performance-api-mcp.md) | [spec](/openspec/specs/performance-api-mcp/spec.md) | `2026-11-20-automatiser-chaine-veille` (archivé, PERF-01, PERF-02) ; `2026-11-27-retenir-importer-et-paginer` (archivé, PERF-03) ; `2026-11-27-accelerer-requetes-chaudes` (archivé, PERF-02 modifiée) ; `2026-12-01-appliquer-arbitrages-sprints-2-3` (archivé, PERF-06) ; `2026-12-01-paginer-listes-restantes` (archivé, PERF-04, PERF-05) ; `2026-12-08-borner-listes-mcp-et-invitations` (archivé, PERF-07, PERF-08) ; [`ecrire-exceptions-au-format-pagine`](/openspec/changes/archive/2026-12-27-ecrire-exceptions-au-format-pagine/proposal.md) (archivé, PERF-03 modifiée) | livrée |
| `affichage-personnalise` | `AFF` | [fiche](affichage-personnalise.md) | [spec](/openspec/specs/affichage-personnalise/spec.md) | `2026-11-19-personnaliser-profils-et-affichage` (archivé) ; [`2026-12-11-enrichir-ma-veille`](/openspec/changes/archive/2026-12-11-enrichir-ma-veille/proposal.md) (archivé, AFF-06, AFF-07) ; `2026-12-07-revoir-navigation-et-veille` (archivé, AFF-08, AFF-09) ; [`2026-12-08-regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/proposal.md) (archivé, AFF-10) ; `2026-12-12-refondre-navigation-et-pages` (archivé, AFF-08, AFF-10 modifiées, AFF-11) ; `2026-12-12-proposer-un-theme-sombre` (archivé, AFF-12) ; [`2026-12-13-completer-le-parametrage`](/openspec/changes/archive/2026-12-13-completer-le-parametrage/proposal.md) (archivé, AFF-10 modifiée) | livrée |
| `profils-veille` | `PRF` | [fiche](profils-veille.md) | [spec](/openspec/specs/profils-veille/spec.md) | `2026-11-19-personnaliser-profils-et-affichage` (archivé) ; `2026-11-20-optimiser-ma-veille` (archivé, PRF-07) ; `2026-11-25-durcir-autorisations-et-debits` (archivé, PRF-08) ; `2026-11-27-accelerer-requetes-chaudes` (archivé, PRF-07 modifiée, PRF-09) ; `2026-12-01-paginer-listes-restantes` (archivé, PRF-10) ; [`2026-12-11-enrichir-ma-veille`](/openspec/changes/archive/2026-12-11-enrichir-ma-veille/proposal.md) (archivé, PRF-11 à PRF-14) ; `2026-12-11-suivre-des-sujets` (archivé, PRF-15) ; `2026-12-10-suivre-des-entites-cinema` (archivé, PRF-16) ; `2026-12-06-fiabiliser-ma-veille` (archivé, PRF-07 et PRF-10 modifiées, PRF-17) ; `2026-12-07-revoir-navigation-et-veille` (archivé, PRF-18, PRF-19) ; [`2026-12-08-regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/proposal.md) (archivé, PRF-21) ; `2026-12-12-refondre-navigation-et-pages` (archivé, PRF-23, PRF-12, PRF-13 et PRF-16 modifiées) ; `2026-12-12-afficher-un-profil-a-la-fois` (archivé, PRF-02 modifiée, PRF-22) ; [`limiter-motifs-des-actualites-a-l-existant`](/openspec/changes/archive/2026-12-27-limiter-motifs-des-actualites-a-l-existant/proposal.md) (archivé, PRF-23 modifiée) ; [`nommer-profils-la-page-des-profils`](/openspec/changes/archive/2026-12-27-nommer-profils-la-page-des-profils/proposal.md) (archivé, PRF-19 modifiée) | livrée |
| `comptes-acces` | `ACC` | [fiche](comptes-acces.md) | [spec](/openspec/specs/comptes-acces/spec.md) | `2026-11-17-gerer-comptes-et-acces` (archivé) ; `2026-11-18-connecter-ihm-oidc` (archivé, ACC-07 à ACC-10) ; `2026-11-25-rendre-portail-deployable` (archivé, ACC-11 à ACC-13) ; `2026-11-25-durcir-autorisations-et-debits` (archivé, ACC-14) ; `2026-11-27-retenir-importer-et-paginer` (archivé, ACC-15) ; `2026-12-09-exiger-https-portail-distant` (archivé, ACC-11 modifiée, ACC-16) ; `2026-12-09-appliquer-reliquats-documentation` (archivé, ACC-02 S3 à S5) ; `2026-12-09-durcir-ia-invitations-et-liens-desktop` (archivé, ACC-19) ; `2026-12-07-revoir-navigation-et-veille` (archivé, ACC-07 modifiée) ; [`2026-12-13-completer-le-parametrage`](/openspec/changes/archive/2026-12-13-completer-le-parametrage/proposal.md) (archivé, ACC-20 à ACC-25) ; [`2026-12-18-mettre-en-cache-les-fichiers-de-l-ihm`](/openspec/changes/archive/2026-12-18-mettre-en-cache-les-fichiers-de-l-ihm/proposal.md) (archivé, ACC-26) ; [`2026-12-22-retirer-inscription-ouverte`](/openspec/changes/archive/2026-12-22-retirer-inscription-ouverte/proposal.md) (archivé, ACC-02 modifiée, ACC-27) ; [`preciser-refus-et-roles-des-comptes`](/openspec/changes/archive/2026-12-27-preciser-refus-et-roles-des-comptes/proposal.md) (archivé, ACC-01, ACC-03 à ACC-05, ACC-09, ACC-15, ACC-20, ACC-21, ACC-24 et ACC-25 modifiées, ACC-28 à ACC-30) | livrée |
| `alertes-digests` | `ALR` | [fiche](alertes-digests.md) | [spec](/openspec/specs/alertes-digests/spec.md) | `2026-11-16-diffuser-alertes-et-digests` (archivé) ; `2026-11-20-automatiser-chaine-veille` (archivé, ALR-07) ; `2026-11-25-durcir-autorisations-et-debits` (archivé, ALR-08) ; `2026-11-26-alimenter-inventaire-et-completer-ihm` (archivé, ALR-09) ; `2026-11-27-accelerer-requetes-chaudes` (archivé, ALR-10) ; [`2026-12-22-limiter-alertes-aux-profils-actifs`](/openspec/changes/archive/2026-12-22-limiter-alertes-aux-profils-actifs/proposal.md) (archivé, ALR-11, ALR-12) ; [`borner-envoi-et-liens-des-alertes`](/openspec/changes/archive/2026-12-27-borner-envoi-et-liens-des-alertes/proposal.md) (archivé, ALR-05, ALR-06, ALR-07 et ALR-09 modifiées, ALR-13 à ALR-15) ; [`preciser-lien-des-rappels-et-priorite-de-la-sbom`](/openspec/changes/archive/2026-12-27-preciser-lien-des-rappels-et-priorite-de-la-sbom/proposal.md) (archivé, ALR-09 modifiée) | livrée |
| `notifications-poste` | `NOT` | [fiche](notifications-poste.md) | [spec](/openspec/specs/notifications-poste/spec.md) | `2026-11-20-notifier-sur-le-poste` (archivé) ; `2026-12-10-securiser-publication-desktop` (archivé, NOT-07, NOT-08, NOT-09) ; `2026-12-09-durcir-ia-invitations-et-liens-desktop` (archivé, NOT-10) ; [`durcir-permissions-desktop`](/openspec/changes/durcir-permissions-desktop/proposal.md) (actif, NOT-11, implémentée ; version publiée sur décision du porteur) | livrée |
| `serveur-mcp` | `MCP` | [fiche](serveur-mcp.md) | [spec](/openspec/specs/serveur-mcp/spec.md) | `2026-11-20-exposer-serveur-mcp` (archivé, MCP-01 à MCP-07) ; `2026-11-25-isoler-erreurs-aux-frontieres` (archivé, MCP-08) ; `2026-12-08-borner-listes-mcp-et-invitations` (archivé, MCP-09) ; `2026-12-09-mentionner-ia-dans-mcp` (archivé, MCP-05 modifiée) | livrée |
| `passerelle-ia` | `IAG` | [fiche](passerelle-ia.md) | [spec](/openspec/specs/passerelle-ia/spec.md) | `2026-11-17-encadrer-appels-ia` (archivé) ; [`2026-12-11-enrichir-ma-veille`](/openspec/changes/archive/2026-12-11-enrichir-ma-veille/proposal.md) (archivé, IAG-06) ; [`2026-12-13-fiabiliser-resumes-ia`](/openspec/changes/archive/2026-12-13-fiabiliser-resumes-ia/proposal.md) (archivé, IAG-07, IAG-08) ; [`2026-12-13-motiver-les-rejets-ia`](/openspec/changes/archive/2026-12-13-motiver-les-rejets-ia/proposal.md) (archivé, IAG-09) ; `fournisseur-heimdall` (archivé, IAG-10 à IAG-12) ; `heimdall-reseau-interne` (archivé, IAG-13 à IAG-15) ; [`inscrire-quotas-et-refus-de-la-passerelle-ia`](/openspec/changes/archive/2026-12-27-inscrire-quotas-et-refus-de-la-passerelle-ia/proposal.md) (archivé, IAG-01 à IAG-08 modifiées, IAG-16 à IAG-19) | livrée |
| `veille-reglementaire` | `REG` | [fiche](veille-reglementaire.md) | [spec](/openspec/specs/veille-reglementaire/spec.md) | `2026-11-17-suivre-veille-reglementaire` (archivé) ; `2026-11-25-durcir-autorisations-et-debits` (archivé, REG-09) ; `2026-12-07-restreindre-rattachement-depots` (archivé, REG-10) ; `2026-12-06-fiabiliser-ma-veille` (archivé, REG-11) ; [`2026-12-13-completer-le-parametrage`](/openspec/changes/archive/2026-12-13-completer-le-parametrage/proposal.md) (archivé, REG-12 à REG-14) ; [`borner-listes-et-refus-de-la-veille-reglementaire`](/openspec/changes/archive/2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire/proposal.md) (archivé, REG-01, REG-04 à REG-07, REG-09 et REG-11 modifiées, REG-15 à REG-24) | livrée |
| `radar-standards` | `RAD` | [fiche](radar-standards.md) | [spec](/openspec/specs/radar-standards/spec.md) | `2026-11-16-construire-radar-et-standards` (archivé) ; `2026-11-25-isoler-erreurs-aux-frontieres` (archivé, RAD-07) ; `2026-11-26-rendre-ingestion-asynchrone` (archivé, RAD-07 modifiée) ; `2026-11-26-alimenter-inventaire-et-completer-ihm` (archivé, RAD-08, RAD-09) ; `2026-11-27-accelerer-requetes-chaudes` (archivé, RAD-10) ; [`2026-12-13-completer-le-parametrage`](/openspec/changes/archive/2026-12-13-completer-le-parametrage/proposal.md) (archivé, RAD-11) ; [`clarifier-rappels-et-bornes-du-radar`](/openspec/changes/archive/2026-12-27-clarifier-rappels-et-bornes-du-radar/proposal.md) (archivé, RAD-01 à RAD-06, RAD-09 et RAD-11 modifiées, RAD-12 à RAD-14) | livrée |
| `veille-rss-web` | `WEB` | [fiche](veille-rss-web.md) | [spec](/openspec/specs/veille-rss-web/spec.md) | `2026-11-16-collecter-veille-rss-web` (archivé) ; `2026-11-25-epingler-adresse-veille-web` (archivé, WEB-07) ; [`2026-12-11-enrichir-ma-veille`](/openspec/changes/archive/2026-12-11-enrichir-ma-veille/proposal.md) (archivé, WEB-08) ; `2026-12-07-partager-analyse-veille-web` (archivé, WEB-09, WEB-10) ; `2026-12-12-ranger-les-sources-automatiquement` (archivé, WEB-11) ; [`2026-12-18-borner-contenus-web-en-attente`](/openspec/changes/archive/2026-12-18-borner-contenus-web-en-attente/proposal.md) (archivé, WEB-12) ; [`2026-12-18-reserver-place-collecte-planifiee`](/openspec/changes/archive/2026-12-18-reserver-place-collecte-planifiee/proposal.md) (archivé, WEB-12, WEB-13) ; [`inscrire-limites-et-refus-de-la-veille-web`](/openspec/changes/archive/2026-12-27-inscrire-limites-et-refus-de-la-veille-web/proposal.md) (archivé, WEB-01 à WEB-08, WEB-10 et WEB-12 modifiées, WEB-14 à WEB-21) | livrée |
| `recherche-veille` | `RCH` | [fiche](recherche-veille.md) | [spec](/openspec/specs/recherche-veille/spec.md) | `2026-11-18-rechercher-et-filtrer` (archivé) ; `2026-11-25-durcir-autorisations-et-debits` (archivé, RCH-06) ; `2026-11-27-accelerer-requetes-chaudes` (archivé, RCH-07) ; `2026-12-12-refondre-navigation-et-pages` (archivé, RCH-08) ; [`ecrire-ordre-des-resultats-de-recherche`](/openspec/changes/archive/2026-12-27-ecrire-ordre-des-resultats-de-recherche/proposal.md) (archivé, RCH-01 modifiée) | livrée |
| `activite-projets` | `PIN` | [fiche](activite-projets.md) | [spec](/openspec/specs/activite-projets/spec.md) | `2026-11-17-mesurer-activite-projets` (archivé) ; `2026-11-26-alimenter-inventaire-et-completer-ihm` (archivé, PIN-06) ; `2026-12-07-restreindre-rattachement-depots` (archivé, PIN-07) ; [`inscrire-cadence-et-refus-de-l-activite-des-projets`](/openspec/changes/archive/2026-12-27-inscrire-cadence-et-refus-de-l-activite-des-projets/proposal.md) (archivé, PIN-01, PIN-04 et PIN-06 modifiées, PIN-08 à PIN-11) | livrée |
| `profil-artiste` | `ART` | [fiche](profil-artiste.md) | [spec](/openspec/specs/profil-artiste/spec.md) | `2026-11-17-ajouter-profil-artiste` (archivé) ; `2026-11-26-alimenter-inventaire-et-completer-ihm` (archivé, ART-07) ; `2026-11-27-retenir-importer-et-paginer` (archivé, ART-08) ; `2026-12-07-revoir-navigation-et-veille` (archivé, ART-07 modifiée) ; [`corriger-resume-d-opportunite-du-profil-artiste`](/openspec/changes/archive/2026-12-27-corriger-resume-d-opportunite-du-profil-artiste/proposal.md) (archivé, ART-07 modifiée) | livrée |
| `exploitation-plateforme` | `EXP` | [fiche](exploitation-plateforme.md) | [spec](/openspec/specs/exploitation-plateforme/spec.md) | `2026-11-24-fiabiliser-sauvegarde-et-roles-base` (archivé, EXP-01 à EXP-06) ; `2026-11-30-completer-configuration-conteneurs` (archivé, EXP-07 à EXP-12) ; `2026-11-25-instrumenter-observabilite` (archivé, EXP-13 à EXP-15) ; `2026-11-30-durcir-conteneurs-de-service` (archivé, EXP-16) ; `2026-11-27-retenir-importer-et-paginer` (archivé, EXP-17) ; `2026-12-02-completer-conservation-donnees` (archivé, EXP-26, EXP-17 modifiée) ; `2026-12-09-durcir-sante-et-sauvegardes` (archivé, EXP-19, EXP-20, EXP-15 modifiée) ; `2026-12-02-encadrer-montee-majeure-postgres` (archivé, EXP-27) ; `2026-12-02-fiabiliser-amorcage-osv` (archivé, EXP-18) ; `2026-12-01-isoler-erreurs-taches-planifiees` (archivé, EXP-24, EXP-25) ; `2026-12-09-fiabiliser-purges-conservation` (archivé, EXP-17 modifiée) ; `2026-12-09-unifier-frontieres-erreur` (archivé, EXP-28) ; `2026-12-09-durcir-ia-invitations-et-liens-desktop` (archivé, EXP-29) ; `2026-12-23-borner-duree-lecture-reponses` (archivé, EXP-30) ; `2026-12-27-statuer-exigences-livrees-de-l-exploitation` (archivé, EXP-03, EXP-04, EXP-08, EXP-14, EXP-15, EXP-17, EXP-19, EXP-26 et EXP-27 modifiées) | livrée pour EXP-01 à EXP-06, EXP-13 à EXP-15, EXP-17, EXP-18, EXP-24 à EXP-28, EXP-30 ; EXP-07 à EXP-12 et EXP-16 implémentées, non vérifiées sur le NAS (recette R-8) ; EXP-18 mesurée sur un poste, non sur le NAS ; EXP-15 modifiée, EXP-19, EXP-20 et EXP-29 livrées, leurs recettes sur le NAS (R-6b, R-8) portées par `recetter-deploiement-nas-et-postes` |
| `catalogue-sujets` | `SUJ` | [fiche](catalogue-sujets.md) | [spec](/openspec/specs/catalogue-sujets/spec.md) | [`2026-12-11-suivre-des-sujets`](/openspec/changes/archive/2026-12-11-suivre-des-sujets/proposal.md) (archivé, SUJ-01 à SUJ-12) ; `2026-12-12-refondre-navigation-et-pages` (archivé, SUJ-02, SUJ-05 et SUJ-07 modifiées, SUJ-13) ; [`2026-12-18-filtrer-recherche-entites-en-base`](/openspec/changes/archive/2026-12-18-filtrer-recherche-entites-en-base/proposal.md) (archivé, SUJ-14) ; [`aligner-motifs-et-refus-du-catalogue-de-sujets`](/openspec/changes/archive/2026-12-27-aligner-motifs-et-refus-du-catalogue-de-sujets/proposal.md) (archivé, SUJ-01 à SUJ-06, SUJ-10 et SUJ-14 modifiées, SUJ-15, SUJ-16) | livrée |
| `entites-suivies` | `ENT` | [fiche](entites-suivies.md) | [spec](/openspec/specs/entites-suivies/spec.md) | `2026-12-10-suivre-des-entites-cinema` (archivé, ENT-01 à ENT-11) ; `2026-12-10-suivre-des-entites-musique` (archivé, ENT-12 à ENT-18) ; `2026-12-12-refondre-navigation-et-pages` (archivé, ENT-10 et ENT-18 modifiées) ; [`2026-12-18-mutualiser-clients-sources-externes`](/openspec/changes/archive/2026-12-18-mutualiser-clients-sources-externes/proposal.md) (archivé, ENT-19, ENT-20) ; [`2026-12-18-filtrer-recherche-entites-en-base`](/openspec/changes/archive/2026-12-18-filtrer-recherche-entites-en-base/proposal.md) (archivé, ENT-21, ENT-22) ; [`lever-contradictions-des-entites-suivies`](/openspec/changes/archive/2026-12-27-lever-contradictions-des-entites-suivies/proposal.md) (archivé, ENT-01, ENT-02, ENT-03, ENT-08, ENT-11, ENT-12, ENT-14, ENT-15, ENT-17 et ENT-22 modifiées, ENT-23 à ENT-26) | livrée |
| `profil-emploi` | `EMP` | [fiche](profil-emploi.md) | — | `barometres-emploi` (en cours, EMP-01 à EMP-09) | livrée partiellement |
| `a-propos-aide` | `APR` | [fiche](a-propos-aide.md) | [spec](/openspec/specs/a-propos-aide/spec.md) | `2026-12-07-revoir-navigation-et-veille` (archivé, APR-01, APR-02) ; [`2026-12-08-regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/proposal.md) (archivé, APR-02) ; `2026-12-12-refondre-navigation-et-pages` (archivé, APR-01, APR-02 modifiées) | livrée |

## Inventaire des diagrammes métier

| ID | Type | Question | Fiche |
|---|---|---|---|
| DF-COL-1 | UML séquence | comment un avis devient-il un signal enrichi, et que se passe-t-il en erreur ? | [collecte-avis-securite](collecte-avis-securite.md#df-col-1--synchronisation-dune-source-de-vulnérabilités) |
| DF-COL-2 | organigramme | quelle décision pour chaque avis reçu ? | [collecte-avis-securite](collecte-avis-securite.md#df-col-2--traitement-dun-avis-reçu) |
| DF-COL-3 | UML états | comment une source passe-t-elle en `DEGRADED` et en sort-elle ? | [collecte-avis-securite](collecte-avis-securite.md#df-col-3--état-de-synchronisation-dune-source) |
| DF-COL-4 | UML états | quand un signal quitte-t-il la file d'enrichissement, et quand y revient-il ? | [collecte-avis-securite](collecte-avis-securite.md#df-col-4--cycle-de-vie-dun-signal-dans-la-file-denrichissement) |
| DF-COL-5 | UML états | par quels états passe un traitement de synchronisation (`sync_run`), et quelles écritures lui sont refusées ? | [collecte-avis-securite](collecte-avis-securite.md#df-col-5--cycle-de-vie-dun-traitement-de-synchronisation) |
| DF-COL-6 | UML séquence | que se passe-t-il, de l'écran à la base, quand l'administrateur plateforme relance la synchronisation d'une source, et quand la relance est-elle refusée ? | [collecte-avis-securite](collecte-avis-securite.md#df-col-6--relance-dune-synchronisation-depuis--sources-officielles-) |
| DF-INV-1 | UML séquence | comment une SBOM remplace-t-elle l'inventaire ? | [inventaire-sbom](inventaire-sbom.md#df-inv-1--import-dune-sbom) |
| DF-INV-2 | organigramme | d'où provient l'inventaire et quelle confiance en découle ? | [inventaire-sbom](inventaire-sbom.md#df-inv-2--origine-de-linventaire-dun-projet) |
| DF-INV-3 | UML séquence | comment choisir un projet et parcourir ses composants inventoriés sans voir un autre espace ? | [inventaire-sbom](inventaire-sbom.md#df-inv-3--consultation-de-linventaire-dun-projet-choisi) |
| DF-INV-4 | UML classes | comment un projet regroupe-t-il ses dépôts, et comment son inventaire se déduit-il des leurs ? | [inventaire-sbom](inventaire-sbom.md#df-inv-4--projet-à-plusieurs-dépôts) |
| DF-INV-5 | UML séquence | dans quel ordre le propriétaire d'un dépôt est-il contrôlé à la saisie puis à la lecture, et que devient l'inventaire en cas de refus ? | [inventaire-sbom](inventaire-sbom.md#df-inv-5--rattachement-et-lecture-dun-dépôt-selon-les-propriétaires-admis) |
| DF-INV-6 | UML états | par quels états passe l'inventaire d'un dépôt rattaché, et quelles issues d'import le laissent inchangé ? | [inventaire-sbom](inventaire-sbom.md#df-inv-6--cycle-de-vie-de-linventaire-dun-dépôt) |
| DF-INV-7 | UML séquence | que traverse l'import manuel de manifestes, et où est-il refusé quand l'inventaire provient d'une SBOM ? | [inventaire-sbom](inventaire-sbom.md#df-inv-7--import-manuel-de-manifestes) |
| DF-COR-1 | UML classes | quels concepts la corrélation relie-t-elle ? | [correlation-impact](correlation-impact.md#df-cor-1--modèle-conceptuel-de-la-corrélation) |
| DF-COR-2 | UML séquence | comment un signal produit-il des impacts, avec ou sans IA ? | [correlation-impact](correlation-impact.md#df-cor-2--corrélation-dun-signal-avec-et-sans-ia) |
| DF-COR-3 | organigramme | quel niveau porte un impact ? | [correlation-impact](correlation-impact.md#df-cor-3--détermination-du-niveau-dun-impact) |
| DF-COR-4 | UML états | quels états de traitement un impact traverse-t-il, et qui fait chaque transition ? | [correlation-impact](correlation-impact.md#df-cor-4--état-de-traitement-dun-impact) |
| DF-COR-5 | UML séquence | que traverse une demande de changement d'état d'un impact, et où chaque refus est-il prononcé ? | [correlation-impact](correlation-impact.md#df-cor-5--transition-détat-demandée-par-un-utilisateur) |
| DF-COR-6 | UML états | quels états un signal traverse-t-il dans la file de corrélation, échecs et abandon compris ? | [correlation-impact](correlation-impact.md#df-cor-6--signal-dans-la-file-de-corrélation) |
| DF-ABO-1 | UML classes | comment les abonnements se rattachent-ils sans toucher aux droits ? | [abonnements-veille](abonnements-veille.md#df-abo-1--abonnements-équipes-et-autorisations) |
| DF-ABO-2 | UML séquence | dans quel ordre droits et abonnements s'appliquent-ils ? | [abonnements-veille](abonnements-veille.md#df-abo-2--restitution-de-la-veille-dun-utilisateur) |
| DF-ABO-3 | UML états | quels états un abonnement connaît-il, et qu'est-ce qui distingue suspension et suppression ? | [abonnements-veille](abonnements-veille.md#df-abo-3--état-dun-abonnement) |
| DF-ABO-4 | UML séquence | dans quel ordre l'autorisation, le choix du profil et la validation s'appliquent-ils à une demande de création, et quel refus chacun produit-il ? | [abonnements-veille](abonnements-veille.md#df-abo-4--création-dun-abonnement-et-ses-refus) |
| DF-PERF-1 | organigramme | comment une campagne de mesure aboutit-elle à un verdict et à un rapport, sans quitter le poste ? | [performance-api-mcp](performance-api-mcp.md#df-perf-1--une-campagne-de-mesure) |
| DF-PERF-2 | UML séquence | que traverse la demande d'une page d'une liste paginée, et où chaque refus est-il prononcé ? | [performance-api-mcp](performance-api-mcp.md#df-perf-2--une-page-de-dettes-de-version-de-lapi-à-la-base) |
| DF-PERF-3 | UML classes | quels types portent la pagination commune, et quels invariants garantissent le format `{items, page, size, total}` ? | [performance-api-mcp](performance-api-mcp.md#df-perf-3--demande-de-page-et-page-rendue) |
| DF-AFF-1 | organigramme | quelle mise en page s'affiche à l'ouverture ? | [affichage-personnalise](affichage-personnalise.md#df-aff-1--mise-en-page-appliquée-à-louverture) |
| DF-AFF-2 | UML séquence | que traverse le choix d'une mise en page, de l'écran à la base, et qu'est-ce qui le refuse ? | [affichage-personnalise](affichage-personnalise.md#df-aff-2--choix-dune-mise-en-page) |
| DF-AFF-3 | UML classes | que reçoit chaque mise en page, et qu'est-ce qui garantit les mêmes éléments et les mêmes mentions dans les quatre ? | [affichage-personnalise](affichage-personnalise.md#df-aff-3--modèle-commun-des-mises-en-page) |
| DF-PRF-1 | UML classes | de quoi un profil de veille est-il composé ? | [profils-veille](profils-veille.md#df-prf-1--ce-que-décrit-un-profil) |
| DF-PRF-2 | organigramme | comment se compose la veille d'un utilisateur à plusieurs profils ? | [profils-veille](profils-veille.md#df-prf-2--veille-dun-utilisateur-à-plusieurs-profils) |
| DF-PRF-3 | UML séquence | comment produire une page et un total exacts de « Ma veille » sans lire tous les impacts ? | [profils-veille](profils-veille.md#df-prf-3--composition-dune-page-de--ma-veille-) |
| DF-PRF-4 | UML séquence | que traverse le choix des profils actifs, de la page « Profils » à la base, et qu'est-ce qui le refuse ? | [profils-veille](profils-veille.md#df-prf-4--choix-des-profils-actifs) |
| DF-PRF-5 | UML états | par quels états un profil du catalogue passe-t-il pour un compte, et quelles transitions sont refusées ? | [profils-veille](profils-veille.md#df-prf-5--état-dun-profil-pour-un-compte) |
| DF-SUJ-1 | organigramme | comment l'état d'une vignette de sujet est-il décidé, et que fait chaque action ? | [catalogue-sujets](catalogue-sujets.md#df-suj-1--état-dun-sujet-pour-lappelant-et-effet-du-bouton) |
| DF-SUJ-2 | organigramme | que devient un abonnement au filtre `SUJET` à chaque restitution ? | [catalogue-sujets](catalogue-sujets.md#df-suj-2--du-filtre-sujet-aux-éléments-de--ma-veille-) |
| DF-SUJ-3 | UML séquence | que traverse le clic sur « Suivre », et à quelle étape chaque refus est-il rendu ? | [catalogue-sujets](catalogue-sujets.md#df-suj-3--suivre-un-sujet-de-la-vignette-à-la-base) |
| DF-SUJ-4 | UML classes | de quoi une fiche de sujet est-elle faite, et quelles règles le démarrage refuse-t-il de voir enfreintes ? | [catalogue-sujets](catalogue-sujets.md#df-suj-4--composition-dune-fiche-de-sujet) |
| DF-SUJ-5 | UML séquence | que répond le serveur à une fin de suivi, selon que le sujet est publié, retiré ou inconnu ? | [catalogue-sujets](catalogue-sujets.md#df-suj-5--fin-de-suivi-dun-sujet-publié-retiré-ou-inconnu) |
| DF-ENT-1 | séquence | que se passe-t-il quand une personne cherche puis suit une entité, avec ou sans options ? | [entites-suivies](entites-suivies.md#df-ent-1--suivre-une-entité-avec-ses-options) |
| DF-ENT-2 | états | comment évolue un événement de sortie (annoncé, reporté, passé, retiré) ? | [entites-suivies](entites-suivies.md#df-ent-2--état-dun-événement-de-sortie) |
| DF-ENT-3 | organigramme | dans quels cas un article d'un média est-il rattaché à une entité suivie ? | [entites-suivies](entites-suivies.md#df-ent-3--un-article-est-il-rattaché-à-une-entité-suivie-) |
| DF-ENT-4 | UML classes | de quoi sont faits l'identifiant d'une entité et les options d'un suivi, et quelles combinaisons sont refusées ? | [entites-suivies](entites-suivies.md#df-ent-4--identifiant-dune-entité-et-options-de-son-suivi) |
| DF-ENT-5 | UML séquence | d'où viennent les résultats d'une recherche, et quand est-elle refusée ou dégradée ? | [entites-suivies](entites-suivies.md#df-ent-5--recherche-dentités) |
| DF-ENT-6 | UML séquence | comment un passage planifié lit-il les artistes et les labels suivis, et qu'est-ce qui l'arrête ? | [entites-suivies](entites-suivies.md#df-ent-6--passage-de-collecte-des-parutions-musicbrainz) |
| DF-ACC-1 | organigramme | que se passe-t-il lors de la première connexion d'une personne ? | [comptes-acces](comptes-acces.md#df-acc-1--première-visite-dun-utilisateur) |
| DF-ACC-2 | organigramme | que voit une personne qui ouvre une vue de l'IHM, selon sa session et la réponse de l'API ? | [comptes-acces](comptes-acces.md#df-acc-2--ouverture-dune-vue-de-lihm) |
| DF-ACC-3 | diagramme d'états | quand l'écoute de bouclage du client desktop se ferme-t-elle ? | [comptes-acces](comptes-acces.md#df-acc-3--écoute-de-bouclage-du-client-desktop) |
| DF-ACC-4 | UML séquence | quels contrôles une invitation passe-t-elle avant d'être enregistrée, et quel refus chacun produit-il ? | [comptes-acces](comptes-acces.md#df-acc-4--émission-dune-invitation) |
| DF-ACC-5 | UML séquence | comment une personne invitée obtient-elle son compte puis son appartenance, et qu'est-ce qui l'en empêche ? | [comptes-acces](comptes-acces.md#df-acc-5--acceptation-dune-invitation-première-connexion-comprise) |
| DF-ACC-6 | UML états | quels états une invitation connaît-elle, et que devient une demande faite sur une invitation close ou expirée ? | [comptes-acces](comptes-acces.md#df-acc-6--état-dune-invitation) |
| DF-ACC-7 | UML états | par quels états la session de l'IHM passe-t-elle, de la connexion à l'expiration ou à la déconnexion ? | [comptes-acces](comptes-acces.md#df-acc-7--état-de-la-session-dans-lihm) |
| DF-ALR-1 | organigramme | un élément part-il en alerte immédiate ou dans le résumé ? | [alertes-digests](alertes-digests.md#df-alr-1--alerte-immédiate-ou-résumé) |
| DF-ALR-2 | UML états | quels états un message (alerte, résumé, rappel ou annonce) traverse-t-il entre son enregistrement et sa diffusion, échecs et annulation compris ? | [alertes-digests](alertes-digests.md#df-alr-2--état-denvoi-dun-message) |
| DF-ALR-3 | UML séquence | comment un résumé est-il composé à l'heure dite, et quand n'en part-il aucun ? | [alertes-digests](alertes-digests.md#df-alr-3--composition-dun-résumé-périodique) |
| DF-ALR-4 | UML classes | quels objets le module enregistre-t-il, et quelles règles d'unicité les tiennent ? | [alertes-digests](alertes-digests.md#df-alr-4--messages-et-éléments-de-résumé) |
| DF-ALR-5 | UML séquence | que répond le serveur à une confirmation de remise, et quand la refuse-t-il ? | [alertes-digests](alertes-digests.md#df-alr-5--confirmation-de-remise-par-le-poste) |
| DF-NOT-1 | organigramme | quand une alerte s'affiche-t-elle en notification système ? | [notifications-poste](notifications-poste.md#df-not-1--affichage-dune-alerte-sur-le-poste) |
| DF-NOT-2 | organigramme | que fait le client quand une version plus récente est publiée ? | [notifications-poste](notifications-poste.md#df-not-2--nouvelle-version-disponible) |
| DF-NOT-3 | UML états | par quels états passe la lecture des alertes du poste, et quand une reprise après coupure est-elle annoncée ? | [notifications-poste](notifications-poste.md#df-not-3--états-de-la-connexion-du-poste-au-serveur) |
| DF-NOT-4 | UML séquence | que devient une adresse que la page demande d'ouvrir, et comment un refus est-il signalé ? | [notifications-poste](notifications-poste.md#df-not-4--ouverture-dune-adresse-hors-de-lihm) |
| DF-MCP-1 | organigramme | comment une question du développeur devient-elle une réponse sourcée ? | [serveur-mcp](serveur-mcp.md#df-mcp-1--une-question-posée-à-lassistant) |
| DF-MCP-2 | UML séquence | par quels contrôles passe un appel d'outil, et que reçoit l'assistant à chaque refus ? | [serveur-mcp](serveur-mcp.md#df-mcp-2--appel-dun-outil-du-jeton-au-journal) |
| DF-IAG-1 | organigramme | dans quels cas un élément reçoit-il un résumé produit par l'IA ? | [passerelle-ia](passerelle-ia.md#df-iag-1--un-résumé-est-il-produit-) |
| DF-IAG-2 | organigramme | que voit l'utilisateur d'un élément de veille avec « faits et résumé », et quand le résumé est-il produit ? | [passerelle-ia](passerelle-ia.md#df-iag-2--un-résumé-délément-de-veille-paraît-il-sur-la-page-) |
| DF-IAG-3 | UML séquence | dans quel ordre la passerelle contrôle, appelle et trace une demande, et que rend-elle à chaque refus ? | [passerelle-ia](passerelle-ia.md#df-iag-3--que-fait-la-passerelle-dune-demande-étape-par-étape-) |
| DF-IAG-4 | UML états | que devient la demande de résumé d'un élément de veille, de la première lecture de la page à la purge, échecs compris ? | [passerelle-ia](passerelle-ia.md#df-iag-4--par-quels-états-passe-la-clé-dun-résumé-de-veille-) |
| DF-IAG-5 | organigramme | quel compteur refuse une réservation d'appel, et sous quelle issue ? | [passerelle-ia](passerelle-ia.md#df-iag-5--quel-compteur-refuse-une-réservation-et-sous-quelle-issue-) |
| DF-IAG-6 | organigramme | quel fournisseur sert une demande, et le quota réservé est-il rendu ou compté ? | [passerelle-ia](passerelle-ia.md#df-iag-6--quel-fournisseur-sert-une-demande-et-que-devient-son-quota-) |
| DF-IAG-7 | UML séquence | qu'échangent ARGOS et HEIMDALL pour un résumé, et sous quelle forme chaque réponse revient-elle à la passerelle ? | [passerelle-ia](passerelle-ia.md#df-iag-7--comment-un-résumé-passe-t-il-par-heimdall-) |
| DF-IAG-8 | UML séquence | combien de temps ARGOS attend-il une réponse commencée, et quelle issue rend-il ? | [passerelle-ia](passerelle-ia.md#df-iag-8--que-se-passe-t-il-quand-un-fournisseur-répond-ses-en-têtes-puis-se-fige-) |
| DF-IAG-9 | organigramme (activité) | quelle configuration de HEIMDALL fait refuser le démarrage, et vers quels hôtes le jeton peut-il partir en clair ? | [passerelle-ia](passerelle-ia.md#df-iag-9--à-quelles-conditions-le-serveur-démarre-t-il-avec-heimdall-actif-) |
| DF-REG-1 | organigramme | quelles étapes un texte suit-il avant d'être diffusé ? | [veille-reglementaire](veille-reglementaire.md#df-reg-1--parcours-dun-texte-officiel) |
| DF-REG-2 | séquence | dans quel ordre les contrôles et l'appel à la forge s'enchaînent-ils pour une demande d'évolution ? | [veille-reglementaire](veille-reglementaire.md#df-reg-2--association-dune-demande-dévolution) |
| DF-REG-3 | UML états | quels états une fiche traverse-t-elle, de sa préparation à la livraison, et quelles demandes sont refusées ? | [veille-reglementaire](veille-reglementaire.md#df-reg-3--décision-et-suivi-dune-fiche) |
| DF-REG-4 | UML états | que devient un jour de publication dont la collecte échoue ? | [veille-reglementaire](veille-reglementaire.md#df-reg-4--état-dun-jour-de-collecte) |
| DF-REG-5 | UML classes | quels objets relient un texte officiel, sa fiche et les domaines d'un espace, et quels invariants les tiennent ? | [veille-reglementaire](veille-reglementaire.md#df-reg-5--modèle-de-domaine-de-la-veille-réglementaire) |
| DF-REG-6 | flowchart (composants) | quels composants portent le signalement des fiches restantes, de la base à l'écran ? | [veille-reglementaire](veille-reglementaire.md#df-reg-6--composants-du-signalement-des-fiches-restantes) |
| DF-REG-7 | séquence | comment la liste des fiches signale-t-elle qu'il en reste, et quand refuse-t-elle ? | [veille-reglementaire](veille-reglementaire.md#df-reg-7--liste-des-fiches-et-signalement-des-fiches-restantes) |
| DF-RAD-1 | organigramme | que signifie chaque statut d'une technologie ? | [radar-standards](radar-standards.md#df-rad-1--statuts-du-référentiel) |
| DF-RAD-2 | UML séquence | que traverse la modification d'un standard, où chaque refus est-il prononcé, et quand l'annonce part-elle ? | [radar-standards](radar-standards.md#df-rad-2--modification-du-référentiel-et-annonce) |
| DF-RAD-3 | UML états | quels états une suggestion traverse-t-elle, et qui peut la faire changer d'état ? | [radar-standards](radar-standards.md#df-rad-3--suggestion-de-lia) |
| DF-RAD-4 | UML classes | quels objets le radar relie-t-il, et quels invariants portent-ils ? | [radar-standards](radar-standards.md#df-rad-4--modèle-du-référentiel-et-du-radar) |
| DF-RAD-5 | UML séquence | que traverse le réglage des jours de rappel, et où chaque refus est-il prononcé ? | [radar-standards](radar-standards.md#df-rad-5--réglage-des-jours-de-rappel) |
| DF-WEB-1 | organigramme | quand une adresse proposée est-elle acceptée ? | [veille-rss-web](veille-rss-web.md#df-web-1--acceptation-dune-adresse) |
| DF-WEB-2 | séquence | dans quel ordre une collecte à la demande prend-elle la borne du compte, la source, la place de contenu, la place d'analyse et l'enregistrement ? | [veille-rss-web](veille-rss-web.md#df-web-2--ordre-dune-collecte-à-la-demande) |
| DF-WEB-3 | UML états | quand une source passe-t-elle `EN_ERREUR`, comment en sort-elle, et quelles issues d'une collecte ne changent pas son état ? | [veille-rss-web](veille-rss-web.md#df-web-3--état-dune-source-web) |
| DF-WEB-4 | UML classes | comment une actualité se rattache-t-elle à ses sources et à son périmètre, et qu'est-ce qui empêche un doublon ? | [veille-rss-web](veille-rss-web.md#df-web-4--sources-actualités-citations-et-rapprochements) |
| DF-RCH-1 | organigramme | dans quel ordre droits, mots et filtres s'appliquent-ils ? | [recherche-veille](recherche-veille.md#df-rch-1--une-recherche-filtrée) |
| DF-RCH-2 | UML séquence | quels contrôles une recherche traverse-t-elle avant d'atteindre la base, et dans quel ordre tombent ses refus ? | [recherche-veille](recherche-veille.md#df-rch-2--une-recherche-de-lécran-à-la-base) |
| DF-RCH-3 | UML classes | que conserve une vue enregistrée, et que produit son rappel ? | [recherche-veille](recherche-veille.md#df-rch-3--vue-enregistrée-critères-et-résultats) |
| DF-PIN-1 | organigramme | quand un pourcentage d'avancement s'affiche-t-il ? | [activite-projets](activite-projets.md#df-pin-1--affichage-dun-avancement) |
| DF-PIN-2 | UML séquence | dans quel ordre une collecte immédiate contrôle-t-elle l'appelant, le débit, le dépôt et son propriétaire, et que reste-t-il enregistré à chaque issue ? | [activite-projets](activite-projets.md#df-pin-2--collecte-immédiate-de-lactivité-dun-projet) |
| DF-PIN-3 | UML états | quels états la collecte d'un projet traverse-t-elle, et quelles issues ne le changent pas ? | [activite-projets](activite-projets.md#df-pin-3--état-de-la-collecte-dun-projet) |
| DF-PIN-4 | UML classes | de quoi une activité restituée est-elle composée, et où un pourcentage peut-il apparaître ? | [activite-projets](activite-projets.md#df-pin-4--ce-que-restitue-lactivité-dun-projet) |
| DF-ART-1 | organigramme | à quelles conditions un appel est-il présenté comme une opportunité ? | [profil-artiste](profil-artiste.md#df-art-1--un-appel-est-il-proposé-à-lartiste-) |
| DF-ART-2 | UML séquence | par quelles étapes la page « Profils » obtient-elle les opportunités d'un compte, et quand la liste reste-t-elle vide ? | [profil-artiste](profil-artiste.md#df-art-2--lecture-des-opportunités-par-lartiste) |
| DF-ART-3 | UML états | quand une source du profil devient-elle collectable, et que devient son état après une collecte ? | [profil-artiste](profil-artiste.md#df-art-3--état-dune-source-du-profil) |
| DF-ART-4 | UML classes | quelles données le profil artiste relie-t-il, et lesquelles appartiennent à un compte ? | [profil-artiste](profil-artiste.md#df-art-4--sources-opportunités-et-suivis) |
| DF-EMP-1 | organigramme | par quelles étapes un couple métier-territoire devient-il un élément lu par un seul compte ? | [profil-emploi](profil-emploi.md#df-emp-1--du-suivi-à-lélément-de-la-page-actualités) |
| DF-EXP-1 | organigramme | quand une sauvegarde est-elle conservée, et que devient la rotation en cas d'échec ? | [exploitation-plateforme](exploitation-plateforme.md#df-exp-1--une-sauvegarde) |
| DF-EXP-2 | organigramme | dans quel ordre restaurer pour qu'un utilisateur retrouve son compte et ses espaces ? | [exploitation-plateforme](exploitation-plateforme.md#df-exp-2--une-restauration) |
| DF-EXP-3 | organigramme | quels contrôles composent la disponibilité publique et le détail d'exploitation, et lesquels peuvent rendre le serveur indisponible ? | [exploitation-plateforme](exploitation-plateforme.md#df-exp-3--composition-du-contrôle-de-disponibilité) |
| DF-EXP-4 | UML séquence | quels échanges une sauvegarde puis sa restauration font-elles entre les scripts, les conteneurs et le dossier des sauvegardes, et où chaque refus s'arrête-t-il ? | [exploitation-plateforme](exploitation-plateforme.md#df-exp-4--sauvegarde-puis-restauration-dun-script-à-lautre) |
| DF-EXP-5 | UML états | quels états le contrôle `tache-<identité>` publie-t-il pour une tâche planifiée active, et qu'est-ce qui la fait passer de l'un à l'autre ? | [exploitation-plateforme](exploitation-plateforme.md#df-exp-5--état-dune-tâche-planifiée-dans-le-détail-dexploitation) |
| DF-EXP-6 | UML classes | comment la purge quotidienne connaît-elle les règles de chaque module sans connaître leurs tables, et quels invariants les lient ? | [exploitation-plateforme](exploitation-plateforme.md#df-exp-6--règles-de-conservation-et-tâche-de-purge) |
| DF-EXP-7 | UML séquence | que traverse une exécution planifiée de la purge, et comment l'échec d'une règle laisse-t-il les autres s'exécuter tout en restant visible ? | [exploitation-plateforme](exploitation-plateforme.md#df-exp-7--exécution-de-la-purge-erreur-dune-règle-isolée) |
| DF-EXP-8 | organigramme | quand le contrôle de configuration refuse-t-il le modèle `.env.example` ou `compose.yaml` ? | [exploitation-plateforme](exploitation-plateforme.md#df-exp-8--contrôle-de-la-configuration-de-déploiement) |

Les diagrammes d'architecture sont inventoriés dans [`/docs/architecture/diagrams/README.md`](../architecture/diagrams/README.md) ; les diagrammes de conception d'un changement (DC-*) restent dans son `design.md`.

## Bilan de couverture

État au 2026-12-11.

### Inventaire OpenSpec

| Élément | Nombre | Détail |
|---|---:|---|
| Specs de référence | 22 | `a-propos-aide`, `abonnements-veille`, `activite-projets`, `affichage-personnalise`, `alertes-digests`, `catalogue-sujets`, `collecte-avis-securite`, `comptes-acces`, `correlation-impact`, `entites-suivies`, `exploitation-plateforme`, `inventaire-sbom`, `notifications-poste`, `passerelle-ia`, `performance-api-mcp`, `profil-artiste`, `profils-veille`, `radar-standards`, `recherche-veille`, `serveur-mcp`, `veille-reglementaire`, `veille-rss-web` |
| Exigences des specs de référence | 352 | somme de la colonne `requirements` d'`openspec list --specs` (nombre d'en-têtes `### Requirement:` de chaque spec) |
| Changements actifs | 3 | `barometres-emploi` (capacités `abonnements-veille`, `profil-emploi`), `durcir-permissions-desktop` (capacité `notifications-poste`), `recetter-deploiement-nas-et-postes` (aucune capacité : recettes R-6, R-6b, R-7 et R-8 sur le NAS et depuis un second poste) |
| Changements archivés | 122 | `2026-11-16-collecter-veille-rss-web`, `2026-11-16-construire-radar-et-standards`, `2026-11-16-diffuser-alertes-et-digests`, `2026-11-17-ajouter-profil-artiste`, `2026-11-17-encadrer-appels-ia`, `2026-11-17-gerer-comptes-et-acces`, `2026-11-17-mesurer-activite-projets`, `2026-11-17-suivre-veille-reglementaire`, `2026-11-18-connecter-ihm-oidc`, `2026-11-18-rechercher-et-filtrer`, `2026-11-19-personnaliser-profils-et-affichage`, `2026-11-20-automatiser-chaine-veille`, `2026-11-20-exposer-serveur-mcp`, `2026-11-20-formaliser-chaine-securite-poc`, `2026-11-20-notifier-sur-le-poste`, `2026-11-20-optimiser-ma-veille`, `2026-11-24-fiabiliser-sauvegarde-et-roles-base`, `2026-11-24-mettre-en-place-integration-continue`, `2026-11-24-verifier-types-et-frontieres-modules`, `2026-11-25-durcir-autorisations-et-debits`, `2026-11-25-epingler-adresse-veille-web`, `2026-11-25-injecter-horloge-et-executeurs`, `2026-11-25-instrumenter-observabilite`, `2026-11-25-isoler-erreurs-aux-frontieres`, `2026-11-25-rendre-portail-deployable`, `2026-11-26-alimenter-inventaire-et-completer-ihm`, `2026-11-26-ecrire-decisions-architecture-socle`, `2026-11-26-extraire-noyau-commun`, `2026-11-26-rendre-ingestion-asynchrone`, `2026-11-26-typer-echanges-entre-modules`, `2026-11-27-accelerer-requetes-chaudes`, `2026-11-27-retenir-importer-et-paginer`, `2026-11-30-completer-configuration-conteneurs`, `2026-11-30-durcir-conteneurs-de-service`, `2026-11-30-fiabiliser-outillage-poste-et-ci`, `2026-12-01-appliquer-arbitrages-sprints-2-3`, `2026-12-01-consolider-decisions-et-modules`, `2026-12-01-isoler-erreurs-taches-planifiees`, `2026-12-01-paginer-listes-restantes`, `2026-12-02-actualiser-arc42-et-points-entree`, `2026-12-02-aligner-documentation-postgres-registre-outillage`, `2026-12-02-borner-memoire-lecture-inventaire`, `2026-12-02-completer-conservation-donnees`, `2026-12-02-consigner-api-administration-artiste`, `2026-12-02-corriger-references-documentaires`, `2026-12-02-debloquer-file-enrichissement`, `2026-12-02-encadrer-montee-majeure-postgres`, `2026-12-02-fiabiliser-amorcage-osv`, `2026-12-02-isoler-lectures-sql-etrangeres`, `2026-12-02-prouver-isolation-entre-espaces`, `2026-12-02-traduire-erreurs-jdbc-domaine`, `2026-12-02-typer-contrat-ihm-openapi`, `2026-12-06-fiabiliser-ma-veille`, `2026-12-07-borner-imports-inventaire`, `2026-12-07-partager-analyse-veille-web`, `2026-12-07-restreindre-rattachement-depots`, `2026-12-07-revoir-navigation-et-veille`, `2026-12-08-borner-listes-mcp-et-invitations`, `2026-12-08-regrouper-navigation-et-actualites`, `2026-12-09-appliquer-reliquats-documentation`, `2026-12-09-completer-pagination-et-e2e-ihm`, `2026-12-09-executer-tests-hooks-en-ci`, `2026-12-09-fiabiliser-empaquetage-desktop`, `2026-12-09-fiabiliser-purges-conservation`, `2026-12-09-garantir-correlation-signaux`, `2026-12-09-mentionner-ia-dans-mcp`, `2026-12-09-prouver-sauvegarde-restauration`, `2026-12-09-ranger-regles-dans-modules-metier`, `2026-12-09-solder-changements-actifs`, `2026-12-09-unifier-frontieres-erreur`, `2026-12-09-exiger-https-portail-distant`, `2026-12-09-durcir-sante-et-sauvegardes`, `2026-12-09-durcir-ia-invitations-et-liens-desktop`, `2026-12-10-securiser-publication-desktop`, `2026-12-10-suivre-des-entites-musique`, `2026-12-10-suivre-des-entites-cinema`, `2026-12-11-suivre-des-sujets`, `2026-12-11-enrichir-ma-veille`, `2026-12-12-afficher-un-profil-a-la-fois`, `2026-12-12-proposer-un-theme-sombre`, `2026-12-12-ranger-les-sources-automatiquement`, `2026-12-12-refondre-navigation-et-pages`, `2026-12-13-completer-le-parametrage`, `2026-12-13-fiabiliser-resumes-ia`, `2026-12-13-motiver-les-rejets-ia`, `2026-12-18-mutualiser-clients-sources-externes`, `2026-12-18-filtrer-recherche-entites-en-base`, `2026-12-18-borner-contenus-web-en-attente`, `2026-12-18-reserver-place-collecte-planifiee`, `2026-12-18-mettre-en-cache-les-fichiers-de-l-ihm`, `2026-12-22-consolider-registre-adr`, `2026-12-22-limiter-alertes-aux-profils-actifs`, `2026-12-22-retirer-inscription-ouverte`, `2026-12-23-borner-duree-lecture-reponses`, `2026-12-23-decouper-fichiers-et-attente-e2e`, `2026-12-23-corriger-dependance-livree-desktop`, `2026-12-23-aligner-documentation-audit-2026-12-14`, `2026-12-23-completer-documentation-audit-2026-12-22`, `2026-12-27-charger-vues-ihm-a-la-demande`, `2026-12-27-aligner-libelle-et-refus-des-abonnements`, `2026-12-27-borner-la-reprise-de-l-enrichissement`, `2026-12-27-nommer-profils-la-page-des-profils`, `2026-12-27-corriger-resume-d-opportunite-du-profil-artiste`, `2026-12-27-limiter-motifs-des-actualites-a-l-existant`, `2026-12-27-ecrire-exceptions-au-format-pagine`, `2026-12-27-ecrire-ordre-des-resultats-de-recherche`, `2026-12-27-preciser-obsolescence-et-transitions-des-impacts`, `2026-12-27-preciser-obsolescence-et-refus-de-l-inventaire`, `2026-12-27-clarifier-rappels-et-bornes-du-radar`, `2026-12-27-borner-envoi-et-liens-des-alertes`, `2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire`, `2026-12-27-inscrire-limites-et-refus-de-la-veille-web`, `2026-12-27-lever-contradictions-des-entites-suivies`, `2026-12-27-aligner-motifs-et-refus-du-catalogue-de-sujets`, `2026-12-27-preciser-refus-et-roles-des-comptes`, `2026-12-27-inscrire-cadence-et-refus-de-l-activite-des-projets`, `2026-12-27-inscrire-quotas-et-refus-de-la-passerelle-ia`, `2026-12-27-fournisseur-heimdall`, `2026-12-27-heimdall-reseau-interne`, `2026-12-27-preciser-lien-des-rappels-et-priorite-de-la-sbom`, `2026-12-27-corriger-doublon-modele-configuration`, `2026-12-27-statuer-exigences-livrees-de-l-exploitation` |

[EXISTANT] Les 124 fichiers `.openspec.yaml` des changements actifs et archivés déclarent `schema: detailed-uml`, schéma par défaut de `openspec/config.yaml` ; `2026-12-01-appliquer-arbitrages-sprints-2-3` n'a pas de fichier `.openspec.yaml`.

### Couverture du lot 1 ([`formaliser-chaine-securite-poc`](/openspec/changes/archive/2026-11-20-formaliser-chaine-securite-poc/proposal.md), archivé)

| Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---:|---:|---:|---:|---:|
| `collecte-avis-securite` | 8 | 18 | 3 | 2 | 22 |
| `inventaire-sbom` | 6 | 14 | 3 | 3 | 27 |
| `correlation-impact` | 8 | 17 | 3 | 3 | 37 |
| `abonnements-veille` | 6 | 10 | 2 | 3 | 10 |
| **Total** | **28** | **59** | **11** | **11** | **96** |

« Questions ouvertes » : Q-COL-1, Q-COL-2, Q-INV-1, Q-INV-2, Q-COR-2 et Q-ABO-1 sont levées par les décisions J1 à J7 du porteur du projet (2026-11-19), reprises par le changement `automatiser-chaine-veille` (voir « Couverture du lot 18 »).

Le changement est archivé (2026-11-20) et ses exigences figurent dans les specs de référence. Les 28 exigences du tableau suivent la décision (a) du porteur du projet : [EXIGENCE] dans les specs de référence quand un test versionné prouve leurs scénarios (matrice du [`tasks.md` du changement](/openspec/changes/archive/2026-11-20-formaliser-chaine-securite-poc/tasks.md)). Les ADR qu'elles citent en source sont acceptés : BE-0058, SEC-0055, ARCH-0053 (Acceptés) ; leurs autres sources comprennent les baselines v2.3 et v2.4, « à valider ». La formulation d'INV-06 dérive des décisions F1, F5 et G5 du porteur du projet (2026-11-19). La colonne « Tests écrits » du tableau compte les méthodes de test des quatre capacités au moment de l'archivage (2026-11-20) : le chiffre 96 est un compte historique, non recalculé, et ne se compare pas aux 59 scénarios (un scénario peut compter plusieurs tests) ; le répertoire `chain/` contient depuis des classes d'autres capacités, de sorte que le nombre de ses méthodes `@Test` ne le reproduit pas. Ces tests relèvent d'`argos-server/src/test/java/io/argos/chain/` (hors `ProfilsDeVeilleTest`) et d'`architecture/SubscriptionIsolationTest.java`, exécutés par `mvn -B -f argos-server/pom.xml verify` avec des jetons réels du Keycloak des Dev Services et la RLS appliquée sous le rôle `argos_app`. Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-20-formaliser-chaine-securite-poc/tasks.md#matrice-de-traçabilité).

### Couverture de [`personnaliser-profils-et-affichage`](/openspec/changes/archive/2026-11-19-personnaliser-profils-et-affichage/proposal.md) (archivé)

| Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---:|---:|---:|---:|---:|
| `affichage-personnalise` | 5 | 8 | 1 | 0 | 8 |
| `profils-veille` | 6 | 13 | 2 | 1 | 13 |
| **Total** | **11** | **21** | **3** | **1** | **21** |

Les exigences AFF-01 à AFF-05 et PRF-01 à PRF-06 sont au statut [EXIGENCE] dans les specs de référence `affichage-personnalise` et `profils-veille` (ARCH-0023 et ARCH-0060 Acceptés). « Tests écrits » compte les scénarios couverts par au moins un test ou un E2E qui passe : tous les scénarios AFF-01-S1 à AFF-05-S1 et PRF-01-S1 à PRF-06-S2 ; PRF-02-S1 l'est par `UnionProfilsTest`, `ProfilDemonstrationTest` et le parcours E2E « 3.4, 3.9 », preuve acceptée par le porteur du projet le 2026-11-19 (révision de D8). « Questions ouvertes » compte les questions sans réponse : Q-5 (publication d'un profil au catalogue). Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-19-personnaliser-profils-et-affichage/tasks.md#matrice-de-traçabilité).

### Couverture du lot 2

| Changement | Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---|---|---|---|---|---|
| [`gerer-comptes-et-acces`](/openspec/changes/archive/2026-11-17-gerer-comptes-et-acces/proposal.md) (archivé) | `comptes-acces` | 6 | 11 | 1 | 0 | 37 |
| [`diffuser-alertes-et-digests`](/openspec/changes/archive/2026-11-16-diffuser-alertes-et-digests/proposal.md) (archivé) | `alertes-digests` | 6 | 9 | 1 | 2 | 26 |
| [`notifier-sur-le-poste`](/openspec/changes/archive/2026-11-20-notifier-sur-le-poste/proposal.md) (archivé) | `notifications-poste` | 6 | 7 | 1 | 0 | 56 |
| **Total** | | **18** | **27** | **3** | **2** | **119** |

Dans ce tableau, « Tests écrits » compte les méthodes de test qui passent : `comptes-acces` (11 scénarios couverts, dont la couverture RLS du schéma par `CouvertureRlsTest`), `alertes-digests` (9 scénarios couverts, classes `AlertesTest`, `EchecSmtpTest`, `RelaisMuetTest` et `RegleAlerteTest`) et `notifications-poste` (7 scénarios couverts par des tests unitaires et d'intégration simulée : `argos-desktop/test/`, `argos-ui/tests/alertes-poste.test.mjs` et `argos-ui/tests/reprise-poste.test.mjs`, et 4 parcours E2E de l'application Electron réelle, `e2e/desktop/notifications.spec.ts`).

### Couverture du lot 3

| Changement | Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---|---|---|---|---|---|
| [`exposer-serveur-mcp`](/openspec/changes/archive/2026-11-20-exposer-serveur-mcp/proposal.md) (archivé) | `serveur-mcp` | 7 | 9 | 1 | 0 | 9 |
| [`encadrer-appels-ia`](/openspec/changes/archive/2026-11-17-encadrer-appels-ia/proposal.md) (archivé) | `passerelle-ia` | 5 | 6 | 1 | 0 | 6 |
| [`suivre-veille-reglementaire`](/openspec/changes/archive/2026-11-17-suivre-veille-reglementaire/proposal.md) (archivé) | `veille-reglementaire` | 8 | 13 | 1 | 0 | 13 |
| **Total** | | **20** | **28** | **3** | **0** | **28** |

Pour `exposer-serveur-mcp`, « Tests écrits » compte les scénarios MCP-01-S1 à MCP-07-S1 couverts par un test qui passe (`argos-server/src/test/java/io/argos/mcp/`) ; MCP-02-S1 s'appuie sur le référentiel des standards et le calendrier réels (`construire-radar-et-standards`) ; MCP-07-S1 sur les fiches réglementaires réelles (`suivre-veille-reglementaire`). MCP-02-S1, MCP-03-S1, MCP-04-S1 et MCP-05-S1 sont aussi parcourus de bout en bout, et le journal des appels de MCP-06 y est contrôlé, au niveau du protocole par `e2e/mcp/parcours-mcp.spec.ts` (client configuré par `e2e/donnees/mcp.json`) ; la tâche 5.2, qui exige Claude Code réel, reste ouverte. Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-20-exposer-serveur-mcp/tasks.md#matrice-de-traçabilité).

Pour `suivre-veille-reglementaire`, « Tests écrits » compte les scénarios REG-01-S1 à REG-08-S1 couverts par un test qui passe, avec les archives JORF, l'API Ollama et l'API GitHub simulées par un serveur HTTP local (`LecteurJorfTest`, `CollecteReglementaireTest`, `QualificationEtDatesTest`, `VeilleReglementaireTest`, `ParcoursReglementaireTest`) ; les quatre questions sont répondues (2026-11-17). Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-17-suivre-veille-reglementaire/tasks.md#matrice-de-traçabilité).

Pour `encadrer-appels-ia`, « Tests écrits » compte les scénarios IAG-01-S1 à IAG-05-S1 couverts par un test qui passe, avec l'API Ollama simulée par un serveur HTTP local (`PasserelleIaTest`, `ParcoursIaTest`, `argos-ui/tests/resume-ia.test.mjs`) ; aucun modèle réel n'est exécuté. Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-17-encadrer-appels-ia/tasks.md#matrice-de-traçabilité).

### Couverture du lot 4

| Changement | Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---|---|---|---|---|---|
| [`construire-radar-et-standards`](/openspec/changes/archive/2026-11-16-construire-radar-et-standards/proposal.md) (archivé) | `radar-standards` | 6 | 8 | 1 | 3 | 8 |
| [`collecter-veille-rss-web`](/openspec/changes/archive/2026-11-16-collecter-veille-rss-web/proposal.md) (archivé) | `veille-rss-web` | 6 | 8 | 1 | 0 | 8 |
| [`rechercher-et-filtrer`](/openspec/changes/archive/2026-11-18-rechercher-et-filtrer/proposal.md) (archivé) | `recherche-veille` | 5 | 7 | 1 | 0 | 7 |
| **Total** | | **17** | **23** | **3** | **3** | **23** |

Les exigences RCH-01 à RCH-05 sont au statut [EXIGENCE] dans la spec de référence `recherche-veille`. Pour `rechercher-et-filtrer`, « Tests écrits » compte les scénarios RCH-01-S1 à RCH-05-S1 couverts par un test qui passe (`argos-server/src/test/java/io/argos/api/recherche/`, `argos-server/src/test/java/io/argos/mcp/RechercheMcpTest.java`) ; RCH-05-S1 l'est par la mesure à la demande `MesurePerformanceRechercheTest`. Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-18-rechercher-et-filtrer/tasks.md#matrice-de-traçabilité).

### Couverture du lot 5

| Changement | Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---|---|---|---|---|---|
| [`mesurer-activite-projets`](/openspec/changes/archive/2026-11-17-mesurer-activite-projets/proposal.md) (archivé) | `activite-projets` | 5 | 6 | 1 | 0 | 6 |
| [`ajouter-profil-artiste`](/openspec/changes/archive/2026-11-17-ajouter-profil-artiste/proposal.md) (archivé) | `profil-artiste` | 6 | 8 | 1 | 4 | 8 |
| **Total** | | **11** | **14** | **2** | **4** | **14** |

Les exigences des deux changements archivés de ce lot sont au statut [EXIGENCE] dans leur spec de référence ; la matrice de traçabilité de chaque changement est dans son `tasks.md`. Pour `ajouter-profil-artiste`, « Tests écrits » compte les scénarios ART-01-S1 à ART-06-S1 couverts par un test qui passe (`argos-server/src/test/java/io/argos/chain/ProfilArtisteTest.java`, `alerting/RappelsOpportunitesTest.java`, `impact/StrategieDisciplineTerritoireTest.java`) ; le parcours de la tâche 5.2 est `chain/ParcoursArtisteTest.java`. Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-17-ajouter-profil-artiste/tasks.md#matrice-de-traçabilité).

### Couverture du lot 7

| Changement | Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---|---|---|---|---|---|
| [`connecter-ihm-oidc`](/openspec/changes/archive/2026-11-18-connecter-ihm-oidc/proposal.md) (archivé) | `comptes-acces` (ACC-07 à ACC-10) | 4 | 18 | 1 | 2 | 18 |

Les exigences ACC-07 à ACC-10 sont au statut [EXIGENCE] dans la spec de référence `comptes-acces`. Pour `connecter-ihm-oidc`, « Tests écrits » compte les scénarios couverts par au moins un test qui passe : tests `node:test` d'`argos-ui/tests/` (`oidc`, `session`, `autorisation`, `garde`, `securite-session`) et d'`argos-desktop/test/` (`connexion`, `canaux`, `preload`, `ui-protocol`), et parcours réel du client `argos-ui` contre le Keycloak des Dev Services (`ClientIhmOidcTest`). Les parcours de bout en bout du portail web (`e2e/tests/connexion.spec.ts`) et du client desktop Electron (`e2e/desktop/connexion.spec.ts`, ACC-10-S1, S2 et S4) passent avec `npm --prefix e2e test`. Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-18-connecter-ihm-oidc/tasks.md#matrice-de-traçabilité).

### Couverture du lot 18

| Changement | Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---|---|---|---|---|---|
| [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/proposal.md) (archivé) | `collecte-avis-securite` (COL-09, COL-10) | 2 | 9 | 0 (DF-COL-1, DF-COL-2 mis à jour) | 0 | 9 |
| | `inventaire-sbom` (INV-07 à INV-10) | 4 | 14 | 1 (DF-INV-4 ; DF-INV-1 mis à jour) | 0 | 14 |
| | `correlation-impact` (COR-09 à COR-12) | 4 | 15 | 1 (DF-COR-4) | 0 | 15 |
| | `abonnements-veille` (ABO-07, ABO-08) | 2 | 7 | 1 (DF-ABO-3) | 0 | 7 |
| | `alertes-digests` (ALR-07) | 1 | 2 | 0 | 0 | 2 |
| | `performance-api-mcp` (PERF-01, PERF-02) | 2 | 6 | 1 (DF-PERF-1) | 2 | 5 |
| **Total** | | **15** | **53** | **4** | **2** | **52** |

Exigences classées selon la décision (a) du porteur du projet, issues des décisions J1 à J8 du porteur du projet (2026-11-19) ; changement archivé le 2026-11-20. Volets A (collecte et abonnements), B (inventaire) et C (impacts et performance) intégrés (branche `lot18/integration`, migrations V18 à V20) ; vérifications d'intégration : `mvn verify` (649 tests), tests de l'IHM, parcours E2E `e2e/tests/chaine-automatisee.spec.ts` (sources et forges simulées) et deux exécutions complètes de `npm --prefix e2e test`. « Tests écrits » compte les scénarios couverts par au moins un test qui passe. PERF-01-S1 est constaté : la campagne du 2026-11-20 mesure seize opérations dans la cible (code de sortie 0) et celle du 2026-12-01 dix-sept ; la mesure courante est dans le [rapport](../architecture/quality/mesure-performance-api-mcp.md) et les mesures de `GET /api/v1/me/veille` hors cible du 2026-11-19 sont consignées dans la fiche [`performance-api-mcp`](performance-api-mcp.md) (« Écarts constatés », [DÉCISION] K2, P-18). « Questions ouvertes » compte Q-PERF-1 et Q-PERF-2 (volume et concurrence de la campagne), que la décision K3 tranche : 20 projets × 100 composants, 1 000 avis, 4 clients simultanés (`/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/proposal.md`). Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/tasks.md#matrice-de-traçabilité). La contrainte INV-C3 n'existe pas en base : l'invariant est vérifié au repos et gardé par le refus 409 des transitions ([DÉCISION] K1, P-13 ; tâche 3.1 cochée).

### Couverture du lot 19

| Changement | Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---|---|---|---|---|---|
| [`optimiser-ma-veille`](/openspec/changes/archive/2026-11-20-optimiser-ma-veille/proposal.md) (archivé) | `profils-veille` (PRF-07) | 1 | 2 | 0 | 0 | 2 |
| **Total** | | **1** | **2** | **0** | **0** | **2** |

Exigence classée selon la décision (a) du porteur du projet, issue de la décision K2 du porteur du projet (2026-11-19), avec le jeu de référence de la décision K3 ; changement archivé le 2026-11-20. Implémentée le 2026-11-20 (branche `lot19/optimisation`, migration V21) : lecture groupée des signaux de « Ma veille » et index des impacts récents. « Tests écrits » compte les scénarios couverts par au moins un test qui passe : PRF-07-S1 par `LectureGroupeeSignauxTest` (absence de lecture d'un signal par avis) et par une mesure de diagnostic du 2026-11-20 (p95 = 60,1 à 82,7 ms, jeu K3), PRF-07-S2 par `VeilleLectureGroupeeTest`. La campagne de référence du 2026-11-20 (révision `7e5e36d`) le confirme : p95 = 85 ms, seize opérations sur seize dans la cible. Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-20-optimiser-ma-veille/tasks.md#matrice-de-traçabilité).

### Couverture du sprint 4 de l'audit du 2026-11-21

| Changement | Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---|---|---|---|---|---|
| [`instrumenter-observabilite`](/openspec/changes/archive/2026-11-25-instrumenter-observabilite/proposal.md) | `exploitation-plateforme` (EXP-13 à EXP-15) | 3 | 11 | 1 | 1 | 11 |
| [`isoler-erreurs-aux-frontieres`](/openspec/changes/archive/2026-11-25-isoler-erreurs-aux-frontieres/proposal.md) | `collecte-avis-securite` (COL-11) | 1 | 3 | 0 | 0 | 4 |
| | `inventaire-sbom` (INV-11) | 1 | 2 | 0 | 0 | 2 |
| | `radar-standards` (RAD-07) | 1 | 3 | 0 | 0 | 3 |
| | `serveur-mcp` (MCP-08) | 1 | 2 | 0 | 0 | 2 |
| **Total** | | **7** | **21** | **1** | **1** | **22** |

Exigences classées selon la décision (a) du porteur du projet, implémentées le 2026-11-24, changements archivés le 2026-11-25. « Tests écrits » compte les méthodes de test qui couvrent un scénario : `observabilite/JournauxJsonTest`, `MetriquesEtSanteTest` et `BaseInjoignableTest` pour EXP-13 à EXP-15 ; `chain/FrontieresCollecteTest`, `ResilienceTest`, `ImportPlanifieTest`, `RadarStandardsTest` et `mcp/ErreursOutilsMcpTest` pour COL-11, INV-11, RAD-07 et MCP-08. Question ouverte : Q-3 d'`instrumenter-observabilite` (pile de collecte des métriques sur le NAS). Décisions du porteur du projet du 2026-11-24 : `/q/metrics` réservé à l'administrateur plateforme, retard d'une tâche au-delà de deux intervalles, identifiant de corrélation créé par le serveur, frontières d'erreur « isoler puis relancer », pas de type de panne dédié, composant au PURL mal encodé écarté.

### Couverture du sprint 7 de l'audit du 2026-11-21

| Changement | Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---|---|---|---|---|---|
| [`2026-11-26-alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md) | `inventaire-sbom` (INV-12, INV-13) | 2 | 12 | 0 | 0 | 12 |
| | `radar-standards` (RAD-08, RAD-09) | 2 | 6 | 0 | 0 | 6 |
| | `activite-projets` (PIN-06) | 1 | 3 | 0 | 1 | 3 |
| | `profil-artiste` (ART-07) | 1 | 3 | 0 | 0 | 3 |
| | `alertes-digests` (ALR-09) | 1 | 3 | 0 | 0 | 3 |
| **Total** | | **7** | **27** | **0** | **1** | **27** |

Exigences classées selon la décision (a) du porteur du projet, issues des décisions du porteur du projet du 2026-11-26 (droits, producteur planifié des suggestions, test de contrat, Vitest) ; changement archivé le 2026-11-26. « Tests écrits » compte les scénarios couverts par au moins un test : `api/inventaire/AdministrationProjetsTest`, `ImportManuelTest`, `impact/SuggestionsRadarTest`, `projectintel/CollecteImmediateTest`, `alerting/LiensIhmTest` et `AlertesTest` côté serveur ; tests Vitest d'`argos-ui/tests/vues/` (inventaire, radar, profil artiste, signal) et `argos-ui/tests/liens-alertes.test.mjs` côté IHM ; PIN-06-S2 n'est couvert que pour un projet sans dépôt. Le client de l'IHM est vérifié contre l'instantané `argos-ui/src/api/openapi.json` (`argos-ui/tests/contrat-api.test.mjs`), lui-même comparé au schéma servi (`ContratClientIhmTest`) ; `MethodesAtteintesEnProductionTest` refuse toute méthode publique de `src/main` atteinte seulement par les tests. Diagrammes : séquences d'arc42 §6.8 (import manuel, D-21) et §6.9 (suggestions de l'IA, D-22). « Questions ouvertes » : Q-1 du changement (rôle minimal de la collecte immédiate, contributeur appliqué) ; Q-2 (seuil de couverture par module) ne porte sur aucune capacité. Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/tasks.md#matrice-de-traçabilité).

### Couverture du sprint 8 de l'audit du 2026-11-21

| Changement | Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---|---|---|---|---|---|
| [`2026-11-26-rendre-ingestion-asynchrone`](/openspec/changes/archive/2026-11-26-rendre-ingestion-asynchrone/proposal.md) | `collecte-avis-securite` (COL-04 modifiée, COL-12) | 2 | 7 | 0 (DF-COL-1 mis à jour) | 2 | 7 |
| | `radar-standards` (RAD-07 modifiée) | 1 | 4 | 0 | 0 | 4 |
| **Total** | | **3** | **11** | **0** | **2** | **11** |

Exigences classées selon la décision (a) du porteur du projet, implémentées et archivées le 2026-11-26. « Tests écrits » compte les méthodes de test qui couvrent un scénario : `chain/EnrichmentTest` (COL-04-S1 à S4), `chain/LancementSynchronisationTest` (COL-12-S1 à S3), `chain/RadarStandardsTest` (RAD-07-S1 à S4). Questions ouvertes : Q-1 (clé d'API NVD) et Q-2 (seuil de l'archive OSV) du changement. Décisions du porteur du projet du 2026-11-26 : observateurs asynchrones pour la chaîne radar et l'évaluation des alertes, suppression de l'événement `AlerteEmise`, réponse 409 pour une synchronisation en cours, ARCH-0053 (Accepté).

### Couverture du sprint 9 de l'audit du 2026-11-21

| Changement | Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---|---|---|---|---|---|
| [`2026-11-27-retenir-importer-et-paginer`](/openspec/changes/archive/2026-11-27-retenir-importer-et-paginer/proposal.md) | `exploitation-plateforme` (EXP-17) | 1 | 5 | 0 | 1 | 5 |
| | `comptes-acces` (ACC-15) | 1 | 2 | 0 | 0 | 2 |
| | `inventaire-sbom` (INV-14, INV-09 modifiée) | 2 | 8 | 0 | 0 | 5 |
| | `performance-api-mcp` (PERF-03) | 1 | 5 | 0 | 0 | 5 |
| | `profil-artiste` (ART-08) | 1 | 2 | 0 | 0 | 2 |
| **Total** | | **6** | **22** | **0** | **1** | **19** |

Exigences classées selon la décision (a) du porteur du projet, implémentées le 2026-11-26 et archivées le 2026-11-27. « Tests écrits » compte les scénarios couverts par au moins un test : `conservation/ConservationTest` et `PurgesConservationTest` (EXP-17-S1 à S5), `architecture/ConservationCompleteTest` (tables classées), `audit/JournalRefusTest` (ACC-15-S1, S2), `chain/ImportPlanifieTest` (INV-14-S1 à S4, INV-09-S3), `api/ListesPagineesTest` et `commun/PaginationTest` (PERF-03-S1 à S5), `chain/ProfilArtisteTest` (ART-08-S1, S2) ; INV-09-S1, S2 et S4 sont inchangés. Question ouverte : Q-9 de la fiche `exploitation-plateforme` (durées de conservation par défaut). Décisions du porteur du projet du 2026-11-26 : format de pagination commun, listes bornées par `limite` et recherche gardant leur format, ARCH-0059 et DATA-0056 au statut Accepté. Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-27-retenir-importer-et-paginer/tasks.md#matrice-de-traçabilité).

### Couverture du sprint 10 de l'audit du 2026-11-21

| Changement | Capacité | Exigences | Scénarios | Diagrammes métier | Questions ouvertes | Tests écrits |
|---|---|---|---|---|---|---|
| [`2026-11-27-accelerer-requetes-chaudes`](/openspec/changes/archive/2026-11-27-accelerer-requetes-chaudes/proposal.md) | `correlation-impact` (COR-07 modifiée, COR-13) | 2 | 5 | 0 | 1 | 5 |
| | `alertes-digests` (ALR-10) | 1 | 3 | 0 | 0 | 3 |
| | `profils-veille` (PRF-07 modifiée, PRF-09) | 2 | 7 | 0 | 0 | 5 |
| | `radar-standards` (RAD-10) | 1 | 2 | 0 | 0 | 2 |
| | `recherche-veille` (RCH-07) | 1 | 2 | 0 | 0 | 2 |
| | `performance-api-mcp` (PERF-02 modifiée) | 1 | 4 | 0 | 0 | 3 |
| **Total** | | **8** | **23** | **0** | **1** | **20** |

Exigences classées selon la décision (a) du porteur du projet, implémentées les 2026-11-26 et 2026-11-27, archivées le 2026-11-27. « Tests écrits » compte les scénarios couverts par au moins un test : `CorrelationTest` et `RequetesConstantesTest` (COR-07, COR-13), `RequetesConstantesTest` et `AlertesTest` (ALR-10), `VeilleLectureGroupeeTest` (PRF-07-S2), `VeillePagineeTest` et `argos-ui/tests/vues/veille.spec.ts` (PRF-09), `RequetesConstantesTest` (RAD-10), `RechercheBorneeTest` (RCH-07), `e2e/performance/mesure.test.mjs` (PERF-02-S1 à S3) ; PRF-07-S1, PRF-07-S3 et PERF-02-S4 sont prouvés par la campagne de performance du 2026-11-27 (17 opérations dans la cible). Question ouverte : Q-1 du changement (taille d'un lot de corrélation). Décisions du porteur du projet des 2026-11-26 et 2026-11-27 : lecture technique des alertes filtrée par appartenance, total de recherche plafonné à 1 000, « Ma veille » paginée par 50 avec IHM paginée. Matrice détaillée : [`tasks.md` du changement](/openspec/changes/archive/2026-11-27-accelerer-requetes-chaudes/tasks.md#matrice-de-traçabilité).

### Capacités restant à spécifier

| Lot | Capacité pressentie | Composant(s) | Sources disponibles | Manques principaux |
|---|---|---|---|---|
| 5 | profil `comedien` | `catalog`, `impact-engine` | ARCH-0060 ; fiche `profils-veille` | rubriques et sources (castings, droits voisins) |
| 5 | profil `politique` | `catalog`, `impact-engine` | ARCH-0060 ; fiche `profils-veille` | sources officielles (Assemblée, Sénat, collectivités), neutralité |
| — | version hébergée en ligne | exploitation | GEN-0026 (Synology d'abord) | décision reportée par le porteur |

### Écarts documentaires relevés

Les défauts d'exigence relevés par la [revue du 24 décembre 2026](revue-2026-12-24.md) attendent un changement OpenSpec ou un arbitrage.

| Point | État |
|---|---|
| Les ADR citent des exigences `F01`–`F16` absentes du dépôt | question Q-1 du changement ; aucune correspondance inventée |
| Participants des diagrammes d'arc42 §6 | les noms des composants d'arc42 §5 ([DÉCISION] — porteur du projet, 2026-11-18 ; tâche 6.1) |
| Diagrammes D-05, D-11, D-12 et D-13 de l'inventaire | D-05 en arc42 §5.7 ; D-11, D-12 et D-13 dans `docs/architecture/diagrams/` (tâche 6.2) |
| Glossaire : « impact probable, confirmé, résolu » et niveaux de BE-0058 | deux axes distincts, niveau de confiance et état de traitement ([DÉCISION] — porteur du projet, 2026-11-19, J5) ; le glossaire les définit séparément (changement `automatiser-chaine-veille`) |
| Glossaire : « projet » | un projet peut regrouper plusieurs dépôts, son inventaire est l'union des leurs ([DÉCISION] — porteur du projet, 2026-11-19, J6) ; le glossaire le définit ainsi |

## Vérification

```bash
node scripts/verifier-docs.mjs
```

Le script contrôle les liens internes, les chemins cités, les ancres de méthode Java (par chemin ou par classe), les blocs Mermaid (« ; » des séquences compris, archives de changements incluses), les identifiants d'exigences cités, le statut des tâches citées « cochée » ou « décochée », les inventaires d'arc42 (statut des ADR, migrations, tâches planifiées), les statuts et les versions recopiés, le tag d'image PostgreSQL cité et le présent registre contre les dossiers de `openspec` ; voir le [guide](guide-openspec-detailed-uml.md#ce-que-contrôle-scriptsverifier-docsmjs) pour le détail et les limites.

### Couverture : déploiement du portail et durcissement des autorisations

| Changement | Capacité | Exigences | Scénarios | Diagrammes | Tests écrits |
|---|---|---|---|---|---|
| [`rendre-portail-deployable`](/openspec/changes/archive/2026-11-25-rendre-portail-deployable/proposal.md) | `comptes-acces` | ACC-11 à ACC-13 | 12 | DC-1, DC-2 (arc42 §7.3, D-20) | tous les scénarios sauf ACC-11-S1 et ACC-11-S2, dont la recette est consignée dans [`recette-poste.md`](../project/validation/recette-poste.md) (R-7) |
| [`durcir-autorisations-et-debits`](/openspec/changes/archive/2026-11-25-durcir-autorisations-et-debits/proposal.md) | `veille-reglementaire`, `alertes-digests`, `recherche-veille`, `profils-veille`, `comptes-acces` | REG-09, ALR-08, RCH-06, PRF-08, ACC-14 | 16 | DF-REG-2, DF-ACC-3 | tous les scénarios ; test matriciel point d'entrée × rôle (`MatriceRolesTest`, AUD-TST-05) |

Dans leurs fiches, REG-09, ALR-08, RCH-06 et PRF-08 sont au statut [EXIGENCE] (changement archivé, tests versionnés : `DemandeEvolutionControleeTest` et `MatriceRolesTest`, `AdresseVerifieeTest`, `LimiteDebitRechercheVeilleTest`) ; ACC-12 à ACC-14 sont au statut [EXIGENCE] dans la spec de référence `comptes-acces` (changement archivé, tests versionnés) ; leurs lignes de fiche portent [EXISTANT], qui qualifie le comportement observé dans le code et prouvé par ces tests. ACC-11 est [PROPOSITION] dans la spec de référence, modifié par le changement archivé `2026-12-09-exiger-https-portail-distant` ; sa ligne de fiche porte [EXISTANT] (tests versionnés), sauf ACC-11-S2 qui reste [PROPOSITION] : sa recette R-7 en HTTPS est portée par `recetter-deploiement-nas-et-postes`. Les deux changements sont archivés (2026-11-25) et leurs exigences figurent dans les specs de référence.
