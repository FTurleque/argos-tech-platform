# Audit technique d'ARGOS — 14/12/2026

**Base** c37b73dc (précédente : 5be2c83, 05/12) ; relecture complète à 9d2c222f (996 commits et 1 269 fichiers plus tard), puis 14 commits relus à part sans constat. **Périmètre** : profil complet, 7 axes ; les 41 constats restants du 05/12 rejoués ; delta audité ; aucun code applicatif modifié.

**15 constats restent à traiter sur 264** : 0 Critique, 0 Élevée, 2 Moyennes, 13 Faibles.

## Bilan

Le travail du mainteneur a soldé le stock : sur les 41 constats à traiter le 05/12, 41 sont fermés (37 sans réserve, 4 avec réserve), aucun n'est partiel ou ouvert. Le delta de 996 commits ajoute 15 constats, tous à traiter : deux Moyennes, la duplication des trois clients de sources externes (AUD-QUA-42) et les inventaires d'interfaces sortantes de la documentation (AUD-DOC-54), et treize Faibles. Le graphe de dépendances reste sans cycle ni violation (23 modules, 111 arêtes) et npm audit ne signale aucune vulnérabilité sur argos-ui, argos-desktop et e2e.

## Notes par axe

| Axe | 05/12 | 14/12 | Calcul |
|---|---|---|---|
| Architecture | 98 | 100 | 100 = 100 |
| Qualité | 76 | 94 | 100 − 4×1 − 1×2 = 94 |
| Sécurité | 96 | 97 | 100 − 1×3 = 97 |
| Tests | 92 | 99 | 100 − 1×1 = 99 |
| Performance | 91 | 97 | 100 − 1×3 = 97 |
| Dépendances | 96 | 99 | 100 − 1×1 = 99 |
| Documentation | 68 | 93 | 100 − 4×1 − 1×3 = 93 |

Barème : 100 − 25 par Critique − 10 par Élevée − 4 par Moyenne − 1 par Faible, sur les constats à traiter.

## Constats majeurs

- **AUD-QUA-42** (Moyenne) : Les trois clients de sources externes du delta (TMDB, MusicBrainz, France Travail) recopient le même squelette : Etat et Erreur identiques ligne à ligne, Sante à 90 %, Client à un tiers
- **AUD-QUA-43** (Faible) : ingestion.francetravail dépend du limiteur d'ingestion.tmdb, et deux classes distinctes portent le nom LimiteurDebit
- **AUD-QUA-44** (Faible) : Plusieurs fichiers du delta sont démesurés : vues Vue de 400 à 600 lignes, services Java de 540 à 670 lignes, méthodes d'analyse XML de plus de 100 lignes
- **AUD-SEC-43** (Faible) : Depuis le correctif d'AUD-SEC-41, le contenu web reçu (jusqu'à 8 Mio) attend la place d'analyse en mémoire : la borne mémoire ne dépend plus que du nombre de comptes et de passages
- **AUD-SEC-44** (Faible) : TMDB et MusicBrainz n'exigent pas https pour leur adresse configurée, contrairement à France Travail : le jeton TMDB peut partir en clair

## Thèmes transverses

- **Le stock du 05/12 est soldé.** Les 41 constats à traiter du 05/12 sont fermés au HEAD, dont l'Élevé de connexion depuis un autre poste (HTTPS exigé hors hôte et message explicite). Le suivi du mainteneur par changements OpenSpec archivés a fermé les constats un par un, preuve de test à l'appui ; quatre fermetures gardent une réserve, faute d'avoir été rejouées de bout en bout.
- **Le suivi d'entités est livré par copier-adapter.** Les trois clients de sources externes recopient le même squelette (Etat et Erreur identiques ligne à ligne). L'un importe le limiteur de l'autre, MusicBrainz n'a pas de plafond de durée et deux sources sur trois n'exigent pas https. Une quatrième source triplerait la dette.
- **Des bornes qui ne tiennent pas compte de l'échelle.** Le contenu web reçu attend en mémoire autant que de comptes, la recherche d'entités relit jusqu'à 5 000 copies pour les filtrer en Java, l'IHM charge ses 22 vues d'un bloc et un test attend 5 s fixes. Aucun n'est exploitable aujourd'hui ; chacun grandit avec l'usage.
- **Les recettes réelles restent à jouer.** Les tests, la CI et la lecture du code ne remplacent pas la connexion depuis un second poste, la restauration sur le NAS et l'installation du desktop sur un poste propre : leur résultat n'est consigné nulle part.
- **La documentation a rattrapé le stock, pas les nouvelles sources.** Les 17 constats documentaires du 05/12 sont fermés et les cinq contrôles du dépôt passent. Les inventaires d'interfaces sortantes omettent encore France Travail, MusicBrainz et TMDB, et les chiffres de synthèse ont un cran de retard.

## Sprints

| Sprint | Titre | Constats | Charge |
|---|---|---|---|
| 1 | Socle commun des clients de sources externes | 4 | 1,75 à 6 j |
| 2 | Bornes de charge, parcours et recettes | 7 | 4 à 13 j |
| 3 | Documentation alignée sur le code au HEAD | 4 | 1 à 4 j |

