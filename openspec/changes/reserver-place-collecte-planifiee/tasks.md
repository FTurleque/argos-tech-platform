# Tâches : réserver une place de contenu web à la collecte planifiée

<!--
Décision du porteur du projet du 2026-12-16 : une des trois places de contenu web est réservée à la collecte planifiée.
Aucune migration.
-->

## 1. Place réservée (WEB-13)

- [x] 1.1 Écrire d'abord les tests de la place réservée (`signal/analyse/ContenusEnMemoireTest`, `signal/web/ContenusEnMemoireVeilleWebTest`) — couvre WEB-13, WEB-12 — vérification : ils échouent avant 1.2 — preuve : sur le code précédent, `Tests run: 44, Failures: 5` (WEB-12-S1, S2, S5 deux fois, WEB-13-S2) ; les tests unitaires de la place réservée ne compilent pas sans elle
- [x] 1.2 Implémenter les places ouvertes et la place réservée dans `ContenusEnMemoire`, les prendre dans `CollecteWeb`, retirer `ContenusEnMemoireOccupes` et l'arrêt du passage, mettre à jour la description du 503 et `openapi.json` — couvre WEB-13 — vérification : 1.1 passe, tests de non-régression verts — preuve : `Tests run: 147, Failures: 0` (voir « Preuves »)
- [x] 1.3 Refaire la mesure du tas à vingt comptes — couvre WEB-12-S7 — vérification : rapport versionné sous `e2e/resultats/performance/` — preuve : `memoire-contenus-web-2026-12-16-place-reservee.json` : 2 récupérations, 2 ajouts en 201, 18 refus 503, pic majoré à 393 163 152 octets, sans `OutOfMemoryError`

## 2. Documentation durable

- [x] 2.1 Mettre à jour la fiche `veille-rss-web` (DF-WEB-2 compris), le registre des spécifications, arc42 §8 et R-19 — couvre WEB-12, WEB-13 — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : sans erreur ; les deux diagrammes validés par l'outil Mermaid ; l'inventaire des diagrammes est inchangé (aucun ajout durable)

## 3. Vérifications d'intégration

- [x] 3.1 `openspec validate --all --strict`, `node scripts/verifier-docs.mjs`, `node scripts/verifier-nommage.mjs`, `node scripts/verifier-configuration.mjs`, `archgate check` sans erreur — preuve : les six contrôles sans erreur (34 éléments OpenSpec)
- [x] 3.2 `mvn -B -f argos-server/pom.xml clean verify` et `npm --prefix argos-ui test` verts ; relectures serveur, sécurité et non-régression — preuve : `Tests run: 2983, Failures: 0, Errors: 0, Skipped: 2`, PMD et couverture par module passés ; IHM : 700 tests, typage, build et budget passés ; trois relectures sans constat bloquant

## Preuves

Exécutions locales du 2026-12-16, JDK 17, Dev Services (PostgreSQL, Keycloak), délai de démarrage des conteneurs porté à 5 min (`-Dquarkus.devservices.timeout=5M`, poste chargé).

- `ContenusEnMemoireTest` (8), `ContenusEnMemoireVeilleWebTest` (9), `PlacesAnalyseTest` (4), `DemandesParCompteTest` (4), `CapaciteAnalyseParCompteTest` (4), `CollecteSimultaneeTest` (8), `CollecteWebTest` (14), `CollecteEntitesTest` (19), `ProfilArtisteTest` (17), `ContratClientIhmTest` (1), `ListeTestsDockerTest` (2), `MethodesAtteintesEnProductionTest` (2), `ModuleBoundariesTest` (55) : `Tests run: 147, Failures: 0`.

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| WEB-13 | WEB-13-S1 à S3 | D1 à D4 ; DC-1 | 1.1, 1.2 | `signal/web/ContenusEnMemoireVeilleWebTest`, `signal/analyse/ContenusEnMemoireTest` | S2 rouge avant, vert après ; S1 et S3 verts |
| WEB-12 | WEB-12-S1 à S7 | D2, D3 ; DC-1 | 1.1 à 1.3 | `ContenusEnMemoireVeilleWebTest`, `CollecteEntitesTest`, `ProfilArtisteTest`, `MesureMemoireContenusWebTest` | S1, S2, S5 rouges avant, verts après ; S3, S4, S6 verts ; S7 mesurée le 2026-12-16 |

## Workflow follow-up

- Archiver `borner-contenus-web-en-attente` avant ce changement : le `MODIFIED` de WEB-12 porte sur l'exigence qu'il ajoute.
- Archiver uniquement sur demande explicite.
