package io.argos.api.veille;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.JeuImpacts;
import io.argos.testsupport.JeuImpacts.Rangs;
import io.argos.testsupport.ReglementaireFixtures;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;

/**
 * Total exact de « Ma veille », sans troncature (PRF-10) : tous les avis impactant un projet des espaces de
 * l'appelant sont comptés et atteignables par pagination, un avis retenu à la fois par un profil et un abonnement une
 * seule fois, aucun avis hors périmètre. Chaque page est la tranche de l'union complète lue en une page.
 */
@QuarkusTest
class VeilleTotalExactTest {

    private static final String PREFIXE = "GHSA-TOTAL";
    private static final String HORS = "GHSA-HORS";
    private static final int AVIS = 260;
    private static final int IMPACTS_ACTIFS = 450;
    private static final int TAILLE = 50;

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuImpacts jeu;

    @Inject
    ReglementaireFixtures reg;

    private UUID espace;
    private UUID projet;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        for (String utilisateur : List.of("ines", "karim")) {
            baseDeTest.exec("DELETE FROM workspace_preference_utilisateur WHERE compte_id = ?", Api.compte(utilisateur));
        }
        espace = Api.nouvelEspace("ines", "Total exact");
        projet = jeu.projet(espace, "Portail", 2);
        activer("ines", "developpeur");
    }

    private static void activer(String utilisateur, String... profils) {
        Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(Map.of("profilsActifs", List.of(profils)))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);
    }

    private static String abonner(String utilisateur, String type, String valeur) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON)
                .body(Map.of("scope", "PERSONAL", "filters", List.of(Map.of("type", type, "value", valeur)),
                        "channel", "in_app", "frequency", "daily", "mandatory", false))
                .when().post("/api/v1/subscriptions").then().statusCode(201).extract().path("id");
    }

    private static JsonPath page(String utilisateur, int page, int taille) {
        return Api.enTantQue(utilisateur).queryParam("page", page).queryParam("size", taille)
                .when().get("/api/v1/me/veille").then().statusCode(200).extract().jsonPath();
    }

    /** 260 avis impactant le projet par 450 impacts actifs. */
    private void jeuAuDelaDe200Impacts() {
        jeu.avis(PREFIXE, new Rangs(1, AVIS));
        jeu.impacts(projet, 1, PREFIXE, new Rangs(1, AVIS), "OUVERT");
        jeu.impacts(projet, 2, PREFIXE, new Rangs(1, IMPACTS_ACTIFS - AVIS), "CONFIRME");
    }

    /** PRF-10-S1 : total de 260 et pages 0 à 5 qui restituent les 260 avis, du plus récent au plus ancien. */
    @Test
    void prf10S1PlusDe200ImpactsActifs() {
        jeuAuDelaDe200Impacts();
        Api.enTantQue("ines").when().get("/api/v1/me/veille").then().statusCode(200);

        List<String> restitues = new ArrayList<>();
        for (int numero = 0; numero <= AVIS / TAILLE; numero++) {
            JsonPath page = page("ines", numero, TAILLE);
            assertEquals(AVIS, page.getInt("total"), "page " + numero);
            restitues.addAll(page.getList("items.identifiant", String.class));
        }
        List<String> attendus = new ArrayList<>();
        for (int rang = 1; rang <= AVIS; rang++) {
            attendus.add(PREFIXE + "-" + rang);
        }
        assertEquals(attendus, restitues);
        assertEquals(List.of("Portail"), page("ines", 5, TAILLE).getList("items[0].projets.projet"),
                "un avis profond porte ses projets");
    }

    /** PRF-10-S3 : dernière page de 10, page suivante vide, aucune profondeur maximale. */
    @Test
    void prf10S3DernierePage() {
        jeuAuDelaDe200Impacts();

        assertEquals(AVIS % TAILLE, page("ines", 5, TAILLE).getList("items").size());
        for (int numero : new int[] {6, 100}) {
            JsonPath page = page("ines", numero, TAILLE);
            assertTrue(page.getList("items").isEmpty(), "page " + numero);
            assertEquals(AVIS, page.getInt("total"));
        }
    }

    /** PRF-10-S2 : un avis retenu par le profil et par un abonnement est restitué et compté une seule fois. */
    @Test
    void prf10S2AvisRetenuParUnProfilEtUnAbonnement() {
        jeu.avis(PREFIXE, new Rangs(1, 3));
        jeu.impacts(projet, 1, PREFIXE, new Rangs(1, 3), "OUVERT");
        String abonnement = abonner("ines", "SOURCE", "OSV");

        JsonPath veille = page("ines", 0, TAILLE);

        assertEquals(3, veille.getInt("total"));
        assertEquals(3, veille.getList("items").size());
        assertEquals(List.of("developpeur"), veille.getList("items[0].profils"));
        assertEquals(List.of("securite"), veille.getList("items[0].rubriques.identifiant"));
        assertEquals(List.of(abonnement), veille.getList("items[0].abonnements"));
    }

    /** PRF-10-S4 : ni les avis des autres espaces ni les impacts résolus ou écartés ne sont restitués ou comptés. */
    @Test
    void prf10S4ImpactsHorsPerimetreExclus() {
        jeu.avis(PREFIXE, new Rangs(1, 1));
        jeu.impacts(projet, 1, PREFIXE, new Rangs(1, 1), "OUVERT");
        jeu.avis(HORS, new Rangs(1, 3));
        UUID ailleurs = jeu.projet(Api.nouvelEspace("karim", "Autre espace"), "Secret", 1);
        jeu.impacts(ailleurs, 1, HORS, new Rangs(1, 1), "OUVERT");
        jeu.impacts(projet, 1, HORS, new Rangs(2, 2), "RESOLU");
        jeu.impacts(projet, 1, HORS, new Rangs(3, 3), "ECARTE");

        JsonPath veille = page("ines", 0, TAILLE);

        assertEquals(1, veille.getInt("total"));
        assertEquals(List.of(PREFIXE + "-1"), veille.getList("items.identifiant"));
        assertEquals(List.of(1, 0, 0), veille.getList("sommaire.nombre", Integer.class));
    }

    /**
     * Le sommaire compte toute la veille et ne dépend pas de la page lue : les avis impactants au-delà de la page,
     * retenus aussi par un abonnement, comptent dans leur rubrique ; ceux que seul l'abonnement retient, dans aucune.
     */
    @Test
    void leSommaireCompteTouteLaVeille() {
        jeu.avis(PREFIXE, new Rangs(1, 12));
        jeu.impacts(projet, 1, PREFIXE, new Rangs(1, 10), "OUVERT");
        abonner("ines", "SOURCE", "OSV");

        for (int numero : new int[] {0, 1, 100}) {
            JsonPath veille = page("ines", numero, 5);
            assertEquals(12, veille.getInt("total"), "page " + numero);
            assertEquals(List.of("securite", "versions", "fins-de-support"), veille.getList("sommaire.identifiant"),
                    "page " + numero);
            assertEquals(List.of(10, 0, 0), veille.getList("sommaire.nombre", Integer.class), "page " + numero);
        }
        assertEquals("developpeur", page("ines", 0, 5).getString("sommaire[0].profil"));
        assertEquals("Sécurité", page("ines", 0, 5).getString("sommaire[0].libelle"));
    }

    /**
     * INV-1 : chaque page est la tranche de l'union complète, avis impactants, avis des seuls abonnements et fiche
     * validée mêlés, quelle que soit la taille de page.
     */
    @Test
    void chaquePageEstLaTrancheDeLUnionComplete() {
        activer("ines", "developpeur", "expert-metier");
        jeu.avis(PREFIXE, new Rangs(1, 12));
        jeu.impacts(projet, 1, PREFIXE, new Rangs(1, 7), "OUVERT");
        // Les avis 8 à 12 ne sont retenus que par l'abonnement ; l'avis HORS-1 est de même date que l'avis 1.
        jeu.avis(HORS, new Rangs(1, 1));
        jeu.impacts(projet, 2, HORS, new Rangs(1, 1), "OUVERT");
        abonner("ines", "SOURCE", "OSV");
        UUID ines = Api.compte("ines");
        reg.domaine(espace, "paie", "Paie", ines);
        reg.expert(espace, "paie", ines);
        reg.fiche(reg.texte("JORFTEXT000097300001", "Décret", LocalDate.of(2026, 11, 20), LocalDate.of(2027, 1, 1)),
                espace, "paie", "VALIDEE", "Résumé relu.", ines);

        JsonPath complete = page("ines", 0, 200);
        List<String> union = complete.getList("items.identifiant", String.class);
        assertEquals(14, union.size());
        assertEquals(14, complete.getInt("total"));
        assertEquals(union.size(), new HashSet<>(union).size());
        for (int taille : new int[] {1, 3, 5}) {
            List<String> paginee = new ArrayList<>();
            List<List<String>> projets = new ArrayList<>();
            for (int numero = 0; numero * taille < union.size(); numero++) {
                JsonPath page = page("ines", numero, taille);
                assertEquals(union.size(), page.getInt("total"), "taille " + taille + ", page " + numero);
                paginee.addAll(page.getList("items.identifiant", String.class));
                projets.addAll(page.getList("items.projets.projet"));
            }
            assertEquals(union, paginee, "taille de page " + taille);
            assertEquals(complete.getList("items.projets.projet"), projets, "projets des avis, taille " + taille);
        }
    }

    /**
     * PRF-10-S5 : 260 fiches validées sur deux espaces, dont les dates de publication se recoupent, et 15 fiches en
     * attente visibles de l'experte sous la RLS : total de 260 et pages 0 à 5 qui restituent les 260 fiches validées,
     * chacune une fois, dans l'ordre de PRF-09, et aucune fiche en attente.
     */
    @Test
    void prf10S5PlusDe200FichesValidees() {
        activer("ines", "expert-metier");
        UUID ines = Api.compte("ines");
        UUID second = Api.nouvelEspace("ines", "Total exact, second espace");
        LocalDate publication = LocalDate.of(2026, 11, 1);
        LocalDate effet = LocalDate.of(2027, 1, 1);
        for (UUID espaceDesFiches : List.of(espace, second)) {
            reg.domaine(espaceDesFiches, "paie", "Paie", ines);
        }
        reg.expert(espace, "paie", ines);
        reg.serie(espace, "paie", "VALIDEE", new ReglementaireFixtures.Serie("9701", 140, publication, effet, ines));
        reg.serie(second, "paie", "VALIDEE", new ReglementaireFixtures.Serie("9702", AVIS - 140, publication, effet, ines));
        reg.serie(espace, "paie", "EN_ATTENTE_VALIDATION",
                new ReglementaireFixtures.Serie("9703", 15, publication.plusDays(1), effet, null));

        List<String> restitues = new ArrayList<>();
        for (int numero = 0; numero <= AVIS / TAILLE; numero++) {
            JsonPath page = page("ines", numero, TAILLE);
            assertEquals(AVIS, page.getInt("total"), "page " + numero);
            restitues.addAll(page.getList("items.id", String.class));
        }
        List<String> attendues = baseDeTest.strings("""
                SELECT f.id::text FROM fiche_reglementaire f JOIN texte_officiel t ON t.id = f.texte_id
                WHERE f.etat_validation = 'VALIDEE' ORDER BY t.date_publication DESC, f.id
                """);
        assertEquals(AVIS, attendues.size());
        assertEquals(attendues, restitues, "chaque fiche validée une fois, dans l'ordre de PRF-09, aucune en attente");
    }

    /** Un profil qui bloque les avis (validation humaine exigée) n'en compte aucun. */
    @Test
    void avisNonRangesParLesProfilsActifsNonComptes() {
        activer("ines", "expert-metier");
        jeu.avis(PREFIXE, new Rangs(1, 4));
        jeu.impacts(projet, 1, PREFIXE, new Rangs(1, 4), "OUVERT");

        JsonPath veille = page("ines", 0, TAILLE);
        assertEquals(0, veille.getInt("total"));
        assertEquals(List.of("reglementation", "normes-declaratives"), veille.getList("sommaire.identifiant"));
        assertEquals(List.of(0, 0), veille.getList("sommaire.nombre", Integer.class));
    }
}