Chemin critique : AUD-QUA-42, AUD-DEP-38. Détail dans `sprints.md`.

## Preuves et angles morts

- Tests serveur : non rejoués : Maven interrompu après 35 classes de test, sans échec (non concluant).
- Preuve serveur : la suite Maven lancée sur le poste s'est arrêtée après 35 classes de test sans échec, sans résultat final (aucun BUILD dans le journal) ; la CI GitHub de c37b73dc n'a pas pu être consultée depuis la session (accès au dépôt en lecture git seulement).
- Aucune exécution Maven, Java ni des suites de tests (serveur, argos-ui, desktop, e2e) : les assertions de tests citées (ContenuVolumineuxTest, tests de gardes) ont été lues, pas exécutées.
- Aucune pile Docker démarrée : compose.yaml, Dockerfile, réseaux ia/telechargement et durcissements lus statiquement, comportement à l'exécution non vérifié.
- Les deux clients API France Travail et la sortie réelle de TMDB/MusicBrainz/France Travail n'ont pas été appelés (aucune clé ni accès) : protections lues dans ClientTmdb, ClientMusicBrainz (entêtes et parsing partiellement), ClientMarcheTravail, ParametresMarcheTravail ; le motif d'échappement Lucene de MusicBrainz et LecteurTmdb/LecteurMusicBrainz/LecteurMarcheTravail (lecture défensive des JSON) n'ont pas été relus ligne à ligne.
- Autorisation par appelant : EntitesResource, RessourceLimiteeParCompte, la politique d'authentification globale (application.properties:636-637) et la structure RLS/migrations ont été lues ; SujetsResource, BarometresResource, ActualitesResource, PreferencesResource, InvitationsResource, VeilleProfilsResource et les services de SuiviDes* n'ont pas été relus en entier (pas de test d'isolation entre comptes rejoué).
- Migrations V35 à V59 : en-têtes, politiques RLS, fonctions SECURITY DEFINER (search_path figé, EXECUTE retiré à PUBLIC, V43:297-304, V51:116-119) et droits vérifiés par recherche ciblée ; le corps SQL complet de V44, V45, V49 à V59 n'a pas été relu. Aucune concaténation SQL dynamique par entrée utilisateur repérée par recherche (les concaténations trouvées portent sur des constantes de colonnes : RegistreEntites.java:69, SourcesProfil.java:172-176, SourcesWeb.java:178-184, SubscriptionService.java:350).
- Aucun build, test Maven, Vitest, Playwright ni mvn exécuté (consigne) : tous les statuts Fermé reposent sur la lecture du code, des commits et des tests présents, pas sur leur exécution.
- Volume réel des bundles (dist/) non mesuré : npm run build non lancé.
- Index des tables de V43, V44, V51 : 17, 2 et 4 PK/index comptés, mais la couverture de chaque FK (entite_*, rome_metier) n'a pas été vérifiée colonne par colonne ; seul IndexClesEtrangeresPurgeesTest (générique sur les tables purgées) la garde.
- LecteurTmdb (357 l.) et LecteurMusicBrainz (283 l.) ne sont nommés par aucun test ; ClientTmdbTest et ClientMusicBrainzTest les traversent probablement, non vérifié. De même ~48 classes ajoutées ne sont citées par leur nom dans aucun test (ressources REST testées par URL : BarometresResourceTest, EntitesResourceTest ; non exhaustif). Aucune mesure de couverture au niveau ligne lue (scripts/verifier-couverture-modules.mjs non relu).
- N+1 : balayage statique des boucles du delta avec lecture/écriture JDBC ou appel distant (22 occurrences relevées) ; seules les boucles de collecte distantes ont été relues (CollecteMusique, PassageCollecte). CollecteEntites.java:152-157 (stock.enregistrer par média) et emploi/CollecteIndicateurs.java:178-180 (appel distant par couple ROME x territoire) non relues en détail.
- Rejeu de 150 passages par échantillon : une vérification sur la présence ou l'absence de la formulation citée et sur le texte voisin, pas une relecture exhaustive du code pour chaque phrase (ex. AUD-DOC-44 abonnements-veille:109 et recherche-veille:116, AUD-DOC-46 06:24,34,255,388).
- Liens et ancres : contrôle par script maison (slug GitHub approché) ; 11 signalements résiduels examinés à la main = faux positifs (titres à lien, « ? » final, guillemets, gabarit openspec/schemas).
- Citations Classe#méthode : existence du nom de méthode dans une classe de même nom, sans vérifier qu'il s'agit d'une méthode de test ni de la bonne classe en cas d'homonymes (deux CorrelationTest).
- Rendu Mermaid non rejoué (--rendu exige mmdc, rien installé).

## Contenu du dossier

`findings.md`, `findings.json`, `sprints.md`, `sprints-meta.json`, `plan-action.md`, `architecture.md`, `tableau-de-bord.html` (autonome, à ouvrir dans un navigateur).
