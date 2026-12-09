package io.argos.api.veille;

import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.JeuRecherche;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Faits de la source d'une actualité (PRF-11-S3, -S4, -S7) dans {@code GET /api/v1/me/actualites} : extrait en texte
 * brut borné, sans paquet ni action ; aucun fait fabriqué quand la source ne donne que le titre.
 */
@QuarkusTest
class ActualitesFaitsTest {

    private static final String ACTUALITES = "/api/v1/me/actualites";
    private static final Instant JOUR = Instant.parse("2026-11-20T10:00:00Z");
    private static final int EXTRAIT_MAX = 400;

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuRecherche jeu;

    private UUID source;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        source = jeu.sourcePersonnelle(Api.compte("lina"));
    }

    /** PRF-11-S3 : la source ne donne que le titre, l'élément ne porte aucun extrait. */
    @Test
    void prf11S3SourceSansTexteAucunExtraitFabrique() {
        jeu.actualite(source, "Titre seul", "", "https://exemple.test/titre", JOUR);
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items[0].titre", equalTo("Titre seul"))
                .body("items[0].faits.extrait", nullValue())
                .body("items[0].faits.paquets", empty())
                .body("items[0].faits.autresPaquets", equalTo(0))
                .body("items[0].faits.action", nullValue());
    }

    /** PRF-11-S3 : un texte réduit à des blancs ne donne pas non plus d'extrait. */
    @Test
    void prf11S3TexteDeBlancsAucunExtrait() {
        jeu.actualite(source, "Titre et blancs", "   \n\t ", null, JOUR);
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items[0].faits.extrait", nullValue());
    }

    /** PRF-11 : un texte court est repris tel quel, blancs réunis. */
    @Test
    void texteCourtRepris() {
        jeu.actualite(source, "Court", "Une   phrase\ncourte.", null, JOUR);
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items[0].faits.extrait", equalTo("Une phrase courte."));
    }

    /** PRF-11-S7 : un texte de plus de 400 caractères est coupé entre deux mots, 400 caractères au plus. */
    @Test
    void prf11S7TexteLongCoupeEntreDeuxMots() {
        String texte = "mot ".repeat(200).strip();
        jeu.actualite(source, "Long", texte, null, JOUR);
        String extrait = Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .extract().jsonPath().getString("items[0].faits.extrait");
        assertTrue(extrait.codePointCount(0, extrait.length()) <= EXTRAIT_MAX, "extrait de " + extrait.length());
        assertTrue(extrait.endsWith("mot…"), extrait);
        assertEquals(texte.substring(0, 3), extrait.substring(0, 3));
    }

    /** PRF-11-S4 : l'extrait est un texte, le serveur ne le rend jamais en HTML. */
    @Test
    void prf11S4ExtraitRestePourLeRenduCommeTexte() {
        jeu.actualite(source, "Balisé", "Voir <b>ceci</b> & cela", null, JOUR);
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items[0].faits.extrait", equalTo("Voir <b>ceci</b> & cela"));
    }

    /** Le contenu cité déjà livré par la page reste inchangé : champ ajouté seulement. */
    @Test
    void contenuCiteInchange() {
        jeu.actualite(source, "Contenu", "Texte de la source.", null, JOUR);
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items[0].contenu.texte", equalTo("Texte de la source."))
                .body("items[0].contenu.fiable", equalTo(false));
    }
}
