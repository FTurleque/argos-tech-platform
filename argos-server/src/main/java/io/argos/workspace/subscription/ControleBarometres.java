package io.argos.workspace.subscription;

import java.util.Optional;

/**
 * Contrôle d'un filtre {@code BAROMETRE} : valeur {@code <code ROME>:<territoire>} bien formée, métier connu du référentiel
 * des métiers, territoire de France connu du catalogue (ABO-12-S1, ABO-12-S4, EMP-03-S2).
 *
 * <p>Port du sous-paquet {@code workspace.subscription}, qui ne dépend pas du module {@code emploi} : l'implémentation est
 * fournie par la couche {@code api}. Il ne répond d'aucun droit (ABO-05).
 */
@FunctionalInterface
public interface ControleBarometres {

    /** Raison du refus du filtre, vide s'il est acceptable. */
    Optional<String> refus(SubscriptionRequest.Filter filtre);
}
