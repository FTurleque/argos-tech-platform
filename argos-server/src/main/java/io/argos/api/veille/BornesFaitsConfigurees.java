package io.argos.api.veille;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

import org.eclipse.microprofile.config.inject.ConfigProperty;

/** Bornes d'affichage des faits (`argos.veille.faits.*`), partagées par « Ma veille » et « Actualités » (PRF-11). */
@ApplicationScoped
class BornesFaitsConfigurees {

    @Produces
    @Singleton
    BornesFaits bornes(@ConfigProperty(name = "argos.veille.faits.extrait-max", defaultValue = "400") int extraitMax,
            @ConfigProperty(name = "argos.veille.faits.paquets-max", defaultValue = "5") int paquetsMax,
            @ConfigProperty(name = "argos.veille.faits.versions-max", defaultValue = "10") int versionsMax) {
        return new BornesFaits(extraitMax, paquetsMax, versionsMax);
    }
}
