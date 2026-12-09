package io.argos.emploi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.francetravail.ClientMarcheTravail;
import io.argos.ingestion.francetravail.DonneesMarcheTravail;
import io.argos.ingestion.francetravail.EtatMarcheTravail;
import io.argos.ingestion.francetravail.ParametresMarcheTravail;
import io.argos.observabilite.BilanPassage;
import io.argos.testsupport.Api;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.JournalCapture;
import io.argos.testsupport.ServeurHttpSimule;
import io.argos.testsupport.ServeurHttpSimule.Stub;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Collecte hebdomadaire des indicateurs du marché du travail (EMP-04) : une fois par couple métier-territoire suivi sur
 * l'instance, publications conservées période après période, correction d'une période sans perte, arrêt du passage sur un
 * refus d'accès, aucun métier ni territoire dans le journal (EMP-09). L'API est simulée par un serveur local ; le format des
 * réponses est celui, provisoire, de {@code fixtures/NOTICE} (question G-Q68).
 */
@QuarkusTest
class CollecteIndicateursTest {

    private static final Instant DEPART = Instant.parse("2026-12-09T05:00:00Z");
    private static final String METIER = "M1805";
    private static final String TERRITOIRE = "DEP-69";
    private static final String BAROMETRE = METIER + ":" + TERRITOIRE;
    private static final String AUTRE_BAROMETRE = "M1810:FR";
    /** Publications de la fixture pour un couple : 4 indicateurs numériques et 2 textuels à 2 périodes, 1 salaire lisible. */
    private static final int PUBLICATIONS_PAR_COUPLE = 13;
    private static final String RESSOURCES = String.join(";", "DEMANDEURS_INSCRITS=/m/demandeurs/{rome}/{territoire}",
            "NOUVEAUX_DEMANDEURS=/m/nouveaux/{rome}/{territoire}", "OFFRES_ENREGISTREES=/m/offres/{rome}/{territoire}",
            "EMBAUCHES=/m/embauches/{rome}/{territoire}", "DYNAMIQUE_EMPLOI=/m/dynamique/{rome}/{territoire}",
            "DIFFICULTES_RECRUTEMENT=/m/difficultes/{rome}/{territoire}", "SALAIRE_PROPOSE=/m/salaires/{rome}/{territoire}");

    @Inject
    TestDb baseDeTest;

    @Inject
    CollecteIndicateurs collecte;

    @Inject
    StockPublications stockReel;

