# Proposition : fiabiliser les résumés produits par l'IA (sortie bornée, français, sans recommandation ajoutée)

## Why — Pourquoi

[EXISTANT — recette R-9 du 2026-12-11, installation du porteur, Ollama et `qwen2.5:1.5b`] Les résumés de « Ma veille » (IAG-06) sont produits, avec trois écarts :

1. **Sortie non bornée (défaut).** Un résumé `resume-avis` a généré plus de 900 jetons jusqu'au délai `argos.ia.delai` (PT60S) : Ollama a répondu 500 à 59,99 s et `ia_appel` a reçu l'issue `INDISPONIBLE`. Les résumés réussis font au plus 60 jetons de sortie. L'adaptateur `FournisseurOllama` n'envoie que `options.temperature` : aucune borne `num_predict`.
2. **Langue.** Un résumé d'avis (glob, option `ignore` contournée) est rédigé en anglais, alors que toutes les consignes exigent le français.
3. **Fidélité.** Un résumé d'avis (Vite, `?vite-wasm-instance`) contient un contresens : « les sources recommandent d'exposer le serveur ». La consigne de `resume-avis` demande de dire « ce que la source recommande », ce qui pousse un petit modèle à produire une recommandation même quand l'extrait n'en donne pas.

[DÉCISION — porteur, 2026-12-11] Ces écarts se traitent dans ce changement, à part de `enrichir-ma-veille`, dont la recette est réussie.

## What Changes — Changements

