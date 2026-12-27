package io.argos.chain;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import io.argos.horloge.LectureHeure;
import io.argos.testsupport.Api;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.RadarFixtures;
import io.argos.testsupport.RadarFixtures.Cycle;
import io.argos.testsupport.StubServer;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Bornes et refus du radar et du référentiel (RAD-02 à RAD-06, RAD-12 à RAD-14) : terme de chaque horizon, natures et
 * destinataires des rappels, changements non annoncés, jours de rappel admis, décision sur une suggestion et appelant d'un
 * autre espace. Chaque absence est appariée à une présence observée dans le même test.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class RadarBornesEtRefusTest extends AppuiRadarStandards {

    private static final String REVUE = "2027-06-30";
    private static final List<Integer> JOURS_PAR_DEFAUT = List.of(30, 7, 0);

    /** RAD-02-S4 : un non-membre ne modifie pas le référentiel : 404 journalisé, l'entrée reste en ADOPT. */
    @Test
    void rad02S4ModificationParUnAutreEspace() {
        adopterSpring(null);
        long refus = refusJournalises();

        enregistrer("marc", saisie(SPRING, "Spring Boot", "HOLD", null, "Socle", "Abandon", REVUE, null)).statusCode(404);

        assertEquals(refus + 1, refusJournalises());
        verifierStatut("nina", espace, "ADOPT");
    }

    // ------------------------------------------------------------------ RAD-03

    /**
     * RAD-03-S2 à RAD-03-S9 : le jour courant (1er mars 2027 à l'horloge du test) et le terme de 30 jours, de 6 mois
     * (1er septembre 2027) et d'un an (1er mars 2028) sont inclus ; la veille et le lendemain de chaque terme sont exclus.
     */
    @Test
    void rad03BornesDesHorizons() {
        HorlogeReglable horlogeDeTest = new HorlogeReglable(Instant.parse("2027-03-01T09:00:00Z"), horloge.getZone());
        QuarkusMock.installMockForType(horlogeDeTest, Clock.class);
        LocalDate jour = LectureHeure.jour(horlogeDeTest);
        RadarFixtures.publier("spring-boot", RadarFixtures.reponse("spring-boot",
                sortie("veille", jour.minusDays(1)), sortie("jour", jour),
                sortie("terme-30j", jour.plusDays(30)), sortie("apres-30j", jour.plusDays(31)),
                finDeSupport("terme-6m", LocalDate.of(2027, 9, 1)), finDeSupport("apres-6m", LocalDate.of(2027, 9, 2)),
                finDeSupport("terme-1a", LocalDate.of(2028, 3, 1)), finDeSupport("apres-1a", LocalDate.of(2028, 3, 2))));
        adopterSpring("spring-boot");
        radar.actualiser(jour, horlogeDeTest.instant());

        verifierEcheances("30j", List.of("jour", "terme-30j"));
        verifierEcheances("6m", List.of("jour", "terme-30j", "apres-30j", "terme-6m"));
        verifierEcheances("1a", List.of("jour", "terme-30j", "apres-30j", "terme-6m", "apres-6m", "terme-1a"));
    }

    // ------------------------------------------------------------------ RAD-04

    /** RAD-04-S6 : les membres de l'espace reçoivent le rappel ; un compte du seul espace voisin, même technologie, aucun. */
    @Test
    void rad04S6MembreDUnAutreEspace() {
        LocalDate jour = LectureHeure.jour(horloge);
        RadarFixtures.publier("spring-boot", RadarFixtures.reponse("spring-boot", finDeSupport("3.3", jour.plusDays(30))));
        projet(espace, "Portail agent", SPRING + "@3.3.5");
        UUID espaceVoisin = Api.nouvelEspace("marc", "Voisin des rappels");
        projet(espaceVoisin, "Projet voisin", SPRING + "@3.3.5");
        adopterSpring("spring-boot");

        rappels.executer(jour, horloge.instant());

        assertEquals(1, rappelsDe(compteAdmin));
        assertEquals(1, rappelsDe(compteLecteur));
        assertEquals(0, rappelsDe(compteExterieur));
    }

    /**
     * RAD-04-S7 : un correctif du jour courant figure au radar sans être rappelé ; la sortie du même jour, rappelée par la
     * même exécution, montre que la tâche a traité ce jour.
     */
    @Test
    void rad04S7CorrectifNonRappele() {
        HorlogeReglable horlogeDeTest = new HorlogeReglable(horloge.instant(), horloge.getZone());
        QuarkusMock.installMockForType(horlogeDeTest, Clock.class);
        LocalDate jour = LectureHeure.jour(horlogeDeTest);
        RadarFixtures.publier("spring-boot", RadarFixtures.reponse("spring-boot",
                new Cycle("3.5", jour.minusYears(1), jour.plusYears(2), false, "3.5.4", jour), sortie("4.0", jour)));
        projet(espace, "Portail agent", SPRING + "@3.5.1");
        adopterSpring("spring-boot");

        rappels.executer(jour, horlogeDeTest.instant());

        assertEquals(List.of("Sortie de Spring Boot 4.0 aujourd'hui (" + jour + ")"), baseDeTest.strings(
                "SELECT titre FROM alerte WHERE nature = 'RAPPEL' AND compte_id = ?", compteLecteur));
        Api.enTantQue("paul").queryParam("horizon", "30j").get(chemin("/echeances")).then().statusCode(200)
                .body("echeances.findAll { it.nature == 'CORRECTIF' }.version", equalTo(List.of("3.5.4")))
                .body("echeances.findAll { it.nature == 'CORRECTIF' }.date", equalTo(List.of(jour.toString())));
    }

    // ------------------------------------------------------------------ RAD-06

    /** RAD-06-S4 : sans projet qui l'utilise, un passage en HOLD est enregistré sans annonce ; avec un projet, il est annoncé. */
    @Test
    void rad06S4TechnologieSansProjet() {
        enregistrerBiblio("ADOPT", "2.4", "Bibliothèque commune");

        enregistrerBiblio("HOLD", null, "Plus maintenue");

        verifierStatut("nina", espace, "HOLD");
        assertEquals(2, lignesHistorique());
        assertEquals(0, annonces());

        projet(espace, "Portail agent", BIBLIO + "@2.1.0");
        enregistrerBiblio("ASSESS", null, "Reprise par la communauté");
        assertEquals(2, annonces(), "une annonce par membre dès qu'un projet utilise la technologie");
    }

    /** RAD-06-S5 : une autre justification, à statut et version égaux, est enregistrée sans annonce ; une autre version l'est. */
    @Test
    void rad06S5ChangementSansStatutNiVersion() {
        projet(espace, "Portail agent", BIBLIO + "@2.4.0");
        enregistrerBiblio("ADOPT", "2.4", "Bibliothèque commune");

        enregistrerBiblio("ADOPT", "2.4", "Bibliothèque commune, revue par le front");

        assertEquals("Bibliothèque commune, revue par le front",
                baseDeTest.string("SELECT justification FROM standard_technologie WHERE espace_id = ?", espace));
        assertEquals(2, lignesHistorique());
        assertEquals(0, annonces());

        enregistrerBiblio("ADOPT", "2.5", "Bibliothèque commune, revue par le front");
        assertEquals(2, annonces(), "une annonce par membre dès que la version change");
    }

    // ------------------------------------------------------------------ RAD-12 et RAD-13

    /**
     * RAD-12-S2 à RAD-12-S9 : de 1 à 10 valeurs entre 0 et 365, comptées avant le retrait des doublons ; chaque refus nomme
     * {@code rappelsJours} et laisse les jours enregistrés.
     */
    @Test
    void rad12BornesDesJoursDeRappel() {
        List<Integer> dixJours = List.of(100, 90, 80, 70, 60, 50, 40, 30, 20, 15);
        regler("nina", JOURS_PAR_DEFAUT).statusCode(200);

        verifierRefusDesJours(IntStream.rangeClosed(1, 11).boxed().toList());
        verifierRefusDesJours(List.of(100, 90, 80, 70, 60, 50, 40, 30, 20, 15, 15));
        verifierRefusDesJours(List.of());
        verifierRefusDesJours(List.of(366));
        verifierRefusDesJours(List.of(-1));

        for (List<Integer> admis : List.of(dixJours, List.of(365), List.of(0))) {
            regler("nina", admis).statusCode(200).body("rappelsJours", equalTo(admis));
            verifierJours(admis);
        }
    }

    /** RAD-13-S3 et RAD-13-S4 : un non-membre ne lit ni ne remplace les jours de rappel : 404 journalisés, jours inchangés. */
    @Test
    void rad13AppelantDUnAutreEspace() {
        long refus = refusJournalises();

        Api.enTantQue("marc").get(chemin("/parametres")).then().statusCode(404).body("rappelsJours", nullValue());
        assertEquals(refus + 1, refusJournalises());
        regler("marc", List.of(3)).statusCode(404);
        assertEquals(refus + 2, refusJournalises());

        verifierJours(JOURS_PAR_DEFAUT);
    }

    // ------------------------------------------------------------------ RAD-14

    /** RAD-14-S2 : rejetée, la suggestion n'est plus en attente et le référentiel est inchangé, sans ligne d'historique. */
    @Test
    void rad14S2Rejet() {
        UUID suggestion = suggererHoldSurPostgres();

        decider("nina", suggestion, "REJETER").statusCode(200)
                .body("items", hasSize(1)).body("items[0].etat", equalTo("REJETEE")).body("enAttente", equalTo(0));

        verifierSansEffet(suggestion, "REJETEE");
    }

    /** RAD-14-S4 : une décision inconnue est refusée sur le champ {@code decision}, sans effet. */
    @Test
    void rad14S4DecisionInconnue() {
        UUID suggestion = suggererHoldSurPostgres();

        decider("nina", suggestion, "REPORTER").statusCode(400).body("attribut", equalTo("decision"));

        verifierSansEffet(suggestion, "EN_ATTENTE");
    }

    /** RAD-14-S6 : un non-membre ne décide pas : 404 journalisé, sans effet. */
    @Test
    void rad14S6AppelantDUnAutreEspace() {
        UUID suggestion = suggererHoldSurPostgres();
        long refus = refusJournalises();

        decider("marc", suggestion, "ACCEPTER").statusCode(404);

        assertEquals(refus + 1, refusJournalises());
        verifierSansEffet(suggestion, "EN_ATTENTE");
    }

    /** RAD-14-S7 : la suggestion d'un autre espace est introuvable par la route de l'espace ; aucun des deux ne change. */
    @Test
    void rad14S7SuggestionDUnAutreEspace() {
        UUID suggestion = suggererHoldSurPostgres();
        UUID espaceVoisin = Api.nouvelEspace("marc", "Voisin des suggestions");
        Api.enTantQue("marc").contentType(ContentType.JSON)
                .body(saisie(POSTGRES, "PostgreSQL", "ADOPT", "14", "DBA", "Version courante", REVUE, "postgresql"))
                .put(cheminDe(espaceVoisin, "/standards")).then().statusCode(200);
        UUID suggestionVoisine = referentiel.suggerer(espaceVoisin, POSTGRES, "HOLD", null, "Fin de support atteinte.")
                .orElseThrow();

        decider("nina", suggestionVoisine, "ACCEPTER").statusCode(404);

        assertEquals("EN_ATTENTE", etat(suggestionVoisine));
        verifierStatut("marc", espaceVoisin, "ADOPT");
        verifierSansEffet(suggestion, "EN_ATTENTE");
    }

    // ------------------------------------------------------------------ outils

    private static Cycle sortie(String version, LocalDate date) {
        return new Cycle(version, date, null, false, null, null);
    }

    private static Cycle finDeSupport(String version, LocalDate date) {
        return new Cycle(version, null, date, false, null, null);
    }

    private void adopterSpring(String produit) {
        enregistrer("nina", saisie(SPRING, "Spring Boot", "ADOPT", "3.5", "Socle", "Version validée", REVUE, produit))
                .statusCode(200);
    }

    private void enregistrerBiblio(String statut, String version, String justification) {
        enregistrer("nina", saisie(BIBLIO, "Biblio UI", statut, version, "Front", justification, REVUE, null)).statusCode(200);
    }

    /** PostgreSQL en ADOPT dans l'espace, et une suggestion en attente de le passer en HOLD. */
    private UUID suggererHoldSurPostgres() {
        enregistrer("nina", saisie(POSTGRES, "PostgreSQL", "ADOPT", "14", "DBA", "Version courante", REVUE, "postgresql"))
                .statusCode(200);
        return referentiel.suggerer(espace, POSTGRES, "HOLD", null, "La version 14 a atteint sa fin de support.").orElseThrow();
    }

    private String etat(UUID suggestion) {
        return baseDeTest.string("SELECT etat FROM standard_suggestion WHERE id = ?", suggestion);
    }

    private long lignesHistorique() {
        return baseDeTest.count("SELECT count(*) FROM standard_historique WHERE espace_id = ?", espace);
    }

    /** La suggestion est à l'état attendu, l'entrée de l'espace reste en ADOPT, sans nouvelle ligne d'historique. */
    private void verifierSansEffet(UUID suggestion, String etatAttendu) {
        assertEquals(etatAttendu, etat(suggestion));
        verifierStatut("nina", espace, "ADOPT");
        assertEquals(1, lignesHistorique());
    }

    private static void verifierStatut(String utilisateur, UUID espaceId, String statut) {
        Api.enTantQue(utilisateur).get(cheminDe(espaceId, "/standards")).then().statusCode(200)
                .body("$", hasSize(1)).body("statut", hasItem(statut));
    }

    private void verifierEcheances(String horizon, List<String> versions) {
        Api.enTantQue("paul").queryParam("horizon", horizon).get(chemin("/echeances")).then().statusCode(200)
                .body("echeances.version", equalTo(versions));
    }

    private void verifierRefusDesJours(List<Integer> jours) {
        regler("nina", jours).statusCode(400).body("attribut", equalTo("rappelsJours"));
        verifierJours(JOURS_PAR_DEFAUT);
    }

    private void verifierJours(List<Integer> jours) {
        Api.enTantQue("nina").get(chemin("/parametres")).then().statusCode(200).body("rappelsJours", equalTo(jours));
    }
}
