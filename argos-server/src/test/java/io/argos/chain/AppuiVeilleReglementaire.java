package io.argos.chain;

import static org.hamcrest.Matchers.equalTo;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;

import io.argos.testsupport.Api;
import io.argos.testsupport.ReglementaireFixtures;
import io.argos.testsupport.ReglementaireFixtures.Serie;
import io.argos.testsupport.TestDb;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

/**
 * Appui des tests de bornes et de refus de la veille réglementaire (capacité {@code veille-reglementaire}) : base remise à
 * zéro et espace créé avant chaque test, demandes à l'API et lecture du journal des refus.
 *
 * <p>Utilisateurs : hugo administre l'espace ; ines (contributrice) est experte du domaine « carrière » ; jules (lecteur)
 * n'est expert d'aucun domaine ; karim n'est pas membre.
 */
abstract class AppuiVeilleReglementaire {

    static final String FICHES = "/api/v1/reglementaire/fiches";
    static final LocalDate PUBLICATION = LocalDate.of(2026, 11, 20);
    static final LocalDate EFFET = LocalDate.of(2027, 1, 1);

    @Inject
    TestDb baseDeTest;

    @Inject
    ReglementaireFixtures reg;

    @Inject
    Clock horloge;

    UUID espace;
    UUID ines;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("hugo", "Espace RH réglementaire");
        Api.ajouterMembre("hugo", espace.toString(), "ines", "CONTRIBUTEUR");
        Api.ajouterMembre("hugo", espace.toString(), "jules", "LECTEUR");
        Api.assurerCompte("karim");
        ines = Api.compte("ines");
        reg.domaine(espace, "carriere", "Carrière", ines);
        reg.expert(espace, "carriere", ines);
    }

    /** Chemin d'une route de l'espace, par exemple {@code /domaines}. */
    String chemin(String suite) {
        return "/api/v1/reglementaire/espaces/" + espace + suite;
    }

    /** Remplacement demandé sur une route de l'espace. */
    ValidatableResponse remplacer(String utilisateur, String suite, Map<String, ?> corps) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(corps).when().put(chemin(suite)).then();
    }

    /** Contrôle un refus de saisie : 400 {@code DONNEE_INVALIDE} sur l'attribut donné. */
    static void verifierSaisieRefusee(ValidatableResponse reponse, String attribut) {
        reponse.statusCode(400).body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo(attribut));
    }

    /** Série de fiches de l'espace, rattachées au domaine, dans l'état donné. */
    void poser(String bloc, int nombre, String domaine, String etatValidation) {
        reg.serie(espace, domaine, etatValidation, new Serie(bloc, nombre, PUBLICATION, EFFET, ines));
    }

    /** Refus journalisés de l'utilisateur pour ce motif, méthode et chemin demandés, dans l'ordre alphabétique. */
    List<String> refus(String utilisateur, String motif) {
        return baseDeTest.strings("SELECT ressource FROM refus_acces WHERE compte_id = ? AND motif = ? ORDER BY ressource",
                Api.compte(utilisateur), motif);
    }
}
