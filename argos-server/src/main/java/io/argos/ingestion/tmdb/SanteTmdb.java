package io.argos.ingestion.tmdb;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;

import io.argos.ingestion.SanteSource;
import io.argos.observabilite.SanteDetaillee;
import io.smallrye.health.api.HealthGroup;

/**
 * Contrôle d'exploitation {@value #NOM} du groupe détaillé ({@link SanteDetaillee}) : état de la clé et des derniers appels
 * à TMDB ({@link SanteSource}). L'état est {@code non-configure} sans clé, {@code degrade} à partir de
 * {@value SanteSource#SEUIL_DEGRADE} échecs consécutifs, {@code nominal} sinon ; le contrôle reste {@code UP}, la recherche et
 * la collecte des entités n'étant pas vitales. La clé n'est jamais rendue.
 */
@HealthGroup(SanteDetaillee.GROUPE)
@ApplicationScoped
public class SanteTmdb implements HealthCheck {

    /** Nom du contrôle. */
    public static final String NOM = "source-tmdb";

    @Inject
    EtatTmdb etat;

    @Inject
    ClientTmdb client;

    @Override
    public HealthCheckResponse call() {
        return SanteSource.reponse(NOM, client.configure(), etat);
    }
}
