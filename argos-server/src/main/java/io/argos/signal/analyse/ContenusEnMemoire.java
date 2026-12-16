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
 * Contenus web tenus en mémoire (WEB-12, R-19) : un contenu récupéré occupe un jeton de sa réception à la fin de sa
 * lecture, y compris pendant l'attente d'une place d'analyse ({@link PlacesAnalyse}). Au plus
 * {@code argos.veille-web.contenus-en-memoire-max} jetons (trois par défaut, décision du porteur du projet du
 * 2026-12-15) sont communs à l'ajout d'une source, à la collecte de la veille web, à la collecte des sources d'un profil
 * et à celle des flux des médias. Le jeton se prend avant la requête vers l'adresse, sans attente : sans jeton libre, la
 * récupération n'est pas commencée et {@link ContenusEnMemoireOccupes} est levée, avec le délai conseillé de l'attente
 * d'une place.
 *
 * <p>Ordre des bornes d'une demande : limite de débit, borne du compte ({@link DemandesParCompte}), réservation de la
 * source, jeton, place d'analyse ; le verrou de collecte d'une source ne se prend qu'après le rendu du jeton. Un jeton ne
 * se prend pas depuis un travail qui en tient déjà un. Le serveur refuse de démarrer si la borne est inférieure au
 * nombre de places d'analyse. La borne vaut pour un processus du serveur.
 */
@ApplicationScoped
@Startup
public class ContenusEnMemoire {

    private static final Logger LOG = Logger.getLogger(ContenusEnMemoire.class);

    @ConfigProperty(name = "argos.veille-web.contenus-en-memoire-max", defaultValue = "3")
    int contenusMax;

    @ConfigProperty(name = PlacesAnalyse.PLACES_MAX, defaultValue = PlacesAnalyse.PLACES_MAX_DEFAUT)
    int analysesMax;

    @ConfigProperty(name = PlacesAnalyse.ATTENTE_MAX, defaultValue = PlacesAnalyse.ATTENTE_MAX_DEFAUT)
    Duration attenteMax;

    private Semaphore jetons;

    /**
     * Crée les jetons, après avoir contrôlé la borne.
     *
     * @throws IllegalArgumentException si la borne des contenus est inférieure à 1 ou au nombre de places d'analyse : un
     *                                  contenu lu sous une place ne trouverait pas toujours son jeton
     */
    @PostConstruct
    void initialiser() {
        if (contenusMax < 1) {
            throw new IllegalArgumentException("argos.veille-web.contenus-en-memoire-max (" + contenusMax
                    + ") est inférieur à 1");
        }
        if (contenusMax < analysesMax) {
            throw new IllegalArgumentException("argos.veille-web.contenus-en-memoire-max (" + contenusMax
                    + ") est inférieur à argos.veille-web.analyses-simultanees-max (" + analysesMax + ")");
        }
        jetons = new Semaphore(contenusMax);
    }

    /**
     * Exécute {@code recuperationEtLecture} sous un jeton de contenu, rendu à sa fin, qu'elle réussisse ou échoue. Le
     * travail récupère le contenu et le lit ; il rend le résultat de la lecture, sans les octets reçus.
     *
     * @param <T> résultat de la lecture
     * @param travail désignation du travail dans le journal (source ou compte), sans adresse
     * @param recuperationEtLecture récupération du contenu et lecture, qui rend le résultat de la lecture
     * @return le résultat de la lecture
     * @throws ContenusEnMemoireOccupes si les jetons sont tous tenus : le travail n'est pas commencé
     */
    public <T> T tenir(String travail, Supplier<T> recuperationEtLecture) {
        if (!jetons.tryAcquire()) {
            LOG.infof("récupération refusée (%s) : %d contenus web déjà tenus en mémoire", travail, contenusMax);
            throw new ContenusEnMemoireOccupes(attenteMax);
        }
        try {
            return recuperationEtLecture.get();
        } finally {
            jetons.release();
        }
    }
}
