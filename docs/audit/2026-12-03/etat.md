# État des constats au 2026-12-03

Vérification, à `origin/main` à adc2ca0 (PR #122 et #123), de ce que le critère de sortie du sprint 5 du 30/11 demande, des constats que ces deux PR corrigent et de la documentation relue en entier. **Ce n’est pas un audit complet :** les constats que le delta ne touche pas n’ont pas été rejoués. Un constat n’est fermé que si la preuve d’origine a disparu et que la correction répond à l’action.

| Statut | au 02/12 | au 03/12 |
|---|---|---|
| Fermé | 33 | 40 |
| Fermé avec réserve | 93 | 96 |
| Partiel | 8 | 6 |
| Ouvert | 22 | 29 |
| Décision documentée | 3 | 3 |
| Info | 65 | 65 |

Plus 15 constats nouveaux au 03/12.

## Critère de sortie du sprint 5 du 30/11

**Sprint 5 non clos.** Le critère de sortie, repris clause par clause :

| Clause (mot à mot) | Verdict au 03/12 | Preuve |
|---|---|---|
| « La documentation utilisateur, développeur, projet et architecture décrit le code au HEAD de fin de sprint et ne se contredit pas » | **Non tenue** | Relecture en entier par sept lecteurs : 184 écarts relevés, contestés un à un, 161 retenus (AUD-DOC-07, 26, 35, 41 à 50 et AUD-QUA-38 ; un suivi par AUD-DEP-33). Onze passages restent marqués « à confirmer » dans findings.md (AUD-DOC-42, 43, 45, 46 et 47). |
| « version de PostgreSQL et procédure de montée identiques au compose » | **Tenue** | `postgres:18` dans compose.yaml, e2e/compose.yaml et la documentation ; `node scripts/verifier-configuration.mjs` sans écart ; procédure « Monter de version majeure » concordante. Réserve : commandes `--profile idp-local` données sans condition (AUD-DOC-43). Exercice R-6c non rejoué. |
| « registre des spécifications conforme aux changements actifs » | **Tenue** | Les quatre changements actifs et leurs exigences concordent avec le registre (19 specs, 190 exigences, 52 changements archivés). |
| « outillage .claude/ expliqué et son dossier de rapports ignoré ou documenté » | **Tenue**, avec reliquat | .claude/README.md couvre commandes, skills, agents, plugins, permissions, règles, hooks et scripts ; `docs/rapport-supervisor/` est ignoré (.gitignore:25). Reliquat : .claude/agent-memory/ n'y figure pas (AUD-DOC-49). |
| « arc42 §8 à jour des migrations » | **Non tenue** | La liste des 32 migrations est complète, mais arc42 §8.1 dit que les traitements techniques s'exécutent sous le propriétaire des tables (état d'avant V22) et le retour arrière omet des objets de V19 et V20 (AUD-DOC-42). La ligne en cause date du 25/11. |
| « verifier-docs contrôle les ancres de méthode de test » | **Non tenue** (lecture stricte) | Seule la forme `chemin.java#méthode` est contrôlée : 3 citations sur 22 (AUD-TST-37). La clause est tenue, avec réserve, si on la limite à l’action d’AUD-DOC-27, qui ne visait que les chemins cités : c’est la lecture que défend le contradicteur de la consolidation ; au porteur de trancher. |
| « et rend aussi les diagrammes des changements archivés » | **Tenue** | Un diagramme invalide placé dans une archive est refusé ; la CI sur adc2ca0 rend 162 blocs Mermaid sans erreur, archives comprises. |

L'audit du 02/12 jugeait les clauses sur arc42 §8 et sur les ancres tenues : ni le texte ni le contrôle visés n'ont changé depuis ; son examen portait sur la liste des migrations et sur la forme `chemin.java#méthode`, pas sur le reste du §8.

## Constats revérifiés le 03/12

