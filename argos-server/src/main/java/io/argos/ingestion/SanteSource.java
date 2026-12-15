package io.argos.ingestion;

import java.util.function.Consumer;

import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.HealthCheckResponseBuilder;

/**
 * Réponse du contrôle d'exploitation d'une source externe, dans le groupe détaillé : {@code non-configure} sans
 * configuration, {@code degrade} à partir de {@value #SEUIL_DEGRADE} échecs consécutifs, {@code nominal} sinon, avec la
 * dernière réponse, la dernière erreur et le nombre d'échecs consécutifs. Le contrôle reste {@code UP} : une source externe
 * n'est pas vitale. Aucun secret ni aucune adresse n'est rendu.
 */
public final class SanteSource {

    /** Nombre d'échecs consécutifs à partir duquel une source est dite dégradée. */
    public static final int SEUIL_DEGRADE = 3;

    private SanteSource() {
    }

    /** Réponse du contrôle {@code nom}, sans donnée propre à la source. */
    public static HealthCheckResponse reponse(String nom, boolean configure, EtatSource<?> etat) {
        return reponse(nom, configure, etat, complement -> {
            // aucune donnée propre à la source
        });
    }

    /**
     * Réponse du contrôle {@code nom}.
     *
     * @param complement données propres à la source, ajoutées seulement quand elle est configurée
     */
    public static HealthCheckResponse reponse(String nom, boolean configure, EtatSource<?> etat,
            Consumer<HealthCheckResponseBuilder> complement) {
        HealthCheckResponseBuilder reponse = HealthCheckResponse.named(nom).up();
        if (!configure) {
            return reponse.withData("etat", "non-configure").build();
        }
        etat.derniereReussite().ifPresent(instant -> reponse.withData("derniere-reponse", instant.toString()));
        etat.derniereErreur().ifPresent(motif -> reponse.withData("derniere-erreur", motif.name()));
        complement.accept(reponse);
        int echecs = etat.echecsConsecutifs();
        reponse.withData("echecs-consecutifs", echecs);
        return reponse.withData("etat", echecs >= SEUIL_DEGRADE ? "degrade" : "nominal").build();
    }
}
