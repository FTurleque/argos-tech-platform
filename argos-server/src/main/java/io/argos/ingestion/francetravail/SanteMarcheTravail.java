package io.argos.ingestion.francetravail;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponseBuilder;

import io.argos.observabilite.SanteDetaillee;
import io.smallrye.health.api.HealthGroup;

/**
 * Contrôle d'exploitation {@value #NOM} du groupe détaillé ({@link SanteDetaillee}) : état de la configuration et des derniers
 * appels à l'API Marché du travail de France Travail. L'état est {@code non-configure} sans adresses ni identifiants,
 * {@code degrade} à partir de {@value #SEUIL_DEGRADE} échecs consécutifs, {@code nominal} sinon ; le contrôle reste {@code UP},
 * la collecte des baromètres n'étant pas vitale. Ni identifiant, ni secret, ni jeton, ni métier, ni territoire n'est rendu.
 */
@HealthGroup(SanteDetaillee.GROUPE)
@ApplicationScoped
public class SanteMarcheTravail implements HealthCheck {

    /** Nom du contrôle. */
    public static final String NOM = "source-marche-travail";

    /** Nombre d'échecs consécutifs à partir duquel la source est dite dégradée. */
    static final int SEUIL_DEGRADE = 3;

    @Inject
    EtatMarcheTravail etat;

    @Inject
    ClientMarcheTravail client;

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
