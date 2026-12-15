package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.musicbrainz.DonneesMusicBrainz;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Formes normalisées écrites avec la copie (ENT-21-S3, INV-1 et INV-2 de filtrer-recherche-entites-en-base) : chacune des
 * trois écritures d'une copie (résolution, collecte musicale, œuvres d'une collecte) pose, dans la même instruction, le nom
 * et chaque alias passés par {@code TexteComparable.normaliser}.
 */
@QuarkusTest
class NomsNormalisesEntitesTest {

    private static final Instant INSTANT = Instant.parse("2026-12-15T08:00:00Z");
    private static final String MBID = "4d6f1a2b-3c4d-4e5f-8a9b-0c1d2e3f4a5b";
    private static final String ARTISTE = "mb-artiste:" + MBID;
    private static final String FORMES = "SELECT coalesce(nom_normalise, 'NULL') || '|' || coalesce(alias_normalises::text, 'NULL')"
            + " FROM entite WHERE identifiant = ?";

    @Inject
    TestDb baseDeTest;

    @Inject
    RegistreEntites registre;

    @Inject
    StockMusique musique;

    @Inject
    StockOeuvres oeuvres;

    @Inject
    RechercheEntites recherche;

    @Inject
    SourceEntitesDeTest source;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        source.remettreAZero();
    }

    private static IdentifiantEntite identifiant(String texte) {
        return IdentifiantEntite.analyser(texte).orElseThrow();
    }

    private List<String> trouves(String texte) {
        return recherche.chercher(texte, TypeEntite.ARTISTE).resultats().stream()
                .map(resultat -> resultat.identifiant().texte()).toList();
    }

    /** INV-1 : la copie écrite à la première résolution porte le nom et l'alias normalisés, accents retirés. */
    @Test
    void laResolutionEcritLesFormesNormalisees() {
        registre.resoudre(identifiant("tmdb-film:348"));

        assertEquals("alien|{\"alien, le huitieme passager\"}", baseDeTest.string(FORMES, "tmdb-film:348"));
    }

    /** ENT-21-S3 : la collecte des parutions renomme « Prince » en « The Artist » : seul le nouveau nom la retrouve. */
    @Test
    void ent21S3LaCollecteMusicaleRenommeLaCopieAvecSesFormes() {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, nom_normalise, alias_normalises, mis_a_jour_le)
                VALUES (?, 'mb-artiste', 'ARTISTE', 'Prince', 'prince', '{}', now())
                """, ARTISTE);
        assertEquals(List.of(ARTISTE), trouves("prince"));

        musique.enregistrer(identifiant(ARTISTE), new DonneesMusicBrainz.Identite(MBID, "The Artist", List.of(), false),
                List.of(), INSTANT);

        assertEquals("the artist|{}", baseDeTest.string(FORMES, ARTISTE));
        assertEquals(List.of(ARTISTE), trouves("artist"));
        assertEquals(List.of(), trouves("prince"));
    }

    /** INV-1 : la collecte musicale normalise aussi chaque alias, dans leur ordre. */
    @Test
    void laCollecteMusicaleNormaliseChaqueAlias() {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES (?, 'mb-artiste', 'ARTISTE', 'Bjork', now())
                """, ARTISTE);

        musique.enregistrer(identifiant(ARTISTE), new DonneesMusicBrainz.Identite(MBID, " Björk ",
                List.of("Björk Guðmundsdóttir", "BJÖRK"), false), List.of(), INSTANT);

        assertEquals("bjork|{\"bjork guðmundsdottir\",bjork}", baseDeTest.string(FORMES, ARTISTE));
    }

    /** INV-1 : l'œuvre qu'une collecte crée ou renomme porte la forme normalisée de son titre, sans alias. */
    @Test
    void lesOeuvresDUneCollecteEcriventLeurFormeNormalisee() {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES ('tmdb-collection:8091', 'tmdb-collection', 'COLLECTION', 'Alien (saga)', now())
                """);
        IdentifiantEntite collection = identifiant("tmdb-collection:8091");

        oeuvres.enregistrerLiens(collection, List.of(new StockOeuvres.LienOeuvre(identifiant("tmdb-film:679"),
                "Aliens, le Retour", "")), INSTANT);
        assertEquals("aliens, le retour|{}", baseDeTest.string(FORMES, "tmdb-film:679"));

        oeuvres.enregistrerLiens(collection, List.of(new StockOeuvres.LienOeuvre(identifiant("tmdb-film:679"),
                "Aliens : Édition spéciale", "")), INSTANT);
        assertEquals("aliens : edition speciale|{}", baseDeTest.string(FORMES, "tmdb-film:679"));
    }

    /** INV-2 : une œuvre pas encore reprise que la collecte renomme reste à reprendre, ses deux formes nulles ensemble. */
    @Test
    void uneOeuvreNonRepriseRenommeeResteAReprendre() {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, alias, mis_a_jour_le) VALUES
                ('tmdb-collection:8091', 'tmdb-collection', 'COLLECTION', 'Alien (saga)', '{}', now()),
                ('tmdb-film:679', 'tmdb-film', 'FILM', 'Aliens', '{"Aliens, le Retour"}', now())
                """);

        oeuvres.enregistrerLiens(identifiant("tmdb-collection:8091"), List.of(new StockOeuvres.LienOeuvre(
                identifiant("tmdb-film:679"), "Aliens : Édition spéciale", "")), INSTANT);

        assertEquals("Aliens : Édition spéciale", baseDeTest.string("SELECT nom FROM entite WHERE identifiant = 'tmdb-film:679'"));
        assertEquals("NULL|NULL", baseDeTest.string(FORMES, "tmdb-film:679"));
    }
}
