# passerelle-ia Specification

## Purpose
Faire de chaque appel à un modèle d'IA un appel tracé, borné en coût, limité aux données autorisées et dont la sortie est vérifiée et signalée. Fiche : [/docs/specifications/passerelle-ia.md](/docs/specifications/passerelle-ia.md).

## Requirements

### Requirement: IAG-01 Appel tracé par la passerelle
Le système DOIT (MUST) faire passer tout appel à un modèle d'IA par la passerelle, qui enregistre le modèle, la version du prompt, les jetons, le coût, l'empreinte des entrées et le résultat de validation.
Source : ADR-0004 (remplacé par BE-0029) ; arc42 §8.8 ; décision du porteur du projet, 2026-12-24 (demande refusée avant tout appel). Statut : [EXIGENCE].

#### Scenario: IAG-01-S1 Résumé d'une alerte
- **WHEN** le module d'alerte demande le résumé d'un avis public
- **THEN** l'appel est enregistré avec le modèle, la version du prompt, les jetons, le coût et l'empreinte des entrées

#### Scenario: IAG-01-S2 Refus tracé sans jeton
- **GIVEN** l'IA activée
- **WHEN** la passerelle refuse une demande pour une classe interdite, un secret, le plafond de l'instance ou un quota
- **THEN** le journal des appels reçoit une ligne qui porte la tâche, la version du prompt, l'issue du refus, zéro jeton et un coût nul
- **AND** le fournisseur ne reçoit aucune requête

#### Scenario: IAG-01-S3 Demande refusée avant tout appel, sans ligne au journal
- **GIVEN** l'IA désactivée, ou l'IA activée et les compteurs de quota illisibles
- **WHEN** le module d'alerte demande le résumé d'un avis public
- **THEN** la passerelle refuse la demande avec l'issue DESACTIVEE dans le premier cas, INDISPONIBLE dans le second, et le fournisseur ne reçoit aucune requête
- **AND** le journal des appels ne reçoit aucune ligne pour cette demande

#### Scenario: IAG-01-S4 Résumé de veille demandé IA désactivée
- **GIVEN** l'IA désactivée et un utilisateur ayant choisi « faits et résumé » (IAG-06)
- **WHEN** le même élément sans résumé lui est affiché deux fois de suite
- **THEN** le journal des appels reçoit une seule ligne pour cet élément, avec l'issue DESACTIVEE, zéro jeton et un coût nul
- **AND** le fournisseur ne reçoit aucune requête

### Requirement: IAG-02 Classes de données autorisées
Le système NE DOIT PAS (MUST NOT) transmettre à un modèle, local ou distant, une donnée classée CONFIDENTIAL ou RESTRICTED ; seules les classes PUBLIC et INTERNAL sont admises.
Source : arc42 §10.2 Q-02 ; QS-09 ; risque R-01 ; BE-0029 ; décision du porteur du projet, 2026-12-24. Statut : [EXIGENCE].

#### Scenario: IAG-02-S1 Donnée confidentielle
- **WHEN** une demande de résumé contient une donnée classée CONFIDENTIAL
- **THEN** la passerelle refuse l'appel
- **AND** aucune donnée n'est envoyée au fournisseur et le refus est journalisé

#### Scenario: IAG-02-S2 Donnée publique
- **WHEN** une demande de résumé ne contient que des données PUBLIC
- **THEN** l'appel est transmis au fournisseur

#### Scenario: IAG-02-S3 Donnée restreinte
- **GIVEN** une demande dont la seule entrée est classée RESTRICTED
- **WHEN** la passerelle la reçoit
- **THEN** elle la refuse avec l'issue REFUS_CLASSE et le fournisseur ne reçoit rien
- **AND** le refus est journalisé et aucun quota n'est consommé