- Chaque requête au modèle porte une borne de jetons de sortie (`num_predict` d'Ollama), 400 par défaut (`argos.ia.jetons-sortie-max`), remplaçable par tâche (`argos.ia.jetons-sortie-max.<tâche>`). Une borne nulle ou négative empêche le démarrage. Une sortie coupée à la borne n'est plus du JSON conforme : elle est rejetée avec l'issue `SORTIE_INVALIDE`, en quelques secondes au lieu d'attendre le délai.
- Les prompts `resume-alerte`, `resume-actualite` et `resume-avis` passent en version 3 : français imposé même pour une source anglaise, aucune recommandation, aucun conseil ni aucune action absents des données, aucun sens retourné. `resume-avis` ne demande plus la recommandation de la source que si l'extrait en indique une. La version 3 ajoute « ne recopie pas le titre » et « uniquement l'alphabet latin ».
- Un contrôle déterministe de la langue s'ajoute à la validation des sorties (IAG-04) : un champ texte qui contient une lettre hors alphabet latin ou rédigé pour l'essentiel en anglais est rejeté avec l'issue `SORTIE_INVALIDE` ; un résumé d'au moins huit mots sans marqueur français, ou qui recopie l'essentiel d'une entrée, l'est aussi.
- Effet de la version 3 : les résumés conservés sous les versions 1 et 2 (`ia_resume`, clé nature, élément, version du prompt) ne sont plus lus ; chaque élément reçoit un résumé de version 3 à sa prochaine consultation, imputé au sous-budget des résumés de veille. Les lignes de versions 1 et 2 suivent la règle de conservation `resumes-ia` (365 jours). Le champ `methode` du résumé d'une actualité (`POST /api/v1/veille-web/actualites/{id}/resume-ia`) vaut `IA_V3`, comme le décrit son contrat (`IA_V<version>`).
- Un résumé de veille dont la sortie est rejetée n'est redemandé qu'après `argos.ia.resumes.nouvel-essai-sortie-invalide` (un jour), et non après le délai d'une panne : à température nulle, la sortie rejetée se reproduirait à l'identique.
- **Aucune rupture de contrat** : ni le schéma de l'API REST, ni MCP, ni le schéma de base ne changent ; aucune issue nouvelle. Seule la valeur de `methode` suit la version du prompt, ce que son contrat prévoit.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — la capacité `passerelle-ia` porte ces comportements.

### Modified Capabilities — Capacités modifiées

- `passerelle-ia` : ajoute IAG-07 (sortie du modèle bornée) et IAG-08 (résumé en français, sans recommandation ajoutée). IAG-06 est ajoutée par le changement `enrichir-ma-veille` ; elle n'est pas modifiée ici.

## Périmètre

### Inclus

- Adaptateur Ollama, passerelle IA (configuration de la borne, contrôle au démarrage), validation des sorties, registre des prompts.
- Les trois tâches de résumé d'un contenu externe : `resume-alerte`, `resume-actualite`, `resume-avis`.
- Le contrôle de langue, appliqué à tout champ texte de toutes les tâches : la consigne commune « Réponds en français » vaut pour toutes.

### Exclu

- Vérification automatique de la fidélité d'un résumé à sa source : aucun contrôle déterministe raisonnable ne la prouve ; elle reste une consigne au modèle et se juge à la recette.
- Changement de modèle ou de fournisseur (Q-3 du changement `encadrer-appels-ia`).
- Prompts `analyse-correlation`, `fiche-reglementaire`, `domaine-reglementaire` et `suggestion-standard` : aucun écart constaté ; ils gardent leur version 1.
- Variable d'environnement `ARGOS_*` pour la borne : la propriété suffit, comme `argos.ia.taille-max-entree` (voir Q-2).
- Purge anticipée des résumés de versions 1 et 2.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur ayant choisi « faits et résumé » | lit un résumé en français, ou les faits seuls si la sortie est rejetée | [EXIGENCE] IAG-06 |
| Exploitant | règle la borne de sortie si un autre modèle l'exige | [PROPOSITION] |
| Porteur du projet | recette le changement sur son installation | [DÉCISION] porteur, 2026-12-11 |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Sortie de 900 jetons jusqu'au délai, issue `INDISPONIBLE` ; résumés réussis de 60 jetons au plus | [EXISTANT] | recette R-9 du 2026-12-11, `ia_appel` de l'installation du porteur |
| `FournisseurOllama` sans `num_predict` | [EXISTANT] | `argos-server/src/main/java/io/argos/aigateway/ollama/FournisseurOllama.java` ; test `FournisseurOllamaTest#iag07S1SortieBorneeEnJetonsDansLaRequete` en échec avant correction |
| Résumé d'avis en anglais ; contresens sur Vite | [EXISTANT] | recette R-9 du 2026-12-11 |
| Cinq résumés de version 2 en chinois et des copies du titre anglais, que le contrôle de langue admet | [EXISTANT] | recette R-10 du 2026-12-11 |
| Toute sortie en français, sans fait inventé | [EXIGENCE] | `RegistrePrompts.REGLES_COMMUNES` ; IAG-06 (« résumé en français ») |
| Sortie validée par schéma, rejetée sinon | [EXIGENCE] | IAG-04, QS-15, ADR-0029 (Accepté) |
| Prompt modifié : nouvelle version obligatoire | [EXISTANT] | `RegistrePrompts#verifier` |
| Traitement à part de `enrichir-ma-veille` | [DÉCISION] | porteur, 2026-12-11 |

## Écarts constatés

- Code et spécification : IAG-06 promet un résumé en français ; le code ne vérifiait que la forme JSON, pas la langue.
- Code et exploitation : `argos.ia.delai` borne la durée d'un appel, mais rien ne bornait la longueur de la sortie ; la panne tracée (`INDISPONIBLE`) masquait une sortie trop longue.
- Prompt et IAG-06 : « dis ce que la source recommande » invite à produire une recommandation absente de l'extrait.

## Impact

- **Composants** (arc42 §5) : `ai-gateway` (passerelle, adaptateur Ollama, registre des prompts, validation).
- **Contrats d'interface** : aucun changement d'OpenAPI ni de MCP ; requête HTTP vers Ollama enrichie de `options.num_predict`.
- **Données et persistance** : aucune migration ; nouvelles lignes `ia_prompt` (version 3 des trois prompts) inscrites au démarrage ; résumés de versions 1 et 2 non relus.
- **Sécurité, confidentialité, droits** : aucun changement ; la borne réduit le temps de calcul qu'un contenu piégé peut obtenir du modèle.
- **Exploitation et observabilité** : propriétés `argos.ia.jetons-sortie-max` (400) et `argos.ia.resumes.nouvel-essai-sortie-invalide` (PT24H) ; une sortie coupée journalise « sortie du modèle … coupée à la borne » et se compte `SORTIE_INVALIDE` dans `argos_ia_appels_total`.
- **Documentation durable à mettre à jour** : fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md), guide [`synology-et-pc.md`](/docs/deploiement/synology-et-pc.md) (limites des résumés), [`recette-poste.md`](/docs/deploiement/recette-poste.md) (R-10).
- **ADR** : ADR-0029 (Accepté) s'applique sans changement ; aucune décision structurante nouvelle (filtre du skill `adr-author` : réglage d'un adaptateur et règle de validation, réversibles et locaux à `ai-gateway`).

## Conception requise

allégée — un seul composant, aucun contrat externe ni schéma de base ne change ; la conception consigne les choix de borne, de version et d'heuristique.

## Questions

| ID | Question | Réponse |
|---|---|---|
| Q-1 | La borne par défaut de 400 jetons convient-elle ? (plus longue sortie admise de 800 caractères et son enveloppe JSON, environ 250 jetons ; génération d'une trentaine de secondes au débit observé de 15 jetons par seconde) | [DÉCISION — porteur du projet, 2026-12-11] 400 jetons, réglable par `argos.ia.jetons-sortie-max` |
| Q-2 | Faut-il exposer la borne par une variable `ARGOS_IA_JETONS_SORTIE_MAX` (`.env.example`, `compose.yaml`, guide) ? | [DÉCISION — porteur du projet, 2026-12-11] non : valeur fixe dans `application.properties`, sans variable `ARGOS_*` ni entrée dans `.env.example`, comme `argos.ia.taille-max-entree` |
| Q-3 | Quel délai avant de redemander un résumé de veille dont la sortie est rejetée ? | [DÉCISION — porteur du projet, 2026-12-11] un jour (`argos.ia.resumes.nouvel-essai-sortie-invalide`, PT24H) |
