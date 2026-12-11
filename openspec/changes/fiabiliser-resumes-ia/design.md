# Conception : fiabiliser les résumés produits par l'IA

**Niveau de conception** : allégée — un seul composant (`ai-gateway`), aucun contrat REST ni MCP, aucun schéma de base ne change.

## Contexte technique

- [EXISTANT] `FournisseurOllama#executer` envoie `POST /api/chat` avec `options.temperature = 0` et le schéma JSON de la tâche (`format`), sans borne de sortie ; l'appel est borné en durée par `argos.ia.delai` (PT60S).
- [EXISTANT] `PasserelleIa#demander` valide la sortie par `ValidationSortie` (IAG-04) : objet JSON, champs obligatoires, types et longueurs ; une sortie non conforme donne `SORTIE_INVALIDE`.
- [EXISTANT] `RegistrePrompts` publie un prompt versionné par tâche ; un texte modifié sans nouvelle version empêche le démarrage (`RegistrePrompts#verifier`). Les consignes communes (`REGLES_COMMUNES`) exigent déjà une réponse en français.
- [EXISTANT] Les résumés de veille sont conservés dans `ia_resume` sous la clé (nature, élément, version du prompt) (`ResumesConserves`, `CleResume`).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| IAG-07 | D1, D2 | aucun |
| IAG-08 | D3, D4, D5 | aucun |

## Objectifs et non-objectifs

**Objectifs :**
- Une sortie trop longue s'arrête à la borne et se rejette vite, au lieu d'occuper le modèle jusqu'au délai.
- Un résumé en anglais n'est jamais diffusé ; les consignes réduisent le risque de recommandation inventée.

**Non-objectifs :**
- Prouver la fidélité d'un résumé : aucun contrôle déterministe ne la vérifie.
- Détecter toutes les langues : le contrôle ne distingue que l'anglais du français, les deux langues des sources et des consignes.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `ai-gateway` — `BornesSortieIa` | lit la borne de chaque tâche, refuse le démarrage sur une borne non positive | connaître le format d'Ollama | nouveau |
| `ai-gateway` — `PasserelleIa` | transmet la borne de la tâche dans la requête | connaître le format d'Ollama | modifié |
| `ai-gateway` — `ProductionResumes` | diffère d'un jour la clé d'un résumé de veille dont la sortie est rejetée | redemander une sortie rejetée au délai d'une panne | modifié |
| `ai-gateway` — `FournisseurModele.Requete` | porte la borne `jetonsSortieMax` | — | modifié |
| `ai-gateway.ollama` — `FournisseurOllama` | envoie `options.num_predict`, journalise une génération arrêtée à la borne (`done_reason` « length ») | réparer ou compléter une sortie coupée | modifié |
| `ai-gateway` — `ValidationSortie`, `LangueSortie` | rejette un champ texte rédigé pour l'essentiel en anglais | juger la fidélité | modifié, nouveau |
| `ai-gateway` — `RegistrePrompts` | consignes de résumé renforcées, version 2 de trois prompts | changer les autres prompts | modifié |

## Décisions