    private ServeurHttpSimule serveur;
    private HorlogeReglable horloge;
    private final List<Duration> attentes = new ArrayList<>();
    private final List<Substitution> substitutions = new ArrayList<>();

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        serveur = ServeurHttpSimule.demarrer();
        serveur.programmer("/jeton", Stub.succes("{\"access_token\":\"jeton-de-test-0123456789\",\"expires_in\":1500}"));
        horloge = new HorlogeReglable(DEPART, ZoneOffset.UTC);
        attentes.clear();
        installer(client(100_000, true));
        substitutions.add(Substitution.remplacer(collecte, "horloge", horloge));
        substitutions.add(Substitution.remplacer(collecte, "attente", (Attente) duree -> {
            attentes.add(duree);
            horloge.avancer(duree);
        }));
        Api.compte("ines");
        Api.compte("jules");
    }

    @AfterEach
    void rendre() {
        substitutions.forEach(Substitution::close);
        substitutions.clear();
        serveur.close();
    }

    private ClientMarcheTravail client(int debit, boolean configure) {
        ParametresMarcheTravail parametres = new ParametresMarcheTravail(Optional.of(serveur.base() + "/jeton"),
                configure ? Optional.of(serveur.base() + "/api") : Optional.empty(), Optional.of("portee-de-test"),
                Optional.of("identifiant-de-test-client"), Optional.of("secret-de-test-0123456789"),
                Optional.of(RESSOURCES), Duration.ofSeconds(5), 1_048_576, debit);
        return new ClientMarcheTravail(parametres, horloge, new EtatMarcheTravail());
    }

    private void installer(ClientMarcheTravail client) {
        substitutions.add(Substitution.remplacer(collecte, "client", client));
    }

    private static String fixture(String nom) {
        try {
            return Files.readString(Path.of("src/test/resources/fixtures/emploi", nom), StandardCharsets.UTF_8);
        } catch (IOException illisible) {
            throw new IllegalStateException(nom, illisible);
        }
    }

    private void programmerTout(String metier, String territoire) {
        for (String nombre : List.of("demandeurs", "nouveaux", "offres", "embauches")) {
            programmer(nombre, metier, territoire, fixture("demandeurs-inscrits.json"));
        }
        for (String texte : List.of("dynamique", "difficultes")) {
            programmer(texte, metier, territoire, fixture("difficultes-recrutement.json"));
        }
        programmer("salaires", metier, territoire, fixture("salaire-propose.json"));
    }

    private void programmer(String ressource, String metier, String territoire, String corps) {
        serveur.programmer("/api/m/" + ressource + "/" + metier + "/" + territoire, Stub.succes(corps));
    }

    private void suivre(String utilisateur, String barometre) {
        baseDeTest.exec("INSERT INTO subscription(id, scope, owner_user_id, filters, channel, frequency, mandatory, state,"
                + " created_at) VALUES (?, 'PERSONAL', ?, ?::jsonb, 'IN_APP', 'DAILY', false, 'ACTIVE', now())", UUID.randomUUID(),
                Api.compte(utilisateur), "[{\"type\":\"BAROMETRE\",\"value\":\"" + barometre + "\"}]");
    }

    private long publications() {
        return baseDeTest.count("SELECT count(*) FROM emploi_publication");
    }

    private long publicationsDuCouple(String metier, String territoire) {
        return baseDeTest.count("SELECT count(*) FROM emploi_publication WHERE code_rome = '" + metier + "' AND territoire = '"
                + territoire + "'");
    }

    private int appels(String ressource, String metier, String territoire) {
        return serveur.received("/api/m/" + ressource + "/" + metier + "/" + territoire).size();
    }

    /** EMP-04-S1 : deux abonnés au même baromètre, les indicateurs du couple sont demandés une seule fois chacun. */
    @Test
    void emp04S1UneSeuleCollecteParCouple() {
        suivre("ines", BAROMETRE);
        suivre("jules", BAROMETRE);
        programmerTout(METIER, TERRITOIRE);

        CollecteIndicateurs.Rapport rapport = collecte.collecter();

        assertEquals(1, rapport.couples());
        assertEquals(PUBLICATIONS_PAR_COUPLE, rapport.nouvelles());
        assertEquals(0, rapport.echecs());
        assertNull(rapport.interruption());
        for (String ressource : List.of("demandeurs", "nouveaux", "offres", "embauches", "dynamique", "difficultes", "salaires")) {
            assertEquals(1, appels(ressource, METIER, TERRITOIRE), ressource);
        }
        assertEquals(1, serveur.received("/jeton").size());
    }

    /** EMP-04-S3 : les sept indicateurs sont enregistrés avec leur période, leur date de publication et l'unité du salaire. */
    @Test
    void emp04S3IndicateursCollectes() {
        suivre("ines", BAROMETRE);
        programmerTout(METIER, TERRITOIRE);

        collecte.collecter();

        assertEquals(PUBLICATIONS_PAR_COUPLE, publications());
        assertEquals(7, baseDeTest.count("SELECT count(DISTINCT indicateur) FROM emploi_publication"));
        assertEquals(1310.5, Double.parseDouble(baseDeTest.string("SELECT valeur_nombre::text FROM emploi_publication WHERE"
                + " indicateur = 'DEMANDEURS_INSCRITS' AND periode_debut = DATE '2026-07-01'")));
        assertEquals("très fortes", baseDeTest.string("SELECT valeur_texte FROM emploi_publication WHERE indicateur ="
                + " 'DIFFICULTES_RECRUTEMENT' AND periode_fin = DATE '2026-09-30'"));
        assertEquals("BRUT_MENSUEL", baseDeTest.string("SELECT unite FROM emploi_publication WHERE indicateur ="
                + " 'SALAIRE_PROPOSE'"));
        assertEquals("2026-10-20", baseDeTest.string("SELECT publie_le::text FROM emploi_publication WHERE indicateur ="
                + " 'DEMANDEURS_INSCRITS' AND periode_debut = DATE '2026-07-01'"));
        assertEquals(PUBLICATIONS_PAR_COUPLE, baseDeTest.count("SELECT count(*) FROM emploi_publication WHERE code_rome = '"
                + METIER + "' AND territoire = '" + TERRITOIRE + "'"));
    }

    /**
     * INV-8 : un passage rejoué ne change aucune valeur et ne marque aucune correction ; il date la lecture, ce qui prolonge la
     * conservation d'une publication que l'API publie encore.
     */
    @Test
    void unPassageRejoueNeChangeAucuneValeurEtDateLaLecture() {
        suivre("ines", BAROMETRE);
        programmerTout(METIER, TERRITOIRE);
        collecte.collecter();
        Instant collecteLe = Instant.parse("2026-12-16T05:00:00Z");
        horloge.regler(collecteLe);

        CollecteIndicateurs.Rapport second = collecte.collecter();

        assertEquals(0, second.nouvelles());
        assertEquals(0, second.corrigees());
        assertEquals(PUBLICATIONS_PAR_COUPLE, publications());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM emploi_publication WHERE corrige_le IS NOT NULL"));
        assertEquals(PUBLICATIONS_PAR_COUPLE, baseDeTest.count("SELECT count(*) FROM emploi_publication WHERE collecte_le = '"
                + collecteLe + "'"));
    }

    /** EMP-04-S2 : le 4e trimestre s'ajoute sans effacer ni modifier le 2e et le 3e. */
    @Test
    void emp04S2NouvellePublicationSansEffacerLesPrecedentes() {
        suivre("ines", BAROMETRE);
        programmerTout(METIER, TERRITOIRE);
        collecte.collecter();
        programmer("demandeurs", METIER, TERRITOIRE, """
                {"periodes":[
                  {"debut":"2026-04-01","fin":"2026-06-30","valeur":1250,"publieLe":"2026-07-20"},
                  {"debut":"2026-07-01","fin":"2026-09-30","valeur":1310.5,"publieLe":"2026-10-20"},
                  {"debut":"2026-10-01","fin":"2026-12-31","valeur":1400,"publieLe":"2027-01-20"}]}
                """);

        CollecteIndicateurs.Rapport rapport = collecte.collecter();

        assertEquals(1, rapport.nouvelles());
        assertEquals(0, rapport.corrigees());
        assertEquals(PUBLICATIONS_PAR_COUPLE + 1, publications());
        assertEquals(3, baseDeTest.count("SELECT count(*) FROM emploi_publication WHERE indicateur = 'DEMANDEURS_INSCRITS'"));
        assertEquals(1250.0, Double.parseDouble(baseDeTest.string("SELECT valeur_nombre::text FROM emploi_publication WHERE"
                + " indicateur = 'DEMANDEURS_INSCRITS' AND periode_debut = DATE '2026-04-01'")));
    }

    /** Une correction de France Travail remplace la valeur de la même période et garde la date de la correction. */
    @Test
    void uneCorrectionRemplaceLaValeurDeLaMemePeriode() {
        suivre("ines", BAROMETRE);
        programmerTout(METIER, TERRITOIRE);
        collecte.collecter();
        Instant correction = Instant.parse("2026-12-16T05:00:00Z");
        horloge.regler(correction);
        programmer("demandeurs", METIER, TERRITOIRE, """
                {"periodes":[
                  {"debut":"2026-04-01","fin":"2026-06-30","valeur":1250,"publieLe":"2026-07-20"},
                  {"debut":"2026-07-01","fin":"2026-09-30","valeur":1320,"publieLe":"2026-10-20"}]}
                """);

        CollecteIndicateurs.Rapport rapport = collecte.collecter();

        assertEquals(0, rapport.nouvelles());
        assertEquals(1, rapport.corrigees());
        assertEquals(PUBLICATIONS_PAR_COUPLE, publications());
        assertEquals(1320.0, Double.parseDouble(baseDeTest.string("SELECT valeur_nombre::text FROM emploi_publication WHERE"
                + " indicateur = 'DEMANDEURS_INSCRITS' AND periode_debut = DATE '2026-07-01'")));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM emploi_publication WHERE corrige_le = '" + correction + "'"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM emploi_publication WHERE corrige_le IS NOT NULL"));
    }

    /** Aucune publication (404 ou aucune période) n'écrit rien : ni ligne, ni zéro (secret statistique). */
    @Test
    void uneAbsenceDePublicationNEcritNiLigneNiZero() {
        suivre("ines", BAROMETRE);
        programmerTout(METIER, TERRITOIRE);
        serveur.programmer("/api/m/dynamique/" + METIER + "/" + TERRITOIRE, Stub.status(404));
        programmer("embauches", METIER, TERRITOIRE, fixture("periodes-vides.json"));

        CollecteIndicateurs.Rapport rapport = collecte.collecter();

        assertEquals(PUBLICATIONS_PAR_COUPLE - 2 - 2, publications());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM emploi_publication WHERE indicateur IN ('DYNAMIQUE_EMPLOI',"
                + " 'EMBAUCHES')"));
        assertEquals(0, rapport.echecs());
        assertNull(rapport.interruption());
    }

    /** Une erreur de l'API sur un indicateur est comptée ; les autres indicateurs et les autres couples sont collectés. */
    @Test
    void uneErreurDeLApiNArretePasLePassage() {
        suivre("ines", BAROMETRE);
        suivre("jules", AUTRE_BAROMETRE);
        programmerTout(METIER, TERRITOIRE);
        programmerTout("M1810", "FR");
        serveur.programmer("/api/m/demandeurs/" + METIER + "/" + TERRITOIRE, Stub.status(500));

        CollecteIndicateurs.Rapport rapport = collecte.collecter();

        assertEquals(2, rapport.couples());
        assertEquals(1, rapport.echecs());
        assertNull(rapport.interruption());
        assertEquals(2 * PUBLICATIONS_PAR_COUPLE - 2, publications());
    }

    /**
     * Un refus d'accès arrête le passage sans rien perdre : les publications connues restent, le reste attend le suivant.
     * Le couple jamais lu passe d'abord.
     */
    @Test
    void unRefusDAccesArreteLePassageEtGardeLesPublications() {
        suivre("ines", BAROMETRE);
        programmerTout(METIER, TERRITOIRE);
        collecte.collecter();
        suivre("jules", AUTRE_BAROMETRE);
        programmerTout("M1810", "FR");
        serveur.programmer("/api/m/demandeurs/M1810/FR", Stub.status(403));

        CollecteIndicateurs.Rapport rapport = collecte.collecter();

        assertEquals("REFUSEE", rapport.interruption());
        assertEquals(PUBLICATIONS_PAR_COUPLE, publications());
        assertEquals(1, appels("demandeurs", METIER, TERRITOIRE));
    }

    /** Sans configuration de la source, aucune requête ne part et le passage le dit. */
    @Test
    void sansConfigurationAucuneRequete() {
        installer(client(100_000, false));
        suivre("ines", BAROMETRE);

        CollecteIndicateurs.Rapport rapport = collecte.collecter();

        assertEquals("NON_CONFIGUREE", rapport.interruption());
        assertEquals(0, rapport.couples());
        assertEquals(0, publications());
        assertEquals(0, serveur.received("/").size());
    }

    /** Sans abonnement à un baromètre, rien n'est demandé. */
    @Test
    void sansBarometreSuiviRienNEstDemande() {
        CollecteIndicateurs.Rapport rapport = collecte.collecter();

        assertEquals(0, rapport.couples());
        assertEquals(0, serveur.received("/").size());
    }

    /** Un abonnement suspendu, ou d'équipe, ne désigne aucun couple à collecter. */
    @Test
    void seulsLesAbonnementsPersonnelsActifsDesignentUnCouple() {
        suivre("ines", BAROMETRE);
        baseDeTest.exec("UPDATE subscription SET state = 'SUSPENDED'");
        programmerTout(METIER, TERRITOIRE);

        assertEquals(0, collecte.collecter().couples());
    }

    /** Le débit local atteint fait attendre une seconde, puis le couple est collecté : le passage ne s'arrête pas. */
    @Test
    void leDebitLocalFaitAttendreSansArreterLePassage() {
        installer(client(2, true));
        suivre("ines", BAROMETRE);
        programmerTout(METIER, TERRITOIRE);

        CollecteIndicateurs.Rapport rapport = collecte.collecter();

        assertFalse(attentes.isEmpty());
        assertTrue(attentes.stream().allMatch(duree -> duree.equals(Duration.ofSeconds(1))), attentes.toString());
        assertEquals(PUBLICATIONS_PAR_COUPLE, publications());
        assertNull(rapport.interruption());
    }

    /** Le nombre de couples collectés par passage est borné ; le passage suivant prend les couples lus le moins récemment. */
    @Test
    void lePassageEstBorneEtLesCouplesTournent() {
        suivre("ines", BAROMETRE);
        suivre("jules", AUTRE_BAROMETRE);
        programmerTout(METIER, TERRITOIRE);
        programmerTout("M1810", "FR");
        substitutions.add(Substitution.remplacer(collecte, "couplesMax", 1));

        CollecteIndicateurs.Rapport premier = collecte.collecter();
        assertEquals(1, premier.couples());
        assertEquals(PUBLICATIONS_PAR_COUPLE, publications());
        assertEquals(PUBLICATIONS_PAR_COUPLE, publicationsDuCouple(METIER, TERRITOIRE));

        horloge.regler(DEPART.plus(7, ChronoUnit.DAYS));
        collecte.collecter();
        assertEquals(PUBLICATIONS_PAR_COUPLE, publicationsDuCouple("M1810", "FR"));

        horloge.regler(DEPART.plus(14, ChronoUnit.DAYS));
        collecte.collecter();
        assertEquals(2, appels("demandeurs", METIER, TERRITOIRE));
        assertEquals(1, appels("demandeurs", "M1810", "FR"));
    }

    /** Une réponse non vide dont aucune ligne n'est lisible est un échec, pas une absence de publication. */
    @Test
    void uneReponseEntierementIllisibleEstUnEchec() {
        suivre("ines", BAROMETRE);
        programmerTout(METIER, TERRITOIRE);
        programmer("demandeurs", METIER, TERRITOIRE, "{\"periodes\":[{\"debut\":\"hier\"},{\"fin\":\"demain\"}]}");

        CollecteIndicateurs.Rapport rapport = collecte.collecter();

        assertEquals(1, rapport.echecs());
        assertEquals(3, rapport.ecartees(), "deux lignes illisibles et la ligne de salaire d'une unité inconnue");
    }

    /**
     * Une erreur imprévue sur un couple (ici une défaillance du stock) est comptée en échec et relancée en fin de passage ; les
     * couples suivants sont collectés (arc42 §8.5, règle 2).
     */
    @Test
    void uneErreurImprevueSurUnCoupleNArretePasLesSuivants() {
        suivre("ines", BAROMETRE);
        suivre("jules", AUTRE_BAROMETRE);
        programmerTout(METIER, TERRITOIRE);
        programmerTout("M1810", "FR");
        StockPublications defaillant = new StockPublications() {
            @Override
            Issue enregistrer(String codeRome, String territoire, DonneesMarcheTravail.Publication publication, Instant instant) {
                if (METIER.equals(codeRome)) {
                    throw new IllegalStateException("défaillance de test");
                }
                return stockReel.enregistrer(codeRome, territoire, publication, instant);
            }
        };

        try (Substitution stock = Substitution.remplacer(collecte, "stock", defaillant)) {
            BilanPassage<CollecteIndicateurs.Rapport> bilan = collecte.collecterAvecBilan();

            assertEquals(1, bilan.resultats().get(0).echecs());
            assertEquals(1, bilan.erreursImprevues().size());
            assertEquals(PUBLICATIONS_PAR_COUPLE, baseDeTest.count("SELECT count(*) FROM emploi_publication WHERE code_rome ="
                    + " 'M1810'"));
            assertThrows(IllegalStateException.class, collecte::collecter);
        }
    }

    /** EMP-09-S2 : le journal du passage ne porte ni code ROME ni territoire, même en cas d'erreur. */
    @Test
    void emp09LeJournalNePorteNiMetierNiTerritoire() {
        suivre("ines", BAROMETRE);
        programmerTout(METIER, TERRITOIRE);
        serveur.programmer("/api/m/demandeurs/" + METIER + "/" + TERRITOIRE, Stub.status(500));
        StockPublications defaillant = new StockPublications() {
            @Override
            Issue enregistrer(String codeRome, String territoire, DonneesMarcheTravail.Publication publication, Instant instant) {
                throw new IllegalStateException("défaillance de test");
            }
        };

        try (JournalCapture journal = JournalCapture.demarrer(); Substitution stock = Substitution.remplacer(collecte, "stock",
                defaillant)) {
            assertThrows(IllegalStateException.class, collecte::collecter);

            assertTrue(journal.contient("collecte"), journal.texte());
            for (String interdit : List.of(METIER, TERRITOIRE, "M1805:DEP-69")) {
                assertFalse(journal.contient(interdit), interdit + " dans le journal : " + journal.texte());
            }
        }
    }
}
