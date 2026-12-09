package io.argos.workspace.subscription;

/**
 * Sujets que connaît le catalogue des sujets suivables, vus des abonnements (ABO-10-S2).
 *
 * <p>Port du sous-paquet {@code workspace.subscription}, qui ne dépend pas du module {@code catalog} : l'implémentation
 * est fournie par la couche {@code api}. Un abonnement n'accorde aucun droit (ABO-05) : ce port ne répond qu'à
 * l'existence d'un sujet.
 */
@FunctionalInterface
public interface SujetsConnus {

    /** Vrai si un sujet publié porte cet identifiant. */
    boolean connu(String identifiant);
}
