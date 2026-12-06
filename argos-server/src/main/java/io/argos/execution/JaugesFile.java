package io.argos.execution;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import io.micrometer.core.instrument.MeterRegistry;

import io.argos.observabilite.JaugesParEtat;

/**
 * Jauge de profondeur d'une file persistante de signaux, ventilée par état ({@code echus}, {@code reportes},
 * {@code abandonnes}) et relevée par le traitement de la file en fin de passage.
 */
public final class JaugesFile {

    private final AtomicLong echus = new AtomicLong();
    private final AtomicLong reportes = new AtomicLong();
    private final AtomicLong abandonnes = new AtomicLong();

    private JaugesFile() {
    }

    /** Enregistre la jauge {@code nom} au registre ; le traitement conserve l'objet rendu pour la relever. */
    public static JaugesFile enregistrer(MeterRegistry registre, String nom, String description) {
        JaugesFile jauges = new JaugesFile();
        JaugesParEtat.enregistrer(registre, nom, description,
                Map.of("echus", jauges.echus, "reportes", jauges.reportes, "abandonnes", jauges.abandonnes));
        return jauges;
    }

    /** Publie la profondeur relevée. */
    public void relever(FileAttente.Profondeur profondeur) {
        echus.set(profondeur.echus());
        reportes.set(profondeur.reportes());
        abandonnes.set(profondeur.abandonnes());
    }
}
