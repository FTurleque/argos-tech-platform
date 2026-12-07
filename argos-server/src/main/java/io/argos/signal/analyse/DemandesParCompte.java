package io.argos.signal.analyse;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import jakarta.enterprise.context.ApplicationScoped;

import org.jboss.logging.Logger;

import io.argos.commun.RegleViolee;

/**
 * Au plus une demande d'ajout de source ou de collecte à la demande de la veille web, admise et non terminée, par
 * compte (WEB-09, AUD-SEC-41). Un compte dont une demande attend la réponse d'un serveur lent ne peut pas en lancer une
 * seconde : elle est refusée aussitôt par {@code ANALYSE_EN_COURS}, sans requête sortante ni écriture. Les demandes des
 * autres comptes ne sont pas touchées.
 *
 * <p>La borne vaut pour un processus du serveur, comme la réservation d'une source en cours de collecte.
 */
@ApplicationScoped
public class DemandesParCompte {

    /** Code stable du refus, exploitable par l'API et l'IHM. */
    public static final String CODE = "ANALYSE_EN_COURS";

    private static final Logger LOG = Logger.getLogger(DemandesParCompte.class);

    private final Set<UUID> comptesEnCours = ConcurrentHashMap.newKeySet();

    /**
     * Exécute {@code demande} si le compte n'a pas déjà une demande en cours ; la place du compte est rendue à la fin,
     * qu'elle réussisse ou échoue.
     *
     * @throws RegleViolee {@code ANALYSE_EN_COURS} si une demande du compte est déjà admise et non terminée
     */
    public <T> T admettre(UUID compteId, Supplier<T> demande) {
        if (!comptesEnCours.add(compteId)) {
            LOG.infof("demande de veille web du compte %s refusée : une demande du compte est déjà en cours", compteId);
            throw new RegleViolee(CODE, "Une demande de veille web de votre compte est déjà en cours de traitement."
                    + " Attendez qu'elle se termine.");
        }
        try {
            return demande.get();
        } finally {
            comptesEnCours.remove(compteId);
        }
    }
}
