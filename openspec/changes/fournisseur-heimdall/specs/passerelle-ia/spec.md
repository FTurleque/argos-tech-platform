## ADDED Requirements

### Requirement: IAG-10 Résumés servis par HEIMDALL
Le système DOIT (MUST) servir par HEIMDALL les seules tâches resume-alerte, resume-actualite et resume-avis quand argos.ia.heimdall.active vaut true (false par défaut), et servir toutes les autres tâches par Ollama. Il NE DOIT PAS (MUST NOT) se replier d'un fournisseur sur l'autre.
Source : décision du porteur du 2026-12-14 ; ADR-0052. Statut : [PROPOSITION] (changement fournisseur-heimdall).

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
- **WHEN** HEIMDALL est activé sans jeton ou avec un jeton à caractères invisibles, avec une adresse non http(s), à identifiants ou en http hors de la boucle locale, ou avec un délai d'au plus 30 s
- **THEN** le serveur refuse de démarrer

### Requirement: IAG-11 Panne et refus de HEIMDALL
Le système DOIT (MUST) traiter une panne ou un refus de HEIMDALL comme une absence de résumé, sans exception ni répétition, et rendre le quota pour les seuls refus antérieurs à l'inférence (400, 401, 403, 413, 415, 422, 429). Il NE DOIT PAS (MUST NOT) écrire le jeton ni le texte au journal.
Source : dépôt HEIMDALL, tableau de l'adaptateur H-08 ; T05. Statut : [PROPOSITION] (changement fournisseur-heimdall).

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
Source : décision du porteur du 2026-12-14 ; ADR-0052 ; T10. Statut : [PROPOSITION] (changement fournisseur-heimdall).

#### Scenario: IAG-12-S1 Retour arrière
- **GIVEN** HEIMDALL configuré mais désactivé
- **WHEN** la passerelle demande un résumé
- **THEN** Ollama reçoit la demande, HEIMDALL ne reçoit rien et le journal nomme Ollama
