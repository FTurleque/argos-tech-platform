package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/** Copie locale et résolution des entités (ENT-01-S1 à S3). */
@QuarkusTest
class RegistreEntitesTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-09T08:30:00Z");

    @Inject
    TestDb baseDeTest;

    @Inject
    RegistreEntites registre;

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

    /** ENT-01-S1 : deux homonymes ont deux identifiants ; résoudre l'un ne crée aucune copie de l'autre. */
    @Test
    void ent01S1Homonymes() {
        Optional<Entite> premiere = registre.resoudre(identifiant("tmdb-personne:101"));

        assertEquals("tmdb-personne:101", premiere.orElseThrow().identifiant().texte());
        assertEquals(List.of("tmdb-personne:101"), baseDeTest.strings("SELECT identifiant FROM entite"));
        assertEquals("tmdb-personne:202", registre.resoudre(identifiant("tmdb-personne:202")).orElseThrow().identifiant().texte());
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM entite WHERE nom = 'Sigourney Weaver'"));
    }

    /**
     * ENT-01-S2 : la copie locale ne garde que le nom, le type, les identifiants, les alias, leurs formes normalisées pour la
     * recherche (ENT-21), la date de mise à jour et celle du dernier suivi.
     */
    @Test
    void ent01S2CopieMinimale() {
        try (Substitution horloge = Substitution.remplacer(registre, "horloge",
                new HorlogeReglable(MAINTENANT, ZoneOffset.UTC))) {
            registre.resoudre(identifiant("tmdb-personne:101"));
        }

        Entite copie = registre.trouver(identifiant("tmdb-personne:101")).orElseThrow();
        assertEquals("Sigourney Weaver", copie.nom());
        assertEquals(List.of("Susan Weaver"), copie.alias());
        assertEquals(Map.of("imdb", "nm0000244"), copie.identifiantsExternes());
        assertEquals(MAINTENANT, copie.misAJourLe());
        assertEquals("PERSONNE", baseDeTest.string("SELECT type FROM entite"));
        assertEquals(List.of("alias", "alias_normalises", "identifiant", "identifiants_externes", "mis_a_jour_le", "nom",
                "nom_normalise", "parutions_collectees_le", "source", "suivie_le", "type"),
                baseDeTest.strings("""
                        SELECT column_name FROM information_schema.columns
                        WHERE table_schema = 'public' AND table_name = 'entite' ORDER BY column_name
                        """));
    }

    /** La copie locale répond sans interroger la source une seconde fois. */
    @Test
    void uneEntiteConnueLocalementNInterrogePasLaSource() {
        registre.resoudre(identifiant("tmdb-film:348"));
        registre.resoudre(identifiant("tmdb-film:348"));

        assertEquals(1, source.appels());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite"));
    }

    /** Une entité que la source ne connaît pas n'est pas copiée. */
    @Test
    void uneEntiteInconnueDeLaSourceNEstPasCopiee() {
        assertTrue(registre.resoudre(identifiant("tmdb-film:999999")).isEmpty());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite"));
        assertTrue(registre.trouver(identifiant("tmdb-film:999999")).isEmpty());
    }

    /** ENT-01-S3 : la source de l'identifiant donne le type de la copie. */
    @Test
    void ent01S3LeTypeVientDeLaSource() {
        registre.resoudre(identifiant("tmdb-film:348"));
        registre.resoudre(identifiant("tmdb-collection:8091"));

        assertEquals(List.of("COLLECTION", "FILM"), baseDeTest.strings("SELECT type FROM entite ORDER BY type"));
        assertEquals(List.of("tmdb-collection", "tmdb-film"), baseDeTest.strings("SELECT source FROM entite ORDER BY source"));
    }

    /** Les noms d'une liste d'entités se lisent en une fois ; une entité sans copie est absente. */
    @Test
    void lesNomsDesEntitesSeLisentEnUneFois() {
        registre.resoudre(identifiant("tmdb-film:348"));
        registre.resoudre(identifiant("tmdb-personne:101"));

        Map<IdentifiantEntite, String> noms = registre.noms(List.of(identifiant("tmdb-film:348"),
                identifiant("tmdb-personne:101"), identifiant("tmdb-serie:1")));

        assertEquals(Map.of(identifiant("tmdb-film:348"), "Alien", identifiant("tmdb-personne:101"), "Sigourney Weaver"), noms);
    }

    /** Une entité sans lien observé se déplie en elle-même (les univers et les liens : {@code UniversEntitesTest}). */
    @Test
    void uneEntiteSeDepliePourElleMeme() {
        assertEquals(List.of(identifiant("tmdb-film:348")),
                registre.deplier(identifiant("tmdb-film:348"), EnumSet.noneOf(FonctionPersonne.class)));
    }
}
