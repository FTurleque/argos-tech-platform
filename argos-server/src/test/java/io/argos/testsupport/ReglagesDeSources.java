package io.argos.testsupport;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.eclipse.microprofile.config.Config;

import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfigBuilder;

/**
 * Réglages des sources TMDB et MusicBrainz pour les clients qu'un test construit lui-même : son adresse, une seconde de
 * délai, 1 024 octets de réponse, et un débit, des attentes et un nombre de pages propres aux tests. Un test y écrit ses
 * écarts, puis en tire sa configuration.
 */
public final class ReglagesDeSources {

    private static final int ORDINAL_SOURCE = 100;

    private final String prefixe;
    private final Map<String, String> proprietes = new HashMap<>();

    private ReglagesDeSources(String prefixe, String url) {
        this.prefixe = prefixe;
        avec("url", url).avec("delai", "PT1S").avec("taille-max-octets", 1024);
    }

    public static ReglagesDeSources tmdb(String url, Optional<String> cle) {
        ReglagesDeSources reglages = new ReglagesDeSources("argos.entites.tmdb", url).avec("debit-par-seconde", 10);
        cle.ifPresent(valeur -> reglages.avec("cle", valeur));
        return reglages;
    }

    public static ReglagesDeSources musicBrainz(String url, Optional<String> contact) {
        ReglagesDeSources reglages = new ReglagesDeSources("argos.entites.musicbrainz", url).avec("intervalle", "PT1S")
                .avec("attente-recherche", "PT1S").avec("pages-max", 3);
        contact.ifPresent(valeur -> reglages.avec("contact", valeur));
        return reglages;
    }

    /** Règle la propriété {@code nom} de la source. */
    public ReglagesDeSources avec(String nom, Object valeur) {
        proprietes.put(prefixe + "." + nom, valeur.toString());
        return this;
    }

    public Config configuration() {
        Map<String, String> toutes = new HashMap<>(proprietes);
        toutes.put("quarkus.application.version", "1.2.3");
        return new SmallRyeConfigBuilder().withSources(new PropertiesConfigSource(toutes, "essai", ORDINAL_SOURCE)).build();
    }
}
