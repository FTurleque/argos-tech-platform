package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.conservation.RegleConservation;
import io.argos.testsupport.Api;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Règles de conservation des entités (DATA-0056, ENT-01) : une entité qui n'est plus suivie depuis 90 jours est supprimée
 * avec ses événements, ses rattachements et ses signalements ; un article de média échu est supprimé avec ses rattachements
 * à des entités, mais le titre de son signalement reste dans le signalement. Ces durées sont provisoires, en attente de la
 * décision du porteur (question Q-5 de la tranche C).
 */
@QuarkusTest
class ConservationEntitesTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-09T08:00:00Z");
    private static final Instant LIMITE = MAINTENANT.minus(Duration.ofDays(90));
    private static final Instant ANCIEN = MAINTENANT.minus(Duration.ofDays(120));
    private static final Instant RECENT = MAINTENANT.minus(Duration.ofDays(10));
    private static final String FILM = "tmdb-film:348";
    private static final String SERIE = "tmdb-serie:1399";
    private static final String PERSONNE = "tmdb-personne:101";

    @Inject
    TestDb baseDeTest;

    @Inject
    @Any
    Instance<RegleConservation> regles;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        baseDeTest.exec("DELETE FROM subscription");
    }

    private RegleConservation regle(String nom) {
        for (RegleConservation regle : regles) {
            if (regle.nom().equals(nom)) {
                return regle;
            }
        }
        throw new AssertionError("règle de conservation absente : " + nom);
    }

    private long purgerEntites() {
        RegleConservation regle = regle("entites-non-suivies");
        try (Substitution horloge = Substitution.remplacer(regle, "horloge", Clock.fixed(MAINTENANT, ZoneOffset.UTC))) {
            return regle.purger(LIMITE);
        }
    }

    private static Timestamp instant(Instant instant) {
        return Timestamp.from(instant);
    }

    private void entite(String identifiant, Instant suivieLe) {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le, suivie_le)
                VALUES (?, split_part(?, ':', 1), 'X', 'Nom', ?, ?)
                """, identifiant, identifiant, instant(suivieLe), instant(suivieLe));
    }

    private void suivre(String utilisateur, String entite, String etat) {
        baseDeTest.exec("""
                INSERT INTO subscription (id, scope, owner_user_id, filters, channel, frequency, mandatory, state, created_at, profil)
                VALUES (?, 'PERSONAL', ?, ?::jsonb, 'in_app', 'daily', false, ?, now(), 'culture')
                """, UUID.randomUUID(), Api.compte(utilisateur),
                "[{\"type\":\"ENTITE\",\"value\":\"" + entite + "\"}]", etat);
    }

    private UUID article(String media, Instant collecteLe, String titre) {
        UUID id = UUID.randomUUID();
        baseDeTest.exec("""
                INSERT INTO media_article (id, media, cle, titre, collecte_le) VALUES (?, ?, ?, ?, ?)
                """, id, media, id.toString(), titre, instant(collecteLe));
        return id;
    }

    private void rattacher(UUID article, String entite) {
        baseDeTest.exec("""
                INSERT INTO entite_article (element_id, entite, indices, rattache_le) VALUES (?, ?, '{Alien,Weaver}', now())
                """, article, entite);
    }

    private void signaler(UUID article, String entite, String media, String titre) {
        baseDeTest.exec("""
                INSERT INTO entite_signalement (id, element_id, entite, media, titre, motif, signale_le)
                VALUES (?, ?, ?, ?, ?, 'HORS_SUJET', now())
                """, UUID.randomUUID(), article, entite, media, titre);
    }

    private List<String> entites() {
        return baseDeTest.strings("SELECT identifiant FROM entite ORDER BY identifiant");
    }

    /** Une entité sans abonnement dont la dernière observation date de plus de 90 jours est supprimée, avec ce qui en dépend. */
    @Test
    void uneEntiteNonSuivieDepuisQuatreVingtDixJoursEstSupprimeeAvecSesDependances() {
        entite(FILM, ANCIEN);
        entite(SERIE, RECENT);
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le)
                VALUES (?, ?, 'FR', 'SALLE', '2026-03-12', 'ANNONCE', now())
                """, UUID.randomUUID(), FILM);
        UUID article = article("mad-movies", RECENT, "Titre");
        rattacher(article, FILM);
        signaler(article, FILM, "mad-movies", "Titre");

        assertEquals(1, purgerEntites());

        assertEquals(List.of(SERIE), entites());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_evenement"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_article"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_signalement"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM media_article"), "l'article relève de sa propre règle");
    }

    /** Une entité suivie reste, même si sa dernière observation est ancienne : l'abonnement, actif ou suspendu, la garde. */
    @Test
    void uneEntiteSuivieResteQuelqueSoitSonAge() {
        entite(FILM, ANCIEN);
        entite(PERSONNE, ANCIEN);
        entite(SERIE, ANCIEN);
        suivre("ines", FILM, "ACTIVE");
        suivre("jules", PERSONNE, "SUSPENDED");

        assertEquals(1, purgerEntites());

        assertEquals(List.of(FILM, PERSONNE), entites());
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM entite WHERE suivie_le = ?", instant(MAINTENANT)),
                "la date de dernier suivi est celle du passage");
    }

    /** Une entité qui vient d'être désabonnée garde 90 jours : le délai part du dernier passage qui l'a vue suivie. */
    @Test
    void leDelaiPartDuDernierPassageQuiAVuLEntiteSuivie() {
        entite(FILM, ANCIEN);
        suivre("ines", FILM, "ACTIVE");
        purgerEntites();
        baseDeTest.exec("DELETE FROM subscription");

        assertEquals(0, purgerEntites());

        assertEquals(List.of(FILM), entites());
    }

    /** Un rattachement dont l'article est échu est supprimé avec lui ; le signalement garde le titre signalé. */
    @Test
    void unArticleEchuEstSupprimeAvecSesRattachementsEtLeSignalementGardeLeTitre() {
        entite(FILM, RECENT);
        UUID echu = article("mad-movies", ANCIEN, "Titre signalé");
        UUID recent = article("mad-movies", RECENT, "Titre récent");
        rattacher(echu, FILM);
        rattacher(recent, FILM);
        signaler(echu, FILM, "mad-movies", "Titre signalé");

        assertEquals(2, regle("articles-medias").purger(LIMITE), "un rattachement et un article");

        assertEquals(List.of("Titre récent"), baseDeTest.strings("SELECT titre FROM media_article"));
        assertEquals(List.of(recent.toString()), baseDeTest.strings("SELECT element_id::text FROM entite_article"));
        assertEquals(List.of("Titre signalé"), baseDeTest.strings("SELECT titre FROM entite_signalement"));
        assertEquals(List.of("mad-movies"), baseDeTest.strings("SELECT media FROM entite_signalement"));
    }

    /** Les articles échus de plusieurs médias partent tous, par lots. */
    @Test
    void lesArticlesEchusPartentTous() {
        for (int rang = 0; rang < 12; rang++) {
            article(rang % 2 == 0 ? "mad-movies" : "autre-media", ANCIEN, "Article " + rang);
        }
        article("mad-movies", RECENT, "Récent");

        assertEquals(12, regle("articles-medias").purger(LIMITE));

        assertEquals(List.of("Récent"), baseDeTest.strings("SELECT titre FROM media_article"));
    }

    /** Un article qui garde un rattachement n'est pas supprimé avant lui : aucun rattachement orphelin ne reste. */
    @Test
    void unArticleEchuNeLaisseAucunRattachementOrphelin() {
        entite(FILM, RECENT);
        entite(SERIE, RECENT);
        UUID echu = article("mad-movies", ANCIEN, "Ancien");
        rattacher(echu, FILM);
        rattacher(echu, SERIE);

        regle("articles-medias").purger(LIMITE);

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_article a WHERE NOT EXISTS"
                + " (SELECT 1 FROM media_article m WHERE m.id = a.element_id)"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM media_article"));
    }
}
