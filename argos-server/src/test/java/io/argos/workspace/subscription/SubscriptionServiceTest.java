package io.argos.workspace.subscription;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/**
 * Contrôle d'une demande d'abonnement avant tout enregistrement (ABO-01, ABO-02) : chaque attribut manquant ou invalide
 * est refusé et nommé, dans l'ordre de la spécification. Le refus précède l'écriture : aucun abonnement n'est créé.
 */
class SubscriptionServiceTest {

    private static final List<SubscriptionRequest.Filter> RUST = List.of(new SubscriptionRequest.Filter("TECHNOLOGY", "rust"));

    private final UUID alice = UUID.randomUUID();

    private static String attributRefuse(SubscriptionRequest demande) {
        return assertThrows(SubscriptionRejectedException.class, () -> ValidationAbonnement.validate(demande)).attribute();
    }

    /** ABO-01-S1 : un abonnement sans portée est refusé. */
    @Test
    void abo01S1AbonnementSansPorteeRefuse() {
        assertEquals("scope", attributRefuse(new SubscriptionRequest(null, null, alice, RUST, "in_app", "daily", false, null)));
        assertEquals("scope", attributRefuse(null));
    }

    /** ABO-02-S2 : filtres vides, canal absent ou caractère obligatoire absent : l'attribut manquant est nommé. */
    @Test
    void abo02S2AttributManquant() {
        assertEquals("filters", attributRefuse(new SubscriptionRequest("PERSONAL", null, alice, List.of(), "in_app", "daily", false, "developpeur")));
        assertEquals("channel", attributRefuse(new SubscriptionRequest("PERSONAL", null, alice, RUST, null, "daily", false, "developpeur")));
        assertEquals("mandatory", attributRefuse(new SubscriptionRequest("PERSONAL", null, alice, RUST, "x", "daily", null, "developpeur")));
    }

    /** ABO-14 : un abonnement personnel est rattaché à un profil, un abonnement d'équipe à aucun. */
    @Test
    void abo14ProfilExigeDUnPersonnelEtRefuseAUnAbonnementDEquipe() {
        UUID espace = UUID.randomUUID();

        assertEquals("profil", attributRefuse(new SubscriptionRequest("PERSONAL", null, alice, RUST, "in_app", "daily", false, " ")));
        assertEquals("profil", attributRefuse(
                new SubscriptionRequest("TEAM", espace, null, RUST, "in_app", "daily", false, "developpeur")));
        assertEquals("TEAM", ValidationAbonnement.validate(
                new SubscriptionRequest("TEAM", espace, null, RUST, "in_app", "daily", false, null)).scope());
    }

    /** ALR-01 : une gravité minimale inconnue est refusée dès la création de la règle. */
    @Test
    void graviteMinimaleInconnueRefuseeALaCreationDeLaRegle() {
        assertEquals("filters", attributRefuse(new SubscriptionRequest("PERSONAL", null, alice,
                List.of(new SubscriptionRequest.Filter("SEVERITY", "URGENTE")), "email", "immediate", false, "developpeur")));
    }

    /** ABO-10 : le type SUJET est un type de filtre accepté, sa valeur est conservée telle quelle. */
    @Test
    void abo10LeFiltreSujetEstUnTypeConnu() {
        ValidationAbonnement.Validated valide = ValidationAbonnement.validate(new SubscriptionRequest("PERSONAL", null, alice,
                List.of(new SubscriptionRequest.Filter("sujet", " python ")), "in_app", "daily", false, "developpeur"));

        assertEquals(List.of(new SubscriptionRequest.Filter("SUJET", "python")), valide.filters());
    }

    /** ABO-10-S2 : un sujet que le catalogue ne connaît pas est refusé, en nommant le filtre et le sujet. */
    @Test
    void abo10S2SujetInconnuRefuse() {
        SujetsConnus catalogue = identifiant -> "python".equals(identifiant);

        ValidationAbonnement.verifierSujets(List.of(new SubscriptionRequest.Filter("SUJET", "python"),
                new SubscriptionRequest.Filter("TECHNOLOGY", "inexistant")), catalogue);
        SubscriptionRejectedException refus = assertThrows(SubscriptionRejectedException.class,
                () -> ValidationAbonnement.verifierSujets(List.of(new SubscriptionRequest.Filter("SUJET", "inexistant")),
                        catalogue));

        assertEquals("filters", refus.attribute());
        assertEquals("sujet inconnu : inexistant", refus.getMessage());
    }

    private static final SubscriptionRequest.Filter FILM = new SubscriptionRequest.Filter("ENTITE", "tmdb-film:348");

    /** Contrôle d'entités qui n'accepte que les identifiants de TMDB pour un film. */
    private static final ControleEntites FILMS_SEULS = filtre -> filtre.value().startsWith("tmdb-film:")
            ? java.util.Optional.empty() : java.util.Optional.of("identifiant mal formé : " + filtre.value());

    /** ABO-11 : le type ENTITE est un type de filtre accepté, sa valeur et ses options sont conservées. */
    @Test
    void abo11LeFiltreEntiteEstUnTypeConnuAvecSesOptions() {
        SubscriptionRequest.Options options = new SubscriptionRequest.Options(List.of("SORTIES"), "FR", null, null);

        ValidationAbonnement.Validated valide = ValidationAbonnement.validate(new SubscriptionRequest("PERSONAL", null, alice,
                List.of(new SubscriptionRequest.Filter("entite", " tmdb-film:348 ", options)), "in_app", "daily", false, "developpeur"));

        assertEquals(List.of(new SubscriptionRequest.Filter("ENTITE", "tmdb-film:348", options)), valide.filters());
    }

