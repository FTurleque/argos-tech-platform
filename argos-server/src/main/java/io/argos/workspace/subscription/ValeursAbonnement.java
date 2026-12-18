package io.argos.workspace.subscription;

/** Valeurs fermées des abonnements, partagées par les classes du paquet : états, portées et types de filtre. */
final class ValeursAbonnement {

    static final String ETAT_ACTIF = "ACTIVE";
    static final String ETAT_SUSPENDU = "SUSPENDED";
    static final String PORTEE_EQUIPE = "TEAM";
    static final String PORTEE_PERSONNELLE = "PERSONAL";
    static final String FILTRE_GRAVITE = TypeCritere.SEVERITY.name();
    static final String FILTRE_SUJET = TypeCritere.SUJET.name();
    static final String FILTRE_ENTITE = TypeCritere.ENTITE.name();
    static final String FILTRE_BAROMETRE = TypeCritere.BAROMETRE.name();

    private ValeursAbonnement() {
    }
}
