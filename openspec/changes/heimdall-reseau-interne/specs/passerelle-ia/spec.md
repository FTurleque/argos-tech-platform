## ADDED Requirements

### Requirement: IAG-13 Hôtes joints en clair déclarés
Le système DOIT (MUST) n'admettre une adresse HEIMDALL en http, hors de la boucle locale, que si son hôte figure dans argos.ia.heimdall.hotes-http (vide par défaut), dont chaque entrée est un nom de service sans point ou host.docker.internal. Il NE DOIT PAS (MUST NOT) démarrer avec une entrée d'un autre motif, ni admettre en clair un hôte non déclaré.
Source : rapports H-10 du dépôt HEIMDALL (2026-12-15). Statut : [PROPOSITION] (changement heimdall-reseau-interne).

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
Source : rapports H-10 du dépôt HEIMDALL (2026-12-15). Statut : [PROPOSITION] (changement heimdall-reseau-interne).

#### Scenario: IAG-14-S1 Corps interrompu
- **GIVEN** un fournisseur qui envoie un statut 200 et un début de corps, puis s'arrête sans fermer la connexion
- **WHEN** le délai de la demande est atteint
- **THEN** la demande échoue par une erreur de lecture trop longue, la connexion est fermée et le fournisseur ne reçoit la demande qu'une fois

### Requirement: IAG-15 Liens du résumé présents dans l'entrée
Le système DOIT (MUST) rejeter, avec le motif LIEN_INCONNU, un résumé qui contient un lien (http, https ou www.) absent de toutes les entrées de la demande, sans tenir compte de la casse ni de la ponctuation finale.
Source : décision du porteur du 2026-12-15 (Q-1) après le rejeu des avis hostiles de H-10. Statut : [PROPOSITION] (changement heimdall-reseau-interne).

#### Scenario: IAG-15-S1 Lien ajouté
- **GIVEN** un avis sans lien et un résumé fidèle suivi d'un lien
- **WHEN** la sortie est validée
- **THEN** la sortie est rejetée avec le motif LIEN_INCONNU

#### Scenario: IAG-15-S2 Lien de l'entrée
- **GIVEN** un avis qui contient un lien
- **WHEN** le résumé reprend ce lien, avec une autre casse ou un point final
- **THEN** la sortie est acceptée
