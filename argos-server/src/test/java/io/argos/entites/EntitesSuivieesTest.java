package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Entités désignées par les abonnements : entités à collecter, une fois chacune quel que soit le nombre d'abonnés (ENT-10-S1),
 * et nombre de personnes qui suivent un univers ou un média, à partir de 5 et jamais pour une autre entité (ENT-11-S1, S2).
 * Les fonctions de la base lisent les abonnements malgré la RLS ; les comptes ne sont jamais nommés.
 */
@QuarkusTest
class EntitesSuivieesTest {

    private static final List<String> UTILISATEURS = List.of("ines", "jules", "karim", "lina", "oscar", "paul", "marc", "carla",
            "nina", "erin", "frank", "gina");
    private static final String FILM = "tmdb-film:348";
    private static final String PERSONNE = "tmdb-personne:101";
    private static final String UNIVERS = "univers:star-wars";
    private static final String MEDIA = "media:mad-movies-test";

    @Inject
    TestDb baseDeTest;

    @Inject
    RegistreEntites registre;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        baseDeTest.exec("DELETE FROM subscription");
    }

    private static IdentifiantEntite identifiant(String texte) {
        return IdentifiantEntite.analyser(texte).orElseThrow();
    }

    private void suivre(String utilisateur, String entite, String etat) {
        baseDeTest.exec("""
                INSERT INTO subscription (id, scope, owner_user_id, filters, channel, frequency, mandatory, state, created_at, profil)
                VALUES (?, 'PERSONAL', ?, ?::jsonb, 'in_app', 'daily', false, ?, now(), 'culture')
                """, UUID.randomUUID(), Api.compte(utilisateur),
                "[{\"type\":\"ENTITE\",\"value\":\"" + entite + "\"}]", etat);
    }

    private void suivreParPlusieurs(String entite, int nombre) {
        UTILISATEURS.subList(0, nombre).forEach(utilisateur -> suivre(utilisateur, entite, "ACTIVE"));
    }

    /**
     * Entités que désigne au moins un abonnement personnel actif, chacune une fois : la fonction privilégiée
     * {@code argos_entites_a_collecter} (la tâche 3.2 la branche sur la collecte planifiée).
     */
    private List<String> entitesACollecter() {
        return baseDeTest.strings("SELECT argos_entites_a_collecter() ORDER BY 1");
    }

    /** ENT-10-S1 : deux abonnés au même film donnent une seule entité à collecter. */
    @Test
    void ent10S1UneEntiteSuivieParDeuxAbonnesEstCollecteeUneFois() {
        suivre("ines", FILM, "ACTIVE");
        suivre("jules", FILM, "ACTIVE");
        suivre("jules", PERSONNE, "ACTIVE");

        assertEquals(List.of(FILM, PERSONNE), entitesACollecter());
    }

    /** Un abonnement suspendu ne fait pas collecter l'entité. */
    @Test
    void unAbonnementSuspenduNeFaitPasCollecter() {
        suivre("ines", FILM, "SUSPENDED");

        assertTrue(entitesACollecter().isEmpty());
    }

    /** Un filtre de plusieurs critères, ou d'un autre type, ne désigne que ses entités. */
    @Test
    void seulsLesFiltresEntiteDesignentUneEntite() {
        baseDeTest.exec("""
                INSERT INTO subscription (id, scope, owner_user_id, filters, channel, frequency, mandatory, state, created_at, profil)
                VALUES (?, 'PERSONAL', ?, ?::jsonb, 'in_app', 'daily', false, 'ACTIVE', now(), 'culture')
                """, UUID.randomUUID(), Api.compte("ines"),
                "[{\"type\":\"SEVERITY\",\"value\":\"HIGH\"},{\"type\":\"ENTITE\",\"value\":\"" + SERIE + "\"}]");
        baseDeTest.exec("""
                INSERT INTO subscription (id, scope, owner_user_id, filters, channel, frequency, mandatory, state, created_at, profil)
                VALUES (?, 'PERSONAL', ?, ?::jsonb, 'in_app', 'daily', false, 'ACTIVE', now(), 'developpeur')
                """, UUID.randomUUID(), Api.compte("jules"), "[{\"type\":\"SUJET\",\"value\":\"java\"}]");

        assertEquals(List.of(SERIE), entitesACollecter());
    }

    private static final String SERIE = "tmdb-serie:1399";

    /** ENT-11-S1 : une personne suivie par beaucoup n'a jamais de nombre. */
    @Test
    void ent11S1AucunNombrePourUnePersonne() {
        suivreParPlusieurs(PERSONNE, 12);
        suivreParPlusieurs(FILM, 8);

        assertEquals(Map.of(), registre.nombreDeSuiveurs(List.of(identifiant(PERSONNE), identifiant(FILM))));
    }

    /** ENT-11-S2 : un univers suivi par 12 comptes restitue 12. */
    @Test
    void ent11S2UnUniversSuiviParDouzeComptes() {
        suivreParPlusieurs(UNIVERS, 12);

        assertEquals(Map.of(identifiant(UNIVERS), 12), registre.nombreDeSuiveurs(List.of(identifiant(UNIVERS))));
    }

    /** ENT-11-S3 : un média suivi par 5 comptes exactement restitue 5 ; il est compté comme un univers. */
    @Test
    void ent11S3MediaSuiviParCinqComptes() {
        suivreParPlusieurs(MEDIA, 5);

        assertEquals(Map.of(identifiant(MEDIA), 5), registre.nombreDeSuiveurs(List.of(identifiant(MEDIA))));
    }

    /** ENT-11-S4 : à 4 comptes, l'univers n'a aucun nombre, alors que la même lecture rend celui d'un média suivi par 5. */
    @Test
    void ent11S4UniversSuiviParQuatreComptes() {
        suivreParPlusieurs(UNIVERS, 4);
        suivreParPlusieurs(MEDIA, 5);

        assertEquals(Map.of(identifiant(MEDIA), 5),
                registre.nombreDeSuiveurs(List.of(identifiant(UNIVERS), identifiant(MEDIA))));
    }

    /** Seuls les abonnements actifs comptent, et un compte compte pour un, quel que soit le nombre de ses abonnements. */
    @Test
    void seulsLesComptesActifsSontComptes() {
        suivreParPlusieurs(UNIVERS, 5);
        baseDeTest.exec("UPDATE subscription SET state = 'SUSPENDED' WHERE owner_user_id = ?", Api.compte("ines"));

        assertEquals(Map.of(), registre.nombreDeSuiveurs(List.of(identifiant(UNIVERS))));
    }

    @Test
    void uneListeVideNeLitRien() {
        assertEquals(Map.of(), registre.nombreDeSuiveurs(List.of()));
    }

    /** Les entités suivies se datent à chaque passage : une entité suivie par un abonnement, même suspendu, est rafraîchie. */
    @Test
    void lesEntitesSuiviesSontRafraichies() {
        Instant ancien = Instant.parse("2026-01-01T00:00:00Z");
        for (String entite : List.of(FILM, PERSONNE, UNIVERS)) {
            baseDeTest.exec("""
                    INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le, suivie_le)
                    VALUES (?, split_part(?, ':', 1), 'X', 'Nom', ?, ?)
                    """, entite, entite, java.sql.Timestamp.from(ancien), java.sql.Timestamp.from(ancien));
        }
        suivre("ines", FILM, "ACTIVE");
        suivre("jules", PERSONNE, "SUSPENDED");
        Instant maintenant = Instant.parse("2026-12-09T08:00:00Z");

        assertEquals(2, registre.rafraichirSuivies(maintenant));

        assertEquals(List.of(FILM, PERSONNE), baseDeTest.strings(
                "SELECT identifiant FROM entite WHERE suivie_le = ? ORDER BY identifiant", java.sql.Timestamp.from(maintenant)));
    }
}
