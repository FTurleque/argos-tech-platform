package io.argos.entites;

import static io.argos.testsupport.FluxMedias.IDENTIFIANT;
import static io.argos.testsupport.FluxMedias.NOM;
import static io.argos.testsupport.FluxMedias.flux;
import static io.argos.testsupport.FluxMedias.item;
import static io.argos.testsupport.FluxMedias.media;
import static io.argos.testsupport.FluxMedias.servir;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.FluxMedias;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Rattachement d'un article collecté à une entité suivie (ENT-09-S1, S2) : au moins deux indices parmi le nom ou un
 * alias, une œuvre et une fonction ; le motif liste les indices retenus. Le flux du média est simulé, les œuvres viennent
 * du référentiel des tests.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class RattachementArticlesTest {

    private static final IdentifiantEntite WEAVER = identifiant("tmdb-personne:101");
    private static final IdentifiantEntite HOMONYME = identifiant("tmdb-personne:202");
    private static final IdentifiantEntite EVANS = identifiant("tmdb-personne:303");
    private static final IdentifiantEntite MEDIA = identifiant("media:" + IDENTIFIANT);
    private static final OptionsSuivi TOUT = new OptionsSuivi(EnumSet.allOf(FamilleEvenement.class), "FR",
            EnumSet.allOf(FonctionPersonne.class), EnumSet.noneOf(FormatEdition.class));

    @Inject
    TestDb baseDeTest;

    @Inject
    CollecteEntites collecte;

    @Inject
    EvenementsEntites evenements;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
        entite(WEAVER, "Sigourney Weaver", "{Susan Weaver}");
        entite(HOMONYME, "Sigourney Weaver", "{}");
        entite(EVANS, "Chris Evans", "{}");
        entite(MEDIA, NOM, "{}");
    }

    private static IdentifiantEntite identifiant(String texte) {
        return IdentifiantEntite.analyser(texte).orElseThrow();
    }

    private void entite(IdentifiantEntite identifiant, String nom, String alias) {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, alias, mis_a_jour_le)
                VALUES (?, ?, ?, ?, ?::text[], now())
                """, identifiant.texte(), identifiant.source().code(), identifiant.source().type().name(), nom, alias);
    }

    private CollecteEntites.RapportMedia collecter(String... items) {
        servir(FluxMedias.CHEMIN, flux(items));
        return collecte.collecterMedia(media());
    }

    private List<String> indices(IdentifiantEntite entite) {
        return baseDeTest.strings("SELECT array_to_string(indices, ' | ') FROM entite_article WHERE entite = ?",
                entite.texte());
    }

    /** ENT-09-S1 : le motif de la personne cite « Sigourney Weaver » et « Alien ». */
    @Test
    void ent09S1LeMotifDeLaPersonneCiteLesDeuxIndices() {
        CollecteEntites.RapportMedia rapport = collecter(item("Entretien avec Sigourney Weaver sur Alien", "entretien", "x"));

        assertEquals(1, rapport.rattaches());
        assertEquals(List.of("Sigourney Weaver | Alien"), indices(WEAVER));
    }

    /**
     * ENT-09-S1 : l'article d'un média suivi et celui d'une personne suivie sont lus pour la même référence, chacun avec
     * son motif : la personne avec ses deux indices, le média sans indice, son nom étant le motif.
     */
    @Test
    void ent09S1LArticleEstLuPourLaPersonneEtPourLeMedia() {
        collecter(item("Entretien avec Sigourney Weaver sur Alien", "entretien", "<p>Un entretien exclusif.</p>"));

        List<ElementEntite> lus = evenements.lire(List.of(WEAVER, MEDIA), TOUT);

        assertEquals(2, lus.size());
        assertEquals(1, lus.stream().map(ElementEntite::id).distinct().count());
        ElementEntite personne = lus.stream().filter(element -> element.entite().equals(WEAVER)).findFirst().orElseThrow();
        ElementEntite media = lus.stream().filter(element -> element.entite().equals(MEDIA)).findFirst().orElseThrow();
        assertEquals(List.of("Sigourney Weaver", "Alien"), personne.indices());
        assertTrue(media.indices().isEmpty());
        assertEquals(ElementEntite.Type.ARTICLE, media.type());
        for (ElementEntite element : lus) {
            assertNotNull(element.article());
            assertEquals("Entretien avec Sigourney Weaver sur Alien", element.article().titre());
            assertEquals("Un entretien exclusif.", element.article().extrait());
            assertEquals("https://media.exemple.invalid/entretien", element.article().lien());
            assertEquals(NOM, element.article().rapportePar());
        }
    }

    /** ENT-09-S2 : le seul nom de « Chris Evans » ne rattache pas l'article, qui reste collecté. */
    @Test
    void ent09S2UnSeulIndiceNeRattachePas() {
        CollecteEntites.RapportMedia rapport = collecter(item("Chris Evans présente son restaurant favori", "evans", "x"));

        assertEquals(1, rapport.nouveaux());
        assertEquals(0, rapport.rattaches());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_article"));
        assertTrue(evenements.lire(List.of(EVANS), TOUT).isEmpty());
    }

    /** ENT-09-S2 : le nom et une œuvre de « Chris Evans » rattachent l'article. */
    @Test
    void leNomEtUneOeuvreRattachent() {
        collecter(item("Chris Evans revient dans Captain America", "evans", "x"));

        assertEquals(List.of("Chris Evans | Captain America"), indices(EVANS));
    }

    /** Un indice cité dans l'extrait compte comme un indice cité dans le titre. */
    @Test
    void lExtraitFournitDesIndices() {
        collecter(item("Une rencontre", "extrait", "<p>Sigourney Weaver évoque Avatar.</p>"));

        assertEquals(List.of("Sigourney Weaver | Avatar"), indices(WEAVER));
    }

    /** Deux homonymes ne reçoivent pas le même article : les œuvres les distinguent (ENT-01-S1). */
    @Test
    void lesOeuvresDistinguentDeuxHomonymes() {
        collecter(item("Sigourney Weaver rejoint Ghostbusters", "ghost", "x"));

        assertEquals(List.of(), indices(WEAVER));
        assertEquals(List.of("Sigourney Weaver | Ghostbusters"), indices(HOMONYME));
    }

    /** Une collecte rejouée ne rattache rien de plus, et un article ne se rattache qu'une fois à une entité. */
    @Test
    void uneCollecteRejoueeNeDupliquePasLeRattachement() {
        collecter(item("Entretien avec Sigourney Weaver sur Alien", "entretien", "x"));

        CollecteEntites.RapportMedia rejeu = collecte.collecterMedia(media());

        assertEquals(0, rejeu.rattaches());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite_article"));
    }

    /** Une entité suivie après la collecte reçoit les articles encore présents dans le flux à la collecte suivante. */
    @Test
    void uneEntiteSuivieTardivementRecoitLesArticlesDuFlux() {
        baseDeTest.exec("DELETE FROM entite WHERE identifiant = ?", WEAVER.texte());
        collecter(item("Entretien avec Sigourney Weaver sur Alien", "entretien", "x"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_article"));
        entite(WEAVER, "Sigourney Weaver", "{}");

        CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media());

        assertEquals(0, rapport.nouveaux());
        assertEquals(1, rapport.rattaches());
    }

    /** Les articles d'un média non suivi ne sont pas lus pour un média suivi. */
    @Test
    void lesArticlesDUnAutreMediaNeSontPasLus() {
        collecter(item("Un article sans rapport", "autre", "x"));
        baseDeTest.exec("UPDATE media_article SET media = 'autre-media'");

        assertTrue(evenements.lire(List.of(MEDIA), TOUT).isEmpty());
    }

    /** Les articles d'un média suivi se lisent du plus récemment collecté au plus ancien, une seule fois chacun. */
    @Test
    void lesArticlesDUnMediaSuiviSeLisentDuPlusRecentAuPlusAncien() {
        collecter(item("Ancien", "ancien", "x"));
        baseDeTest.exec("UPDATE media_article SET collecte_le = collecte_le - interval '1 day'");
        collecter(item("Ancien", "ancien", "x"), item("Récent", "recent", "x"));

        List<String> titres = evenements.lire(List.of(MEDIA), TOUT).stream().map(element -> element.article().titre()).toList();

        assertEquals(List.of("Récent", "Ancien"), titres);
    }

    /** Une personne et un média suivis qui donnent le même article ne le lisent pas deux fois pour la même entité. */
    @Test
    void unArticleNEstLuQuUneFoisParEntite() {
        collecter(item("Entretien avec Sigourney Weaver sur Alien", "entretien", "x"));

        Set<String> paires = new HashSet<>();
        for (ElementEntite element : evenements.lire(List.of(WEAVER, MEDIA), TOUT)) {
            assertTrue(paires.add(element.id() + "/" + element.entite().texte()));
        }
        assertEquals(2, paires.size());
    }

    /**
     * ENT-09-S1 : le motif de l'univers cite son nom et une œuvre observée chez l'un de ses membres, et l'article est lu une
     * fois pour l'univers, la personne et le média, chacun avec son motif. Le nom seul ne suffit pas à rattacher un article à
     * l'univers : l'article cite aussi « Aliens ».
     */
    @Test
    void ent09S1LeMotifDUniversCiteSonNomEtUneOeuvre() {
        IdentifiantEntite univers = identifiant("univers:alien");
        entite(univers, "Alien", "{\"Alien (franchise)\"}");
        entite(identifiant("tmdb-collection:8091"), "Alien (saga)", "{}");
        entite(identifiant("tmdb-film:679"), "Aliens", "{}");
        baseDeTest.exec("INSERT INTO entite_lien (parent, enfant, fonction, observe_le) VALUES "
                + "('tmdb-collection:8091', 'tmdb-film:679', '', now())");

        CollecteEntites.RapportMedia rapport = collecter(
                item("Entretien avec Sigourney Weaver sur Alien et Aliens", "entretien", "x"));

        assertEquals(List.of("Alien | Aliens"), indices(univers));
        assertEquals(List.of("Sigourney Weaver | Alien | Aliens"), indices(WEAVER));
        assertEquals(2, rapport.rattaches());
        List<ElementEntite> lus = evenements.lire(List.of(univers, WEAVER, MEDIA), TOUT);
        assertEquals(3, lus.size());
        assertEquals(1, lus.stream().map(ElementEntite::id).distinct().count());
    }

    /** Le nom d'un univers, seul, ne rattache pas un article : les œuvres de l'univers le distinguent d'un simple mot. */
    @Test
    void leNomSeulDUnUniversNeRattachePas() {
        IdentifiantEntite univers = identifiant("univers:alien");
        entite(univers, "Alien", "{}");

        collecter(item("Un alien a été vu dans le ciel", "ovni", "x"));

        assertEquals(List.of(), indices(univers));
    }
}
