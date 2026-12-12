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
| IAG-08 | D3, D4, D5, D6 | aucun |

## Objectifs et non-objectifs

**Objectifs :**
- Une sortie trop longue s'arrête à la borne et se rejette vite, au lieu d'occuper le modèle jusqu'au délai.
- Un résumé en anglais, en écriture non latine ou recopié de l'entrée n'est jamais diffusé ; les consignes réduisent le risque de recommandation inventée.

**Non-objectifs :**
- Prouver la fidélité d'un résumé : aucun contrôle déterministe ne la vérifie.
- Détecter toutes les langues : le contrôle écarte les écritures non latines, l'anglais et le texte sans marque de français, mais ne distingue pas le français d'une autre langue à l'alphabet latin.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `ai-gateway` — `BornesSortieIa` | lit la borne de chaque tâche, refuse le démarrage sur une borne non positive | connaître le format d'Ollama | nouveau |
| `ai-gateway` — `PasserelleIa` | transmet la borne de la tâche dans la requête | connaître le format d'Ollama | modifié |
| `ai-gateway` — `ProductionResumes` | diffère d'un jour la clé d'un résumé de veille dont la sortie est rejetée | redemander une sortie rejetée au délai d'une panne | modifié |
| `ai-gateway` — `FournisseurModele.Requete` | porte la borne `jetonsSortieMax` | — | modifié |
| `ai-gateway.ollama` — `FournisseurOllama` | envoie `options.num_predict`, journalise une génération arrêtée à la borne (`done_reason` « length ») | réparer ou compléter une sortie coupée | modifié |
| `ai-gateway` — `ValidationSortie`, `LangueSortie`, `CopieEntree` | rejette un champ texte hors alphabet latin, en anglais, sans marque de français ou recopié de l'entrée | juger la fidélité | modifié, nouveau |
| `ai-gateway` — `RegistrePrompts` | consignes de résumé renforcées, version 3 de trois prompts | changer les autres prompts | modifié |

## Décisions

