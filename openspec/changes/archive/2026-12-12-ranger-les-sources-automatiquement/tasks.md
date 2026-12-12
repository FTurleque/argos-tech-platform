# Tâches : ranger automatiquement les sources dans un thème

Migration : V58. Ordre de fusion : après la V57 (`afficher-un-profil-a-la-fois`), car Flyway refuse une migration de numéro inférieur à la dernière appliquée. L'affichage dans « Sources » complète la tâche 3.4 du changement `refondre-navigation-et-pages`.

## 1. Serveur

- [x] 1.1 Relevé de la catégorie déclarée par un flux RSS ou Atom — couvre WEB-11-S2 — vérification : tests du lecteur de flux sur des flux enregistrés
- [x] 1.2 Règle d'attribution pure et nettoyage — couvre WEB-11-S1 à S3 — vérification : test unitaire de la règle
- [x] 1.3 Migration V58 et reprise idempotente — couvre WEB-11-S4 — vérification : test de migration sur une base remplie, reprise rejouée
- [x] 1.4 Provenance mise à jour par le changement et le retrait manuels ; champ `themeAutomatique` — couvre WEB-11-S5 — vérification : `RangementAutomatiqueTest`, `ThemeSourceWebTest` ; `ContratClientIhmTest` passe

## 2. IHM

- [x] 2.1 Thème et provenance dans « Sources » — couvre WEB-11 — vérification : Vitest de `SourcesWebView`

## 3. Documentation

- [x] 3.1 Fiche `veille-rss-web`, arc42 §8.7, guide intégré — vérification : `node scripts/verifier-docs.mjs` passe

## Décisions de l'implémentation (2026-12-12)

| Décision | Motif |
|---|---|
| Provenance à trois états (`A_RANGER`, `AUTOMATIQUE`, `CHOISI`) | un booléen confond une source jamais rangée et un thème retiré à la main (`design.md`, « Persistance et intégrité ») |
| Un flux existant hors de tout sujet est rangé à sa collecte suivante | la reprise n'émet aucune requête de plus et reste sous les bornes de R-19 |
| Une source suivie par un utilisateur est « d'un sujet » par son adresse canonique, même si le catalogue ne la collecte pas | le sujet de la source ne dépend pas de l'état de sa collecte par l'instance |
| Les sources du catalogue prennent aussi le libellé de leur sujet | WEB-11-S1 ; leurs articles rejoignent le thème dans « Actualités » |
| Une catégorie trop longue est refusée, jamais tronquée | WEB-11-S3 |
| « Cinéma et séries » et « Musique » ne sont jamais attribués automatiquement | le filtre d'« Actualités » y rend les éléments des entités suivies : les articles de la source en disparaîtraient ; la saisie manuelle reste admise (question E-Q41, `entites-suivies`) |
| Enregistrer tel quel un thème automatique le rend choisi | l'enregistrement est un geste du propriétaire |

Limite : un thème retiré à la main avant V58 ne se distingue pas d'un thème jamais posé ; la reprise peut ranger cette source une fois.

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| WEB-11 | S1 | Règle d'attribution / DC-1 | 1.2, 1.3 | `RangementTest` : `web11S1LeSujetLEmporteSurLaCategorie`, `premierSujetDansLOrdreAlphabetique`, `sourceReconnueParLAdresseDesSourcesEditoriales` ; `RangementAutomatiqueTest` : `web11S1RepriseDUneSourceDeSujet`, `sourceDuCatalogueRangeeSousSonSujet` ; `SourcesEditorialesDesSujetsTest#articleDUnSujetSuiviRangeSousLeThemeDuSujet` ; `CatalogueSujetsTest#sourceInactiveDesigneeSansEtreCollectee` | passe le 2026-12-12 : CI de la PR FTurleque/argos-tech-platform#287, `mvn clean verify` sous JDK 17 |
| WEB-11 | S2 | Règle d'attribution / DC-1 | 1.1, 1.2 | `LecteursTest` : `web11S2CategorieDuCanalRssRelevee`, `web11S2CategorieDuFluxAtomRelevee` ; `RangementTest#web11S2CategorieDuFlux` ; `RangementAutomatiqueTest` : `web11S2CategorieDuFluxAjoute`, `sourceExistanteRangeeASaCollecteSuivante` | passe le 2026-12-12 : CI de la PR FTurleque/argos-tech-platform#287, `mvn clean verify` sous JDK 17 |
| WEB-11 | S3 | Règle d'attribution / DC-1 ; Sécurité | 1.1, 1.2 | `RangementTest#web11S3CategorieRefusee` ; `NomsDeThemeTest#nomVenuDUnFluxEcarte` ; `LecteursTest#web11S3CategorieHostileSansEffetSurLaLecture` ; `RangementAutomatiqueTest#web11S3CategorieRefuseeAjoutReussi` | passe le 2026-12-12 : CI de la PR FTurleque/argos-tech-platform#287, `mvn clean verify` sous JDK 17 |
| WEB-11 | S4 | Persistance et intégrité ; Gestion des erreurs | 1.3 | `MigrationV58Test` ; `RangementAutomatiqueTest` : `web11S4ChoixManuelConserve`, `retraitManuelConcurrentConserve`, `themeSansProvenanceConserve`, `collecteEnEchecLaisseLaSourceARanger`, `baseIndisponibleNeBloquePasLeDemarrage`, `journalDeLaRepriseSansNomDeSource` | passe le 2026-12-12 : CI de la PR FTurleque/argos-tech-platform#287, `mvn clean verify` sous JDK 17 |
| WEB-11 | S5 | Persistance et intégrité | 1.4, 2.1 | `RangementAutomatiqueTest#web11S5Correction` ; `argos-ui/tests/vues/sources-web.spec.ts` (provenance, WEB-11-S5, WEB-04) ; `argos-ui/tests/sources-web.test.mjs` ; `e2e/tests/actualites-themes.spec.ts` (provenance) | passe le 2026-12-12 : CI de la PR FTurleque/argos-tech-platform#287, `mvn clean verify` sous JDK 17, IHM et E2E sur l'image |

Exécution locale du 2026-12-12, V57 intégrée (`848d9902`) : `mvn clean verify` passe (2806 tests et 4 tests d'intégration, seuils de couverture par module tenus). `CollecteSimultaneeTest` et `CapaciteAnalyseParCompteTest` sont intermittents sur le poste : délai de 5 s dépassé dans deux exécutions complètes sur trois, cause non établie.
