package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

/** Format {@code <source>:<identifiant>} d'une entité (ENT-01, ABO-11-S3). */
class IdentifiantEntiteTest {

    /**
     * ENT-01-S3, ENT-12 : les sources ouvertes de TMDB et de MusicBrainz et les fiches locales de l'exploitant sont les
     * seules sources.
     */
    @Test
    void ent01S3SourcesDIdentifiant() {
        List<String> sources = List.of("tmdb-personne", "tmdb-film", "tmdb-collection", "tmdb-serie", "tmdb-societe",
                "tmdb-fournisseur", "mb-artiste", "mb-label", "univers", "media");

        assertEquals(sources, java.util.Arrays.stream(SourceEntite.values()).map(SourceEntite::code).toList());
    }

    /** Une source désigne le type de l'entité. */
    @Test
    void laSourceDonneLeType() {
        assertEquals(TypeEntite.PERSONNE, SourceEntite.TMDB_PERSONNE.type());
        assertEquals(TypeEntite.FILM, SourceEntite.TMDB_FILM.type());
        assertEquals(TypeEntite.COLLECTION, SourceEntite.TMDB_COLLECTION.type());
        assertEquals(TypeEntite.SERIE, SourceEntite.TMDB_SERIE.type());
        assertEquals(TypeEntite.SOCIETE, SourceEntite.TMDB_SOCIETE.type());
        assertEquals(TypeEntite.PLATEFORME, SourceEntite.TMDB_FOURNISSEUR.type());
        assertEquals(TypeEntite.ARTISTE, SourceEntite.MB_ARTISTE.type());
        assertEquals(TypeEntite.LABEL, SourceEntite.MB_LABEL.type());
        assertEquals(TypeEntite.UNIVERS, SourceEntite.UNIVERS.type());
        assertEquals(TypeEntite.MEDIA, SourceEntite.MEDIA.type());
    }

    /** ENT-12 : un artiste ou un label est désigné par son MBID, UUID de 36 caractères en minuscules. */
    @Test
    void ent12UnIdentifiantMusicalEstUnMbid() {
        String mbid = "5b11f4ce-a62d-471e-81fc-a69a8278c7da";

        assertEquals("mb-artiste:" + mbid, IdentifiantEntite.analyser("mb-artiste:" + mbid).orElseThrow().texte());
        assertEquals(TypeEntite.LABEL, IdentifiantEntite.analyser("mb-label:" + mbid).orElseThrow().source().type());
        for (String mauvais : List.of("mb-artiste:348", "mb-artiste:" + mbid.toUpperCase(java.util.Locale.ROOT),
                "mb-artiste:" + mbid + "0", "mb-artiste:" + mbid.substring(1), "mb-label:nirvana",
                "mb-label:../../etc/passwd", "mb-artiste:5b11f4ce-a62d-471e-81fc-a69a8278c7dg")) {
            assertTrue(IdentifiantEntite.analyser(mauvais).isEmpty(), "« " + mauvais + " » devrait être refusé");
        }
        assertTrue(IdentifiantEntite.analyser("tmdb-film:" + mbid).isEmpty());
        assertTrue(IdentifiantEntite.analyser("univers:" + mbid).isPresent(), "un nom local peut contenir des tirets et chiffres");
    }

    @Test
    void unIdentifiantBienFormeSeLitEtSeReecrit() {
        Optional<IdentifiantEntite> film = IdentifiantEntite.analyser("tmdb-film:348");
        Optional<IdentifiantEntite> univers = IdentifiantEntite.analyser("univers:star-wars");

        assertEquals(SourceEntite.TMDB_FILM, film.orElseThrow().source());
        assertEquals("348", film.orElseThrow().valeur());
        assertEquals("tmdb-film:348", film.orElseThrow().texte());
        assertEquals("univers:star-wars", univers.orElseThrow().texte());
    }

    /** ABO-11-S3 : un identifiant sans source, de source inconnue ou de valeur illisible est mal formé. */
    @Test
    void abo11S3IdentifiantMalForme() {
        for (String mauvais : List.of("star-wars", "", " ", "tmdb-film:", ":348", "tmdb-film:abc", "tmdb-film:-4",
                "tmdb-film:348:1", "inconnue:348", "univers:Star Wars", "univers:-alien", "media:mad movies",
                "TMDB-FILM:348", "tmdb-film:" + "9".repeat(40))) {
            assertTrue(IdentifiantEntite.analyser(mauvais).isEmpty(), "« " + mauvais + " » devrait être refusé");
        }
        assertTrue(IdentifiantEntite.analyser(null).isEmpty());
    }

    /**
     * Un identifiant de TMDB tient en dix chiffres : plus long, il déborderait la lecture numérique de la collecte et
     * arrêterait le passage pour toutes les entités suivantes.
     */
    @Test
    void unIdentifiantDeTmdbDeOnzeChiffresEstRefuse() {
        assertTrue(IdentifiantEntite.analyser("tmdb-film:9999999999").isPresent());
        for (String source : List.of("tmdb-film", "tmdb-serie", "tmdb-personne", "tmdb-collection", "tmdb-societe")) {
            assertTrue(IdentifiantEntite.analyser(source + ":10000000000").isEmpty(), source);
            assertTrue(IdentifiantEntite.analyser(source + ":99999999999999999999").isEmpty(), source);
        }
    }
}
