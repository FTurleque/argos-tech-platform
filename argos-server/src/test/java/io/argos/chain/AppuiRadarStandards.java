package io.argos.chain;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import io.argos.alerting.RappelsRadar;
import io.argos.catalog.standard.ReferentielEspace;
import io.argos.catalog.sujet.CataloguesDeTest;
import io.argos.impact.RadarProjets;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.testsupport.Api;
import io.argos.testsupport.Asynchrone;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

/**
 * Appui des tests du référentiel des standards et du radar (capacité {@code radar-standards}) : base remise à zéro et
 * espace créé avant chaque test, dont « nina » est administratrice et « paul » lecteur, « marc » n'en étant pas membre ;
 * saisie d'une entrée du référentiel, projets et leur inventaire.
 */
abstract class AppuiRadarStandards {

    static final String SPRING = "pkg:maven/org.springframework.boot/spring-boot";
    static final String BIBLIO = "pkg:npm/biblio-ui";
    static final String POSTGRES = "pkg:generic/postgresql";

    @Inject
    TestDb baseDeTest;

    @Inject
    ReferentielEspace referentiel;

    @Inject
    RadarProjets radar;

    @Inject
    RappelsRadar rappels;

    @Inject
    ProjectDirectory projets;

    @Inject
    InventoryService inventaires;

    @Inject
    Clock horloge;

    @Inject
    Asynchrone asynchrone;

    UUID espace;
    UUID compteAdmin;
    UUID compteLecteur;
    UUID compteExterieur;

    private Substitution sansSujets;

    @BeforeEach
    void preparer() {
        // Ces scénarios portent sur le référentiel de l'espace : les produits des fiches de sujets n'y sont pas synchronisés.
        sansSujets = Substitution.remplacer(radar, "sujets", CataloguesDeTest.vide());
        baseDeTest.reset();
        espace = Api.nouvelEspace("nina", "Radar de Nina");
        Api.ajouterMembre("nina", espace.toString(), "paul", "LECTEUR");
        compteAdmin = Api.compte("nina");
        compteLecteur = Api.compte("paul");
        compteExterieur = Api.compte("marc");
    }

    @AfterEach
    void retablirLesSujets() {
        sansSujets.close();
    }

    String chemin(String suffixe) {
        return cheminDe(espace, suffixe);
    }

    static String cheminDe(UUID espaceId, String suffixe) {
        return "/api/v1/radar/espaces/" + espaceId + suffixe;
    }

    /** Enregistre l'entrée puis attend la fin de son annonce, asynchrone (RAD-07-S4, ARCH-0053). */
    ValidatableResponse enregistrer(String utilisateur, Map<String, Object> corps) {
        ValidatableResponse reponse = enregistrerSansAttendre(utilisateur, corps);
        asynchrone.attendre();
        return reponse;
    }

    ValidatableResponse enregistrerSansAttendre(String utilisateur, Map<String, Object> corps) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(corps).put(chemin("/standards")).then();
    }

    /** Demande de remplacement des jours de rappel de l'espace. */
    ValidatableResponse regler(String utilisateur, List<Integer> jours) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(Map.of("rappelsJours", jours))
                .put(chemin("/parametres")).then();
    }

    /** Décision demandée sur une suggestion, par la route de l'espace. */
    ValidatableResponse decider(String utilisateur, UUID suggestion, String decision) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(Map.of("decision", decision))
                .post(chemin("/suggestions/" + suggestion + "/decision")).then();
    }

    static Map<String, Object> saisie(String cle, String libelle, String statut, String version, String responsable,
            String justification, String dateRevue, String produit) {
        Map<String, Object> champs = new HashMap<>();
        champs.put("cle", cle);
        champs.put("libelle", libelle);
        champs.put("statut", statut);
        champs.put("versionRecommandee", version);
        champs.put("responsable", responsable);
        champs.put("justification", justification);
        champs.put("dateRevue", dateRevue);
        champs.put("produitCycleVie", produit);
        return champs;
    }

    UUID projet(UUID espaceId, String nom, String purl) {
        UUID id = projets.create(espaceId, nom, null, null);
        inventaires.importSbom(id, Fixtures.cyclonedx("1.6", Instant.now().minus(1, ChronoUnit.DAYS).toString(),
                List.<String[]>of(new String[] {"c0", purl}), List.of("c0")).getBytes(StandardCharsets.UTF_8), "ci");
        return id;
    }

    /** Refus d'accès journalisés (ACC-06). */
    long refusJournalises() {
        return baseDeTest.count("SELECT count(*) FROM refus_acces");
    }

    long rappelsDe(UUID compte) {
        return baseDeTest.count("SELECT count(*) FROM alerte WHERE nature = 'RAPPEL' AND compte_id = ?", compte);
    }

    long annonces() {
        return baseDeTest.count("SELECT count(*) FROM alerte WHERE nature = 'ANNONCE'");
    }
}
