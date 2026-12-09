package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Tables des entités (ENT-01, INV-1, INV-2) : unicité d'un événement par entité, pays et type de sortie, rattachement
 * d'un article par deux indices au moins, liens entre entités, disponibilités par offre, bandes-annonces en liens
 * externes, suppression en cascade avec l'entité, droits de chaque rôle.
 */
@QuarkusTest
class SchemaEntitesTest {

    private static final List<String> TABLES = List.of("entite", "entite_evenement", "entite_evenement_historique",
            "entite_article", "entite_signalement", "entite_lien", "entite_disponibilite", "entite_video");
    private static final String DISPONIBILITE = """
            INSERT INTO entite_disponibilite (id, entite, pays, fournisseur, offre, plateforme, repere_le, vu_le)
            VALUES (?, 'tmdb-film:348', ?, ?, ?, 'Plateforme', now(), now())
            """;
    private static final String VIDEO = """
            INSERT INTO entite_video (id, entite, site, cle, nom, lien, observe_le)
            VALUES (?, 'tmdb-film:348', ?, ?, 'Bande-annonce', ?, now())
            """;
    private static final String ETAT_UNICITE = "23505";
    private static final String ETAT_VERIFICATION = "23514";

    @Inject
    TestDb baseDeTest;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES ('tmdb-film:348', 'tmdb-film', 'FILM', 'Alien', now())
                """);
    }

    private static String etatSql(IllegalStateException erreur) {
        return erreur.getCause() instanceof SQLException cause ? cause.getSQLState() : "autre";
    }

    private void evenement(UUID id, String pays, String type, String date) {
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le)
                VALUES (?, 'tmdb-film:348', ?, ?, ?::date, 'ANNONCE', now())
                """, id, pays, type, date);
    }

    private void article(String media, String cle, String extrait) {
        baseDeTest.exec("""
                INSERT INTO media_article (id, media, cle, titre, extrait, lien, publie_le, rapporte_par, collecte_le)
                VALUES (?, ?, ?, 'Titre', ?, 'https://media.exemple.invalid/a', now(), 'Média', now())
                """, UUID.randomUUID(), media, cle, extrait);
    }

    @Test
    void lesTablesDesEntitesExistent() {
        assertEquals(TABLES, baseDeTest.tablesDuSchema().stream().filter(table -> table.startsWith("entite")).sorted(
                java.util.Comparator.comparingInt(TABLES::indexOf)).toList());
    }

    /** INV-2 : un événement est unique par entité, pays et type de sortie ; un autre pays ou type reste possible. */
    @Test
    void inv2UnEvenementEstUniqueParEntitePaysEtType() {
        evenement(UUID.randomUUID(), "FR", "SALLE", "2026-03-12");
        evenement(UUID.randomUUID(), "US", "SALLE", "2026-03-12");
        evenement(UUID.randomUUID(), "FR", "NUMERIQUE", "2026-06-01");

        IllegalStateException refus = assertThrows(IllegalStateException.class,
                () -> evenement(UUID.randomUUID(), "FR", "SALLE", "2026-04-16"));

        assertEquals(ETAT_UNICITE, etatSql(refus));
        assertEquals(3, baseDeTest.count("SELECT count(*) FROM entite_evenement"));
    }

    private static final String MBID_GROUPE = "a0000000-0000-4000-8000-000000000001";
    private static final String MBID_AUTRE = "a0000000-0000-4000-8000-000000000002";
    private static final String PARUTION = """
            INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le, type_evenement,
                                          reference, titre, role, precision_date)
            VALUES (?, 'tmdb-film:348', ?, ?, '2026-03-12', 'ANNONCE', now(), ?, ?, 'Titre', ?, ?)
            """;

    private void parution(String pays, String type, String nature, String reference, String role, String precision) {
        baseDeTest.exec(PARUTION, UUID.randomUUID(), pays, type, nature, reference, role, precision);
    }

    /**
     * INV-5, INV-6 : une parution est unique par entité, nature, MBID, rôle, pays et type ; un autre MBID, un autre rôle ou une
     * autre nature reste possible, et une sortie du cinéma garde son unicité par pays et type.
     */
    @Test
    void inv5EtInv6UneParutionEstUniqueParEntiteNatureMbidEtRole() {
        parution("XW", "ALBUM", "PARUTION", MBID_GROUPE, "", "JOUR");
        parution("XW", "ALBUM", "PARUTION", MBID_AUTRE, "", "JOUR");
        parution("XW", "ALBUM", "PARTICIPATION", MBID_GROUPE, "INVITE", "MOIS");
        parution("XW", "ALBUM", "PARTICIPATION", MBID_GROUPE, "PRODUCTION", "ANNEE");
        parution("FR", "EDITION", "EDITION", MBID_GROUPE, "", "JOUR");

        IllegalStateException parution = assertThrows(IllegalStateException.class,
                () -> parution("XW", "ALBUM", "PARUTION", MBID_GROUPE, "", "JOUR"));
        IllegalStateException participation = assertThrows(IllegalStateException.class,
                () -> parution("XW", "ALBUM", "PARTICIPATION", MBID_GROUPE, "INVITE", "JOUR"));

        assertEquals(ETAT_UNICITE, etatSql(parution));
        assertEquals(ETAT_UNICITE, etatSql(participation));
        assertEquals(5, baseDeTest.count("SELECT count(*) FROM entite_evenement"));
        assertEquals("SORTIE", baseDeTest.string("SELECT column_default FROM information_schema.columns"
                + " WHERE table_name = 'entite_evenement' AND column_name = 'type_evenement'").replace("'", "")
                .replace("::text", ""));
    }

    /** Un MBID mal formé, une sortie avec MBID, une parution sans MBID ou un rôle incohérent sont refusés par la base. */
    @Test
    void uneParutionIncoherenteEstRefusee() {
        List<Runnable> refus = List.of(
                () -> parution("XW", "ALBUM", "PARUTION", "pas-un-mbid", "", "JOUR"),
                () -> parution("XW", "ALBUM", "PARUTION", "", "", "JOUR"),
                () -> parution("XW", "ALBUM", "SORTIE", MBID_GROUPE, "", "JOUR"),
                () -> parution("XW", "ALBUM", "SPECTACLE", MBID_GROUPE, "", "JOUR"),
                () -> parution("XW", "ALBUM", "PARUTION", MBID_GROUPE, "INVITE", "JOUR"),
                () -> parution("XW", "ALBUM", "PARTICIPATION", MBID_GROUPE, "", "JOUR"),
                () -> parution("XW", "ALBUM", "PARTICIPATION", MBID_GROUPE, "CHANTEUR", "JOUR"),
                () -> parution("XW", "ALBUM", "PARUTION", MBID_GROUPE, "", "SIECLE"));
        for (Runnable ecriture : refus) {
            assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class, ecriture::run)));
        }
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_evenement"));
    }

    /** Une parution est restituée par défaut ; la première collecte d'une entité n'a pas encore eu lieu. */
    @Test
    void uneParutionEstRestitueeParDefautEtUneEntiteNAPasEncoreEteCollectee() {
        parution("XW", "ALBUM", "PARUTION", MBID_GROUPE, "", "JOUR");

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE restitue"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite WHERE parutions_collectees_le IS NULL"));
    }

    @Test
    void unPaysSeLitEnDeuxLettresMajuscules() {
        IllegalStateException refus = assertThrows(IllegalStateException.class,
                () -> evenement(UUID.randomUUID(), "fr", "SALLE", "2026-03-12"));

        assertEquals(ETAT_VERIFICATION, etatSql(refus));
    }

    /** ENT-09 : un article n'est rattaché qu'avec deux indices au moins ; un couple article et entité est unique. */
    @Test
    void ent09UnArticleSeRattacheParDeuxIndicesAuMoins() {
        UUID article = UUID.randomUUID();
        String sql = "INSERT INTO entite_article (element_id, entite, indices, rattache_le)"
                + " VALUES (?, 'tmdb-film:348', ?::text[], now())";

        IllegalStateException unSeul = assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(sql, article, "{Alien}"));
        assertEquals(ETAT_VERIFICATION, etatSql(unSeul));

        baseDeTest.exec(sql, article, "{Alien,Weaver}");
        IllegalStateException doublon = assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(sql, article, "{Alien,Ripley}"));
        assertEquals(ETAT_UNICITE, etatSql(doublon));
    }

    /** Un indice ou un alias vide ou absent est refusé par la base : il ferait échouer la lecture de toute l'entité. */
    @Test
    void unIndiceOuUnAliasVideOuAbsentEstRefuse() {
        String article = "INSERT INTO entite_article (element_id, entite, indices, rattache_le)"
                + " VALUES (?, 'tmdb-film:348', ?::text[], now())";
        for (String indices : List.of("{Alien,NULL}", "{Alien,\"\"}")) {
            IllegalStateException refus = assertThrows(IllegalStateException.class,
                    () -> baseDeTest.exec(article, UUID.randomUUID(), indices));
            assertEquals(ETAT_VERIFICATION, etatSql(refus), indices);
        }
        for (String alias : List.of("{NULL}", "{\"\"}")) {
            IllegalStateException refus = assertThrows(IllegalStateException.class,
                    () -> baseDeTest.exec("UPDATE entite SET alias = ?::text[]", alias));
            assertEquals(ETAT_VERIFICATION, etatSql(refus), alias);
        }
    }

    /** L'identifiant commence par la source suivie de deux-points, sans que « _ » ou « % » de la source soient des jokers. */
    @Test
    void unIdentifiantCommenceParSaSourceExactement() {
        String sql = "INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le) VALUES (?, ?, 'FILM', 'X', now())";

        IllegalStateException autreSource = assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(sql, "tmdbXfilm:1", "tmdb_film"));
        assertEquals(ETAT_VERIFICATION, etatSql(autreSource));
        IllegalStateException sansValeur = assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(sql, "tmdb-film:", "tmdb-film"));
        assertEquals(ETAT_VERIFICATION, etatSql(sansValeur));

        baseDeTest.exec(sql, "tmdb_film:1", "tmdb_film");
    }

    /**
     * Supprimer une entité supprime ses événements, leur historique, ses articles, ses signalements, ses liens (comme
     * parent ou comme enfant), ses disponibilités et ses bandes-annonces.
     */
    @Test
    void supprimerUneEntiteSupprimeCeQuiEnDepend() {
        UUID evenement = UUID.randomUUID();
        evenement(evenement, "FR", "SALLE", "2026-03-12");
        baseDeTest.exec("""
                INSERT INTO entite_evenement_historique (id, evenement_id, date_avant, date_apres, observe_le)
                VALUES (?, ?, '2026-03-12', '2026-04-16', now())
                """, UUID.randomUUID(), evenement);
        baseDeTest.exec("""
                INSERT INTO entite_article (element_id, entite, indices, rattache_le)
                VALUES (?, 'tmdb-film:348', '{Alien,Weaver}', now())
                """, UUID.randomUUID());
        baseDeTest.exec("""
                INSERT INTO entite_signalement (id, element_id, entite, media, titre, motif, signale_le)
                VALUES (?, ?, 'tmdb-film:348', 'mad-movies', 'Titre', 'hors sujet', now())
                """, UUID.randomUUID(), UUID.randomUUID());

        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES ('tmdb-personne:101', 'tmdb-personne', 'PERSONNE', 'Sigourney Weaver', now())
                """);
        baseDeTest.exec("INSERT INTO entite_lien (parent, enfant, fonction, observe_le)"
                + " VALUES ('tmdb-personne:101', 'tmdb-film:348', 'INTERPRETATION', now())");
        baseDeTest.exec(DISPONIBILITE, UUID.randomUUID(), "FR", 8, "FLATRATE");
        baseDeTest.exec(VIDEO, UUID.randomUUID(), "YouTube", "AbC_123-xyz", "https://www.youtube.com/watch?v=AbC_123-xyz");

        baseDeTest.exec("DELETE FROM entite WHERE identifiant = 'tmdb-film:348'");

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_lien"));
        baseDeTest.exec("DELETE FROM entite WHERE identifiant = 'tmdb-personne:101'");
        for (String table : TABLES) {
            assertEquals(0, baseDeTest.count("SELECT count(*) FROM " + table), table);
        }
    }

    /**
     * Aucune table d'entité ne porte de donnée de compte : seul le rôle technique, qui collecte et lit, y a des droits ;
     * le rôle applicatif n'en a aucun.
     */
    @Test
    void seulLeRoleTechniqueALesDroits() {
        for (String table : TABLES) {
            assertFalse(droit("argos_app", table), table + " : droit de argos_app");
            assertTrue(droit("argos_technique", table), table + " : droit de argos_technique");
        }
    }

    private boolean droit(String role, String table) {
        return baseDeTest.count("""
                SELECT CASE WHEN has_any_column_privilege(?, ?::regclass, 'SELECT, INSERT, UPDATE')
                             OR has_table_privilege(?, ?::regclass, 'SELECT, INSERT, UPDATE, DELETE, TRUNCATE') THEN 1 ELSE 0 END
                """, role, table, role, table) == 1;
    }

    /** ENT-08 : un article d'un média est unique par média et clé ; la même clé reste possible pour un autre média. */
    @Test
    void ent08UnArticleEstUniqueParMediaEtCle() {
        article("mad-movies", "cle-1", "Extrait");
        article("autre-media", "cle-1", "Extrait");

        IllegalStateException doublon = assertThrows(IllegalStateException.class,
                () -> article("mad-movies", "cle-1", "Autre extrait"));

        assertEquals(ETAT_UNICITE, etatSql(doublon));
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM media_article"));
    }

    /** ENT-08-S3 : la base refuse un extrait de plus de 300 caractères et accepte 300 caractères. */
    @Test
    void ent08S3UnExtraitNeDepassePasTroisCentsCaracteres() {
        article("mad-movies", "cle-300", "a".repeat(300));

        IllegalStateException refus = assertThrows(IllegalStateException.class,
                () -> article("mad-movies", "cle-301", "a".repeat(301)));

        assertEquals(ETAT_VERIFICATION, etatSql(refus));
    }

    /** Le média se désigne comme l'identifiant d'une fiche locale, et un lien n'est qu'une adresse http(s). */
    @Test
    void unMediaEtUnLienSontControles() {
        for (String media : List.of("Mad Movies", "mad_movies", "", "-mad")) {
            IllegalStateException refus = assertThrows(IllegalStateException.class, () -> article(media, "cle", "Extrait"),
                    media);
            assertEquals(ETAT_VERIFICATION, etatSql(refus), media);
        }
        String sql = "INSERT INTO media_article (id, media, cle, titre, extrait, lien, collecte_le)"
                + " VALUES (?, 'mad-movies', ?, 'Titre', '', ?, now())";
        for (String lien : List.of("javascript:alert(1)", "ftp://exemple.invalid/a", "", "http://", "https:// espace")) {
            IllegalStateException refus = assertThrows(IllegalStateException.class,
                    () -> baseDeTest.exec(sql, UUID.randomUUID(), "cle-" + lien.length(), lien), lien);
            assertEquals(ETAT_VERIFICATION, etatSql(refus), lien);
        }
        baseDeTest.exec(sql, UUID.randomUUID(), "cle-sans-lien", null);
        baseDeTest.exec(sql, UUID.randomUUID(), "cle-majuscules", "HTTPS://Exemple.invalid/A");
    }

    /** Un rattachement d'article à une entité ne se signale qu'une fois : la base l'impose. */
    @Test
    void unRattachementNEstSignaleQuUneFois() {
        UUID article = UUID.randomUUID();
        String sql = "INSERT INTO entite_signalement (id, element_id, entite, media, titre, motif, signale_le)"
                + " VALUES (?, ?, 'tmdb-film:348', 'mad-movies', 'Titre', 'HORS_SUJET', now())";
        baseDeTest.exec(sql, UUID.randomUUID(), article);

        IllegalStateException doublon = assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(sql, UUID.randomUUID(), article));

        assertEquals(ETAT_UNICITE, etatSql(doublon));
    }

    /** Un titre vide est refusé : l'article ne pourrait pas se restituer. */
    @Test
    void unTitreVideEstRefuse() {
        IllegalStateException refus = assertThrows(IllegalStateException.class, () -> baseDeTest.exec("""
                INSERT INTO media_article (id, media, cle, titre, extrait, collecte_le)
                VALUES (?, 'mad-movies', 'cle', '', '', now())
                """, UUID.randomUUID()));

        assertEquals(ETAT_VERIFICATION, etatSql(refus));
    }

    /** Comme les autres tables d'entités : aucun droit pour le rôle applicatif, tous ceux de la collecte pour le technique. */
    @Test
    void lArticleDUnMediaNEstAccessibleQuAuRoleTechnique() {
        assertFalse(droit("argos_app", "media_article"));
        assertTrue(droit("argos_technique", "media_article"));
    }

    /** Un signalement garde le média et le titre de l'article signalé : sans eux il serait refusé. */
    @Test
    void unSignalementSansTitreEstRefuse() {
        IllegalStateException refus = assertThrows(IllegalStateException.class, () -> baseDeTest.exec("""
                INSERT INTO entite_signalement (id, element_id, entite, media, titre, motif, signale_le)
                VALUES (?, ?, 'tmdb-film:348', 'mad-movies', '', 'HORS_SUJET', now())
                """, UUID.randomUUID(), UUID.randomUUID()));

        assertEquals(ETAT_VERIFICATION, etatSql(refus));
    }

    /**
     * Les fonctions qui lisent les abonnements malgré la RLS (ENT-10, ENT-11) ne s'exécutent que sous le rôle technique : le
     * rôle applicatif d'une requête d'utilisateur ne peut pas les appeler, ni lister les entités suivies par d'autres.
     */
    @Test
    void lesFonctionsPrivilegieesNeSontExecutablesQueParLeRoleTechnique() {
        for (String fonction : List.of("argos_entites_a_collecter()", "argos_suiveurs_entites(text[])",
                "argos_marquer_entites_suivies(timestamptz)", "argos_entites_non_suivies(timestamptz, integer)")) {
            assertEquals(1, baseDeTest.count("SELECT CASE WHEN has_function_privilege('argos_technique', ?, 'EXECUTE')"
                    + " AND NOT has_function_privilege('argos_app', ?, 'EXECUTE') AND NOT has_function_privilege('public', ?,"
                    + " 'EXECUTE') THEN 1 ELSE 0 END", fonction, fonction, fonction), fonction);
        }
    }

    /** Les fonctions privilégiées figent leur chemin de recherche, pg_temp en dernier : une table temporaire ne masque rien. */
    @Test
    void lesFonctionsPrivilegieesFigentLeCheminDeRecherche() {
        assertEquals(4, baseDeTest.count("SELECT count(*) FROM pg_proc WHERE proname IN ('argos_entites_a_collecter',"
                + " 'argos_suiveurs_entites', 'argos_marquer_entites_suivies', 'argos_entites_non_suivies')"
                + " AND prosecdef AND proconfig = ARRAY['search_path=public, pg_temp']"));
    }

    /** Un lot nul, négatif ou une limite absente est refusé : il ne supprimerait pas « tout » en un seul lot. */
    @Test
    void unLotInvalideEstRefuse() {
        for (String appel : List.of("argos_entites_non_suivies(now(), 0)", "argos_entites_non_suivies(now(), NULL)",
                "argos_entites_non_suivies(NULL, 10)")) {
            IllegalStateException refuse = assertThrows(IllegalStateException.class,
                    () -> baseDeTest.exec("SELECT * FROM " + appel), appel);
            assertTrue(String.valueOf(refuse.getCause()).contains("lot positif"), appel + " : " + refuse.getCause());
        }
    }

    /** Un lien relie deux entités distinctes, une fois par fonction ; la fonction est un nom en majuscules, ou vide. */
    @Test
    void unLienRelieDeuxEntitesDistinctesUneFoisParFonction() {
        baseDeTest.exec("INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)"
                + " VALUES ('tmdb-personne:101', 'tmdb-personne', 'PERSONNE', 'Sigourney Weaver', now())");
        String sql = "INSERT INTO entite_lien (parent, enfant, fonction, observe_le) VALUES (?, ?, ?, now())";
        baseDeTest.exec(sql, "tmdb-personne:101", "tmdb-film:348", "INTERPRETATION");
        baseDeTest.exec(sql, "tmdb-personne:101", "tmdb-film:348", "REALISATION");
        baseDeTest.exec(sql, "tmdb-personne:101", "tmdb-film:348", "");

        assertEquals(ETAT_UNICITE, etatSql(assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(sql, "tmdb-personne:101", "tmdb-film:348", "REALISATION"))));
        assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(sql, "tmdb-film:348", "tmdb-film:348", ""))));
        for (String fonction : List.of("interpretation", "REALISATION;", "1")) {
            assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                    () -> baseDeTest.exec(sql, "tmdb-personne:101", "tmdb-film:348", fonction), fonction)), fonction);
        }
    }

    /** Une disponibilité est unique par entité, pays, fournisseur et offre ; le pays et l'offre sont contrôlés. */
    @Test
    void uneDisponibiliteEstUniqueParEntitePaysFournisseurEtOffre() {
        baseDeTest.exec(DISPONIBILITE, UUID.randomUUID(), "FR", 8, "FLATRATE");
        baseDeTest.exec(DISPONIBILITE, UUID.randomUUID(), "FR", 8, "RENT");
        baseDeTest.exec(DISPONIBILITE, UUID.randomUUID(), "US", 8, "FLATRATE");

        assertEquals(ETAT_UNICITE, etatSql(assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(DISPONIBILITE, UUID.randomUUID(), "FR", 8, "FLATRATE"))));
        assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(DISPONIBILITE, UUID.randomUUID(), "fr", 9, "FLATRATE"))));
        assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                () -> baseDeTest.exec(DISPONIBILITE, UUID.randomUUID(), "FR", 9, "FREE"))));
    }

    /** Une bande-annonce n'est qu'un lien YouTube ou Vimeo construit d'une clé simple : aucune autre adresse n'est admise. */
    @Test
    void uneBandeAnnonceNEstQuUnLienDeSonHebergeur() {
        baseDeTest.exec(VIDEO, UUID.randomUUID(), "YouTube", "AbC_123-xyz", "https://www.youtube.com/watch?v=AbC_123-xyz");
        baseDeTest.exec(VIDEO, UUID.randomUUID(), "Vimeo", "123456789", "https://vimeo.com/123456789");

        assertEquals(ETAT_UNICITE, etatSql(assertThrows(IllegalStateException.class, () -> baseDeTest.exec(VIDEO,
                UUID.randomUUID(), "YouTube", "AbC_123-xyz", "https://www.youtube.com/watch?v=AbC_123-xyz"))));
        List<String[]> refus = List.of(new String[] {"Dailymotion", "x8abc", "https://www.dailymotion.com/video/x8abc"},
                new String[] {"YouTube", "a/b", "https://www.youtube.com/watch?v=a/b"},
                new String[] {"YouTube", "AbC", "http://www.youtube.com/watch?v=AbC"},
                new String[] {"YouTube", "AbC", "https://pirate.example.invalid/watch?v=AbC"},
                new String[] {"YouTube", "AbC", "javascript:alert(1)"},
                new String[] {"YouTube", "AbC", "https://vimeo.com/AbC"},
                new String[] {"Vimeo", "AbC", "https://www.youtube.com/watch?v=AbC"},
                new String[] {"YouTube", "AbC", "https://www.youtube.com/watch?v=AbD"});
        for (String[] ligne : refus) {
            assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                    () -> baseDeTest.exec(VIDEO, UUID.randomUUID(), ligne[0], ligne[1], ligne[2]), ligne[2])), ligne[2]);
        }
    }

    /** Le lien d'une offre est une page de TMDB en https : aucune autre adresse n'est admise, même bien formée. */
    @Test
    void leLienDUneOffreEstUnePageDeTmdb() {
        String sql = """
                INSERT INTO entite_disponibilite (id, entite, pays, fournisseur, offre, plateforme, lien, repere_le, vu_le)
                VALUES (?, 'tmdb-film:348', 'FR', 8, 'FLATRATE', 'Plateforme', ?, now(), now())
                """;
        baseDeTest.exec(sql, UUID.randomUUID(), "https://www.themoviedb.org/movie/348/watch?locale=FR");
        baseDeTest.exec("DELETE FROM entite_disponibilite");
        for (String lien : List.of("http://www.themoviedb.org/movie/348", "https://www.themoviedb.org.pirate.example.invalid/x",
                "https://pirate.example.invalid/movie/348", "javascript:alert(1)")) {
            assertEquals(ETAT_VERIFICATION, etatSql(assertThrows(IllegalStateException.class,
                    () -> baseDeTest.exec(sql, UUID.randomUUID(), lien), lien)), lien);
        }
    }
}