    /** Les options n'appartiennent qu'au filtre ENTITE. */
    @Test
    void desOptionsSurUnAutreFiltreSontRefusees() {
        SubscriptionRequest.Options options = new SubscriptionRequest.Options(null, "FR", null, null);

        assertEquals("filters", attributRefuse(new SubscriptionRequest("PERSONAL", null, alice,
                List.of(new SubscriptionRequest.Filter("TECHNOLOGY", "rust", options)), "in_app", "daily", false, "developpeur")));
    }

    /** ABO-11-S2 : un abonnement d'équipe au filtre ENTITE est refusé en nommant le filtre. */
    @Test
    void abo11S2AbonnementDEquipeRefuse() {
        SubscriptionRejectedException refus = assertThrows(SubscriptionRejectedException.class,
                () -> ValidationAbonnement.verifierEntites("TEAM", List.of(FILM), FILMS_SEULS));

        assertEquals("filters", refus.attribute());
        assertEquals("le filtre ENTITE est réservé aux abonnements personnels", refus.getMessage());
    }

    /** ABO-11-S3 : un identifiant mal formé est refusé en nommant le filtre. */
    @Test
    void abo11S3IdentifiantMalFormeRefuse() {
        ValidationAbonnement.verifierEntites("PERSONAL", List.of(FILM, new SubscriptionRequest.Filter("TECHNOLOGY", "rust")),
                FILMS_SEULS);
        SubscriptionRejectedException refus = assertThrows(SubscriptionRejectedException.class,
                () -> ValidationAbonnement.verifierEntites("PERSONAL",
                        List.of(new SubscriptionRequest.Filter("ENTITE", "star-wars")), FILMS_SEULS));

        assertEquals("filters", refus.attribute());
        assertEquals("filtre ENTITE : identifiant mal formé : star-wars", refus.getMessage());
    }

    private static final SubscriptionRequest.Filter BAROMETRE = new SubscriptionRequest.Filter("BAROMETRE", "M1805:DEP-69");

    /** Contrôle de baromètres qui ne connaît que le métier M1805 en France métropolitaine. */
    private static final ControleBarometres METIER_CONNU = filtre -> filtre.value().startsWith("M1805:")
            ? java.util.Optional.empty() : java.util.Optional.of("métier inconnu : " + filtre.value());

    /** ABO-12 : le type BAROMETRE est un type de filtre accepté, sa valeur est conservée telle quelle. */
    @Test
    void abo12LeFiltreBarometreEstUnTypeConnu() {
        ValidationAbonnement.Validated valide = ValidationAbonnement.validate(new SubscriptionRequest("PERSONAL", null, alice,
                List.of(new SubscriptionRequest.Filter("barometre", " M1805:DEP-69 ")), "in_app", "daily", false, "developpeur"));

        assertEquals(List.of(BAROMETRE), valide.filters());
    }

    /** ABO-12-S2 : un abonnement d'équipe au filtre BAROMETRE est refusé en nommant le filtre. */
    @Test
    void abo12S2AbonnementDEquipeRefuse() {
        SubscriptionRejectedException refus = assertThrows(SubscriptionRejectedException.class,
                () -> ValidationAbonnement.verifierBarometres("TEAM", List.of(BAROMETRE), METIER_CONNU));

        assertEquals("filters", refus.attribute());
        assertEquals("le filtre BAROMETRE est réservé aux abonnements personnels", refus.getMessage());
    }

    /** ABO-12-S1 et S4 : un métier ou un territoire que le contrôle refuse est refusé en nommant le filtre. */
    @Test
    void abo12S1EtS4MetierOuTerritoireInconnuRefuse() {
        ValidationAbonnement.verifierBarometres("PERSONAL", List.of(BAROMETRE), METIER_CONNU);
        ValidationAbonnement.verifierBarometres("PERSONAL", List.of(new SubscriptionRequest.Filter("TECHNOLOGY", "rust")),
                METIER_CONNU);
        SubscriptionRejectedException refus = assertThrows(SubscriptionRejectedException.class,
                () -> ValidationAbonnement.verifierBarometres("PERSONAL",
                        List.of(new SubscriptionRequest.Filter("BAROMETRE", "Z9999:FR")), METIER_CONNU));

        assertEquals("filters", refus.attribute());
        assertEquals("filtre BAROMETRE : métier inconnu : Z9999:FR", refus.getMessage());
    }

    /** Un baromètre est l'unique filtre de son abonnement : un autre filtre ne se combine pas avec lui. */
    @Test
    void unBarometreEstLUniqueFiltreDeSonAbonnement() {
        SubscriptionRejectedException refus = assertThrows(SubscriptionRejectedException.class,
                () -> ValidationAbonnement.verifierBarometres("PERSONAL",
                        List.of(BAROMETRE, new SubscriptionRequest.Filter("TECHNOLOGY", "rust")), METIER_CONNU));

        assertEquals("filters", refus.attribute());
        assertEquals("le filtre BAROMETRE est l'unique filtre de l'abonnement", refus.getMessage());
    }
}
