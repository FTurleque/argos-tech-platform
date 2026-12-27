package io.argos.regintel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.horloge.LectureHeure;
import io.argos.testsupport.Api;
import io.argos.testsupport.ReglementaireFixtures;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Collecte quotidienne des textes du Journal officiel (tâche 2.1, REG-01) : archives JORF enregistrées
 * servies par le serveur simulé, aucune requête vers la DILA. Rejeu sans doublon (REG-01-S1), source
 * indisponible puis reprise du jour manqué (REG-01-S2), dates extraites (REG-03), fichier XXE refusé,
 * relecture des trois derniers jours (REG-23), archive en erreur permanente, jour abandonné puis rejoué (REG-20).
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class CollecteReglementaireTest {

    static final LocalDate LE_18 = LocalDate.of(2026, 11, 18);
    static final LocalDate LE_19 = LocalDate.of(2026, 11, 19);
    static final LocalDate LE_20 = LocalDate.of(2026, 11, 20);
    static final LocalDate LE_21 = LocalDate.of(2026, 11, 21);
    static final LocalDate LE_22 = LocalDate.of(2026, 11, 22);
    static final String ARCHIVE_19 = "/jorf/JORF_20261119-213012.tar.gz";
    static final String ARCHIVE_20 = "/jorf/JORF_20261120-213004.tar.gz";
    static final String ARCHIVE_21 = "/jorf/JORF_20261121-213010.tar.gz";

    @Inject
    TestDb baseDeTest;

    @Inject
    Clock horloge;

    @Inject
    CollecteReglementaire collecte;

    @BeforeEach
    void reset() {
        baseDeTest.reset();
    }

    @Test
    void reg01S1RejeuSansDoublon() {
        ReglementaireFixtures.servirArchives(ReglementaireFixtures.archiveDu20(), ReglementaireFixtures.archiveDu21());

        CollecteReglementaire.Rapport premier = collecte.collecter(LE_20, Instant.now());
        assertEquals(List.of(LE_18, LE_19, LE_20), premier.joursCollectes(), "première collecte : la fenêtre de relecture");
        assertEquals(2, premier.textesNouveaux());
        assertEquals(1, premier.fichiersRefuses(), "fichier XXE refusé");
        assertEquals("NOMINAL", premier.etatSource());

        CollecteReglementaire.Rapport rejeu = collecte.rejouer(LE_20, Instant.now());
        assertEquals(0, rejeu.textesNouveaux());
        assertEquals(2, rejeu.textesDejaConnus());
        CollecteReglementaire.Rapport encore = collecte.collecter(LE_20, Instant.now());
        assertEquals(0, encore.textesNouveaux(), "le jour courant est relu sans doublon");
        assertEquals(2, StubServer.received(ARCHIVE_20).size(), "relecture : l'archive déjà lue n'est pas retéléchargée");

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM texte_officiel WHERE identifiant = 'JORFTEXT000099000001'"));
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM texte_officiel"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM texte_officiel WHERE identifiant = 'JORFTEXT000099000009'"));
        assertEquals("2027-01-01", baseDeTest.string(
                        "SELECT date_effet::text FROM texte_officiel WHERE identifiant = 'JORFTEXT000099000001'"),
                "REG-03-S1 : date d'effet extraite");
        assertEquals("2026-11-20", baseDeTest.string(
                "SELECT date_publication::text FROM texte_officiel WHERE identifiant = 'JORFTEXT000099000001'"));
        assertNull(baseDeTest.string("SELECT date_effet::text FROM texte_officiel WHERE identifiant = 'JORFTEXT000099000002'"),
                "REG-03-S2 : aucune date extraite");
        assertEquals("{\"Code général de la fonction publique\"}",
                baseDeTest.string("SELECT codes_libelles::text FROM texte_officiel WHERE identifiant = 'JORFTEXT000099000001'"));
        assertTrue(StubServer.received("/jorf/JORF_20261121").isEmpty(), "le 21 n'est pas lu le 20");
    }

    @Test
    void reg01S2SourceIndisponiblePuisRepriseDuJourManque() {
        StubServer.programmer(ReglementaireFixtures.INDEX, Stub.status(503));

        CollecteReglementaire.Rapport echec = collecte.collecter(LE_20, Instant.now());

        assertEquals(LE_18, echec.jourEnEchec(), "premier jour de la fenêtre non collecté");
        assertEquals("DEGRADE", echec.etatSource());
        assertTrue(echec.erreur().contains("HTTP 503"), echec.erreur());
        CollecteReglementaire.EtatSource etat = collecte.etat();
        assertEquals("DEGRADE", etat.etat());
        assertEquals(List.of(LE_18), etat.joursEnEchec());
        assertEquals(1, etat.echecsConsecutifs());
        assertTrue(etat.mentionSource().contains("Licence Ouverte"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM texte_officiel"));

        ReglementaireFixtures.servirArchives(ReglementaireFixtures.archiveDu20(), ReglementaireFixtures.archiveDu21());
        CollecteReglementaire.Rapport reprise = collecte.collecter(LE_21, Instant.now());

        assertEquals(List.of(LE_18, LE_19, LE_20, LE_21), reprise.joursCollectes(),
                "le jour manqué est repris avant la fenêtre de relecture");
        assertEquals(3, reprise.textesNouveaux());
        assertEquals("NOMINAL", reprise.etatSource());
        assertEquals(List.of(), collecte.etat().joursEnEchec());
        assertEquals(0, collecte.etat().echecsConsecutifs());
        assertEquals(LE_21, collecte.etat().dernierJourCollecte());
    }

    /** REG-23-S1 : l'archive du 20, publiée après les collectes du 20 et du 21, est lue le 22, deux jours plus tard. */
    @Test
    void reg23S1ArchiveTardiveDuTroisiemeJour() {
        // Le 20 à 06:30, l'archive du 20 (publiée à 21:30) n'est pas encore dans l'index ; le 21 non plus.
        collecterSansArchiveDu20(LE_20);
        assertEquals(LE_20, collecte.etat().dernierJourCollecte());
        collecterSansArchiveDu20(LE_21);

        // Le 22, l'archive du 20 est publiée : elle est lue, le jour 20 restant dans la fenêtre.
        publierArchiveDu20();
        CollecteReglementaire.Rapport le22 = collecte.collecter(LE_22, Instant.now());

        assertEquals(List.of(LE_20, LE_21, LE_22), le22.joursCollectes());
        assertEquals(2, le22.textesNouveaux(), "archive tardive du 20 lue le 22");
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM texte_officiel WHERE identifiant = 'JORFTEXT000099000001'"));
        assertEquals("{JORF_20261120-213004.tar.gz}",
                baseDeTest.string("SELECT archives_lues::text FROM reg_collecte_jour WHERE jour = '2026-11-20'"));
        assertEquals(1, StubServer.received(ARCHIVE_19).size(), "archive du 19 lue une seule fois");
    }

    /**
     * REG-23-S2 : l'archive du 20, publiée après trois collectes, n'est ni téléchargée ni lue le 23, trois jours plus tard.
     * Le rejeu du 20 prouve qu'elle était lisible.
     */
    @Test
    void reg23S2ArchiveTardiveDUnJourSortiDeLaRelecture() {
        for (LocalDate jour : List.of(LE_20, LE_21, LE_22)) {
            collecterSansArchiveDu20(jour);
        }

        publierArchiveDu20();
        CollecteReglementaire.Rapport le23 = collecte.collecter(LE_22.plusDays(1), Instant.now());

        assertEquals(List.of(LE_21, LE_22, LE_22.plusDays(1)), le23.joursCollectes());
        assertTrue(StubServer.received(ARCHIVE_20).isEmpty(), "archive d'un jour sorti de la relecture non téléchargée");
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM texte_officiel"));

        assertEquals(2, collecte.rejouer(LE_20, Instant.now()).textesNouveaux(), "archive lisible par un rejeu");
    }

    /** REG-23-S3 : les archives du 20 et du 21, lues le 21, ne sont pas téléchargées de nouveau le 22. */
    @Test
    void reg23S3ArchiveDejaLueNonTelechargee() {
        ReglementaireFixtures.servirArchives(ReglementaireFixtures.archiveDu20(), ReglementaireFixtures.archiveDu21());
        assertEquals(3, collecte.collecter(LE_21, Instant.now()).textesNouveaux());
        assertEquals(1, StubServer.received(ARCHIVE_20).size(), "téléchargée à la première collecte");
        assertEquals(1, StubServer.received(ARCHIVE_21).size(), "téléchargée à la première collecte");

        CollecteReglementaire.Rapport le22 = collecte.collecter(LE_22, Instant.now());

        assertEquals(List.of(LE_20, LE_21, LE_22), le22.joursCollectes(), "les deux jours sont relus");
        assertEquals(1, StubServer.received(ARCHIVE_20).size(), "aucun second téléchargement");
        assertEquals(1, StubServer.received(ARCHIVE_21).size(), "aucun second téléchargement");
    }

    /** Collecte du jour donné alors que l'index ne porte que l'archive du 19 : aucun texte. */
    private void collecterSansArchiveDu20(LocalDate jour) {
        ReglementaireFixtures.servirArchives(ReglementaireFixtures.archiveDu20(), ReglementaireFixtures.archiveDu21());
        StubServer.programmer(ReglementaireFixtures.INDEX, Stub.succes(index("JORF_20261119-213012.tar.gz")));
        assertEquals(0, collecte.collecter(jour, Instant.now()).textesNouveaux());
    }

    private static void publierArchiveDu20() {
        StubServer.programmer(ReglementaireFixtures.INDEX,
                Stub.succes(index("JORF_20261119-213012.tar.gz", "JORF_20261120-213004.tar.gz")));
    }

    @Test
    void archiveEnErreurPermanenteEcarteeSansBloquerLesJoursSuivants() {
        ReglementaireFixtures.servirArchives(ReglementaireFixtures.archiveDu20(), ReglementaireFixtures.archiveDu21());
        StubServer.programmer(ARCHIVE_20, Stub.status(404));

        CollecteReglementaire.Rapport rapport = collecte.collecter(LE_21, Instant.now());

        assertEquals(List.of(LE_19, LE_20, LE_21), rapport.joursCollectes(), "le jour suivant est collecté");
        assertNull(rapport.jourEnEchec());
        assertEquals(1, rapport.textesNouveaux(), "texte du 21");
        assertEquals(1, rapport.archivesEcartees().size());
        assertTrue(rapport.archivesEcartees().get(0).startsWith("JORF_20261120-213004.tar.gz : HTTP 404"),
                rapport.archivesEcartees().get(0));
        assertTrue(baseDeTest.string("SELECT derniere_erreur FROM reg_collecte_jour WHERE jour = '2026-11-20'").contains("HTTP 404"));

        // L'archive revient : relue tant que le jour reste dans la fenêtre de relecture.
        ReglementaireFixtures.servirArchives(ReglementaireFixtures.archiveDu20(), ReglementaireFixtures.archiveDu21());
        assertEquals(2, collecte.collecter(LE_21, Instant.now()).textesNouveaux());
    }

    /** Lectures des archives du 20 en échec, autant de collectes du 21 que demandé, sans abandon du jour. */
    private void echouerSurLe20(int fois) {
        ReglementaireFixtures.servirArchives(ReglementaireFixtures.archiveDu20(), ReglementaireFixtures.archiveDu21());
        StubServer.programmer(ARCHIVE_20, Stub.status(503));
        for (int tentative = 1; tentative <= fois; tentative++) {
            CollecteReglementaire.Rapport rapport = collecte.collecter(LE_21, Instant.now());
            assertEquals(LE_20, rapport.jourEnEchec(), "tentative " + tentative);
            assertEquals(List.of(LE_19), rapport.joursCollectes(), "les jours suivants attendent le jour manqué");
        }
    }

    /** Cinquième échec consécutif sur les archives du 20. */
    private CollecteReglementaire.Rapport abandonnerLe20() {
        echouerSurLe20(4);
        return collecte.collecter(LE_21, Instant.now());
    }

    /** REG-20-S1 : au quatrième échec, le jour reste en échec et arrête la collecte ; la suivante le reprend. */
    @Test
    void reg20S1QuatriemeEchecJourRepris() {
        echouerSurLe20(4);
        assertEquals(List.of(LE_20), collecte.etat().joursEnEchec());
        assertEquals(List.of(), collecte.etat().joursAbandonnes());
        assertEquals(4, StubServer.received(ARCHIVE_20).size());

        ReglementaireFixtures.servirArchives(ReglementaireFixtures.archiveDu20(), ReglementaireFixtures.archiveDu21());
        CollecteReglementaire.Rapport suivante = collecte.collecter(LE_21, Instant.now());

        assertEquals(List.of(LE_19, LE_20, LE_21), suivante.joursCollectes(), "jour en échec repris");
        assertEquals(List.of(), collecte.etat().joursEnEchec());
    }

    /** REG-20-S2 : au cinquième échec, le jour est abandonné, la collecte passe aux suivants et ne le reprend plus. */
    @Test
    void reg20S2CinquiemeEchecJourAbandonne() {
        CollecteReglementaire.Rapport cinquieme = abandonnerLe20();
        assertEquals(List.of(LE_20), cinquieme.joursAbandonnes(), "abandon après 5 échecs consécutifs");
        assertEquals(List.of(LE_19, LE_21), cinquieme.joursCollectes(), "la collecte passe au jour suivant");
        assertEquals(List.of(LE_20), collecte.etat().joursAbandonnes());
        assertEquals(List.of(), collecte.etat().joursEnEchec());

        CollecteReglementaire.Rapport suivante = collecte.collecter(LE_21, Instant.now());
        assertEquals(List.of(LE_19, LE_21), suivante.joursCollectes(), "jour abandonné ignoré");
        assertEquals("NOMINAL", suivante.etatSource());
        assertEquals(5, StubServer.received(ARCHIVE_20).size(), "archives du jour abandonné non relues");
    }

    /** REG-20-S5 : les archives redevenues lisibles, le rejeu enregistre les textes du jour abandonné. */
    @Test
    void reg20S5RejeuDUnJourAbandonne() {
        abandonnerLe20();
        assertEquals(List.of(LE_20), collecte.etat().joursAbandonnes());

        ReglementaireFixtures.servirArchives(ReglementaireFixtures.archiveDu20(), ReglementaireFixtures.archiveDu21());
        CollecteReglementaire.Rapport rejeu = collecte.rejouer(LE_20, Instant.now());

        assertEquals(2, rejeu.textesNouveaux(), "jour abandonné rejoué par l'administrateur plateforme");
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM texte_officiel WHERE identifiant = 'JORFTEXT000099000001'"));
        assertEquals(List.of(), collecte.etat().joursAbandonnes());
    }

    private void poserJour(LocalDate jour, String etat) {
        baseDeTest.exec("INSERT INTO reg_collecte_jour (jour, etat, derniere_erreur, modifie_le) VALUES (?, ?, 'HTTP 503', now())",
                jour, etat);
    }

    /** Index d'une seule archive, celle du jour donné, vide de textes ; rend le chemin de l'archive. */
    private static String publierArchiveVide(LocalDate jour) {
        String archive = "JORF_" + jour.format(DateTimeFormatter.BASIC_ISO_DATE) + "-213000.tar.gz";
        StubServer.programmer(ReglementaireFixtures.INDEX, Stub.succes(index(archive)));
        StubServer.programmer("/jorf/" + archive, Stub.octets(ReglementaireFixtures.archive(Map.of())));
        return "/jorf/" + archive;
    }

    /** REG-20-S3 : un jour en échec daté de 30 jours, premier de la fenêtre de 31 jours, est repris. */
    @Test
    void reg20S3JourEnEchecALaLimiteDeLaFenetre() {
        LocalDate jourEnEchec = LE_21.minusDays(30);
        poserJour(jourEnEchec, "EN_ECHEC");
        String archive = publierArchiveVide(jourEnEchec);

        CollecteReglementaire.Rapport rapport = collecte.collecter(LE_21, Instant.now());

        assertEquals(jourEnEchec, rapport.joursCollectes().get(0));
        assertEquals(31, rapport.joursCollectes().size());
        assertEquals(1, StubServer.received(archive).size(), "archives du jour lues");
        assertEquals(List.of(), collecte.etat().joursEnEchec());
        assertEquals(List.of(), collecte.etat().joursAbandonnes());
    }

    /** REG-20-S4 : un jour en échec daté de 31 jours est abandonné sans lecture ; la fenêtre est collectée. */
    @Test
    void reg20S4JourEnEchecSortiDeLaFenetre() {
        LocalDate jourEnEchec = LE_21.minusDays(31);
        poserJour(jourEnEchec, "EN_ECHEC");
        String archive = publierArchiveVide(jourEnEchec);

        CollecteReglementaire.Rapport rapport = collecte.collecter(LE_21, Instant.now());

        assertEquals(List.of(LE_19, LE_20, LE_21), rapport.joursCollectes());
        assertTrue(StubServer.received(archive).isEmpty(), "aucune lecture des archives du jour abandonné");
        assertEquals(List.of(jourEnEchec), collecte.etat().joursAbandonnes());
        assertEquals(List.of(), collecte.etat().joursEnEchec());
    }

    @Test
    void jourEnEchecHorsDeLaFenetreDeRepriseAbandonne() {
        ReglementaireFixtures.servirArchives(ReglementaireFixtures.archiveDu20(), ReglementaireFixtures.archiveDu21());
        baseDeTest.exec("INSERT INTO reg_collecte_jour (jour, etat, derniere_erreur, modifie_le)"
                + " VALUES ('2026-09-01', 'EN_ECHEC', 'HTTP 503', now())");

        CollecteReglementaire.Rapport rapport = collecte.collecter(LE_21, Instant.now());

        assertEquals(LE_19, rapport.joursCollectes().get(0), "le jour sorti de la fenêtre de reprise n'est plus repris");
        assertEquals(List.of(LocalDate.of(2026, 9, 1)), collecte.etat().joursAbandonnes());
        assertEquals(List.of(), collecte.etat().joursEnEchec());
    }

    private static String index(String... archives) {
        StringBuilder html = new StringBuilder("<html><body><pre>\n");
        for (String archive : archives) {
            html.append("<a href=\"").append(archive).append("\">").append(archive).append("</a>\n");
        }
        return html.append("</pre></body></html>").toString();
    }

    @Test
    void etatEtRejeuReservesALAdministrateurPlateforme() {
        Api.assurerCompte("paul");
        Api.enTantQue("paul").when().get("/api/v1/reglementaire/collecte").then().statusCode(403);
        Api.enTantQue("alice").when().get("/api/v1/reglementaire/collecte").then().statusCode(200)
                .body("etat", org.hamcrest.Matchers.equalTo("NOMINAL"));
        ReglementaireFixtures.servirArchives(ReglementaireFixtures.archiveDu20(), ReglementaireFixtures.archiveDu21());
        String hier = LectureHeure.jour(horloge).minusDays(2).toString();
        Api.enTantQue("alice").contentType("application/json").body("{\"jour\":\"" + hier + "\"}")
                .when().post("/api/v1/reglementaire/collectes").then().statusCode(200)
                .body("joursCollectes", org.hamcrest.Matchers.contains(hier))
                .body("textesNouveaux", org.hamcrest.Matchers.equalTo(0));
        Api.enTantQue("paul").contentType("application/json").body("{}")
                .when().post("/api/v1/reglementaire/collectes").then().statusCode(403);
        Api.enTantQue("alice").contentType("application/json").body("{\"jour\":\"2999-01-01\"}")
                .when().post("/api/v1/reglementaire/collectes").then().statusCode(400);
    }

    /** REG-20-S6 : seul l'administrateur plateforme rejoue un jour abandonné ; un autre compte reçoit 403. */
    @Test
    void reg20S6RejeuParUnAutreUtilisateur() {
        Api.assurerCompte("paul");
        ReglementaireFixtures.servirArchives(ReglementaireFixtures.archiveDu20(), ReglementaireFixtures.archiveDu21());
        LocalDate abandonne = LectureHeure.jour(horloge).minusDays(5);
        poserJour(abandonne, "ABANDONNE");
        String rejeu = "{\"jour\":\"" + abandonne + "\"}";

        Api.enTantQue("paul").contentType("application/json").body(rejeu)
                .when().post("/api/v1/reglementaire/collectes").then().statusCode(403);
        assertEquals(List.of(abandonne), collecte.etat().joursAbandonnes(), "jour toujours abandonné");

        Api.enTantQue("alice").contentType("application/json").body(rejeu)
                .when().post("/api/v1/reglementaire/collectes").then().statusCode(200);
        assertEquals(List.of(), collecte.etat().joursAbandonnes(), "rejeu de l'administrateur plateforme");
    }
}
