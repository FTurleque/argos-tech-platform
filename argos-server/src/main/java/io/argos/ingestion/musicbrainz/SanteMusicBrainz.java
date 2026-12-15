package io.argos.ingestion.musicbrainz;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;

import io.argos.ingestion.SanteSource;
import io.argos.observabilite.SanteDetaillee;
import io.smallrye.health.api.HealthGroup;

/**
 * Contrôle d'exploitation {@value #NOM} du groupe détaillé ({@link SanteDetaillee}) : état du contact et des derniers appels
 * à MusicBrainz ({@link SanteSource}), avec le nombre de réponses de limitation de débit ({@code reponses-limitees}). L'état
 * est {@code non-configure} sans contact, {@code degrade} à partir de {@value SanteSource#SEUIL_DEGRADE} échecs consécutifs,
 * {@code nominal} sinon ; le contrôle reste {@code UP}, la recherche et la collecte des entités n'étant pas vitales. Le
 * contact n'est jamais rendu.
 */
@HealthGroup(SanteDetaillee.GROUPE)
@ApplicationScoped
public class SanteMusicBrainz implements HealthCheck {

    /** Nom du contrôle. */
    public static final String NOM = "source-musicbrainz";

    @Inject
    EtatMusicBrainz etat;

    @Inject
    ParametresMusicBrainz parametres;

    @Override
    public HealthCheckResponse call() {
        return SanteSource.reponse(NOM, parametres.configure(), etat,
                reponse -> reponse.withData("reponses-limitees", etat.reponses503()));
    }
}
