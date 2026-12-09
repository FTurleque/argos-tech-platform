package io.argos.workspace.subscription;

import java.util.Optional;

/**
 * Contrôle d'un filtre {@code ENTITE} : identifiant {@code <source>:<identifiant>} bien formé et options acceptables
 * pour le type de l'entité (ABO-11-S3, ENT-03-S3).
 *
 * <p>Port du sous-paquet {@code workspace.subscription}, qui ne dépend pas du module {@code entites} : l'implémentation
 * est fournie par la couche {@code api}. Il ne répond ni de l'existence de l'entité chez une source, ni d'un droit
 * (ABO-05).
 */
@FunctionalInterface
public interface ControleEntites {

    /** Raison du refus du filtre, vide s'il est acceptable. */
    Optional<String> refus(SubscriptionRequest.Filter filtre);
}