- **D1 — Borne configurable, globale et par tâche.** [DÉCISION de ce changement ; valeur et absence de variable : [DÉCISION — porteur du projet, 2026-12-11], Q-1 et Q-2 de la proposition] `argos.ia.jetons-sortie-max` (400), remplaçable par `argos.ia.jetons-sortie-max.<tâche>`, sur le modèle de `argos.ia.modele` et `argos.ia.modeles.<tâche>`. 400 jetons couvrent la plus longue sortie admise (champ texte de 800 caractères, environ 250 jetons, et l'enveloppe JSON) ; au débit observé à la recette (plus de 900 jetons en 60 s, soit environ 15 jetons par seconde), la borne s'atteint en une trentaine de secondes, sous `argos.ia.delai`. Ollama lit une valeur négative comme « sans limite » : une borne nulle ou négative empêche le démarrage (`BornesSortieIa#verifierAuDemarrage`). La propriété n'a pas de variable `ARGOS_*` dédiée, comme `argos.ia.taille-max-entree` (Q-2 de la proposition).
- **D2 — Sortie coupée : `SORTIE_INVALIDE`, sans issue nouvelle.** [DÉCISION de ce changement] Le schéma JSON contraint la génération : une sortie coupée à la borne est un JSON inachevé, que `ValidationSortie` rejette. Aucune issue `TRONQUEE` n'est ajoutée : elle exigerait une migration de la contrainte de `ia_appel.issue` et un changement des métriques, sans décision différente pour l'appelant. Le journal applicatif nomme la coupure.
- **D3 — Prompts de résumé en version 2.** [DÉCISION de ce changement] Un bloc `REGLES_RESUME` s'ajoute aux prompts `resume-alerte`, `resume-actualite` et `resume-avis` : traduire en français, reprendre tels quels les noms et identifiants, ne rapporter que ce que disent les données, aucune recommandation ajoutée, aucun sens retourné. `resume-avis` ne demande la mesure recommandée que si l'extrait en indique une. Les quatre autres prompts restent en version 1. Conséquence : les résumés de veille conservés en version 1 ne sont plus lus et sont reproduits en version 2 à la consultation suivante, dans le sous-budget `argos.ia.resumes.quota-jour`.
- **D4 — Contrôle de langue heuristique, sur tout champ texte.** [DÉCISION de ce changement] `LangueSortie` compte des marqueurs propres à chaque langue (mots outils et verbes courants, formes élidées françaises), hors passages cités entre « », “ ”, guillemets droits ou accents graves et hors identifiants qui mêlent lettres et autres signes (`is-glob`, `node:fs`), et rejette un texte qui compte au moins trois marqueurs anglais et plus de marqueurs anglais que français. Il s'applique à tout champ `TEXTE` de toutes les tâches, puisque la consigne commune exige le français partout, sans changer l'empreinte des prompts. Limites assumées et testées : une phrase anglaise de moins de trois marqueurs, ou entièrement citée, passe ; le contrôle ne juge ni la traduction ni la fidélité. Option écartée : une bibliothèque de détection de langue, dépendance de plus pour un besoin à deux langues.
- **D5 — Sortie rejetée : nouvel essai après un jour.** [DÉCISION — porteur du projet, 2026-12-11, Q-3 de la proposition] À température nulle, la même entrée redonne la même sortie : une sortie rejetée (`SORTIE_INVALIDE` : schéma, borne, langue) redemandée toutes les quinze minutes userait le sous-budget `argos.ia.resumes.quota-jour` sans chance d'aboutir. `ProductionResumes` diffère donc une telle clé de `argos.ia.resumes.nouvel-essai-sortie-invalide` (PT24H) ; les pannes, refus de classe et refus de quota gardent `argos.ia.resumes.nouvel-essai` (PT15M). Comme les autres reports, celui-ci vit en mémoire (1 000 clés au plus) et se perd au redémarrage. Option écartée : un nombre d'essais borné par clé, qui exigerait un état conservé en base.

## Traitements et interactions

Non applicable — l'ordre des contrôles de `PasserelleIa#demander` (DC-1 du changement archivé `encadrer-appels-ia`) ne change pas : la borne voyage dans la requête et le contrôle de langue s'ajoute à la validation existante.

## États et transitions

Non applicable — aucun cycle de vie introduit ni modifié.

## Contrats d'interface

- API REST et MCP : inchangés.
- Requête à Ollama (`POST /api/chat`) : `options` porte `num_predict` en plus de `temperature`.

## Persistance et intégrité

Aucune migration. Au démarrage, `RegistrePrompts` inscrit dans `ia_prompt` l'empreinte de la version 2 des trois prompts de résumé.

## Transactions, concurrence et idempotence

Non applicable — inchangées ; la clé d'idempotence d'un résumé de veille inclut déjà la version du prompt.

## Sécurité et isolation

Aucun changement de droit ni de classification. La borne limite le calcul qu'un contenu externe piégé peut obtenir du modèle.

## Gestion des erreurs et reprise

- Borne non positive : `IllegalStateException` au démarrage, message nommant la tâche.
- Sortie coupée ou en anglais : `SORTIE_INVALIDE`, l'élément garde ses faits seuls ; le résumé de veille en échec se redemande après `argos.ia.resumes.nouvel-essai` (IAG-06).

## Observabilité

`argos_ia_appels_total{tache, issue="SORTIE_INVALIDE"}` compte les sorties rejetées ; le journal applicatif écrit « sortie du modèle … coupée à la borne de N jetons » (niveau INFO) et « sortie de modèle rédigée en anglais : rejetée » (niveau DEBUG), sans le texte du modèle.

## Risques et compromis

- Faux rejet d'un résumé français très chargé de termes anglais hors guillemets : l'élément garde ses faits seuls et se redemande plus tard ; la recette dira si le seuil convient.
- Borne trop basse pour un autre modèle plus bavard : réglable par tâche sans livraison.

## Plan de migration et retour arrière

Aucune migration. Retour arrière : revenir au code précédent ; les lignes `ia_prompt` de version 2 restent sans effet, les résumés de version 1 redeviennent lisibles.
