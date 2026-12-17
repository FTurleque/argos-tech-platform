package io.argos.signal.opportunite;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.argos.ingestion.web.LecteurFlux;
import io.argos.ingestion.web.RecuperateurWeb;

/** Lecture des opportunités d'un flux : au plus {@code argos.profil-artiste.elements-max} éléments, les premiers du flux. */
class LectureFluxOpportunitesTest {

    @ParameterizedTest
    @CsvSource({"3, 2", "2, 2", "1, 1"})
    void seulsLesPremiersElementsDuFluxSontLus(int publies, int attendus) {
        CollecteOpportunites collecte = new CollecteOpportunites();
        collecte.lecteurFlux = new LecteurFlux();
        collecte.elementsMax = 2;

        List<CollecteOpportunites.OpportuniteLue> lus = collecte.lire(source(), null, flux(publies));

        assertEquals(rangs(attendus), lus.stream().map(CollecteOpportunites.OpportuniteLue::titre).toList());
    }

    @Test
    void unFluxSansElementNeDonneAucuneOpportunite() {
        CollecteOpportunites collecte = new CollecteOpportunites();
        collecte.lecteurFlux = new LecteurFlux();
        collecte.elementsMax = 2;

        assertEquals(List.of(), collecte.lire(source(), null, flux(0)));
    }

    private static List<String> rangs(int nombre) {
        return IntStream.rangeClosed(1, nombre).mapToObj(rang -> "Appel " + rang).toList();
    }

    private static SourceProfil source() {
        return new SourceProfil(UUID.randomUUID(), "artiste", "FLUX", "https://exemple.test/flux", "Appels à projets", null,
                List.of(), List.of(), null, null, null, null, null, "ACTIVE", null, null, Instant.EPOCH);
    }

    private static RecuperateurWeb.Contenu flux(int publies) {
        String elements = IntStream.rangeClosed(1, publies)
                .mapToObj(rang -> "<item><title>Appel " + rang + "</title><link>https://exemple.test/" + rang + "</link></item>")
                .collect(Collectors.joining());
        String flux = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><rss version=\"2.0\"><channel><title>Appels</title>" + elements
                + "</channel></rss>";
        return new RecuperateurWeb.Contenu(URI.create("https://exemple.test/flux"), "application/rss+xml",
                flux.getBytes(StandardCharsets.UTF_8));
    }
}
