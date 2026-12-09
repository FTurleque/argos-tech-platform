package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.commun.securite.Caller;
import io.argos.entites.ElementEntite;
import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.argos.workspace.subscription.SubscriptionService;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Dépliage du filtre {@code ENTITE} par {@link SignauxAbonnements} (ABO-11-S1, ENT-09-S1 pour le regroupement) : les
 * événements et articles de l'entité qui respectent les options, chaque élément une seule fois avec ses motifs.
 */
@QuarkusTest
class ElementsEntitesAbonnementsTest {

    private static final String FILM = "tmdb-film:348";
    private static final String PERSONNE = "tmdb-personne:101";

    @Inject
    TestDb baseDeTest;

    @Inject
    SubscriptionService subscriptions;

    @Inject
    SignauxAbonnements signauxAbonnements;

    private UUID ines;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        ines = Api.compte("ines");
        entite(FILM, "FILM", "Alien");
        entite(PERSONNE, "PERSONNE", "Sigourney Weaver");
    }

    private void entite(String identifiant, String type, String nom) {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES (?, split_part(?, ':', 1), ?, ?, now())
                """, identifiant, identifiant, type, nom);
    }

    private UUID evenement(String entite, String pays, String type, String date, String statut) {
        UUID id = UUID.randomUUID();
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le)
                VALUES (?, ?, ?, ?, ?::date, ?, now())
                """, id, entite, pays, type, date, statut);
        return id;
    }

    private void article(UUID article, String entite, String indices) {
        baseDeTest.exec("""
                INSERT INTO entite_article (element_id, entite, indices, rattache_le)
                VALUES (?, ?, ?::text[], now())
                """, article, entite, indices);
    }

    private String suivre(String entite, String options) {
        String filtre = "{\"type\":\"ENTITE\",\"value\":\"" + entite + "\"" + (options == null ? "" : ",\"options\":" + options)
                + "}";
        return Api.enTantQue("ines").contentType(ContentType.JSON)
                .body("{\"scope\":\"PERSONAL\",\"filters\":[" + filtre
                        + "],\"channel\":\"in_app\",\"frequency\":\"daily\",\"mandatory\":false}")
                .when().post("/api/v1/subscriptions").then().statusCode(201).extract().path("id");
    }

    private SignauxAbonnements.Correspondances retenus() {
        Caller appelant = new Caller(ines, Set.of(), Set.of(), false, Set.of());
        return signauxAbonnements.pour(subscriptions.activeFor(ines, Set.of()), appelant);
    }

    private static List<UUID> identifiants(SignauxAbonnements.Correspondances retenus) {
        return retenus.entites().stream().map(retenu -> retenu.element().id()).toList();
    }

    /** ABO-11-S1 : seules les sorties en salle du territoire choisi sont retenues (ENT-05-S2 : pas la sortie numérique). */
    @Test
    void abo11S1OptionsAppliquees() {
        UUID sortieFrance = evenement(FILM, "FR", "SALLE", "2026-03-12", "ANNONCE");
        evenement(FILM, "FR", "NUMERIQUE", "2026-06-01", "ANNONCE");
        evenement(FILM, "US", "SALLE", "2026-03-12", "ANNONCE");
        suivre(FILM, "{\"evenements\":[\"SORTIES\"],\"territoire\":\"FR\"}");

        SignauxAbonnements.Correspondances retenus = retenus();

        assertEquals(List.of(sortieFrance), identifiants(retenus));
        ElementEntite premier = retenus.entites().get(0).element();
        assertEquals(ElementEntite.Type.EVENEMENT, premier.type());
        assertEquals("tmdb-film:348", premier.entite().texte());
        assertEquals("Alien", premier.nom());
        assertEquals("FR", premier.pays());
        assertEquals("ANNONCE", premier.statut());
    }

    /** Un autre territoire choisi retient les sorties de ce territoire. */
    @Test
    void leTerritoireChoisiEstApplique() {
        evenement(FILM, "FR", "SALLE", "2026-03-12", "ANNONCE");
        UUID etatsUnis = evenement(FILM, "US", "SALLE", "2026-03-12", "ANNONCE");
        suivre(FILM, "{\"territoire\":\"US\"}");

        assertEquals(List.of(etatsUnis), identifiants(retenus()));
    }

    /** Sans le type « Sorties », aucune sortie n'est retenue ; les articles le sont par le type « Actualités ». */
    @Test
    void lesTypesChoisisSontAppliques() {
        evenement(FILM, "FR", "SALLE", "2026-03-12", "ANNONCE");
        UUID article = UUID.randomUUID();
        article(article, FILM, "{Alien,Mad Movies}");
        suivre(FILM, "{\"evenements\":[\"ACTUALITES\"]}");

        SignauxAbonnements.Correspondances retenus = retenus();

        assertEquals(List.of(article), identifiants(retenus));
        assertEquals(ElementEntite.Type.ARTICLE, retenus.entites().get(0).element().type());
        assertEquals(List.of("Alien", "Mad Movies"), retenus.entites().get(0).element().indices());
    }

    /** Sans option, le territoire vaut FR et tous les types sont retenus (ENT-03-S4). */
    @Test
    void sansOptionLeSuiviRetientLesSortiesDeFranceEtLesArticles() {
        UUID france = evenement(FILM, "FR", "SALLE", "2026-03-12", "ANNONCE");
        evenement(FILM, "US", "SALLE", "2026-03-12", "ANNONCE");
        UUID article = UUID.randomUUID();
        article(article, FILM, "{Alien,Mad Movies}");
        suivre(FILM, null);

        assertEquals(Set.of(france, article), Set.copyOf(identifiants(retenus())));
    }

    /** Une sortie retirée de la source n'est plus restituée (DC-4). */
    @Test
    void uneSortieRetireeNEstPasRetenue() {
        UUID reportee = evenement(FILM, "FR", "SALLE", "2026-04-16", "REPORTE");
        evenement(FILM, "FR", "NUMERIQUE", "2026-06-01", "RETIRE");
        suivre(FILM, null);

        assertEquals(List.of(reportee), identifiants(retenus()));
    }

    /** Un filtre ENTITE ne retient aucun signal : les éléments d'entités ne sont pas des avis (PRF-21). */
    @Test
    void unFiltreEntiteNeRetientAucunSignal() {
        evenement(FILM, "FR", "SALLE", "2026-03-12", "ANNONCE");
        suivre(FILM, null);

        assertTrue(retenus().signaux().isEmpty());
    }

    /** L'élément porte le motif de l'entité suivie : son identifiant et son nom (SUJ-10). */
    @Test
    void lElementPorteLeMotifDeLEntiteSuivie() {
        evenement(FILM, "FR", "SALLE", "2026-03-12", "ANNONCE");
        String abonnement = suivre(FILM, null);

        SignauxAbonnements.ElementRetenu retenu = retenus().entites().get(0);

        assertEquals(List.of(new MotifVeille(MotifVeille.Type.ENTITE, FILM, "Alien")), retenu.motifs());
        assertEquals(Set.of(UUID.fromString(abonnement)), retenu.retenusPar());
    }

    /** ENT-09-S1 : un article rattaché à deux entités suivies est restitué une fois, avec les deux motifs. */
    @Test
    void ent09S1UnArticleUneFoisAvecSesMotifs() {
        UUID article = UUID.randomUUID();
        article(article, PERSONNE, "{Sigourney Weaver,Alien}");
        article(article, FILM, "{Alien,Mad Movies}");
        String abonnementPersonne = suivre(PERSONNE, null);
        String abonnementFilm = suivre(FILM, null);

        SignauxAbonnements.Correspondances retenus = retenus();

        assertEquals(List.of(article), identifiants(retenus));
        SignauxAbonnements.ElementRetenu retenu = retenus.entites().get(0);
        assertEquals(List.of(
                new MotifVeille(MotifVeille.Type.ENTITE, PERSONNE, "Sigourney Weaver : « Sigourney Weaver », « Alien »"),
                new MotifVeille(MotifVeille.Type.ENTITE, FILM, "Alien : « Alien », « Mad Movies »")), retenu.motifs());
        assertEquals(Set.of(UUID.fromString(abonnementPersonne), UUID.fromString(abonnementFilm)), retenu.retenusPar());
    }

    /** Deux abonnements à la même entité ne donnent qu'un motif, et retiennent chacun l'élément. */
    @Test
    void deuxAbonnementsALaMemeEntiteDonnentUnSeulMotif() {
        evenement(FILM, "FR", "SALLE", "2026-03-12", "ANNONCE");
        String premier = suivre(FILM, "{\"territoire\":\"FR\"}");
        String second = suivre(FILM, "{\"evenements\":[\"SORTIES\"]}");

        SignauxAbonnements.Correspondances retenus = retenus();

        assertEquals(1, retenus.entites().size());
        assertEquals(1, retenus.entites().get(0).motifs().size());
        assertEquals(Set.of(UUID.fromString(premier), UUID.fromString(second)), retenus.entites().get(0).retenusPar());
    }

    /**
     * Décision provisoire (Q-6, à confirmer par le porteur) : un rattachement signalé hors sujet par l'exploitant n'est plus
     * restitué ; les autres rattachements du même article le sont toujours.
     */
    @Test
    void unRattachementSignaleNEstPlusRestitue() {
        UUID article = UUID.randomUUID();
        article(article, PERSONNE, "{Sigourney Weaver,Alien}");
        article(article, FILM, "{Alien,Mad Movies}");
        baseDeTest.exec("""
                INSERT INTO entite_signalement (id, element_id, entite, media, titre, motif, signale_le)
                VALUES (?, ?, ?, 'mad-movies', 'Titre', 'HORS_SUJET', now())
                """, UUID.randomUUID(), article, PERSONNE);
        suivre(PERSONNE, null);
        assertEquals(List.of(), identifiants(retenus()));

        suivre(FILM, null);

        SignauxAbonnements.Correspondances retenus = retenus();
        assertEquals(List.of(article), identifiants(retenus));
        assertEquals(List.of(FILM), retenus.entites().get(0).motifs().stream().map(MotifVeille::id).toList());
    }

    /** Un abonnement suspendu ne retient rien. */
    @Test
    void unAbonnementSuspenduNeRetientRien() {
        evenement(FILM, "FR", "SALLE", "2026-03-12", "ANNONCE");
        String abonnement = suivre(FILM, null);
        Api.enTantQue("ines").when().post("/api/v1/subscriptions/" + abonnement + "/suspension").then().statusCode(200);

        assertTrue(retenus().entites().isEmpty());
    }

    /** Un filtre dont l'identifiant stocké est illisible ne retient rien et n'interrompt pas la restitution. */
    @Test
    void unIdentifiantIllisibleEnBaseNeRetientRien() {
        suivre(FILM, null);
        baseDeTest.exec("""
                UPDATE subscription SET filters = '[{"type":"ENTITE","value":"star-wars"}]'::jsonb WHERE owner_user_id = ?
                """, ines);

        assertTrue(retenus().entites().isEmpty());
    }
}
