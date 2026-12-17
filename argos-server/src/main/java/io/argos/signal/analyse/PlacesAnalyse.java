package io.argos.signal.analyse;

import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import jakarta.annotation.PostConstruct;
import jakarta.enterprise.context.ApplicationScoped;

import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Places d'analyse des contenus web (R-19) : le tas du serveur ne tient pas plusieurs analyses de contenus
 * volumineux à la fois. Seule l'analyse d'un contenu déjà reçu (lecture du flux ou de la page) occupe une place, du
 * début à la fin de la lecture ; la récupération du contenu et son enregistrement n'en occupent pas. La récupération,
 * l'attente d'une place et la lecture tiennent une place de contenu ({@link ContenusEnMemoire}, WEB-12), qui borne le
 * nombre de contenus reçus en mémoire. {@code argos.veille-web.analyses-simultanees-max} places (une par défaut) sont
 * communes à l'ajout d'une source, à la collecte de la veille web, à la collecte des sources d'un profil et à celle des
 * flux des médias. Les demandes sont servies dans leur ordre
 * d'arrivée ; au-delà de {@code argos.veille-web.analyses-attente-max} sans place, le travail n'est pas commencé et
 * {@link AnalysesOccupees} est levée.
 *
 * <p>Une place ne se prend pas depuis un travail qui en occupe déjà une. Elle ne se prend jamais sous le verrou de
 * collecte d'une source, qui tient une connexion du pool pendant toute sa durée.
 */
@ApplicationScoped
public class PlacesAnalyse {

    /** Réglage du nombre de places d'analyse, lu aussi par {@link ContenusEnMemoire}, et sa valeur par défaut. */
    static final String PLACES_MAX = "argos.veille-web.analyses-simultanees-max";
    static final String PLACES_MAX_DEFAUT = "1";

    /** Réglage de l'attente d'une place, délai conseillé de tout refus, et sa valeur par défaut. */
    static final String ATTENTE_MAX = "argos.veille-web.analyses-attente-max";
    static final String ATTENTE_MAX_DEFAUT = "PT20S";

    @ConfigProperty(name = PLACES_MAX, defaultValue = PLACES_MAX_DEFAUT)
    int simultaneesMax;

    @ConfigProperty(name = ATTENTE_MAX, defaultValue = ATTENTE_MAX_DEFAUT)
    Duration attenteMax;

    private Semaphore places;

    @PostConstruct
    void initialiser() {
        places = new Semaphore(simultaneesMax, true);
    }

    /**
     * Exécute {@code travail} dans une place d'analyse, rendue à sa fin, qu'il réussisse ou échoue.
     *
     * @throws AnalysesOccupees si aucune place ne se libère dans le délai d'attente, ou si l'attente est interrompue
     */
    public <T> T occuper(Supplier<T> travail) {
        prendre();
        try {
            return travail.get();
        } finally {
            places.release();
        }
    }

    private void prendre() {
        try {
            if (!places.tryAcquire(attenteMax.toNanos(), TimeUnit.NANOSECONDS)) {
                throw new AnalysesOccupees(attenteMax);
            }
        } catch (InterruptedException interruption) {
            Thread.currentThread().interrupt();
            throw new AnalysesOccupees(attenteMax, interruption);
        }
    }
}