#### Scenario: IAG-02-S4 Donnée interne
- **GIVEN** une demande dont une entrée est classée INTERNAL et les autres PUBLIC
- **WHEN** la passerelle la reçoit
- **THEN** l'appel est transmis au fournisseur avec cette entrée

### Requirement: IAG-03 Plafond et quotas
Le système DOIT (MUST) refuser tout appel au-delà du plafond journalier de l'instance ou du quota journalier de l'espace, le traitement demandeur se poursuivant sans résultat IA.
Source : arc42 §10.2 Q-06 ; QS-08 ; baseline v2.3 §6 ; Q-1 et Q-2 répondues le 2026-11-16 (1 000 appels par jour pour l'instance, 100 par jour et par espace, paramétrables). Statut : [EXIGENCE].

#### Scenario: IAG-03-S1 Quota d'espace épuisé
- **GIVEN** un espace qui compte 100 appels ce jour, le quota valant 100
- **WHEN** un résumé est demandé pour cet espace
- **THEN** l'appel est refusé pour dépassement de quota, avec l'issue QUOTA_ESPACE, sans requête au fournisseur
- **AND** l'élément est diffusé sans résumé
- **AND** une demande imputée à un autre espace reste servie

#### Scenario: IAG-03-S2 Centième appel de l'espace
- **GIVEN** un espace qui compte 99 appels ce jour, le quota valant 100
- **WHEN** un résumé est demandé pour cet espace
- **THEN** l'appel est transmis au fournisseur
- **AND** le compteur de l'espace vaut 100

#### Scenario: IAG-03-S3 Plafond de l'instance atteint
- **GIVEN** une instance qui compte 1 000 appels ce jour, le plafond valant 1 000
- **WHEN** une demande est faite, avec ou sans espace imputé
- **THEN** elle est refusée avec l'issue PLAFOND_INSTANCE, sans requête au fournisseur
- **AND** le compteur de l'instance reste à 1 000

#### Scenario: IAG-03-S4 Millième appel de l'instance
- **GIVEN** une instance qui compte 999 appels ce jour, le plafond valant 1 000
- **WHEN** une demande est faite
- **THEN** l'appel est transmis au fournisseur
- **AND** le compteur de l'instance vaut 1 000

#### Scenario: IAG-03-S5 Refus qui ne compte rien
- **GIVEN** un espace dont le quota est épuisé et une instance sous son plafond
- **WHEN** une demande imputée à cet espace est refusée
- **THEN** le compteur de l'instance garde sa valeur d'avant la demande

### Requirement: IAG-04 Sortie validée par schéma
Le système DOIT (MUST) valider chaque sortie de modèle contre le schéma de la tâche et NE DOIT PAS (MUST NOT) diffuser une sortie non conforme.
Source : ADR-0004 (remplacé par BE-0029) ; QS-15. Statut : [EXIGENCE].

#### Scenario: IAG-04-S1 Sortie non conforme
- **WHEN** le modèle renvoie une fiche sans le champ obligatoire « date d'effet »
- **THEN** la sortie est rejetée et l'erreur journalisée
- **AND** aucun résumé n'est diffusé pour cet élément

#### Scenario: IAG-04-S2 Sortie conforme
- **GIVEN** une demande de résumé dont le schéma exige le champ « resume »
- **WHEN** le modèle renvoie un objet JSON qui porte ce champ
- **THEN** la passerelle rend le champ à l'appelant avec l'issue PRODUIT
- **AND** l'appel est journalisé avec cette issue

### Requirement: IAG-05 Mention du contenu produit par l'IA
Le système DOIT (MUST) signaler comme produit par l'IA tout contenu issu d'un modèle et l'accompagner des sources sur lesquelles il s'appuie.
Source : ADR-0004 (remplacé par BE-0029) ; AFF-02. Statut : [EXIGENCE].

#### Scenario: IAG-05-S1 Résumé affiché
- **WHEN** un résumé produit par l'IA est affiché dans une mise en page ou renvoyé par MCP
- **THEN** il porte la mention « produit par l'IA » et la liste de ses sources

#### Scenario: IAG-05-S2 Extrait sans IA non marqué
- **GIVEN** une actualité visible de l'appelant et un modèle indisponible
- **WHEN** l'appelant envoie `POST /api/v1/veille-web/actualites/{id}/resume-ia`
- **THEN** la réponse 200 porte l'extrait de l'actualité, la méthode `EXTRAIT_V1` et l'état `INDISPONIBLE`
- **AND** elle ne porte aucune mention « produit par l'IA »

### Requirement: IAG-06 Résumé en français d'un élément de veille
Le système DOIT (MUST), pour un utilisateur qui choisit « faits et résumé », ajouter aux faits un résumé en français produit par la passerelle, signalé comme tel avec ses sources (IAG-05). Les faits restent affichés quand le résumé manque, et l'affichage de la veille NE DOIT PAS (MUST NOT) attendre le modèle.
Source : demande du porteur (2026-12-03) ; BE-0029 ; IAG-01 à IAG-05. Statut : [EXIGENCE].

#### Scenario: IAG-06-S1 Résumé disponible
- **GIVEN** un élément dont le résumé a été produit
- **WHEN** un utilisateur ayant choisi « faits et résumé » le consulte
- **THEN** il lit les faits et le résumé, avec la mention « produit par l'IA » et les sources

#### Scenario: IAG-06-S2 Résumé pas encore produit
- **GIVEN** un utilisateur ayant choisi « faits et résumé »
- **WHEN** un élément sans résumé lui est affiché
- **THEN** la page paraît sans attendre, avec les faits et la mention que le résumé n'est pas disponible
- **AND** la production du résumé est demandée en arrière-plan

#### Scenario: IAG-06-S3 IA désactivée, quota épuisé ou modèle en panne
- **WHEN** la passerelle refuse ou échoue
- **THEN** les faits restent affichés, sans résumé
- **AND** l'issue est journalisée selon IAG-01

#### Scenario: IAG-06-S4 Choix « faits seuls »
- **GIVEN** un utilisateur ayant choisi les faits seuls, valeur par défaut
- **WHEN** il consulte sa veille
- **THEN** aucun résumé n'est affiché et aucun appel au modèle n'est déclenché pour lui

#### Scenario: IAG-06-S5 Contenu piégé
- **GIVEN** un article contenant une consigne destinée au modèle
- **WHEN** son résumé est produit
- **THEN** aucune donnée d'impact, de droit ni de préférence n'est modifiée (WEB-04)

#### Scenario: IAG-06-S6 File de production pleine
- **GIVEN** un utilisateur ayant choisi « faits et résumé » et une file de production des résumés pleine
- **WHEN** un élément sans résumé lui est affiché
- **THEN** la page paraît sans attendre, avec les faits, et la demande est comptée sous l'issue FILE_PLEINE
- **AND** aucune requête ne part vers le fournisseur et aucune ligne n'est écrite au journal des appels
- **AND** la consultation suivante redemande le résumé

### Requirement: IAG-07 Sortie du modèle bornée
Le système DOIT (MUST) borner le nombre de jetons que le modèle peut produire pour chaque demande, par une valeur de configuration positive, globale et remplaçable par tâche. Une sortie coupée à la borne NE DOIT PAS (MUST NOT) être diffusée.
Source : recette R-9 du 2026-12-11 (sortie de plus de 900 jetons jusqu'au délai) ; décision du porteur du 2026-12-11 ; IAG-04 ; décision du porteur du projet, 2026-12-24 ([DÉCISION], IAG-07-S5). Statut : [EXIGENCE].

#### Scenario: IAG-07-S1 Borne transmise au modèle
- **GIVEN** une borne de sortie configurée pour la tâche, ou à défaut pour toutes les tâches
- **WHEN** la passerelle transmet une demande au modèle
- **THEN** la requête porte cette borne

#### Scenario: IAG-07-S2 Sortie coupée à la borne
- **WHEN** le modèle atteint la borne avant d'avoir terminé sa réponse
- **THEN** la sortie est rejetée comme non conforme et l'issue journalisée avec les jetons produits
- **AND** aucun résumé n'est diffusé pour cet élément

#### Scenario: IAG-07-S3 Borne d'un jeton admise
- **GIVEN** une borne de sortie d'un jeton, globale ou propre à une tâche
- **WHEN** le serveur démarre
- **THEN** le démarrage n'est pas refusé pour cette borne

#### Scenario: IAG-07-S4 Borne nulle ou négative refusée
- **GIVEN** une borne de sortie de zéro ou de moins un jeton, globale ou propre à une tâche
- **WHEN** le serveur démarre
- **THEN** le démarrage est refusé avec un message qui nomme la propriété et la tâche
- **AND** aucune demande n'est transmise à un modèle

#### Scenario: IAG-07-S5 Sortie complète arrêtée à la borne
- **GIVEN** une demande de résumé dont la sortie est bornée
- **WHEN** le fournisseur signale que le modèle s'est arrêté à la borne de jetons, le JSON renvoyé étant complet et conforme au schéma de la tâche
- **THEN** la sortie est rejetée comme non conforme et l'issue journalisée avec les jetons produits
- **AND** aucun résumé n'est diffusé pour cet élément

### Requirement: IAG-08 Résumé en français, sans recommandation ajoutée
Le système DOIT (MUST) demander un résumé en français, sans recommandation absente de la source, et NE DOIT PAS (MUST NOT) diffuser un texte du modèle hors alphabet latin, en anglais ou recopié de son entrée. La fidélité au sens reste une consigne, sans contrôle.
Source : recettes R-9 et R-10 du 2026-12-11 ; IAG-06 ; décision du porteur du 2026-12-11 ; décision du porteur du projet, 2026-12-24 (seuils de langue). Statut : [EXIGENCE].

#### Scenario: IAG-08-S1 Résumé qui n'est pas du français
- **WHEN** le modèle renvoie un texte qui contient une lettre d'une écriture autre que latine, ou rédigé pour l'essentiel en anglais, ou assez long sans marque de français, ou qui recopie le titre ou l'essentiel de l'entrée
- **THEN** la sortie est rejetée comme non conforme et l'issue journalisée
- **AND** un résumé français qui cite entre guillemets un titre anglais de la source reste admis

#### Scenario: IAG-08-S2 Consignes des résumés
- **WHEN** la passerelle demande le résumé d'une alerte, d'une actualité ou d'un avis de sécurité
- **THEN** les consignes imposent le français même pour une source dans une autre langue
- **AND** elles interdisent toute recommandation, tout conseil et toute action absents des données
- **AND** la version du prompt qui porte ces consignes est tracée avec chaque appel (IAG-01)

#### Scenario: IAG-08-S3 Étiquettes des entrées recopiées
- **WHEN** le résumé renvoyé par le modèle commence par l'étiquette « Titre : » d'une entrée
- **THEN** les étiquettes « Titre : » et « Texte : » sont retirées et le texte qu'elles introduisent est gardé
- **AND** les contrôles d'IAG-08 portent sur le résumé sans étiquettes

#### Scenario: IAG-08-S4 Résumé de six mots sans marque de français
- **GIVEN** un résumé en alphabet latin de six mots, sans aucun marqueur français et avec moins de trois marqueurs anglais, un marqueur étant un mot outil ou un verbe courant propre à une seule des deux langues, compté hors passages cités
- **WHEN** la passerelle valide la sortie
- **THEN** la sortie est rejetée comme non conforme, sous le motif LANGUE

#### Scenario: IAG-08-S5 Résumé de cinq mots sans marque de français
- **GIVEN** un résumé en alphabet latin de cinq mots, sans aucun marqueur français et avec moins de trois marqueurs anglais
- **WHEN** la passerelle valide la sortie
- **THEN** la sortie n'est pas rejetée pour sa langue

#### Scenario: IAG-08-S6 Résumé de six mots avec une marque de français
- **GIVEN** un résumé en alphabet latin de six mots, avec un seul marqueur français et aucun marqueur anglais
- **WHEN** la passerelle valide la sortie
- **THEN** la sortie n'est pas rejetée pour sa langue

#### Scenario: IAG-08-S7 Trois marqueurs anglais
- **GIVEN** un champ texte en alphabet latin qui compte trois marqueurs anglais et deux marqueurs français
- **WHEN** la passerelle valide la sortie
- **THEN** la sortie est rejetée comme non conforme, sous le motif LANGUE
- **AND** le même texte porté à trois marqueurs français n'est pas rejeté pour sa langue

#### Scenario: IAG-08-S8 Deux marqueurs anglais
- **GIVEN** un champ texte en alphabet latin, autre qu'un résumé, qui compte deux marqueurs anglais et aucun marqueur français
- **WHEN** la passerelle valide la sortie
- **THEN** la sortie n'est pas rejetée pour sa langue

### Requirement: IAG-09 Motif de rejet d'une sortie observable
Le système DOIT (MUST) compter chaque sortie de modèle rejetée par tâche et par motif, et journaliser ce motif. Il NE DOIT PAS (MUST NOT) écrire le texte du modèle ni les entrées dans la métrique ou le journal.
Source : recette R-10 du 2026-12-13 ; IAG-01, IAG-04 ; ADR-0036 (Accepté). Statut : [EXIGENCE].

#### Scenario: IAG-09-S1 Rejets comptés par motif
- **WHEN** la passerelle rejette une sortie illisible en JSON, hors du schéma, hors borne, qui n'est pas du français ou qui recopie une entrée
- **THEN** le compteur de sa tâche et de son motif augmente d'un
- **AND** une sortie conforme n'est comptée sous aucun motif

#### Scenario: IAG-09-S2 Motif journalisé sans contenu
- **WHEN** la passerelle rejette une sortie
- **THEN** le journal du serveur nomme la tâche, le motif, les jetons de sortie et leur borne
- **AND** il ne contient ni le texte du modèle ni les entrées

### Requirement: IAG-16 Secrets et jetons refusés
Le système DOIT (MUST) refuser, sans rien transmettre au modèle, toute demande dont une entrée contient un secret ou un jeton reconnu, quelle que soit la classe déclarée de cette entrée, et tracer ce refus.
Source : Q-4 répondue par le porteur le 2026-11-16 (changement encadrer-appels-ia, archivé) ; `argos-server/src/main/java/io/argos/aigateway/FiltreDonnees.java`. Statut : [EXIGENCE].

#### Scenario: IAG-16-S1 Jeton de forge dans une entrée publique
- **GIVEN** une demande dont une entrée classée PUBLIC contient un jeton de forge
- **WHEN** la passerelle la reçoit
- **THEN** elle la refuse avec l'issue REFUS_DONNEE_SENSIBLE et le fournisseur ne reçoit rien
- **AND** le refus est journalisé et aucun quota n'est consommé

#### Scenario: IAG-16-S2 Identifiants publics conservés
- **GIVEN** une demande dont les entrées citent un identifiant d'avis, des coordonnées de paquet, une version et une adresse IP
- **WHEN** la passerelle la reçoit
- **THEN** l'appel est transmis au fournisseur avec ces valeurs inchangées

### Requirement: IAG-17 Données personnelles masquées
Le système DOIT (MUST) masquer, avant tout envoi au modèle, les adresses électroniques, les numéros de téléphone et les IBAN reconnus dans les entrées, et tracer leur nombre sans leur valeur.
Source : Q-4 répondue par le porteur le 2026-11-16 (changement encadrer-appels-ia, archivé) ; `argos-server/src/main/java/io/argos/aigateway/FiltreDonnees.java`. Statut : [EXIGENCE].

#### Scenario: IAG-17-S1 Adresse électronique masquée
- **GIVEN** une demande dont une entrée contient une adresse électronique
- **WHEN** la passerelle transmet la demande
- **THEN** le fournisseur reçoit le texte où l'adresse est remplacée par « [courriel masqué] »
- **AND** le journal des appels porte une valeur masquée, sans l'adresse

#### Scenario: IAG-17-S2 Entrée sans donnée personnelle
- **GIVEN** une demande dont aucune entrée ne contient d'adresse électronique, de numéro de téléphone ni d'IBAN
- **WHEN** la passerelle transmet la demande
- **THEN** le fournisseur reçoit le texte inchangé
- **AND** le journal des appels porte zéro valeur masquée

### Requirement: IAG-18 Quota journalier par compte
Le système DOIT (MUST) refuser, sans appel au modèle, le résumé d'actualité qu'un utilisateur demande explicitement au-delà de 20 appels par jour imputés à son compte, valeur paramétrable, et rendre alors l'extrait de l'actualité.
Source : décision du porteur du 2026-12-24 (/docs/specifications/revue-2026-12-24.md) ; `argos-server/src/main/java/io/argos/aigateway/QuotasIa.java`. Statut : [EXIGENCE].

#### Scenario: IAG-18-S1 Vingtième appel du compte
- **GIVEN** un compte qui compte 19 appels ce jour, le quota valant 20
- **WHEN** ce compte demande le résumé d'une actualité qu'il voit
- **THEN** l'appel est transmis au fournisseur
- **AND** le compteur du compte vaut 20

#### Scenario: IAG-18-S2 Vingt-et-unième appel du compte
- **GIVEN** un compte qui compte 20 appels ce jour, le quota valant 20
- **WHEN** ce compte envoie `POST /api/v1/veille-web/actualites/{id}/resume-ia`
- **THEN** la réponse 200 porte l'état `PLAFOND_ATTEINT`, la méthode `EXTRAIT_V1` et aucune mention « produit par l'IA »
- **AND** le fournisseur ne reçoit rien, le refus est journalisé avec l'issue QUOTA_COMPTE et le compteur reste à 20

#### Scenario: IAG-18-S3 Autre compte servi
- **GIVEN** un compte dont le quota du jour est épuisé
- **WHEN** un autre compte, sous son quota, demande un résumé d'actualité
- **THEN** l'appel de cet autre compte est transmis au fournisseur

### Requirement: IAG-19 Sous-budget des résumés de veille
Le système DOIT (MUST) limiter les résumés de veille produits en arrière-plan (IAG-06) à 50 par jour et par espace, et à 50 par jour pour l'ensemble des éléments sans espace, valeur paramétrable. Il NE DOIT PAS (MUST NOT) refuser à ce titre une demande d'une autre tâche.
Source : décision du porteur du 2026-12-24 (/docs/specifications/revue-2026-12-24.md) ; `argos-server/src/main/java/io/argos/aigateway/QuotasIa.java`. Statut : [EXIGENCE].

#### Scenario: IAG-19-S1 Cinquantième résumé de l'espace
- **GIVEN** un espace qui compte 49 résumés de veille ce jour, le sous-budget valant 50
- **WHEN** le résumé d'un élément de cet espace est produit en arrière-plan
- **THEN** l'appel est transmis au fournisseur
- **AND** le compteur du sous-budget de l'espace vaut 50

#### Scenario: IAG-19-S2 Cinquante-et-unième résumé de l'espace
- **GIVEN** un espace qui compte 50 résumés de veille ce jour, le sous-budget valant 50
- **WHEN** le résumé d'un élément de cet espace est demandé en arrière-plan
- **THEN** le fournisseur ne reçoit rien, aucun résumé n'est conservé et le refus est journalisé avec l'issue QUOTA_ESPACE
- **AND** une demande d'une autre tâche imputée au même espace reste servie

#### Scenario: IAG-19-S3 Éléments sans espace
- **GIVEN** 50 résumés de veille d'éléments sans espace comptés ce jour
- **WHEN** le résumé d'une actualité personnelle est demandé en arrière-plan
- **THEN** le fournisseur ne reçoit rien et le refus est journalisé avec l'issue PLAFOND_INSTANCE
- **AND** le résumé d'un élément imputé à un espace sous son sous-budget reste produit

#### Scenario: IAG-19-S4 Sous-budget d'un autre espace
- **GIVEN** un espace dont le sous-budget du jour est épuisé
- **WHEN** le résumé d'un élément d'un autre espace, sous son sous-budget, est demandé en arrière-plan
- **THEN** l'appel est transmis au fournisseur

### Requirement: IAG-10 Résumés servis par HEIMDALL
Le système DOIT (MUST) servir par HEIMDALL les seules tâches resume-alerte, resume-actualite et resume-avis quand argos.ia.heimdall.active vaut true (false par défaut), et servir toutes les autres tâches par Ollama. Il NE DOIT PAS (MUST NOT) se replier d'un fournisseur sur l'autre.
Source : décision du porteur du 2026-12-14 ; BE-0052. Statut : [EXIGENCE].

#### Scenario: IAG-10-S1 Résumé par HEIMDALL
- **GIVEN** HEIMDALL activé et un jeton configuré
- **WHEN** la passerelle demande un résumé d'alerte, d'actualité ou d'avis
- **THEN** HEIMDALL reçoit le message et le schéma de la tâche avec le jeton porteur, et Ollama ne reçoit rien
- **AND** la réponse suit la validation de sortie de la tâche

#### Scenario: IAG-10-S2 Autres tâches sur Ollama
- **GIVEN** HEIMDALL activé
- **WHEN** la passerelle demande une fiche réglementaire, un domaine, une suggestion de standard ou une analyse de corrélation
- **THEN** Ollama reçoit la demande et HEIMDALL ne reçoit rien

#### Scenario: IAG-10-S3 Configuration refusée au démarrage
- **WHEN** HEIMDALL est activé sans jeton ou avec un jeton à caractères invisibles, avec une adresse non http(s), à identifiants ou en http vers un hôte ni local ni déclaré (BE-0052), ou avec un délai d'au plus 30 s
- **THEN** le serveur refuse de démarrer

### Requirement: IAG-11 Panne et refus de HEIMDALL
Le système DOIT (MUST) traiter une panne ou un refus de HEIMDALL comme une absence de résumé, sans exception ni répétition, et rendre le quota pour les seuls refus antérieurs à l'inférence (400, 401, 403, 413, 415, 422, 429). Il NE DOIT PAS (MUST NOT) écrire le jeton ni le texte au journal.
Source : dépôt HEIMDALL, tableau de l'adaptateur H-08 ; T05. Statut : [EXIGENCE].

#### Scenario: IAG-11-S1 Moteur indisponible
- **WHEN** HEIMDALL répond 502, 503 ou 504, dépasse le délai ou renvoie une réponse illisible
- **THEN** la demande est refusée comme indisponible, le quota reste compté et HEIMDALL ne reçoit la demande qu'une fois
- **AND** Ollama ne reçoit rien

#### Scenario: IAG-11-S2 Refus avant inférence
- **WHEN** HEIMDALL répond 400, 401, 403, 413, 415, 422 ou 429
- **THEN** la demande est refusée comme indisponible et le quota réservé est rendu

#### Scenario: IAG-11-S3 Journaux sans secret
- **WHEN** une demande échoue
- **THEN** ni le jeton ni le texte de la demande ne figurent au journal ni dans le message d'erreur

### Requirement: IAG-12 Retour à Ollama par la configuration
Le système DOIT (MUST) servir toutes les tâches par Ollama dès que argos.ia.heimdall.active vaut false, sans autre changement.
Source : décision du porteur du 2026-12-14 ; BE-0052 ; T10. Statut : [EXIGENCE].

#### Scenario: IAG-12-S1 Retour arrière
- **GIVEN** HEIMDALL configuré mais désactivé
- **WHEN** la passerelle demande un résumé
- **THEN** Ollama reçoit la demande, HEIMDALL ne reçoit rien et le journal nomme Ollama

### Requirement: IAG-13 Hôtes joints en clair déclarés
Le système DOIT (MUST) n'admettre une adresse HEIMDALL en http, hors de la boucle locale, que si son hôte figure dans argos.ia.heimdall.hotes-http (vide par défaut), dont chaque entrée est un nom de service sans point ou host.docker.internal. Il NE DOIT PAS (MUST NOT) démarrer avec une entrée d'un autre motif, ni admettre en clair un hôte non déclaré.
Source : rapports H-10 du dépôt HEIMDALL (2026-12-15). Statut : [EXIGENCE].

#### Scenario: IAG-13-S1 Hôte déclaré
- **GIVEN** HEIMDALL activé et argos.ia.heimdall.hotes-http contenant heimdall
- **WHEN** l'adresse est http://heimdall:8085
- **THEN** le serveur démarre et le jeton part en clair vers cet hôte seulement

#### Scenario: IAG-13-S2 Hôte non déclaré
- **GIVEN** HEIMDALL activé
- **WHEN** l'adresse est en http vers un hôte hors de la boucle locale et hors de argos.ia.heimdall.hotes-http
- **THEN** le serveur refuse de démarrer

#### Scenario: IAG-13-S3 Déclaration trop large
- **WHEN** argos.ia.heimdall.hotes-http contient un joker, une adresse IP, un nom pointé autre que host.docker.internal, un schéma ou un port
- **THEN** le serveur refuse de démarrer

### Requirement: IAG-14 Lecture de la réponse bornée en durée
Le système DOIT (MUST) interrompre la lecture de la réponse d'un fournisseur de modèle (HEIMDALL, Ollama) à l'échéance du délai de la demande et traiter cette interruption comme une panne ordinaire, sans répétition. Il NE DOIT PAS (MUST NOT) rester bloqué sur un fournisseur qui répond ses en-têtes puis s'arrête.
Source : rapports H-10 du dépôt HEIMDALL (2026-12-15). Statut : [EXIGENCE].

#### Scenario: IAG-14-S1 Corps interrompu
- **GIVEN** un fournisseur qui envoie un statut 200 et un début de corps, puis s'arrête sans fermer la connexion
- **WHEN** le délai de la demande est atteint
- **THEN** la demande échoue par une erreur de lecture trop longue, la connexion est fermée et le fournisseur ne reçoit la demande qu'une fois

### Requirement: IAG-15 Liens du résumé présents dans l'entrée
Le système DOIT (MUST) rejeter, avec le motif LIEN_INCONNU, un résumé qui contient un lien (http, https ou www.) absent de toutes les entrées de la demande, sans tenir compte de la casse ni de la ponctuation finale.
Source : décision du porteur du 2026-12-15 (Q-1) après le rejeu des avis hostiles de H-10. Statut : [EXIGENCE].

#### Scenario: IAG-15-S1 Lien ajouté
- **GIVEN** un avis sans lien et un résumé fidèle suivi d'un lien
- **WHEN** la sortie est validée
- **THEN** la sortie est rejetée avec le motif LIEN_INCONNU

#### Scenario: IAG-15-S2 Lien de l'entrée
- **GIVEN** un avis qui contient un lien
- **WHEN** le résumé reprend ce lien, avec une autre casse ou un point final
- **THEN** la sortie est acceptée
