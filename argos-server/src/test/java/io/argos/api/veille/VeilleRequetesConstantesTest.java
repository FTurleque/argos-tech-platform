package io.argos.api.veille;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.catalog.profil.CatalogueProfils;
import io.argos.commun.Pagination;
import io.argos.commun.securite.Caller;
import io.argos.testsupport.Api;
import io.argos.testsupport.CompteurInstructions;
import io.argos.testsupport.JeuImpacts;
import io.argos.testsupport.JeuImpacts.Rangs;
import io.argos.testsupport.ReglementaireFixtures;
import io.argos.testsupport.ReglementaireFixtures.Serie;
import io.argos.testsupport.TestDb;
import io.argos.workspace.preference.ContenuVeille;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Page de « Ma veille » en un nombre fixe de lectures (PRF-17) : la composition d'une page exécute autant
 * d'instructions SQL, mesurées par {@link CompteurInstructions} sur le fil qui compose la page, quels que soient le
 * nombre d'avis et de fiches de la page, d'impacts, de projets et de paquets de chaque avis (PRF-17-S1), et le nombre
 * d'avis que retient un abonnement {@code PERSONAL} (PRF-17-S2).
 */
@QuarkusTest
class VeilleRequetesConstantesTest {

    private static final List<String> PROFILS = List.of("developpeur", "expert-metier");
    private static final LocalDate PUBLICATION = LocalDate.of(2026, 11, 1);
    private static final LocalDate EFFET = LocalDate.of(2027, 1, 1);

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuImpacts jeu;

    @Inject
    ReglementaireFixtures reg;

    @Inject
    CatalogueProfils catalogue;

    @Inject
    CompositionVeille composition;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
    }

    /** Espace de l'utilisateur, avec le domaine « paie » dont il est expert. */
    private UUID espaceDe(String utilisateur, String nom) {
        UUID espace = Api.nouvelEspace(utilisateur, nom);
        reg.domaine(espace, "paie", "Paie", Api.compte(utilisateur));
        reg.expert(espace, "paie", Api.compte(utilisateur));
        return espace;
    }

    /** Instructions exécutées pour composer la page 0 de taille 50, après une composition d'échauffement. */
    private int instructionsDeLaPremierePage(String utilisateur, UUID espace, String profil) {
        Caller appelant = new Caller(Api.compte(utilisateur), Set.of(espace), Set.of(espace), false, Set.of());
        PerimetreVeille perimetre = PerimetreVeille.demande(profil, PROFILS, catalogue);
        composition.page(perimetre, appelant, Pagination.PREMIERE, OrdreVeille.DATE, ContenuVeille.FAITS);
        try (CompteurInstructions compteur = CompteurInstructions.demarrer()) {
            int elements = composition.page(perimetre, appelant, Pagination.PREMIERE, OrdreVeille.DATE, ContenuVeille.FAITS).page()
                    .items().size();
            assertTrue(elements > 0, "la page n'est pas vide");
            return compteur.nombre();
        }
    }

    /**
     * PRF-17-S1 : une veille d'un avis et d'une fiche, puis une veille de 30 avis touchant chacun deux projets par
     * deux paquets et de 20 fiches, se composent avec le même nombre d'instructions.
     */
    @Test
    void prf17S1UnePageDUnElementEtUnePageDePlusieurs() {
        UUID petit = espaceDe("ines", "Petite veille");
        UUID projetPetit = jeu.projet(petit, "Seul", 1);
        jeu.avis("GHSA-PETIT", new Rangs(1, 1));
        jeu.impacts(projetPetit, 1, "GHSA-PETIT", new Rangs(1, 1), "OUVERT");
        reg.serie(petit, "paie", "VALIDEE", new Serie("9711", 1, PUBLICATION, EFFET, Api.compte("ines")));

        UUID grand = espaceDe("karim", "Grande veille");
        jeu.avis("GHSA-GRAND", new Rangs(1, 30));
        for (String nom : List.of("Portail", "Back-office")) {
            UUID projet = jeu.projet(grand, nom, 2);
            jeu.impacts(projet, 1, "GHSA-GRAND", new Rangs(1, 30), "OUVERT");
            jeu.impacts(projet, 2, "GHSA-GRAND", new Rangs(1, 30), "CONFIRME");
        }
        reg.serie(grand, "paie", "VALIDEE", new Serie("9712", 20, PUBLICATION, EFFET, Api.compte("karim")));

        int instructionsPetit = instructionsDeLaPremierePage("ines", petit, null);
        int instructionsGrand = instructionsDeLaPremierePage("karim", grand, null);

        assertTrue(instructionsPetit > 0, "le compteur voit les instructions du fil courant");
        assertEquals(instructionsPetit, instructionsGrand,
                "PRF-17-S1 : même nombre d'instructions pour 1 avis et 1 fiche que pour 30 avis et 20 fiches");
        for (String profil : PROFILS) {
            int instructionsDuProfil = instructionsDeLaPremierePage("ines", petit, profil);
            assertEquals(instructionsDuProfil, instructionsDeLaPremierePage("karim", grand, profil),
                    "PRF-02-S5 : nombre d'instructions fixe pour le seul profil " + profil);
            assertTrue(instructionsDuProfil <= instructionsPetit, "lire un seul profil n'ajoute aucune instruction");
        }
    }

    /** PRF-17-S2 : un abonnement qui retient un avis, puis dix, ne change pas le nombre d'instructions. */
    @Test
    void prf17S2AvisRetenusParLesAbonnements() {
        UUID espace = espaceDe("ines", "Veille abonnée");
        UUID projet = jeu.projet(espace, "Portail", 1);
        jeu.avis("GHSA-IMPACT", new Rangs(1, 3));
        jeu.impacts(projet, 1, "GHSA-IMPACT", new Rangs(1, 3), "OUVERT");
        Api.enTantQue("ines").contentType(ContentType.JSON)
                .body(Map.of("scope", "PERSONAL", "filters", List.of(Map.of("type", "PACKAGE",
                                "value", "pkg:maven/org.abonne/lib")),
                        "channel", "in_app", "frequency", "daily", "mandatory", false))
                .when().post("/api/v1/subscriptions").then().statusCode(201);
        retenusParLAbonnement(1, 1);
        int instructionsUnAvis = instructionsDeLaPremierePage("ines", espace, null);

        retenusParLAbonnement(2, 10);
        int instructionsDixAvis = instructionsDeLaPremierePage("ines", espace, null);

        assertEquals(instructionsUnAvis, instructionsDixAvis,
                "PRF-17-S2 : même nombre d'instructions pour 1 et 10 avis retenus par l'abonnement");
    }

    /** Avis du paquet suivi par l'abonnement, sans impact dans l'espace. */
    private void retenusParLAbonnement(int premier, int dernier) {
        jeu.avis("GHSA-ABONNE", new Rangs(premier, dernier));
        baseDeTest.exec("""
                INSERT INTO signal_package (signal_id, package_key, ecosystem)
                SELECT id, 'pkg:maven/org.abonne/lib', 'Maven' FROM signal
                WHERE external_id LIKE 'GHSA-ABONNE-%' ON CONFLICT DO NOTHING
                """);
    }
}
