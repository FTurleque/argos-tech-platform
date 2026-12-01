package io.argos.observabilite;

import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;

/** Jauges d'une même métrique ventilée par l'étiquette {@code etat}, par exemple la profondeur d'une file. */
public final class JaugesParEtat {

    private static final String ETIQUETTE_ETAT = "etat";

    private JaugesParEtat() {
    }

    /**
     * Enregistre une jauge par état. Le registre ne retient pas les compteurs : l'appelant les conserve.
     *
     * @param nom nom de la métrique
     * @param description description de la métrique
     * @param compteurs valeur courante de chaque état
     */
    public static void enregistrer(MeterRegistry registre, String nom, String description, Map<String, AtomicLong> compteurs) {
        compteurs.forEach((etat, valeur) -> Gauge.builder(nom, valeur, AtomicLong::get).description(description)
                .tag(ETIQUETTE_ETAT, etat).register(registre));
    }
}
