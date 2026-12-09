package io.argos.ingestion.tmdb;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponseBuilder;

import io.argos.observabilite.SanteDetaillee;
import io.smallrye.health.api.HealthGroup;

/**
 * Contrôle d'exploitation {@value #NOM} du groupe détaillé ({@link SanteDetaillee}) : état de la clé et des derniers appels
 * à TMDB. L'état est {@code non-configure} sans clé, {@code degrade} à partir de {@value #SEUIL_DEGRADE} échecs consécutifs,
 * {@code nominal} sinon ; le contrôle reste {@code UP}, la recherche et la collecte des entités n'étant pas vitales. La clé
 * n'est jamais rendue.
 */
@HealthGroup(SanteDetaillee.GROUPE)
@ApplicationScoped
public class SanteTmdb implements HealthCheck {

    /** Nom du contrôle. */
    public static final String NOM = "source-tmdb";

    /** Nombre d'échecs consécutifs à partir duquel la source est dite dégradée. */
    static final int SEUIL_DEGRADE = 3;

    @Inject
    EtatTmdb etat;

    @Inject
    ClientTmdb client;

    @Override
    public HealthCheckResponse call() {
        HealthCheckResponseBuilder reponse = HealthCheckResponse.named(NOM).up();
        if (!client.configure()) {
            return reponse.withData("etat", "non-configure").build();
        }
        etat.derniereReussite().ifPresent(instant -> reponse.withData("derniere-reponse", instant.toString()));
        etat.derniereErreur().ifPresent(motif -> reponse.withData("derniere-erreur", motif.name()));
        int echecs = etat.echecsConsecutifs();
        reponse.withData("echecs-consecutifs", echecs);
        return reponse.withData("etat", echecs >= SEUIL_DEGRADE ? "degrade" : "nominal").build();
    }
}
