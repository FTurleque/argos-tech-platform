package io.argos.chain;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;
import io.restassured.response.ValidatableResponse;

/**
 * Refus et listes bornées des fiches réglementaires (changement
 * {@code borner-listes-et-refus-de-la-veille-reglementaire}) : décision et suivi d'une fiche (REG-05, REG-06, REG-15), pages
 * du calendrier (REG-11), liste des fiches bornée par {@code limite} et signalement des fiches restantes par l'en-tête
 * {@code Argos-Fiches-Restantes} (REG-21). Application démarrée, base réelle, jetons réels ; les fiches sont posées en base
 * par {@code ReglementaireFixtures}.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class RefusVeilleReglementaireTest extends AppuiVeilleReglementaire {

    static final String FICHES_RESTANTES = "Argos-Fiches-Restantes";
    static final String ORIGINE_DESKTOP = "app://argos";
    static final int LIMITE_MAX = 200;
    static final String CALENDRIER = "/api/v1/reglementaire/calendrier";
    static final String TICKET = "https://github.com/argos/app/issues/42";

    /** Liste des fiches de l'espace demandée par l'utilisateur, avec les paramètres donnés en plus de l'espace. */
    private ExtractableResponse<Response> lister(String utilisateur, Map<String, Object> parametres) {
        return Api.enTantQue(utilisateur).queryParam("espace", espace).queryParams(parametres)
                .when().get(FICHES).then().extract();
    }

    /** Fiches validées posées dans l'espace, lues par un lecteur avec la limite la plus grande. */
    private ExtractableResponse<Response> listerLesValidees(int nombre) {
        poser("9701", nombre, "carriere", "VALIDEE");
        ExtractableResponse<Response> reponse = lister("jules", Map.of("limite", LIMITE_MAX));
        assertEquals(200, reponse.statusCode());
        return reponse;
    }

    /** Identifiants des fiches d'une série, de la publication la plus récente à la plus ancienne, bornés. */
    private List<String> plusRecentes(String bloc, int nombre) {
        return baseDeTest.strings("""
                SELECT f.id::text FROM fiche_reglementaire f JOIN texte_officiel t ON t.id = f.texte_id
                WHERE t.identifiant LIKE 'JORFTEXT' || ? || '%' ORDER BY t.date_publication DESC, t.identifiant LIMIT ?
                """, bloc, nombre);
    }

    // ------------------------------------------------------------------ actions sur une fiche

    /** Fiche de l'espace rattachée à « carrière », dans l'état de validation donné ; une fiche validée est « en analyse ». */
    private UUID fiche(String identifiant, String etatValidation) {
        UUID texte = reg.texte(identifiant, "Décret de test " + identifiant, PUBLICATION, EFFET);
        return reg.fiche(texte, espace, "carriere", etatValidation, "Résumé relu", ines);
    }

    private static ValidatableResponse lire(String utilisateur, UUID fiche) {
        return Api.enTantQue(utilisateur).when().get(FICHES + "/" + fiche).then();
    }

    private static ValidatableResponse valider(String utilisateur, UUID fiche) {
        return Api.enTantQue(utilisateur).when().post(FICHES + "/" + fiche + "/validation").then();
    }

    private static ValidatableResponse rejeter(String utilisateur, UUID fiche) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(Map.of("motif", "Hors du périmètre."))
                .when().post(FICHES + "/" + fiche + "/rejet").then();
    }

    private static ValidatableResponse corriger(String utilisateur, UUID fiche) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(Map.of("resume", "Après la décision"))
                .when().put(FICHES + "/" + fiche).then();
    }

    private static ValidatableResponse suivre(String utilisateur, UUID fiche, String etat) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(Map.of("etat", etat))
                .when().post(FICHES + "/" + fiche + "/transitions").then();
    }

    /** Contrôle, par une lecture de l'experte, l'état de validation et le suivi de la fiche. */
    private static void verifierEtats(UUID fiche, String etatValidation, String etatSuivi) {
        lire("ines", fiche).statusCode(200).body("etatValidation", equalTo(etatValidation)).body("etatSuivi", equalTo(etatSuivi));
    }

    private long lignesDHistorique(UUID fiche) {
        return baseDeTest.count("SELECT count(*) FROM fiche_historique WHERE fiche_id = ?", fiche);
    }

    /** Refus journalisés, tous comptes et motifs confondus, dont la ressource est la fiche donnée. */
    private long refusJournalises(UUID fiche) {
        return baseDeTest.count("SELECT count(*) FROM refus_acces WHERE ressource LIKE '%' || ? || '%'", fiche.toString());
    }

    // ------------------------------------------------------------------ REG-05 : décision d'une fiche

    /**
     * REG-05-S3 : un non-membre ne lit aucune des deux fiches et ne valide pas celle qui attend ; la réponse est celle d'une
     * fiche inexistante, et seuls les refus sur une fiche existante sont journalisés.
     */
    @Test
    void reg05S3MembreDUnAutreEspace() {
        UUID validee = fiche("JORFTEXT000099700001", "VALIDEE");
        UUID enAttente = fiche("JORFTEXT000099700002", "EN_ATTENTE_VALIDATION");
        UUID inexistante = UUID.randomUUID();

        String lectureInexistante = lire("karim", inexistante).statusCode(404).body("code", equalTo("INTROUVABLE"))
                .extract().asString();
        assertEquals(lectureInexistante, lire("karim", validee).statusCode(404).extract().asString());
        assertEquals(lectureInexistante, lire("karim", enAttente).statusCode(404).extract().asString());
        assertEquals(valider("karim", inexistante).statusCode(404).extract().asString(),
                valider("karim", enAttente).statusCode(404).extract().asString());

        assertEquals(Stream.of("GET " + FICHES + "/" + validee, "GET " + FICHES + "/" + enAttente,
                "POST " + FICHES + "/" + enAttente + "/validation").sorted().toList(),
                refus("karim", "NON_MEMBRE").stream().sorted().toList());
        assertEquals(0, refusJournalises(inexistante), "une fiche inexistante ne donne aucun refus journalisé");
        // Assertion appariée : l'experte lit les deux fiches, dans leur état d'avant.
        verifierEtats(validee, "VALIDEE", "EN_ANALYSE");
        verifierEtats(enAttente, "EN_ATTENTE_VALIDATION", "NOUVEAU");
    }

    /** REG-05-S4 : une fiche validée, puis une fiche rejetée, ne se corrige, ne se valide ni ne se rejette plus. */
    @Test
    void reg05S4FicheDejaDecidee() {
        UUID validee = fiche("JORFTEXT000099700003", "EN_ATTENTE_VALIDATION");
        valider("ines", validee).statusCode(200).body("etatValidation", equalTo("VALIDEE"));
        UUID rejetee = fiche("JORFTEXT000099700004", "EN_ATTENTE_VALIDATION");
        rejeter("ines", rejetee).statusCode(200).body("etatValidation", equalTo("REJETEE"));

        for (UUID decidee : List.of(validee, rejetee)) {
            String avant = lire("ines", decidee).statusCode(200).body("historique", hasSize(1)).extract().asString();

            corriger("ines", decidee).statusCode(409).body("code", equalTo("FICHE_DECIDEE"));
            valider("ines", decidee).statusCode(409).body("code", equalTo("FICHE_DECIDEE"));
            rejeter("ines", decidee).statusCode(409).body("code", equalTo("FICHE_DECIDEE"));

            assertEquals(avant, lire("ines", decidee).statusCode(200).extract().asString(),
                    "contenu, décision et historique inchangés");
        }
    }

    /**
     * REG-05-S5 : un membre non expert reçoit, sur une fiche en attente, la réponse d'une fiche inexistante, et la lit une
     * fois validée ; seuls les refus sur la fiche existante sont journalisés.
     */
    @Test
    void reg05S5MembreNonExpertEtFicheEnAttente() {
        UUID enAttente = fiche("JORFTEXT000099700005", "EN_ATTENTE_VALIDATION");
        UUID inexistante = UUID.randomUUID();

        assertEquals(lire("jules", inexistante).statusCode(404).body("code", equalTo("INTROUVABLE")).extract().asString(),
                lire("jules", enAttente).statusCode(404).extract().asString());
        assertEquals(valider("jules", inexistante).statusCode(404).extract().asString(),
                valider("jules", enAttente).statusCode(404).extract().asString());
        assertEquals(2, refusJournalises(enAttente), "la lecture et la validation refusées sont journalisées");
        assertEquals(0, refusJournalises(inexistante), "une fiche inexistante ne donne aucun refus journalisé");
        verifierEtats(enAttente, "EN_ATTENTE_VALIDATION", "NOUVEAU");

        valider("ines", enAttente).statusCode(200);
        lire("jules", enAttente).statusCode(200).body("etatValidation", equalTo("VALIDEE"));
    }

    // ------------------------------------------------------------------ REG-06, REG-15 : suivi d'une fiche

    /** REG-06-S3 : le suivi d'une fiche en attente ne commence pas. */
    @Test
    void reg06S3FicheNonValidee() {
        UUID enAttente = fiche("JORFTEXT000099700006", "EN_ATTENTE_VALIDATION");

        suivre("ines", enAttente, "IMPACT_PRODUIT").statusCode(409).body("code", equalTo("TRANSITION_REFUSEE"));

        verifierEtats(enAttente, "EN_ATTENTE_VALIDATION", "NOUVEAU");
    }

    /** REG-06-S4 : un état qui n'existe pas est refusé. */
    @Test
    void reg06S4EtatDemandeInconnu() {
        UUID validee = fiche("JORFTEXT000099700007", "VALIDEE");

        suivre("ines", validee, "INCONNU").statusCode(400).body("code", equalTo("ETAT_INCONNU"));

        verifierEtats(validee, "VALIDEE", "EN_ANALYSE");
    }

    /** REG-06-S5 : un membre non expert, qui voit la fiche validée, ne la fait pas avancer ; refus journalisé. */
    @Test
    void reg06S5MembreNonExpert() {
        UUID validee = fiche("JORFTEXT000099700008", "VALIDEE");
        lire("jules", validee).statusCode(200);

        suivre("jules", validee, "SANS_IMPACT").statusCode(403);

        assertEquals(List.of("POST " + FICHES + "/" + validee + "/transitions"), refus("jules", "ROLE_INSUFFISANT"));
        verifierEtats(validee, "VALIDEE", "EN_ANALYSE");
    }

    /** REG-06-S6 : un non-membre reçoit la réponse d'une fiche inexistante ; l'experte obtient la même transition. */
    @Test
    void reg06S6MembreDUnAutreEspace() {
        UUID validee = fiche("JORFTEXT000099700009", "VALIDEE");

        assertEquals(suivre("karim", UUID.randomUUID(), "SANS_IMPACT").statusCode(404).extract().asString(),
                suivre("karim", validee, "SANS_IMPACT").statusCode(404).extract().asString());
        verifierEtats(validee, "VALIDEE", "EN_ANALYSE");

        suivre("ines", validee, "SANS_IMPACT").statusCode(200).body("etatSuivi", equalTo("SANS_IMPACT"));
    }

    /** REG-15-S1 et S2 : « spécifié » est refusé sans demande d'évolution, puis obtenu et historisé avec elle. */
    @Test
    void reg15S1EtS2SpecifieExigeUneDemande() {
        UUID fiche = fiche("JORFTEXT000099700010", "VALIDEE");
        suivre("ines", fiche, "IMPACT_PRODUIT").statusCode(200);
        long lignesAvant = lignesDHistorique(fiche);

        suivre("ines", fiche, "SPECIFIE").statusCode(409).body("code", equalTo("DEMANDE_EVOLUTION_REQUISE"));
        verifierEtats(fiche, "VALIDEE", "IMPACT_PRODUIT");
        assertEquals(lignesAvant, lignesDHistorique(fiche), "REG-15-S1 : aucune ligne d'historique");

        StubServer.programmer("/github/repos/argos/app/issues/42", Stub.succes("{\"number\": 42, \"state\": \"open\"}"));
        Api.enTantQue("ines").contentType(ContentType.JSON).body(Map.of("adresse", TICKET))
                .when().put(FICHES + "/" + fiche + "/demande-evolution").then().statusCode(200);
        suivre("ines", fiche, "SPECIFIE").statusCode(200).body("etatSuivi", equalTo("SPECIFIE"))
                .body("historique[-1].action", equalTo("TRANSITION"))
                .body("historique[-1].detail", containsString("SPECIFIE"));
    }

    /** REG-15-S3 : un non-membre reçoit 404, et non le 409 qui révélerait la fiche. */
    @Test
    void reg15S3MembreDUnAutreEspace() {
        UUID fiche = fiche("JORFTEXT000099700011", "VALIDEE");
        suivre("ines", fiche, "IMPACT_PRODUIT").statusCode(200);

        assertEquals(suivre("karim", UUID.randomUUID(), "SPECIFIE").statusCode(404).extract().asString(),
                suivre("karim", fiche, "SPECIFIE").statusCode(404).extract().asString());

        verifierEtats(fiche, "VALIDEE", "IMPACT_PRODUIT");
    }

    // ------------------------------------------------------------------ REG-11 : pages du calendrier

    /** Première page du calendrier de l'espace, sur une période qui contient les séries posées. */
    private ValidatableResponse calendrier(String utilisateur, int taille) {
        return Api.enTantQue(utilisateur).queryParam("espace", espace).queryParam("depuis", EFFET.toString())
                .queryParam("jusqua", EFFET.plusYears(1).toString()).queryParam("size", taille).when().get(CALENDRIER).then();
    }

    /** Contrôle que la page demandée rend les 200 premières fiches sur 260, avec une taille de 200. */
    private void verifierPageALaBorne(int taille) {
        poser("9710", 260, "carriere", "VALIDEE");
        List<String> attendues = baseDeTest.strings("""
                SELECT f.id::text FROM fiche_reglementaire f JOIN texte_officiel t ON t.id = f.texte_id
                ORDER BY f.date_effet, t.identifiant, f.id LIMIT 200
                """);

        calendrier("jules", taille).statusCode(200).body("size", equalTo(200)).body("total", equalTo(260))
                .body("items.id", equalTo(attendues)).body("items", hasSize(200));
    }

    /** REG-11-S5 : {@code size=200} est servi tel quel. */
    @Test
    void reg11S5TailleDePageALaBorne() {
        verifierPageALaBorne(200);
    }

    /** REG-11-S6 : {@code size=201} est ramené à 200. */
    @Test
    void reg11S6TailleDePageAuDelaDeLaBorne() {
        verifierPageALaBorne(201);
    }

    /** REG-11-S7 : le calendrier d'un espace répond 404 à un non-membre, et rend ses fiches à un membre. */
    @Test
    void reg11S7EspaceDUnAutreUtilisateur() {
        poser("9711", 3, "carriere", "VALIDEE");

        calendrier("karim", 50).statusCode(404).body("items", nullValue());

        calendrier("jules", 50).statusCode(200).body("items", hasSize(3));
    }

    // ------------------------------------------------------------------ REG-21 : fiches restantes signalées

    /** REG-21-S1 : 200 fiches validées, {@code limite=200} : les 200 fiches, sans signalement. */
    @Test
    void reg21S1DeuxCentsFichesSansSignalement() {
        ExtractableResponse<Response> reponse = listerLesValidees(LIMITE_MAX);

        assertEquals(plusRecentes("9701", LIMITE_MAX), reponse.jsonPath().getList("id", String.class));
        assertEquals(LIMITE_MAX, reponse.jsonPath().getList("id").size());
        assertNull(reponse.header(FICHES_RESTANTES), "REG-21-S1 : aucune fiche ne reste");
    }

    /** REG-21-S2 : 201 fiches validées, {@code limite=200} : les 200 publications les plus récentes et le signalement. */
    @Test
    void reg21S2DeuxCentUneFichesSignalees() {
        ExtractableResponse<Response> reponse = listerLesValidees(LIMITE_MAX + 1);

        List<String> restituees = reponse.jsonPath().getList("id", String.class);
        assertEquals(LIMITE_MAX, restituees.size());
        assertEquals(plusRecentes("9701", LIMITE_MAX), restituees, "REG-21-S2 : les publications les plus récentes");
        assertEquals("true", reponse.header(FICHES_RESTANTES), "REG-21-S2 : une fiche reste");
    }

    /** REG-21-S3 : 51 fiches validées, sans paramètre {@code limite} : 50 fiches et le signalement. */
    @Test
    void reg21S3LimiteParDefaut() {
        poser("9702", 51, "carriere", "VALIDEE");

        ExtractableResponse<Response> reponse = lister("jules", Map.of());

        assertEquals(200, reponse.statusCode());
        assertEquals(plusRecentes("9702", 50), reponse.jsonPath().getList("id", String.class));
        assertEquals("true", reponse.header(FICHES_RESTANTES), "REG-21-S3 : une fiche reste au-delà de la limite par défaut");
    }

    /** REG-21-S4 : {@code limite=0} puis {@code limite=201} : 400 DONNEE_INVALIDE, aucune fiche, aucun signalement. */
    @Test
    void reg21S4LimiteHorsBornes() {
        poser("9703", LIMITE_MAX + 1, "carriere", "VALIDEE");

        for (int limite : List.of(0, LIMITE_MAX + 1)) {
            Api.enTantQue("jules").queryParam("espace", espace).queryParam("limite", limite).when().get(FICHES)
                    .then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE")).body("id", nullValue())
                    .header(FICHES_RESTANTES, nullValue());
        }
        // Assertion appariée : la borne haute est admise et rend des fiches.
        assertEquals(LIMITE_MAX, lister("jules", Map.of("limite", LIMITE_MAX)).jsonPath().getList("id").size());
    }

    /** REG-21-S5 : 201 fiches validées dont 10 du domaine « paie » ; filtrée sur ce domaine, la liste n'a aucun reste. */
    @Test
    void reg21S5CriteresPrisEnCompte() {
        reg.domaine(espace, "paie", "Paie", ines);
        poser("9704", 191, "carriere", "VALIDEE");
        poser("9705", 10, "paie", "VALIDEE");

        ExtractableResponse<Response> reponse = lister("jules", Map.of("domaine", "paie", "limite", LIMITE_MAX));

        assertEquals(200, reponse.statusCode());
        assertEquals(plusRecentes("9705", 10), reponse.jsonPath().getList("id", String.class));
        assertNull(reponse.header(FICHES_RESTANTES), "REG-21-S5 : aucune autre fiche du domaine");
    }

    /** REG-21-S6 : 200 fiches validées et une fiche en attente, invisible du lecteur : ni restituée ni signalée. */
    @Test
    void reg21S6FichesInvisiblesNonSignalees() {
        poser("9706", LIMITE_MAX, "carriere", "VALIDEE");
        poser("9707", 1, "carriere", "EN_ATTENTE_VALIDATION");

        ExtractableResponse<Response> reponse = lister("jules", Map.of("limite", LIMITE_MAX));

        assertEquals(200, reponse.statusCode());
        assertEquals(plusRecentes("9706", LIMITE_MAX), reponse.jsonPath().getList("id", String.class));
        assertNull(reponse.header(FICHES_RESTANTES), "REG-21-S6 : la fiche en attente n'est pas signalée au non-expert");
    }

    /** REG-21-S7 : l'espace compte 201 fiches validées ; un non-membre reçoit 404, sans fiche ni signalement. */
    @Test
    void reg21S7EspaceDUnAutreUtilisateur() {
        poser("9708", LIMITE_MAX + 1, "carriere", "VALIDEE");

        Api.enTantQue("karim").queryParam("espace", espace).queryParam("limite", LIMITE_MAX).when().get(FICHES)
                .then().statusCode(404).body("id", nullValue()).header(FICHES_RESTANTES, nullValue());
        // Assertion appariée : un membre de l'espace obtient la liste.
        assertEquals(LIMITE_MAX, lister("jules", Map.of("limite", LIMITE_MAX)).jsonPath().getList("id").size());
    }

    /** REG-21 : la réponse à une demande venue de l'origine du desktop expose l'en-tête de signalement à l'IHM. */
    @Test
    void reg21EnTeteExposeALOrigineDuDesktop() {
        poser("9709", 1, "carriere", "VALIDEE");

        Api.enTantQue("jules").header("Origin", ORIGINE_DESKTOP).queryParam("espace", espace).when().get(FICHES)
                .then().statusCode(200).header("Access-Control-Allow-Origin", equalTo(ORIGINE_DESKTOP))
                .header("Access-Control-Expose-Headers", containsString(FICHES_RESTANTES));
    }
}
