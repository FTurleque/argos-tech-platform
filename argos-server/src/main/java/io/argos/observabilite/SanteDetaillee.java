package io.argos.observabilite;

/**
 * Groupe de santé détaillé (EXP-19) : contrôles d'exploitation — sources d'avis, file d'envoi des alertes, fournisseur
 * IA, tâches planifiées — servis sur {@code /q/health/group/exploitation} et réservés à l'administrateur plateforme
 * (politique HTTP {@code admin-plateforme}, comme {@code /q/metrics}). Les contrôles publics
 * {@code /q/health/live} et {@code /q/health/ready} ne disent que l'état du serveur et de sa base.
 *
 * <p>Un contrôle du groupe porte le qualificatif {@code @HealthGroup(SanteDetaillee.GROUPE)} ; un contrôle enregistré à
 * l'exécution l'est dans le registre du groupe ({@code HealthRegistries.getHealthGroupRegistry(GROUPE)}).
 */
public final class SanteDetaillee {

    /** Nom du groupe de santé détaillé. */
    public static final String GROUPE = "exploitation";

    private SanteDetaillee() {
    }
}
