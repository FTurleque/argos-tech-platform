package io.argos.signal.analyse;

import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.quarkus.runtime.Startup;

/**
 * Contenus web tenus en mémoire (WEB-12, R-19) : un contenu récupéré occupe une place de sa réception à la fin de sa
 * lecture, y compris pendant l'attente d'une place d'analyse ({@link PlacesAnalyse}). Au plus
 * {@code argos.veille-web.contenus-en-memoire-max} contenus (trois par défaut, décision du porteur du projet du
 * 2026-12-15) sont tenus à la fois.
 *
 * <p>Une de ces places est réservée à la collecte planifiée de la veille web (WEB-13, décision du porteur du projet du
 * 2026-12-16). Les autres sont ouvertes à l'ajout d'une source, à la collecte à la demande et à la collecte des sources
 * d'un profil et des flux des médias. Une place se prend avant la requête vers l'adresse, sans attente : sans place
 * libre pour elle, la récupération n'est pas commencée et {@link AnalysesOccupees} est levée, avec le délai conseillé de
 * l'attente d'une place d'analyse.
 *
 * <p>Ordre des bornes d'une demande : limite de débit, borne du compte ({@link DemandesParCompte}), réservation de la
 * source, place de contenu, place d'analyse ; le verrou de collecte d'une source ne se prend qu'après le rendu de la
 * place de contenu. Une place ne se prend pas depuis un travail qui en tient déjà une. Le serveur refuse de démarrer si
 * la borne ne laisse aucune place aux demandes, ou est inférieure au nombre de places d'analyse. La borne vaut pour un
 * processus du serveur.
 */
@ApplicationScoped
@Startup
public class ContenusEnMemoire {

    private static final Logger LOG = Logger.getLogger(ContenusEnMemoire.class);

    private static final int PLACES_RESERVEES = 1;
    /** La place réservée et une place ouverte aux demandes. */
    private static final int CONTENUS_MIN = PLACES_RESERVEES + 1;

    @ConfigProperty(name = "argos.veille-web.contenus-en-memoire-max", defaultValue = "3")
    int contenusMax;

    @ConfigProperty(name = PlacesAnalyse.PLACES_MAX, defaultValue = PlacesAnalyse.PLACES_MAX_DEFAUT)
    int analysesMax;

    @ConfigProperty(name = PlacesAnalyse.ATTENTE_MAX, defaultValue = PlacesAnalyse.ATTENTE_MAX_DEFAUT)
    Duration attenteMax;

    private Semaphore placesOuvertes;
    private Semaphore placeReservee;

    /**
     * Crée les places, après avoir contrôlé la borne.
     *
     * @throws IllegalArgumentException si la borne des contenus est inférieure à 2 (aucune place pour les demandes) ou au
     *                                  nombre de places d'analyse : un contenu lu sous une place d'analyse ne trouverait
     *                                  pas toujours sa place de contenu
     */
    @PostConstruct
    void initialiser() {
        if (contenusMax < CONTENUS_MIN) {
            throw new IllegalArgumentException("argos.veille-web.contenus-en-memoire-max (" + contenusMax
                    + ") est inférieur à " + CONTENUS_MIN);
        }
        if (contenusMax < analysesMax) {
            throw new IllegalArgumentException("argos.veille-web.contenus-en-memoire-max (" + contenusMax
                    + ") est inférieur à argos.veille-web.analyses-simultanees-max (" + analysesMax + ")");
        }
        placesOuvertes = new Semaphore(contenusMax - PLACES_RESERVEES);
        placeReservee = new Semaphore(PLACES_RESERVEES);
    }

    /**
     * Exécute {@code recuperationEtLecture} sous une place ouverte aux demandes, rendue à sa fin, qu'elle réussisse ou
     * échoue. Le travail récupère le contenu et le lit ; il rend le résultat de la lecture, sans les octets reçus.
     *
     * @param <T> résultat de la lecture
     * @param travail désignation du travail dans le journal (source ou compte), sans adresse
     * @param recuperationEtLecture récupération du contenu et lecture, qui rend le résultat de la lecture
     * @return le résultat de la lecture
     * @throws AnalysesOccupees si les places ouvertes sont toutes prises : le travail n'est pas commencé
     */
    public <T> T tenir(String travail, Supplier<T> recuperationEtLecture) {
        return sous(placesOuvertes, travail, recuperationEtLecture);
    }

    /**
     * Comme {@link #tenir}, sous la place réservée à la collecte planifiée de la veille web (WEB-13) : les demandes ne
     * l'occupent jamais.
     *
     * @param <T> résultat de la lecture
     * @param travail désignation du travail dans le journal (source), sans adresse
     * @param recuperationEtLecture récupération du contenu et lecture, qui rend le résultat de la lecture
     * @return le résultat de la lecture
     * @throws AnalysesOccupees si la place réservée est déjà prise : le travail n'est pas commencé
     */
    public <T> T tenirPourLaCollectePlanifiee(String travail, Supplier<T> recuperationEtLecture) {
        return sous(placeReservee, travail, recuperationEtLecture);
    }

    private <T> T sous(Semaphore places, String travail, Supplier<T> recuperationEtLecture) {
        if (!places.tryAcquire()) {
            LOG.infof("récupération refusée (%s) : aucune place de contenu web libre", travail);
            throw new AnalysesOccupees(attenteMax);
        }
        try {
            return recuperationEtLecture.get();
        } finally {
            places.release();
        }
    }
}