| ID | Sévérité | Statut 02/12 → 03/12 | Verdict et preuve |
|---|---|---|---|
| AUD-SEC-40 | Élevée | Ouvert → **Fermé avec réserve** | Le hook lance le contrôle de nommage de sa propre copie et Git ne se lance plus que dans le dépôt du hook ; un test prouve que le script d’un dépôt étranger n’est pas exécuté. Réserve : Aucun job de CI n’exécute les tests des hooks (AUD-TST-35 ouvert). |
| AUD-TST-35 | Faible | Ouvert | Aucun job n’exécute les tests des hooks.  |
| AUD-DEP-33 | Faible | Partiel | Quatre changements restent actifs avec six tâches non cochées, et inventaire-sbom cite INV-17 absente de la spec. Réserve : L’archivage n’a lieu que sur demande explicite (.claude/rules/documentation.md) ; aucune décision écrite trouvée qui explique le maintien de ces quatre changements (réserve du 02/12, reconduite). |
| AUD-DEP-37 | Faible | Ouvert | La version 0.2.0 du client desktop reste non publiée.  |
| AUD-DOC-30 | Moyenne | Fermé avec réserve | Les versions de PostgreSQL et la procédure de montée concordent avec compose.yaml. Réserve : La procédure suit « Mettre à jour » et y est renvoyée au lieu de la précéder ; le contrôle des versions de PostgreSQL ne lit que les tags « postgres:<n> », ni la prose ni e2e/NOTICE ; non rejouée sur le NAS. La procédure donne ses commandes --profile idp-local sans condition (docs/deploiement/synology-et-pc.md:347 et :372, suivi par AUD-DOC-43) ; exercice R-6c non rejoué. |
| AUD-DOC-33 | Moyenne | Ouvert → **Fermé** | Disponibilité publique et groupe « exploitation » protégé sont distingués.  |
| AUD-DOC-01 | Faible | Partiel → **Fermé** | Les listes de statuts et de questions ont laissé place à des renvois.  |
| AUD-DOC-07 | Faible | Fermé avec réserve → **Partiel** | La réserve du 02/12 est levée (« D-01 à D-22 » renvoie à l’inventaire), mais la fiche profils-veille dit de nouveau en attente une tâche cochée ; sa ligne 82, voisine, est suivie par AUD-DOC-44.  |
| AUD-DOC-08 | Faible | Partiel → **Fermé** | Les décisions d’ADR-0040 et ADR-0041 s’écrivent « Décision : option A ».  |
| AUD-DOC-19 | Faible | Partiel → **Fermé avec réserve** | Les en-têtes de fiches et arc42 §8.15 suivent les dossiers OpenSpec, sous contrôle RI-9 et RI-10. Réserve : Le registre dit encore l’exploitation « livrée pour EXP-01 à EXP-17 » (docs/specifications/README.md:56) et la fiche omet EXP-18 et EXP-24 à EXP-27 (AUD-DOC-44). |
| AUD-DOC-20 | Faible | Partiel → **Fermé** | La campagne citée est celle du rapport lié.  |
| AUD-DOC-26 | Faible | Partiel | Ollama et Keycloak ne sont plus recopiés et leurs versions sont contrôlées ; la même dérive subsiste où aucun contrôle ne regarde, dont la ligne Maven 3.9 que le titre d’origine visait.  |
| AUD-DOC-34 | Faible | Ouvert → **Fermé** | La procédure emploie la clé publique pour sauvegarder et la clé privée pour restaurer.  |
| AUD-DOC-35 | Faible | Ouvert → **Partiel** | Les mentions d’origine ont disparu et RI-7 les contrôle ; des ADR acceptés ou remplacés sont encore dits « Proposé » ou portent des choix « [PROPOSITION] » ailleurs.  |
| AUD-DOC-36 | Faible | Ouvert → **Fermé avec réserve** | arc42 §8.13 et §9.3 ne laissent plus ouvertes les questions visées. Réserve : D’autres questions tranchées restent ouvertes ailleurs (AUD-DOC-44, AUD-DOC-46). |
| AUD-DOC-37 | Faible | Ouvert → **Fermé avec réserve** | Les quatre passages d’arc42 §5 sont corrigés. Réserve : La même section laisse « à valider » un point que le schéma tranche (docs/architecture/arc42/05-vue-blocs.md:341, AUD-DOC-46). |
| AUD-DOC-38 | Faible | Ouvert → **Fermé** | D-11 montre le volume argos-sync et le chiffrement age.  |
| AUD-DOC-39 | Faible | Ouvert → **Fermé** | Les variables citées sont celles du script de mesure.  |

