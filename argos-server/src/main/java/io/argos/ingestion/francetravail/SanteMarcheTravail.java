package io.argos.ingestion.francetravail;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;

import io.argos.ingestion.SanteSource;
import io.argos.observabilite.SanteDetaillee;
import io.smallrye.health.api.HealthGroup;

/**
 * Contrôle d'exploitation {@value #NOM} du groupe détaillé ({@link SanteDetaillee}) : état de la configuration et des derniers
 * appels à l'API Marché du travail de France Travail ({@link SanteSource}). L'état est {@code non-configure} sans adresses ni
 * identifiants, {@code degrade} à partir de {@value SanteSource#SEUIL_DEGRADE} échecs consécutifs, {@code nominal} sinon ; le
 * contrôle reste {@code UP}, la collecte des baromètres n'étant pas vitale. Ni identifiant, ni secret, ni jeton, ni métier,
 * ni territoire n'est rendu.
 */
@HealthGroup(SanteDetaillee.GROUPE)
@ApplicationScoped
public class SanteMarcheTravail implements HealthCheck {

    /** Nom du contrôle. */
    public static final String NOM = "source-marche-travail";

    @Inject
    EtatMarcheTravail etat;

    @Inject
    ClientMarcheTravail client;

    @Override
    public HealthCheckResponse call() {
        return SanteSource.reponse(NOM, client.configure(), etat);
    }
}
