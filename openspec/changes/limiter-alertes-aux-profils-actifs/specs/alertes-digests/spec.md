# Delta de spécification : alertes-digests

## ADDED Requirements

### Requirement: ALR-11 Alertes et résumés des profils actifs
Le système NE DOIT PAS (MUST NOT) produire d'alerte immédiate ni d'élément de résumé au titre d'un abonnement `PERSONAL` dont le profil est inactif pour son propriétaire (PRF-01) ; réactiver le profil DOIT (MUST) les rétablir pour les signaux suivants. Un abonnement `TEAM` n'est pas concerné.
Source : ARCH-0060 (Accepté) ; ABO-14, ABO-15 ; porteur du projet, 2026-12-22. Statut : [PROPOSITION].

#### Scenario: ALR-11-S1 Alerte immédiate
- **GIVEN** un abonnement `PERSONAL` immédiat de `jules` rattaché à `developpeur`, profil qu'il a désactivé
- **WHEN** un signal qui satisfait cet abonnement est corrélé
- **THEN** `jules` ne reçoit aucune alerte ni mention dans un résumé au titre de cet abonnement

#### Scenario: ALR-11-S2 Résumé
- **GIVEN** un abonnement `PERSONAL` quotidien de `jules` rattaché à un profil qu'il a désactivé
- **WHEN** un signal qui satisfait cet abonnement est corrélé, puis que l'heure du résumé arrive
- **THEN** aucun résumé ne cite ce signal au titre de cet abonnement

#### Scenario: ALR-11-S3 Réactivation du profil
- **GIVEN** un abonnement `PERSONAL` immédiat de `jules`, dont le profil est désactivé pendant qu'un premier signal est corrélé
- **WHEN** `jules` réactive le profil, puis qu'un second signal qui satisfait l'abonnement est corrélé
- **THEN** l'abonnement est conservé et une alerte est produite pour le second signal
- **AND** aucune ne l'est pour le premier

#### Scenario: ALR-11-S4 Abonnement d'équipe
- **GIVEN** un abonnement `TEAM` immédiat de l'espace de `jules`, qui a désactivé le profil `developpeur`
- **WHEN** un signal qui satisfait cet abonnement est corrélé
- **THEN** `jules` reçoit l'alerte

#### Scenario: ALR-11-S5 Aucun profil enregistré
- **GIVEN** un compte sans choix de profil enregistré, auquel les profils par défaut de la plateforme s'appliquent
- **WHEN** un signal satisfait son abonnement `PERSONAL` rattaché à un profil par défaut
- **THEN** l'alerte est produite

### Requirement: ALR-12 Élément en attente d'un profil désactivé
À la composition d'un résumé, le système DOIT (MUST) retirer un élément en attente que retient un abonnement `PERSONAL` dont le profil est inactif et qu'aucun abonnement applicable de même canal et de même fréquence ne retient.
Source : ARCH-0060 (Accepté) ; ALR-04, ALR-11 ; porteur du projet, 2026-12-22. Statut : [PROPOSITION].

#### Scenario: ALR-12-S1 Profil désactivé avant l'heure du résumé
- **GIVEN** un élément en attente du résumé hebdomadaire de `jules`, retenu par le seul abonnement rattaché à `developpeur`
- **WHEN** `jules` désactive `developpeur`, puis que l'heure du résumé arrive
- **THEN** l'élément est retiré et aucun résumé n'est envoyé s'il n'en reste aucun (ALR-04)

#### Scenario: ALR-12-S2 Élément retenu aussi par un profil actif
- **GIVEN** un élément en attente retenu par deux abonnements hebdomadaires de même canal, rattachés à `developpeur` et à `expert-metier`
- **WHEN** `jules` désactive `developpeur`, puis que l'heure du résumé arrive
- **THEN** le résumé cite l'élément