Les preuves de chaque ligne sont dans [findings.md](findings.md).

## Constats nouveaux au 03/12

| ID | Sévérité | Sprint | Titre |
|---|---|---|---|
| AUD-QUA-38 | Élevée | 1 | La connexion au portail web échoue depuis tout autre poste en HTTP : le défi PKCE emploie crypto.subtle, absent hors contexte sécurisé |
| AUD-QUA-39 | Moyenne | 2 | L’outil MCP get_regulatory_changes renvoie un résumé produit par l’IA sans la mention « produit par l’IA » exigée par IAG-05 |
| AUD-QUA-40 | Faible | 3 | Deux commentaires du code disent l’import planifié des inventaires désactivé dans la pile E2E, qui l’exécute toutes les cinq secondes |
| AUD-TST-37 | Faible | 4 | verifier-docs ne contrôle les ancres de méthode que sous la forme chemin.java#méthode : 19 des 22 citations Classe#méthode de la documentation vivante lui échappent |
| AUD-TST-38 | Faible | 4 | Les contrôles de statuts, de versions et de nommage ajoutés depuis le 02/12 laissent passer des formes courantes |
| AUD-DOC-41 | Moyenne | 4 | La sécurité et les droits sont décrits à tort : frontières de confiance, politiques RLS, rôles d’espace, défaut SMTP |
| AUD-DOC-42 | Moyenne | 4 | arc42 §8 n’est pas à jour des migrations : les traitements techniques y tournent sous le propriétaire des tables (état d’avant V22) et le retour arrière omet des objets |
| AUD-DOC-43 | Moyenne | 4 | Des procédures d’installation, d’exploitation et de test sont inapplicables ou incomplètes telles qu’écrites : clé de chiffrement, fournisseur d’identité local, tests de bout en bout |
| AUD-DOC-44 | Moyenne | 5 | Des fiches de spécification présentent comme absent, à faire ou ouvert ce qui est livré ou tranché |
| AUD-DOC-46 | Moyenne | 4 | arc42, ses diagrammes et le dossier qualité décrivent des comportements, des éléments ou un état de livraison que le code dément |
| AUD-DOC-47 | Moyenne | 5 | Des fiches de spécification décrivent un comportement que le code ne suit plus, dont la mention IA par MCP |
| AUD-DOC-45 | Faible | 4 | Des ADR acceptés gardent des notes de conséquences, de validation ou de traçabilité dépassées |
| AUD-DOC-48 | Faible | 5 | Des preuves de test et des matrices de traçabilité citent des méthodes ou des classes absentes ou déplacées |
| AUD-DOC-49 | Faible | 5 | Des inventaires et des listes de contrôles sont incomplets ou faux (interfaces sortantes, diagrammes, contrôles de la CI et de verifier-docs) |
| AUD-DOC-50 | Faible | 3 | Les documents des quatre changements actifs gardent « à écrire », des statuts « Proposé » et des tests cités dans des classes qui ne les portent pas |

## Constats non rejoués

Les 206 constats ci-dessous n'ont pas été rejoués le 03/12 : ils gardent leur statut et leur dernier verdict daté.