- **D1 — Borne configurable, globale et par tâche.** [DÉCISION de ce changement ; valeur et absence de variable : [DÉCISION — porteur du projet, 2026-12-11], Q-1 et Q-2 de la proposition] `argos.ia.jetons-sortie-max` (400), remplaçable par `argos.ia.jetons-sortie-max.<tâche>`, sur le modèle de `argos.ia.modele` et `argos.ia.modeles.<tâche>`. 400 jetons couvrent la plus longue sortie admise (champ texte de 800 caractères, environ 250 jetons, et l'enveloppe JSON) ; au débit observé à la recette (plus de 900 jetons en 60 s, soit environ 15 jetons par seconde), la borne s'atteint en une trentaine de secondes, sous `argos.ia.delai`. Ollama lit une valeur négative comme « sans limite » : une borne nulle ou négative empêche le démarrage (`BornesSortieIa#verifierAuDemarrage`). La propriété n'a pas de variable `ARGOS_*` dédiée, comme `argos.ia.taille-max-entree` (Q-2 de la proposition).
- **D2 — Sortie coupée : `SORTIE_INVALIDE`, sans issue nouvelle.** [DÉCISION de ce changement] Le schéma JSON contraint la génération : une sortie coupée à la borne est un JSON inachevé, que `ValidationSortie` rejette. Aucune issue `TRONQUEE` n'est ajoutée : elle exigerait une migration de la contrainte de `ia_appel.issue` et un changement des métriques, sans décision différente pour l'appelant. Le journal applicatif nomme la coupure.
- **D3 — Prompts de résumé en version 3.** [DÉCISION de ce changement] Un bloc `REGLES_RESUME` s'ajoute aux prompts `resume-alerte`, `resume-actualite` et `resume-avis` : traduire en français, reprendre tels quels les noms et identifiants, ne rapporter que ce que disent les données, aucune recommandation ajoutée, aucun sens retourné. `resume-avis` ne demande la mesure recommandée que si l'extrait en indique une. Les quatre autres prompts restent en version 1. Conséquence : les résumés de veille conservés en versions 1 et 2 ne sont plus lus et sont reproduits en version 3 à la consultation suivante, dans le sous-budget `argos.ia.resumes.quota-jour`.
- **D4 — Contrôle de langue heuristique, sur tout champ texte.** [DÉCISION de ce changement] `LangueSortie` compte des marqueurs propres à chaque langue (mots outils et verbes courants, formes élidées françaises), hors passages cités entre « », “ ”, guillemets droits ou accents graves et hors identifiants qui mêlent lettres et autres signes (`is-glob`, `node:fs`), et rejette un texte qui compte au moins trois marqueurs anglais et plus de marqueurs anglais que français. Il s'applique à tout champ `TEXTE` de toutes les tâches, puisque la consigne commune exige le français partout, sans changer l'empreinte des prompts. Limites assumées et testées : une phrase anglaise de moins de trois marqueurs et de moins de six mots passe ; le contrôle ne juge ni la traduction ni la fidélité. D6 complète ce contrôle. Option écartée : une bibliothèque de détection de langue, dépendance de plus pour un besoin à deux langues.
- **D5 — Sortie rejetée : nouvel essai après un jour.** [DÉCISION — porteur du projet, 2026-12-11, Q-3 de la proposition] À température nulle, la même entrée redonne la même sortie : une sortie rejetée (`SORTIE_INVALIDE` : schéma, borne, langue) redemandée toutes les quinze minutes userait le sous-budget `argos.ia.resumes.quota-jour` sans chance d'aboutir. `ProductionResumes` diffère donc une telle clé de `argos.ia.resumes.nouvel-essai-sortie-invalide` (PT24H) ; les pannes, refus de classe et refus de quota gardent `argos.ia.resumes.nouvel-essai` (PT15M). Comme les autres reports, celui-ci vit en mémoire (1 000 clés au plus) et se perd au redémarrage. Option écartée : un nombre d'essais borné par clé, qui exigerait un état conservé en base.
- **D6 — Français positif, alphabet latin, copie refusée ; version 3 des prompts.** [DÉCISION de ce changement, constat de la recette R-10 du 2026-12-11] Des résumés en chinois, sans marqueur anglais, et des résumés qui recopient le titre anglais, sous le seuil de trois marqueurs, passent le contrôle de D4. `LangueSortie.nonAnglais`, appliqué à tout champ `TEXTE`, rejette d'abord toute lettre d'une écriture autre que latine, citée ou non, sans seuil, sauf les lettres grecques (µs, Ω), puis applique D4. Pour le seul champ `resume` (résumés d'alerte, d'actualité, d'avis et fiche réglementaire), `LangueSortie.francais` exige de plus au moins un marqueur français hors passages cités dans un texte d'au moins six mots (D7), passages cités compris, ce qui rejette aussi un texte entièrement cité ; la liste des marqueurs couvre prépositions, conjonctions et pronoms propres au français, pour qu'un résumé nominal (« X corrigé dans Y, versions antérieures touchées ») passe. `CopieEntree` rejette, pour le même champ, une sortie d'au moins quatre mots dont 80 % des suites de trois mots figurent, à la casse, aux accents composés ou décomposés et à la ponctuation près, dans une même entrée (titre ou extrait) ; `PasserelleIa` lui transmet les entrées filtrées. Les justifications des autres tâches ne subissent ni le minimum de français ni le refus de copie : une justification nominale ou qui reprend un libellé de la liste proposée reste admise. Les consignes `REGLES_RESUME` ajoutent « ne recopie pas le titre » et « uniquement l'alphabet latin » : les consignes changent, donc les prompts de résumé passent en version 3. Voie retenue pour les résumés déjà conservés : la clé comprend la version du prompt, les résumés de version 2 (chinois, copies) ne sont plus lus et chaque élément reçoit un résumé de version 3 à sa prochaine consultation, dans le sous-budget `argos.ia.resumes.quota-jour` ; aucun code de lecture, de suppression ni de migration n'est ajouté, et la clé de cache garde sa forme (nature, élément, version). Les quinze résumés de version 2 de l'installation du porteur sont régénérés, y compris ceux que le contrôle admet. Options écartées : écarter à la lecture les seuls résumés rejetés par le contrôle (une lecture sous RLS de plus, une suppression ou un remplacement de ligne que la table interdit à `argos_app`, et un code de plus à tester), une bibliothèque de détection de langue (dépendance de plus). La borne de 400 jetons, `SORTIE_INVALIDE` et PT24H ne changent pas (décisions du porteur).
- **D7 — Seuil de six mots, étiquettes des entrées retirées ; version 4 des prompts.** [DÉCISION — porteur du projet, 2026-12-12, constat de la recette R-10] Un titre anglais reformulé de sept mots comptés, sans mot outil, est diffusé sous un seuil de huit mots : `LangueSortie.francais` exige un marqueur français à partir de six mots. Un résumé qui commence par « Titre : » recopie la forme des entrées : `ValidationSortie` retire cette étiquette et les « Texte : » qui suivent avant les contrôles, et garde le texte. Les consignes `REGLES_RESUME` demandent des phrases sans étiquette, et les prompts de résumé passent en version 4 : les résumés conservés en version 3 ne sont plus lus. Option écartée : rejeter la sortie à étiquettes, qui perdrait un résumé français correct et consommerait le sous-budget du jour.

## Traitements et interactions

Non applicable — l'ordre des contrôles de `PasserelleIa#demander` (DC-1 du changement archivé `encadrer-appels-ia`) ne change pas : la borne voyage dans la requête et le contrôle de langue s'ajoute à la validation existante.

## États et transitions

Non applicable — aucun cycle de vie introduit ni modifié.

## Contrats d'interface

- API REST et MCP : inchangés.
- Requête à Ollama (`POST /api/chat`) : `options` porte `num_predict` en plus de `temperature`.

## Persistance et intégrité

Aucune migration. Au démarrage, `RegistrePrompts` inscrit dans `ia_prompt` l'empreinte de la version 3 des trois prompts de résumé.

## Transactions, concurrence et idempotence

Non applicable — inchangées ; la clé d'idempotence d'un résumé de veille inclut déjà la version du prompt.

## Sécurité et isolation

Aucun changement de droit ni de classification. La borne limite le calcul qu'un contenu externe piégé peut obtenir du modèle.

## Gestion des erreurs et reprise

- Borne non positive : `IllegalStateException` au démarrage, message nommant la tâche.
- Sortie coupée, hors alphabet latin, en anglais ou recopiée : `SORTIE_INVALIDE`, l'élément garde ses faits seuls ; le résumé de veille en échec se redemande après `argos.ia.resumes.nouvel-essai` (IAG-06).

## Observabilité

`argos_ia_appels_total{tache, issue="SORTIE_INVALIDE"}` compte les sorties rejetées ; le journal applicatif écrit « sortie du modèle … coupée à la borne de N jetons » (niveau INFO) et « sortie de modèle qui n'est pas du français en alphabet latin : rejetée » ou « sortie de modèle qui recopie une entrée : rejetée » (niveau DEBUG), sans le texte du modèle.

## Risques et compromis

- L'alphabet et l'anglais se contrôlent dans tout champ texte, donc aussi pour les prompts restés en version 1 (`analyse-correlation`, `fiche-reglementaire`, `domaine-reglementaire`, `suggestion-standard`) : une justification en écriture étrangère ou en anglais devient `SORTIE_INVALIDE`, sans diffusion ni perte de données. Le minimum de français et le refus de copie ne s'appliquent qu'au champ `resume`.
- Faux rejet d'un résumé français très chargé de termes anglais hors guillemets, ou d'un résumé français de six mots ou plus sans aucun marqueur français : l'élément garde ses faits seuls et se redemande après un jour ; la recette dira si les seuils conviennent.
- Borne trop basse pour un autre modèle plus bavard : réglable par tâche sans livraison.

## Plan de migration et retour arrière

Aucune migration. Retour arrière : revenir au code précédent ; les lignes `ia_prompt` de version 3 restent sans effet, les résumés de version 2, y compris ceux qui sont en chinois ou recopiés, redeviennent lisibles.