| ID | Sévérité | Statut conservé |
|---|---|---|
| AUD-ARC-02 | Élevée | Fermé |
| AUD-QUA-01 | Élevée | Fermé avec réserve |
| AUD-QUA-02 | Élevée | Fermé avec réserve |
| AUD-QUA-20 | Élevée | Fermé avec réserve |
| AUD-SEC-34 | Élevée | Fermé avec réserve |
| AUD-TST-01 | Élevée | Fermé avec réserve |
| AUD-DEP-01 | Élevée | Fermé avec réserve |
| AUD-DEP-21 | Élevée | Fermé avec réserve |
| AUD-DEP-24 | Élevée | Fermé avec réserve |
| AUD-DEP-29 | Élevée | Fermé avec réserve |
| AUD-DEP-35 | Élevée | Fermé avec réserve |
| AUD-ARC-04 | Moyenne | Fermé |
| AUD-ARC-05 | Moyenne | Fermé avec réserve |
| AUD-ARC-22 | Moyenne | Fermé |
| AUD-QUA-04 | Moyenne | Fermé avec réserve |
| AUD-QUA-17 | Moyenne | Fermé avec réserve |
| AUD-QUA-24 | Moyenne | Fermé avec réserve |
| AUD-QUA-25 | Moyenne | Fermé avec réserve |
| AUD-QUA-26 | Moyenne | Fermé |
| AUD-QUA-31 | Moyenne | Ouvert |
| AUD-SEC-01 | Moyenne | Fermé avec réserve |
| AUD-SEC-03 | Moyenne | Fermé avec réserve |
| AUD-SEC-05 | Moyenne | Fermé avec réserve |
| AUD-SEC-22 | Moyenne | Fermé avec réserve |
| AUD-SEC-29 | Moyenne | Fermé avec réserve |
| AUD-SEC-30 | Moyenne | Fermé avec réserve |
| AUD-SEC-33 | Moyenne | Fermé avec réserve |
| AUD-SEC-35 | Moyenne | Fermé avec réserve |
| AUD-TST-05 | Moyenne | Fermé avec réserve |
| AUD-TST-34 | Moyenne | Ouvert |
| AUD-PER-01 | Moyenne | Fermé avec réserve |
| AUD-PER-03 | Moyenne | Fermé |
| AUD-PER-04 | Moyenne | Fermé avec réserve |
| AUD-PER-06 | Moyenne | Fermé avec réserve |
| AUD-PER-18 | Moyenne | Fermé avec réserve |
| AUD-PER-25 | Moyenne | Fermé |
| AUD-PER-31 | Moyenne | Fermé avec réserve |
| AUD-PER-39 | Moyenne | Ouvert |
| AUD-DEP-07 | Moyenne | Fermé avec réserve |
| AUD-DEP-25 | Moyenne | Fermé avec réserve |
| AUD-DEP-30 | Moyenne | Fermé avec réserve |
| AUD-ARC-06 | Faible | Fermé avec réserve |
| AUD-ARC-07 | Faible | Fermé avec réserve |
| AUD-ARC-09 | Faible | Fermé avec réserve |
| AUD-ARC-10 | Faible | Fermé avec réserve |
| AUD-ARC-11 | Faible | Fermé |
| AUD-ARC-12 | Faible | Fermé avec réserve |
| AUD-ARC-14 | Faible | Fermé avec réserve |
| AUD-ARC-15 | Faible | Décision documentée |
| AUD-ARC-19 | Faible | Fermé avec réserve |
| AUD-ARC-25 | Faible | Fermé |
| AUD-ARC-27 | Faible | Ouvert |
| AUD-QUA-06 | Faible | Fermé avec réserve |
| AUD-QUA-08 | Faible | Fermé avec réserve |
| AUD-QUA-09 | Faible | Fermé avec réserve |
| AUD-QUA-10 | Faible | Fermé avec réserve |
| AUD-QUA-11 | Faible | Fermé avec réserve |
| AUD-QUA-18 | Faible | Fermé avec réserve |
| AUD-QUA-19 | Faible | Fermé |
| AUD-QUA-23 | Faible | Fermé avec réserve |
| AUD-QUA-27 | Faible | Fermé avec réserve |
| AUD-QUA-28 | Faible | Fermé avec réserve |
| AUD-QUA-29 | Faible | Fermé avec réserve |
| AUD-QUA-32 | Faible | Ouvert |
| AUD-QUA-33 | Faible | Ouvert |
| AUD-QUA-34 | Faible | Ouvert |
| AUD-QUA-35 | Faible | Ouvert |
| AUD-SEC-04 | Faible | Fermé |
| AUD-SEC-06 | Faible | Fermé avec réserve |
| AUD-SEC-07 | Faible | Fermé avec réserve |
| AUD-SEC-09 | Faible | Fermé |
| AUD-SEC-23 | Faible | Fermé |
| AUD-SEC-24 | Faible | Fermé |
| AUD-SEC-25 | Faible | Fermé avec réserve |
| AUD-SEC-36 | Faible | Fermé |
| AUD-SEC-37 | Faible | Fermé avec réserve |
| AUD-TST-02 | Faible | Fermé avec réserve |
| AUD-TST-03 | Faible | Fermé avec réserve |
| AUD-TST-04 | Faible | Fermé avec réserve |
| AUD-TST-06 | Faible | Fermé avec réserve |
| AUD-TST-08 | Faible | Fermé avec réserve |
| AUD-TST-09 | Faible | Fermé avec réserve |
| AUD-TST-10 | Faible | Fermé |
| AUD-TST-12 | Faible | Fermé avec réserve |
| AUD-TST-19 | Faible | Fermé avec réserve |
| AUD-TST-20 | Faible | Fermé avec réserve |
| AUD-TST-23 | Faible | Fermé avec réserve |
| AUD-TST-25 | Faible | Fermé |
| AUD-TST-26 | Faible | Fermé avec réserve |
| AUD-TST-32 | Faible | Fermé |
| AUD-TST-36 | Faible | Ouvert |
| AUD-PER-02 | Faible | Fermé avec réserve |
| AUD-PER-05 | Faible | Fermé |
| AUD-PER-07 | Faible | Fermé avec réserve |
| AUD-PER-09 | Faible | Fermé avec réserve |
| AUD-PER-10 | Faible | Fermé |
| AUD-PER-11 | Faible | Fermé avec réserve |
| AUD-PER-12 | Faible | Fermé avec réserve |
| AUD-PER-13 | Faible | Fermé |
| AUD-PER-19 | Faible | Fermé |
| AUD-PER-20 | Faible | Fermé avec réserve |
| AUD-PER-26 | Faible | Fermé |
| AUD-PER-27 | Faible | Fermé avec réserve |
| AUD-PER-28 | Faible | Fermé avec réserve |
| AUD-PER-29 | Faible | Fermé |
| AUD-PER-30 | Faible | Fermé avec réserve |
| AUD-PER-32 | Faible | Fermé |
| AUD-PER-33 | Faible | Fermé avec réserve |
| AUD-PER-34 | Faible | Fermé avec réserve |
| AUD-PER-35 | Faible | Fermé avec réserve |
| AUD-PER-37 | Faible | Partiel |
| AUD-PER-38 | Faible | Fermé avec réserve |
| AUD-PER-40 | Faible | Ouvert |
| AUD-PER-41 | Faible | Ouvert |
| AUD-DEP-03 | Faible | Partiel |
| AUD-DEP-05 | Faible | Fermé avec réserve |
| AUD-DEP-06 | Faible | Décision documentée |
| AUD-DEP-08 | Faible | Fermé avec réserve |
| AUD-DEP-15 | Faible | Décision documentée |
| AUD-DEP-19 | Faible | Fermé |
| AUD-DEP-20 | Faible | Fermé avec réserve |
| AUD-DEP-22 | Faible | Fermé |
| AUD-DEP-27 | Faible | Fermé avec réserve |
| AUD-DEP-31 | Faible | Fermé avec réserve |
| AUD-DEP-32 | Faible | Fermé avec réserve |
| AUD-DEP-36 | Faible | Ouvert |
| AUD-ARC-01 | Info | Info |
| AUD-ARC-08 | Info | Info |
| AUD-ARC-13 | Info | Info |
| AUD-ARC-18 | Info | Info |
| AUD-ARC-24 | Info | Info |
| AUD-ARC-26 | Info | Info |
| AUD-ARC-28 | Info | Info |
| AUD-QUA-14 | Info | Info |
| AUD-QUA-15 | Info | Info |
| AUD-QUA-16 | Info | Info |
| AUD-QUA-30 | Info | Info |
| AUD-QUA-36 | Info | Info |
| AUD-QUA-37 | Info | Info |
| AUD-SEC-10 | Info | Info |
| AUD-SEC-11 | Info | Info |
| AUD-SEC-12 | Info | Info |
| AUD-SEC-13 | Info | Info |
| AUD-SEC-14 | Info | Info |
| AUD-SEC-15 | Info | Info |
| AUD-SEC-16 | Info | Info |
| AUD-SEC-17 | Info | Info |
| AUD-SEC-18 | Info | Info |
| AUD-SEC-19 | Info | Info |
| AUD-SEC-20 | Info | Info |
| AUD-SEC-21 | Info | Info |
| AUD-SEC-26 | Info | Info |
| AUD-SEC-27 | Info | Info |
| AUD-SEC-28 | Info | Info |
| AUD-SEC-32 | Info | Info |
| AUD-SEC-38 | Info | Info |
| AUD-SEC-39 | Info | Info |
| AUD-TST-13 | Info | Info |
| AUD-TST-14 | Info | Info |
| AUD-TST-15 | Info | Info |
| AUD-TST-16 | Info | Info |
| AUD-TST-17 | Info | Info |
| AUD-TST-18 | Info | Info |
| AUD-TST-21 | Info | Info |
| AUD-TST-22 | Info | Info |
| AUD-TST-27 | Info | Info |
| AUD-TST-31 | Info | Info |
| AUD-TST-33 | Info | Info |
| AUD-PER-14 | Info | Info |
| AUD-PER-15 | Info | Info |
| AUD-PER-16 | Info | Info |
| AUD-PER-17 | Info | Info |
| AUD-PER-23 | Info | Info |
| AUD-PER-24 | Info | Info |
| AUD-PER-36 | Info | Info |
| AUD-DEP-11 | Info | Info |
| AUD-DEP-12 | Info | Info |
| AUD-DEP-13 | Info | Info |
| AUD-DEP-16 | Info | Info |
| AUD-DEP-17 | Info | Info |
| AUD-DEP-18 | Info | Info |
| AUD-DEP-23 | Info | Info |
| AUD-DEP-28 | Info | Info |
| AUD-DEP-34 | Info | Info |
| AUD-DOC-02 | Moyenne | Fermé avec réserve |
| AUD-DOC-03 | Moyenne | Fermé avec réserve |
| AUD-DOC-04 | Moyenne | Fermé avec réserve |
| AUD-DOC-05 | Faible | Fermé avec réserve |
| AUD-DOC-06 | Faible | Fermé avec réserve |
| AUD-DOC-10 | Faible | Fermé avec réserve |
| AUD-DOC-11 | Faible | Fermé avec réserve |
| AUD-DOC-23 | Faible | Fermé |
| AUD-DOC-24 | Faible | Fermé avec réserve |
| AUD-DOC-25 | Faible | Fermé |
| AUD-DOC-27 | Faible | Fermé |
| AUD-DOC-28 | Faible | Fermé |
| AUD-DOC-29 | Faible | Fermé |
| AUD-DOC-31 | Faible | Fermé |
| AUD-DOC-32 | Faible | Fermé |
| AUD-DOC-13 | Info | Info |
| AUD-DOC-14 | Info | Info |
| AUD-DOC-15 | Info | Info |
| AUD-DOC-16 | Info | Info |
| AUD-DOC-17 | Info | Info |
| AUD-DOC-18 | Info | Info |
| AUD-DOC-40 | Info | Info |
